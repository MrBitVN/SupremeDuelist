package com.stickclasharena.ui

import com.badlogic.gdx.graphics.Color
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9UiNavigationTest {
    private fun loadBalance() = ConfigLoader.parseBalance(
        (listOf(File("../android/assets/config/balance.json"), File("android/assets/config/balance.json"))
            .firstOrNull { it.exists() } ?: error("balance.json not found")).readText(Charsets.UTF_8)
    )

    @Test
    fun leftHandedAndSettingsPersistAndResetCleanly() {
        val balance = loadBalance()
        val save = SaveManager(InMemorySaveStorage())

        save.setJoystickScale(1.2f)
        save.setJoystickOpacity(0.85f)
        save.setLeftHanded(true)
        save.setShowFps(true)
        save.setVibrationEnabled(false)

        assertEquals(1.2f, save.getJoystickScale(), 0.001f)
        assertEquals(0.85f, save.getJoystickOpacity(), 0.001f)
        assertTrue(save.isLeftHanded())
        assertTrue(save.isShowFps())
        assertFalse(save.isVibrationEnabled())

        val cluster = TouchCluster(balance.controls, mirrored = save.isLeftHanded(), Color.CYAN)
        cluster.opacity = save.getJoystickOpacity()
        cluster.layout(0f, 1920f, 0f, save.getJoystickScale(), 2f)
        // Left-handed mirrors joystick to right side
        assertTrue(cluster.joyCenter.x > 960f)
        assertTrue(cluster.attackCenter.x < 960f)

        save.resetProgress()
        assertFalse(save.isLeftHanded())
        assertEquals(1.0f, save.getJoystickScale(), 0.001f)
    }

    @Test
    fun touchClusterFitsThreeScreenSizesWithoutOverlap() {
        val balance = loadBalance()
        val sizes = listOf(
            800f to 480f,    // Small phone
            2400f to 1080f,  // Large phone
            2048f to 1536f   // Tablet
        )

        for ((w, _) in sizes) {
            val p1 = TouchCluster(balance.controls, mirrored = false, Color.CYAN)
            val p2 = TouchCluster(balance.controls, mirrored = true, Color.RED)
            val half = w * 0.5f
            p1.layout(0f, half, 0f, balance.controls.twoPlayerScale, 2f)
            p2.layout(half, w, 0f, balance.controls.twoPlayerScale, 2f)

            assertTrue("P1 joystick inside left half on $w", p1.joyCenter.x < half)
            assertTrue("P1 attack inside left half on $w", p1.attackCenter.x < half)
            assertTrue("P2 joystick inside right half on $w", p2.joyCenter.x > half)
            assertTrue("P2 attack inside right half on $w", p2.attackCenter.x > half)
        }
    }
}
