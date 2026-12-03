package com.stickclasharena.weapons

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.stickclasharena.combat.CombatEvent
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.Projectile
import com.stickclasharena.combat.ProjectileKind
import com.stickclasharena.combat.ProjectileMath
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.data.WeaponDefinition
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

abstract class BaseWeapon(override val definition: WeaponDefinition) : Weapon {
    protected var cooldownTimer: Float = 0f

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        if (cooldownTimer > 0f) {
            cooldownTimer = (cooldownTimer - dt).coerceAtLeast(0f)
        }
    }

    override fun onHit(ctx: WeaponContext, target: HurtboxComponent, hitEvent: CombatEvent.HitEvent) {
        ctx.effects.addImpactBurst(hitEvent.hitX, hitEvent.hitY, weaponColor)
        val drag = definition.specialFloat("dragImpulse", 0f)
        if (drag != 0f) {
            val ownerX = ctx.owner.rig.torso.position.x
            val dirToOwner = if (ownerX >= hitEvent.hitX) 1f else -1f
            target.rig.torso.applyLinearImpulse(dirToOwner * kotlin.math.abs(drag), 4f, target.rig.torso.worldCenter.x, target.rig.torso.worldCenter.y, true)
        }
    }

    override fun reset() {
        cooldownTimer = 0f
    }

    protected fun spawnMeleeHitbox(
        ctx: WeaponContext,
        reach: Float = definition.range,
        radius: Float = definition.hitboxRadius,
        damage: Float = definition.damage,
        knockback: Float = definition.knockback,
        offsetY: Float = 0.15f
    ) {
        val owner = ctx.owner
        val pos = owner.rig.torso.position
        val hx = pos.x + owner.facingDir * reach * owner.rangeMultiplier
        val hy = pos.y + offsetY
        ctx.activeHitboxes.add(
            HitboxComponent(
                attackerId = owner.fighterId,
                centerX = hx,
                centerY = hy,
                radius = radius,
                damage = damage * owner.atkMultiplier,
                baseKnockback = knockback,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                facingDir = owner.facingDir,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                remainingSeconds = definition.activeSeconds,
                knockbackMultiplier = owner.knockbackMultiplier
            )
        )
    }

    protected fun addSwingTrail(ctx: WeaponContext, startOffsetX: Float = 0.35f, startOffsetY: Float = 0.7f, endOffsetY: Float = -0.3f) {
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        ctx.effects.addTrail(
            pos.x + dir * startOffsetX, pos.y + startOffsetY,
            pos.x + dir * definition.range, pos.y + endOffsetY,
            weaponColor, definition.trailDuration
        )
    }
}

/** Handles Sword, Katana (2-hit combo), Axe, Scythe (drag), Nunchucks (3-hit), Boxing Gloves, Boots (jump boost), Guitar (soundwave). */
class MeleeSwingWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    private var pendingComboHits = 0
    private var comboTimer = 0f

    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        executeSwing(ctx)
        val totalHits = definition.specialFloat("comboHits", 1f).toInt()
        if (totalHits > 1) {
            pendingComboHits = totalHits - 1
            comboTimer = definition.specialFloat("comboDelay", 0.12f)
        }
        val jumpBoost = definition.specialFloat("jumpBoostImpulse", 0f)
        if (jumpBoost > 0f) {
            ctx.owner.rig.torso.applyLinearImpulse(ctx.owner.facingDir * 4f, jumpBoost * ctx.owner.rig.torso.mass, ctx.owner.rig.torso.worldCenter.x, ctx.owner.rig.torso.worldCenter.y, true)
        }
        val waveRadius = definition.specialFloat("soundwaveRadius", 0f)
        if (waveRadius > 0f) {
            val pos = ctx.owner.rig.torso.position
            ctx.explosionSystem.explode(
                attackerId = ctx.owner.fighterId,
                x = pos.x + ctx.owner.facingDir * 0.8f,
                y = pos.y,
                radius = waveRadius,
                maxDamage = definition.damage * 0.45f * ctx.owner.atkMultiplier,
                maxKnockback = definition.specialFloat("soundwaveKnockback", 55f),
                minFalloffMultiplier = 0.4f,
                hitStunSeconds = definition.hitStunSeconds * 0.6f,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor,
                hurtboxes = ctx.allHurtboxes().filter { it.fighterId != ctx.owner.fighterId }
            )
        }
    }

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        super.onUpdate(ctx, dt, input)
        if (pendingComboHits > 0) {
            comboTimer -= dt
            if (comboTimer <= 0f) {
                pendingComboHits--
                comboTimer = definition.specialFloat("comboDelay", 0.12f)
                executeSwing(ctx)
            }
        }
    }

    private fun executeSwing(ctx: WeaponContext) {
        spawnMeleeHitbox(ctx)
        addSwingTrail(ctx)
        val dir = ctx.owner.facingDir
        val impulse = definition.specialFloat("swingImpulse", 16f)
        ctx.owner.rig.forearmR.applyLinearImpulse(Vector2(dir * impulse, -impulse * 0.25f), ctx.owner.rig.forearmR.worldCenter, true)
    }

    override fun reset() {
        super.reset()
        pendingComboHits = 0
        comboTimer = 0f
    }
}

/** Handles Rapier, Dagger, and Lance (thrust + charge dash). */
class ThrustWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)
        addSwingTrail(ctx, startOffsetX = 0.25f, startOffsetY = 0.18f, endOffsetY = 0.18f)

        val dir = ctx.owner.facingDir
        val impulse = definition.specialFloat("thrustImpulse", 18f)
        ctx.owner.rig.forearmR.applyLinearImpulse(Vector2(dir * impulse, 0f), ctx.owner.rig.forearmR.worldCenter, true)
        val charge = definition.specialFloat("chargeImpulse", 0f)
        if (charge > 0f) {
            ctx.owner.rig.torso.applyLinearImpulse(Vector2(dir * charge, 1.5f), ctx.owner.rig.torso.worldCenter, true)
        }
    }
}

/** Handles Hammer and Anchor (heavy overhead slam + ground shockwave). */
class HeavySlamWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)

        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val slamX = pos.x + dir * definition.range
        val slamY = pos.y - 0.55f
        addSwingTrail(ctx, startOffsetX = 0.3f, startOffsetY = 0.9f, endOffsetY = -0.55f)

        val impulse = definition.specialFloat("swingImpulse", 24f)
        ctx.owner.rig.forearmR.applyLinearImpulse(Vector2(dir * impulse, -impulse * 0.5f), ctx.owner.rig.forearmR.worldCenter, true)

        if (ctx.owner.isGrounded) {
            ctx.explosionSystem.explode(
                attackerId = ctx.owner.fighterId,
                x = slamX,
                y = slamY,
                radius = definition.specialFloat("shockwaveRadius", 2.8f),
                maxDamage = definition.specialFloat("shockwaveDamage", 12f) * ctx.owner.atkMultiplier,
                maxKnockback = definition.specialFloat("shockwaveKnockback", 75f),
                minFalloffMultiplier = 0.35f,
                hitStunSeconds = definition.hitStunSeconds * 0.65f,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor,
                hurtboxes = ctx.allHurtboxes().filter { it.fighterId != ctx.owner.fighterId }
            )
        }
    }
}

/** Handles Flail (chained ball driven by momentum). */
class ChainFlailWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    var ballX = 0f
    var ballY = 0f
    private var ballVx = 0f
    private var ballVy = 0f
    private var initialized = false

    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val dir = ctx.owner.facingDir
        ballVx += dir * 18f
        ballVy += 8f
        val scaledDamage = ProjectileMath.calculateChainMomentum(ballVx, ballVy, definition.damage, definition.specialFloat("momentumScale", 0.08f))
        spawnMeleeHitbox(ctx, damage = scaledDamage)
        addSwingTrail(ctx)
    }

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        super.onUpdate(ctx, dt, input)
        val hand = ctx.owner.rig.forearmR.position
        if (!initialized) {
            ballX = hand.x
            ballY = hand.y - 1f
            initialized = true
        }
        val chainLen = definition.specialFloat("chainLength", 1.9f)
        ballVy -= 18f * dt
        ballX += ballVx * dt
        ballY += ballVy * dt
        val dx = ballX - hand.x
        val dy = ballY - hand.y
        val dist = hypot(dx, dy).coerceAtLeast(0.001f)
        if (dist > chainLen) {
            val nx = dx / dist
            val ny = dy / dist
            ballX = hand.x + nx * chainLen
            ballY = hand.y + ny * chainLen
            val dot = ballVx * nx + ballVy * ny
            if (dot > 0f) {
                ballVx -= dot * nx * 1.15f
                ballVy -= dot * ny * 1.15f
            }
        }
        ballVx *= 0.985f
        ballVy *= 0.985f
    }

    override fun reset() {
        super.reset()
        initialized = false
        ballVx = 0f
        ballVy = 0f
    }
}

/** Handles Circular Saw (held spinning blade dealing continuous contact damage). */
class ContinuousSawWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    private var sawTimer = 0f

    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)
        addSwingTrail(ctx, startOffsetX = 0.5f, startOffsetY = 0.1f, endOffsetY = 0.1f)
    }

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        super.onUpdate(ctx, dt, input)
        if (input.attackHeld) {
            sawTimer -= dt
            if (sawTimer <= 0f) {
                sawTimer = definition.specialFloat("tickInterval", 0.14f)
                spawnMeleeHitbox(ctx)
                addSwingTrail(ctx, startOffsetX = 0.5f, startOffsetY = 0.15f, endOffsetY = -0.05f)
            }
        } else {
            sawTimer = 0f
        }
    }
}

/** Handles Bow and Scepter (charged shot with gravity / magic orb). */
class ChargedShotWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    private var ammo = definition.specialFloat("maxAmmo", 5f).toInt()
    private var regenTimer = 0f
    private var chargeSeconds = 0f
    private var wasHeld = false

    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f || ammo <= 0) return
        if (!input.attackHeld) fire(ctx, input, 0.45f)
    }

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        super.onUpdate(ctx, dt, input)
        val maxAmmo = definition.specialFloat("maxAmmo", 5f).toInt()
        if (ammo < maxAmmo) {
            regenTimer += dt
            val regenPeriod = definition.specialFloat("ammoRegenSeconds", 1.4f)
            if (regenTimer >= regenPeriod) {
                regenTimer -= regenPeriod
                ammo++
            }
        }
        if (input.attackHeld && cooldownTimer <= 0f && ammo > 0) {
            chargeSeconds = (chargeSeconds + dt).coerceAtMost(definition.specialFloat("maxChargeSeconds", 0.7f))
            wasHeld = true
        } else if (wasHeld && !input.attackHeld) {
            val ratio = (chargeSeconds / definition.specialFloat("maxChargeSeconds", 0.7f)).coerceIn(0.15f, 1f)
            fire(ctx, input, ratio)
            wasHeld = false
            chargeSeconds = 0f
        } else if (!input.attackHeld) {
            wasHeld = false
            chargeSeconds = 0f
        }
    }

    private fun fire(ctx: WeaponContext, input: FighterInputState, chargeRatio: Float) {
        ammo--
        cooldownTimer = definition.cooldown
        val dir = ctx.owner.facingDir
        val pos = ctx.owner.rig.torso.position
        val speed = MathUtils.lerp(definition.specialFloat("minArrowSpeed", 14f), definition.specialFloat("maxArrowSpeed", 28f), chargeRatio)
        val aimY = (input.aimY * 0.45f).coerceIn(-0.4f, 0.55f)
        val len = hypot(dir, aimY).coerceAtLeast(0.01f)
        ctx.projectileManager.spawn(
            Projectile(
                kind = ProjectileKind.ARROW,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.65f,
                y = pos.y + 0.35f,
                vx = (dir / len) * speed,
                vy = (aimY / len) * speed + 1.8f,
                radius = definition.hitboxRadius,
                gravityScale = definition.specialFloat("gravityScale", 0.55f),
                lifeSeconds = definition.activeSeconds,
                maxRange = 28f,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * (0.7f + 0.6f * chargeRatio) * ctx.owner.atkMultiplier,
                knockback = definition.knockback * (0.7f + 0.5f * chargeRatio) * ctx.owner.knockbackMultiplier,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor
            )
        )
        addSwingTrail(ctx, startOffsetX = 0.25f, startOffsetY = 0.35f, endOffsetY = 0.35f)
    }

    override fun reset() {
        super.reset()
        ammo = definition.specialFloat("maxAmmo", 5f).toInt()
        regenTimer = 0f
        chargeSeconds = 0f
        wasHeld = false
    }
}

/** Handles Gun (rapid fire + recoil) and Kunai (fan of small throws). */
class RapidFireWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val speed = definition.specialFloat("projectileSpeed", 24f)
        val count = definition.specialFloat("fanCount", 1f).toInt().coerceAtLeast(1)
        val spreadDeg = definition.specialFloat("fanSpreadDeg", 12f)
        val baseAngle = if (dir >= 0f) 0f else 180f

        for (i in 0 until count) {
            val offset = if (count == 1) 0f else (i - (count - 1) * 0.5f) * spreadDeg
            val rad = (baseAngle + offset) * MathUtils.degreesToRadians
            ctx.projectileManager.spawn(
                Projectile(
                    kind = ProjectileKind.ARROW,
                    ownerId = ctx.owner.fighterId,
                    x = pos.x + dir * 0.6f,
                    y = pos.y + 0.25f,
                    vx = cos(rad) * speed,
                    vy = sin(rad) * speed + input.aimY * 4f,
                    radius = definition.hitboxRadius,
                    gravityScale = 0.15f,
                    lifeSeconds = definition.activeSeconds,
                    maxRange = 22f,
                    startX = pos.x,
                    startY = pos.y,
                    damage = definition.damage * ctx.owner.atkMultiplier,
                    knockback = definition.knockback * ctx.owner.knockbackMultiplier,
                    knockbackAngleDeg = definition.knockbackAngleDeg,
                    hitStunSeconds = definition.hitStunSeconds,
                    hitStopSeconds = definition.hitStopSeconds,
                    color = weaponColor
                )
            )
        }
        val recoil = definition.specialFloat("recoilImpulse", 0f)
        if (recoil > 0f) {
            ctx.owner.rig.torso.applyLinearImpulse(-dir * recoil, 1f, ctx.owner.rig.torso.worldCenter.x, ctx.owner.rig.torso.worldCenter.y, true)
        }
        addSwingTrail(ctx, startOffsetX = 0.4f, startOffsetY = 0.25f, endOffsetY = 0.25f)
    }
}

/** Handles Boomerang (thrown, returns to owner). */
class ReturningProjectileWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val speed = definition.specialFloat("throwSpeed", 18f)
        ctx.projectileManager.spawn(
            Projectile(
                kind = ProjectileKind.BOOMERANG,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.65f,
                y = pos.y + 0.35f,
                vx = dir * speed,
                vy = 1.5f + input.aimY * 5f,
                radius = definition.hitboxRadius,
                gravityScale = 0.05f,
                lifeSeconds = definition.activeSeconds,
                maxRange = 26f,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * ctx.owner.atkMultiplier,
                knockback = definition.knockback * ctx.owner.knockbackMultiplier,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor,
                returnAfterSeconds = definition.specialFloat("returnTime", 0.55f)
            )
        )
        addSwingTrail(ctx)
    }
}

/** Handles Bomb (timed explosion), Snowball/Ice Cream (slow throw), and Football/Basketball (bouncing projectile). */
class ThrownProjectileWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val vx = dir * definition.specialFloat("throwSpeedX", 12f)
        val vy = definition.specialFloat("throwSpeedY", 7.5f) + input.aimY * 3f
        val bounces = definition.specialFloat("bounces", 0f).toInt()
        val slowDur = definition.specialFloat("slowDuration", 0f)
        val kind = when {
            bounces > 0 -> ProjectileKind.BOUNCING_BALL
            slowDur > 0f -> ProjectileKind.SLOW_THROW
            else -> ProjectileKind.BOMB
        }
        ctx.projectileManager.spawn(
            Projectile(
                kind = kind,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.6f,
                y = pos.y + 0.45f,
                vx = vx,
                vy = vy,
                radius = definition.hitboxRadius,
                gravityScale = definition.specialFloat("gravityScale", 0.85f),
                lifeSeconds = definition.specialFloat("fuseSeconds", definition.activeSeconds),
                maxRange = 30f,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * ctx.owner.atkMultiplier,
                knockback = definition.knockback * ctx.owner.knockbackMultiplier,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor,
                explosionRadius = definition.specialFloat("explosionRadius", 3.4f),
                minFalloffMultiplier = definition.specialFloat("minFalloffMultiplier", 0.25f),
                bouncesRemaining = bounces,
                restitution = definition.specialFloat("restitution", 0.82f),
                slowFactor = definition.specialFloat("slowFactor", 1f),
                slowDuration = slowDur
            )
        )
        addSwingTrail(ctx)
    }
}

/** Handles Energy Shield (blocks + reflects projectiles, shield bash) and Laptop (bash + blocks projectiles). */
class ShieldBlockWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)
        addSwingTrail(ctx, startOffsetX = 0.2f, startOffsetY = 0.4f, endOffsetY = -0.2f)
        ctx.owner.rig.torso.applyLinearImpulse(ctx.owner.facingDir * 14f, 0f, ctx.owner.rig.torso.worldCenter.x, ctx.owner.rig.torso.worldCenter.y, true)
    }

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        super.onUpdate(ctx, dt, input)
        val blocking = input.attackHeld || kotlin.math.abs(input.moveX) < 0.2f
        ctx.owner.hurtbox.isBlocking = blocking
        ctx.owner.hurtbox.blockDamageReduction = definition.specialFloat("blockDamageReduction", 0.85f)
        ctx.owner.hurtbox.blockKnockbackReduction = definition.specialFloat("blockKnockbackReduction", 0.75f)
        ctx.owner.reflectProjectiles = blocking && definition.specialFloat("reflectProjectiles", 0f) > 0.5f
    }
}

/** Handles Grapple (hook that pulls target or user). */
class GrappleWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val dir = ctx.owner.facingDir
        val pos = ctx.owner.rig.torso.position
        val speed = definition.specialFloat("hookSpeed", 22f)
        val aimY = (input.aimY * 0.5f).coerceIn(-0.4f, 0.6f)
        val len = hypot(dir, aimY).coerceAtLeast(0.01f)
        ctx.projectileManager.spawn(
            Projectile(
                kind = ProjectileKind.HOOK,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.6f,
                y = pos.y + 0.3f,
                vx = (dir / len) * speed,
                vy = (aimY / len) * speed,
                radius = definition.hitboxRadius,
                gravityScale = 0f,
                lifeSeconds = definition.activeSeconds,
                maxRange = definition.range,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * ctx.owner.atkMultiplier,
                knockback = definition.knockback * ctx.owner.knockbackMultiplier,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor,
                pullImpulse = definition.specialFloat("pullImpulse", 115f),
                grappleImpulse = definition.specialFloat("grappleImpulse", 125f)
            )
        )
        addSwingTrail(ctx)
    }
}

/** Handles Thunderbolt (lightning strike), Magnet (pull pulse), and Harp (push soundwave). */
class AreaPulseWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val mode = definition.specialFloat("pulseMode", 1f).toInt()

        when (mode) {
            2 -> { // Magnet pull pulse
                for (hb in ctx.allHurtboxes()) {
                    if (hb.fighterId == ctx.owner.fighterId) continue
                    val tx = hb.rig.torso.position.x
                    val ty = hb.rig.torso.position.y
                    if (hypot(tx - pos.x, ty - pos.y) <= definition.range) {
                        val pull = definition.specialFloat("pullImpulse", 110f)
                        val dx = pos.x - tx
                        val dy = pos.y - ty
                        val d = hypot(dx, dy).coerceAtLeast(0.1f)
                        hb.rig.applyImpulseToTorso((dx / d) * pull, ((dy / d) + 0.25f) * pull * 0.5f, definition.hitStunSeconds)
                    }
                }
                addSwingTrail(ctx, startOffsetX = 0.5f, startOffsetY = 0.2f, endOffsetY = 0.2f)
            }
            3 -> { // Harp outward push soundwave
                ctx.explosionSystem.explode(
                    attackerId = ctx.owner.fighterId,
                    x = pos.x + dir * 1.1f,
                    y = pos.y + 0.1f,
                    radius = definition.range,
                    maxDamage = definition.damage * ctx.owner.atkMultiplier,
                    maxKnockback = definition.specialFloat("pushImpulse", 80f),
                    minFalloffMultiplier = 0.35f,
                    hitStunSeconds = definition.hitStunSeconds,
                    hitStopSeconds = definition.hitStopSeconds,
                    color = weaponColor,
                    hurtboxes = ctx.allHurtboxes().filter { it.fighterId != ctx.owner.fighterId }
                )
                addSwingTrail(ctx)
            }
            else -> { // Thunderbolt lightning strike
                val step = definition.range / 3f
                for (i in 1..3) {
                    val bx = pos.x + dir * step * i
                    val by = pos.y + 0.2f
                    ctx.activeHitboxes.add(
                        HitboxComponent(
                            attackerId = ctx.owner.fighterId,
                            centerX = bx,
                            centerY = by,
                            radius = definition.hitboxRadius,
                            damage = definition.damage * ctx.owner.atkMultiplier,
                            baseKnockback = definition.knockback,
                            knockbackAngleDeg = definition.knockbackAngleDeg,
                            facingDir = dir,
                            hitStunSeconds = definition.hitStunSeconds,
                            hitStopSeconds = definition.hitStopSeconds,
                            remainingSeconds = definition.activeSeconds,
                            knockbackMultiplier = ctx.owner.knockbackMultiplier
                        )
                    )
                }
                ctx.effects.addTrail(pos.x + dir * 0.4f, pos.y + 0.4f, pos.x + dir * definition.range, pos.y + 0.2f, weaponColor, definition.trailDuration)
            }
        }
    }
}

/** Handles Warp Gun (shoots linked portal pair that fighters and projectiles pass through). */
class FieldEffectWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val speed = definition.specialFloat("projectileSpeed", 20f)
        ctx.projectileManager.spawn(
            Projectile(
                kind = ProjectileKind.PORTAL_SHOT,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.6f,
                y = pos.y + 0.3f,
                vx = dir * speed,
                vy = input.aimY * 6f,
                radius = definition.hitboxRadius,
                gravityScale = 0f,
                lifeSeconds = 0.45f,
                maxRange = definition.range,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * ctx.owner.atkMultiplier,
                knockback = definition.knockback,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor
            )
        )
        addSwingTrail(ctx)
    }
}
