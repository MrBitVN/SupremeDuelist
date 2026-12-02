package com.stickclasharena.maps

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.stickclasharena.data.MapDefinition
import kotlin.math.max
import kotlin.math.min

/**
 * Renders original vector backgrounds, platforms, moving docks, bounce pads,
 * and telegraphed/active hazards for all 5 maps.
 */
object MapRenderer {
    fun renderBackground(shapeRenderer: ShapeRenderer, map: MapDefinition) {
        val b = map.bounds
        val w = b.maxX - b.minX + 12f
        val h = b.maxY - b.minY + 10f
        val x0 = b.minX - 6f
        val y0 = b.minY - 5f

        when (map.theme) {
            "CLASSIC" -> {
                shapeRenderer.color = Color(0.08f, 0.10f, 0.15f, 1f)
                shapeRenderer.rect(x0, y0, w, h)
                shapeRenderer.color = Color(0.11f, 0.14f, 0.21f, 1f)
                for (i in -3..3) {
                    shapeRenderer.rect(i * 5f - 0.6f, -2.2f, 1.2f, 14f)
                }
            }
            "STEPS" -> {
                shapeRenderer.color = Color(0.07f, 0.11f, 0.14f, 1f)
                shapeRenderer.rect(x0, y0, w, h)
                shapeRenderer.color = Color(0.11f, 0.17f, 0.22f, 1f)
                shapeRenderer.triangle(-14f, -4f, -6f, 8f, 2f, -4f)
                shapeRenderer.triangle(0f, -4f, 8f, 10f, 16f, -4f)
            }
            "DOCK" -> {
                shapeRenderer.color = Color(0.06f, 0.10f, 0.16f, 1f)
                shapeRenderer.rect(x0, y0, w, h)
                shapeRenderer.color = Color(0.09f, 0.16f, 0.25f, 1f)
                shapeRenderer.rect(x0, -7.8f, w, 4.2f)
                shapeRenderer.color = Color(0.13f, 0.22f, 0.34f, 1f)
                shapeRenderer.rect(x0, -3.7f, w, 0.22f)
            }
            "BOUNCE" -> {
                shapeRenderer.color = Color(0.09f, 0.08f, 0.16f, 1f)
                shapeRenderer.rect(x0, y0, w, h)
                shapeRenderer.color = Color(0.15f, 0.13f, 0.26f, 1f)
                for (i in -2..2) {
                    shapeRenderer.circle(i * 6f, 4f, 2.2f, 20)
                }
            }
            "HAZARD" -> {
                shapeRenderer.color = Color(0.13f, 0.07f, 0.09f, 1f)
                shapeRenderer.rect(x0, y0, w, h)
                shapeRenderer.color = Color(0.20f, 0.10f, 0.12f, 1f)
                for (i in -3..3) {
                    shapeRenderer.rect(i * 4.5f - 0.35f, y0, 0.7f, h)
                }
            }
        }
    }

    fun renderMapEntities(shapeRenderer: ShapeRenderer, builtMap: MapBuilder.BuiltMap) {
        for (p in builtMap.definition.platforms) {
            if (p.oneWay) {
                shapeRenderer.color = Color(0.28f, 0.42f, 0.54f, 1f)
                shapeRenderer.rect(p.x - p.width * 0.5f, p.y - p.height * 0.5f, p.width, p.height)
                shapeRenderer.color = Color(0.55f, 0.85f, 1.0f, 1f)
                shapeRenderer.rect(p.x - p.width * 0.5f, p.y + p.height * 0.5f - 0.1f, p.width, 0.1f)
            } else {
                shapeRenderer.color = Color(0.24f, 0.28f, 0.36f, 1f)
                shapeRenderer.rect(p.x - p.width * 0.5f, p.y - p.height * 0.5f, p.width, p.height)
                shapeRenderer.color = Color(0.45f, 0.52f, 0.65f, 1f)
                shapeRenderer.rect(p.x - p.width * 0.5f, p.y + p.height * 0.5f - 0.12f, p.width, 0.12f)
            }
        }

        for (dock in builtMap.movingDocks) {
            val pos = dock.body.position
            val w = dock.config.width
            val h = dock.config.height
            shapeRenderer.color = Color(0.28f, 0.48f, 0.62f, 1f)
            shapeRenderer.rect(pos.x - w * 0.5f, pos.y - h * 0.5f, w, h)
            shapeRenderer.color = Color(0.55f, 0.88f, 0.98f, 1f)
            shapeRenderer.rect(pos.x - w * 0.5f, pos.y + h * 0.5f - 0.1f, w, 0.1f)
        }

        for (pad in builtMap.bouncePads) {
            val c = pad.config
            shapeRenderer.color = if (pad.flashTimer > 0f) {
                Color(0.55f, 1f, 0.55f, 1f)
            } else {
                Color(0.25f, 0.85f, 0.45f, 1f)
            }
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
    }
}
