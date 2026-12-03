package com.stickclasharena.weapons

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.stickclasharena.characters.FighterController

/**
 * Draws original vector shapes for all 32 equipped weapons attached to the fighter.
 */
object WeaponRenderer {
    fun render(shapeRenderer: ShapeRenderer, fighter: FighterController) {
        val weapon = fighter.weapon
        val def = weapon.definition
        val hand = fighter.rig.forearmR
        val dir = fighter.facingDir
        val angleDeg = hand.angle * MathUtils.radiansToDegrees
        val x = hand.position.x + dir * 0.12f
        val y = hand.position.y - 0.1f

        if (weapon is ChainFlailWeapon) {
            shapeRenderer.color = Color.LIGHT_GRAY
            shapeRenderer.rectLine(hand.position.x, hand.position.y, weapon.ballX, weapon.ballY, 0.06f)
            shapeRenderer.color = Color.valueOf("#0A1526")
            shapeRenderer.circle(weapon.ballX, weapon.ballY, 0.28f, 14)
            shapeRenderer.color = Color.valueOf(def.colorHex)
            shapeRenderer.circle(weapon.ballX, weapon.ballY, 0.22f, 14)
            return
        }

        shapeRenderer.color = Color.valueOf(def.colorHex)

        when (def.id) {
            "hammer", "anchor", "axe" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.42f, y + 0.15f, 1.05f, 0.09f, angleDeg)
                drawOrientedRect(shapeRenderer, x + dir * 0.88f, y + 0.15f, 0.34f, 0.50f, angleDeg)
            }
            "scythe" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.52f, y + 0.15f, 1.35f, 0.08f, angleDeg)
                drawOrientedRect(shapeRenderer, x + dir * 1.12f, y - 0.10f, 0.16f, 0.62f, angleDeg + dir * 28f)
            }
            "rapier", "lance" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.72f, y + 0.12f, 1.75f, 0.065f, angleDeg)
                shapeRenderer.circle(x + dir * 0.12f, y + 0.12f, 0.13f, 10)
            }
            "dagger" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.26f, y + 0.12f, 0.52f, 0.075f, angleDeg)
            }
            "katana" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.52f, y + 0.15f, 1.25f, 0.07f, angleDeg + dir * 6f)
                drawOrientedRect(shapeRenderer, x + dir * 0.06f, y + 0.15f, 0.08f, 0.24f, angleDeg)
            }
            "nunchucks" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.22f, y + 0.12f, 0.44f, 0.08f, angleDeg)
                drawOrientedRect(shapeRenderer, x + dir * 0.54f, y - 0.04f, 0.44f, 0.08f, angleDeg - 35f)
            }
            "circular_saw" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.28f, y + 0.12f, 0.55f, 0.16f, angleDeg)
                shapeRenderer.color = Color.LIGHT_GRAY
                shapeRenderer.circle(x + dir * 0.66f, y + 0.12f, 0.28f, 16)
            }
            "boxing_gloves" -> {
                shapeRenderer.circle(x + dir * 0.26f, y + 0.12f, 0.24f, 12)
            }
            "boots" -> {
                val foot = fighter.rig.shinR.position
                drawOrientedRect(shapeRenderer, foot.x + dir * 0.08f, foot.y - 0.18f, 0.34f, 0.20f, 0f)
            }
            "bow", "harp" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.24f, y + 0.12f, 0.09f, 0.85f, angleDeg)
            }
            "gun", "warp_gun" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.24f, y + 0.14f, 0.52f, 0.16f, angleDeg)
                drawOrientedRect(shapeRenderer, x + dir * 0.08f, y + 0.02f, 0.14f, 0.22f, angleDeg)
            }
            "boomerang" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.24f, y + 0.22f, 0.42f, 0.09f, angleDeg + 35f)
                drawOrientedRect(shapeRenderer, x + dir * 0.24f, y + 0.02f, 0.42f, 0.09f, angleDeg - 35f)
            }
            "kunai" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.24f, y + 0.12f, 0.44f, 0.08f, angleDeg)
            }
            "energy_shield" -> {
                val torsoPos = fighter.rig.torso.position
                val sx = torsoPos.x + dir * if (fighter.hurtbox.isBlocking) 0.44f else 0.30f
                drawOrientedRect(shapeRenderer, sx, torsoPos.y + 0.05f, 0.16f, 0.90f, 0f)
            }
            "laptop" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.32f, y + 0.14f, 0.58f, 0.38f, angleDeg)
            }
            "guitar" -> {
                shapeRenderer.circle(x + dir * 0.22f, y + 0.08f, 0.22f, 12)
                drawOrientedRect(shapeRenderer, x + dir * 0.56f, y + 0.18f, 0.65f, 0.09f, angleDeg + dir * 15f)
            }
            "ice_cream" -> {
                shapeRenderer.color = Color.valueOf("#E6B87A")
                shapeRenderer.triangle(x + dir * 0.12f, y - 0.12f, x + dir * 0.02f, y + 0.16f, x + dir * 0.24f, y + 0.16f)
                shapeRenderer.color = Color.valueOf(def.colorHex)
                shapeRenderer.circle(x + dir * 0.13f, y + 0.24f, 0.16f, 12)
            }
            "bomb", "snowball", "football", "basketball" -> {
                shapeRenderer.circle(x + dir * 0.20f, y + 0.12f, 0.22f, 14)
            }
            "grapple", "magnet" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.30f, y + 0.12f, 0.55f, 0.10f, angleDeg)
                shapeRenderer.circle(x + dir * 0.58f, y + 0.12f, 0.14f, 8)
            }
            "scepter", "thunderbolt" -> {
                drawOrientedRect(shapeRenderer, x + dir * 0.36f, y + 0.12f, 0.78f, 0.08f, angleDeg)
                shapeRenderer.circle(x + dir * 0.76f, y + 0.12f, 0.15f, 12)
            }
            else -> { // sword
                drawOrientedRect(shapeRenderer, x + dir * 0.38f, y + 0.15f, 0.96f, 0.09f, angleDeg)
                drawOrientedRect(shapeRenderer, x + dir * 0.08f, y + 0.15f, 0.09f, 0.28f, angleDeg)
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
