package com.stickclasharena.audit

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
import com.stickclasharena.data.CharacterRegistry
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.maps.OneWayContactListener
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.StandUpController
import com.stickclasharena.weapons.WeaponContext
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import kotlin.math.abs

class Phase12AuditTest {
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
    fun matrixAuditAllMapsAllWeaponsAllCharactersNoNanNoExplosion() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))
        val characters = CharacterRegistry(ConfigLoader.parseCharacters(loadAsset("config/characters.json")))
        val aiCfg = ConfigLoader.parseAi(loadAsset("config/ai.json"))

        var scenariosRun = 0
        val startNs = System.nanoTime()
        val rt = Runtime.getRuntime()
        val memBefore = rt.totalMemory() - rt.freeMemory()

        for (map in maps) {
            for (wIdx in weapons.definitions.indices) {
                val wDef = weapons.definitions[wIdx]
                val c1 = characters.all[wIdx % characters.all.size]
                val c2 = characters.all[(wIdx + 1) % characters.all.size]

                val world = PhysicsWorld(balance.physics)
                world.world.setContactListener(OneWayContactListener())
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

                val sp1 = map.spawnPoints[0]
                val sp2 = map.spawnPoints[1]
                val rig1 = RagdollBuilder.build(world.world, 1, Vector2(sp1.x, sp1.y), balance.ragdoll)
                val rig2 = RagdollBuilder.build(world.world, 2, Vector2(sp2.x, sp2.y), balance.ragdoll)

                val p1 = FighterController(1, rig1, HurtboxComponent(1, rig1, 100f * c1.stats.hpMultiplier, c1.stats.armorReduction), balance, weapons.create(wDef.id), c1)
                val p2 = FighterController(2, rig2, HurtboxComponent(2, rig2, 100f * c2.stats.hpMultiplier, c2.stats.armorReduction), balance, weapons.create(wDef.id), c2)

                val ctx1 = WeaponContext(p1, world.world, hitboxes, projectiles, explosions, effects) { listOf(p1.hurtbox, p2.hurtbox) }
                val ctx2 = WeaponContext(p2, world.world, hitboxes, projectiles, explosions, effects) { listOf(p1.hurtbox, p2.hurtbox) }

                val ai1 = AiController(aiCfg.get(AiDifficulty.HARD), { p1 }, { p2 }, { builtMap })
                val ai2 = AiController(aiCfg.get(AiDifficulty.NORMAL), { p2 }, { p1 }, { builtMap })

                repeat(90) {
                    ai1.update(balance.physics.fixedTimeStep)
                    ai2.update(balance.physics.fixedTimeStep)
                    p1.captureFrameInput(ai1.poll())
                    p2.captureFrameInput(ai2.poll())

                    world.step(balance.physics.fixedTimeStep) { dt ->
                        builtMap.movingDocks.forEach { it.update(dt) }
                        builtMap.bouncePads.forEach { it.update(dt, listOf(p1, p2)) }
                        builtMap.hazards.forEach { it.update(dt, listOf(p1, p2), balance.combat, bus) }
                        p1.updateFixed(dt, standUp.update(world.world, p1.rig), ctx1)
                        p2.updateFixed(dt, standUp.update(world.world, p2.rig), ctx2)
                        projectiles.update(world.world, dt, listOf(p1, p2), hitboxes)
                        resolver.resolve(hitboxes, listOf(p1.hurtbox, p2.hurtbox), dt)
                    }
                    effects.update(balance.physics.fixedTimeStep)
                }

                for (body in p1.rig.allBodies + p2.rig.allBodies) {
                    assertFalse("NaN position in ${map.id}/${wDef.id}", body.position.x.isNaN() || body.position.y.isNaN())
                    assertTrue(
                        "Velocity X clamped in ${map.id}/${wDef.id}",
                        abs(body.linearVelocity.x) <= balance.physics.maxVelocityX + 0.01f
                    )
                    assertTrue(
                        "Velocity Y clamped in ${map.id}/${wDef.id}",
                        abs(body.linearVelocity.y) <= balance.physics.maxVelocityY + 0.01f
                    )
                }
                world.dispose()
                scenariosRun++
            }
        }

        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val memAfter = rt.totalMemory() - rt.freeMemory()
        val memDeltaMb = (memAfter - memBefore) / (1024.0 * 1024.0)
        println("AUDIT_MATRIX: scenarios=$scenariosRun totalMs=$elapsedMs avgScenarioMs=${elapsedMs / scenariosRun} memDeltaMB=$memDeltaMb")
        assertTrue(scenariosRun == maps.size * weapons.definitions.size)
    }
}
