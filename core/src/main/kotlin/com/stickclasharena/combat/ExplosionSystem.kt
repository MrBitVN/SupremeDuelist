package com.stickclasharena.combat

import com.badlogic.gdx.graphics.Color
import com.stickclasharena.data.CombatConfig
import com.stickclasharena.physics.RagdollState

/**
 * Triggers radial AoE explosions with distance falloff, hit-stop, and screen shake.
 */
class ExplosionSystem(
    private val combatConfig: CombatConfig,
    private val eventBus: CombatEventBus,
    private val hitStop: HitStopController,
    private val screenShake: ScreenShakeController,
    private val effects: CombatEffectManager
) {
    fun explode(
        attackerId: Int,
        x: Float,
        y: Float,
        radius: Float,
        maxDamage: Float,
        maxKnockback: Float,
        minFalloffMultiplier: Float,
        hitStunSeconds: Float,
        hitStopSeconds: Float,
        color: Color,
        hurtboxes: List<HurtboxComponent>
    ) {
        effects.addExplosionRing(x, y, radius, color)
        hitStop.trigger(hitStopSeconds)
        screenShake.trigger(combatConfig.screenShakeIntensity * 1.4f, combatConfig.screenShakeDuration * 1.3f)

        for (target in hurtboxes) {
            if (target.isDefeated || target.rig.state == RagdollState.OOB || target.isInvulnerable) continue
            val pos = target.rig.torso.position
            val sample = ProjectileMath.calculateExplosionFalloff(
                epicenterX = x,
                epicenterY = y,
                targetX = pos.x,
                targetY = pos.y,
                radius = radius,
                maxDamage = maxDamage,
                maxKnockback = maxKnockback,
                minFalloffMultiplier = minFalloffMultiplier
            ) ?: continue

            val damage = CombatFormula.calculateDamage(sample.damage)
            target.hp = (target.hp - damage).coerceAtLeast(0f)
            target.lastAttackerId = attackerId

            val hpScale = CombatFormula.calculateKnockbackMultiplier(
                target.hp,
                target.maxHp,
                combatConfig.knockbackHpMinScale,
                combatConfig.knockbackHpMaxScale
            )
            val kbX = sample.knockbackX * hpScale * combatConfig.knockbackScale
            val kbY = sample.knockbackY * hpScale * combatConfig.knockbackScale

            val appliedStun = target.applyStunWithCap(hitStunSeconds, combatConfig)
            target.rig.applyImpulseToTorso(kbX, kbY, appliedStun)

            eventBus.publish(
                CombatEvent.HitEvent(
                    attackerId = attackerId,
                    targetId = target.fighterId,
                    damage = damage,
                    knockbackX = kbX,
                    knockbackY = kbY,
                    targetRemainingHp = target.hp,
                    hitX = pos.x,
                    hitY = pos.y
                )
            )

            if (target.isDefeated) {
                target.rig.state = RagdollState.KO
                eventBus.publish(CombatEvent.KOEvent(target.fighterId, attackerId, KOCause.HP_ZERO))
                eventBus.publish(CombatEvent.RoundEndEvent(attackerId, target.fighterId, KOCause.HP_ZERO))
            }
        }
    }
}
