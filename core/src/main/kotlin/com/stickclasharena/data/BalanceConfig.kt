package com.stickclasharena.data

data class BalanceConfig(
    val physics: PhysicsConfig,
    val ragdoll: RagdollConfig,
    val standUp: StandUpConfig,
    val movement: MovementConfig,
    val combat: CombatConfig,
    val controls: ControlsConfig,
    val debugTest: DebugTestConfig
)

data class PhysicsConfig(
    val fixedTimeStep: Float,
    val maxFrameDelta: Float,
    val velocityIterations: Int,
    val positionIterations: Int,
    val gravityX: Float,
    val gravityY: Float,
    val maxVelocityX: Float,
    val maxVelocityY: Float
)

data class RagdollConfig(
    val totalMass: Float,
    val restitution: Float,
    val friction: Float,
    val linearDamping: Float,
    val angularDamping: Float,
    val categoryBits: Short,
    val terrainCategoryBits: Short,
    val wallCategoryBits: Short,
    val partMassRatios: PartMassRatios,
    val dimensions: RagdollDimensions,
    val jointLimitsDeg: JointLimitsDeg
)

data class PartMassRatios(
    val head: Float,
    val torso: Float,
    val upperArm: Float,
    val forearm: Float,
    val thigh: Float,
    val shin: Float
)

data class RagdollDimensions(
    val headRadius: Float,
    val torsoWidth: Float,
    val torsoHeight: Float,
    val upperArmWidth: Float,
    val upperArmLength: Float,
    val forearmWidth: Float,
    val forearmLength: Float,
    val thighWidth: Float,
    val thighLength: Float,
    val shinWidth: Float,
    val shinLength: Float,
    val shoulderOffsetY: Float,
    val hipOffsetY: Float,
    val neckOffsetY: Float
)

data class JointLimitsDeg(
    val neckMin: Float,
    val neckMax: Float,
    val shoulderMin: Float,
    val shoulderMax: Float,
    val elbowMin: Float,
    val elbowMax: Float,
    val hipMin: Float,
    val hipMax: Float,
    val kneeMin: Float,
    val kneeMax: Float
)

data class StandUpConfig(
    val targetTorsoHeightAboveGround: Float,
    val maxGroundRayDistance: Float,
    val standSpringStiffness: Float,
    val standSpringDamping: Float,
    val maxStandForce: Float,
    val torsoUprightStiffness: Float,
    val torsoUprightDamping: Float,
    val maxTorsoTorque: Float,
    val headUprightStiffness: Float,
    val headUprightDamping: Float,
    val maxHeadTorque: Float,
    val legUprightStiffness: Float,
    val legUprightDamping: Float,
    val maxLegTorque: Float
)

data class MovementConfig(
    val moveSpeed: Float,
    val moveAcceleration: Float,
    val airControlMultiplier: Float,
    val coyoteTimeSeconds: Float,
    val jumpImpulse: Float,
    val doubleJumpEnabled: Boolean,
    val doubleJumpImpulse: Float,
    val jumpCutVelocityMultiplier: Float,
    val dashImpulse: Float,
    val dashCooldown: Float,
    val dashDuration: Float,
    val dashInvulnerabilitySeconds: Float
)

data class CombatConfig(
    val baseMaxHp: Float,
    val knockbackScale: Float,
    val knockbackHpMinScale: Float,
    val knockbackHpMaxScale: Float,
    val hitStopBaseSeconds: Float,
    val screenShakeScale: Float,
    val screenShakeDuration: Float,
    val screenShakeIntensity: Float,
    val roundDurationSeconds: Int,
    val roundsToWin: Int,
    val introCountdownSeconds: Float,
    val introFightBannerSeconds: Float,
    val roundRespawnDelaySeconds: Float,
    val maxConsecutiveStunChain: Int,
    val stunChainWindowSeconds: Float,
    val stunImmunitySeconds: Float,
    val unarmed: UnarmedAttackConfig
)

data class UnarmedAttackConfig(
    val damage: Float,
    val baseKnockback: Float,
    val knockbackAngleDeg: Float,
    val reach: Float,
    val offsetY: Float,
    val hitboxRadius: Float,
    val activeSeconds: Float,
    val cooldownSeconds: Float,
    val hitStunSeconds: Float,
    val armSwingImpulse: Float
)

data class ControlsConfig(
    val joystickDeadZone: Float,
    val joystickBaseRadiusDp: Float,
    val joystickKnobRadiusDp: Float,
    val joystickMarginLeftDp: Float,
    val joystickMarginBottomDp: Float,
    val dashButtonRadiusDp: Float,
    val dashButtonOffsetXFromJoystickDp: Float,
    val attackButtonRadiusDp: Float,
    val jumpButtonRadiusDp: Float,
    val actionMarginRightDp: Float,
    val actionMarginBottomDp: Float,
    val jumpButtonOffsetXFromAttackDp: Float,
    val jumpButtonOffsetYFromAttackDp: Float,
    val twoPlayerScale: Float,
    val twoPlayerDividerAlpha: Float
)

data class DebugTestConfig(
    val testImpulseX: Float,
    val testImpulseY: Float,
    val testStunSeconds: Float,
    val cameraViewportWidth: Float,
    val cameraViewportHeight: Float,
    val cameraOffsetY: Float,
    val hudScale: Float,
    val buttonWidth: Float,
    val buttonHeight: Float,
    val buttonMargin: Float,
    val extraSpawnSpreadX: Float
)
