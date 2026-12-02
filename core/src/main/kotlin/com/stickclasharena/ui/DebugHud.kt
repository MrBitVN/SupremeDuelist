package com.stickclasharena.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector3
import com.stickclasharena.data.DebugTestConfig
import com.stickclasharena.physics.RagdollRig
import java.util.Locale

/**
 * Phase 1 debug HUD: displays FPS, fighter states/velocities, and interactive
 * test buttons (Impulse, Limp, 2/4 Ragdolls, Reset, Debug Overlay).
 */
class DebugHud(
    private val config: DebugTestConfig,
    private val onImpulse: () -> Unit,
    private val onToggleLimp: () -> Unit,
    private val onToggleFourRagdolls: () -> Unit,
    private val onReset: () -> Unit,
    private val onToggleDebug: () -> Unit
) : InputAdapter() {
    data class Button(val label: String, val bounds: Rectangle, val action: () -> Unit)

    private val camera = OrthographicCamera()
    private val batch = SpriteBatch()
    private val font = BitmapFont().apply {
        data.setScale(1.35f * config.hudScale)
    }
    private val touchPoint = Vector3()
    private val buttons = mutableListOf<Button>()

    var debugEnabled: Boolean = true
    var fourRagdollsEnabled: Boolean = false
    var oobEventCount: Int = 0

    fun resize(width: Int, height: Int) {
        camera.setToOrtho(false, width.toFloat(), height.toFloat())
        camera.update()
        rebuildButtons(width.toFloat(), height.toFloat())
    }

    private fun rebuildButtons(screenWidth: Float, screenHeight: Float) {
        buttons.clear()
        val bw = config.buttonWidth
        val bh = config.buttonHeight
        val margin = config.buttonMargin
        val y = margin

        val specs = listOf(
            "Impulse" to onImpulse,
            "Limp" to onToggleLimp,
            "2/4 Ragdolls" to onToggleFourRagdolls,
            "Reset" to onReset,
            "Debug" to onToggleDebug
        )
        val totalWidth = specs.size * bw + (specs.size - 1) * margin
        var startX = (screenWidth - totalWidth) * 0.5f
        if (startX < margin) startX = margin

        for ((label, action) in specs) {
            buttons.add(Button(label, Rectangle(startX, y, bw, bh), action))
            startX += bw + margin
        }
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
        for (btn in buttons) {
            if (btn.bounds.contains(touchPoint.x, touchPoint.y)) {
                btn.action()
                return true
            }
        }
        return false
    }

    fun render(shapeRenderer: ShapeRenderer, rigs: List<RagdollRig>) {
        shapeRenderer.projectionMatrix = camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        for (btn in buttons) {
            shapeRenderer.color = Color(0.16f, 0.20f, 0.28f, 0.9f)
            shapeRenderer.rect(btn.bounds.x, btn.bounds.y, btn.bounds.width, btn.bounds.height)
        }
        shapeRenderer.end()

        shapeRenderer.begin(ShapeRenderer.ShapeType.Line)
        for (btn in buttons) {
            shapeRenderer.color = Color(0.45f, 0.62f, 0.85f, 1f)
            shapeRenderer.rect(btn.bounds.x, btn.bounds.y, btn.bounds.width, btn.bounds.height)
        }
        shapeRenderer.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        font.color = Color.WHITE
        for (btn in buttons) {
            val textX = btn.bounds.x + 14f
            val textY = btn.bounds.y + btn.bounds.height * 0.62f
            font.draw(batch, btn.label, textX, textY)
        }

        if (debugEnabled) {
            var y = camera.viewportHeight - config.buttonMargin
            val lineStep = 26f
            font.color = Color(0.45f, 1f, 0.55f, 1f)
            font.draw(
                batch,
                "FPS: ${Gdx.graphics.framesPerSecond} | Ragdolls: ${rigs.size} | OOB Events: $oobEventCount",
                config.buttonMargin,
                y
            )
            y -= lineStep
            font.color = Color(0.85f, 0.92f, 1f, 1f)
            for (rig in rigs) {
                val vel = rig.torso.linearVelocity
                val vx = String.format(Locale.US, "%.2f", vel.x)
                val vy = String.format(Locale.US, "%.2f", vel.y)
                font.draw(
                    batch,
                    "F${rig.fighterId} [${rig.state}] vel=($vx, $vy)",
                    config.buttonMargin,
                    y
                )
                y -= lineStep
            }
        }
        batch.end()
    }

    fun dispose() {
        batch.dispose()
        font.dispose()
    }
}
