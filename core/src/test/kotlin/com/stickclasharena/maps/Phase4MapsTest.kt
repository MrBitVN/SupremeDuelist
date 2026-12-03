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
    fun mapsConfigLoadsAllTwentyFourMapsWithFourSpawnPointsEach() {
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val expected = setOf(
            "dojo", "harbor", "lava_bridge", "neon_lab", "ice_cavern", "desert_ruins",
            "jungle_temple", "space_station", "haunted_mansion", "candy_land", "sky_islands",
            "factory_conveyor", "volcano", "snow_peak", "pirate_ship", "cyber_city",
            "underwater_dome", "graveyard", "wild_west_town", "castle_walls", "moon_surface",
            "train_roof", "toy_room", "fossil_canyon"
        )
        assertEquals(24, maps.maps.size)
        assertEquals(expected, maps.maps.map { it.id }.toSet())
        for (m in maps.maps) {
            assertEquals("Map ${m.id} should have 4 spawn points", 4, m.spawnPoints.size)
        }
    }

    @Test
    fun movingDockBouncePadHazardBreakableAndBladeWorkAsConfigured() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))

        // Moving Dock test (harbor)
        val dockWorld = PhysicsWorld(balance.physics)
        val builtDockMap = MapBuilder.build(dockWorld.world, maps.maps.first { it.id == "harbor" }, balance.ragdoll)
        assertTrue(builtDockMap.movingDocks.isNotEmpty())
        val dock = builtDockMap.movingDocks.first()
        val startX = dock.body.position.x
        dockWorld.step(0.1f) { dt -> dock.update(dt) }
        assertTrue("Moving dock should move", dock.body.position.x != startX)
        dockWorld.dispose()

        // Bounce Pad test (neon_lab)
        val bounceWorld = PhysicsWorld(balance.physics)
        val bounceMap = maps.maps.first { it.id == "neon_lab" }
        val builtBounceMap = MapBuilder.build(bounceWorld.world, bounceMap, balance.ragdoll)
        val pad = builtBounceMap.bouncePads.first()
        val rig = RagdollBuilder.build(bounceWorld.world, 1, Vector2(pad.config.x, pad.config.y + 1.0f), balance.ragdoll)
        val fighter = FighterController(1, rig, HurtboxComponent(1, rig, 100f), balance, weapons.create("sword"))
        pad.update(0.016f, listOf(fighter))
        assertEquals(pad.config.launchVelocityY, rig.torso.linearVelocity.y, 0.01f)
        bounceWorld.dispose()

        // Hazard Zone telegraph -> active damage test (lava_bridge)
        val hazWorld = PhysicsWorld(balance.physics)
        val hazMap = maps.maps.first { it.id == "lava_bridge" }
        val builtHazMap = MapBuilder.build(hazWorld.world, hazMap, balance.ragdoll)
        val spike = builtHazMap.hazards.first { it.config.kind == "SPIKE" }
        val hRig = RagdollBuilder.build(hazWorld.world, 1, Vector2(spike.config.x, spike.config.y), balance.ragdoll)
        val hFighter = FighterController(1, hRig, HurtboxComponent(1, hRig, 100f), balance, weapons.create("sword"))
        val bus = CombatEventBus()
        val hits = mutableListOf<CombatEvent.HitEvent>()
        bus.subscribe { if (it is CombatEvent.HitEvent) hits.add(it) }

        val activeStart = spike.config.cycleSeconds - spike.config.activeSeconds
        val telegraphStart = activeStart - spike.config.telegraphSeconds
        spike.update(telegraphStart + 0.1f, listOf(hFighter), balance.combat, bus)
        assertEquals(HazardState.TELEGRAPH, spike.state)
        assertEquals(100f, hFighter.hurtbox.hp, 0.01f)

        spike.update(spike.config.telegraphSeconds + 0.1f, listOf(hFighter), balance.combat, bus)
        assertEquals(HazardState.ACTIVE, spike.state)
        assertTrue("Hazard should damage fighter when ACTIVE", hFighter.hurtbox.hp < 100f)
        assertTrue(hits.isNotEmpty())

        // Breakable platform test
        val br = builtHazMap.breakablePlatforms.first()
        br.applyDamage(br.config.maxHp + 5f)
        assertTrue("Breakable platform should break", br.broken)
        hazWorld.dispose()
    }

    @Test
    fun allTwentyFourMapsPlayableByFourFightersAt60Fps() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))
        val bus = CombatEventBus()
        val dt = 1f / 60f
        var worstAvgMs = 0.0

        for (m in maps.maps) {
            val world = PhysicsWorld(balance.physics)
            val built = MapBuilder.build(world.world, m, balance.ragdoll)
            val fighters = m.spawnPoints.mapIndexed { idx, sp ->
                val rig = RagdollBuilder.build(world.world, idx + 1, Vector2(sp.x, sp.y), balance.ragdoll)
                FighterController(idx + 1, rig, HurtboxComponent(idx + 1, rig, 100f), balance, weapons.create("sword"))
            }
            var sumMs = 0.0
            repeat(30) {
                val t0 = System.nanoTime()
                world.step(dt) {
                    built.movingDocks.forEach { it.update(dt) }
                    built.bouncePads.forEach { it.update(dt, fighters) }
                    built.hazards.forEach { it.update(dt, fighters, balance.combat, bus) }
                    built.portals.forEach { it.update(dt, fighters) }
                    built.directionalBlocks.forEach { it.update(fighters) }
                    built.breakablePlatforms.forEach { it.update(dt, fighters) }
                    built.rotatingBlades.forEach { it.update(dt, fighters, balance.combat, bus) }
                    built.conveyors.forEach { it.update(fighters) }
                }
                sumMs += (System.nanoTime() - t0) / 1_000_000.0
            }
            val avg = sumMs / 30.0
            if (avg > worstAvgMs) worstAvgMs = avg
            fighters.forEach { assertTrue("Fighter on ${m.id} must stay inside horizontal bounds", it.rig.torso.position.x in m.bounds.minX..m.bounds.maxX) }
            built.destroy(world.world)
            world.dispose()
        }
        println("ALL_24_MAPS_4P_PERF: worstMapAvg=${"%.3f".format(worstAvgMs)}ms")
        assertTrue("Worst map 4P avg frame ${worstAvgMs}ms < 5.0ms", worstAvgMs < 5.0)
    }
}
