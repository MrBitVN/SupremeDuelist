package com.stickclasharena.modes

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.CircleShape
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.characters.FighterController
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.MapBounds
import com.stickclasharena.data.MapCameraConfig
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.PlatformConfig
import com.stickclasharena.data.Vec2Config
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

enum class SportsKind {
    FOOTBALL,
    BASKETBALL
}

/**
 * Football & Basketball Mini-Game mode with 90s timer, goal/hoop physics,
 * carrier/steal/arc-assist shooting, anti-stuck ball clamping, and 3 themed arenas each.
 */
class SportsMode(
    var kind: SportsKind = SportsKind.FOOTBALL,
    var unarmedOnly: Boolean = true,
    var matchDurationSeconds: Float = 90f,
    var targetScore: Int = 0
) {
    var ball: Body? = null
        private set
    var p1Score: Int = 0
        private set
    var p2Score: Int = 0
        private set
    var timerSeconds: Float = 90f
        private set
    var shotClockSeconds: Float = 24f
        private set
    var isFinished: Boolean = false
        private set

    var carrierId: Int? = null
        private set
    var celebrationText: String? = null
        private set
    var celebrationTimer: Float = 0f
        private set

    private var stealCooldown = 0f
    private var stuckTimer = 0f
    private val ballRadius = 0.46f

    private var footballArenaIdx = 0
    private var basketballArenaIdx = 0

    val footballArenas: List<MapDefinition> = listOf(
        createSportsMap("pitch_bridge", "Lava Bridge Pitch", "HAZARD"),
        createSportsMap("pitch_stadium", "Night Stadium Pitch", "CLASSIC"),
        createSportsMap("pitch_beach", "Sunset Beach Pitch", "DOCK")
    )

    val basketballArenas: List<MapDefinition> = listOf(
        createSportsMap("court_dino", "Canyon Dusk Court", "CLASSIC"),
        createSportsMap("court_street", "Rooftop Street Court", "STEPS"),
        createSportsMap("court_neon", "Neon Cyber Court", "BOUNCE")
    )

    fun currentArena(): MapDefinition = if (kind == SportsKind.FOOTBALL) {
        footballArenas[footballArenaIdx % footballArenas.size]
    } else {
        basketballArenas[basketballArenaIdx % basketballArenas.size]
    }

    fun cycleArena() {
        if (kind == SportsKind.FOOTBALL) {
            footballArenaIdx = (footballArenaIdx + 1) % footballArenas.size
        } else {
            basketballArenaIdx = (basketballArenaIdx + 1) % basketballArenas.size
        }
    }

    private fun createSportsMap(id: String, name: String, theme: String): MapDefinition = MapDefinition(
        id = id,
        name = name,
        theme = theme,
        bounds = MapBounds(minX = -11.5f, maxX = 11.5f, minY = -6.0f, maxY = 10.5f, oobY = -8.5f, wallThickness = 1.5f),
        camera = MapCameraConfig(minWidth = 18.0f, minHeight = 10.0f, maxWidth = 24.0f, padding = 3.5f, smoothSpeed = 6.0f, offsetY = 1.2f),
        spawnPoints = listOf(Vec2Config(-4.5f, 0.2f), Vec2Config(4.5f, 0.2f), Vec2Config(-2.5f, 0.2f), Vec2Config(2.5f, 0.2f)),
        platforms = listOf(PlatformConfig(x = 0f, y = -2.4f, width = 22.0f, height = 1.2f, friction = 0.65f, restitution = 0.1f, oneWay = false)),
        movingDocks = emptyList(),
        bouncePads = emptyList(),
        hazards = emptyList()
    )

    fun start(world: World) {
        destroyBall(world)
        p1Score = 0
        p2Score = 0
        timerSeconds = matchDurationSeconds
        shotClockSeconds = 24f
        isFinished = false
        carrierId = null
        stealCooldown = 0f
        stuckTimer = 0f
        celebrationText = null
        celebrationTimer = 0f
        spawnBall(world)
    }

    private fun spawnBall(world: World) {
        val def = BodyDef().apply {
            type = BodyDef.BodyType.DynamicBody
            position.set(0f, 2.8f)
            linearDamping = 0.12f
            angularDamping = 0.35f
            fixedRotation = false
        }
        val b = world.createBody(def)
        val shape = CircleShape().apply { radius = ballRadius }
        b.createFixture(
            FixtureDef().apply {
                this.shape = shape
                density = 0.55f
                friction = 0.42f
                restitution = 0.82f
            }
        )
        shape.dispose()
        ball = b
    }

    fun update(dt: Float, oobY: Float) {
        update(dt, MapBounds(-11.5f, 11.5f, -6.0f, 10.5f, oobY, 1.5f), emptyList(), emptyList())
    }

    fun update(
        dt: Float,
        bounds: MapBounds,
        fighters: List<FighterController>,
        inputs: List<FighterInputState>
    ) {
        if (isFinished) return
        timerSeconds = (timerSeconds - dt).coerceAtLeast(0f)
        if (timerSeconds <= 0f || (targetScore > 0 && (p1Score >= targetScore || p2Score >= targetScore))) {
            isFinished = true
            return
        }
        if (stealCooldown > 0f) stealCooldown = (stealCooldown - dt).coerceAtLeast(0f)
        if (celebrationTimer > 0f) {
            celebrationTimer = (celebrationTimer - dt).coerceAtLeast(0f)
            if (celebrationTimer == 0f) celebrationText = null
        }

        val b = ball ?: return

        if (kind == SportsKind.FOOTBALL) {
            updateFootball(dt, b, bounds, fighters, inputs)
        } else {
            updateBasketball(dt, b, bounds, fighters, inputs)
        }

        // Keep ball strictly inside arena bounds & unstick if stationary in corner
        val pos = b.position
        val minX = bounds.minX + ballRadius + 0.2f
        val maxX = bounds.maxX - ballRadius - 0.2f
        if (pos.x < minX) {
            b.setTransform(minX, pos.y, b.angle)
            b.setLinearVelocity(abs(b.linearVelocity.x) * 0.7f, b.linearVelocity.y)
        } else if (pos.x > maxX) {
            b.setTransform(maxX, pos.y, b.angle)
            b.setLinearVelocity(-abs(b.linearVelocity.x) * 0.7f, b.linearVelocity.y)
        }
        if (pos.y > bounds.maxY - ballRadius) {
            b.setTransform(pos.x, bounds.maxY - ballRadius, b.angle)
            b.setLinearVelocity(b.linearVelocity.x, -abs(b.linearVelocity.y) * 0.6f)
        }
        if (pos.y < bounds.oobY) {
            resetBallAndKickoff(fighters)
        }

        if (carrierId == null && hypot(b.linearVelocity.x, b.linearVelocity.y) < 0.12f) {
            stuckTimer += dt
            if (stuckTimer > 3.0f) {
                stuckTimer = 0f
                b.applyLinearImpulse(if (pos.x >= 0f) -2.5f else 2.5f, 3.5f, b.worldCenter.x, b.worldCenter.y, true)
            }
        } else {
            stuckTimer = 0f
        }
    }

    private fun updateFootball(
        dt: Float,
        b: Body,
        bounds: MapBounds,
        fighters: List<FighterController>,
        inputs: List<FighterInputState>
    ) {
        val pos = b.position
        for (i in fighters.indices) {
            val f = fighters[i]
            val inp = inputs.getOrElse(i) { FighterInputState() }
            val fx = f.rig.torso.position.x
            val fy = f.rig.torso.position.y - 0.25f
            val dx = pos.x - fx
            val dy = pos.y - fy
            val dist = hypot(dx, dy)
            if (dist <= 1.25f) {
                val kickPower = if (inp.attackPressed || inp.jumpPressed || !f.isGrounded) 11.5f else 6.8f
                val dirX = if (abs(dx) > 0.08f) sign(dx) else f.facingDir
                b.setLinearVelocity(dirX * kickPower, (dy * 3.5f + 4.8f).coerceIn(2.5f, 11.5f))
                b.angularVelocity = -dirX * 10f
            }
        }

        if (pos.x <= -8.6f && pos.y in -2.2f..1.5f) {
            p2Score++
            celebrationText = "GOAL!"
            celebrationTimer = 1.5f
            resetBallAndKickoff(fighters)
        } else if (pos.x >= 8.6f && pos.y in -2.2f..1.5f) {
            p1Score++
            celebrationText = "GOAL!"
            celebrationTimer = 1.5f
            resetBallAndKickoff(fighters)
        }
    }

    private fun updateBasketball(
        dt: Float,
        b: Body,
        bounds: MapBounds,
        fighters: List<FighterController>,
        inputs: List<FighterInputState>
    ) {
        shotClockSeconds = (shotClockSeconds - dt).coerceAtLeast(0f)
        if (shotClockSeconds <= 0f) {
            shotClockSeconds = 24f
            carrierId = null
            resetBallAndKickoff(fighters)
            return
        }

        val carrier = carrierId?.let { id -> fighters.firstOrNull { it.fighterId == id } }
        if (carrier != null) {
            // Attach ball near carrier's hands/head
            val handX = carrier.rig.head.position.x + carrier.facingDir * 0.45f
            val handY = carrier.rig.head.position.y + 0.35f
            b.setTransform(handX, handY, 0f)
            b.setLinearVelocity(0f, 0f)

            // Check steal by opponent
            if (stealCooldown <= 0f) {
                for (other in fighters) {
                    if (other.fighterId == carrier.fighterId) continue
                    if (hypot(other.rig.torso.position.x - carrier.rig.torso.position.x, other.rig.torso.position.y - carrier.rig.torso.position.y) <= 1.25f) {
                        carrierId = other.fighterId
                        stealCooldown = 0.55f
                        shotClockSeconds = 24f
                        return
                    }
                }
            }

            // Shoot when flicking joystick up or pressing attack
            val idx = fighters.indexOf(carrier)
            val inp = inputs.getOrElse(idx) { FighterInputState() }
            if (inp.aimY > 0.55f || inp.attackPressed) {
                val targetHoopX = if (carrier.fighterId == 1) 7.4f else -7.4f
                launchBallToHoop(b, targetHoopX, 2.7f)
                carrierId = null
                stealCooldown = 0.45f
            }
        } else {
            // Pick up loose ball
            if (stealCooldown <= 0f) {
                for (f in fighters) {
                    if (hypot(f.rig.torso.position.x - b.position.x, f.rig.torso.position.y - b.position.y) <= 1.15f) {
                        carrierId = f.fighterId
                        stealCooldown = 0.35f
                        break
                    }
                }
            }
        }

        // Check hoop scoring
        val pos = b.position
        if (carrierId == null && b.linearVelocity.y < 0f) {
            if (abs(pos.x + 7.4f) <= 0.90f && abs(pos.y - 2.6f) <= 0.75f) {
                p2Score += 2
                celebrationText = "SCORE!"
                celebrationTimer = 1.4f
                shotClockSeconds = 24f
                resetBallAndKickoff(fighters)
            } else if (abs(pos.x - 7.4f) <= 0.90f && abs(pos.y - 2.6f) <= 0.75f) {
                p1Score += 2
                celebrationText = "SCORE!"
                celebrationTimer = 1.4f
                shotClockSeconds = 24f
                resetBallAndKickoff(fighters)
            }
        }
    }

    /** Arc-assist ballistic shot toward the opponent's hoop. */
    fun launchBallToHoop(b: Body, hoopX: Float, hoopY: Float) {
        val dx = hoopX - b.position.x
        val dy = hoopY - b.position.y
        val flightT = (abs(dx) / 9.5f).coerceIn(0.45f, 1.05f)
        val g = -22f
        val vx = dx / flightT
        val vy = (dy - 0.5f * g * flightT * flightT) / flightT
        b.setLinearVelocity(vx.coerceIn(-14f, 14f), vy.coerceIn(7f, 18f))
        b.angularVelocity = -sign(dx) * 8f
    }

    fun pollCpuInput(
        cpu: FighterController,
        difficulty: AiDifficulty,
        opponent: FighterController
    ): FighterInputState {
        val b = ball ?: return FighterInputState()
        val cpuX = cpu.rig.torso.position.x
        val cpuY = cpu.rig.torso.position.y

        if (kind == SportsKind.BASKETBALL && carrierId == cpu.fighterId) {
            val targetHoopX = if (cpu.fighterId == 1) 7.4f else -7.4f
            val distToHoop = abs(targetHoopX - cpuX)
            val shootRange = when (difficulty) {
                AiDifficulty.EASY -> 4.2f
                AiDifficulty.NORMAL -> 6.5f
                AiDifficulty.HARD -> 9.0f
            }
            if (distToHoop <= shootRange) {
                return FighterInputState(moveX = sign(targetHoopX - cpuX) * 0.4f, aimY = 0.85f, attackPressed = true, jumpPressed = true)
            }
            return FighterInputState(moveX = sign(targetHoopX - cpuX) * 0.9f)
        }

        val targetX = if (kind == SportsKind.FOOTBALL) {
            // Approach slightly behind the ball relative to P1's left goal
            b.position.x + 0.55f
        } else {
            b.position.x
        }
        val moveScale = when (difficulty) {
            AiDifficulty.EASY -> 0.62f
            AiDifficulty.NORMAL -> 0.85f
            AiDifficulty.HARD -> 1.0f
        }
        val moveX = if (abs(targetX - cpuX) > 0.3f) sign(targetX - cpuX) * moveScale else 0f
        val nearBall = hypot(b.position.x - cpuX, b.position.y - cpuY) < 1.5f
        val shouldJump = b.position.y > cpuY + 1.1f && abs(b.position.x - cpuX) < 2.0f
        val shouldAttack = nearBall || (!unarmedOnly && abs(opponent.rig.torso.position.x - cpuX) < 1.6f)
        return FighterInputState(moveX = moveX, jumpPressed = shouldJump, jumpHeld = shouldJump, attackPressed = shouldAttack)
    }

    private fun resetBallAndKickoff(fighters: List<FighterController>) {
        carrierId = null
        ball?.let { b ->
            b.setTransform(0f, 3.0f, 0f)
            b.setLinearVelocity(0f, 0f)
            b.angularVelocity = 0f
        }
        if (fighters.size >= 2) {
            fighters[0].rig.teleportTo(-4.5f, 0.2f)
            fighters[1].rig.teleportTo(4.5f, 0.2f)
        }
    }

    fun render(sr: ShapeRenderer) {
        if (kind == SportsKind.FOOTBALL) {
            // Left blue goal + net mesh
            sr.color = Color.valueOf("#1E88E5")
            sr.rect(-9.4f, -1.8f, 0.22f, 3.0f)
            sr.rect(-9.4f, 1.0f, 1.1f, 0.22f)
            sr.color = Color(1f, 1f, 1f, 0.55f)
            for (ny in -14..8 step 4) sr.rect(-9.2f, ny * 0.1f, 0.85f, 0.05f)

            // Right yellow goal + net mesh
            sr.color = Color.valueOf("#FFD600")
            sr.rect(9.18f, -1.8f, 0.22f, 3.0f)
            sr.rect(8.3f, 1.0f, 1.1f, 0.22f)
            sr.color = Color(1f, 1f, 1f, 0.55f)
            for (ny in -14..8 step 4) sr.rect(8.35f, ny * 0.1f, 0.85f, 0.05f)
        } else {
            // Left blue hoop + backboard + net
            sr.color = Color.WHITE
            sr.rect(-8.45f, 2.2f, 0.18f, 1.8f)
            sr.color = Color.valueOf("#1E88E5")
            sr.rect(-8.3f, 2.5f, 1.45f, 0.18f)
            sr.color = Color(1f, 1f, 1f, 0.75f)
            sr.rectLine(-8.1f, 2.5f, -7.8f, 1.65f, 0.06f)
            sr.rectLine(-7.0f, 2.5f, -7.3f, 1.65f, 0.06f)

            // Right red hoop + backboard + net
            sr.color = Color.WHITE
            sr.rect(8.27f, 2.2f, 0.18f, 1.8f)
            sr.color = Color.valueOf("#E53935")
            sr.rect(6.85f, 2.5f, 1.45f, 0.18f)
            sr.color = Color(1f, 1f, 1f, 0.75f)
            sr.rectLine(8.1f, 2.5f, 7.8f, 1.65f, 0.06f)
            sr.rectLine(7.0f, 2.5f, 7.3f, 1.65f, 0.06f)
        }

        val b = ball ?: return
        sr.color = Color.valueOf("#0A1526")
        sr.circle(b.position.x, b.position.y, ballRadius + 0.06f, 22)
        sr.color = if (kind == SportsKind.FOOTBALL) Color.WHITE else Color.valueOf("#FB8C00")
        sr.circle(b.position.x, b.position.y, ballRadius, 22)
        // Spin indicator seam
        sr.color = Color.valueOf("#0A1526")
        val sx = cos(b.angle) * ballRadius * 0.65f
        val sy = sin(b.angle) * ballRadius * 0.65f
        sr.rectLine(b.position.x - sx, b.position.y - sy, b.position.x + sx, b.position.y + sy, 0.06f)
    }

    fun destroyBall(world: World) {
        ball?.let { world.destroyBody(it) }
        ball = null
    }
}
