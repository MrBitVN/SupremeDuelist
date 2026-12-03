package com.stickclasharena.ui.design

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import kotlin.math.max

/**
 * Hidden DesignGallery screen showcasing every design system component in all states.
 */
class DesignGalleryScreen(
    private val density: Float = 1f
) {
    private val camera = OrthographicCamera()
    private val batch = SpriteBatch()
    val assets = DesignAssets(density)

    private var elapsed = 0f

    private val levelBadge = LevelBadge(Rectangle(), level = 9, xpRatio = 0.65f)
    private val coinCounter = CoinCounter(Rectangle(), initialCoins = 1250).apply { targetCoins = 1480 }
    private val pillDropdown = PillDropdown(Rectangle(), "Player", DesignTokens.Colors.tileBlue)

    private val btnNormal = GameButton(Rectangle(), "GO!", DesignTokens.Colors.tileYellow)
    private val btnPressed = GameButton(Rectangle(), "PRESSED", DesignTokens.Colors.tileBlue).apply { pressed = true }
    private val btnGreen = GameButton(Rectangle(), "START", DesignTokens.Colors.tileGreen)

    private val tileNew = MenuTile(Rectangle(), "1 Player", DesignTokens.Colors.tileBlue, "icon_sword", badgeNew = true)
    private val tileHex = MenuTile(Rectangle(), "Survival", DesignTokens.Colors.tileSlate, "icon_skull", hexBadgeNumber = 5)
    private val tileLocked = MenuTile(Rectangle(), "WiFi", DesignTokens.Colors.tileRed, "icon_swords", lockedText = "Lv 9 Lock")
    private val tileOrange = MenuTile(Rectangle(), "Map Editor", DesignTokens.Colors.tileOrange, "icon_map")

    private val diamond1 = IconDiamondButton(0f, 0f, 44f, "icon_sword", "Weapon")
    private val diamond2 = IconDiamondButton(0f, 0f, 44f, "icon_settings", "Settings")

    private val cardOwned = ItemCard(Rectangle(), "Sword", "icon_sword", unlocked = true)
    private val cardLocked = ItemCard(Rectangle(), "Anchor", "icon_swords", unlocked = false)

    private val slidePanel = SlidePanel(Rectangle())
    private val popup = Popup(Rectangle(), "POPUP MODAL")
    val backButton = GameButton(Rectangle(), "BACK", DesignTokens.Colors.tileRed)

    fun resize(width: Int, height: Int) {
        val w = width.toFloat()
        val h = height.toFloat()
        camera.setToOrtho(false, w, h)
        camera.update()
        val d = max(1f, density)

        val topH = 58f * d
        levelBadge.bounds.set(20f * d, h - topH + 10f * d, 190f * d, 38f * d)
        coinCounter.bounds.set(w - 175f * d, h - topH + 12f * d, 155f * d, 34f * d)
        backButton.bounds.set(20f * d, 16f * d, 100f * d, 40f * d)

        // Row 1: GameButtons + PillDropdown
        btnNormal.bounds.set(24f * d, h - 140f * d, 130f * d, 48f * d)
        btnPressed.bounds.set(170f * d, h - 140f * d, 130f * d, 48f * d)
        btnGreen.bounds.set(316f * d, h - 140f * d, 130f * d, 48f * d)
        pillDropdown.bounds.set(470f * d, h - 134f * d, 140f * d, 36f * d)

        // Row 2: MenuTiles (New, Hex, Locked, Orange)
        tileNew.bounds.set(24f * d, h - 250f * d, 130f * d, 68f * d)
        tileHex.bounds.set(170f * d, h - 250f * d, 130f * d, 68f * d)
        tileLocked.bounds.set(316f * d, h - 250f * d, 130f * d, 68f * d)
        tileOrange.bounds.set(462f * d, h - 250f * d, 130f * d, 68f * d)

        // Row 3: Diamonds + ItemCards
        diamond1.let { }
        // Positioned via helper below
        cardOwned.bounds.set(24f * d, 84f * d, 110f * d, 125f * d)
        cardLocked.bounds.set(150f * d, 84f * d, 110f * d, 125f * d)

        // Right side: SlidePanel + Popup
        slidePanel.targetBounds.set(w - 300f * d, h - 265f * d, 276f * d, 190f * d)
        popup.bounds.set(w - 300f * d, 24f * d, 276f * d, 175f * d)
    }

    fun update(dt: Float) {
        elapsed += dt
        btnNormal.update(dt)
        btnPressed.update(dt)
        btnGreen.update(dt)
        tileNew.update(dt)
        tileHex.update(dt)
        tileLocked.update(dt)
        tileOrange.update(dt)
        coinCounter.update(dt)
        slidePanel.update(dt)
    }

    fun render(sr: ShapeRenderer) {
        val w = camera.viewportWidth
        val h = camera.viewportHeight
        val d = max(1f, density)
        val topH = 58f * d

        sr.projectionMatrix = camera.combined
        BackgroundRenderer.drawGradientAndTopBar(sr, w, h, topH)

        sr.begin(ShapeRenderer.ShapeType.Filled)
        levelBadge.renderShape(sr, d)
        coinCounter.renderShape(sr)
        btnNormal.renderShape(sr, d)
        btnPressed.renderShape(sr, d)
        btnGreen.renderShape(sr, d)
        pillDropdown.renderShape(sr, d)

        tileNew.renderTileShape(sr, d, elapsed)
        tileHex.renderTileShape(sr, d, elapsed)
        tileLocked.renderTileShape(sr, d, elapsed)
        tileOrange.renderTileShape(sr, d, elapsed)

        val d1 = IconDiamondButton(330f * d, 155f * d, 42f, "icon_sword", "Weapon")
        val d2 = IconDiamondButton(430f * d, 155f * d, 42f, "icon_settings", "Settings")
        d1.renderShape(sr, d)
        d2.renderShape(sr, d)

        cardOwned.renderShape(sr, d)
        cardLocked.renderShape(sr, d)

        slidePanel.renderShape(sr, d)
        popup.renderShape(sr, d)
        backButton.renderShape(sr, d)
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        BigOutlinedText.drawCentered(batch, assets.fonts.title, "DESIGN GALLERY", 0f, h - topH, w, topH)
        levelBadge.renderOverlay(batch, assets, d)
        coinCounter.renderOverlay(batch, assets, d)
        btnNormal.renderLabel(batch, assets.fonts.title, d)
        btnPressed.renderLabel(batch, assets.fonts.body, d)
        btnGreen.renderLabel(batch, assets.fonts.title, d)
        pillDropdown.renderLabel(batch, assets.fonts.body, d)

        tileNew.renderTileOverlay(batch, assets, d, elapsed)
        tileHex.renderTileOverlay(batch, assets, d, elapsed)
        tileLocked.renderTileOverlay(batch, assets, d, elapsed)
        tileOrange.renderTileOverlay(batch, assets, d, elapsed)

        d1.renderOverlay(batch, assets, d)
        d2.renderOverlay(batch, assets, d)

        cardOwned.renderOverlay(batch, assets, d)
        cardLocked.renderOverlay(batch, assets, d)

        BigOutlinedText.drawCentered(
            batch, assets.fonts.body, "SLIDE PANEL (220ms)",
            slidePanel.currentX(), slidePanel.targetBounds.y,
            slidePanel.targetBounds.width, slidePanel.targetBounds.height
        )
        popup.renderOverlay(batch, assets, d)
        BigOutlinedText.drawCentered(
            batch, assets.fonts.small, "BigOutlinedText",
            popup.bounds.x, popup.bounds.y + 30f * d, popup.bounds.width, 40f * d
        )
        backButton.renderLabel(batch, assets.fonts.body, d)
        batch.end()
    }

    fun dispose() {
        batch.dispose()
        assets.dispose()
    }
}
