package com.stickclasharena.weapons

import com.badlogic.gdx.math.Vector2
import com.stickclasharena.combat.CombatEvent
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.Projectile
import com.stickclasharena.combat.ProjectileKind
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.data.WeaponDefinition

abstract class BaseWeapon(override val definition: WeaponDefinition) : Weapon {
    protected var cooldownTimer: Float = 0f

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        if (cooldownTimer > 0f) {
            cooldownTimer = (cooldownTimer - dt).coerceAtLeast(0f)
        }
    }

    override fun onHit(ctx: WeaponContext, target: HurtboxComponent, hitEvent: CombatEvent.HitEvent) {
        ctx.effects.addImpactBurst(hitEvent.hitX, hitEvent.hitY, weaponColor)
    }

    override fun reset() {
        cooldownTimer = 0f
    }

    protected fun spawnMeleeHitbox(
        ctx: WeaponContext,
        reach: Float = definition.range,
        radius: Float = definition.hitboxRadius,
        damage: Float = definition.damage,
        knockback: Float = definition.knockback
    ) {
        val owner = ctx.owner
        val pos = owner.rig.torso.position
        val hx = pos.x + owner.facingDir * reach * owner.rangeMultiplier
        val hy = pos.y + 0.15f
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
}

class SwordWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)

        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        ctx.effects.addTrail(
            pos.x + dir * 0.4f, pos.y + 0.7f,
            pos.x + dir * definition.range, pos.y - 0.3f,
            weaponColor, definition.trailDuration
        )
        val impulse = definition.specialFloat("swingImpulse", 16f)
        ctx.owner.rig.forearmR.applyLinearImpulse(Vector2(dir * impulse, -impulse * 0.25f), ctx.owner.rig.forearmR.worldCenter, true)
    }
}

class HammerWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)

        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val slamX = pos.x + dir * definition.range
        val slamY = pos.y - 0.55f

        ctx.effects.addTrail(
            pos.x + dir * 0.3f, pos.y + 0.9f,
            slamX, slamY,
            weaponColor, definition.trailDuration
        )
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

class SpearWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)

        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        ctx.effects.addTrail(
            pos.x + dir * 0.3f, pos.y + 0.15f,
            pos.x + dir * definition.range, pos.y + 0.15f,
            weaponColor, definition.trailDuration
        )
        val impulse = definition.specialFloat("thrustImpulse", 18f)
        ctx.owner.rig.forearmR.applyLinearImpulse(Vector2(dir * impulse, 0f), ctx.owner.rig.forearmR.worldCenter, true)
    }
}

class BowWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    private val maxAmmo = definition.specialFloat("maxAmmo", 5f).toInt()
    private val ammoRegenSeconds = definition.specialFloat("ammoRegenSeconds", 1.6f)
    private val minSpeed = definition.specialFloat("minArrowSpeed", 14f)
    private val maxSpeed = definition.specialFloat("maxArrowSpeed", 28f)
    private val maxCharge = definition.specialFloat("maxChargeSeconds", 0.75f)
    private val gravityScale = definition.specialFloat("gravityScale", 0.55f)

    var ammo: Int = maxAmmo
        private set
    private var regenTimer: Float = 0f
    private var charging: Boolean = false
    private var chargeTime: Float = 0f

    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f || ammo <= 0) return
        charging = true
        chargeTime = 0f
    }

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        super.onUpdate(ctx, dt, input)
        if (ammo < maxAmmo) {
            regenTimer += dt
            if (regenTimer >= ammoRegenSeconds) {
                regenTimer -= ammoRegenSeconds
                ammo++
            }
        } else {
            regenTimer = 0f
        }

        if (charging) {
            if (input.attackHeld) {
                chargeTime = (chargeTime + dt).coerceAtMost(maxCharge)
            } else {
                fireArrow(ctx)
                charging = false
                chargeTime = 0f
            }
        }
    }

    private fun fireArrow(ctx: WeaponContext) {
        if (ammo <= 0) return
        ammo--
        cooldownTimer = definition.cooldown
        val ratio = (chargeTime / maxCharge).coerceIn(0f, 1f)
        val speed = minSpeed + (maxSpeed - minSpeed) * ratio
        val dir = ctx.owner.facingDir
        val pos = ctx.owner.rig.torso.position

        ctx.projectileManager.spawn(
            Projectile(
                kind = ProjectileKind.ARROW,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.7f,
                y = pos.y + 0.25f,
                vx = dir * speed,
                vy = 1.8f + ratio * 2.5f,
                radius = definition.hitboxRadius,
                gravityScale = gravityScale,
                lifeSeconds = definition.activeSeconds,
                maxRange = 40f,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * (0.85f + 0.45f * ratio) * ctx.owner.atkMultiplier,
                knockback = definition.knockback * (0.8f + 0.4f * ratio),
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor
            )
        )
    }

    override fun reset() {
        super.reset()
        ammo = maxAmmo
        regenTimer = 0f
        charging = false
        chargeTime = 0f
    }
}

class ShieldWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    private val dmgRed = definition.specialFloat("blockDamageReduction", 0.85f)
    private val kbRed = definition.specialFloat("blockKnockbackReduction", 0.75f)

    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        spawnMeleeHitbox(ctx)
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        ctx.effects.addTrail(
            pos.x + dir * 0.4f, pos.y + 0.35f,
            pos.x + dir * definition.range, pos.y + 0.35f,
            weaponColor, definition.trailDuration
        )
    }

    override fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState) {
        super.onUpdate(ctx, dt, input)
        val hb = ctx.owner.hurtbox
        hb.isBlocking = input.attackHeld && cooldownTimer <= 0f
        hb.blockDamageReduction = dmgRed
        hb.blockKnockbackReduction = kbRed
    }
}

class BombWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val dir = ctx.owner.facingDir
        val pos = ctx.owner.rig.torso.position

        ctx.projectileManager.spawn(
            Projectile(
                kind = ProjectileKind.BOMB,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.6f,
                y = pos.y + 0.4f,
                vx = dir * definition.specialFloat("throwSpeedX", 11.5f),
                vy = definition.specialFloat("throwSpeedY", 8.5f),
                radius = definition.hitboxRadius,
                gravityScale = definition.specialFloat("gravityScale", 0.85f),
                lifeSeconds = definition.specialFloat("fuseSeconds", 1.25f),
                maxRange = 40f,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * ctx.owner.atkMultiplier,
                knockback = definition.knockback,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor,
                explosionRadius = definition.specialFloat("explosionRadius", 3.4f),
                minFalloffMultiplier = definition.specialFloat("minFalloffMultiplier", 0.25f)
            )
        )
    }
}

class HookWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val dir = ctx.owner.facingDir
        val pos = ctx.owner.rig.torso.position
        val speed = definition.specialFloat("hookSpeed", 22f)

        ctx.projectileManager.spawn(
            Projectile(
                kind = ProjectileKind.HOOK,
                ownerId = ctx.owner.fighterId,
                x = pos.x + dir * 0.6f,
                y = pos.y + 0.25f,
                vx = dir * speed,
                vy = 1.5f,
                radius = definition.hitboxRadius,
                gravityScale = 0.05f,
                lifeSeconds = definition.activeSeconds,
                maxRange = definition.range,
                startX = pos.x,
                startY = pos.y,
                damage = definition.damage * ctx.owner.atkMultiplier,
                knockback = definition.knockback,
                knockbackAngleDeg = definition.knockbackAngleDeg,
                hitStunSeconds = definition.hitStunSeconds,
                hitStopSeconds = definition.hitStopSeconds,
                color = weaponColor,
                pullImpulse = definition.specialFloat("pullImpulse", 115f),
                grappleImpulse = definition.specialFloat("grappleImpulse", 125f)
            )
        )
    }
}

class LightningWandWeapon(definition: WeaponDefinition) : BaseWeapon(definition) {
    override fun onAttack(ctx: WeaponContext, input: FighterInputState) {
        if (cooldownTimer > 0f) return
        cooldownTimer = definition.cooldown
        val pos = ctx.owner.rig.torso.position
        val dir = ctx.owner.facingDir
        val endX = pos.x + dir * definition.range
        val endY = pos.y + 0.15f

        // Hitbox covers mid-to-end of bolt
        spawnMeleeHitbox(ctx, reach = definition.range * 0.65f, radius = definition.hitboxRadius)
        spawnMeleeHitbox(ctx, reach = definition.range * 0.95f, radius = definition.hitboxRadius)

        ctx.effects.addLightningBolt(
            pos.x + dir * 0.5f, pos.y + 0.25f,
            endX, endY,
            definition.specialFloat("boltSegments", 6f).toInt(),
            weaponColor,
            definition.trailDuration
        )
    }
}
