package com.stickclasharena.ui.design

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.ScreenUtils
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import com.stickclasharena.ui.MainMenuView
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MainMenuScreenshotTest {
    @Test
    fun renderMainMenuAndSaveScreenshot() {
        val docsDir = if (File("../android/assets").exists()) File("../docs") else File("docs")
        docsDir.mkdirs()
        val outFile = File(docsDir, "menu.png")

        var captured = false
        val w = 1280
        val h = 720

        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(w, h)
            setInitialVisible(false)
            setTitle("MainMenuSnapshot")
        }

        val app = object : ApplicationAdapter() {
            private lateinit var sr: ShapeRenderer
            private lateinit var camera: OrthographicCamera
            private lateinit var menu: MainMenuView
            private var frames = 0

            override fun create() {
                sr = ShapeRenderer()
                camera = OrthographicCamera().apply {
                    setToOrtho(false, w.toFloat(), h.toFloat())
                    update()
                }
                val save = SaveManager(InMemorySaveStorage()).apply {
                    addCoins(275)
                    recordSurvivalWave("sword", 5)
                    recordBossCleared(4)
                }
                menu = MainMenuView(
                    saveManager = save,
                    onSelectMode = {},
                    onOpenShop = {},
                    onOpenSettings = {},
                    onWatchRewardedCoins = {},
                    onOpenDesignGallery = {}
                )
                menu.resize(w, h, 0f, 0f, 0f, 0f)
                menu.onEnter(skipIntro = false)
            }

            override fun render() {
                menu.update(0.016f)
                ScreenUtils.clear(0.04f, 0.12f, 0.28f, 1f)
                Gdx.gl.glEnable(GL20.GL_BLEND)
                Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
                menu.render(sr, camera)
                frames++
                if (frames == 70) {
                    val pixmap = Pixmap.createFromFrameBuffer(0, 0, w, h)
                    val flipped = Pixmap(w, h, Pixmap.Format.RGBA8888)
                    for (y in 0 until h) {
                        for (x in 0 until w) {
                            flipped.drawPixel(x, y, pixmap.getPixel(x, h - 1 - y))
                        }
                    }
                    PixmapIO.writePNG(Gdx.files.absolute(outFile.absolutePath), flipped)
                    pixmap.dispose()
                    flipped.dispose()
                    captured = true
                    Gdx.app.exit()
                }
            }

            override fun dispose() {
                sr.dispose()
                menu.dispose()
            }
        }

        Lwjgl3Application(app, config)
        assertTrue("Menu screenshot should be saved to ${outFile.absolutePath}", captured && outFile.exists() && outFile.length() > 10_000)
    }

    @Test
    fun mainMenuLayoutAdaptsToSafeAreasWithoutOverlap() {
        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(640, 360)
            setInitialVisible(false)
            setTitle("MainMenuLayoutTest")
        }
        var verified = false
        val app = object : ApplicationAdapter() {
            override fun create() {
                val save = SaveManager(InMemorySaveStorage())
                val menu = MainMenuView(save, {}, {}, {}, {}, {})
                val cases = listOf(
                    Triple(800, 480, floatArrayOf(0f, 0f, 0f, 0f)),
                    Triple(2400, 1080, floatArrayOf(96f, 96f, 24f, 36f)),
                    Triple(2048, 1536, floatArrayOf(0f, 0f, 40f, 40f))
                )
                for ((w, h, insets) in cases) {
                    val (sL, sR, sT, sB) = insets
                    menu.resize(w, h, sL, sR, sT, sB)
                    val tiles = listOf(
                        menu.tileShop, menu.tileDailyGifts,
                        menu.tileBattleMode, menu.tileMapEditor, menu.tileMiniGame,
                        menu.tile1Player, menu.tile2Player, menu.tile3Player, menu.tile4Player,
                        menu.tileBossFight, menu.tileSurvival
                    )
                    tiles.forEach { t ->
                        assertTrue("Tile ${t.label} must not be locked/Coming soon", t.lockedText == null && t.enabled)
                        assertTrue("Tile ${t.label} inside safeL on ${w}x$h", t.bounds.x >= sL)
                        assertTrue("Tile ${t.label} inside safeR on ${w}x$h", t.bounds.x + t.bounds.width <= w - sR)
                        assertTrue("Tile ${t.label} inside safeB on ${w}x$h", t.bounds.y >= sB)
                        assertTrue("Tile ${t.label} below topBar on ${w}x$h", t.bounds.y + t.bounds.height < h - sT - (h - sT - sB) * 0.12f)
                    }
                    for (i in tiles.indices) {
                        for (j in i + 1 until tiles.size) {
                            assertTrue(
                                "Tiles ${tiles[i].label} and ${tiles[j].label} must not overlap on ${w}x$h",
                                !tiles[i].bounds.overlaps(tiles[j].bounds)
                            )
                        }
                    }
                }
                menu.onEnter(skipIntro = true)
                assertTrue("Daily Gifts red dot should be visible when claimable", menu.tileDailyGifts.badgeRedDot)
                val dgCx = menu.tileDailyGifts.bounds.x + menu.tileDailyGifts.bounds.width * 0.5f
                val dgCy = menu.tileDailyGifts.bounds.y + menu.tileDailyGifts.bounds.height * 0.5f
                menu.touchDown(dgCx, dgCy)
                menu.touchUp(dgCx, dgCy)
                assertTrue("Daily Gifts red dot should clear after claiming", !menu.tileDailyGifts.badgeRedDot)

                val mgCx = menu.tileMiniGame.bounds.x + menu.tileMiniGame.bounds.width * 0.5f
                val mgCy = menu.tileMiniGame.bounds.y + menu.tileMiniGame.bounds.height * 0.5f
                menu.touchDown(mgCx, mgCy)
                menu.touchUp(mgCx, mgCy)
                assertTrue("Mini-Game tile should open chooser", menu.miniGameChooserOpen)

                menu.dispose()
                verified = true
                Gdx.app.exit()
            }
        }
        Lwjgl3Application(app, config)
        assertTrue(verified)
    }
}
