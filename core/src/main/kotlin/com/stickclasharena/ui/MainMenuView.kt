package com.stickclasharena.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.stickclasharena.core.GameModeType
import com.stickclasharena.data.SaveManager
import com.stickclasharena.ui.design.BackgroundRenderer
import com.stickclasharena.ui.design.BigOutlinedText
import com.stickclasharena.ui.design.CoinCounter
import com.stickclasharena.ui.design.DesignAssets
import com.stickclasharena.ui.design.DesignTokens
import com.stickclasharena.ui.design.LevelBadge
import com.stickclasharena.ui.design.MenuTile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Landscape Main Menu built exclusively with DesignTokens and MenuTile components
 * using safe-area-relative percentages (zero hardcoded pixel layout).
 */
class MainMenuView(
    private val saveManager: SaveManager,
    private val onSelectMode: (GameModeType) -> Unit,
    private val onOpenShop: () -> Unit,
    private val onOpenSettings: () -> Unit,
    private val onWatchRewardedCoins: () -> Unit,
    private val onOpenDesignGallery: () -> Unit,
    private val onOpenMapEditor: () -> Unit = {},
    private val onOpenBattleMode: () -> Unit = { onSelectMode(GameModeType.ONE_VS_AI) },
    private val onOpenBossFight: () -> Unit = { onSelectMode(GameModeType.ONE_VS_AI) }
) {
    private val batch = SpriteBatch()
    private var assets: DesignAssets? = null
    private var relScale = 1f

    private var width = 1280f
    private var height = 720f
    private var safeL = 0f
    private var safeR = 0f
    private var safeT = 0f
    private var safeB = 0f
    private var usableW = 1280f
    private var usableH = 720f
    private var topBarH = 86f

    private var elapsed = 0f
    private var entryElapsed = 0f
    private var secretTapCount = 0
    private var noticeText: String? = null
    private var noticeTimer = 0f
    var miniGameChooserOpen = false
        private set

    // Top bar elements
    private val menuListBounds = Rectangle()
    private val levelBadge = LevelBadge(Rectangle(), level = 1, xpRatio = 0.25f)
    private val logoBounds = Rectangle()
    private val globeBounds = Rectangle()
    private val rewardVideoBounds = Rectangle()
    private val coinCounter = CoinCounter(Rectangle(), initialCoins = 0)

    // Left column tiles
    val tileShop = MenuTile(Rectangle(), "Shop", DesignTokens.Colors.tileSlate, "icon_shop")
    val tileDailyGifts = MenuTile(Rectangle(), "Daily Gifts", DesignTokens.Colors.tileYellow, "icon_gift", badgeRedDot = true)
    val tileBattleMode = MenuTile(Rectangle(), "Battle Mode", DesignTokens.Colors.tileSlate, "icon_glove")
    val tileMapEditor = MenuTile(Rectangle(), "Map Editor", DesignTokens.Colors.tileOrange, "icon_map")
    val tileMiniGame = MenuTile(Rectangle(), "Mini-Game", DesignTokens.Colors.tileSlate, "icon_soccer")

    // Right column & bottom-right tiles
    val tile1Player = MenuTile(Rectangle(), "1 Player", DesignTokens.Colors.tileBlue, "icon_sword", badgeNew = true)
    val tile2Player = MenuTile(Rectangle(), "2 Player", DesignTokens.Colors.tileGreen, "icon_swords")
    val tile3Player = MenuTile(Rectangle(), "3 Player", DesignTokens.Colors.tileYellow, "icon_swords")
    val tile4Player = MenuTile(Rectangle(), "4 Player", DesignTokens.Colors.tileRed, "icon_swords")
    val tileBossFight = MenuTile(Rectangle(), "Boss Fight", Color.valueOf("#7D2018"), "icon_skull", hexBadgeNumber = 0)
    val tileSurvival = MenuTile(Rectangle(), "Survival", Color.valueOf("#19202B"), "icon_skull", hexBadgeNumber = 0)

    // Mini-Game chooser popup
    private val miniGamePanelBounds = Rectangle()
    private val miniGameCloseBounds = Rectangle()
    val miniGameFootballTile = MenuTile(Rectangle(), "Football", DesignTokens.Colors.tileGreen, "icon_soccer")
    val miniGameBasketballTile = MenuTile(Rectangle(), "Basketball", DesignTokens.Colors.tileOrange, "icon_soccer")

    private val leftSlideTiles = listOf(tileShop, tileDailyGifts, tileBattleMode, tileMapEditor, tileMiniGame)
    private val rightSlideTiles = listOf(tile1Player, tile2Player, tile3Player, tile4Player, tileSurvival, tileBossFight)
    val allTiles = leftSlideTiles + rightSlideTiles

    fun onEnter(skipIntro: Boolean = false) {
        entryElapsed = if (skipIntro) 2f else 0f
        secretTapCount = 0
        miniGameChooserOpen = false
        syncFromSave()
    }

    fun syncFromSave() {
        levelBadge.level = saveManager.getPlayerLevel()
        levelBadge.xpRatio = ((saveManager.getCoins() % 100) / 100f).coerceIn(0.15f, 0.95f)
        coinCounter.targetCoins = saveManager.getCoins()
        tileDailyGifts.badgeRedDot = saveManager.canClaimDailyGift()
        tileBossFight.hexBadgeNumber = saveManager.getBossesCleared()
        tileSurvival.hexBadgeNumber = saveManager.getBestWave("sword")
    }

    fun resize(w: Int, h: Int, safeL: Float, safeR: Float, safeT: Float, safeB: Float) {
        width = w.toFloat()
        height = h.toFloat()
        this.safeL = safeL
        this.safeR = safeR
        this.safeT = safeT
        this.safeB = safeB

        usableW = (width - safeL - safeR).coerceAtLeast(320f)
        usableH = (height - safeT - safeB).coerceAtLeast(200f)
        topBarH = usableH * 0.12f

        val newScale = min(usableW / 960f, usableH / 540f).coerceIn(0.65f, 2.4f)
        if (assets == null || kotlin.math.abs(newScale - relScale) > 0.08f) {
            relScale = newScale
            assets?.dispose()
            assets = DesignAssets(relScale)
        }

        val topY = safeB + usableH - topBarH
        // Top bar left: menu icon + LevelBadge
        val menuSz = topBarH * 0.62f
        menuListBounds.set(
            safeL + usableW * 0.022f,
            topY + (topBarH - menuSz) * 0.5f,
            menuSz,
            menuSz
        )
        levelBadge.bounds.set(
            safeL + usableW * 0.082f,
            topY + topBarH * 0.18f,
            usableW * 0.165f,
            topBarH * 0.64f
        )

        // Top bar center: original wordmark frame
        val logoW = usableW * 0.24f
        val logoH = topBarH * 0.78f
        logoBounds.set(
            safeL + usableW * 0.5f - logoW * 0.5f,
            topY + (topBarH - logoH) * 0.5f,
            logoW,
            logoH
        )

        // Top bar right: Globe + Rewarded "+50" + CoinCounter
        val coinW = usableW * 0.125f
        val coinH = topBarH * 0.56f
        coinCounter.bounds.set(
            safeL + usableW * 0.975f - coinW,
            topY + (topBarH - coinH) * 0.5f,
            coinW,
            coinH
        )
        val rewW = usableW * 0.072f
        val rewH = topBarH * 0.72f
        rewardVideoBounds.set(
            coinCounter.bounds.x - usableW * 0.020f - rewW,
            topY + (topBarH - rewH) * 0.5f,
            rewW,
            rewH
        )
        val globeSz = topBarH * 0.62f
        globeBounds.set(
            rewardVideoBounds.x - usableW * 0.020f - globeSz,
            topY + (topBarH - globeSz) * 0.5f,
            globeSz,
            globeSz
        )

        // Left column tiles
        val leftX = safeL + usableW * 0.042f
        val leftTileW = usableW * 0.122f
        val leftTileH = usableH * 0.140f
        tileShop.bounds.set(leftX, safeB + usableH * 0.545f, leftTileW, leftTileH)
        tileDailyGifts.bounds.set(leftX, safeB + usableH * 0.285f, leftTileW, leftTileH)

        // Bottom-left row: 3 action tiles (Battle Mode, Map Editor, Mini-Game)
        val smallW = usableW * 0.112f
        val smallH = usableH * 0.122f
        val smallGap = usableW * 0.014f
        val smallY = safeB + usableH * 0.055f
        tileBattleMode.bounds.set(leftX, smallY, smallW, smallH)
        tileMapEditor.bounds.set(leftX + smallW + smallGap, smallY, smallW, smallH)
        tileMiniGame.bounds.set(leftX + (smallW + smallGap) * 2f, smallY, smallW, smallH)

        // Right stacked column: 1 Player, 2 Player, 3 Player, 4 Player
        val rightTileW = usableW * 0.122f
        val rightTileH = usableH * 0.132f
        val rightX = safeL + usableW * 0.962f - rightTileW
        val stackStep = usableH * 0.190f
        val bottomY = safeB + usableH * 0.055f
        tile4Player.bounds.set(rightX, bottomY, rightTileW, rightTileH)
        tile3Player.bounds.set(rightX, bottomY + stackStep, rightTileW, rightTileH)
        tile2Player.bounds.set(rightX, bottomY + stackStep * 2f, rightTileW, rightTileH)
        tile1Player.bounds.set(rightX, bottomY + stackStep * 3f, rightTileW, rightTileH)

        // Bottom-right row to the left of 4 Player: Boss Fight & Survival (both with hex badges)
        val brGap = usableW * 0.015f
        val brW = usableW * 0.114f
        val brH = usableH * 0.132f
        tileSurvival.bounds.set(rightX - brGap - brW, bottomY, brW, brH)
        tileBossFight.bounds.set(tileSurvival.bounds.x - brGap - brW, bottomY, brW, brH)

        // Mini-Game Chooser modal bounds
        val panelW = usableW * 0.44f
        val panelH = usableH * 0.42f
        val panelX = safeL + (usableW - panelW) * 0.5f
        val panelY = safeB + (usableH - panelH) * 0.5f
        miniGamePanelBounds.set(panelX, panelY, panelW, panelH)
        val closeSz = panelH * 0.16f
        miniGameCloseBounds.set(panelX + panelW - closeSz - 12f * relScale, panelY + panelH - closeSz - 10f * relScale, closeSz, closeSz)
        val optW = panelW * 0.40f
        val optH = panelH * 0.48f
        val optY = panelY + panelH * 0.16f
        miniGameFootballTile.bounds.set(panelX + panelW * 0.07f, optY, optW, optH)
        miniGameBasketballTile.bounds.set(panelX + panelW * 0.53f, optY, optW, optH)
    }

    fun update(dt: Float) {
        elapsed += dt
        entryElapsed += dt
        if (noticeTimer > 0f) {
            noticeTimer = (noticeTimer - dt).coerceAtLeast(0f)
            if (noticeTimer == 0f) noticeText = null
        }
        syncFromSave()
        coinCounter.update(dt)
        allTiles.forEach { it.update(dt) }
        if (miniGameChooserOpen) {
            miniGameFootballTile.update(dt)
            miniGameBasketballTile.update(dt)
        }
    }

    private fun slideOffsetFor(tile: MenuTile): Float {
        val leftIdx = leftSlideTiles.indexOf(tile)
        val idx = if (leftIdx >= 0) leftIdx else rightSlideTiles.indexOf(tile)
        val delay = idx * 0.06f // 60ms stagger
        val t = ((entryElapsed - delay) / DesignTokens.Motion.transitionSeconds).coerceIn(0f, 1f)
        val eased = DesignTokens.Motion.easeOutCubic(t)
        val dir = if (leftIdx >= 0) -1f else 1f
        return (1f - eased) * dir * usableW * 0.28f
    }

    fun touchDown(x: Float, y: Float): Boolean {
        if (miniGameChooserOpen) {
            miniGameFootballTile.pressed = miniGameFootballTile.bounds.contains(x, y)
            miniGameBasketballTile.pressed = miniGameBasketballTile.bounds.contains(x, y)
            return true
        }
        allTiles.forEach { tile ->
            if (tile.enabled && tile.bounds.contains(x, y)) {
                tile.pressed = true
            }
        }
        return true
    }

    fun touchUp(x: Float, y: Float): Boolean {
        if (miniGameChooserOpen) {
            val footPressed = miniGameFootballTile.pressed
            val baskPressed = miniGameBasketballTile.pressed
            miniGameFootballTile.pressed = false
            miniGameBasketballTile.pressed = false
            if (footPressed && miniGameFootballTile.bounds.contains(x, y)) {
                miniGameChooserOpen = false
                onSelectMode(GameModeType.FOOTBALL)
                return true
            }
            if (baskPressed && miniGameBasketballTile.bounds.contains(x, y)) {
                miniGameChooserOpen = false
                onSelectMode(GameModeType.BASKETBALL)
                return true
            }
            if (miniGameCloseBounds.contains(x, y) || !miniGamePanelBounds.contains(x, y)) {
                miniGameChooserOpen = false
            }
            return true
        }

        var handled = false
        allTiles.forEach { tile ->
            val wasPressed = tile.pressed
            tile.pressed = false
            if (wasPressed && tile.enabled && tile.bounds.contains(x, y) && !handled) {
                handled = true
                when (tile) {
                    tile1Player -> onSelectMode(GameModeType.ONE_VS_AI)
                    tile2Player -> onSelectMode(GameModeType.TWO_PLAYER_LOCAL)
                    tile3Player -> onSelectMode(GameModeType.THREE_PLAYER_LOCAL)
                    tile4Player -> onSelectMode(GameModeType.FOUR_PLAYER_LOCAL)
                    tileSurvival -> onSelectMode(GameModeType.SURVIVAL)
                    tileBossFight -> onOpenBossFight()
                    tileBattleMode -> onOpenBattleMode()
                    tileMapEditor -> onOpenMapEditor()
                    tileMiniGame -> miniGameChooserOpen = true
                    tileShop -> onOpenShop()
                    tileDailyGifts -> {
                        if (saveManager.claimDailyGift(100)) {
                            tileDailyGifts.badgeRedDot = false
                            coinCounter.targetCoins = saveManager.getCoins()
                            noticeText = "Daily Gift Claimed: +100 Coins!"
                        } else {
                            noticeText = "Daily Gift already claimed!"
                        }
                        noticeTimer = 2.5f
                    }
                }
            }
        }
        if (handled) return true

        if (menuListBounds.contains(x, y)) {
            onOpenSettings()
            return true
        }
        if (rewardVideoBounds.contains(x, y)) {
            onWatchRewardedCoins()
            return true
        }
        if (globeBounds.contains(x, y)) {
            noticeText = "Language: English"
            noticeTimer = 2.0f
            return true
        }
        if (logoBounds.contains(x, y)) {
            secretTapCount++
            if (secretTapCount >= 5) {
                secretTapCount = 0
                onOpenDesignGallery()
            }
            return true
        }
        return false
    }

    fun render(sr: ShapeRenderer, camera: OrthographicCamera) {
        val currentAssets = assets ?: DesignAssets(relScale).also { assets = it }

        sr.projectionMatrix = camera.combined
        BackgroundRenderer.drawGradientAndTopBar(sr, width, height, topBarH + safeT)

        sr.begin(ShapeRenderer.ShapeType.Filled)
        drawStickmanSilhouettes(sr)
        drawTopBarShapes(sr)
        allTiles.forEach { tile ->
            tile.renderTileShape(sr, relScale, elapsed, slideOffsetFor(tile))
        }
        if (miniGameChooserOpen) {
            sr.color = Color(0f, 0f, 0f, 0.58f)
            sr.rect(0f, 0f, width, height)
            sr.color = DesignTokens.Colors.navyOutline
            UiPrimitives.drawRoundedRect(
                sr,
                miniGamePanelBounds.x - 4f * relScale,
                miniGamePanelBounds.y - 4f * relScale,
                miniGamePanelBounds.width + 8f * relScale,
                miniGamePanelBounds.height + 8f * relScale,
                16f * relScale
            )
            sr.color = DesignTokens.Colors.topBar
            UiPrimitives.drawRoundedRect(
                sr,
                miniGamePanelBounds.x,
                miniGamePanelBounds.y,
                miniGamePanelBounds.width,
                miniGamePanelBounds.height,
                14f * relScale
            )
            miniGameFootballTile.renderTileShape(sr, relScale, elapsed)
            miniGameBasketballTile.renderTileShape(sr, relScale, elapsed)
        }
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        drawTopBarOverlay(currentAssets)
        allTiles.forEach { tile ->
            tile.renderTileOverlay(batch, currentAssets, relScale, elapsed, slideOffsetFor(tile))
        }
        if (miniGameChooserOpen) {
            BigOutlinedText.drawCentered(
                batch,
                currentAssets.fonts.title,
                "MINI-GAME",
                miniGamePanelBounds.x,
                miniGamePanelBounds.y + miniGamePanelBounds.height * 0.72f,
                miniGamePanelBounds.width,
                miniGamePanelBounds.height * 0.22f
            )
            currentAssets.icon("icon_close")?.let { closeIcon ->
                batch.draw(
                    closeIcon,
                    miniGameCloseBounds.x,
                    miniGameCloseBounds.y,
                    miniGameCloseBounds.width,
                    miniGameCloseBounds.height
                )
            }
            miniGameFootballTile.renderTileOverlay(batch, currentAssets, relScale, elapsed)
            miniGameBasketballTile.renderTileOverlay(batch, currentAssets, relScale, elapsed)
        }
        noticeText?.let { msg ->
            BigOutlinedText.drawCentered(
                batch,
                currentAssets.fonts.body,
                msg,
                safeL + usableW * 0.25f,
                safeB + usableH * 0.22f,
                usableW * 0.50f,
                usableH * 0.08f
            )
        }
        batch.end()
    }

    private fun drawStickmanSilhouettes(sr: ShapeRenderer) {
        val leftCx = safeL + usableW * 0.30f
        val rightCx = safeL + usableW * 0.70f
        val baseY = safeB + usableH * 0.31f
        val figScale = usableH * 0.0038f

        drawSilhouette(sr, leftCx, baseY, figScale, facingRight = true, phase = 0f)
        drawSilhouette(sr, rightCx, baseY, figScale, facingRight = false, phase = 1.6f)
    }

    private fun drawSilhouette(
        sr: ShapeRenderer,
        cx: Float,
        baseY: Float,
        s: Float,
        facingRight: Boolean,
        phase: Float
    ) {
        val bob = sin(elapsed * 2.2f + phase) * 3.0f * s
        val armWave = sin(elapsed * 2.6f + phase) * 3.5f * s
        val dir = if (facingRight) 1f else -1f

        // Ground shadow ellipse
        sr.color = Color(0.02f, 0.05f, 0.12f, 0.85f)
        sr.ellipse(cx - 42f * s, baseY - 10f * s, 84f * s, 14f * s)

        val silColor = Color(0.065f, 0.165f, 0.34f, 1f)
        sr.color = silColor
        val limbW = 8.5f * s

        val hipX = cx
        val hipY = baseY + 34f * s + bob
        val neckX = cx + 2f * s * dir
        val neckY = hipY + 28f * s

        // Torso
        drawCapsule(sr, hipX, hipY, neckX, neckY, limbW)
        // Head
        sr.circle(neckX, neckY + 13f * s, 11.5f * s, 20)

        // Left & right bent combat legs
        val lKneeX = hipX - 18f * s
        val lKneeY = hipY - 12f * s
        val lFootX = hipX - 24f * s
        val lFootY = baseY + 4f * s
        drawCapsule(sr, hipX, hipY, lKneeX, lKneeY, limbW)
        drawCapsule(sr, lKneeX, lKneeY, lFootX, lFootY, limbW)

        val rKneeX = hipX + 18f * s
        val rKneeY = hipY - 12f * s
        val rFootX = hipX + 24f * s
        val rFootY = baseY + 4f * s
        drawCapsule(sr, hipX, hipY, rKneeX, rKneeY, limbW)
        drawCapsule(sr, rKneeX, rKneeY, rFootX, rFootY, limbW)

        // Raised combat arms
        val shoulderY = neckY - 4f * s
        val lElbowX = neckX - 18f * s
        val lElbowY = shoulderY + 4f * s
        val lHandX = neckX - 26f * s
        val lHandY = shoulderY + 24f * s + armWave
        drawCapsule(sr, neckX, shoulderY, lElbowX, lElbowY, limbW * 0.9f)
        drawCapsule(sr, lElbowX, lElbowY, lHandX, lHandY, limbW * 0.9f)

        val rElbowX = neckX + 18f * s
        val rElbowY = shoulderY + 4f * s
        val rHandX = neckX + 26f * s
        val rHandY = shoulderY + 24f * s - armWave
        drawCapsule(sr, neckX, shoulderY, rElbowX, rElbowY, limbW * 0.9f)
        drawCapsule(sr, rElbowX, rElbowY, rHandX, rHandY, limbW * 0.9f)
    }

    private fun drawCapsule(sr: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, width: Float) {
        sr.rectLine(x1, y1, x2, y2, width)
        sr.circle(x1, y1, width * 0.5f, 12)
        sr.circle(x2, y2, width * 0.5f, 12)
    }

    private fun drawTopBarShapes(sr: ShapeRenderer) {
        // Menu list icon (3 white bars with dots)
        val mx = menuListBounds.x
        val my = menuListBounds.y
        val mw = menuListBounds.width
        val mh = menuListBounds.height
        val barH = mh * 0.16f
        val dotR = barH * 0.55f
        sr.color = Color.WHITE
        for (i in 0..2) {
            val ry = my + mh * (0.18f + i * 0.28f)
            sr.circle(mx + dotR, ry + barH * 0.5f, dotR, 12)
            UiPrimitives.drawRoundedRect(sr, mx + dotR * 2.8f, ry, mw - dotR * 2.8f, barH, barH * 0.45f)
        }

        // Level badge
        levelBadge.renderShape(sr, relScale)

        // Center original wordmark frame
        val lx = logoBounds.x
        val ly = logoBounds.y
        val lw = logoBounds.width
        val lh = logoBounds.height
        // Two tiny stickman silhouettes above wordmark
        val silY = ly + lh * 0.62f
        val ms = lh * 0.022f
        sr.color = DesignTokens.Colors.navyOutline
        sr.circle(lx + lw * 0.43f, silY + 11f * ms, 4.5f * ms, 12)
        sr.rectLine(lx + lw * 0.43f, silY + 8f * ms, lx + lw * 0.42f, silY, 3f * ms)
        sr.rectLine(lx + lw * 0.43f, silY + 6f * ms, lx + lw * 0.48f, silY + 14f * ms, 2.5f * ms)
        sr.circle(lx + lw * 0.57f, silY + 11f * ms, 4.5f * ms, 12)
        sr.rectLine(lx + lw * 0.57f, silY + 8f * ms, lx + lw * 0.58f, silY, 3f * ms)
        sr.rectLine(lx + lw * 0.57f, silY + 6f * ms, lx + lw * 0.52f, silY + 14f * ms, 2.5f * ms)

        // Wordmark pill frame
        val frameH = lh * 0.52f
        val frameY = ly + lh * 0.24f
        sr.color = Color.WHITE
        UiPrimitives.drawRoundedRect(sr, lx + lw * 0.05f, frameY, lw * 0.90f, frameH, frameH * 0.35f)
        sr.color = Color.valueOf("#122654")
        UiPrimitives.drawRoundedRect(sr, lx + lw * 0.065f, frameY + 2f * relScale, lw * 0.87f, frameH - 4f * relScale, frameH * 0.30f)

        // Bottom "ARENA" sub-pill
        val subW = lw * 0.48f
        val subH = lh * 0.32f
        val subX = lx + (lw - subW) * 0.5f
        val subY = ly - lh * 0.04f
        sr.color = Color.WHITE
        UiPrimitives.drawRoundedRect(sr, subX - 2f * relScale, subY - 1.5f * relScale, subW + 4f * relScale, subH + 3f * relScale, subH * 0.35f)
        sr.color = DesignTokens.Colors.tileOrange
        UiPrimitives.drawRoundedRect(sr, subX, subY, subW, subH, subH * 0.30f)

        // Globe icon
        val gx = globeBounds.x + globeBounds.width * 0.5f
        val gy = globeBounds.y + globeBounds.height * 0.5f
        val gr = globeBounds.width * 0.46f
        sr.color = DesignTokens.Colors.navyOutline
        sr.circle(gx, gy, gr + 2f * relScale, 20)
        sr.color = Color.valueOf("#7EB6F5")
        sr.circle(gx, gy, gr, 20)
        sr.color = Color.valueOf("#D8EAFB")
        sr.circle(gx - gr * 0.22f, gy + gr * 0.15f, gr * 0.38f, 12)
        sr.circle(gx + gr * 0.28f, gy - gr * 0.12f, gr * 0.32f, 12)
        sr.color = DesignTokens.Colors.navyOutline
        sr.rectLine(gx - gr * 0.90f, gy, gx + gr * 0.90f, gy, 1.5f * relScale)

        // Rewarded video clapperboard icon
        val rx = rewardVideoBounds.x + rewardVideoBounds.width * 0.14f
        val ry = rewardVideoBounds.y + rewardVideoBounds.height * 0.10f
        val rw = rewardVideoBounds.width * 0.62f
        val rh = rewardVideoBounds.height * 0.54f
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, rx - 1.5f * relScale, ry - 1.5f * relScale, rw + 3f * relScale, rh + 3f * relScale, 5f * relScale)
        sr.color = Color.valueOf("#1A2D4F")
        UiPrimitives.drawRoundedRect(sr, rx, ry, rw, rh, 4f * relScale)
        // Clapper top strip
        sr.color = Color.WHITE
        sr.rectLine(rx, ry + rh * 0.92f, rx + rw * 0.95f, ry + rh * 1.12f, 4f * relScale)
        sr.triangle(
            rx + rw * 0.38f, ry + rh * 0.22f,
            rx + rw * 0.38f, ry + rh * 0.68f,
            rx + rw * 0.72f, ry + rh * 0.45f
        )

        // CoinCounter
        coinCounter.renderShape(sr)
    }

    private fun drawTopBarOverlay(currentAssets: DesignAssets) {
        levelBadge.renderOverlay(batch, currentAssets, relScale)
        coinCounter.renderOverlay(batch, currentAssets, relScale)

        // Wordmark text
        BigOutlinedText.drawCentered(
            batch,
            currentAssets.fonts.body,
            "STICK CLASH",
            logoBounds.x,
            logoBounds.y + logoBounds.height * 0.26f,
            logoBounds.width,
            logoBounds.height * 0.48f
        )
        BigOutlinedText.drawCenteredFit(
            batch,
            currentAssets.fonts.small,
            "ARENA",
            logoBounds.x + logoBounds.width * 0.28f,
            logoBounds.y - logoBounds.height * 0.04f,
            logoBounds.width * 0.44f,
            logoBounds.height * 0.32f
        )

        // Rewarded "+50" tag & mini coin
        BigOutlinedText.drawCentered(
            batch,
            currentAssets.fonts.small,
            "+50",
            rewardVideoBounds.x + rewardVideoBounds.width * 0.36f,
            rewardVideoBounds.y + rewardVideoBounds.height * 0.55f,
            rewardVideoBounds.width * 0.64f,
            rewardVideoBounds.height * 0.42f
        )
        currentAssets.icon("icon_coin")?.let { coin ->
            val csz = rewardVideoBounds.height * 0.40f
            batch.draw(
                coin,
                rewardVideoBounds.x + rewardVideoBounds.width * 0.58f,
                rewardVideoBounds.y + rewardVideoBounds.height * 0.04f,
                csz,
                csz
            )
        }
    }

    fun dispose() {
        batch.dispose()
        assets?.dispose()
        assets = null
    }
}
