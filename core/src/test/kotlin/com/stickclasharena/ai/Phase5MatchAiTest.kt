package com.stickclasharena.ai

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.core.MatchPhase
import com.stickclasharena.core.MatchStateMachine
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase5MatchAiTest {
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
    fun aiConfigLoadsThreeDifficultiesWithHardTougherThanEasy() {
        val ai = ConfigLoader.parseAi(loadAsset("config/ai.json"))
        val easy = ai.get(AiDifficulty.EASY)
        val normal = ai.get(AiDifficulty.NORMAL)
        val hard = ai.get(AiDifficulty.HARD)

        assertTrue(hard.reactionDelaySeconds < normal.reactionDelaySeconds)
        assertTrue(normal.reactionDelaySeconds < easy.reactionDelaySeconds)
        assertTrue(hard.aggression > easy.aggression)
        assertTrue(hard.dodgeChance > easy.dodgeChance)
        assertTrue(hard.aimErrorDegrees < easy.aimErrorDegrees)
    }

    @Test
    fun matchStateMachineRunsBo3SuddenDeathAndPause() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val sm = MatchStateMachine(balance.combat)

        assertEquals(MatchPhase.INTRO, sm.phase)
        sm.pause()
        assertEquals(MatchPhase.PAUSED, sm.phase)
        sm.resume()
        assertEquals(MatchPhase.INTRO, sm.phase)

        // Advance through 3-2-1 intro
        sm.update(balance.combat.introCountdownSeconds + 0.05f, 1f, 1f) {}
        assertEquals(MatchPhase.ROUND, sm.phase)

        // Timer hits 0 with tied HP -> Sudden Death
        sm.update(balance.combat.roundDurationSeconds + 0.1f, 0.5f, 0.5f) {}
        assertEquals(MatchPhase.SUDDEN_DEATH, sm.phase)

        // P1 wins round 1
        sm.onRoundKO(1)
        assertEquals(MatchPhase.ROUND_END, sm.phase)
        assertEquals(1, sm.bo3.p1Wins)

        // Advance to round 2
        var respawned = false
        sm.update(balance.combat.roundRespawnDelaySeconds + 0.05f, 1f, 0f) { respawned = true }
        assertTrue(respawned)
        assertEquals(2, sm.roundNumber)
        assertEquals(MatchPhase.INTRO, sm.phase)

        // Start round 2 and P1 wins -> MatchEnd
        sm.update(balance.combat.introCountdownSeconds + 0.05f, 1f, 1f) {}
        sm.onRoundKO(1)
        sm.update(balance.combat.roundRespawnDelaySeconds + 0.05f, 1f, 0f) {}
        assertEquals(MatchPhase.MATCH_END, sm.phase)
        assertEquals(1, sm.bo3.matchWinnerId)
    }

    @Test
    fun aiControllerRecoversWhenOffStageAndApproachesOnStage() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val aiCfg = ConfigLoader.parseAi(loadAsset("config/ai.json"))
        val map = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps.first()
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))

        val world = PhysicsWorld(balance.physics)
        val builtMap = MapBuilder.build(world.world, map, balance.ragdoll)
        val rig1 = RagdollBuilder.build(world.world, 1, Vector2(-4f, 0.2f), balance.ragdoll)
        val rig2 = RagdollBuilder.build(world.world, 2, Vector2(12f, -3.5f), balance.ragdoll) // Off right cliff

        val f1 = FighterController(1, rig1, HurtboxComponent(1, rig1, 100f), balance, weapons.create("sword"))
        val f2 = FighterController(2, rig2, HurtboxComponent(2, rig2, 100f), balance, weapons.create("sword"))

        val ai = AiController(aiCfg.get(AiDifficulty.HARD), { f2 }, { f1 }, { builtMap })
        ai.update(0.2f)
        val input = ai.poll()
        assertTrue("AI off right cliff should steer left toward stage", input.moveX < 0f)

        world.dispose()
    }
}
