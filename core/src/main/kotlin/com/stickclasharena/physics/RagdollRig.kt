package com.stickclasharena.physics

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.Joint
import com.badlogic.gdx.physics.box2d.World

enum class RagdollState {
    ALIVE,
    STUNNED,
    KO,
    OOB
}

/**
 * Holds the 10 Box2D bodies and 9 revolute joints for a single stickman fighter.
 */
class RagdollRig(
    val fighterId: Int,
    val groupIndex: Short,
    val head: Body,
    val torso: Body,
    val upperArmL: Body,
    val forearmL: Body,
    val upperArmR: Body,
    val forearmR: Body,
    val thighL: Body,
    val shinL: Body,
    val thighR: Body,
    val shinR: Body,
    val joints: List<Joint>
) {
    val allBodies: List<Body> = listOf(
        head, torso,
        upperArmL, forearmL,
        upperArmR, forearmR,
        thighL, shinL,
        thighR, shinR
    )

    var state: RagdollState = RagdollState.ALIVE
    var stunTimer: Float = 0f
    var groundVelocityX: Float = 0f

    fun updateTimers(dt: Float) {
        if (state == RagdollState.STUNNED) {
            stunTimer -= dt
            if (stunTimer <= 0f) {
                stunTimer = 0f
                state = RagdollState.ALIVE
            }
        }
    }

    fun applyImpulseToTorso(impulseX: Float, impulseY: Float, stunDuration: Float) {
        torso.applyLinearImpulse(Vector2(impulseX, impulseY), torso.worldCenter, true)
        if (state == RagdollState.ALIVE && stunDuration > 0f) {
            state = RagdollState.STUNNED
            stunTimer = stunDuration
        }
    }

    fun toggleLimp(stunDuration: Float) {
        when (state) {
            RagdollState.ALIVE -> {
                state = RagdollState.STUNNED
                stunTimer = stunDuration
            }
            RagdollState.STUNNED -> {
                state = RagdollState.ALIVE
                stunTimer = 0f
            }
            RagdollState.KO, RagdollState.OOB -> Unit
        }
    }

    fun destroy(world: World) {
        joints.forEach { world.destroyJoint(it) }
        allBodies.forEach { world.destroyBody(it) }
    }
}
