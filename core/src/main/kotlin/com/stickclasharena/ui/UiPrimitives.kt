package com.stickclasharena.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.stickclasharena.data.MapDefinition
import kotlin.math.min

/**
 * Original cartoon UI drawing primitives: rounded buttons with bevels,
 * rounded panels, and live mini vector map previews.
 */
object UiPrimitives {
    fun drawRoundedRect(sr: ShapeRenderer, x: Float, y: Float, w: Float, h: Float, r: Float) {
        val radius = min(r, min(w * 0.5f, h * 0.5f))
        if (radius <= 1f) {
            sr.rect(x, y, w, h)
            return
        }
        sr.rect(x + radius, y, w - radius * 2f, h)
        sr.rect(x, y + radius, radius, h - radius * 2f)
        sr.rect(x + w - radius, y + radius, radius, h - radius * 2f)
        sr.circle(x + radius, y + radius, radius, 12)
        sr.circle(x + w - radius, y + radius, radius, 12)
        sr.circle(x + radius, y + h - radius, radius, 12)
        sr.circle(x + w - radius, y + h - radius, radius, 12)
    }

    fun drawCartoonButton(
        sr: ShapeRenderer,
        rect: Rectangle,
        fillColor: Color,
        radius: Float = 12f
    ) {
        // Bottom cartoon shadow/bevel
        sr.setColor(fillColor.r * 0.55f, fillColor.g * 0.55f, fillColor.b * 0.55f, fillColor.a)
        drawRoundedRect(sr, rect.x, rect.y - 4f, rect.width, rect.height, radius)
        // Main bright fill
        sr.color = fillColor
        drawRoundedRect(sr, rect.x, rect.y, rect.width, rect.height, radius)
    }

    fun drawCartoonPanel(
        sr: ShapeRenderer,
        rect: Rectangle,
        fillColor: Color,
        borderColor: Color,
        radius: Float = 16f
    ) {
        sr.color = borderColor
        drawRoundedRect(sr, rect.x - 3f, rect.y - 3f, rect.width + 6f, rect.height + 6f, radius + 2f)
        sr.color = fillColor
        drawRoundedRect(sr, rect.x, rect.y, rect.width, rect.height, radius)
    }

    fun drawMapMiniPreview(sr: ShapeRenderer, map: MapDefinition, rect: Rectangle) {
        drawCartoonPanel(sr, rect, Color(0.08f, 0.11f, 0.17f, 1f), Color(0.35f, 0.48f, 0.68f, 1f), 10f)

        val worldW = (map.bounds.maxX - map.bounds.minX).coerceAtLeast(1f)
        val worldH = (map.bounds.maxY - map.bounds.minY).coerceAtLeast(1f)
        val scaleX = (rect.width * 0.85f) / worldW
        val scaleY = (rect.height * 0.80f) / worldH
        val scale = min(scaleX, scaleY)
        val cx = rect.x + rect.width * 0.5f
        val cy = rect.y + rect.height * 0.48f

        for (p in map.platforms) {
            sr.color = if (p.oneWay) Color(0.45f, 0.82f, 1f, 1f) else Color(0.42f, 0.48f, 0.60f, 1f)
            sr.rect(
                cx + (p.x - p.width * 0.5f) * scale,
                cy + (p.y - p.height * 0.5f) * scale,
                p.width * scale,
                (p.height * scale).coerceAtLeast(2f)
            )
        }
        for (d in map.movingDocks) {
            sr.color = Color(0.35f, 0.78f, 0.92f, 1f)
            sr.rect(
                cx + (d.startX - d.width * 0.5f) * scale,
                cy + (d.startY - d.height * 0.5f) * scale,
                d.width * scale,
                (d.height * scale).coerceAtLeast(2f)
            )
        }
        for (bp in map.bouncePads) {
            sr.color = Color(0.28f, 0.90f, 0.45f, 1f)
            sr.rect(
                cx + (bp.x - bp.width * 0.5f) * scale,
                cy + (bp.y - bp.height * 0.5f) * scale,
                bp.width * scale,
                (bp.height * scale).coerceAtLeast(2f)
            )
        }
        for (hz in map.hazards) {
            sr.color = Color(1f, 0.30f, 0.30f, 1f)
            sr.rect(
                cx + (hz.x - hz.width * 0.5f) * scale,
                cy + (hz.y - hz.height * 0.5f) * scale,
                hz.width * scale,
                (hz.height * scale).coerceAtLeast(2f)
            )
        }
    }
}
