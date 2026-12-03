package com.stickclasharena.maps

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.Contact
import com.badlogic.gdx.physics.box2d.ContactImpulse
import com.badlogic.gdx.physics.box2d.ContactListener
import com.badlogic.gdx.physics.box2d.Manifold
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.CombatEvent
import com.stickclasharena.combat.CombatEventBus
import com.stickclasharena.combat.CombatFormula
import com.stickclasharena.combat.KOCause
import com.stickclasharena.data.BouncePadConfig
import com.stickclasharena.data.BreakablePlatformConfig
import com.stickclasharena.data.CombatConfig
import com.stickclasharena.data.DirectionalBlockConfig
import com.stickclasharena.data.HazardConfig
import com.stickclasharena.data.MovingDockConfig
import com.stickclasharena.data.PlatformConfig
import com.stickclasharena.data.PortalPairConfig
import com.stickclasharena.data.RotatingBladeConfig
import com.stickclasharena.physics.RagdollState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

data class PlatformTag(val isOneWay: Boolean, val topY: Float)

class MovingDockEntity(
    val config: MovingDockConfig,
    val body: Body
) {
    private var forward = true
    private var progress = 0f
    private val travelDist = hypot(config.endX - config.startX, config.endY - config.startY)
        .coerceAtLeast(0.001f)

    fun update(dt: Float) {
        val deltaProgress = (config.speed * dt) / travelDist
        if (forward) {
            progress += deltaProgress
            if (progress >= 1f) {
                progress = 1f
                forward = false
            }
        } else {
            progress -= deltaProgress
            if (progress <= 0f) {
                progress = 0f
                forward = true
            }
        }

        val targetX = config.startX + (config.endX - config.startX) * progress
        val targetY = config.startY + (config.endY - config.startY) * progress
        val vx = (targetX - body.position.x) / dt.coerceAtLeast(0.0001f)
        val vy = (targetY - body.position.y) / dt.coerceAtLeast(0.0001f)
        body.setLinearVelocity(vx, vy)
    }
}

class BouncePadEntity(val config: BouncePadConfig) {
    private val cooldowns = mutableMapOf<Int, Float>()
    var flashTimer: Float = 0f
        private set

    fun update(dt: Float, fighters: List<FighterController>) {
        if (flashTimer > 0f) flashTimer = (flashTimer - dt).coerceAtLeast(0f)
        cooldowns.entries.forEach { it.setValue((it.value - dt).coerceAtLeast(0f)) }

        val halfW = config.width * 0.5f + 0.25f
        val halfH = config.height * 0.5f + 0.55f

        for (fighter in fighters) {
            if (fighter.rig.state == RagdollState.OOB) continue
            if ((cooldowns[fighter.fighterId] ?: 0f) > 0f) continue

            val feetY = (fighter.rig.shinL.position.y + fighter.rig.shinR.position.y) * 0.5f
            val torsoX = fighter.rig.torso.position.x
            if (abs(torsoX - config.x) <= halfW && abs(feetY - config.y) <= halfH) {
                cooldowns[fighter.fighterId] = config.cooldownSeconds
                flashTimer = 0.2f
                for (part in fighter.rig.allBodies) {
                    part.setLinearVelocity(part.linearVelocity.x, config.launchVelocityY)
                }
            }
        }
    }
}

enum class HazardState {
    IDLE,
    TELEGRAPH,
    ACTIVE
}

class HazardEntity(val config: HazardConfig) {
    private var timer = 0f
    private val fighterCooldowns = mutableMapOf<Int, Float>()

    val state: HazardState
        get() {
            val activeStart = (config.cycleSeconds - config.activeSeconds).coerceAtLeast(0f)
            val telegraphStart = (activeStart - config.telegraphSeconds).coerceAtLeast(0f)
            return when {
                timer >= activeStart -> HazardState.ACTIVE
                timer >= telegraphStart -> HazardState.TELEGRAPH
                else -> HazardState.IDLE
            }
        }

    fun update(
        dt: Float,
        fighters: List<FighterController>,
        combatConfig: CombatConfig,
        eventBus: CombatEventBus
    ) {
        timer = (timer + dt) % config.cycleSeconds.coerceAtLeast(0.1f)
        fighterCooldowns.entries.forEach { it.setValue((it.value - dt).coerceAtLeast(0f)) }

        if (state != HazardState.ACTIVE) return

        val halfW = config.width * 0.5f + 0.22f
        val halfH = config.height * 0.5f + 0.45f

        for (fighter in fighters) {
            val hurtbox = fighter.hurtbox
            if (hurtbox.isDefeated || hurtbox.isInvulnerable || fighter.rig.state == RagdollState.OOB) continue
            if ((fighterCooldowns[fighter.fighterId] ?: 0f) > 0f) continue

            val pos = fighter.rig.torso.position
            if (abs(pos.x - config.x) <= halfW && abs(pos.y - config.y) <= halfH) {
                fighterCooldowns[fighter.fighterId] = config.cooldownSeconds
                val damage = CombatFormula.calculateDamage(config.damage)
                hurtbox.hp = (hurtbox.hp - damage).coerceAtLeast(0f)

                val pushDir = if (pos.x >= config.x) 1f else -1f
                val kbX = if (config.knockbackX != 0f) config.knockbackX * pushDir else 0f
                val kbY = config.knockbackY
                val stun = hurtbox.applyStunWithCap(config.hitStunSeconds, combatConfig)
                fighter.rig.applyImpulseToTorso(kbX, kbY, stun)

                eventBus.publish(
                    CombatEvent.HitEvent(
                        attackerId = 0,
                        targetId = fighter.fighterId,
                        damage = damage,
                        knockbackX = kbX,
                        knockbackY = kbY,
                        targetRemainingHp = hurtbox.hp,
                        hitX = pos.x,
                        hitY = pos.y
                    )
                )

                if (hurtbox.isDefeated) {
                    fighter.rig.state = RagdollState.KO
                    eventBus.publish(CombatEvent.KOEvent(fighter.fighterId, hurtbox.lastAttackerId, KOCause.HP_ZERO))
                    eventBus.publish(CombatEvent.RoundEndEvent(hurtbox.lastAttackerId, fighter.fighterId, KOCause.HP_ZERO))
                }
            }
        }
    }
}

/**
 * Enables jump-through one-way platforms by disabling contacts when a fighter
 * approaches from below or is moving upward through the platform surface.
 */
class OneWayContactListener : ContactListener {
    override fun beginContact(contact: Contact) = Unit
    override fun endContact(contact: Contact) = Unit
    override fun postSolve(contact: Contact, impulse: ContactImpulse) = Unit

    override fun preSolve(contact: Contact, oldManifold: Manifold) {
        val fA = contact.fixtureA
        val fB = contact.fixtureB

        val tagA = fA.userData as? PlatformTag
        val tagB = fB.userData as? PlatformTag

        val platformTag: PlatformTag
        val fighterFixture = when {
            tagA != null && tagA.isOneWay && fB.filterData.groupIndex < 0 -> {
                platformTag = tagA
                fB
            }
            tagB != null && tagB.isOneWay && fA.filterData.groupIndex < 0 -> {
                platformTag = tagB
                fA
            }
            else -> return
        }

        val body = fighterFixture.body
        if (body.linearVelocity.y > 0.25f || body.position.y < platformTag.topY - 0.05f) {
            contact.isEnabled = false
        }
    }
}

class PortalPairEntity(val config: PortalPairConfig) {
    private val cooldowns = mutableMapOf<Int, Float>()

    fun update(dt: Float, fighters: List<FighterController>) {
        cooldowns.entries.forEach { it.setValue((it.value - dt).coerceAtLeast(0f)) }
        for (f in fighters) {
            if (f.rig.state == RagdollState.OOB) continue
            if ((cooldowns[f.fighterId] ?: 0f) > 0f) continue
            val pos = f.rig.torso.position
            val distA = hypot(pos.x - config.ax, pos.y - config.ay)
            val distB = hypot(pos.x - config.bx, pos.y - config.by)
            val targetOffset = when {
                distA <= config.radius -> (config.bx - pos.x) to (config.by - pos.y)
                distB <= config.radius -> (config.ax - pos.x) to (config.ay - pos.y)
                else -> null
            } ?: continue

            cooldowns[f.fighterId] = config.cooldownSeconds
            for (b in f.rig.allBodies) {
                b.setTransform(b.position.x + targetOffset.first, b.position.y + targetOffset.second, b.angle)
            }
        }
    }
}

class DirectionalBlockEntity(val config: DirectionalBlockConfig) {
    fun update(fighters: List<FighterController>) {
        val halfW = config.width * 0.5f + 0.25f
        val halfH = config.height * 0.5f + 0.45f
        for (f in fighters) {
            if (f.rig.state == RagdollState.OOB) continue
            val pos = f.rig.torso.position
            if (abs(pos.x - config.x) <= halfW && abs(pos.y - config.y) <= halfH) {
                f.rig.torso.applyForceToCenter(config.dirX * config.force, config.dirY * config.force, true)
            }
        }
    }
}

class BreakablePlatformEntity(
    val config: BreakablePlatformConfig,
    val body: Body
) {
    var hp: Float = config.maxHp
    var broken: Boolean = false
        private set
    private var respawnTimer: Float = 0f

    fun applyDamage(amount: Float) {
        if (broken) return
        hp -= amount
        if (hp <= 0f) {
            broken = true
            respawnTimer = config.respawnSeconds
            body.isActive = false
        }
    }

    fun update(dt: Float, fighters: List<FighterController>) {
        if (broken) {
            respawnTimer -= dt
            if (respawnTimer <= 0f) {
                broken = false
                hp = config.maxHp
                body.isActive = true
            }
            return
        }
        // Heavy stomp or downward landing chips breakable platform HP
        val halfW = config.width * 0.5f + 0.2f
        val topY = config.y + config.height * 0.5f
        for (f in fighters) {
            val feetY = (f.rig.shinL.position.y + f.rig.shinR.position.y) * 0.5f
            if (abs(f.rig.torso.position.x - config.x) <= halfW && abs(feetY - topY) <= 0.65f) {
                if (f.rig.torso.linearVelocity.y < -6f) {
                    applyDamage(12f)
                }
            }
        }
    }
}

class RotatingBladeEntity(val config: RotatingBladeConfig) {
    var angleDeg: Float = 0f
        private set
    private val cooldowns = mutableMapOf<Int, Float>()

    fun update(
        dt: Float,
        fighters: List<FighterController>,
        combatConfig: CombatConfig,
        eventBus: CombatEventBus
    ) {
        angleDeg = (angleDeg + config.angularSpeedDeg * dt) % 360f
        cooldowns.entries.forEach { it.setValue((it.value - dt).coerceAtLeast(0f)) }

        for (f in fighters) {
            if (f.hurtbox.isDefeated || f.hurtbox.invulnerableTimer > 0f || f.rig.state == RagdollState.OOB) continue
            if ((cooldowns[f.fighterId] ?: 0f) > 0f) continue
            val pos = f.rig.torso.position
            val dx = pos.x - config.x
            val dy = pos.y - config.y
            val dist = hypot(dx, dy)
            if (dist <= config.radius + 0.45f) {
                cooldowns[f.fighterId] = config.cooldownSeconds
                val dir = if (dx >= 0f) 1f else -1f
                f.hurtbox.hp = (f.hurtbox.hp - config.damage).coerceAtLeast(0f)
                val stun = f.hurtbox.applyStunWithCap(0.28f, combatConfig)
                f.rig.applyImpulseToTorso(dir * config.knockback, config.knockback * 0.55f, stun)
                eventBus.publish(
                    CombatEvent.HitEvent(
                        attackerId = -1,
                        targetId = f.fighterId,
                        damage = config.damage,
                        knockbackX = dir * config.knockback,
                        knockbackY = config.knockback * 0.55f,
                        hitX = config.x,
                        hitY = config.y,
                        targetRemainingHp = f.hurtbox.hp
                    )
                )
            }
        }
    }
}

class ConveyorPlatformEntity(val config: PlatformConfig) {
    fun update(fighters: List<FighterController>) {
        if (abs(config.conveyorSpeed) < 0.01f) return
        val halfW = config.width * 0.5f + 0.2f
        val topY = config.y + config.height * 0.5f
        for (f in fighters) {
            if (f.rig.state == RagdollState.OOB) continue
            val feetY = (f.rig.shinL.position.y + f.rig.shinR.position.y) * 0.5f
            if (abs(f.rig.torso.position.x - config.x) <= halfW && abs(feetY - topY) <= 0.75f) {
                f.rig.torso.applyForceToCenter(config.conveyorSpeed * 18f, 0f, true)
            }
        }
    }
}
