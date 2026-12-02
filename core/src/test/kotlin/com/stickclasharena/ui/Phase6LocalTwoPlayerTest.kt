package com.stickclasharena.ui

import com.badlogic.gdx.graphics.Color
import com.stickclasharena.data.ConfigLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase6LocalTwoPlayerTest {
    private fun loadBalance(): com.stickclasharena.data.BalanceConfig {
        val candidates = listOf(
            File("../android/assets/config/balance.json"),
            File("android/assets/config/balance.json")
        )
        val file = candidates.firstOrNull { it.exists() } ?: error("balance.json not found")
        return ConfigLoader.parseBalance(file.readText(Charsets.UTF_8))
    }

    @Test
    fun splitTouchClustersStayInRespectiveHalvesAndTrackPointersIndependently() {
        val balance = loadBalance()
        val p1 = TouchCluster(balance.controls, mirrored = false, Color.CYAN)
        val p2 = TouchCluster(balance.controls, mirrored = true, Color.RED)

        val screenW = 1920f
        val halfW = screenW * 0.5f
        p1.layout(0f, halfW, 0f, balance.controls.twoPlayerScale, 2f)
        p2.layout(halfW, screenW, 0f, balance.controls.twoPlayerScale, 2f)

        // P1 controls strictly in left half; P2 controls strictly in right half
        assertTrue(p1.joyCenter.x < halfW)
        assertTrue(p1.attackCenter.x < halfW)
        assertTrue(p2.joyCenter.x > halfW)
        assertTrue(p2.attackCenter.x > halfW)

        // Multi-touch simultaneously: P1 moves right (pointer 0) & jumps (pointer 1),
        // while P2 moves left (pointer 2) & attacks (pointer 3)
        assertTrue(p1.onTouchDown(p1.joyCenter.x, p1.joyCenter.y, pointer = 0))
        assertTrue(p1.onTouchDragged(p1.joyCenter.x + p1.joyBaseRadius, p1.joyCenter.y, pointer = 0))
        assertTrue(p1.onTouchDown(p1.jumpCenter.x, p1.jumpCenter.y, pointer = 1))

        assertTrue(p2.onTouchDown(p2.joyCenter.x, p2.joyCenter.y, pointer = 2))
        assertTrue(p2.onTouchDragged(p2.joyCenter.x - p2.joyBaseRadius, p2.joyCenter.y, pointer = 2))
        assertTrue(p2.onTouchDown(p2.attackCenter.x, p2.attackCenter.y, pointer = 3))

        // Releasing P1's pointer 0 does not affect P2
        assertFalse(p2.onTouchUp(pointer = 0))
        assertTrue(p1.onTouchUp(pointer = 0))

        val s1 = p1.poll()
        val s2 = p2.poll()
        assertEquals(0f, s1.moveX, 0.001f)
        assertTrue(s1.jumpPressed)
        assertTrue(s2.moveX < -0.5f)
        assertTrue(s2.attackPressed)
        assertTrue(s2.attackHeld)
    }
}
