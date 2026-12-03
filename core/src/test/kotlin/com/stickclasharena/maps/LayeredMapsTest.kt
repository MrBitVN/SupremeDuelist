package com.stickclasharena.maps

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.physics.box2d.Box2D
import com.badlogic.gdx.physics.box2d.World
import com.badlogic.gdx.math.Vector2
import com.stickclasharena.data.ConfigLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LayeredMapsTest {
    private val fiveMapIds = listOf(
        "dojo",
        "harbor",
        "lava_bridge",
        "neon_lab",
        "ice_cavern"
    )

    private fun assetsRoot(): File =
        if (File("../android/assets").exists()) File("../android/assets") else File("android/assets")

    @Test
    fun allFiveMapsHaveLayeredPngsAndParallaxConfig() {
        val root = assetsRoot()
        val mgr = MapAssetManager()
        val moods = mutableSetOf<String>()
        for (id in fiveMapIds) {
            val dir = File(root, "maps/$id")
            assertTrue("$id folder exists", dir.exists())
            listOf("far.png", "mid.png", "near.png", "platform.png", "layers.json").forEach { f ->
                assertTrue("$id/$f exists", File(dir, f).exists())
            }
            val cfg = mgr.parseLayersJson(id, File(dir, "layers.json").readText(Charsets.UTF_8))
            assertEquals(3, cfg.layerSpecs.size)
            assertTrue("far < mid parallax", cfg.layerSpecs[0].parallax < cfg.layerSpecs[1].parallax)
            assertTrue("mid < near parallax", cfg.layerSpecs[1].parallax < cfg.layerSpecs[2].parallax)
            moods.add(cfg.mood)
        }
        assertEquals(5, moods.size)
    }

    @Test
    fun lazyLoadingKeepsTextureMemoryUnderFourMbBudget() {
        Box2D.init()
        val mapsCfg = ConfigLoader.parseMaps(File(assetsRoot(), "config/maps.json").readText(Charsets.UTF_8))
        val balance = ConfigLoader.parseBalance(File(assetsRoot(), "config/balance.json").readText(Charsets.UTF_8))

        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(640, 360)
            setInitialVisible(false)
            setTitle("LayeredMapsTest")
        }

        var verified = false
        val app = object : ApplicationAdapter() {
            override fun create() {
                val sr = ShapeRenderer()
                val batch = SpriteBatch()
                val cam = OrthographicCamera(16f, 9f)
                val mgr = MapAssetManager()
                val world = World(Vector2(0f, -24f), true)

                for (id in fiveMapIds) {
                    val mapDef = mapsCfg.maps.first { it.id == id }
                    mgr.ensureLoaded(mapDef)
                    val mem = mgr.estimatedTextureMemoryBytes
                    assertTrue("Map $id texture memory $mem must be > 0", mem > 0L)
                    assertTrue("Map $id texture memory $mem must be < 4MB", mem < 4L * 1024L * 1024L)

                    val built = MapBuilder.build(world, mapDef, balance.ragdoll)
                    Gdx.gl.glEnable(GL20.GL_BLEND)
                    MapRenderer.renderBackground(sr, batch, mgr, cam, mapDef, 0.5f)
                    sr.projectionMatrix = cam.combined
                    sr.begin(ShapeRenderer.ShapeType.Filled)
                    MapRenderer.renderMapEntities(sr, batch, mgr, built)
                    sr.end()
                    built.destroy(world)
                }

                mgr.dispose()
                assertEquals(0L, mgr.estimatedTextureMemoryBytes)
                world.dispose()
                batch.dispose()
                sr.dispose()
                verified = true
                Gdx.app.exit()
            }
        }
        Lwjgl3Application(app, config)
        assertTrue(verified)
    }
}
