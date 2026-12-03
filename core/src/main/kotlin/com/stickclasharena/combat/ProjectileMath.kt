package com.stickclasharena.combat

import kotlin.math.hypot

data class ExplosionSample(
    val damage: Float,
    val knockbackX: Float,
    val knockbackY: Float,
    val falloffMultiplier: Float
)

/**
 * Pure projectile integration and radial explosion falloff math.
 */
object ProjectileMath {
    fun stepVelocityY(vy: Float, gravityY: Float, gravityScale: Float, dt: Float): Float {
        return vy + gravityY * gravityScale * dt
    }

    fun stepPosition(pos: Float, vel: Float, dt: Float): Float {
        return pos + vel * dt
    }

    fun calculateExplosionFalloff(
        epicenterX: Float,
        epicenterY: Float,
        targetX: Float,
        targetY: Float,
        radius: Float,
        maxDamage: Float,
        maxKnockback: Float,
        minFalloffMultiplier: Float
    ): ExplosionSample? {
        if (radius <= 0f) return null
        val dx = targetX - epicenterX
        val dy = targetY - epicenterY
        val dist = hypot(dx, dy)
        if (dist > radius) return null

        val normalized = (1f - dist / radius).coerceIn(0f, 1f)
        val multiplier = minFalloffMultiplier + (1f - minFalloffMultiplier) * normalized

        val dirX: Float
        val dirY: Float
        if (dist > 0.0001f) {
            dirX = dx / dist
            dirY = (dy / dist + 0.35f).coerceAtMost(1f)
        } else {
            dirX = 0f
            dirY = 1f
        }
        val len = hypot(dirX, dirY).coerceAtLeast(0.0001f)
        val nx = dirX / len
        val ny = dirY / len
        val kbMag = maxKnockback * multiplier

        return ExplosionSample(
            damage = maxDamage * multiplier,
            knockbackX = nx * kbMag,
            knockbackY = ny * kbMag,
            falloffMultiplier = multiplier
        )
    }

    fun stepReturningVelocity(
        px: Float,
        py: Float,
        ownerX: Float,
        ownerY: Float,
        vx: Float,
        vy: Float,
        returnSpeed: Float,
        dt: Float
    ): Pair<Float, Float> {
        val dx = ownerX - px
        val dy = ownerY - py
        val dist = hypot(dx, dy).coerceAtLeast(0.01f)
        val desiredVx = (dx / dist) * returnSpeed
        val desiredVy = (dy / dist) * returnSpeed
        val blend = (dt * 6f).coerceIn(0f, 1f)
        return (vx + (desiredVx - vx) * blend) to (vy + (desiredVy - vy) * blend)
    }

    fun stepBounceY(vy: Float, restitution: Float): Float = kotlin.math.abs(vy) * restitution.coerceIn(0.1f, 1.0f)

    fun calculateChainMomentum(vx: Float, vy: Float, baseDamage: Float, momentumScale: Float): Float {
        val speed = hypot(vx, vy)
        return baseDamage * (1f + speed * momentumScale).coerceIn(0.6f, 2.2f)
    }
}
