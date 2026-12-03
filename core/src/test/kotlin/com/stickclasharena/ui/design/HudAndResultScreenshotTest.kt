package com.stickclasharena.ui.design

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.badlogic.gdx.physics.box2d.World
import com.badlogic.gdx.utils.ScreenUtils
import com.stickclasharena.characters.FighterController
import com.stickclasharena.characters.StickmanRenderer
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.core.MatchPhase
import com.stickclasharena.core.MatchStateMachine
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.ui.MatchHudView
import com.stickclasharena.ui.TouchCluster
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HudAndResultScreenshotTest {
    private fun loadAssetText(relPath: String): String {
        val f = listOf(File("../android/assets/$relPath"), File("android/assets/$relPath"))
            .firstOrNull { it.exists() } ?: error("$relPath not found")
        return f.readText(Charsets.UTF_8)
    }

    @Test
    fun multiTouchAndLeftHandedControlsDoNotBlockEachOther() {
        val balance = ConfigLoader.parseBalance(loadAssetText("config/balance.json"))
        val cluster = TouchCluster(balance.controls, mirrored = true, Color.CYAN)
        cluster.layout(40f, 1240f, 20f, 1.0f, 1.5f)

        // Left-handed: joystick on right, action buttons on left
        assertTrue(cluster.joyCenter.x > 640f)
        assertTrue(cluster.attackCenter.x < 640f)

        // Simultaneous multi-touch across all 4 controls
        assertTrue(cluster.onTouchDown(cluster.joyCenter.x + 25f, cluster.joyCenter.y, 0))
        assertTrue(cluster.onTouchDown(cluster.attackCenter.x, cluster.attackCenter.y, 1))
        assertTrue(cluster.onTouchDown(cluster.jumpCenter.x, cluster.jumpCenter.y, 2))
        assertTrue(cluster.onTouchDown(cluster.dashCenter.x, cluster.dashCenter.y, 3))

        val polled = cluster.poll()
        assertTrue(polled.attackPressed)
        assertTrue(polled.jumpPressed)
        assertTrue(polled.dashPressed)
        assertTrue(polled.moveX > 0.1f)
    }

    @Test
    fun renderHudAndResultScreenshots() {
        Box2D.init()
        val docsDir = if (File("../android/assets").exists()) File("../docs") else File("docs")
        docsDir.mkdirs()
        val hudFile = File(docsDir, "hud.png")
        val resultFile = File(docsDir, "result.png")

        val balance = ConfigLoader.parseBalance(loadAssetText("config/balance.json"))
        val chars = ConfigLoader.parseCharacters(loadAssetText("config/characters.json")).characters
        val maps = ConfigLoader.parseMaps(loadAssetText("config/maps.json")).maps
        val weaponsCfg = ConfigLoader.parseWeapons(loadAssetText("config/weapons.json"))
        val wpnRegistry = WeaponRegistry(weaponsCfg)

        var hudCaptured = false
        var resultCaptured = false
        val w = 1280
        val h = 720

        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(w, h)
            setInitialVisible(false)
            setTitle("HudAndResultSnapshot")
        }

        val app = object : ApplicationAdapter() {
            private lateinit var sr: ShapeRenderer
            private lateinit var camera: OrthographicCamera
            private lateinit var world: World
            private lateinit var p1: FighterController
            private lateinit var p2: FighterController
            private lateinit var stickmanRenderer: StickmanRenderer
            private lateinit var cluster: TouchCluster
            private lateinit var hud: MatchHudView
            private lateinit var match: MatchStateMachine
            private var frames = 0

            override fun create() {
                sr = ShapeRenderer()
                camera = OrthographicCamera().apply {
                    setToOrtho(false, w.toFloat(), h.toFloat())
                    update()
                }
                world = World(Vector2(0f, -24f), true)
                val rig1 = RagdollBuilder.build(world, 1, Vector2(-3f, 2f), balance.ragdoll)
                val rig2 = RagdollBuilder.build(world, 2, Vector2(3f, 2f), balance.ragdoll)
                p1 = FighterController(1, rig1, HurtboxComponent(1, rig1, 100f), balance, wpnRegistry.create("sword")).apply {
                    hurtbox.hp = 82f
                    hurtbox.lagHp = 94f
                }
                p2 = FighterController(2, rig2, HurtboxComponent(2, rig2, 100f), balance, wpnRegistry.create("hammer")).apply {
                    hurtbox.hp = 68f
                    hurtbox.lagHp = 86f
                }
                stickmanRenderer = StickmanRenderer()
                cluster = TouchCluster(balance.controls, mirrored = false, Color(0.18f, 0.62f, 0.96f, 1f))
                cluster.layout(0f, w.toFloat(), 0f, 1.0f, 1.5f)
                hud = MatchHudView()
                hud.resize(w, h, 0f, 0f, 0f, 0f)
                match = MatchStateMachine(balance.combat).apply {
                    bo3.recordRoundWin(1)
                    update(5f, 0.82f, 0.68f) {}
                }
            }

            private fun drawArenaBackdrop() {
                sr.projectionMatrix = camera.combined
                sr.begin(ShapeRenderer.ShapeType.Filled)
                // Sky gradient
                sr.rect(0f, 0f, w.toFloat(), h.toFloat(), Color.valueOf("#9AC5F4"), Color.valueOf("#9AC5F4"), Color.valueOf("#5A9BE8"), Color.valueOf("#5A9BE8"))
                // Stylized platform
                sr.color = Color.valueOf("#D85B1C")
                sr.rect(w * 0.20f, h * 0.22f, w * 0.60f, h * 0.10f)
                sr.color = Color.WHITE
                sr.rect(w * 0.20f, h * 0.30f, w * 0.60f, h * 0.03f)
                // Water waves at bottom
                sr.color = Color.valueOf("#1D6FD8")
                sr.rect(0f, 0f, w.toFloat(), h * 0.08f)
                sr.end()

                sr.begin(ShapeRenderer.ShapeType.Filled)
                // Preview fighters
                stickmanRenderer.renderIdlePreview(sr, w * 0.48f, h * 0.44f, 44f, chars[0], 0.4f)
                stickmanRenderer.renderIdlePreview(sr, w * 0.38f, h * 0.56f, 44f, chars[1], 1.1f)
                sr.end()
            }

            private fun captureTo(file: File) {
                val pixmap = Pixmap.createFromFrameBuffer(0, 0, w, h)
                val flipped = Pixmap(w, h, Pixmap.Format.RGBA8888)
                for (y in 0 until h) {
                    for (x in 0 until w) {
                        flipped.drawPixel(x, y, pixmap.getPixel(x, h - 1 - y))
                    }
                }
                PixmapIO.writePNG(Gdx.files.absolute(file.absolutePath), flipped)
                pixmap.dispose()
                flipped.dispose()
            }

            override fun render() {
                ScreenUtils.clear(0.4f, 0.65f, 0.95f, 1f)
                Gdx.gl.glEnable(GL20.GL_BLEND)
                Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

                drawArenaBackdrop()

                sr.begin(ShapeRenderer.ShapeType.Filled)
                cluster.renderShapes(sr, p1)
                sr.end()

                hud.renderHud(
                    sr = sr,
                    camera = camera,
                    match = match,
                    p1Hurtbox = p1.hurtbox,
                    p2Hurtbox = p2.hurtbox,
                    p1BarX = w * 0.48f,
                    p1BarY = h * 0.57f,
                    p2BarX = w * 0.38f,
                    p2BarY = h * 0.69f,
                    level = 2,
                    coins = 27,
                    colorSafe = false
                )

                frames++
                if (frames == 10) {
                    captureTo(hudFile)
                    hudCaptured = true
                    match.onRoundKO(1)
                    match.update(5f, 0.82f, 0f) {}
                    hud.skipResultAnimation()
                } else if (frames == 15) {
                    hud.renderResultOverlay(
                        sr = sr,
                        camera = camera,
                        match = match,
                        twoPlayerMode = false,
                        coinsEarned = 2,
                        doubleCoinsClaimed = false,
                        prevMap = maps[0],
                        currMap = maps[1 % maps.size],
                        nextMap = maps[2 % maps.size]
                    )
                    captureTo(resultFile)
                    resultCaptured = true
                    Gdx.app.exit()
                }
            }

            override fun dispose() {
                sr.dispose()
                hud.dispose()
                world.dispose()
            }
        }

        Lwjgl3Application(app, config)
        assertTrue("hud.png should be saved", hudCaptured && hudFile.exists() && hudFile.length() > 10_000)
        assertTrue("result.png should be saved", resultCaptured && resultFile.exists() && resultFile.length() > 10_000)
    }
}
