package com.stickclasharena.ai

import com.badlogic.gdx.math.MathUtils
import com.stickclasharena.characters.FighterController
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.core.InputSource
import com.stickclasharena.data.AiDifficultyConfig
import com.stickclasharena.maps.HazardState
import com.stickclasharena.maps.MapBuilder
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

/**
 * Config-driven AI fighter controller implementing InputSource so it uses
 * the exact same virtual input pipeline as human players.
 */
class AiController(
    var difficulty: AiDifficultyConfig,
    private val selfProvider: () -> FighterController,
    private val targetProvider: () -> FighterController,
    private val mapProvider: () -> MapBuilder.BuiltMap
) : InputSource {

    private var decisionTimer = 0f
    private var currentMoveX = 0f
    private var currentJumpHeld = false
    private var currentAttackHeld = false
    private var bowChargeTimer = 0f

    private var pendingJumpPress = false
    private var pendingDashPress = false
    private var pendingAttackPress = false

    fun update(dt: Float) {
        decisionTimer -= dt
        if (bowChargeTimer > 0f) {
            bowChargeTimer -= dt
            if (bowChargeTimer <= 0f) {
                currentAttackHeld = false
            }
        }
        if (decisionTimer <= 0f) {
            decisionTimer = difficulty.reactionDelaySeconds * MathUtils.random(0.85f, 1.15f)
            makeDecision()
        }
    }

    private fun makeDecision() {
        val self = selfProvider()
        val target = targetProvider()
        val builtMap = mapProvider()

        val selfPos = self.rig.torso.position
        val targetPos = target.rig.torso.position
        val mainPlatform = builtMap.definition.platforms.firstOrNull()
        val safeHalfW = (mainPlatform?.width ?: 16f) * 0.46f
        val safeFloorY = (mainPlatform?.y ?: -2.2f) - 0.3f

        // 1. Off-stage recovery takes highest priority
        if (abs(selfPos.x) > safeHalfW || selfPos.y < safeFloorY) {
            currentMoveX = if (selfPos.x > 0f) -1f else 1f
            if (MathUtils.random() < difficulty.recoveryJumpProbability) {
                pendingJumpPress = true
                currentJumpHeld = true
            }
            if (selfPos.y < safeFloorY + 1.0f && self.dashCooldownTimer <= 0f) {
                pendingDashPress = true
            }
            currentAttackHeld = false
            return
        }

        // 2. Hazard avoidance
        for (hazard in builtMap.hazards) {
            if (hazard.state == HazardState.IDLE) continue
            val hc = hazard.config
            val distToHazard = hypot(selfPos.x - hc.x, selfPos.y - hc.y)
            if (distToHazard < difficulty.hazardAvoidRadius) {
                currentMoveX = if (selfPos.x >= hc.x) 1f else -1f
                if (hc.kind == "SPIKE" && self.isGrounded) {
                    pendingJumpPress = true
                    currentJumpHeld = true
                }
                return
            }
        }

        // 3. Spacing and approach based on equipped weapon
        val dx = targetPos.x - selfPos.x
        val dy = targetPos.y - selfPos.y
        val dist = hypot(dx, dy)
        val dirToTarget = if (dx >= 0f) 1f else -1f

        val wpn = self.weapon.definition
        val idealRange = when (wpn.id) {
            "bow", "bomb", "hook" -> (wpn.range * 0.7f).coerceIn(3.8f, 6.8f)
            else -> (wpn.range * 0.85f) * difficulty.preferredRangeScale
        }

        currentMoveX = when {
            dist > idealRange + 0.45f -> dirToTarget
            dist < idealRange - 1.1f && (wpn.id == "bow" || wpn.id == "bomb") -> -dirToTarget
            else -> 0f
        }

        // Jump when target is higher or occasionally for evasion
        if (dy > 1.3f && self.isGrounded && MathUtils.random() < difficulty.jumpProbability) {
            pendingJumpPress = true
            currentJumpHeld = true
        } else {
            currentJumpHeld = false
        }

        // Dodge when target is very close
        if (dist < 2.2f && self.dashCooldownTimer <= 0f && MathUtils.random() < difficulty.dodgeChance * 0.45f) {
            pendingDashPress = true
        }

        // 4. Weapon-specific attack / block logic
        val effectiveRange = when (wpn.id) {
            "bow", "bomb", "hook" -> 9.0f
            else -> wpn.range + 0.55f
        }

        if (wpn.id == "shield") {
            if (dist < 2.6f && MathUtils.random() < difficulty.blockChance) {
                currentAttackHeld = true
            } else {
                currentAttackHeld = false
                if (dist <= wpn.range + 0.5f && MathUtils.random() < difficulty.aggression) {
                    pendingAttackPress = true
                }
            }
            return
        }

        if (dist <= effectiveRange && MathUtils.random() < difficulty.aggression) {
            // Apply aim error check: higher aimErrorDegrees occasionally misfires facing wrong way or hesitates
            val errorRoll = MathUtils.random(0f, 45f)
            if (errorRoll > difficulty.aimErrorDegrees * 0.5f) {
                if (wpn.id == "bow") {
                    if (bowChargeTimer <= 0f) {
                        pendingAttackPress = true
                        currentAttackHeld = true
                        bowChargeTimer = MathUtils.random(0.25f, 0.55f)
                    }
                } else {
                    pendingAttackPress = true
                }
            }
        }
    }

    override fun poll(): FighterInputState {
        val state = FighterInputState(
            moveX = currentMoveX,
            jumpPressed = pendingJumpPress,
            jumpHeld = currentJumpHeld,
            dashPressed = pendingDashPress,
            attackPressed = pendingAttackPress,
            attackHeld = currentAttackHeld
        )
        pendingJumpPress = false
        pendingDashPress = false
        pendingAttackPress = false
        return state
    }

    fun reset() {
        decisionTimer = 0f
        currentMoveX = 0f
        currentJumpHeld = false
        currentAttackHeld = false
        bowChargeTimer = 0f
        pendingJumpPress = false
        pendingDashPress = false
        pendingAttackPress = false
    }
}
