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

    // Pre-allocated interpolation buffers (zero GC in render loop)
    val prevX = FloatArray(10)
    val prevY = FloatArray(10)
    val prevAngle = FloatArray(10)

    fun capturePrevTransforms() {
        for (i in allBodies.indices) {
            val b = allBodies[i]
            prevX[i] = b.position.x
            prevY[i] = b.position.y
            prevAngle[i] = b.angle
        }
    }

    fun interpX(index: Int, alpha: Float): Float {
        val cur = allBodies[index].position.x
        return prevX[index] + (cur - prevX[index]) * alpha
    }

    fun interpY(index: Int, alpha: Float): Float {
        val cur = allBodies[index].position.y
        return prevY[index] + (cur - prevY[index]) * alpha
    }

    fun interpAngle(index: Int, alpha: Float): Float {
        val cur = allBodies[index].angle
        return prevAngle[index] + (cur - prevAngle[index]) * alpha
    }

    var state: RagdollState = RagdollState.ALIVE
    var stunTimer: Float = 0f
    var groundVelocityX: Float = 0f
    var ragdollBlend: Float = 0f // 0 = procedural/upright, 1 = full limp ragdoll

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

    fun teleportTo(targetX: Float, targetY: Float) {
        val dx = targetX - torso.position.x
        val dy = targetY - torso.position.y
        for (i in allBodies.indices) {
            val b = allBodies[i]
            val nx = b.position.x + dx
            val ny = b.position.y + dy
            b.setTransform(nx, ny, b.angle)
            prevX[i] = nx
            prevY[i] = ny
        }
    }

    fun destroy(world: World) {
        joints.forEach { world.destroyJoint(it) }
        allBodies.forEach { world.destroyBody(it) }
    }
}
