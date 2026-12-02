package com.stickclasharena.combat

enum class KOCause {
    HP_ZERO,
    OUT_OF_BOUNDS
}

sealed interface CombatEvent {
    data class HitEvent(
        val attackerId: Int,
        val targetId: Int,
        val damage: Float,
        val knockbackX: Float,
        val knockbackY: Float,
        val targetRemainingHp: Float,
        val hitX: Float,
        val hitY: Float
    ) : CombatEvent

    data class KOEvent(
        val victimId: Int,
        val attackerId: Int?,
        val cause: KOCause
    ) : CombatEvent

    data class RoundEndEvent(
        val winnerId: Int?,
        val loserId: Int,
        val cause: KOCause
    ) : CombatEvent
}

/**
 * Lightweight decoupled pub-sub bus for combat events (UI, SFX, AI).
 */
class CombatEventBus {
    private val listeners = mutableListOf<(CombatEvent) -> Unit>()

    fun subscribe(listener: (CombatEvent) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    fun publish(event: CombatEvent) {
        // Snapshot to allow safe unsubscribe during dispatch
        for (listener in listeners.toList()) {
            listener(event)
        }
    }

    fun clear() {
        listeners.clear()
    }
}
