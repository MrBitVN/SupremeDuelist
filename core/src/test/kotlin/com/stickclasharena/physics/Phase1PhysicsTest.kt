package com.stickclasharena.physics

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.maps.MapBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import kotlin.math.abs

class Phase1PhysicsTest {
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
    fun ragdollHasTenBodiesNineJointsAndStandsStable() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val arena = maps.maps.first { it.id == "arena_classic" }

        val physicsWorld = PhysicsWorld(balance.physics)
        val standUp = StandUpController(balance.standUp)
        MapBuilder.build(physicsWorld.world, arena, balance.ragdoll)

        val rigs = (0 until 4).map { idx ->
            val sp = arena.spawnPoints[idx]
            RagdollBuilder.build(physicsWorld.world, idx + 1, Vector2(sp.x, sp.y), balance.ragdoll)
        }

        assertEquals(10, rigs[0].allBodies.size)
        assertEquals(9, rigs[0].joints.size)

        // Step 120 frames (2 seconds) with 4 ragdolls active
        repeat(120) {
            physicsWorld.step(balance.physics.fixedTimeStep) { dt ->
                rigs.forEach {
                    it.updateTimers(dt)
                    standUp.update(physicsWorld.world, it)
                }
            }
        }

        // Verify all 4 ragdolls remain upright, finite, and within velocity clamps
        for (rig in rigs) {
            assertEquals(RagdollState.ALIVE, rig.state)
            assertFalse(rig.torso.position.x.isNaN())
            assertFalse(rig.torso.position.y.isNaN())
            assertTrue("Torso should stay upright", abs(rig.torso.angle) < 0.45f)
            assertTrue(
                "Velocity X clamped",
                abs(rig.torso.linearVelocity.x) <= balance.physics.maxVelocityX + 0.001f
            )
            assertTrue(
                "Velocity Y clamped",
                abs(rig.torso.linearVelocity.y) <= balance.physics.maxVelocityY + 0.001f
            )
        }

        physicsWorld.dispose()
    }

    @Test
    fun impulseThrowsRagdollOffCliffAndTriggersOutOfBounds() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val arena = maps.maps.first { it.id == "arena_classic" }

        val physicsWorld = PhysicsWorld(balance.physics)
        val standUp = StandUpController(balance.standUp)
        val oobDetector = OutOfBoundsDetector(arena.bounds)
        MapBuilder.build(physicsWorld.world, arena, balance.ragdoll)

        val rig = RagdollBuilder.build(
            physicsWorld.world,
            1,
            Vector2(arena.spawnPoints[1].x, arena.spawnPoints[1].y),
            balance.ragdoll
        )

        // Throw toward right cliff edge
        rig.applyImpulseToTorso(
            balance.debugTest.testImpulseX * 2f,
            balance.debugTest.testImpulseY,
            balance.debugTest.testStunSeconds * 3f
        )
        assertEquals(RagdollState.STUNNED, rig.state)

        var oobTriggered = false
        repeat(240) {
            physicsWorld.step(balance.physics.fixedTimeStep) { dt ->
                rig.updateTimers(dt)
                standUp.update(physicsWorld.world, rig)
            }
            oobDetector.check(rig) {
                oobTriggered = true
            }
        }

        assertTrue("Expected ragdoll to fall off cliff and trigger OOB", oobTriggered)
        assertEquals(RagdollState.OOB, rig.state)

        physicsWorld.dispose()
    }
}
