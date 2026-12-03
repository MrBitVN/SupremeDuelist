package com.stickclasharena.v2

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.modes.SportsKind
import com.stickclasharena.modes.SportsMode
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.StandUpController
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class SportsMiniGamesTest {
    companion object {
        @JvmStatic
        @BeforeClass
        fun initBox2D() {
            Box2D.init()
        }

        private fun assetText(rel: String): String {
            val f = listOf(File("../android/assets/$rel"), File("android/assets/$rel")).firstOrNull { it.exists() }
                ?: error("Missing $rel")
            return f.readText(Charsets.UTF_8)
        }
    }

    @Test
    fun bothSportsHaveThreeThemedParallaxArenas() {
        val sports = SportsMode()
        assertEquals(3, sports.footballArenas.size)
        assertEquals(3, sports.basketballArenas.size)
        val root = if (File("../android/assets").exists()) File("../android/assets") else File("android/assets")
        for (a in sports.footballArenas + sports.basketballArenas) {
            assertTrue("${a.id}/layers.json exists", File(root, "maps/${a.id}/layers.json").exists())
            assertTrue("${a.id}/far.png exists", File(root, "maps/${a.id}/far.png").exists())
        }
    }

    @Test
    fun footballAndBasketballCompleteFull90sMatchWithBallInBoundsAt60Fps() {
        val balance = ConfigLoader.parseBalance(assetText("config/balance.json"))
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(assetText("config/weapons.json")))

        for (kind in listOf(SportsKind.FOOTBALL, SportsKind.BASKETBALL)) {
            val sports = SportsMode(kind, unarmedOnly = true)
            val arena = sports.currentArena()
            val world = PhysicsWorld(balance.physics)
            val built = MapBuilder.build(world.world, arena, balance.ragdoll)
            val standUp = StandUpController(balance.standUp)

            val rig1 = RagdollBuilder.build(world.world, 1, Vector2(-4.5f, 0.2f), balance.ragdoll)
            val rig2 = RagdollBuilder.build(world.world, 2, Vector2(4.5f, 0.2f), balance.ragdoll)
            val p1 = FighterController(1, rig1, HurtboxComponent(1, rig1, 100f), balance, weapons.create("sword"))
            val p2 = FighterController(2, rig2, HurtboxComponent(2, rig2, 100f), balance, weapons.create("sword"))

            sports.start(world.world)
            val dt = 1f / 60f
            val totalFrames = 90 * 60 + 5 // Full 90s match (extra frames absorb float rounding)
            var sumMs = 0.0

            for (f in 0 until totalFrames) {
                val t0 = System.nanoTime()
                val in1 = sports.pollCpuInput(p1, AiDifficulty.HARD, p2)
                val in2 = sports.pollCpuInput(p2, AiDifficulty.NORMAL, p1)
                p1.captureFrameInput(in1.copy(attackPressed = false, attackHeld = false))
                p2.captureFrameInput(in2.copy(attackPressed = false, attackHeld = false))
                world.step(dt) {
                    standUp.update(world.world, p1.rig)
                    standUp.update(world.world, p2.rig)
                    sports.update(dt, arena.bounds, listOf(p1, p2), listOf(in1, in2))
                }
                val b = sports.ball!!
                assertTrue("$kind ball X in bounds", b.position.x in arena.bounds.minX..arena.bounds.maxX)
                assertTrue("$kind ball Y in bounds", b.position.y >= arena.bounds.oobY && b.position.y <= arena.bounds.maxY)
                sumMs += (System.nanoTime() - t0) / 1_000_000.0
            }

            assertTrue("$kind finished after 90s", sports.isFinished)
            val avgMs = sumMs / totalFrames
            println("SPORTS_90S[$kind]: avg=${"%.3f".format(avgMs)}ms score=${sports.p1Score}:${sports.p2Score}")
            assertTrue("$kind avg frame ${avgMs}ms < 5.0ms", avgMs < 5.0)
            sports.destroyBall(world.world)
            built.destroy(world.world)
            world.dispose()
        }
    }
}
