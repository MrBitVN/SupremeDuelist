package com.stickclasharena.physics

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.data.PhysicsConfig
import kotlin.math.min

/**
 * Fixed-timestep (1/60s) Box2D world wrapper with render interpolation alpha,
 * velocity clamping, step-time profiling, and zero per-frame allocations.
 */
class PhysicsWorld(private val config: PhysicsConfig) {
    val world: World = World(Vector2(config.gravityX, config.gravityY), true)
    private var accumulator: Float = 0f
    private val tempBodies = com.badlogic.gdx.utils.Array<Body>()

    var interpolationAlpha: Float = 1f
        private set
    var lastPhysicsStepMs: Float = 0f
        private set

    fun step(
        deltaSeconds: Float,
        beforeStep: () -> Unit = {},
        onFixedStep: (Float) -> Unit
    ) {
        val clampedDelta = min(deltaSeconds, config.maxFrameDelta)
        accumulator += clampedDelta

        var totalStepNs = 0L
        while (accumulator >= config.fixedTimeStep) {
            beforeStep()
            val t0 = System.nanoTime()
            onFixedStep(config.fixedTimeStep)
            world.step(
                config.fixedTimeStep,
                config.velocityIterations,
                config.positionIterations
            )
            clampAllVelocities()
            totalStepNs += System.nanoTime() - t0
            accumulator -= config.fixedTimeStep
        }
        if (totalStepNs > 0L) {
            lastPhysicsStepMs = totalStepNs / 1_000_000f
        }
        interpolationAlpha = (accumulator / config.fixedTimeStep).coerceIn(0f, 1f)
    }

    // Overload preserving existing 2-arg call sites
    fun step(deltaSeconds: Float, onFixedStep: (Float) -> Unit) {
        step(deltaSeconds, {}, onFixedStep)
    }

    private fun clampAllVelocities() {
        world.getBodies(tempBodies)
        for (i in 0 until tempBodies.size) {
            val body = tempBodies[i]
            if (body.type != BodyDef.BodyType.DynamicBody) continue
            val vel = body.linearVelocity
            val clampedX = vel.x.coerceIn(-config.maxVelocityX, config.maxVelocityX)
            val clampedY = vel.y.coerceIn(-config.maxVelocityY, config.maxVelocityY)
            if (clampedX != vel.x || clampedY != vel.y) {
                body.setLinearVelocity(clampedX, clampedY)
            }
        }
    }

    fun dispose() {
        world.dispose()
    }
}
