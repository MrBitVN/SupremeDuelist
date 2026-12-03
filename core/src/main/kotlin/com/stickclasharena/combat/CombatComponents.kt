package com.stickclasharena.combat

import com.stickclasharena.data.CombatConfig
import com.stickclasharena.physics.RagdollRig

class HitboxComponent(
    val attackerId: Int,
    var centerX: Float,
    var centerY: Float,
    val radius: Float,
    val damage: Float,
    val baseKnockback: Float,
    val knockbackAngleDeg: Float,
    val facingDir: Float,
    val hitStunSeconds: Float,
    val hitStopSeconds: Float,
    var remainingSeconds: Float,
    val knockbackMultiplier: Float = 1f
) {
    val alreadyHitFighterIds = mutableSetOf<Int>()

    fun isExpired(): Boolean = remainingSeconds <= 0f
}

class HurtboxComponent(
    val fighterId: Int,
    val rig: RagdollRig,
    var maxHp: Float,
    var armorReduction: Float = 0f
) {
    var hp: Float = maxHp
    var lagHp: Float = maxHp
    var invulnerableTimer: Float = 0f
    var lastAttackerId: Int? = null

    var facingDir: Float = 1f
    var isBlocking: Boolean = false
    var blockDamageReduction: Float = 0f
    var blockKnockbackReduction: Float = 0f

    private var stunChainCount: Int = 0
    private var stunChainWindowTimer: Float = 0f
    var stunImmunityTimer: Float = 0f
        private set

    val isInvulnerable: Boolean get() = invulnerableTimer > 0f
    val isDefeated: Boolean get() = hp <= 0f

    fun applyStunWithCap(requestedStunSeconds: Float, config: CombatConfig): Float {
        if (requestedStunSeconds <= 0f || stunImmunityTimer > 0f) {
            return 0f
        }
        stunChainCount++
        stunChainWindowTimer = config.stunChainWindowSeconds
        if (stunChainCount >= config.maxConsecutiveStunChain) {
            stunImmunityTimer = config.stunImmunitySeconds
            stunChainCount = 0
            return 0f
        }
        return requestedStunSeconds
    }

    fun reset(newMaxHp: Float = maxHp) {
        hp = newMaxHp
        lagHp = newMaxHp
        invulnerableTimer = 0f
        lastAttackerId = null
        isBlocking = false
        stunChainCount = 0
        stunChainWindowTimer = 0f
        stunImmunityTimer = 0f
    }

    fun update(dt: Float) {
        if (lagHp > hp) {
            lagHp = (lagHp - (lagHp - hp) * (dt * 4.5f)).coerceAtLeast(hp)
            if (lagHp - hp < 0.2f) lagHp = hp
        } else {
            lagHp = hp
        }
        if (invulnerableTimer > 0f) {
            invulnerableTimer = (invulnerableTimer - dt).coerceAtLeast(0f)
        }
        if (stunImmunityTimer > 0f) {
            stunImmunityTimer = (stunImmunityTimer - dt).coerceAtLeast(0f)
        }
        if (stunChainWindowTimer > 0f) {
            stunChainWindowTimer = (stunChainWindowTimer - dt).coerceAtLeast(0f)
            if (stunChainWindowTimer <= 0f) {
                stunChainCount = 0
            }
        }
    }
}
