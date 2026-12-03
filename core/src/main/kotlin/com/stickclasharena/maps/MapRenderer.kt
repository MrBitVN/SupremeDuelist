package com.stickclasharena.maps

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.stickclasharena.data.MapDefinition
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Renders layered parallax backgrounds, subtle animated environmental elements,
 * and high-contrast outlined platforms with top-edge highlights.
 */
object MapRenderer {
    fun renderBackground(shapeRenderer: ShapeRenderer, map: MapDefinition) {
        val b = map.bounds
        val w = b.maxX - b.minX + 12f
        val h = b.maxY - b.minY + 10f
        val x0 = b.minX - 6f
        val y0 = b.minY - 5f
        val (top, bot) = fallbackSkyForTheme(map.theme)
        shapeRenderer.rect(x0, y0, w, h, bot, bot, top, top)
    }

    fun renderBackground(
        shapeRenderer: ShapeRenderer,
        batch: SpriteBatch,
        mapAssets: MapAssetManager,
        camera: OrthographicCamera,
        map: MapDefinition,
        timeSeconds: Float
    ) {
        mapAssets.ensureLoaded(map)
        val cfg = mapAssets.visualConfig
        val skyTop = cfg?.skyTop ?: fallbackSkyForTheme(map.theme).first
        val skyBot = cfg?.skyBottom ?: fallbackSkyForTheme(map.theme).second

        val viewW = camera.viewportWidth * camera.zoom
        val viewH = camera.viewportHeight * camera.zoom
        val left = camera.position.x - viewW * 0.5f - 4f
        val bottom = camera.position.y - viewH * 0.5f - 4f
        val spanW = viewW + 8f
        val spanH = viewH + 8f

        // 1. Distinct sky color mood gradient
        shapeRenderer.projectionMatrix = camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        shapeRenderer.rect(left, bottom, spanW, spanH, skyBot, skyBot, skyTop, skyTop)
        shapeRenderer.end()

        // 2. Parallax layers (far moves least, near moves most)
        batch.projectionMatrix = camera.combined
        batch.begin()
        for (layer in mapAssets.layers) {
            val p = layer.spec.parallax
            val layerW = 32f * layer.spec.scale
            val layerH = 16f * layer.spec.scale
            val px = camera.position.x * (1f - p) + layer.spec.offsetX
            val py = camera.position.y * (1f - p * 0.6f) - 7.5f + layer.spec.offsetY
            // Draw two horizontal tiles centered on parallax anchor so camera panning never exposes edges
            val startX = px - layerW
            batch.draw(layer.texture, startX, py, layerW, layerH)
            batch.draw(layer.texture, startX + layerW, py, layerW, layerH)
        }
        batch.end()

        // 3. Subtle animated environmental elements
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        val animType = cfg?.animatedElement ?: "MOTES"
        renderAnimatedElements(shapeRenderer, animType, map, timeSeconds, left, bottom, spanW, spanH)
        shapeRenderer.end()
    }

    private fun renderAnimatedElements(
        sr: ShapeRenderer,
        animType: String,
        map: MapDefinition,
        t: Float,
        left: Float,
        bottom: Float,
        spanW: Float,
        spanH: Float
    ) {
        when (animType) {
            "WAVES" -> {
                val baseY = map.bounds.minY + 0.6f
                sr.color = Color(0.10f, 0.42f, 0.80f, 0.72f)
                sr.rect(left, bottom, spanW, (baseY - bottom).coerceAtLeast(0.5f))
                sr.color = Color(0.55f, 0.86f, 1.0f, 0.75f)
                val step = 0.8f
                var wx = left
                while (wx < left + spanW) {
                    val wy = baseY + sin(t * 2.4f + wx * 0.65f) * 0.14f
                    sr.circle(wx, wy, 0.28f, 10)
                    wx += step
                }
            }
            "LANTERNS" -> {
                for (i in 0 until 8) {
                    val lx = -12f + i * 3.4f + sin(t * 0.9f + i) * 0.35f
                    val ly = 1.5f + ((i * 2.3f) % 6f) + cos(t * 1.4f + i * 0.7f) * 0.35f
                    sr.color = Color(1.0f, 0.82f, 0.35f, 0.22f)
                    sr.circle(lx, ly, 0.42f, 12)
                    sr.color = Color(1.0f, 0.92f, 0.55f, 0.85f)
                    sr.circle(lx, ly, 0.14f, 10)
                }
            }
            "ORBS" -> {
                for (i in 0 until 7) {
                    val ox = -10f + i * 3.3f
                    val oy = 2.0f + ((i * 1.9f) % 5f) + sin(t * 1.8f + i) * 0.4f
                    val pulse = 0.20f + 0.08f * sin(t * 3.2f + i)
                    sr.color = Color(0.45f, 0.95f, 0.92f, 0.25f)
                    sr.circle(ox, oy, pulse * 2.2f, 14)
                    sr.color = Color(0.75f, 1.0f, 0.96f, 0.85f)
                    sr.circle(ox, oy, pulse, 12)
                }
            }
            "EMBERS" -> {
                for (i in 0 until 12) {
                    val ex = -12f + ((i * 2.3f + sin(t * 1.5f + i) * 0.5f) % 24f)
                    val ey = map.bounds.minY + ((t * 1.6f + i * 1.1f) % spanH.coerceAtLeast(8f))
                    sr.color = Color(1.0f, 0.45f, 0.12f, 0.75f)
                    sr.circle(ex, ey, 0.09f, 8)
                }
            }
            else -> { // MOTES
                for (i in 0 until 10) {
                    val mx = -11f + i * 2.4f + sin(t * 0.7f + i) * 0.5f
                    val my = 1.0f + ((i * 1.7f + t * 0.25f) % 7f)
                    sr.color = Color(1f, 1f, 1f, 0.32f)
                    sr.circle(mx, my, 0.09f, 8)
                }
            }
        }
    }

    fun renderMapEntities(shapeRenderer: ShapeRenderer, builtMap: MapBuilder.BuiltMap) {
        renderMapEntitiesInternal(shapeRenderer, null, null, builtMap)
    }

    fun renderMapEntities(
        shapeRenderer: ShapeRenderer,
        batch: SpriteBatch,
        mapAssets: MapAssetManager,
        builtMap: MapBuilder.BuiltMap
    ) {
        renderMapEntitiesInternal(shapeRenderer, batch, mapAssets, builtMap)
    }

    private fun renderMapEntitiesInternal(
        shapeRenderer: ShapeRenderer,
        batch: SpriteBatch?,
        mapAssets: MapAssetManager?,
        builtMap: MapBuilder.BuiltMap
    ) {
        val cfg = mapAssets?.visualConfig
        val outlineColor = cfg?.platformOutline ?: Color.valueOf("#0A1526")
        val fillColor = cfg?.platformFill ?: Color(0.24f, 0.28f, 0.36f, 1f)
        val topColor = cfg?.platformTop ?: Color.WHITE
        val outlinePad = 0.09f

        // Pass 1: Consistent dark outline + fill
        for (p in builtMap.definition.platforms) {
            val x = p.x - p.width * 0.5f
            val y = p.y - p.height * 0.5f
            shapeRenderer.color = outlineColor
            shapeRenderer.rect(x - outlinePad, y - outlinePad, p.width + outlinePad * 2f, p.height + outlinePad * 2f)

            shapeRenderer.color = when {
                p.surface == "ICE" -> Color(0.55f, 0.88f, 1.0f, 1f)
                p.oneWay -> Color(fillColor.r * 0.85f + 0.1f, fillColor.g * 0.85f + 0.15f, fillColor.b * 0.85f + 0.2f, 1f)
                else -> fillColor
            }
            shapeRenderer.rect(x, y, p.width, p.height)
            shapeRenderer.color = if (p.surface == "ICE") Color.WHITE else topColor
            shapeRenderer.rect(x, p.y + p.height * 0.5f - 0.13f, p.width, 0.13f)
        }

        for (br in builtMap.breakablePlatforms) {
            if (br.broken) continue
            val c = br.config
            val x = c.x - c.width * 0.5f
            val y = c.y - c.height * 0.5f
            shapeRenderer.color = outlineColor
            shapeRenderer.rect(x - outlinePad, y - outlinePad, c.width + outlinePad * 2f, c.height + outlinePad * 2f)
            shapeRenderer.color = Color(0.76f, 0.52f, 0.28f, 1f)
            shapeRenderer.rect(x, y, c.width, c.height)
            shapeRenderer.color = Color(0.96f, 0.80f, 0.52f, 1f)
            shapeRenderer.rect(x, c.y + c.height * 0.5f - 0.11f, c.width, 0.11f)
        }

        for (blade in builtMap.rotatingBlades) {
            val c = blade.config
            shapeRenderer.color = outlineColor
            shapeRenderer.circle(c.x, c.y, c.radius + 0.08f, 18)
            shapeRenderer.color = Color(0.72f, 0.78f, 0.86f, 1f)
            shapeRenderer.circle(c.x, c.y, c.radius, 18)
            shapeRenderer.color = Color(0.92f, 0.25f, 0.25f, 1f)
            shapeRenderer.circle(c.x, c.y, c.radius * 0.35f, 12)
        }

        for (dock in builtMap.movingDocks) {
            val pos = dock.body.position
            val w = dock.config.width
            val h = dock.config.height
            val x = pos.x - w * 0.5f
            val y = pos.y - h * 0.5f
            shapeRenderer.color = outlineColor
            shapeRenderer.rect(x - outlinePad, y - outlinePad, w + outlinePad * 2f, h + outlinePad * 2f)
            shapeRenderer.color = Color(0.28f, 0.48f, 0.62f, 1f)
            shapeRenderer.rect(x, y, w, h)
            shapeRenderer.color = topColor
            shapeRenderer.rect(x, pos.y + h * 0.5f - 0.12f, w, 0.12f)
        }

        for (pad in builtMap.bouncePads) {
            val c = pad.config
            shapeRenderer.color = outlineColor
            shapeRenderer.rect(c.x - c.width * 0.5f - outlinePad, c.y - c.height * 0.5f - outlinePad, c.width + outlinePad * 2f, c.height + outlinePad * 2f)
            shapeRenderer.color = if (pad.flashTimer > 0f) Color(0.55f, 1f, 0.55f, 1f) else Color(0.25f, 0.85f, 0.45f, 1f)
            shapeRenderer.rect(c.x - c.width * 0.5f, c.y - c.height * 0.5f, c.width, c.height)
        }

        for (hazard in builtMap.hazards) {
            val c = hazard.config
            val x = c.x - c.width * 0.5f
            val y = c.y - c.height * 0.5f
            when (hazard.state) {
                HazardState.IDLE -> {
                    shapeRenderer.color = Color(0.32f, 0.20f, 0.22f, 0.55f)
                    shapeRenderer.rect(x, y, c.width, c.height * 0.45f)
                }
                HazardState.TELEGRAPH -> {
                    shapeRenderer.color = Color(1.0f, 0.78f, 0.18f, 0.85f)
                    shapeRenderer.rect(x, y, c.width, c.height)
                }
                HazardState.ACTIVE -> {
                    shapeRenderer.color = Color(1.0f, 0.22f, 0.22f, 0.95f)
                    if (c.kind == "SPIKE") {
                        val spikeCount = max(3, (c.width / 0.55f).toInt())
                        val step = c.width / spikeCount
                        for (i in 0 until spikeCount) {
                            val sx = x + i * step
                            shapeRenderer.triangle(sx, y, sx + step * 0.5f, y + c.height * 1.4f, sx + step, y)
                        }
                    } else {
                        shapeRenderer.rect(x, y, c.width, c.height)
                    }
                }
            }
        }

        for (portal in builtMap.portals) {
            val pc = portal.config
            shapeRenderer.color = Color(0.55f, 0.25f, 0.95f, 0.78f)
            shapeRenderer.circle(pc.ax, pc.ay, pc.radius, 20)
            shapeRenderer.color = Color(0.20f, 0.85f, 1.0f, 0.78f)
            shapeRenderer.circle(pc.bx, pc.by, pc.radius, 20)
        }

        for (db in builtMap.directionalBlocks) {
            val dc = db.config
            shapeRenderer.color = Color(0.18f, 0.65f, 0.75f, 0.55f)
            shapeRenderer.rect(dc.x - dc.width * 0.5f, dc.y - dc.height * 0.5f, dc.width, dc.height)
        }

        // Optional textured platform overlay pass when SpriteBatch + platform.png are available
        val platTex = mapAssets?.platformTexture
        if (batch != null && platTex != null) {
            shapeRenderer.end()
            batch.projectionMatrix = shapeRenderer.projectionMatrix
            batch.begin()
            for (p in builtMap.definition.platforms) {
                if (!p.oneWay) {
                    val u2 = (p.width / 4f).coerceAtLeast(1f)
                    batch.draw(
                        platTex,
                        p.x - p.width * 0.5f,
                        p.y - p.height * 0.5f,
                        p.width,
                        p.height,
                        0f, 1f, u2, 0f
                    )
                }
            }
            batch.end()
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        }
    }

    private fun fallbackSkyForTheme(theme: String): Pair<Color, Color> = when (theme) {
        "STEPS" -> Color.valueOf("#123C59") to Color.valueOf("#2B7A8C")
        "DOCK" -> Color.valueOf("#1B68B8") to Color.valueOf("#6EB8F5")
        "BOUNCE" -> Color.valueOf("#241654") to Color.valueOf("#5732A8")
        "HAZARD" -> Color.valueOf("#3A1018") to Color.valueOf("#A8321C")
        else -> Color.valueOf("#2B7DE0") to Color.valueOf("#84C2FF")
    }
}
