package com.stickclasharena.combat

import com.stickclasharena.data.CombatConfig
import com.stickclasharena.physics.RagdollState
import kotlin.math.hypot

/**
 * Resolves active hitboxes against target hurtboxes, applies damage, HP-scaled knockback,
 * hit-stun, hit-stop, screen shake, and publishes CombatEvents.
 */
class CombatResolver(
    private val config: CombatConfig,
    private val eventBus: CombatEventBus,
    private val hitStop: HitStopController,
    private val screenShake: ScreenShakeController
) {
    fun resolve(
        hitboxes: MutableList<HitboxComponent>,
        hurtboxes: List<HurtboxComponent>,
        dt: Float
    ) {
        val iterator = hitboxes.iterator()
        while (iterator.hasNext()) {
            val hitbox = iterator.next()
            for (target in hurtboxes) {
                if (target.fighterId == hitbox.attackerId) continue
                if (target.isDefeated || target.rig.state == RagdollState.OOB) continue
                if (target.isInvulnerable) continue
                if (hitbox.alreadyHitFighterIds.contains(target.fighterId)) continue

                if (overlapsAnyBody(hitbox, target)) {
                    hitbox.alreadyHitFighterIds.add(target.fighterId)
                    applyHit(hitbox, target)
                }
            }
            hitbox.remainingSeconds -= dt
            if (hitbox.isExpired()) {
                iterator.remove()
            }
        }
    }

    private fun overlapsAnyBody(hitbox: HitboxComponent, target: HurtboxComponent): Boolean {
        val hitRadiusWithMargin = hitbox.radius + 0.22f
        for (body in target.rig.allBodies) {
            val pos = body.position
            val dist = hypot(pos.x - hitbox.centerX, pos.y - hitbox.centerY)
            if (dist <= hitRadiusWithMargin) {
                return true
            }
        }
        return false
    }

    private fun applyHit(hitbox: HitboxComponent, target: HurtboxComponent) {
        val isFrontalBlock = target.isBlocking && (hitbox.facingDir * target.facingDir < 0f)
        val dmgMult = (if (isFrontalBlock) (1f - target.blockDamageReduction) else 1f) * (1f - target.armorReduction).coerceIn(0f, 1f)
        val kbMult = if (isFrontalBlock) (1f - target.blockKnockbackReduction) else 1f

        val damage = CombatFormula.calculateDamage(hitbox.damage * dmgMult)
        target.hp = (target.hp - damage).coerceAtLeast(0f)
        target.lastAttackerId = hitbox.attackerId

        val knockback = CombatFormula.calculateKnockbackVector(
            baseKnockback = hitbox.baseKnockback * kbMult * hitbox.knockbackMultiplier,
            angleDeg = hitbox.knockbackAngleDeg,
            facingDir = hitbox.facingDir,
            remainingHp = target.hp,
            maxHp = target.maxHp,
            minScale = config.knockbackHpMinScale,
            maxScale = config.knockbackHpMaxScale,
            globalKnockbackScale = config.knockbackScale
        )

        val appliedStun = if (isFrontalBlock) {
            0f
        } else {
            target.applyStunWithCap(hitbox.hitStunSeconds, config)
        }
        target.rig.applyImpulseToTorso(knockback.x, knockback.y, appliedStun)
        hitStop.trigger(hitbox.hitStopSeconds)
        screenShake.trigger(config.screenShakeIntensity, config.screenShakeDuration)

        eventBus.publish(
            CombatEvent.HitEvent(
                attackerId = hitbox.attackerId,
                targetId = target.fighterId,
                damage = damage,
                knockbackX = knockback.x,
                knockbackY = knockback.y,
                targetRemainingHp = target.hp,
                hitX = hitbox.centerX,
                hitY = hitbox.centerY
            )
        )

        if (target.isDefeated) {
            target.rig.state = RagdollState.KO
            eventBus.publish(
                CombatEvent.KOEvent(
                    victimId = target.fighterId,
                    attackerId = hitbox.attackerId,
                    cause = KOCause.HP_ZERO
                )
            )
            eventBus.publish(
                CombatEvent.RoundEndEvent(
                    winnerId = hitbox.attackerId,
                    loserId = target.fighterId,
                    cause = KOCause.HP_ZERO
                )
            )
        }
    }
}
