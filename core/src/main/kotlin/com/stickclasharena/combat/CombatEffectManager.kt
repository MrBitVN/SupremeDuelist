package com.stickclasharena.combat

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import kotlin.math.hypot

/**
 * Object-pooled visual effects manager with hard particle caps for low-end devices
 * and zero per-frame allocations during combat.
 */
class CombatEffectManager {
    companion object {
        const val MAX_TRAILS = 64
        const val MAX_RINGS = 32
        const val MAX_BOLTS = 16
        const val MAX_SPARKS = 48
    }

    private class TrailSlot {
        var active = false
        var x1 = 0f; var y1 = 0f; var x2 = 0f; var y2 = 0f
        val color = Color()
        var life = 0f; var maxLife = 1f
    }

    private class RingSlot {
        var active = false
        var x = 0f; var y = 0f; var maxRadius = 1f
        val color = Color()
        var life = 0f; var maxLife = 1f
    }

    private class BoltSlot {
        var active = false
        var x1 = 0f; var y1 = 0f; var x2 = 0f; var y2 = 0f
        var segments = 4
        val color = Color()
        var life = 0f; var maxLife = 1f
    }

    private class SparkSlot {
        var active = false
        var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
        val color = Color()
        var life = 0f; var maxLife = 0.25f
    }

    private val trails = Array(MAX_TRAILS) { TrailSlot() }
    private val rings = Array(MAX_RINGS) { RingSlot() }
    private val bolts = Array(MAX_BOLTS) { BoltSlot() }
    private val sparks = Array(MAX_SPARKS) { SparkSlot() }

    val activeEffectCount: Int
        get() = trails.count { it.active } + rings.count { it.active } +
            bolts.count { it.active } + sparks.count { it.active }

    fun addTrail(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, duration: Float) {
        val slot = trails.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x1 = x1; slot.y1 = y1; slot.x2 = x2; slot.y2 = y2
        slot.color.set(color)
        slot.life = duration
        slot.maxLife = duration.coerceAtLeast(0.01f)
    }

    fun addExplosionRing(x: Float, y: Float, maxRadius: Float, color: Color, duration: Float = 0.28f) {
        val slot = rings.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = x; slot.y = y; slot.maxRadius = maxRadius
        slot.color.set(color)
        slot.life = duration
        slot.maxLife = duration.coerceAtLeast(0.01f)
        addSparks(x, y, color, 8)
    }

    fun addImpactBurst(x: Float, y: Float, color: Color) {
        val slot = rings.firstOrNull { !it.active }
        if (slot != null) {
            slot.active = true
            slot.x = x; slot.y = y; slot.maxRadius = 0.75f
            slot.color.set(color)
            slot.life = 0.16f
            slot.maxLife = 0.16f
        }
        addSparks(x, y, color, 5)
    }

    private fun addSparks(x: Float, y: Float, color: Color, count: Int) {
        var spawned = 0
        for (slot in sparks) {
            if (slot.active) continue
            slot.active = true
            slot.x = x; slot.y = y
            val angle = MathUtils.random(0f, MathUtils.PI2)
            val spd = MathUtils.random(3f, 9f)
            slot.vx = MathUtils.cos(angle) * spd
            slot.vy = MathUtils.sin(angle) * spd
            slot.color.set(color)
            slot.life = 0.22f
            slot.maxLife = 0.22f
            spawned++
            if (spawned >= count) break
        }
    }

    fun addDust(x: Float, y: Float, dirX: Float = 0f) {
        var spawned = 0
        for (slot in sparks) {
            if (slot.active) continue
            slot.active = true
            slot.x = x + MathUtils.random(-0.25f, 0.25f)
            slot.y = y + MathUtils.random(0f, 0.12f)
            slot.vx = -dirX * MathUtils.random(1.5f, 4.0f) + MathUtils.random(-1.2f, 1.2f)
            slot.vy = MathUtils.random(0.8f, 2.4f)
            slot.color.set(0.85f, 0.88f, 0.94f, 0.75f)
            slot.life = 0.28f
            slot.maxLife = 0.28f
            spawned++
            if (spawned >= 5) break
        }
    }

    fun addLightningBolt(
        x1: Float, y1: Float, x2: Float, y2: Float,
        segments: Int, color: Color, duration: Float
    ) {
        val slot = bolts.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x1 = x1; slot.y1 = y1; slot.x2 = x2; slot.y2 = y2
        slot.segments = segments.coerceAtLeast(2)
        slot.color.set(color)
        slot.life = duration
        slot.maxLife = duration.coerceAtLeast(0.01f)
    }

    fun update(dt: Float) {
        for (t in trails) if (t.active) { t.life -= dt; if (t.life <= 0f) t.active = false }
        for (r in rings) if (r.active) { r.life -= dt; if (r.life <= 0f) r.active = false }
        for (b in bolts) if (b.active) { b.life -= dt; if (b.life <= 0f) b.active = false }
        for (s in sparks) if (s.active) {
            s.life -= dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            if (s.life <= 0f) s.active = false
        }
    }

    fun render(shapeRenderer: ShapeRenderer) {
        if (activeEffectCount == 0) return
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line)

        for (t in trails) {
            if (!t.active) continue
            val alpha = (t.life / t.maxLife).coerceIn(0f, 1f)
            shapeRenderer.setColor(t.color.r, t.color.g, t.color.b, alpha)
            shapeRenderer.line(t.x1, t.y1, t.x2, t.y2)
        }

        for (r in rings) {
            if (!r.active) continue
            val progress = 1f - (r.life / r.maxLife).coerceIn(0f, 1f)
            shapeRenderer.setColor(r.color.r, r.color.g, r.color.b, 1f - progress)
            shapeRenderer.circle(r.x, r.y, r.maxRadius * progress, 24)
        }

        for (s in sparks) {
            if (!s.active) continue
            val alpha = (s.life / s.maxLife).coerceIn(0f, 1f)
            shapeRenderer.setColor(s.color.r, s.color.g, s.color.b, alpha)
            shapeRenderer.line(s.x, s.y, s.x - s.vx * 0.03f, s.y - s.vy * 0.03f)
        }

        for (b in bolts) {
            if (!b.active) continue
            val alpha = (b.life / b.maxLife).coerceIn(0f, 1f)
            shapeRenderer.setColor(b.color.r, b.color.g, b.color.b, alpha)
            var px = b.x1
            var py = b.y1
            val len = hypot(b.x2 - b.x1, b.y2 - b.y1).coerceAtLeast(0.1f)
            val jitter = len * 0.12f
            for (i in 1..b.segments) {
                val t = i.toFloat() / b.segments
                val nx = b.x1 + (b.x2 - b.x1) * t + if (i < b.segments) MathUtils.random(-jitter, jitter) else 0f
                val ny = b.y1 + (b.y2 - b.y1) * t + if (i < b.segments) MathUtils.random(-jitter, jitter) else 0f
                shapeRenderer.line(px, py, nx, ny)
                px = nx
                py = ny
            }
        }

        shapeRenderer.end()
    }

    fun clear() {
        for (t in trails) t.active = false
        for (r in rings) r.active = false
        for (b in bolts) b.active = false
        for (s in sparks) s.active = false
    }
}
