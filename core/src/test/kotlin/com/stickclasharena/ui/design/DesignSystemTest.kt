package com.stickclasharena.ui.design

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.ScreenUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DesignSystemTest {
    @Test
    fun tokensAndMotionPrimitivesBehaveAccordingToSpec() {
        assertEquals(0f, DesignTokens.Motion.easeOutCubic(0f), 0.001f)
        assertEquals(1f, DesignTokens.Motion.easeOutCubic(1f), 0.001f)
        assertTrue(DesignTokens.Motion.easeOutCubic(0.5f) > 0.5f)

        val btn = GameButton(Rectangle(0f, 0f, 100f, 40f), "TEST", DesignTokens.Colors.tileBlue)
        btn.pressed = true
        btn.update(DesignTokens.Motion.pressSeconds)
        btn.pressed = false
        btn.update(DesignTokens.Motion.pressSeconds)

        val counter = CoinCounter(Rectangle(0f, 0f, 120f, 32f), 100)
        counter.targetCoins = 200
        counter.update(0.1f)
    }

    @Test
    fun renderDesignGalleryAndSaveScreenshot() {
        val docsDir = if (File("../android/assets").exists()) File("../docs") else File("docs")
        docsDir.mkdirs()
        val outFile = File(docsDir, "design_gallery.png")

        val assetPrefix = if (File("../android/assets").exists()) "../android/assets/" else "android/assets/"
        var captured = false

        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(1280, 720)
            setInitialVisible(false)
            setTitle("DesignGallerySnapshot")
        }

        val app = object : ApplicationAdapter() {
            private lateinit var sr: ShapeRenderer
            private lateinit var gallery: DesignGalleryScreen
            private var frames = 0

            override fun create() {
                sr = ShapeRenderer()
                gallery = DesignGalleryScreen(1f)
                gallery.resize(1280, 720)
            }

            override fun render() {
                gallery.update(0.016f)
                ScreenUtils.clear(0.04f, 0.08f, 0.16f, 1f)
                Gdx.gl.glEnable(GL20.GL_BLEND)
                Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
                gallery.render(sr)
                frames++
                if (frames == 3) {
                    val pixmap = Pixmap.createFromFrameBuffer(0, 0, 1280, 720)
                    // Flip vertically because OpenGL framebuffer origin is bottom-left
                    val flipped = Pixmap(1280, 720, Pixmap.Format.RGBA8888)
                    for (y in 0 until 720) {
                        for (x in 0 until 1280) {
                            flipped.drawPixel(x, y, pixmap.getPixel(x, 719 - y))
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
                gallery.dispose()
            }
        }

        Lwjgl3Application(app, config)

        assertTrue("Screenshot should be saved to ${outFile.absolutePath}", captured && outFile.exists() && outFile.length() > 10_000)
    }
}
