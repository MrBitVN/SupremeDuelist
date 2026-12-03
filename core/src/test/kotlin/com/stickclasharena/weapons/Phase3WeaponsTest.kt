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
    fun weaponsConfigLoadsAllThirtyTwoNamedWeapons() {
        val config = ConfigLoader.parseWeapons(loadAsset("config/weapons.json"))
        val expected = setOf(
            "sword", "katana", "rapier", "dagger", "axe", "hammer", "scythe", "lance",
            "flail", "nunchucks", "circular_saw", "boxing_gloves", "boots", "bow", "gun",
            "boomerang", "kunai", "bomb", "grapple", "anchor", "scepter", "thunderbolt",
            "snowball", "ice_cream", "energy_shield", "magnet", "warp_gun", "guitar",
            "harp", "laptop", "football", "basketball"
        )
        assertEquals(32, config.weapons.size)
        assertEquals(expected, config.weapons.map { it.id }.toSet())

        val registry = WeaponRegistry(config)
        for (id in expected) {
            assertEquals(id, registry.create(id).definition.id)
        }
    }

    @Test
    fun returningBouncingAndChainMomentumMathAreAccurate() {
        val (nvx, _) = ProjectileMath.stepReturningVelocity(10f, 0f, 0f, 0f, 18f, 0f, 18f, 0.25f)
        assertTrue("Returning boomerang decelerates toward owner", nvx < 18f)

        val bounceVy = ProjectileMath.stepBounceY(-10f, 0.85f)
        assertEquals(8.5f, bounceVy, 0.001f)

        val base = ProjectileMath.calculateChainMomentum(0f, 0f, 16f, 0.08f)
        val fast = ProjectileMath.calculateChainMomentum(10f, 0f, 16f, 0.08f)
        assertTrue("Faster flail swing deals more damage", fast > base)
    }

    @Test
    fun allThirtyTwoWeaponsUsableVsDummyAndFourFightersRunAt60Fps() {
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val map = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps.first()
        val weaponsCfg = ConfigLoader.parseWeapons(loadAsset("config/weapons.json"))
        val registry = WeaponRegistry(weaponsCfg)

        val world = PhysicsWorld(balance.physics)
        val builtMap = MapBuilder.build(world.world, map, balance.ragdoll)
        val bus = com.stickclasharena.combat.CombatEventBus()
        val effects = com.stickclasharena.combat.CombatEffectManager()
        val hitStop = com.stickclasharena.combat.HitStopController()
        val shake = com.stickclasharena.combat.ScreenShakeController(1f)
        val explosions = com.stickclasharena.combat.ExplosionSystem(balance.combat, bus, hitStop, shake, effects)
        val projectiles = com.stickclasharena.combat.ProjectileManager(balance.physics, explosions, effects)
        val resolver = com.stickclasharena.combat.CombatResolver(balance.combat, bus, hitStop, shake)
        val hitboxes = mutableListOf<com.stickclasharena.combat.HitboxComponent>()

        val rig1 = RagdollBuilder.build(world.world, 1, Vector2(-1.2f, 0.5f), balance.ragdoll)
        val rig2 = RagdollBuilder.build(world.world, 2, Vector2(0.8f, 0.5f), balance.ragdoll)
        val attacker = com.stickclasharena.characters.FighterController(1, rig1, HurtboxComponent(1, rig1, 10000f), balance, registry.create("sword"))
        val dummy = com.stickclasharena.characters.FighterController(2, rig2, HurtboxComponent(2, rig2, 10000f), balance, registry.create("sword"))
        val ctx = WeaponContext(attacker, world.world, hitboxes, projectiles, explosions, effects) { listOf(attacker.hurtbox, dummy.hurtbox) }

        // Test every one of the 32 weapons vs dummy
        for (def in weaponsCfg.weapons) {
            attacker.weapon = registry.create(def.id)
            attacker.weapon.onAttack(ctx, com.stickclasharena.core.FighterInputState(attackPressed = true, attackHeld = true))
            attacker.weapon.onUpdate(ctx, 1f / 60f, com.stickclasharena.core.FighterInputState(attackHeld = true))
            projectiles.update(world.world, 1f / 60f, listOf(attacker, dummy), hitboxes)
            resolver.resolve(hitboxes, listOf(attacker.hurtbox, dummy.hurtbox), 1f / 60f)
            hitboxes.clear()
        }

        // 4 fighters simultaneous 60fps simulation (600 frames)
        val rig3 = RagdollBuilder.build(world.world, 3, Vector2(-3f, 0.5f), balance.ragdoll)
        val rig4 = RagdollBuilder.build(world.world, 4, Vector2(3f, 0.5f), balance.ragdoll)
        val f3 = com.stickclasharena.characters.FighterController(3, rig3, HurtboxComponent(3, rig3, 10000f), balance, registry.create("flail"))
        val f4 = com.stickclasharena.characters.FighterController(4, rig4, HurtboxComponent(4, rig4, 10000f), balance, registry.create("warp_gun"))
        val all = listOf(attacker, dummy, f3, f4)
        val allHb = all.map { it.hurtbox }

        var sumMs = 0.0
        val dt = 1f / 60f
        repeat(600) {
            val t0 = System.nanoTime()
            hitboxes.clear()
            world.step(dt) {
                all.forEach { f ->
                    val fCtx = WeaponContext(f, world.world, hitboxes, projectiles, explosions, effects) { allHb }
                    f.updateFixed(dt, true, fCtx)
                }
                projectiles.update(world.world, dt, all, hitboxes)
                resolver.resolve(hitboxes, allHb, dt)
            }
            sumMs += (System.nanoTime() - t0) / 1_000_000.0
        }
        val avgMs = sumMs / 600.0
        println("FOUR_FIGHTERS_32WPN_PERF: avg=${"%.3f".format(avgMs)}ms")
        assertTrue("4-fighter avg frame ${avgMs}ms should be < 5.0ms", avgMs < 5.0)

        builtMap.destroy(world.world)
        world.dispose()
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
