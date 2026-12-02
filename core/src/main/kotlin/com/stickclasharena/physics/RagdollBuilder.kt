package com.stickclasharena.physics

import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.CircleShape
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.Joint
import com.badlogic.gdx.physics.box2d.PolygonShape
import com.badlogic.gdx.physics.box2d.World
import com.badlogic.gdx.physics.box2d.joints.RevoluteJointDef
import com.stickclasharena.data.RagdollConfig
import kotlin.math.PI

/**
 * Constructs a 10-body articulated stickman ragdoll with angle-limited revolute joints
 * and negative-groupIndex collision filtering so limbs of the same fighter never collide.
 */
object RagdollBuilder {

    fun build(world: World, fighterId: Int, spawnPos: Vector2, config: RagdollConfig): RagdollRig {
        val groupIndex: Short = (-fighterId).toShort()
        val dim = config.dimensions
        val ratios = config.partMassRatios
        val limits = config.jointLimitsDeg
        val maskBits: Short = (config.categoryBits.toInt() or
            config.terrainCategoryBits.toInt() or
            config.wallCategoryBits.toInt()).toShort()

        val torso = createBoxBody(
            world = world,
            x = spawnPos.x,
            y = spawnPos.y,
            width = dim.torsoWidth,
            height = dim.torsoHeight,
            mass = config.totalMass * ratios.torso,
            groupIndex = groupIndex,
            maskBits = maskBits,
            config = config
        )

        val head = createCircleBody(
            world = world,
            x = spawnPos.x,
            y = spawnPos.y + dim.neckOffsetY + dim.headRadius,
            radius = dim.headRadius,
            mass = config.totalMass * ratios.head,
            groupIndex = groupIndex,
            maskBits = maskBits,
            config = config
        )

        val shoulderY = spawnPos.y + dim.shoulderOffsetY
        val upperArmCenterY = shoulderY - dim.upperArmLength * 0.5f
        val forearmCenterY = shoulderY - dim.upperArmLength - dim.forearmLength * 0.5f

        val upperArmL = createBoxBody(
            world, spawnPos.x, upperArmCenterY,
            dim.upperArmWidth, dim.upperArmLength,
            config.totalMass * ratios.upperArm, groupIndex, maskBits, config
        )
        val forearmL = createBoxBody(
            world, spawnPos.x, forearmCenterY,
            dim.forearmWidth, dim.forearmLength,
            config.totalMass * ratios.forearm, groupIndex, maskBits, config
        )
        val upperArmR = createBoxBody(
            world, spawnPos.x, upperArmCenterY,
            dim.upperArmWidth, dim.upperArmLength,
            config.totalMass * ratios.upperArm, groupIndex, maskBits, config
        )
        val forearmR = createBoxBody(
            world, spawnPos.x, forearmCenterY,
            dim.forearmWidth, dim.forearmLength,
            config.totalMass * ratios.forearm, groupIndex, maskBits, config
        )

        val hipY = spawnPos.y + dim.hipOffsetY
        val thighCenterY = hipY - dim.thighLength * 0.5f
        val shinCenterY = hipY - dim.thighLength - dim.shinLength * 0.5f

        val thighL = createBoxBody(
            world, spawnPos.x, thighCenterY,
            dim.thighWidth, dim.thighLength,
            config.totalMass * ratios.thigh, groupIndex, maskBits, config
        )
        val shinL = createBoxBody(
            world, spawnPos.x, shinCenterY,
            dim.shinWidth, dim.shinLength,
            config.totalMass * ratios.shin, groupIndex, maskBits, config
        )
        val thighR = createBoxBody(
            world, spawnPos.x, thighCenterY,
            dim.thighWidth, dim.thighLength,
            config.totalMass * ratios.thigh, groupIndex, maskBits, config
        )
        val shinR = createBoxBody(
            world, spawnPos.x, shinCenterY,
            dim.shinWidth, dim.shinLength,
            config.totalMass * ratios.shin, groupIndex, maskBits, config
        )

        val joints = mutableListOf<Joint>()

        joints.add(
            createRevoluteJoint(
                world, torso, head,
                Vector2(spawnPos.x, spawnPos.y + dim.neckOffsetY),
                limits.neckMin, limits.neckMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, torso, upperArmL,
                Vector2(spawnPos.x, shoulderY),
                limits.shoulderMin, limits.shoulderMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, upperArmL, forearmL,
                Vector2(spawnPos.x, shoulderY - dim.upperArmLength),
                limits.elbowMin, limits.elbowMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, torso, upperArmR,
                Vector2(spawnPos.x, shoulderY),
                limits.shoulderMin, limits.shoulderMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, upperArmR, forearmR,
                Vector2(spawnPos.x, shoulderY - dim.upperArmLength),
                limits.elbowMin, limits.elbowMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, torso, thighL,
                Vector2(spawnPos.x, hipY),
                limits.hipMin, limits.hipMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, thighL, shinL,
                Vector2(spawnPos.x, hipY - dim.thighLength),
                limits.kneeMin, limits.kneeMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, torso, thighR,
                Vector2(spawnPos.x, hipY),
                limits.hipMin, limits.hipMax
            )
        )
        joints.add(
            createRevoluteJoint(
                world, thighR, shinR,
                Vector2(spawnPos.x, hipY - dim.thighLength),
                limits.kneeMin, limits.kneeMax
            )
        )

        return RagdollRig(
            fighterId = fighterId,
            groupIndex = groupIndex,
            head = head,
            torso = torso,
            upperArmL = upperArmL,
            forearmL = forearmL,
            upperArmR = upperArmR,
            forearmR = forearmR,
            thighL = thighL,
            shinL = shinL,
            thighR = thighR,
            shinR = shinR,
            joints = joints
        )
    }

    private fun createBoxBody(
        world: World,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        mass: Float,
        groupIndex: Short,
        maskBits: Short,
        config: RagdollConfig
    ): Body {
        val bodyDef = BodyDef().apply {
            type = BodyDef.BodyType.DynamicBody
            position.set(x, y)
            linearDamping = config.linearDamping
            angularDamping = config.angularDamping
        }
        val body = world.createBody(bodyDef)
        val shape = PolygonShape().apply {
            setAsBox(width * 0.5f, height * 0.5f)
        }
        val area = width * height
        val fixtureDef = FixtureDef().apply {
            this.shape = shape
            density = mass / area
            friction = config.friction
            restitution = config.restitution
            filter.categoryBits = config.categoryBits
            filter.maskBits = maskBits
            filter.groupIndex = groupIndex
        }
        body.createFixture(fixtureDef)
        shape.dispose()
        return body
    }

    private fun createCircleBody(
        world: World,
        x: Float,
        y: Float,
        radius: Float,
        mass: Float,
        groupIndex: Short,
        maskBits: Short,
        config: RagdollConfig
    ): Body {
        val bodyDef = BodyDef().apply {
            type = BodyDef.BodyType.DynamicBody
            position.set(x, y)
            linearDamping = config.linearDamping
            angularDamping = config.angularDamping
        }
        val body = world.createBody(bodyDef)
        val shape = CircleShape().apply {
            this.radius = radius
        }
        val area = PI.toFloat() * radius * radius
        val fixtureDef = FixtureDef().apply {
            this.shape = shape
            density = mass / area
            friction = config.friction
            restitution = config.restitution
            filter.categoryBits = config.categoryBits
            filter.maskBits = maskBits
            filter.groupIndex = groupIndex
        }
        body.createFixture(fixtureDef)
        shape.dispose()
        return body
    }

    private fun createRevoluteJoint(
        world: World,
        bodyA: Body,
        bodyB: Body,
        worldAnchor: Vector2,
        lowerDeg: Float,
        upperDeg: Float
    ): Joint {
        val def = RevoluteJointDef().apply {
            initialize(bodyA, bodyB, worldAnchor)
            collideConnected = false
            enableLimit = true
            lowerAngle = lowerDeg * MathUtils.degreesToRadians
            upperAngle = upperDeg * MathUtils.degreesToRadians
        }
        return world.createJoint(def)
    }
}
