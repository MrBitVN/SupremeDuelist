package com.stickclasharena.combat

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.RagdollState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase2CombatTest {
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
    fun knockbackScalesInverselyWithRemainingHp() {
        val fullHpScale = CombatFormula.calculateKnockbackMultiplier(100f, 100f, 1.0f, 2.25f)
        val halfHpScale = CombatFormula.calculateKnockbackMultiplier(50f, 100f, 1.0f, 2.25f)
        val zeroHpScale = CombatFormula.calculateKnockbackMultiplier(0f, 100f, 1.0f, 2.25f)

        assertEquals(1.0f, fullHpScale, 0.001f)
        assertEquals(1.625f, halfHpScale, 0.001f)
        assertEquals(2.25f, zeroHpScale, 0.001f)

        val kbRight = CombatFormula.calculateKnockbackVector(50f, 30f, 1f, 50f, 100f, 1f, 2f, 1f)
        val kbLeft = CombatFormula.calculateKnockbackVector(50f, 30f, -1f, 50f, 100f, 1f, 2f, 1f)
        assertTrue(kbRight.x > 0f && kbRight.y > 0f)
        assertTrue(kbLeft.x < 0f && kbLeft.y > 0f)
        assertEquals(kbRight.x, -kbLeft.x, 0.001f)
    }

    @Test
    fun combatResolverDealsDamageAppliesKnockbackAndPublishesKoRoundEnd() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json"))
        val arena = maps.maps.first { it.id == "arena_classic" }

        val physicsWorld = PhysicsWorld(balance.physics)
        MapBuilder.build(physicsWorld.world, arena, balance.ragdoll)

        val rig1 = RagdollBuilder.build(physicsWorld.world, 1, Vector2(0f, 0.2f), balance.ragdoll)
        val rig2 = RagdollBuilder.build(physicsWorld.world, 2, Vector2(1f, 0.2f), balance.ragdoll)

        val hurt1 = HurtboxComponent(1, rig1, balance.combat.baseMaxHp)
        val hurt2 = HurtboxComponent(2, rig2, 20f)

        val bus = CombatEventBus()
        val events = mutableListOf<CombatEvent>()
        bus.subscribe { events.add(it) }

        val hitStop = HitStopController()
        val shake = ScreenShakeController(balance.combat.screenShakeScale)
        val resolver = CombatResolver(balance.combat, bus, hitStop, shake)

        // Invulnerable target ignores hit
        hurt2.invulnerableTimer = 0.2f
        val dodgedHitbox = mutableListOf(
            HitboxComponent(1, rig2.torso.position.x, rig2.torso.position.y, 0.8f, 25f, 40f, 30f, 1f, 0.3f, 0.05f, 0.1f)
        )
        resolver.resolve(dodgedHitbox, listOf(hurt1, hurt2), 0.016f)
        assertEquals(20f, hurt2.hp, 0.001f)
        assertTrue(events.isEmpty())

        // Vulnerable target takes lethal hit -> KO + RoundEnd
        hurt2.invulnerableTimer = 0f
        val lethalHitbox = mutableListOf(
            HitboxComponent(1, rig2.torso.position.x, rig2.torso.position.y, 0.8f, 25f, 40f, 30f, 1f, 0.3f, 0.05f, 0.1f)
        )
        resolver.resolve(lethalHitbox, listOf(hurt1, hurt2), 0.016f)

        assertEquals(0f, hurt2.hp, 0.001f)
        assertEquals(RagdollState.KO, rig2.state)
        assertTrue(hitStop.isFrozen)
        assertTrue(events.any { it is CombatEvent.HitEvent })
        assertTrue(events.any { it is CombatEvent.KOEvent && it.cause == KOCause.HP_ZERO })
        assertTrue(events.any { it is CombatEvent.RoundEndEvent && it.winnerId == 1 && it.loserId == 2 })

        physicsWorld.dispose()
    }
}
