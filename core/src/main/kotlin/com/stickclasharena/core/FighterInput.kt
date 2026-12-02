package com.stickclasharena.core

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input

/**
 * Platform- and device-agnostic fighter input snapshot for one frame.
 * Shared by touch controls, keyboard/gamepad, 2P split touch, and AI.
 */
data class FighterInputState(
    val moveX: Float = 0f,
    val aimY: Float = 0f,
    val jumpPressed: Boolean = false,
    val jumpHeld: Boolean = false,
    val dashPressed: Boolean = false,
    val attackPressed: Boolean = false,
    val attackHeld: Boolean = false
)

interface InputSource {
    fun poll(): FighterInputState
}

object DummyInputSource : InputSource {
    private val neutral = FighterInputState()
    override fun poll(): FighterInputState = neutral
}

class KeyboardInputSource : InputSource {
    private var prevJump = false
    private var prevDash = false
    private var prevAttack = false

    override fun poll(): FighterInputState {
        var moveX = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) moveX -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) moveX += 1f

        val jumpHeld = Gdx.input.isKeyPressed(Input.Keys.W) ||
            Gdx.input.isKeyPressed(Input.Keys.UP) ||
            Gdx.input.isKeyPressed(Input.Keys.SPACE)
        val dashHeld = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) ||
            Gdx.input.isKeyPressed(Input.Keys.J)
        val attackHeld = Gdx.input.isKeyPressed(Input.Keys.K) ||
            Gdx.input.isKeyPressed(Input.Keys.F) ||
            Gdx.input.isKeyPressed(Input.Keys.ENTER)

        val state = FighterInputState(
            moveX = moveX,
            jumpPressed = jumpHeld && !prevJump,
            jumpHeld = jumpHeld,
            dashPressed = dashHeld && !prevDash,
            attackPressed = attackHeld && !prevAttack,
            attackHeld = attackHeld
        )
        prevJump = jumpHeld
        prevDash = dashHeld
        prevAttack = attackHeld
        return state
    }
}

class P2KeyboardInputSource : InputSource {
    private var prevJump = false
    private var prevDash = false
    private var prevAttack = false

    override fun poll(): FighterInputState {
        var moveX = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.LEFT)) moveX -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT)) moveX += 1f

        val jumpHeld = Gdx.input.isKeyPressed(Input.Keys.UP)
        val dashHeld = Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT) ||
            Gdx.input.isKeyPressed(Input.Keys.SLASH)
        val attackHeld = Gdx.input.isKeyPressed(Input.Keys.ENTER) ||
            Gdx.input.isKeyPressed(Input.Keys.PERIOD)

        val state = FighterInputState(
            moveX = moveX,
            jumpPressed = jumpHeld && !prevJump,
            jumpHeld = jumpHeld,
            dashPressed = dashHeld && !prevDash,
            attackPressed = attackHeld && !prevAttack,
            attackHeld = attackHeld
        )
        prevJump = jumpHeld
        prevDash = dashHeld
        prevAttack = attackHeld
        return state
    }
}

class CompositeInputSource(private val sources: List<InputSource>) : InputSource {
    override fun poll(): FighterInputState {
        var moveX = 0f
        var aimY = 0f
        var jumpPressed = false
        var jumpHeld = false
        var dashPressed = false
        var attackPressed = false
        var attackHeld = false

        for (src in sources) {
            val s = src.poll()
            if (kotlin.math.abs(s.moveX) > kotlin.math.abs(moveX)) moveX = s.moveX
            if (kotlin.math.abs(s.aimY) > kotlin.math.abs(aimY)) aimY = s.aimY
            jumpPressed = jumpPressed || s.jumpPressed
            jumpHeld = jumpHeld || s.jumpHeld
            dashPressed = dashPressed || s.dashPressed
            attackPressed = attackPressed || s.attackPressed
            attackHeld = attackHeld || s.attackHeld
        }
        return FighterInputState(moveX, aimY, jumpPressed, jumpHeld, dashPressed, attackPressed, attackHeld)
    }
}
