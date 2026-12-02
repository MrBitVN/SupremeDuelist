package com.stickclasharena.modes

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.CombatEffectManager
import com.stickclasharena.combat.CombatEventBus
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
import com.stickclasharena.physics.OutOfBoundsDetector
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase7SurvivalTest {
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
    fun survivalEnforcesSimultaneousCapOffersThreeBuffsAndPersistsHighScores() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val aiCfg = ConfigLoader.parseAi(loadAsset("config/ai.json"))
        val map = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps.first()
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))
        val save = SaveManager(InMemorySaveStorage())

        val world = PhysicsWorld(balance.physics)
        val builtMap = MapBuilder.build(world.world, map, balance.ragdoll)
        val oob = OutOfBoundsDetector(map.bounds)
        val bus = CombatEventBus()
        val effects = CombatEffectManager()
        val explosions = ExplosionSystem(balance.combat, bus, HitStopController(), ScreenShakeController(1f), effects)
        val projectiles = ProjectileManager(balance.physics, explosions, effects)
        val hitboxes = mutableListOf<HitboxComponent>()

        val rig = RagdollBuilder.build(world.world, 1, Vector2(0f, 0.2f), balance.ragdoll)
        val player = FighterController(1, rig, HurtboxComponent(1, rig, balance.combat.baseMaxHp), balance, weapons.create("sword"))

        val survival = SurvivalMode(balance, aiCfg, weapons, save)
        survival.startRun(world.world, builtMap, player, "sword")

        // Step enough to spawn wave 1
        repeat(10) {
            survival.update(1.0f, world.world, builtMap, oob, player, "sword", hitboxes, projectiles, explosions, effects)
        }
        assertTrue(survival.activeEnemies.size <= aiCfg.survival.maxSimultaneousEnemies)
        assertTrue(survival.activeEnemies.isNotEmpty())

        // Buff selection returns 3 distinct buffs
        val buffs = survival.pickThreeRandomBuffs()
        assertEquals(3, buffs.size)
        assertEquals(3, buffs.map { it.id }.toSet().size)

        // Clear all enemies -> enters BUFF_SELECT -> selectBuff advances wave
        survival.clearEnemies(world.world)
        survival.update(0.1f, world.world, builtMap, oob, player, "sword", hitboxes, projectiles, explosions, effects)
        assertEquals(SurvivalState.BUFF_SELECT, survival.state)
        assertTrue(survival.coinsEarned > 0)

        survival.selectBuff(0, player, builtMap)
        assertEquals(2, survival.wave)
        assertEquals(SurvivalState.FIGHTING, survival.state)

        // Player death ends run and persists high score per weapon
        player.hurtbox.hp = 0f
        survival.update(0.1f, world.world, builtMap, oob, player, "sword", hitboxes, projectiles, explosions, effects)
        assertEquals(SurvivalState.GAME_OVER, survival.state)
        assertTrue(survival.isNewHighScore)
        assertEquals(2, save.getBestWave("sword"))
        assertFalse(save.recordSurvivalWave("sword", 1))
        assertEquals(2, save.getBestWave("sword"))

        world.dispose()
    }
}
