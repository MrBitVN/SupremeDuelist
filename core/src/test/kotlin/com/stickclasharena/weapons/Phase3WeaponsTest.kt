package com.stickclasharena.weapons

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.ProjectileMath
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class Phase3WeaponsTest {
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
    fun weaponsConfigLoadsAllEightWeapons() {
        val config = ConfigLoader.parseWeapons(loadAsset("config/weapons.json"))
        val expected = setOf(
            "sword", "hammer", "spear", "bow",
            "shield", "bomb", "hook", "lightning_wand"
        )
        assertTrue(config.weapons.size >= 30)
        assertTrue(config.weapons.map { it.id }.toSet().containsAll(expected))

        val registry = WeaponRegistry(config)
        for (id in expected) {
            assertEquals(id, registry.create(id).definition.id)
        }
    }

    @Test
    fun projectileMathIntegratesGravityAndPosition() {
        val dt = 0.5f
        val vy1 = ProjectileMath.stepVelocityY(10f, -20f, 0.5f, dt)
        assertEquals(5f, vy1, 0.001f)
        val y1 = ProjectileMath.stepPosition(0f, vy1, dt)
        assertEquals(2.5f, y1, 0.001f)
    }

    @Test
    fun explosionFalloffScalesWithDistanceAndExcludesOutsideRadius() {
        val centerHit = ProjectileMath.calculateExplosionFalloff(
            0f, 0f, 0f, 0f,
            radius = 4f, maxDamage = 20f, maxKnockback = 100f, minFalloffMultiplier = 0.25f
        )
        assertNotNull(centerHit)
        assertEquals(20f, centerHit!!.damage, 0.001f)
        assertEquals(1.0f, centerHit.falloffMultiplier, 0.001f)

        val midHit = ProjectileMath.calculateExplosionFalloff(
            0f, 0f, 2f, 0f,
            radius = 4f, maxDamage = 20f, maxKnockback = 100f, minFalloffMultiplier = 0.25f
        )
        assertNotNull(midHit)
        assertEquals(0.625f, midHit!!.falloffMultiplier, 0.001f)
        assertEquals(12.5f, midHit.damage, 0.001f)
        assertTrue(midHit.knockbackX > 0f)

        val outOfRange = ProjectileMath.calculateExplosionFalloff(
            0f, 0f, 4.1f, 0f,
            radius = 4f, maxDamage = 20f, maxKnockback = 100f, minFalloffMultiplier = 0.25f
        )
        assertNull(outOfRange)
    }

    @Test
    fun stunLockCapGrantsImmunityAfterMaxConsecutiveStuns() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val arena = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps.first()
        val physicsWorld = PhysicsWorld(balance.physics)
        MapBuilder.build(physicsWorld.world, arena, balance.ragdoll)

        val rig = RagdollBuilder.build(physicsWorld.world, 1, Vector2(0f, 0.2f), balance.ragdoll)
        val hurtbox = HurtboxComponent(1, rig, balance.combat.baseMaxHp)

        val maxChain = balance.combat.maxConsecutiveStunChain
        for (i in 1 until maxChain) {
            val applied = hurtbox.applyStunWithCap(0.3f, balance.combat)
            assertEquals(0.3f, applied, 0.001f)
        }
        // Hit reaching maxChain triggers stun immunity and returns 0 stun
        val capped = hurtbox.applyStunWithCap(0.3f, balance.combat)
        assertEquals(0f, capped, 0.001f)
        assertTrue(hurtbox.stunImmunityTimer > 0f)

        physicsWorld.dispose()
    }
}
