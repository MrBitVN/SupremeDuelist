package com.stickclasharena.maps

import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.FitViewport
import com.stickclasharena.characters.FighterController
import com.stickclasharena.data.MapDefinition
import kotlin.math.max
import kotlin.math.min

/**
 * Dynamically frames all active fighters with smooth damping, velocity look-ahead,
 * zoom-out on heavy knockback, and strict clamping to map bounds.
 */
class ArenaCameraController(
    private val camera: OrthographicCamera,
    private val viewport: FitViewport
) {
    private var currentWidth = 28f
    private var currentX = 0f
    private var currentY = 1.2f

    fun snapToMap(map: MapDefinition) {
        currentWidth = map.camera.minWidth
        currentX = 0f
        currentY = map.camera.offsetY
        apply(map, Vector2.Zero)
    }

    fun update(
        dt: Float,
        map: MapDefinition,
        fighters: List<FighterController>,
        shakeOffset: Vector2
    ) {
        val camCfg = map.camera
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var sumVx = 0f
        var activeCount = 0

        for (f in fighters) {
            val pos = f.rig.torso.position
            if (pos.y < map.bounds.oobY) continue
            activeCount++
            sumVx += f.rig.torso.linearVelocity.x
            minX = min(minX, pos.x)
            maxX = max(maxX, pos.x)
            minY = min(minY, pos.y)
            maxY = max(maxY, pos.y)
        }

        val targetX: Float
        val targetY: Float
        val targetW: Float

        if (activeCount > 0) {
            val lookAheadX = (sumVx / activeCount) * 0.14f
            val spanX = (maxX - minX) + camCfg.padding * 2f
            val spanY = ((maxY - minY) + camCfg.padding * 1.6f) * (camCfg.minWidth / camCfg.minHeight)
            targetW = max(camCfg.minWidth, max(spanX, spanY)).coerceAtMost(camCfg.maxWidth)

            val halfCamW = targetW * 0.5f
            val minCamX = (map.bounds.minX + halfCamW).coerceAtMost(0f)
            val maxCamX = (map.bounds.maxX - halfCamW).coerceAtLeast(0f)
            targetX = ((minX + maxX) * 0.5f + lookAheadX).coerceIn(minCamX, maxCamX)
            targetY = (((minY + maxY) * 0.5f) + 0.6f).coerceIn(camCfg.offsetY - 1.5f, camCfg.offsetY + 3.8f)
        } else {
            targetX = 0f
            targetY = camCfg.offsetY
            targetW = camCfg.minWidth
        }

        val lerp = (1f - kotlin.math.exp(-camCfg.smoothSpeed * dt)).coerceIn(0f, 1f)
        currentX += (targetX - currentX) * lerp
        currentY += (targetY - currentY) * lerp
        currentWidth += (targetW - currentWidth) * lerp

        apply(map, shakeOffset)
    }

    private fun apply(map: MapDefinition, shakeOffset: Vector2) {
        val aspect = map.camera.minHeight / map.camera.minWidth
        viewport.worldWidth = currentWidth
        viewport.worldHeight = currentWidth * aspect
        viewport.apply()
        camera.position.set(currentX + shakeOffset.x, currentY + shakeOffset.y, 0f)
        camera.update()
    }
}
