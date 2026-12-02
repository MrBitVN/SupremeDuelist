package com.stickclasharena.modes

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.CircleShape
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.World
import kotlin.math.abs

enum class SportsKind {
    FOOTBALL,
    BASKETBALL
}

/**
 * Football & Basketball Mini-Game mode with a physics ball,
 * left/right goals or hoops, score tracking, and optional Unarmed play.
 */
class SportsMode(
    var kind: SportsKind = SportsKind.FOOTBALL,
    var unarmedOnly: Boolean = true
) {
    var ball: Body? = null
        private set
    var p1Score: Int = 0
        private set
    var p2Score: Int = 0
        private set
    var timerSeconds: Float = 60f
        private set
    var isFinished: Boolean = false
        private set

    private val ballRadius = 0.48f

    fun start(world: World) {
        destroyBall(world)
        p1Score = 0
        p2Score = 0
        timerSeconds = 60f
        isFinished = false
        spawnBall(world)
    }

    private fun spawnBall(world: World) {
        val def = BodyDef().apply {
            type = BodyDef.BodyType.DynamicBody
            position.set(0f, 3.2f)
            linearDamping = 0.15f
        }
        val b = world.createBody(def)
        val shape = CircleShape().apply { radius = ballRadius }
        b.createFixture(
            FixtureDef().apply {
                this.shape = shape
                density = 0.65f
                friction = 0.4f
                restitution = 0.80f
            }
        )
        shape.dispose()
        ball = b
    }

    fun update(dt: Float, oobY: Float) {
        if (isFinished) return
        timerSeconds = (timerSeconds - dt).coerceAtLeast(0f)
        if (timerSeconds <= 0f) {
            isFinished = true
            return
        }

        val b = ball ?: return
        val pos = b.position

        if (kind == SportsKind.FOOTBALL) {
            if (pos.x <= -8.4f && pos.y in -2.2f..1.4f) {
                p2Score++
                resetBall()
            } else if (pos.x >= 8.4f && pos.y in -2.2f..1.4f) {
                p1Score++
                resetBall()
            }
        } else {
            if (abs(pos.x + 7.2f) <= 0.85f && abs(pos.y - 2.6f) <= 0.75f && b.linearVelocity.y < 0f) {
                p2Score++
                resetBall()
            } else if (abs(pos.x - 7.2f) <= 0.85f && abs(pos.y - 2.6f) <= 0.75f && b.linearVelocity.y < 0f) {
                p1Score++
                resetBall()
            }
        }

        if (pos.y < oobY) {
            resetBall()
        }
    }

    private fun resetBall() {
        val b = ball ?: return
        b.setTransform(0f, 3.2f, 0f)
        b.setLinearVelocity(0f, 0f)
        b.angularVelocity = 0f
    }

    fun render(sr: ShapeRenderer) {
        // Goals or Hoops
        if (kind == SportsKind.FOOTBALL) {
            sr.color = Color(0.2f, 0.75f, 1f, 0.45f)
            sr.rect(-9.0f, -1.6f, 0.8f, 2.8f)
            sr.color = Color(1f, 0.35f, 0.35f, 0.45f)
            sr.rect(8.2f, -1.6f, 0.8f, 2.8f)
        } else {
            sr.color = Color(0.2f, 0.75f, 1f, 0.85f)
            sr.rect(-8.0f, 2.4f, 1.6f, 0.22f)
            sr.color = Color(1f, 0.35f, 0.35f, 0.85f)
            sr.rect(6.4f, 2.4f, 1.6f, 0.22f)
        }

        val b = ball ?: return
        sr.color = if (kind == SportsKind.FOOTBALL) Color.WHITE else Color(0.98f, 0.55f, 0.1f, 1f)
        sr.circle(b.position.x, b.position.y, ballRadius, 20)
    }

    fun destroyBall(world: World) {
        ball?.let { world.destroyBody(it) }
        ball = null
    }
}
