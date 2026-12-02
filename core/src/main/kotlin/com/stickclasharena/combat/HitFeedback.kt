package com.stickclasharena.combat

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2

class HitStopController {
    private var remainingSeconds: Float = 0f

    val isFrozen: Boolean get() = remainingSeconds > 0f

    fun trigger(durationSeconds: Float) {
        if (durationSeconds > remainingSeconds) {
            remainingSeconds = durationSeconds
        }
    }

    fun update(dt: Float): Boolean {
        if (remainingSeconds > 0f) {
            remainingSeconds = (remainingSeconds - dt).coerceAtLeast(0f)
            return true
        }
        return false
    }

    fun reset() {
        remainingSeconds = 0f
    }
}

class ScreenShakeController(private val globalScale: Float) {
    private var duration: Float = 0f
    private var totalDuration: Float = 0f
    private var intensity: Float = 0f
    val offset = Vector2()

    fun trigger(intensity: Float, durationSeconds: Float) {
        val scaled = intensity * globalScale
        if (scaled >= this.intensity || durationSeconds > this.duration) {
            this.intensity = scaled
            this.duration = durationSeconds
            this.totalDuration = durationSeconds
        }
    }

    fun update(dt: Float) {
        if (duration <= 0f || totalDuration <= 0f) {
            offset.setZero()
            intensity = 0f
            return
        }
        duration = (duration - dt).coerceAtLeast(0f)
        val decay = duration / totalDuration
        val currentMag = intensity * decay
        offset.set(
            MathUtils.random(-currentMag, currentMag),
            MathUtils.random(-currentMag, currentMag)
        )
    }

    fun reset() {
        duration = 0f
        totalDuration = 0f
        intensity = 0f
        offset.setZero()
    }
}
