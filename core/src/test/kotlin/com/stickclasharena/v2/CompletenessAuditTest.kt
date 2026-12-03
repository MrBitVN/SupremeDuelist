package com.stickclasharena.v2

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.ai.AiController
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.CombatEffectManager
import com.stickclasharena.combat.CombatEventBus
import com.stickclasharena.combat.ExplosionSystem
import com.stickclasharena.combat.HitStopController
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.ProjectileManager
import com.stickclasharena.combat.ScreenShakeController
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.core.WifiLanService
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.modes.SportsKind
import com.stickclasharena.modes.SportsMode
import com.stickclasharena.modes.SurvivalMode
import com.stickclasharena.physics.OutOfBoundsDetector
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.StandUpController
import com.stickclasharena.ui.MapEditorOverlay
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class CompletenessAuditTest {
    companion object {
        @JvmStatic
        @BeforeClass
        fun initBox2D() {
            Box2D.init()
        }

        private fun rootFile(relativePath: String): File {
            val c1 = File("../$relativePath")
            val c2 = File(relativePath)
            return if (c1.exists()) c1 else c2
        }

        private fun loadAsset(relativePath: String): String =
            rootFile("android/assets/$relativePath").readText(Charsets.UTF_8)
    }

    @Test
    fun auditSharedJsonAssetsAndCounts() {
        val weapons = ConfigLoader.parseWeapons(loadAsset("config/weapons.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val cosmetics = ConfigLoader.parseCosmetics(loadAsset("config/cosmetics.json"))
        val characters = ConfigLoader.parseCharacters(loadAsset("config/characters.json"))

        assertEquals(32, weapons.weapons.size)
        assertEquals(24, maps.maps.size)
        assertTrue(cosmetics.colors.isNotEmpty())
        assertTrue(cosmetics.heads.isNotEmpty())
        assertTrue(characters.characters.isNotEmpty())

        for (m in maps.maps) {
            val dir = rootFile("android/assets/maps/${m.id}")
            assertTrue("Map dir exists: ${m.id}", dir.isDirectory)
            assertTrue("${m.id}/layers.json exists", File(dir, "layers.json").exists())
        }
        val sportsArenas = listOf(
            "pitch_bridge", "pitch_stadium", "pitch_beach",
            "court_dino", "court_street", "court_neon"
        )
        for (id in sportsArenas) {
            val dir = rootFile("android/assets/maps/$id")
            assertTrue("Sports arena dir exists: $id", dir.isDirectory)
            assertTrue("$id/layers.json exists", File(dir, "layers.json").exists())
        }

        val iosProject = rootFile("ios/project.yml").readText(Charsets.UTF_8)
        assertTrue("iOS bundles ../android/assets/config directly", iosProject.contains("../android/assets/config"))
    }

    @Test
    fun auditFlowsAndRewardsEndToEnd() {
        val save = SaveManager(InMemorySaveStorage())

        assertTrue(save.canClaimDailyGift(1_000_000_000L))
        assertTrue(save.claimDailyGift(100, 1_000_000_000L))
        assertEquals(100, save.getCoins())
        assertFalse(save.canClaimDailyGift(1_000_000_000L))

        assertEquals(1, save.getPlayerLevel())
        assertTrue(save.getPlayerLevel() < WifiLanService.UNLOCK_LEVEL)
        repeat(8) { save.incrementLevel() }
        assertTrue(save.getPlayerLevel() >= WifiLanService.UNLOCK_LEVEL)

        assertTrue(save.recordSurvivalWave("sword", 4))
        assertEquals(4, save.getBestWave("sword"))
        save.recordBossCleared(2)
        assertEquals(2, save.getBossesCleared())

        val editor = MapEditorOverlay({}, {})
        editor.placeItem(0f, 2f)
        val builtCustom = editor.buildMapDefinition()
        assertEquals("custom_editor_map", builtCustom.id)
        assertTrue(builtCustom.platforms.size >= 2)
    }

    @Test
    fun auditHeaviestPerformanceCasesStayWellUnder16msBudget() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val aiCfg = ConfigLoader.parseAi(loadAsset("config/ai.json"))
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))
        val save = SaveManager(InMemorySaveStorage())
        val dt = 1f / 60f

        // 1) 4 Players on heaviest hazard map (space_station: portals, directional blocks, hazards)
        val hazardMap = maps.maps.first { it.id == "space_station" }
        run {
            val world = PhysicsWorld(balance.physics)
            val built = MapBuilder.build(world.world, hazardMap, balance.ragdoll)
            val standUp = StandUpController(balance.standUp)
            val fighters = (0 until 4).map { idx ->
                val sp = hazardMap.spawnPoints[idx % hazardMap.spawnPoints.size]
                val rig = RagdollBuilder.build(world.world, idx + 1, Vector2(sp.x, sp.y), balance.ragdoll)
                val wpnId = listOf("katana", "flail", "warp_gun", "bow")[idx]
                FighterController(idx + 1, rig, HurtboxComponent(idx + 1, rig, 100f), balance, weapons.create(wpnId))
            }
            val ais = fighters.drop(1).map { self ->
                AiController(
                    difficulty = aiCfg.get(AiDifficulty.HARD),
                    selfProvider = { self },
                    targetProvider = { fighters[0] },
                    mapProvider = { built }
                )
            }

            val eventBus = CombatEventBus()
            val timesMs = DoubleArray(300)
            for (f in 0 until 300) {
                val t0 = System.nanoTime()
                fighters[0].captureFrameInput(FighterInputState(moveX = if (f % 40 < 20) 1f else -1f, attackPressed = f % 15 == 0))
                for (i in ais.indices) {
                    ais[i].update(dt)
                    fighters[i + 1].captureFrameInput(ais[i].poll())
                }
                world.step(dt) {
                    fighters.forEach { standUp.update(world.world, it.rig) }
                    built.movingDocks.forEach { it.update(dt) }
                    built.portals.forEach { it.update(dt, fighters) }
                    built.directionalBlocks.forEach { it.update(fighters) }
                    built.hazards.forEach { it.update(dt, fighters, balance.combat, eventBus) }
                }
                timesMs[f] = (System.nanoTime() - t0) / 1_000_000.0
            }
            val avg = timesMs.average()
            val p95 = timesMs.sortedArray()[(timesMs.size * 0.95).toInt()]
            println("AUDIT_PERF[4P_HAZARD]: avg=${"%.3f".format(avg)}ms p95=${"%.3f".format(p95)}ms")
            assertTrue("4P + Hazard avg < 16.67ms (was $avg)", avg < 16.67)
            world.dispose()
        }

        // 2) Survival Horde
        run {
            val dojo = maps.maps.first { it.id == "dojo" }
            val world = PhysicsWorld(balance.physics)
            val built = MapBuilder.build(world.world, dojo, balance.ragdoll)
            val standUp = StandUpController(balance.standUp)
            val oob = OutOfBoundsDetector(dojo.bounds)
            val hitboxes = mutableListOf<HitboxComponent>()
            val eventBus = CombatEventBus()
            val hitStop = HitStopController()
            val screenShake = ScreenShakeController(balance.combat.screenShakeScale)
            val effects = CombatEffectManager()
            val explosions = ExplosionSystem(balance.combat, eventBus, hitStop, screenShake, effects)
            val projectiles = ProjectileManager(balance.physics, explosions, effects)
            val playerRig = RagdollBuilder.build(world.world, 1, Vector2(-3f, 0.5f), balance.ragdoll)
            val player = FighterController(1, playerRig, HurtboxComponent(1, playerRig, 100f), balance, weapons.create("sword"))
            val survival = SurvivalMode(balance, aiCfg, weapons, save)
            survival.startRun(world.world, built, player, "sword")

            val timesMs = DoubleArray(300)
            for (f in 0 until 300) {
                val t0 = System.nanoTime()
                player.captureFrameInput(FighterInputState(moveX = 0.5f, attackPressed = f % 12 == 0))
                world.step(dt) {
                    standUp.update(world.world, player.rig)
                    survival.update(
                        dt, world.world, built, oob, player, "sword",
                        hitboxes, projectiles, explosions, effects
                    )
                }
                timesMs[f] = (System.nanoTime() - t0) / 1_000_000.0
            }
            val avg = timesMs.average()
            val p95 = timesMs.sortedArray()[(timesMs.size * 0.95).toInt()]
            println("AUDIT_PERF[SURVIVAL]: avg=${"%.3f".format(avg)}ms p95=${"%.3f".format(p95)}ms")
            assertTrue("Survival avg < 16.67ms (was $avg)", avg < 16.67)
            world.dispose()
        }

        // 3) Sports Mini-Game (Football with weapons enabled)
        run {
            val world = PhysicsWorld(balance.physics)
            val sports = SportsMode(SportsKind.FOOTBALL, unarmedOnly = false)
            val arena = sports.currentArena()
            MapBuilder.build(world.world, arena, balance.ragdoll)
            val standUp = StandUpController(balance.standUp)
            sports.start(world.world)
            val p1Rig = RagdollBuilder.build(world.world, 1, Vector2(-4f, 0f), balance.ragdoll)
            val p2Rig = RagdollBuilder.build(world.world, 2, Vector2(4f, 0f), balance.ragdoll)
            val p1 = FighterController(1, p1Rig, HurtboxComponent(1, p1Rig, 100f), balance, weapons.create("boots"))
            val p2 = FighterController(2, p2Rig, HurtboxComponent(2, p2Rig, 100f), balance, weapons.create("boots"))
            val timesMs = DoubleArray(300)
            for (f in 0 until 300) {
                val t0 = System.nanoTime()
                val in1 = FighterInputState(moveX = 1f, attackPressed = f % 20 == 0)
                val in2 = sports.pollCpuInput(p2, AiDifficulty.HARD, p1)
                p1.captureFrameInput(in1)
                p2.captureFrameInput(in2)
                world.step(dt) {
                    standUp.update(world.world, p1.rig)
                    standUp.update(world.world, p2.rig)
                    sports.update(dt, arena.bounds, listOf(p1, p2), listOf(in1, in2))
                }
                timesMs[f] = (System.nanoTime() - t0) / 1_000_000.0
            }
            val avg = timesMs.average()
            println("AUDIT_PERF[SPORTS]: avg=${"%.3f".format(avg)}ms")
            assertTrue("Sports avg < 16.67ms (was $avg)", avg < 16.67)
            world.dispose()
        }
    }
}
