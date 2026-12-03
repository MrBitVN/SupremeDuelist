package com.stickclasharena.v2

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.core.WifiLanService
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.modes.SportsKind
import com.stickclasharena.modes.SportsMode
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.ui.EditorTool
import com.stickclasharena.ui.MapEditorOverlay
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase13V2ExpansionTest {
    companion object {
        @JvmStatic
        @BeforeClass
        fun initBox2D() {
            Box2D.init()
        }

        private fun loadAsset(relativePath: String): String {
            val candidates = listOf(
                File("../android/assets/$relativePath"),
                File("android/assets/$relativePath")
            )
            return (candidates.firstOrNull { it.exists() } ?: error("Not found: $relativePath"))
                .readText(Charsets.UTF_8)
        }
    }

    @Test
    fun expandedWeaponsAndMapsLoadAllThirtyTwoWeaponsAndTwentyFourMaps() {
        val weapons = ConfigLoader.parseWeapons(loadAsset("config/weapons.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))

        assertEquals(32, weapons.weapons.size)
        assertEquals(24, maps.maps.size)

        val reg = WeaponRegistry(weapons)
        for (w in weapons.weapons) {
            assertEquals(w.id, reg.create(w.id).definition.id)
        }
    }

    @Test
    fun portalsDirectionalBlocksSportsAndMapEditorWork() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))

        // Portal & Directional Block test on space_station
        val world = PhysicsWorld(balance.physics)
        val cyber = maps.maps.first { it.id == "space_station" }
        val built = MapBuilder.build(world.world, cyber, balance.ragdoll)
        assertTrue(built.portals.isNotEmpty())
        assertTrue(built.directionalBlocks.isNotEmpty())

        val portalCfg = built.portals.first().config
        val rig = RagdollBuilder.build(world.world, 1, Vector2(portalCfg.ax, portalCfg.ay), balance.ragdoll)
        val fighter = FighterController(1, rig, HurtboxComponent(1, rig, 100f), balance, weapons.create("sword"))
        built.portals.first().update(0.016f, listOf(fighter))
        assertEquals(portalCfg.bx, rig.torso.position.x, 0.25f)

        // Sports Football goal scoring
        val sports = SportsMode(SportsKind.FOOTBALL, unarmedOnly = true)
        sports.start(world.world)
        sports.ball!!.setTransform(8.8f, 0.0f, 0f)
        sports.update(0.016f, cyber.bounds.oobY)
        assertEquals(1, sports.p1Score)

        // Map Editor builds custom map with portals & directional blocks
        val editor = MapEditorOverlay({}, {})
        editor.placeItem(0f, 1.5f)
        val customMap = editor.buildMapDefinition()
        assertEquals("custom_editor_map", customMap.id)
        assertTrue(customMap.platforms.size >= 2)

        // WiFi unlock level check
        val save = SaveManager(InMemorySaveStorage())
        assertEquals(1, save.getPlayerLevel())
        repeat(8) { save.incrementLevel() }
        assertTrue(save.getPlayerLevel() >= WifiLanService.UNLOCK_LEVEL)

        world.dispose()
    }
}
