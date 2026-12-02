package com.stickclasharena.physics

import com.stickclasharena.data.MapBounds

/**
 * Detects when a ragdoll falls below the cliff out-of-bounds threshold.
 */
class OutOfBoundsDetector(private val bounds: MapBounds) {
    fun check(rig: RagdollRig, onOutOfBounds: (RagdollRig) -> Unit) {
        if (rig.state == RagdollState.OOB) return
        if (rig.torso.position.y < bounds.oobY) {
            rig.state = RagdollState.OOB
            onOutOfBounds(rig)
        }
    }
}
