package com.stickclasharena.core

import com.stickclasharena.data.CombatConfig
import kotlin.math.abs
import kotlin.math.ceil

enum class MatchPhase {
    INTRO,
    ROUND,
    SUDDEN_DEATH,
    ROUND_END,
    MATCH_END,
    PAUSED
}

class BestOfThreeTracker(val roundsToWin: Int) {
    var p1Wins: Int = 0
        private set
    var p2Wins: Int = 0
        private set

    val matchWinnerId: Int?
        get() = when {
            p1Wins >= roundsToWin -> 1
            p2Wins >= roundsToWin -> 2
            else -> null
        }

    fun recordRoundWin(winnerId: Int?) {
        when (winnerId) {
            1 -> p1Wins++
            2 -> p2Wins++
        }
    }

    fun reset() {
        p1Wins = 0
        p2Wins = 0
    }
}

/**
 * Drives the BO3 match lifecycle: Intro (3-2-1-FIGHT) -> Round (60s) ->
 * Sudden Death (on HP% tie) -> RoundEnd -> MatchEnd, plus Pause/Resume.
 */
class MatchStateMachine(private val config: CombatConfig) {
    val bo3 = BestOfThreeTracker(config.roundsToWin)

    var phase: MatchPhase = MatchPhase.INTRO
        private set
    private var phaseBeforePause: MatchPhase = MatchPhase.ROUND

    var roundNumber: Int = 1
        private set
    var roundTimerSeconds: Float = config.roundDurationSeconds.toFloat()
        private set
    private var stateTimer: Float = config.introCountdownSeconds
    var fightBannerTimer: Float = 0f
        private set
    val fightBannerDuration: Float get() = config.introFightBannerSeconds

    var lastRoundWinnerId: Int? = null
        private set

    val isSimulationActive: Boolean
        get() = phase == MatchPhase.ROUND || phase == MatchPhase.SUDDEN_DEATH || phase == MatchPhase.ROUND_END

    val canFightersAct: Boolean
        get() = phase == MatchPhase.ROUND || phase == MatchPhase.SUDDEN_DEATH

    var p2DisplayName: String = "AI"

    val bannerText: String?
        get() = when (phase) {
            MatchPhase.INTRO -> ceil(stateTimer).toInt().coerceAtLeast(1).toString()
            MatchPhase.ROUND -> if (fightBannerTimer > 0f) "GO!" else null
            MatchPhase.SUDDEN_DEATH -> "SUDDEN DEATH!"
            MatchPhase.ROUND_END -> when (lastRoundWinnerId) {
                1 -> "P1 WINS ROUND!"
                2 -> "$p2DisplayName WINS ROUND!"
                else -> "DRAW!"
            }
            MatchPhase.MATCH_END, MatchPhase.PAUSED -> null
        }

    fun startNewMatch() {
        bo3.reset()
        roundNumber = 1
        lastRoundWinnerId = null
        startNextRound()
    }

    fun startNextRound() {
        phase = MatchPhase.INTRO
        stateTimer = config.introCountdownSeconds
        fightBannerTimer = 0f
        roundTimerSeconds = config.roundDurationSeconds.toFloat()
        lastRoundWinnerId = null
    }

    fun pause() {
        if (phase == MatchPhase.PAUSED || phase == MatchPhase.MATCH_END) return
        phaseBeforePause = phase
        phase = MatchPhase.PAUSED
    }

    fun resume() {
        if (phase != MatchPhase.PAUSED) return
        phase = phaseBeforePause
    }

    fun onRoundKO(winnerId: Int?) {
        if (phase != MatchPhase.ROUND && phase != MatchPhase.SUDDEN_DEATH) return
        finishRound(winnerId)
    }

    fun update(
        dt: Float,
        p1HpRatio: Float,
        p2HpRatio: Float,
        onReadyForNextRound: () -> Unit
    ) {
        if (phase == MatchPhase.PAUSED || phase == MatchPhase.MATCH_END) return

        if (fightBannerTimer > 0f) {
            fightBannerTimer = (fightBannerTimer - dt).coerceAtLeast(0f)
        }

        when (phase) {
            MatchPhase.INTRO -> {
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    phase = MatchPhase.ROUND
                    fightBannerTimer = config.introFightBannerSeconds
                }
            }
            MatchPhase.ROUND -> {
                roundTimerSeconds = (roundTimerSeconds - dt).coerceAtLeast(0f)
                if (roundTimerSeconds <= 0f) {
                    if (abs(p1HpRatio - p2HpRatio) < 0.001f) {
                        phase = MatchPhase.SUDDEN_DEATH
                    } else {
                        val winner = if (p1HpRatio > p2HpRatio) 1 else 2
                        finishRound(winner)
                    }
                }
            }
            MatchPhase.SUDDEN_DEATH -> Unit
            MatchPhase.ROUND_END -> {
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    if (bo3.matchWinnerId != null) {
                        phase = MatchPhase.MATCH_END
                    } else {
                        roundNumber++
                        onReadyForNextRound()
                        startNextRound()
                    }
                }
            }
            MatchPhase.MATCH_END, MatchPhase.PAUSED -> Unit
        }
    }

    private fun finishRound(winnerId: Int?) {
        lastRoundWinnerId = winnerId
        bo3.recordRoundWin(winnerId)
        phase = MatchPhase.ROUND_END
        stateTimer = config.roundRespawnDelaySeconds
    }
}
