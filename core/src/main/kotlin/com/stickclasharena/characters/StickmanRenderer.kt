package com.stickclasharena.characters

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.physics.box2d.Body
import com.stickclasharena.data.CharacterDefinition
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.RagdollDimensions
import com.stickclasharena.physics.RagdollRig
import com.stickclasharena.physics.RagdollState
import kotlin.math.sin

/**
 * Renders articulated stickman ragdolls, original vector accessories,
 * and idle-animated character previews.
 */
class StickmanRenderer {
    private val fighterColors = listOf(
        Color(0.0f, 0.90f, 1.0f, 1f),
        Color(1.0f, 0.35f, 0.35f, 1f),
        Color(0.45f, 1.0f, 0.45f, 1f),
        Color(1.0f, 0.85f, 0.25f, 1f)
    )
    private val stunnedTint = Color(0.65f, 0.65f, 0.72f, 1f)
    private val platformColor = Color(0.24f, 0.28f, 0.36f, 1f)
    private val cliffEdgeColor = Color(0.42f, 0.48f, 0.60f, 1f)

    fun renderMap(shapeRenderer: ShapeRenderer, map: MapDefinition) {
        for (p in map.platforms) {
            shapeRenderer.color = platformColor
            shapeRenderer.rect(p.x - p.width * 0.5f, p.y - p.height * 0.5f, p.width, p.height)
            shapeRenderer.color = cliffEdgeColor
            shapeRenderer.rect(p.x - p.width * 0.5f, p.y + p.height * 0.5f - 0.12f, p.width, 0.12f)
        }
    }

    fun renderRagdoll(
        shapeRenderer: ShapeRenderer,
        rig: RagdollRig,
        dim: RagdollDimensions,
        overrideColor: Color? = null,
        character: CharacterDefinition? = null,
        facingDir: Float = 1f
    ) {
        val baseColor = character?.bodyColor ?: overrideColor ?: fighterColors[(rig.fighterId - 1) % fighterColors.size]
        shapeRenderer.color = if (rig.state == RagdollState.ALIVE) baseColor else stunnedTint

        drawCapsuleBox(shapeRenderer, rig.torso, dim.torsoWidth, dim.torsoHeight)
        drawCapsuleBox(shapeRenderer, rig.upperArmL, dim.upperArmWidth, dim.upperArmLength)
        drawCapsuleBox(shapeRenderer, rig.forearmL, dim.forearmWidth, dim.forearmLength)
        drawCapsuleBox(shapeRenderer, rig.upperArmR, dim.upperArmWidth, dim.upperArmLength)
        drawCapsuleBox(shapeRenderer, rig.forearmR, dim.forearmWidth, dim.forearmLength)
        drawCapsuleBox(shapeRenderer, rig.thighL, dim.thighWidth, dim.thighLength)
        drawCapsuleBox(shapeRenderer, rig.shinL, dim.shinWidth, dim.shinLength)
        drawCapsuleBox(shapeRenderer, rig.thighR, dim.thighWidth, dim.thighLength)
        drawCapsuleBox(shapeRenderer, rig.shinR, dim.shinWidth, dim.shinLength)

        val headPos = rig.head.position
        shapeRenderer.circle(headPos.x, headPos.y, dim.headRadius, 20)

        if (character != null) {
            drawAccessory(
                shapeRenderer,
                character,
                rig.torso.position.x,
                rig.torso.position.y,
                headPos.x,
                headPos.y,
                dim,
                1f,
                facingDir
            )
        }
    }

    /**
     * Renders an idle-animated stickman preview in screen coordinates for Character Select / Shop.
     */
    fun renderIdlePreview(
        sr: ShapeRenderer,
        cx: Float,
        cy: Float,
        scale: Float,
        character: CharacterDefinition,
        timeSeconds: Float
    ) {
        val bob = sin(timeSeconds * 3.2f) * 3.5f * (scale / 45f)
        val armSwing = sin(timeSeconds * 3.2f) * 8f

        sr.color = character.bodyColor
        val torsoW = 0.24f * scale
        val torsoH = 0.86f * scale
        val headR = 0.28f * scale

        val torsoY = cy + bob
        val headY = torsoY + 0.76f * scale

        sr.rect(cx - torsoW * 0.5f, torsoY - torsoH * 0.5f, torsoW, torsoH)
        sr.circle(cx, headY, headR, 20)

        // Arms
        val armW = 0.12f * scale
        val armH = 0.75f * scale
        sr.rect(cx - torsoW * 0.5f - armW, torsoY + 0.3f * scale - armH, armW * 0.5f, armH, armW, armH, 1f, 1f, 14f + armSwing)
        sr.rect(cx + torsoW * 0.5f, torsoY + 0.3f * scale - armH, armW * 0.5f, armH, armW, armH, 1f, 1f, -14f - armSwing)

        // Legs
        val legW = 0.15f * scale
        val legH = 0.88f * scale
        sr.rect(cx - torsoW * 0.45f, torsoY - torsoH * 0.5f - legH, legW * 0.5f, legH, legW, legH, 1f, 1f, 7f)
        sr.rect(cx + torsoW * 0.15f, torsoY - torsoH * 0.5f - legH, legW * 0.5f, legH, legW, legH, 1f, 1f, -7f)

        val previewDim = RagdollDimensions(
            headRadius = 0.28f, torsoWidth = 0.24f, torsoHeight = 0.86f,
            upperArmWidth = 0.13f, upperArmLength = 0.44f, forearmWidth = 0.11f, forearmLength = 0.42f,
            thighWidth = 0.16f, thighLength = 0.48f, shinWidth = 0.14f, shinLength = 0.48f,
            shoulderOffsetY = 0.34f, hipOffsetY = -0.38f, neckOffsetY = 0.48f
        )
        drawAccessory(sr, character, cx, torsoY, cx, headY, previewDim, scale, 1f)
    }

    private fun drawAccessory(
        sr: ShapeRenderer,
        ch: CharacterDefinition,
        tx: Float,
        ty: Float,
        hx: Float,
        hy: Float,
        dim: RagdollDimensions,
        scale: Float,
        dir: Float
    ) {
        sr.color = ch.accentColor
        when (ch.accessory) {
            "FLAME_SCARF" -> {
                sr.rect(tx - 0.16f * scale, ty + 0.34f * scale, 0.32f * scale, 0.12f * scale)
                sr.triangle(
                    tx - dir * 0.1f * scale, ty + 0.36f * scale,
                    tx - dir * 0.52f * scale, ty + 0.22f * scale,
                    tx - dir * 0.15f * scale, ty + 0.16f * scale
                )
            }
            "LIGHTNING_CREST" -> {
                val topY = hy + dim.headRadius * scale
                sr.triangle(hx - 0.08f * scale, topY, hx + 0.14f * scale, topY + 0.26f * scale, hx + 0.06f * scale, topY)
            }
            "SMOKE_CAPE" -> {
                sr.triangle(
                    tx - dir * 0.06f * scale, ty + 0.36f * scale,
                    tx - dir * 0.56f * scale, ty - 0.42f * scale,
                    tx - dir * 0.06f * scale, ty - 0.32f * scale
                )
            }
            "SNOWFLAKE_PIN" -> {
                sr.circle(tx, ty + 0.15f * scale, 0.10f * scale, 6)
            }
            "SHOULDER_ARMOR" -> {
                sr.circle(tx - 0.18f * scale, ty + 0.32f * scale, 0.14f * scale, 10)
                sr.circle(tx + 0.18f * scale, ty + 0.32f * scale, 0.14f * scale, 10)
            }
            "LONG_COAT" -> {
                sr.rect(tx - 0.18f * scale, ty - 0.52f * scale, 0.36f * scale, 0.38f * scale)
            }
            "ROUND_GOGGLES" -> {
                sr.circle(hx + dir * 0.10f * scale, hy + 0.04f * scale, 0.11f * scale, 12)
            }
            "FLOWER_PIN" -> {
                val px = hx - dir * 0.18f * scale
                val py = hy + 0.18f * scale
                sr.circle(px, py, 0.10f * scale, 8)
            }
            "GEAR_VISOR" -> {
                sr.rect(hx - 0.16f * scale, hy - 0.02f * scale, 0.34f * scale, 0.12f * scale)
            }
            "GLOWING_EYES" -> {
                sr.circle(hx + dir * 0.12f * scale, hy + 0.05f * scale, 0.065f * scale, 8)
            }
        }
    }

    private fun drawCapsuleBox(
        shapeRenderer: ShapeRenderer,
        body: Body,
        width: Float,
        height: Float
    ) {
        val pos = body.position
        val deg = body.angle * MathUtils.radiansToDegrees
        shapeRenderer.rect(
            pos.x - width * 0.5f,
            pos.y - height * 0.5f,
            width * 0.5f,
            height * 0.5f,
            width,
            height,
            1f,
            1f,
            deg
        )
    }
}
