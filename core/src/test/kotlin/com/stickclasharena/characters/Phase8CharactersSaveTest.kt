package com.stickclasharena.characters

import com.stickclasharena.data.CharacterRegistry
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase8CharactersSaveTest {
    private fun loadCharactersJson(): String {
        val candidates = listOf(
            File("../android/assets/config/characters.json"),
            File("android/assets/config/characters.json")
        )
        return (candidates.firstOrNull { it.exists() } ?: error("characters.json not found"))
            .readText(Charsets.UTF_8)
    }

    @Test
    fun allTenOriginalCharactersLoadWithFairTinyStatTweaks() {
        val cfg = ConfigLoader.parseCharacters(loadCharactersJson())
        assertEquals(10, cfg.characters.size)
        val names = cfg.characters.map { it.name }.toSet()
        assertEquals(
            setOf("Ember", "Volt", "Shade", "Frost", "Titan", "Ronin", "Spark", "Bloom", "Mecha", "Phantom"),
            names
        )

        val reg = CharacterRegistry(cfg)
        assertEquals(0, reg.get("ember").unlockCost)
        assertEquals(0, reg.get("volt").unlockCost)
        assertEquals(4000, reg.get("phantom").unlockCost)

        for (c in cfg.characters) {
            assertTrue("${c.id} hpMult fair", c.stats.hpMultiplier in 0.95f..1.05f)
            assertTrue("${c.id} speedMult fair", c.stats.speedMultiplier in 0.95f..1.05f)
            assertTrue("${c.id} dmgMult fair", c.stats.damageMultiplier in 0.95f..1.05f)
            assertTrue("${c.id} armor fair", c.stats.armorReduction in 0f..0.05f)
        }
    }

    @Test
    fun saveManagerPersistsCoinsUnlocksSelectionsAndSettings() {
        val storage = InMemorySaveStorage()
        val save = SaveManager(storage)
        val reg = CharacterRegistry(ConfigLoader.parseCharacters(loadCharactersJson()))

        assertTrue(save.isCharacterUnlocked(reg.get("ember")))
        assertTrue(save.isCharacterUnlocked(reg.get("volt")))
        assertFalse(save.isCharacterUnlocked(reg.get("shade")))

        // Insufficient coins cannot unlock
        assertFalse(save.unlockCharacter(reg.get("shade")))

        // Add coins and unlock Shade (500)
        save.addCoins(650)
        assertTrue(save.unlockCharacter(reg.get("shade")))
        assertEquals(150, save.getCoins())

        // Recreate SaveManager with same backing storage to verify persistence
        val reloaded = SaveManager(storage)
        assertTrue(reloaded.isCharacterUnlocked(reg.get("shade")))
        assertEquals(150, reloaded.getCoins())

        reloaded.setLastP1Char("shade")
        reloaded.setLastP1Weapon("bow")
        reloaded.setLastMapId("hazard_zone")
        reloaded.setSfxEnabled(false)
        assertEquals("shade", reloaded.getLastP1Char())
        assertEquals("bow", reloaded.getLastP1Weapon())
        assertEquals("hazard_zone", reloaded.getLastMapId())
        assertFalse(reloaded.isSfxEnabled())
    }
}
