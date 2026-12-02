package com.stickclasharena.maps

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.CombatEvent
import com.stickclasharena.combat.CombatEventBus
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase4MapsTest {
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
            val file = candidates.firstOrNull { it.exists() }
                ?: error("Could not locate $relativePath")
            return file.readText(Charsets.UTF_8)
        }
    }

    @Test
    fun mapsConfigLoadsAllFiveMapsWithFourSpawnPointsEach() {
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val expected = setOf("arena_classic", "steps_platform", "moving_dock", "bounce_pad", "hazard_zone")
        assertTrue(maps.maps.size >= 20)
        assertTrue(maps.maps.map { it.id }.toSet().containsAll(expected))
        for (m in maps.maps) {
            assertEquals("Map ${m.id} should have 4 spawn points", 4, m.spawnPoints.size)
        }
    }

    @Test
    fun movingDockBouncePadAndHazardCycleWorkAsConfigured() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))

        // Moving Dock test
        val dockWorld = PhysicsWorld(balance.physics)
        val builtDockMap = MapBuilder.build(dockWorld.world, maps.maps.first { it.id == "moving_dock" }, balance.ragdoll)
        assertEquals(2, builtDockMap.movingDocks.size)
        val dock = builtDockMap.movingDocks.first()
        val startX = dock.body.position.x
        dockWorld.step(0.1f) { dt -> dock.update(dt) }
        assertTrue("Moving dock should move", dock.body.position.x != startX)
        dockWorld.dispose()

        // Bounce Pad test
        val bounceWorld = PhysicsWorld(balance.physics)
        val bounceMap = maps.maps.first { it.id == "bounce_pad" }
        val builtBounceMap = MapBuilder.build(bounceWorld.world, bounceMap, balance.ragdoll)
        val pad = builtBounceMap.bouncePads.first()
        val rig = RagdollBuilder.build(bounceWorld.world, 1, Vector2(pad.config.x, pad.config.y + 1.0f), balance.ragdoll)
        val fighter = FighterController(1, rig, HurtboxComponent(1, rig, 100f), balance, weapons.create("sword"))
        pad.update(0.016f, listOf(fighter))
        assertEquals(pad.config.launchVelocityY, rig.torso.linearVelocity.y, 0.01f)
        bounceWorld.dispose()

        // Hazard Zone telegraph -> active damage test
        val hazWorld = PhysicsWorld(balance.physics)
        val hazMap = maps.maps.first { it.id == "hazard_zone" }
        val builtHazMap = MapBuilder.build(hazWorld.world, hazMap, balance.ragdoll)
        val spike = builtHazMap.hazards.first { it.config.kind == "SPIKE" }
        val hRig = RagdollBuilder.build(hazWorld.world, 1, Vector2(spike.config.x, spike.config.y), balance.ragdoll)
        val hFighter = FighterController(1, hRig, HurtboxComponent(1, hRig, 100f), balance, weapons.create("sword"))
        val bus = CombatEventBus()
        val hits = mutableListOf<CombatEvent.HitEvent>()
        bus.subscribe { if (it is CombatEvent.HitEvent) hits.add(it) }

        // Advance into TELEGRAPH (0.8s before active)
        val activeStart = spike.config.cycleSeconds - spike.config.activeSeconds
        val telegraphStart = activeStart - spike.config.telegraphSeconds
        spike.update(telegraphStart + 0.1f, listOf(hFighter), balance.combat, bus)
        assertEquals(HazardState.TELEGRAPH, spike.state)
        assertEquals(100f, hFighter.hurtbox.hp, 0.01f)

        // Advance into ACTIVE
        spike.update(spike.config.telegraphSeconds + 0.1f, listOf(hFighter), balance.combat, bus)
        assertEquals(HazardState.ACTIVE, spike.state)
        assertTrue("Hazard should damage fighter when ACTIVE", hFighter.hurtbox.hp < 100f)
        assertTrue(hits.isNotEmpty())
        hazWorld.dispose()
    }
}
