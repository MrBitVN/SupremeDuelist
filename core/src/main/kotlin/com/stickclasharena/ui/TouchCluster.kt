package com.stickclasharena.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.stickclasharena.characters.FighterController
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.core.InputSource
import com.stickclasharena.data.ControlsConfig
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Independent multi-touch control cluster (joystick + Dash, Attack + Jump).
 * Can be laid out full-screen (1P) or inside a left/right half-screen zone (2P Local).
 */
class TouchCluster(
    private val controls: ControlsConfig,
    var mirrored: Boolean,
    private val accentColor: Color
) : InputSource {
    var opacity: Float = 0.72f

    val joyCenter = Vector2()
    val joyKnob = Vector2()
    var joyBaseRadius = 64f
        private set
    var joyKnobRadius = 28f
        private set
    private var joyPointer = -1
    private var moveX = 0f
    private var aimY = 0f

    val dashCenter = Vector2()
    var dashRadius = 30f
        private set
    private var dashPointer = -1
    private var dashJustPressed = false

    val attackCenter = Vector2()
    var attackRadius = 44f
        private set
    private var attackPointer = -1
    private var attackJustPressed = false

    val jumpCenter = Vector2()
    var jumpRadius = 32f
        private set
    private var jumpPointer = -1
    private var jumpJustPressed = false
    private var jumpHeld = false

    fun layout(regionLeft: Float, regionRight: Float, bottomY: Float, scale: Float, density: Float) {
        val regionWidth = (regionRight - regionLeft).coerceAtLeast(100f)
        // Fit comfortably inside half-screen on both phones and tablets
        val maxFitScale = regionWidth / (420f * density)
        val s = min(scale, maxFitScale.coerceAtLeast(0.55f)) * density

        joyBaseRadius = controls.joystickBaseRadiusDp * s
        joyKnobRadius = controls.joystickKnobRadiusDp * s
        dashRadius = controls.dashButtonRadiusDp * s
        attackRadius = controls.attackButtonRadiusDp * s
        jumpRadius = controls.jumpButtonRadiusDp * s

        val marginX = controls.joystickMarginLeftDp * s * 0.85f
        val marginY = controls.joystickMarginBottomDp * s * 0.85f

        if (!mirrored) {
            joyCenter.set(regionLeft + marginX + joyBaseRadius, bottomY + marginY + joyBaseRadius)
            dashCenter.set(
                joyCenter.x + joyBaseRadius + controls.dashButtonOffsetXFromJoystickDp * s * 0.65f,
                joyCenter.y - joyBaseRadius * 0.2f
            )
            attackCenter.set(regionRight - marginX - attackRadius, bottomY + marginY + attackRadius)
            jumpCenter.set(
                attackCenter.x - attackRadius - controls.jumpButtonOffsetXFromAttackDp * s * 0.65f,
                attackCenter.y + controls.jumpButtonOffsetYFromAttackDp * s
            )
        } else {
            joyCenter.set(regionRight - marginX - joyBaseRadius, bottomY + marginY + joyBaseRadius)
            dashCenter.set(
                joyCenter.x - joyBaseRadius - controls.dashButtonOffsetXFromJoystickDp * s * 0.65f,
                joyCenter.y - joyBaseRadius * 0.2f
            )
            attackCenter.set(regionLeft + marginX + attackRadius, bottomY + marginY + attackRadius)
            jumpCenter.set(
                attackCenter.x + attackRadius + controls.jumpButtonOffsetXFromAttackDp * s * 0.65f,
                attackCenter.y + controls.jumpButtonOffsetYFromAttackDp * s
            )
        }
        joyKnob.set(joyCenter)
    }

    fun onTouchDown(x: Float, y: Float, pointer: Int): Boolean {
        if (attackPointer == -1 && dist(x, y, attackCenter) <= attackRadius * 1.2f) {
            attackPointer = pointer
            attackJustPressed = true
            return true
        }
        if (jumpPointer == -1 && dist(x, y, jumpCenter) <= jumpRadius * 1.25f) {
            jumpPointer = pointer
            jumpJustPressed = true
            jumpHeld = true
            return true
        }
        if (dashPointer == -1 && dist(x, y, dashCenter) <= dashRadius * 1.25f) {
            dashPointer = pointer
            dashJustPressed = true
            return true
        }
        if (joyPointer == -1 && dist(x, y, joyCenter) <= joyBaseRadius * 1.6f) {
            joyPointer = pointer
            updateJoystick(x, y)
            return true
        }
        return false
    }

    fun onTouchDragged(x: Float, y: Float, pointer: Int): Boolean {
        if (pointer != joyPointer) return false
        updateJoystick(x, y)
        return true
    }

    fun onTouchUp(pointer: Int): Boolean {
        if (pointer == joyPointer) {
            joyPointer = -1
            joyKnob.set(joyCenter)
            moveX = 0f
            aimY = 0f
            return true
        }
        if (pointer == attackPointer) {
            attackPointer = -1
            return true
        }
        if (pointer == jumpPointer) {
            jumpPointer = -1
            jumpHeld = false
            return true
        }
        if (pointer == dashPointer) {
            dashPointer = -1
            return true
        }
        return false
    }

    fun reset() {
        joyPointer = -1
        attackPointer = -1
        jumpPointer = -1
        dashPointer = -1
        joyKnob.set(joyCenter)
        moveX = 0f
        aimY = 0f
        jumpHeld = false
        jumpJustPressed = false
        dashJustPressed = false
        attackJustPressed = false
    }

    override fun poll(): FighterInputState {
        val state = FighterInputState(
            moveX = moveX,
            aimY = aimY,
            jumpPressed = jumpJustPressed,
            jumpHeld = jumpHeld,
            dashPressed = dashJustPressed,
            attackPressed = attackJustPressed,
            attackHeld = attackPointer != -1
        )
        jumpJustPressed = false
        dashJustPressed = false
        attackJustPressed = false
        return state
    }

    fun renderShapes(sr: ShapeRenderer, fighter: FighterController) {
        val a = opacity.coerceIn(0.2f, 1f)
        sr.color = Color(0.18f, 0.22f, 0.30f, a * 0.6f)
        sr.circle(joyCenter.x, joyCenter.y, joyBaseRadius, 28)
        sr.color = Color(accentColor.r, accentColor.g, accentColor.b, a)
        sr.circle(joyKnob.x, joyKnob.y, joyKnobRadius, 22)

        val dashReady = fighter.dashCooldownTimer <= 0f
        sr.color = if (dashReady) Color(0.20f, 0.72f, 1.0f, a * 0.9f) else Color(0.25f, 0.28f, 0.34f, a * 0.7f)
        sr.circle(dashCenter.x, dashCenter.y, dashRadius, 24)

        sr.color = if (jumpPointer != -1) Color(0.45f, 0.95f, 0.55f, 0.95f) else Color(0.28f, 0.82f, 0.45f, a * 0.9f)
        sr.circle(jumpCenter.x, jumpCenter.y, jumpRadius, 24)

        sr.color = if (attackPointer != -1) Color(1.0f, 0.48f, 0.32f, 0.95f) else Color(0.95f, 0.32f, 0.26f, a * 0.95f)
        sr.circle(attackCenter.x, attackCenter.y, attackRadius, 28)
    }

    fun renderLabels(batch: SpriteBatch, font: BitmapFont, fighter: FighterController, density: Float) {
        val dashReady = fighter.dashCooldownTimer <= 0f
        val dashTxt = if (dashReady) "DASH" else String.format("%.1f", fighter.dashCooldownTimer)
        font.draw(batch, dashTxt, dashCenter.x - 16f * density, dashCenter.y + 5f * density)
        font.draw(batch, "JMP", jumpCenter.x - 14f * density, jumpCenter.y + 5f * density)
        font.draw(batch, "ATK", attackCenter.x - 14f * density, attackCenter.y + 5f * density)
    }

    private fun updateJoystick(x: Float, y: Float) {
        val dx = x - joyCenter.x
        val dy = y - joyCenter.y
        val distance = hypot(dx, dy)
        val clamped = distance.coerceAtMost(joyBaseRadius)
        val angle = atan2(dy, dx)
        joyKnob.set(joyCenter.x + cos(angle) * clamped, joyCenter.y + sin(angle) * clamped)

        val normMag = clamped / joyBaseRadius
        val dead = controls.joystickDeadZone
        if (normMag < dead) {
            moveX = 0f
            aimY = 0f
        } else {
            val remapped = (normMag - dead) / (1f - dead)
            moveX = cos(angle) * remapped
            aimY = sin(angle) * remapped
        }
    }

    private fun dist(x: Float, y: Float, c: Vector2): Float = hypot(x - c.x, y - c.y)
}
