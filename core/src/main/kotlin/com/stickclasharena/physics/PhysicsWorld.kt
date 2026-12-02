package com.stickclasharena.physics

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.data.PhysicsConfig
import kotlin.math.min

/**
 * Fixed-timestep Box2D world wrapper with velocity clamping to prevent
 * tunneling or joint explosions.
 */
class PhysicsWorld(private val config: PhysicsConfig) {
    val world: World = World(Vector2(config.gravityX, config.gravityY), true)
    private var accumulator: Float = 0f
    private val tempBodies = com.badlogic.gdx.utils.Array<com.badlogic.gdx.physics.box2d.Body>()

    fun step(deltaSeconds: Float, onFixedStep: (Float) -> Unit) {
        val clampedDelta = min(deltaSeconds, config.maxFrameDelta)
        accumulator += clampedDelta

        while (accumulator >= config.fixedTimeStep) {
            onFixedStep(config.fixedTimeStep)
            world.step(
                config.fixedTimeStep,
                config.velocityIterations,
                config.positionIterations
            )
            clampAllVelocities()
            accumulator -= config.fixedTimeStep
        }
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
