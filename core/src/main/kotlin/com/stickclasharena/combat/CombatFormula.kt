package com.stickclasharena.combat

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2

/**
 * Pure combat math functions for damage and remaining-HP-scaled knockback.
 */
object CombatFormula {
    fun calculateDamage(baseDamage: Float, atkMultiplier: Float = 1f): Float {
        return (baseDamage * atkMultiplier).coerceAtLeast(0f)
    }

    /**
     * Scales knockback inversely with remaining HP percentage:
     * 100% HP -> minScale, 0% HP -> maxScale.
     */
    fun calculateKnockbackMultiplier(
        remainingHp: Float,
        maxHp: Float,
        minScale: Float,
        maxScale: Float
    ): Float {
        if (maxHp <= 0f) return maxScale
        val hpRatio = (remainingHp / maxHp).coerceIn(0f, 1f)
        val missingRatio = 1f - hpRatio
        return minScale + (maxScale - minScale) * missingRatio
    }

    fun calculateKnockbackVector(
        baseKnockback: Float,
        angleDeg: Float,
        facingDir: Float,
        remainingHp: Float,
        maxHp: Float,
        minScale: Float,
        maxScale: Float,
        globalKnockbackScale: Float
    ): Vector2 {
        val hpMultiplier = calculateKnockbackMultiplier(remainingHp, maxHp, minScale, maxScale)
        val magnitude = baseKnockback * hpMultiplier * globalKnockbackScale
        val rad = angleDeg * MathUtils.degreesToRadians
        val dirSign = if (facingDir >= 0f) 1f else -1f
        return Vector2(
            MathUtils.cos(rad) * magnitude * dirSign,
            MathUtils.sin(rad) * magnitude
        )
    }
}
