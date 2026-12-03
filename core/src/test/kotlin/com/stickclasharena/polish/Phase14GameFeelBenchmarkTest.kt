package com.stickclasharena.polish

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.ai.AiController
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
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.StandUpController
import com.stickclasharena.weapons.WeaponContext
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase14GameFeelBenchmarkTest {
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
    fun twentySecondMatchLoopStaysSmoothWithInterpolationAndJuice() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val aiCfg = ConfigLoader.parseAi(loadAsset("config/ai.json"))
        val map = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps.first { it.id == "hazard_zone" }
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))

        val world = PhysicsWorld(balance.physics)
        val builtMap = MapBuilder.build(world.world, map, balance.ragdoll)
        val standUp = StandUpController(balance.standUp)
        val bus = CombatEventBus()
        val effects = CombatEffectManager()
        val hitStop = HitStopController()
        val shake = ScreenShakeController(1f)
        val explosions = ExplosionSystem(balance.combat, bus, hitStop, shake, effects)
        val projectiles = ProjectileManager(balance.physics, explosions, effects)
        val resolver = CombatResolver(balance.combat, bus, hitStop, shake)
        val hitboxes = mutableListOf<HitboxComponent>()

        val rig1 = RagdollBuilder.build(world.world, 1, Vector2(-4f, 0.2f), balance.ragdoll)
        val rig2 = RagdollBuilder.build(world.world, 2, Vector2(4f, 0.2f), balance.ragdoll)
        val p1 = FighterController(1, rig1, HurtboxComponent(1, rig1, 1000f), balance, weapons.create("sword"))
        val p2 = FighterController(2, rig2, HurtboxComponent(2, rig2, 1000f), balance, weapons.create("hammer"))

        val ctx1 = WeaponContext(p1, world.world, hitboxes, projectiles, explosions, effects) { listOf(p1.hurtbox, p2.hurtbox) }
        val ctx2 = WeaponContext(p2, world.world, hitboxes, projectiles, explosions, effects) { listOf(p1.hurtbox, p2.hurtbox) }
        val ai1 = AiController(aiCfg.get(AiDifficulty.HARD), { p1 }, { p2 }, { builtMap })
        val ai2 = AiController(aiCfg.get(AiDifficulty.HARD), { p2 }, { p1 }, { builtMap })

        val totalFrames = 1200 // 20 seconds @ 60Hz
        val dt = 1f / 60f
        var sumMs = 0.0
        var worstMs = 0.0

        // Warmup 30 frames
        repeat(30) {
            world.step(dt, beforeStep = { p1.rig.capturePrevTransforms(); p2.rig.capturePrevTransforms() }) {}
        }

        repeat(totalFrames) {
            val t0 = System.nanoTime()
            ai1.update(dt)
            ai2.update(dt)
            p1.captureFrameInput(ai1.poll())
            p2.captureFrameInput(ai2.poll())
            shake.update(dt)
            if (!hitStop.update(dt)) {
                world.step(dt, beforeStep = { p1.rig.capturePrevTransforms(); p2.rig.capturePrevTransforms() }) { fixedDt ->
                    builtMap.hazards.forEach { it.update(fixedDt, listOf(p1, p2), balance.combat, bus) }
                    p1.updateFixed(fixedDt, standUp.update(world.world, p1.rig), ctx1)
                    p2.updateFixed(fixedDt, standUp.update(world.world, p2.rig), ctx2)
                    projectiles.update(world.world, fixedDt, listOf(p1, p2), hitboxes)
                    resolver.resolve(hitboxes, listOf(p1.hurtbox, p2.hurtbox), fixedDt)
                }
            }
            effects.update(dt)
            val frameMs = (System.nanoTime() - t0) / 1_000_000.0
            sumMs += frameMs
            if (frameMs > worstMs) worstMs = frameMs
        }

        val avgMs = sumMs / totalFrames
        println("BENCHMARK_20S: frames=$totalFrames avgMs=$avgMs worstMs=$worstMs interpAlpha=${world.interpolationAlpha}")
        assertTrue("Avg frame ${avgMs}ms should be < 5.0ms", avgMs < 5.0)
        assertTrue("Worst frame ${worstMs}ms should be < 16.67ms", worstMs < 16.67)
        world.dispose()
    }
}
