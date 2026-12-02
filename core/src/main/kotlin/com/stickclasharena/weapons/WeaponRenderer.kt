package com.stickclasharena.weapons

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.stickclasharena.characters.FighterController

/**
 * Draws simple original vector shapes for each equipped weapon attached to the fighter.
 */
object WeaponRenderer {
    fun render(shapeRenderer: ShapeRenderer, fighter: FighterController) {
        val def = fighter.weapon.definition
        val hand = fighter.rig.forearmR
        val dir = fighter.facingDir
        val angleDeg = hand.angle * MathUtils.radiansToDegrees
        val x = hand.position.x + dir * 0.12f
        val y = hand.position.y - 0.1f

        shapeRenderer.color = Color.valueOf(def.colorHex)

        when (def.type) {
            "MELEE" -> {
                when (def.id) {
                    "hammer", "anchor", "battle_axe", "mace" -> {
                        drawOrientedRect(shapeRenderer, x + dir * 0.40f, y + 0.15f, 1.05f, 0.09f, angleDeg)
                        drawOrientedRect(shapeRenderer, x + dir * 0.85f, y + 0.15f, 0.32f, 0.48f, angleDeg)
                    }
                    "spear", "rapier", "staff", "trident" -> {
                        drawOrientedRect(shapeRenderer, x + dir * 0.65f, y + 0.12f, 1.65f, 0.07f, angleDeg)
                        shapeRenderer.circle(x + dir * 1.48f, y + 0.12f, 0.10f, 8)
                    }
                    "boxing_gloves" -> {
                        shapeRenderer.circle(x + dir * 0.25f, y + 0.12f, 0.22f, 12)
                    }
                    "laptop", "guitar" -> {
                        drawOrientedRect(shapeRenderer, x + dir * 0.35f, y + 0.14f, 0.68f, 0.36f, angleDeg)
                    }
                    else -> {
                        drawOrientedRect(shapeRenderer, x + dir * 0.35f, y + 0.15f, 0.95f, 0.09f, angleDeg)
                        drawOrientedRect(shapeRenderer, x + dir * 0.08f, y + 0.15f, 0.09f, 0.28f, angleDeg)
                    }
                }
            }
            "RANGED" -> drawOrientedRect(shapeRenderer, x + dir * 0.22f, y + 0.12f, 0.08f, 0.82f, angleDeg)
            "DEFENSE" -> {
                val torsoPos = fighter.rig.torso.position
                val sx = torsoPos.x + dir * if (fighter.hurtbox.isBlocking) 0.42f else 0.30f
                drawOrientedRect(shapeRenderer, sx, torsoPos.y + 0.05f, 0.16f, 0.86f, 0f)
            }
            "THROWN" -> shapeRenderer.circle(x + dir * 0.18f, y + 0.1f, 0.22f, 14)
            "UTILITY" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.30f, y + 0.12f, 0.55f, 0.08f, angleDeg)
                shapeRenderer.circle(x + dir * 0.58f, y + 0.12f, 0.12f, 6)
            }
            "MAGIC" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.32f, y + 0.12f, 0.72f, 0.08f, angleDeg)
                shapeRenderer.circle(x + dir * 0.70f, y + 0.12f, 0.14f, 12)
            }
        }
    }

    private fun drawOrientedRect(
        sr: ShapeRenderer,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        deg: Float
    ) {
        sr.rect(cx - w * 0.5f, cy - h * 0.5f, w * 0.5f, h * 0.5f, w, h, 1f, 1f, deg)
    }
}
