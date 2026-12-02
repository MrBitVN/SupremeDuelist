package com.stickclasharena.polish

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.CombatEffectManager
import com.stickclasharena.combat.CombatEventBus
import com.stickclasharena.combat.CombatResolver
import com.stickclasharena.combat.ExplosionSystem
import com.stickclasharena.combat.HitStopController
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.ProjectileManager
import com.stickclasharena.combat.ScreenShakeController
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.modes.SurvivalMode
import com.stickclasharena.physics.OutOfBoundsDetector
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.StandUpController
import com.stickclasharena.weapons.WeaponContext
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase11PolishTest {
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
    fun particlePoolEnforcesHardCap() {
        val effects = CombatEffectManager()
        repeat(200) {
            effects.addTrail(0f, 0f, 1f, 1f, Color.CYAN, 1.0f)
            effects.addExplosionRing(0f, 0f, 2f, Color.ORANGE, 1.0f)
            effects.addLightningBolt(0f, 0f, 2f, 2f, 5, Color.YELLOW, 1.0f)
        }
        val maxTotal = CombatEffectManager.MAX_TRAILS +
            CombatEffectManager.MAX_RINGS +
            CombatEffectManager.MAX_BOLTS +
            CombatEffectManager.MAX_SPARKS
        assertTrue(effects.activeEffectCount <= maxTotal)
    }

    @Test
    fun heavySurvivalOnHazardZoneRunsWellWithinSixtyFpsBudget() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val aiCfg = ConfigLoader.parseAi(loadAsset("config/ai.json"))
        val hazardMap = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps.first { it.id == "hazard_zone" }
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))
        val save = SaveManager(InMemorySaveStorage())

        val world = PhysicsWorld(balance.physics)
        val builtMap = MapBuilder.build(world.world, hazardMap, balance.ragdoll)
        val standUp = StandUpController(balance.standUp)
        val oob = OutOfBoundsDetector(hazardMap.bounds)
        val bus = CombatEventBus()
        val effects = CombatEffectManager()
        val hitStop = HitStopController()
        val shake = ScreenShakeController(1f)
        val explosions = ExplosionSystem(balance.combat, bus, hitStop, shake, effects)
        val projectiles = ProjectileManager(balance.physics, explosions, effects)
        val resolver = CombatResolver(balance.combat, bus, hitStop, shake)
        val hitboxes = mutableListOf<HitboxComponent>()

        val rig = RagdollBuilder.build(world.world, 1, Vector2(0f, 0.2f), balance.ragdoll)
        val player = FighterController(1, rig, HurtboxComponent(1, rig, 1000f), balance, weapons.create("bomb"))
        val playerCtx = WeaponContext(player, world.world, hitboxes, projectiles, explosions, effects) {
            listOf(player.hurtbox)
        }

        val survival = SurvivalMode(balance, aiCfg, weapons, save)
        survival.startRun(world.world, builtMap, player, "bomb")

        val startNs = System.nanoTime()
        val frames = 300
        val dt = balance.physics.fixedTimeStep
        repeat(frames) {
            survival.update(dt, world.world, builtMap, oob, player, "bomb", hitboxes, projectiles, explosions, effects)
            val allFighters = listOf(player) + survival.activeEnemies.map { it.fighter }
            val allHurtboxes = allFighters.map { it.hurtbox }
            world.step(dt) { fixedDt ->
                builtMap.hazards.forEach { it.update(fixedDt, allFighters, balance.combat, bus) }
                val g1 = standUp.update(world.world, player.rig)
                player.updateFixed(fixedDt, g1, playerCtx)
                for (e in survival.activeEnemies) {
                    val ge = standUp.update(world.world, e.fighter.rig)
                    e.fighter.updateFixed(fixedDt, ge, e.weaponCtx)
                }
                projectiles.update(world.world, fixedDt, allFighters, hitboxes)
                resolver.resolve(hitboxes, allHurtboxes, fixedDt)
            }
            effects.update(dt)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val avgFrameMs = elapsedMs / frames
        // Budget at 60fps is 16.67ms/frame; physics+logic should stay well under 8ms/frame
        assertTrue("Avg frame ${avgFrameMs}ms exceeded 8ms", avgFrameMs < 8.0)

        world.dispose()
    }
}
