package com.stickclasharena.characters

import com.badlogic.gdx.math.Vector2
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.data.BalanceConfig
import com.stickclasharena.data.CharacterDefinition
import com.stickclasharena.physics.RagdollRig
import com.stickclasharena.physics.RagdollState
import com.stickclasharena.weapons.Weapon
import com.stickclasharena.weapons.WeaponContext
import kotlin.math.abs
import kotlin.math.sign

/**
 * Translates FighterInputState into physics movement (walk, variable-height jump,
 * optional double jump, dash with invulnerability) and equipped weapon attacks.
 */
class FighterController(
    val fighterId: Int,
    val rig: RagdollRig,
    val hurtbox: HurtboxComponent,
    private val balance: BalanceConfig,
    var weapon: Weapon,
    val character: CharacterDefinition? = null
) {
    var facingDir: Float = if (fighterId == 1) 1f else -1f
        private set

    var atkMultiplier: Float = character?.stats?.damageMultiplier ?: 1f
    var speedMultiplier: Float = character?.stats?.speedMultiplier ?: 1f
    val knockbackMultiplier: Float get() = character?.stats?.knockbackMultiplier ?: 1f
    val rangeMultiplier: Float get() = character?.stats?.rangeMultiplier ?: 1f
    val attackSpeedMultiplier: Float get() = character?.stats?.attackSpeedMultiplier ?: 1f
    val dashMultiplier: Float get() = character?.stats?.dashMultiplier ?: 1f
    val jumpMultiplier: Float get() = character?.stats?.jumpMultiplier ?: 1f

    var isGrounded: Boolean = false
    private var wasGrounded: Boolean = false
    var animTime: Float = 0f
        private set
    var squashTimer: Float = 0f
        private set
    var impactFlashTimer: Float = 0f
        private set
    var attackAnimTimer: Float = 0f
        private set
    var justLanded: Boolean = false
    var justDashed: Boolean = false
    private var coyoteTimer: Float = 0f
    private var jumpsRemaining: Int = if (balance.movement.doubleJumpEnabled) 2 else 1

    var dashCooldownTimer: Float = 0f
        private set
    private var dashTimer: Float = 0f
    private var dashDir: Float = 1f

    var attackCooldownTimer: Float = 0f
        private set
    var slowTimer: Float = 0f
        private set
    var slowMultiplier: Float = 1f
        private set
    var reflectProjectiles: Boolean = false
    var warpPortalCooldown: Float = 0f
    var shieldEnergy: Float = 1f
        private set
    var skillStateIndex: Int = 0
        private set

    fun applySlow(factor: Float, duration: Float) {
        slowMultiplier = factor.coerceIn(0.25f, 1f)
        slowTimer = kotlin.math.max(slowTimer, duration)
    }

    private var pendingJump = false
    private var pendingDash = false
    private var pendingAttack = false
    private var latestInput = FighterInputState()

    fun captureFrameInput(input: FighterInputState) {
        latestInput = input
        if (input.jumpPressed) pendingJump = true
        if (input.dashPressed) pendingDash = true
        if (input.attackPressed) pendingAttack = true
    }

    fun triggerImpactFlash(duration: Float = 0.09f) {
        impactFlashTimer = duration
    }

    fun updateFixed(dt: Float, groundedNow: Boolean, weaponCtx: WeaponContext) {
        rig.updateTimers(dt)
        hurtbox.update(dt)
        hurtbox.facingDir = facingDir
        animTime += dt

        if (squashTimer > 0f) squashTimer = (squashTimer - dt).coerceAtLeast(0f)
        if (impactFlashTimer > 0f) impactFlashTimer = (impactFlashTimer - dt).coerceAtLeast(0f)
        if (attackAnimTimer > 0f) attackAnimTimer = (attackAnimTimer - dt).coerceAtLeast(0f)
        if (dashCooldownTimer > 0f) dashCooldownTimer = (dashCooldownTimer - dt).coerceAtLeast(0f)
        if (dashTimer > 0f) dashTimer = (dashTimer - dt).coerceAtLeast(0f)
        if (attackCooldownTimer > 0f) attackCooldownTimer = (attackCooldownTimer - dt).coerceAtLeast(0f)
        if (warpPortalCooldown > 0f) warpPortalCooldown = (warpPortalCooldown - dt).coerceAtLeast(0f)
        if (slowTimer > 0f) {
            slowTimer = (slowTimer - dt).coerceAtLeast(0f)
            if (slowTimer == 0f) slowMultiplier = 1f
        }

        justLanded = !wasGrounded && groundedNow && rig.torso.linearVelocity.y < -2.2f
        if (justLanded) {
            squashTimer = 0.16f
        }
        wasGrounded = groundedNow
        isGrounded = groundedNow

        // Blend between procedural skeleton (0f) and full limp ragdoll (1f)
        val targetBlend = if (rig.state == RagdollState.ALIVE) 0f else 1f
        rig.ragdollBlend += (targetBlend - rig.ragdollBlend) * (dt * 9f).coerceIn(0f, 1f)
        if (groundedNow) {
            coyoteTimer = balance.movement.coyoteTimeSeconds
            jumpsRemaining = if (balance.movement.doubleJumpEnabled) 2 else 1
        } else if (coyoteTimer > 0f) {
            coyoteTimer = (coyoteTimer - dt).coerceAtLeast(0f)
        }

        if (rig.state != RagdollState.ALIVE) {
            hurtbox.isBlocking = false
            pendingJump = false
            pendingDash = false
            pendingAttack = false
            return
        }

        val input = latestInput
        if (abs(input.moveX) > balance.controls.joystickDeadZone) {
            facingDir = sign(input.moveX)
            hurtbox.facingDir = facingDir
        }

        handleMovement(input, groundedNow)
        handleJump(input)
        handleDash(input)
        weapon.onUpdate(weaponCtx, dt, input)
        // Decaying shield energy so defense/shield cannot be held infinitely
        if (hurtbox.isBlocking) {
            shieldEnergy = (shieldEnergy - 0.55f * dt).coerceAtLeast(0f)
            if (shieldEnergy <= 0f) {
                hurtbox.isBlocking = false
            }
        } else {
            shieldEnergy = (shieldEnergy + 0.35f * dt).coerceAtMost(1f)
        }
        if (pendingAttack) {
            pendingAttack = false
            attackAnimTimer = 0.22f
            skillStateIndex = (skillStateIndex + 1) % 3
            weapon.onAttack(weaponCtx, input)
        }
    }

    /** Triggers automatic attack when enemy is inside weapon reach so joystick-only play feels intuitive. */
    fun autoAttackIfInRange(target: FighterController?, weaponCtx: WeaponContext) {
        if (target == null || rig.state != RagdollState.ALIVE || target.rig.state != RagdollState.ALIVE) return
        if (attackCooldownTimer > 0f) return
        val dist = rig.torso.position.dst(target.rig.torso.position)
        val effectiveRange = weapon.definition.range * 1.15f
        if (dist <= effectiveRange) {
            facingDir = if (target.rig.torso.position.x >= rig.torso.position.x) 1f else -1f
            hurtbox.facingDir = facingDir
            attackAnimTimer = 0.22f
            skillStateIndex = (skillStateIndex + 1) % 3
            weapon.onAttack(weaponCtx, latestInput.copy(attackPressed = true))
        }
    }

    private fun handleMovement(input: FighterInputState, groundedNow: Boolean) {
        if (dashTimer > 0f) {
            val torsoVel = rig.torso.linearVelocity
            rig.torso.setLinearVelocity(dashDir * balance.movement.dashImpulse * dashMultiplier, torsoVel.y * 0.25f)
            return
        }

        val move = input.moveX
        val targetVx = move * balance.movement.moveSpeed * speedMultiplier * slowMultiplier + if (groundedNow) rig.groundVelocityX else 0f
        val currentVx = rig.torso.linearVelocity.x
        val control = if (groundedNow) 1f else balance.movement.airControlMultiplier
        val forceX = (targetVx - currentVx) * balance.movement.moveAcceleration * control
        rig.torso.applyForceToCenter(forceX, 0f, true)
    }

    private fun handleJump(input: FighterInputState) {
        if (pendingJump) {
            pendingJump = false
            val canGroundJump = isGrounded || coyoteTimer > 0f
            if (canGroundJump) {
                val vel = rig.torso.linearVelocity
                rig.torso.setLinearVelocity(vel.x, 0f)
                rig.torso.applyLinearImpulse(
                    0f,
                    balance.movement.jumpImpulse * jumpMultiplier * rig.torso.mass,
                    rig.torso.worldCenter.x,
                    rig.torso.worldCenter.y,
                    true
                )
                coyoteTimer = 0f
                jumpsRemaining = if (balance.movement.doubleJumpEnabled) 1 else 0
            } else if (balance.movement.doubleJumpEnabled && jumpsRemaining > 0) {
                val vel = rig.torso.linearVelocity
                rig.torso.setLinearVelocity(vel.x, 0f)
                rig.torso.applyLinearImpulse(
                    0f,
                    balance.movement.doubleJumpImpulse * jumpMultiplier * rig.torso.mass,
                    rig.torso.worldCenter.x,
                    rig.torso.worldCenter.y,
                    true
                )
                jumpsRemaining--
            }
        }

        // Variable-height jump cut when jump button is released mid-ascent
        if (!input.jumpHeld && rig.torso.linearVelocity.y > 0f && dashTimer <= 0f) {
            val vel = rig.torso.linearVelocity
            rig.torso.setLinearVelocity(vel.x, vel.y * balance.movement.jumpCutVelocityMultiplier)
        }
    }

    private fun handleDash(input: FighterInputState) {
        if (!pendingDash) return
        pendingDash = false
        if (dashCooldownTimer > 0f) return

        dashDir = if (abs(input.moveX) > balance.controls.joystickDeadZone) sign(input.moveX) else facingDir
        dashTimer = balance.movement.dashDuration
        dashCooldownTimer = balance.movement.dashCooldown
        hurtbox.invulnerableTimer = balance.movement.dashInvulnerabilitySeconds
        justDashed = true
    }

    fun resetTimers() {
        coyoteTimer = 0f
        jumpsRemaining = if (balance.movement.doubleJumpEnabled) 2 else 1
        dashCooldownTimer = 0f
        dashTimer = 0f
        attackCooldownTimer = 0f
        slowTimer = 0f
        slowMultiplier = 1f
        reflectProjectiles = false
        warpPortalCooldown = 0f
        pendingJump = false
        pendingDash = false
        pendingAttack = false
        weapon.reset()
    }
}
