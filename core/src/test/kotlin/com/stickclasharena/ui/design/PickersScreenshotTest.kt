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
import com.stickclasharena.core.GameModeType
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import com.stickclasharena.ui.MatchSetupView
import com.stickclasharena.ui.PickerKind
import com.stickclasharena.ui.PickerPanelView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PickersScreenshotTest {
    private fun loadAssetText(relPath: String): String {
        val f = listOf(File("../android/assets/$relPath"), File("android/assets/$relPath"))
            .firstOrNull { it.exists() } ?: error("$relPath not found")
        return f.readText(Charsets.UTF_8)
    }

    @Test
    fun cosmeticsAndWeaponsUnlockFlowsWorkFromJson() {
        val weapons = ConfigLoader.parseWeapons(loadAssetText("config/weapons.json")).weapons
        val cosmetics = ConfigLoader.parseCosmetics(loadAssetText("config/cosmetics.json"))
        assertTrue(weapons.any { it.unlockCost > 0 })
        assertTrue(cosmetics.colors.any { it.unlockCost > 0 })
        assertTrue(cosmetics.heads.any { it.unlockCost > 0 })

        val save = SaveManager(InMemorySaveStorage())
        val lockedWpn = weapons.first { it.unlockCost > 0 }
        assertFalse(save.isWeaponUnlocked(lockedWpn.id, lockedWpn.unlockCost))
        assertFalse(save.unlockWeaponWithCoins(lockedWpn.id, lockedWpn.unlockCost))
        save.addCoins(lockedWpn.unlockCost)
        assertTrue(save.unlockWeaponWithCoins(lockedWpn.id, lockedWpn.unlockCost))
        assertTrue(save.isWeaponUnlocked(lockedWpn.id, lockedWpn.unlockCost))
        assertEquals(0, save.getCoins())

        val lockedHead = cosmetics.heads.first { it.unlockCost > 0 }
        assertFalse(save.isCosmeticUnlocked(lockedHead.id, lockedHead.unlockCost))
        save.unlockCosmeticByAd(lockedHead.id)
        assertTrue(save.isCosmeticUnlocked(lockedHead.id, lockedHead.unlockCost))
    }

    @Test
    fun renderWeaponPickerAndSaveScreenshot() {
        val docsDir = if (File("../android/assets").exists()) File("../docs") else File("docs")
        docsDir.mkdirs()
        val outFile = File(docsDir, "pickers.png")

        val chars = ConfigLoader.parseCharacters(loadAssetText("config/characters.json")).characters
        val maps = ConfigLoader.parseMaps(loadAssetText("config/maps.json")).maps
        val weapons = ConfigLoader.parseWeapons(loadAssetText("config/weapons.json")).weapons
        val cosmetics = ConfigLoader.parseCosmetics(loadAssetText("config/cosmetics.json"))

        var captured = false
        val w = 1280
        val h = 720

        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(w, h)
            setInitialVisible(false)
            setTitle("PickersSnapshot")
        }

        val app = object : ApplicationAdapter() {
            private lateinit var sr: ShapeRenderer
            private lateinit var camera: OrthographicCamera
            private lateinit var setup: MatchSetupView
            private lateinit var picker: PickerPanelView
            private var frames = 0

            override fun create() {
                sr = ShapeRenderer()
                camera = OrthographicCamera().apply {
                    setToOrtho(false, w.toFloat(), h.toFloat())
                    update()
                }
                val save = SaveManager(InMemorySaveStorage()).apply {
                    addCoins(185)
                }
                setup = MatchSetupView(
                    saveManager = save,
                    onBackHome = {}, onOpenSettings = {}, onStartMatch = {},
                    onCycleP1Char = {}, onCycleP2Char = {},
                    onCycleP1Weapon = {}, onCycleP2Weapon = {},
                    onCycleMap = {}, onCycleDifficulty = {}, onToggleHandedness = {}
                )
                picker = PickerPanelView(
                    saveManager = save,
                    weapons = weapons,
                    cosmetics = cosmetics,
                    onEquipWeapon = { _, _ -> },
                    onEquipColor = { _, _, _ -> },
                    onEquipHead = { _, _ -> },
                    onWatchUnlockAd = { it() }
                )
                setup.resize(w, h, 0f, 0f, 0f, 0f)
                picker.resize(w, h, 0f, 0f, 0f, 0f)
                setup.onEnter()
                picker.open(PickerKind.WEAPON, playerIdx = 0, currentEquippedId = "sword", skipSlide = true)
            }

            override fun render() {
                setup.update(0.016f)
                picker.update(0.016f)
                ScreenUtils.clear(0.04f, 0.12f, 0.28f, 1f)
                Gdx.gl.glEnable(GL20.GL_BLEND)
                Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
                setup.render(
                    sr = sr,
                    camera = camera,
                    mode = GameModeType.ONE_VS_AI,
                    p1Char = chars[0],
                    p2Char = chars[1],
                    p1WpnName = "Sword",
                    p2WpnName = "Hammer",
                    map = maps[0],
                    difficulty = AiDifficulty.EASY
                )
                picker.render(sr, camera)
                frames++
                if (frames == 40) {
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
                setup.dispose()
                picker.dispose()
            }
        }

        Lwjgl3Application(app, config)
        assertTrue("Pickers screenshot should be saved to ${outFile.absolutePath}", captured && outFile.exists() && outFile.length() > 10_000)
    }
}
