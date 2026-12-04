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
    private var joyJumpWasUp = false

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
            attackCenter.set(regionRight - marginX - attackRadius * 1.15f, bottomY + marginY + attackRadius * 0.95f)
            abilityCenterSet(attackCenter, s, -1f)
        } else {
            joyCenter.set(regionRight - marginX - joyBaseRadius, bottomY + marginY + joyBaseRadius)
            attackCenter.set(regionLeft + marginX + attackRadius * 1.15f, bottomY + marginY + attackRadius * 0.95f)
            abilityCenterSet(attackCenter, s, 1f)
        }
        joyKnob.set(joyCenter)
    }

    private fun abilityCenterSet(atk: Vector2, s: Float, sideDir: Float) {
        // Arc of 3 buttons: Ability (upper-inner), Jump/Dash (upper-outer), Weapon Attack (bottom)
        dashCenter.set(atk.x + sideDir * (attackRadius + dashRadius * 1.35f), atk.y + attackRadius * 0.95f)
        jumpCenter.set(atk.x + sideDir * (dashRadius * 0.15f), atk.y + attackRadius + jumpRadius * 1.25f)
    }

    fun onTouchDown(x: Float, y: Float, pointer: Int): Boolean {
        if (attackPointer == -1 && dist(x, y, attackCenter) <= attackRadius * 1.40f) {
            attackPointer = pointer
            attackJustPressed = true
            return true
        }
        if (jumpPointer == -1 && dist(x, y, jumpCenter) <= jumpRadius * 1.45f) {
            jumpPointer = pointer
            jumpJustPressed = true
            jumpHeld = true
            return true
        }
        if (dashPointer == -1 && dist(x, y, dashCenter) <= dashRadius * 1.40f) {
            dashPointer = pointer
            dashJustPressed = true
            return true
        }
        if (joyPointer == -1 && dist(x, y, joyCenter) <= joyBaseRadius * 1.85f) {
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
        val a = opacity.coerceIn(0.25f, 1f)

        // Translucent blue joystick ring + 4 arrow marks + thumb knob
        sr.color = Color(0.10f, 0.45f, 0.85f, a * 0.55f)
        sr.circle(joyCenter.x, joyCenter.y, joyBaseRadius, 32)
        sr.color = Color(0.22f, 0.64f, 0.98f, a * 0.72f)
        sr.circle(joyCenter.x, joyCenter.y, joyBaseRadius * 0.86f, 32)

        // 4 directional arrow triangles
        val ar = joyBaseRadius * 0.68f
        val asz = joyBaseRadius * 0.16f
        sr.color = Color(0.08f, 0.28f, 0.55f, a * 0.85f)
        sr.triangle(joyCenter.x, joyCenter.y + ar + asz, joyCenter.x - asz, joyCenter.y + ar - asz * 0.4f, joyCenter.x + asz, joyCenter.y + ar - asz * 0.4f)
        sr.triangle(joyCenter.x, joyCenter.y - ar - asz, joyCenter.x - asz, joyCenter.y - ar + asz * 0.4f, joyCenter.x + asz, joyCenter.y - ar + asz * 0.4f)
        sr.triangle(joyCenter.x - ar - asz, joyCenter.y, joyCenter.x - ar + asz * 0.4f, joyCenter.y + asz, joyCenter.x - ar + asz * 0.4f, joyCenter.y - asz)
        sr.triangle(joyCenter.x + ar + asz, joyCenter.y, joyCenter.x + ar - asz * 0.4f, joyCenter.y + asz, joyCenter.x + ar - asz * 0.4f, joyCenter.y - asz)

        // Thumb knob
        sr.color = Color(0.08f, 0.42f, 0.86f, a * 0.95f)
        sr.circle(joyKnob.x, joyKnob.y, joyKnobRadius, 24)
        sr.color = Color(0.32f, 0.74f, 1.0f, a * 0.75f)
        sr.circle(joyKnob.x, joyKnob.y + joyKnobRadius * 0.14f, joyKnobRadius * 0.72f, 20)

        // Three round gradient buttons: Ability, Jump/Dash, Weapon Attack
        val dashReady = fighter.dashCooldownTimer <= 0f
        drawRoundActionButton(sr, dashCenter, dashRadius, dashPointer != -1, a, ready = dashReady)
        drawRoundActionButton(sr, jumpCenter, jumpRadius, jumpPointer != -1, a, ready = true)
        drawRoundActionButton(sr, attackCenter, attackRadius, attackPointer != -1, a, ready = true)

        // White icons inside the 3 buttons
        drawAbilityIcon(sr, dashCenter.x, dashCenter.y, dashRadius * 0.52f)
        drawJumpIcon(sr, jumpCenter.x, jumpCenter.y, jumpRadius * 0.52f)
        drawAttackIcon(sr, attackCenter.x, attackCenter.y, attackRadius * 0.54f)
    }

    private fun drawRoundActionButton(
        sr: ShapeRenderer,
        center: Vector2,
        baseR: Float,
        pressed: Boolean,
        alpha: Float,
        ready: Boolean
    ) {
        val scale = if (pressed) 1.12f else 1.0f
        val r = baseR * scale
        if (pressed) {
            sr.color = Color(0.45f, 0.85f, 1f, 0.35f)
            sr.circle(center.x, center.y, r * 1.24f, 28)
        }
        // Outer ring
        sr.color = if (ready) Color(0.12f, 0.48f, 0.88f, alpha * 0.85f) else Color(0.22f, 0.28f, 0.38f, alpha * 0.65f)
        sr.circle(center.x, center.y, r, 28)
        // Inner gradient-like highlight
        sr.color = if (ready) Color(0.24f, 0.68f, 0.98f, alpha * 0.75f) else Color(0.30f, 0.36f, 0.46f, alpha * 0.55f)
        sr.circle(center.x, center.y + r * 0.08f, r * 0.82f, 24)
    }

    private fun drawAbilityIcon(sr: ShapeRenderer, cx: Float, cy: Float, s: Float) {
        sr.color = Color.WHITE
        sr.circle(cx, cy + s * 0.42f, s * 0.24f, 12)
        sr.rectLine(cx, cy + s * 0.20f, cx, cy - s * 0.25f, s * 0.16f)
        sr.rectLine(cx - s * 0.38f, cy + s * 0.05f, cx + s * 0.38f, cy + s * 0.05f, s * 0.14f)
        sr.rectLine(cx, cy - s * 0.25f, cx - s * 0.30f, cy - s * 0.65f, s * 0.15f)
        sr.rectLine(cx, cy - s * 0.25f, cx + s * 0.30f, cy - s * 0.65f, s * 0.15f)
    }

    private fun drawJumpIcon(sr: ShapeRenderer, cx: Float, cy: Float, s: Float) {
        sr.color = Color.WHITE
        sr.circle(cx + s * 0.15f, cy + s * 0.48f, s * 0.22f, 12)
        sr.rectLine(cx + s * 0.05f, cy + s * 0.25f, cx - s * 0.10f, cy - s * 0.20f, s * 0.16f)
        sr.rectLine(cx + s * 0.05f, cy + s * 0.12f, cx + s * 0.48f, cy + s * 0.36f, s * 0.14f)
        sr.rectLine(cx - s * 0.10f, cy - s * 0.20f, cx - s * 0.46f, cy - s * 0.55f, s * 0.15f)
        sr.rectLine(cx - s * 0.10f, cy - s * 0.20f, cx + s * 0.32f, cy - s * 0.52f, s * 0.15f)
    }

    private fun drawAttackIcon(sr: ShapeRenderer, cx: Float, cy: Float, s: Float) {
        sr.color = Color.WHITE
        // Sword blade + crossguard + hilt
        sr.rectLine(cx - s * 0.55f, cy - s * 0.55f, cx + s * 0.62f, cy + s * 0.62f, s * 0.24f)
        sr.rectLine(cx - s * 0.48f, cy - s * 0.02f, cx - s * 0.02f, cy - s * 0.48f, s * 0.18f)
    }

    fun renderLabels(batch: SpriteBatch, font: BitmapFont, fighter: FighterController, density: Float) {
        // White icons replace text labels on the 3 round buttons; only show cooldown if Ability is cooling down
        if (fighter.dashCooldownTimer > 0f) {
            font.draw(batch, String.format("%.1f", fighter.dashCooldownTimer), dashCenter.x - 10f * density, dashCenter.y + 5f * density)
        }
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
            joyJumpWasUp = false
        } else {
            val remapped = (normMag - dead) / (1f - dead)
            moveX = cos(angle) * remapped
            aimY = sin(angle) * remapped
            if (aimY > 0.52f) {
                if (!joyJumpWasUp) {
                    jumpJustPressed = true
                    joyJumpWasUp = true
                }
                jumpHeld = true
            } else if (aimY < 0.35f) {
                joyJumpWasUp = false
                if (jumpPointer == -1) jumpHeld = false
            }
        }
    }

    private fun dist(x: Float, y: Float, c: Vector2): Float = hypot(x - c.x, y - c.y)
}
