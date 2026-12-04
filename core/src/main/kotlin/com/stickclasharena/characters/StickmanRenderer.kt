package com.stickclasharena.characters

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.stickclasharena.data.CharacterDefinition
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.RagdollDimensions
import com.stickclasharena.physics.RagdollRig
import com.stickclasharena.physics.RagdollState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders stickman fighters with thick dark-navy outlines, flat color fills,
 * rounded limb caps, render interpolation, squash & stretch, impact flash,
 * and hybrid procedural pose + full ragdoll blending.
 */
class StickmanRenderer {
    private val fighterColors = listOf(
        Color(0.0f, 0.90f, 1.0f, 1f),
        Color(1.0f, 0.35f, 0.35f, 1f),
        Color(0.45f, 1.0f, 0.45f, 1f),
        Color(1.0f, 0.85f, 0.25f, 1f)
    )
    private val outlineColor = Color.valueOf("#0A1526")
    private val stunnedTint = Color(0.72f, 0.72f, 0.80f, 1f)
    private val tmpFlashColor = Color()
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
        facingDir: Float = 1f,
        alpha: Float = 1f,
        squashTimer: Float = 0f,
        impactFlashTimer: Float = 0f,
        animTime: Float = 0f,
        isGrounded: Boolean = true,
        attackAnimTimer: Float = 0f
    ) {
        val chosenColor = when {
            overrideColor != null -> overrideColor
            character != null -> character.bodyColor
            else -> fighterColors[(rig.fighterId - 1) % fighterColors.size]
        }
        val baseColor = if (impactFlashTimer > 0f) {
            tmpFlashColor.set(chosenColor).lerp(Color.WHITE, 0.28f)
        } else {
            chosenColor
        }

        // Squash & stretch on landing
        val squash = if (squashTimer > 0f) sin((squashTimer / 0.16f) * MathUtils.PI) * 0.22f else 0f
        val scaleX = 1f + squash
        val scaleY = 1f - squash * 0.75f

        val outlinePad = 0.065f
        val blend = rig.ragdollBlend.coerceIn(0f, 1f)
        val vx = rig.torso.linearVelocity.x
        val speedRatio = (abs(vx) / 9.5f).coerceIn(0f, 1f)

        // Procedural pose offsets blended with Box2D ragdoll transforms
        val runSwing = if (isGrounded) sin(animTime * 12f) * 0.55f * speedRatio else 0.25f
        val atkSwing = if (attackAnimTimer > 0f) (attackAnimTimer / 0.22f) * 1.15f * facingDir else 0f

        // Pass 1: Thick outline (crisp white for dark/obsidian fighters, dark navy otherwise)
        val isDarkBody = (chosenColor.r + chosenColor.g + chosenColor.b) < 0.75f
        shapeRenderer.color = if (isDarkBody) Color.WHITE else outlineColor
        drawBodyPass(shapeRenderer, rig, dim, alpha, scaleX, scaleY, outlinePad, blend, runSwing, atkSwing)

        // Pass 2: Flat color inner fill with rounded ends
        shapeRenderer.color = baseColor
        drawBodyPass(shapeRenderer, rig, dim, alpha, scaleX, scaleY, 0f, blend, runSwing, atkSwing)

        if (character != null) {
            val tx = rig.interpX(1, alpha)
            val ty = rig.interpY(1, alpha)
            val hx = rig.interpX(0, alpha)
            val hy = rig.interpY(0, alpha)
            drawAccessory(shapeRenderer, character, tx, ty, hx, hy, dim, 1f, facingDir)
        }
    }

    private fun drawBodyPass(
        sr: ShapeRenderer,
        rig: RagdollRig,
        dim: RagdollDimensions,
        alpha: Float,
        scaleX: Float,
        scaleY: Float,
        pad: Float,
        blend: Float,
        runSwing: Float,
        atkSwing: Float
    ) {
        // Indices in RagdollRig.allBodies:
        // 0:head, 1:torso, 2:upperArmL, 3:forearmL, 4:upperArmR, 5:forearmR, 6:thighL, 7:shinL, 8:thighR, 9:shinR
        drawRoundedLimb(sr, rig, 1, alpha, dim.torsoWidth * scaleX + pad, dim.torsoHeight * scaleY + pad, 0f)
        drawRoundedLimb(sr, rig, 2, alpha, dim.upperArmWidth + pad, dim.upperArmLength + pad, (-runSwing) * (1f - blend))
        drawRoundedLimb(sr, rig, 3, alpha, dim.forearmWidth + pad, dim.forearmLength + pad, (-runSwing * 0.6f) * (1f - blend))
        drawRoundedLimb(sr, rig, 4, alpha, dim.upperArmWidth + pad, dim.upperArmLength + pad, (runSwing + atkSwing) * (1f - blend))
        drawRoundedLimb(sr, rig, 5, alpha, dim.forearmWidth + pad, dim.forearmLength + pad, (runSwing * 0.6f + atkSwing) * (1f - blend))
        drawRoundedLimb(sr, rig, 6, alpha, dim.thighWidth + pad, dim.thighLength + pad, runSwing * (1f - blend))
        drawRoundedLimb(sr, rig, 7, alpha, dim.shinWidth + pad, dim.shinLength + pad, (-abs(runSwing) * 0.35f) * (1f - blend))
        drawRoundedLimb(sr, rig, 8, alpha, dim.thighWidth + pad, dim.thighLength + pad, -runSwing * (1f - blend))
        drawRoundedLimb(sr, rig, 9, alpha, dim.shinWidth + pad, dim.shinLength + pad, (-abs(runSwing) * 0.35f) * (1f - blend))

        val hx = rig.interpX(0, alpha)
        val hy = rig.interpY(0, alpha)
        sr.circle(hx, hy, dim.headRadius * scaleX + pad * 0.7f, 20)
    }

    private fun drawRoundedLimb(
        sr: ShapeRenderer,
        rig: RagdollRig,
        index: Int,
        alpha: Float,
        width: Float,
        length: Float,
        procAngleOffset: Float
    ) {
        val x = rig.interpX(index, alpha)
        val y = rig.interpY(index, alpha)
        val angle = rig.interpAngle(index, alpha) + procAngleOffset
        val halfLen = (length - width * 0.5f).coerceAtLeast(0.05f) * 0.5f
        val dx = -sin(angle) * halfLen
        val dy = cos(angle) * halfLen
        val r = width * 0.5f
        sr.rectLine(x - dx, y - dy, x + dx, y + dy, width)
        sr.circle(x - dx, y - dy, r, 10)
        sr.circle(x + dx, y + dy, r, 10)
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

        val torsoW = 0.24f * scale
        val torsoH = 0.86f * scale
        val headR = 0.28f * scale
        val torsoY = cy + bob
        val headY = torsoY + 0.76f * scale

        // Outline
        sr.color = outlineColor
        sr.rect(cx - torsoW * 0.5f - 3f, torsoY - torsoH * 0.5f - 3f, torsoW + 6f, torsoH + 6f)
        sr.circle(cx, headY, headR + 3f, 20)

        // Flat color
        sr.color = character.bodyColor
        sr.rect(cx - torsoW * 0.5f, torsoY - torsoH * 0.5f, torsoW, torsoH)
        sr.circle(cx, headY, headR, 20)

        val armW = 0.12f * scale
        val armH = 0.75f * scale
        sr.rect(cx - torsoW * 0.5f - armW, torsoY + 0.3f * scale - armH, armW * 0.5f, armH, armW, armH, 1f, 1f, 14f + armSwing)
        sr.rect(cx + torsoW * 0.5f, torsoY + 0.3f * scale - armH, armW * 0.5f, armH, armW, armH, 1f, 1f, -14f - armSwing)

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
            "SNOWFLAKE_PIN" -> sr.circle(tx, ty + 0.15f * scale, 0.10f * scale, 6)
            "SHOULDER_ARMOR" -> {
                sr.circle(tx - 0.18f * scale, ty + 0.32f * scale, 0.14f * scale, 10)
                sr.circle(tx + 0.18f * scale, ty + 0.32f * scale, 0.14f * scale, 10)
            }
            "LONG_COAT" -> sr.rect(tx - 0.18f * scale, ty - 0.52f * scale, 0.36f * scale, 0.38f * scale)
            "ROUND_GOGGLES" -> sr.circle(hx + dir * 0.10f * scale, hy + 0.04f * scale, 0.11f * scale, 12)
            "FLOWER_PIN" -> sr.circle(hx - dir * 0.18f * scale, hy + 0.18f * scale, 0.10f * scale, 8)
            "GEAR_VISOR" -> sr.rect(hx - 0.16f * scale, hy - 0.02f * scale, 0.34f * scale, 0.12f * scale)
            "GLOWING_EYES" -> sr.circle(hx + dir * 0.12f * scale, hy + 0.05f * scale, 0.065f * scale, 8)
            // Cosmetic head skins from cosmetics.json
            "TOP_HAT" -> {
                val topY = hy + dim.headRadius * scale * 0.85f
                sr.color = Color.valueOf("#1C2434")
                sr.rect(hx - 0.24f * scale, topY, 0.48f * scale, 0.06f * scale)
                sr.rect(hx - 0.14f * scale, topY + 0.05f * scale, 0.28f * scale, 0.22f * scale)
                sr.color = ch.accentColor
                sr.rect(hx - 0.14f * scale, topY + 0.05f * scale, 0.28f * scale, 0.05f * scale)
            }
            "CROWN" -> {
                val topY = hy + dim.headRadius * scale * 0.85f
                sr.color = Color.valueOf("#FFD23F")
                sr.rect(hx - 0.18f * scale, topY, 0.36f * scale, 0.09f * scale)
                sr.triangle(hx - 0.18f * scale, topY + 0.09f * scale, hx - 0.10f * scale, topY + 0.24f * scale, hx - 0.02f * scale, topY + 0.09f * scale)
                sr.triangle(hx - 0.06f * scale, topY + 0.09f * scale, hx, topY + 0.27f * scale, hx + 0.06f * scale, topY + 0.09f * scale)
                sr.triangle(hx + 0.02f * scale, topY + 0.09f * scale, hx + 0.10f * scale, topY + 0.24f * scale, hx + 0.18f * scale, topY + 0.09f * scale)
            }
            "HEADBAND" -> sr.rect(hx - 0.18f * scale, hy + 0.05f * scale, 0.36f * scale, 0.07f * scale)
            "CAP" -> {
                val topY = hy + dim.headRadius * scale * 0.65f
                sr.rect(hx - 0.17f * scale, topY, 0.34f * scale, 0.14f * scale)
                sr.rect(hx, topY, dir * 0.30f * scale, 0.05f * scale)
            }
            "WIZARD_HAT" -> {
                val topY = hy + dim.headRadius * scale * 0.85f
                sr.rect(hx - 0.24f * scale, topY, 0.48f * scale, 0.05f * scale)
                sr.triangle(hx - 0.16f * scale, topY + 0.04f * scale, hx, topY + 0.36f * scale, hx + 0.16f * scale, topY + 0.04f * scale)
            }
            "VIKING_HELM" -> {
                val topY = hy + dim.headRadius * scale * 0.70f
                sr.color = Color.valueOf("#9BA7B8")
                sr.rect(hx - 0.18f * scale, topY, 0.36f * scale, 0.14f * scale)
                sr.color = Color.WHITE
                sr.triangle(hx - 0.16f * scale, topY + 0.12f * scale, hx - 0.28f * scale, topY + 0.30f * scale, hx - 0.08f * scale, topY + 0.14f * scale)
                sr.triangle(hx + 0.16f * scale, topY + 0.12f * scale, hx + 0.28f * scale, topY + 0.30f * scale, hx + 0.08f * scale, topY + 0.14f * scale)
            }
            "HALO" -> {
                val topY = hy + dim.headRadius * scale * 1.45f
                sr.color = Color.valueOf("#FFE84D")
                sr.ellipse(hx - 0.18f * scale, topY, 0.36f * scale, 0.09f * scale)
            }
            "NINJA_HOOD" -> {
                sr.color = Color.valueOf("#1A2130")
                sr.rect(hx - 0.18f * scale, hy - 0.06f * scale, 0.36f * scale, 0.24f * scale)
                sr.color = ch.accentColor
                sr.rect(hx - 0.18f * scale, hy + 0.06f * scale, 0.36f * scale, 0.05f * scale)
            }
        }
    }
}
