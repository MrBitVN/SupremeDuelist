package com.stickclasharena.physics

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.data.StandUpConfig

/**
 * Active PD balance and ground-spring controller.
 * Keeps ALIVE ragdolls upright and standing; disables automatically when STUNNED/KO/OOB
 * so the stickman goes fully limp.
 */
class StandUpController(private val config: StandUpConfig) {
    private val rayStart = Vector2()
    private val rayEnd = Vector2()

    fun update(world: World, rig: RagdollRig): Boolean {
        if (rig.state != RagdollState.ALIVE) {
            rig.groundVelocityX = 0f
            return false
        }

        val hit = findGround(world, rig)
        if (hit != null) {
            rig.groundVelocityX = hit.second
            val currentHeight = rig.torso.position.y - hit.first
            val heightError = config.targetTorsoHeightAboveGround - currentHeight
            val springForce = heightError * config.standSpringStiffness -
                rig.torso.linearVelocity.y * config.standSpringDamping
            val clampedForce = springForce.coerceIn(-config.maxStandForce * 0.25f, config.maxStandForce)
            rig.torso.applyForceToCenter(0f, clampedForce, true)
        } else {
            rig.groundVelocityX = 0f
        }

        applyUprightTorque(
            rig.torso,
            config.torsoUprightStiffness,
            config.torsoUprightDamping,
            config.maxTorsoTorque
        )
        applyUprightTorque(
            rig.head,
            config.headUprightStiffness,
            config.headUprightDamping,
            config.maxHeadTorque
        )
        applyUprightTorque(rig.thighL, config.legUprightStiffness, config.legUprightDamping, config.maxLegTorque)
        applyUprightTorque(rig.thighR, config.legUprightStiffness, config.legUprightDamping, config.maxLegTorque)
        applyUprightTorque(rig.shinL, config.legUprightStiffness, config.legUprightDamping, config.maxLegTorque)
        applyUprightTorque(rig.shinR, config.legUprightStiffness, config.legUprightDamping, config.maxLegTorque)
        return hit != null
    }

    private fun applyUprightTorque(body: Body, stiffness: Float, damping: Float, maxTorque: Float) {
        val angle = normalizeAngle(body.angle)
        val torque = (-angle * stiffness - body.angularVelocity * damping)
            .coerceIn(-maxTorque, maxTorque)
        body.applyTorque(torque, true)
    }

    private fun findGround(world: World, rig: RagdollRig): Pair<Float, Float>? {
        rayStart.set(rig.torso.position.x, rig.torso.position.y)
        rayEnd.set(rig.torso.position.x, rig.torso.position.y - config.maxGroundRayDistance)

        var closestFraction = 1f
        var hitY: Float? = null
        var groundVelX = 0f

        world.rayCast({ fixture, point, _, fraction ->
            if (fixture.filterData.groupIndex == rig.groupIndex || fixture.isSensor) {
                return@rayCast -1f
            }
            if (fraction < closestFraction) {
                closestFraction = fraction
                hitY = point.y
                groundVelX = fixture.body.linearVelocity.x
            }
            fraction
        }, rayStart, rayEnd)

        return hitY?.let { it to groundVelX }
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle % MathUtils.PI2
        if (a > MathUtils.PI) a -= MathUtils.PI2
        if (a < -MathUtils.PI) a += MathUtils.PI2
        return a
    }
}
