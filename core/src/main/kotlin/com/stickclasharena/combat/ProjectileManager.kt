package com.stickclasharena.combat

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.characters.FighterController
import com.stickclasharena.data.PhysicsConfig
import com.stickclasharena.physics.RagdollState
import kotlin.math.hypot

enum class ProjectileKind {
    ARROW,
    BOMB,
    HOOK
}

data class Projectile(
    val kind: ProjectileKind,
    val ownerId: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val gravityScale: Float,
    var lifeSeconds: Float,
    val maxRange: Float,
    val startX: Float,
    val startY: Float,
    val damage: Float,
    val knockback: Float,
    val knockbackAngleDeg: Float,
    val hitStunSeconds: Float,
    val hitStopSeconds: Float,
    val color: Color,
    val explosionRadius: Float = 0f,
    val minFalloffMultiplier: Float = 0.25f,
    val pullImpulse: Float = 0f,
    val grappleImpulse: Float = 0f
)

class ProjectileManager(
    private val physicsConfig: PhysicsConfig,
    private val explosionSystem: ExplosionSystem,
    private val effects: CombatEffectManager
) {
    companion object {
        const val MAX_ACTIVE_PROJECTILES = 32
    }

    private val projectiles = ArrayList<Projectile>(MAX_ACTIVE_PROJECTILES)
    private val rayStart = Vector2()
    private val rayEnd = Vector2()

    fun spawn(projectile: Projectile) {
        if (projectiles.size >= MAX_ACTIVE_PROJECTILES) {
            projectiles.removeAt(0)
        }
        projectiles.add(projectile)
    }

    fun update(
        world: World,
        dt: Float,
        fighters: List<FighterController>,
        activeHitboxes: MutableList<HitboxComponent>
    ) {
        val hurtboxes = fighters.map { it.hurtbox }
        val iter = projectiles.iterator()

        while (iter.hasNext()) {
            val p = iter.next()
            p.lifeSeconds -= dt

            val oldX = p.x
            val oldY = p.y
            p.vy = ProjectileMath.stepVelocityY(p.vy, physicsConfig.gravityY, p.gravityScale, dt)
            val nextX = ProjectileMath.stepPosition(oldX, p.vx, dt)
            val nextY = ProjectileMath.stepPosition(oldY, p.vy, dt)

            if (p.kind == ProjectileKind.BOMB && p.lifeSeconds <= 0f) {
                explosionSystem.explode(
                    attackerId = p.ownerId,
                    x = p.x,
                    y = p.y,
                    radius = p.explosionRadius,
                    maxDamage = p.damage,
                    maxKnockback = p.knockback,
                    minFalloffMultiplier = p.minFalloffMultiplier,
                    hitStunSeconds = p.hitStunSeconds,
                    hitStopSeconds = p.hitStopSeconds,
                    color = p.color,
                    hurtboxes = hurtboxes
                )
                iter.remove()
                continue
            }

            if (p.lifeSeconds <= 0f || hypot(nextX - p.startX, nextY - p.startY) > p.maxRange) {
                iter.remove()
                continue
            }

            // Check fighter hit
            val hitFighter = findFighterHit(p, nextX, nextY, fighters)
            if (hitFighter != null) {
                when (p.kind) {
                    ProjectileKind.ARROW -> {
                        val dir = if (p.vx >= 0f) 1f else -1f
                        activeHitboxes.add(
                            HitboxComponent(
                                attackerId = p.ownerId,
                                centerX = nextX,
                                centerY = nextY,
                                radius = p.radius + 0.18f,
                                damage = p.damage,
                                baseKnockback = p.knockback,
                                knockbackAngleDeg = p.knockbackAngleDeg,
                                facingDir = dir,
                                hitStunSeconds = p.hitStunSeconds,
                                hitStopSeconds = p.hitStopSeconds,
                                remainingSeconds = dt * 2f
                            )
                        )
                        effects.addImpactBurst(nextX, nextY, p.color)
                        iter.remove()
                        continue
                    }
                    ProjectileKind.HOOK -> {
                        val owner = fighters.firstOrNull { it.fighterId == p.ownerId }
                        if (owner != null) {
                            val dx = owner.rig.torso.position.x - hitFighter.rig.torso.position.x
                            val dy = owner.rig.torso.position.y - hitFighter.rig.torso.position.y
                            val dist = hypot(dx, dy).coerceAtLeast(0.01f)
                            hitFighter.rig.applyImpulseToTorso(
                                (dx / dist) * p.pullImpulse,
                                ((dy / dist) + 0.25f) * p.pullImpulse * 0.6f,
                                p.hitStunSeconds
                            )
                            effects.addImpactBurst(nextX, nextY, p.color)
                        }
                        iter.remove()
                        continue
                    }
                    ProjectileKind.BOMB -> {
                        // Bounce off fighter lightly; fuse still controls explosion
                        p.vx = -p.vx * 0.4f
                    }
                }
            }

            // Check terrain/wall hit via raycast
            val terrainHit = raycastTerrain(world, oldX, oldY, nextX, nextY)
            if (terrainHit != null) {
                when (p.kind) {
                    ProjectileKind.ARROW -> {
                        effects.addImpactBurst(terrainHit.x, terrainHit.y, p.color)
                        iter.remove()
                        continue
                    }
                    ProjectileKind.BOMB -> {
                        p.x = terrainHit.x
                        p.y = terrainHit.y + p.radius * 0.5f
                        p.vy = kotlin.math.abs(p.vy) * 0.42f
                        p.vx *= 0.65f
                        continue
                    }
                    ProjectileKind.HOOK -> {
                        val owner = fighters.firstOrNull { it.fighterId == p.ownerId }
                        if (owner != null) {
                            val dx = terrainHit.x - owner.rig.torso.position.x
                            val dy = terrainHit.y - owner.rig.torso.position.y
                            val dist = hypot(dx, dy).coerceAtLeast(0.01f)
                            owner.rig.torso.applyLinearImpulse(
                                (dx / dist) * p.grappleImpulse,
                                ((dy / dist) + 0.2f) * p.grappleImpulse * 0.7f,
                                owner.rig.torso.worldCenter.x,
                                owner.rig.torso.worldCenter.y,
                                true
                            )
                            effects.addImpactBurst(terrainHit.x, terrainHit.y, p.color)
                        }
                        iter.remove()
                        continue
                    }
                }
            }

            p.x = nextX
            p.y = nextY
        }
    }

    private fun findFighterHit(
        p: Projectile,
        x: Float,
        y: Float,
        fighters: List<FighterController>
    ): FighterController? {
        for (f in fighters) {
            if (f.fighterId == p.ownerId) continue
            if (f.hurtbox.isDefeated || f.rig.state == RagdollState.OOB) continue
            for (body in f.rig.allBodies) {
                if (hypot(body.position.x - x, body.position.y - y) <= p.radius + 0.24f) {
                    return f
                }
            }
        }
        return null
    }

    private fun raycastTerrain(world: World, x1: Float, y1: Float, x2: Float, y2: Float): Vector2? {
        if (hypot(x2 - x1, y2 - y1) < 0.0001f) return null
        rayStart.set(x1, y1)
        rayEnd.set(x2, y2)
        var hitPoint: Vector2? = null
        var closest = 1f
        world.rayCast({ fixture, point, _, fraction ->
            if (fixture.filterData.groupIndex < 0 || fixture.isSensor) return@rayCast -1f
            if (fraction < closest) {
                closest = fraction
                hitPoint = Vector2(point)
            }
            fraction
        }, rayStart, rayEnd)
        return hitPoint
    }

    fun render(shapeRenderer: ShapeRenderer, fighters: List<FighterController>) {
        if (projectiles.isEmpty()) return

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        for (p in projectiles) {
            shapeRenderer.color = p.color
            when (p.kind) {
                ProjectileKind.BOMB -> shapeRenderer.circle(p.x, p.y, p.radius, 16)
                ProjectileKind.ARROW -> shapeRenderer.circle(p.x, p.y, p.radius * 0.7f, 10)
                ProjectileKind.HOOK -> shapeRenderer.circle(p.x, p.y, p.radius * 0.85f, 12)
            }
        }
        shapeRenderer.end()

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line)
        for (p in projectiles) {
            shapeRenderer.color = p.color
            if (p.kind == ProjectileKind.ARROW) {
                val len = hypot(p.vx, p.vy).coerceAtLeast(0.01f)
                shapeRenderer.line(p.x, p.y, p.x - (p.vx / len) * 0.65f, p.y - (p.vy / len) * 0.65f)
            } else if (p.kind == ProjectileKind.HOOK) {
                val owner = fighters.firstOrNull { it.fighterId == p.ownerId }
                if (owner != null) {
                    val hand = owner.rig.forearmR.position
                    shapeRenderer.line(hand.x, hand.y, p.x, p.y)
                }
            }
        }
        shapeRenderer.end()
    }

    fun clear() {
        projectiles.clear()
    }
}
