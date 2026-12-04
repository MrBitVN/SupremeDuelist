package com.stickclasharena.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.stickclasharena.core.GameModeType
import com.stickclasharena.core.WifiLanService
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.CharacterDefinition
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.SaveManager
import com.stickclasharena.ui.design.BackgroundRenderer
import com.stickclasharena.ui.design.BigOutlinedText
import com.stickclasharena.ui.design.DesignAssets
import com.stickclasharena.ui.design.DesignTokens
import com.stickclasharena.ui.design.GameButton
import com.stickclasharena.ui.design.IconDiamondButton
import com.stickclasharena.ui.design.PillDropdown
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Landscape Match Setup screen matching DesignSystem tokens and /reference layout.
 * All coordinates and sizes are computed as percentages of the safe area.
 */
class MatchSetupView(
    private val saveManager: SaveManager,
    private val onBackHome: () -> Unit,
    private val onOpenSettings: () -> Unit,
    private val onStartMatch: () -> Unit,
    private val onCycleP1Char: () -> Unit,
    private val onCycleP2Char: () -> Unit,
    private val onCycleP1Weapon: () -> Unit,
    private val onCycleP2Weapon: () -> Unit,
    private val onCycleMap: () -> Unit,
    private val onCycleDifficulty: () -> Unit,
    private val onToggleHandedness: () -> Unit,
    private val onOpenPicker: (PickerKind, Int) -> Unit = { _, _ -> },
    private val onToggleSportsUnarmed: () -> Unit = {},
    private val sportsUnarmedProvider: () -> Boolean = { true },
    private val onCycleSportsKind: () -> Unit = {},
    private val onToggleSportsTwoPlayer: () -> Unit = {},
    private val sportsTwoPlayerProvider: () -> Boolean = { false },
    private val onOpenWifiLobby: () -> Unit = {}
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

    private var elapsed = 0f
    private var p1PopTimer = 0f
    private var p2PopTimer = 0f
    private var wifiNoticeTimer = 0f
    private var wifiNoticeText: String? = null

    // Per-fighter visual customization state (color1, color2, head accessory)
    private val paletteColors = listOf(
        Color.valueOf("#00F5FF"), // Cyan
        Color.valueOf("#FFEE14"), // Yellow
        Color.valueOf("#FF4242"), // Red
        Color.valueOf("#46E046"), // Green
        Color.valueOf("#B85CFF"), // Violet
        Color.valueOf("#FF8C24"), // Orange
        Color.valueOf("#FFFFFF")  // White
    )
    private val headStyles = listOf("NONE", "TOP_HAT", "CROWN", "HEADBAND")

    private var p1Color1: Color = runCatching { Color.valueOf(saveManager.getP1ColorHex()) }.getOrDefault(Color.valueOf("#00F5FF"))
    private var p1Color2: Color = runCatching { Color.valueOf(saveManager.getP1AccentHex()) }.getOrDefault(Color.valueOf("#FF4242"))
    private var p1HeadStyle: String = saveManager.getP1HeadStyle()

    private var p2Color1: Color = runCatching { Color.valueOf(saveManager.getP2ColorHex()) }.getOrDefault(Color.valueOf("#FFEE14"))
    private var p2Color2: Color = runCatching { Color.valueOf(saveManager.getP2AccentHex()) }.getOrDefault(Color.valueOf("#00F5FF"))
    private var p2HeadStyle: String = saveManager.getP2HeadStyle()

    fun setPlayerColor(playerIdx: Int, slot: Int, hex: String) {
        val c = runCatching { Color.valueOf(hex) }.getOrDefault(Color.CYAN)
        if (playerIdx == 0) {
            if (slot == 0) {
                p1Color1 = c
                saveManager.setP1ColorHex(hex)
            } else {
                p1Color2 = c
                saveManager.setP1AccentHex(hex)
            }
            triggerP1Pop()
        } else {
            if (slot == 0) {
                p2Color1 = c
                saveManager.setP2ColorHex(hex)
            } else {
                p2Color2 = c
                saveManager.setP2AccentHex(hex)
            }
            triggerP2Pop()
        }
    }

    fun setPlayerHead(playerIdx: Int, style: String) {
        if (playerIdx == 0) {
            p1HeadStyle = style
            saveManager.setP1HeadStyle(style)
            triggerP1Pop()
        } else {
            p2HeadStyle = style
            saveManager.setP2HeadStyle(style)
            triggerP2Pop()
        }
    }

    var randomMapSelected = true

    // Interactive bounds
    val homeBtn = Rectangle()
    val settingsBtn = Rectangle()

    val p1Dropdown = PillDropdown(Rectangle(), "Player", Color.valueOf("#1CE8FF"))
    val p2Dropdown = PillDropdown(Rectangle(), "CPU-easy", Color.valueOf("#FFE824"))

    val mapCardBounds = Rectangle()
    val mapPrevArrowBounds = Rectangle()
    val mapNextArrowBounds = Rectangle()

    val handToggleBounds = Rectangle()
    val healthBarToggleBounds = Rectangle()
    val sportsWeaponsBounds = Rectangle()
    val sportsDurationBounds = Rectangle()
    val wifiButtonBounds = Rectangle()
    val goButton = GameButton(Rectangle(), "GO!", DesignTokens.Colors.tileYellow)

    val p1RandomBounds = Rectangle()
    val p2RandomBounds = Rectangle()

    private val leftDiamondRects = Array(4) { Rectangle() }
    private val rightDiamondRects = Array(4) { Rectangle() }
    private val diamondLabels = listOf("weapon", "head", "color 1", "color 2")
    private val diamondIcons = listOf("icon_sword", "icon_hat", "icon_bucket", "icon_brush")
    private var leftDiamonds = emptyList<IconDiamondButton>()
    private var rightDiamonds = emptyList<IconDiamondButton>()

    private var p1PreviewCx = 350f
    private var p2PreviewCx = 930f
    private var previewCy = 340f

    fun onEnter() {
        elapsed = 0f
        p1PopTimer = 0.20f
        p2PopTimer = 0.20f
    }

    fun triggerP1Pop() {
        p1PopTimer = 0.22f
    }

    fun triggerP2Pop() {
        p2PopTimer = 0.22f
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

        val newScale = min(usableW / 960f, usableH / 540f).coerceIn(0.65f, 2.4f)
        if (assets == null || kotlin.math.abs(newScale - relScale) > 0.08f) {
            relScale = newScale
            assets?.dispose()
            assets = DesignAssets(relScale)
        }

        // Top-left Home & Top-right Settings
        val cornerSz = usableH * 0.095f
        homeBtn.set(safeL + usableW * 0.025f, safeB + usableH * 0.875f, cornerSz, cornerSz)
        settingsBtn.set(safeL + usableW * 0.975f - cornerSz, safeB + usableH * 0.875f, cornerSz, cornerSz)

        // Fighter preview centers
        p1PreviewCx = safeL + usableW * 0.275f
        p2PreviewCx = safeL + usableW * 0.725f
        previewCy = safeB + usableH * 0.525f

        // PillDropdowns above each stickman
        val pillW = usableW * 0.145f
        val pillH = usableH * 0.062f
        val pillY = safeB + usableH * 0.870f
        p1Dropdown.bounds.set(p1PreviewCx - pillW * 0.5f, pillY, pillW, pillH)
        p2Dropdown.bounds.set(p2PreviewCx - pillW * 0.5f, pillY, pillW, pillH)

        // Left & right diamond columns
        val leftX = safeL + usableW * 0.092f
        val rightX = safeL + usableW * 0.908f
        val diamondSizeDp = (usableH * 0.085f) / relScale
        val hitSz = usableH * 0.14f
        val topDiaY = safeB + usableH * 0.71f
        val stepDiaY = usableH * 0.175f

        leftDiamonds = List(4) { i ->
            val cy = topDiaY - i * stepDiaY
            leftDiamondRects[i].set(leftX - hitSz * 0.5f, cy - hitSz * 0.5f, hitSz, hitSz)
            IconDiamondButton(leftX, cy, diamondSizeDp, diamondIcons[i], diamondLabels[i])
        }
        rightDiamonds = List(4) { i ->
            val cy = topDiaY - i * stepDiaY
            rightDiamondRects[i].set(rightX - hitSz * 0.5f, cy - hitSz * 0.5f, hitSz, hitSz)
            IconDiamondButton(rightX, cy, diamondSizeDp, diamondIcons[i], diamondLabels[i])
        }

        // Center top Map Card
        val cardW = usableW * 0.210f
        val cardH = usableH * 0.355f
        val cardX = safeL + usableW * 0.5f - cardW * 0.5f
        val cardY = safeB + usableH * 0.605f
        mapCardBounds.set(cardX, cardY, cardW, cardH)
        val arrowW = cardW * 0.22f
        val arrowH = cardH * 0.55f
        mapPrevArrowBounds.set(cardX, cardY + cardH * 0.28f, arrowW, arrowH)
        mapNextArrowBounds.set(cardX + cardW - arrowW, cardY + cardH * 0.28f, arrowW, arrowH)

        // Center bottom Righty/Lefty toggle, Sports No-Weapons toggle & GO! button
        val handW = usableW * 0.118f
        val handH = usableH * 0.058f
        handToggleBounds.set(
            safeL + usableW * 0.5f - handW * 0.5f,
            safeB + usableH * 0.225f,
            handW,
            handH
        )
        val hbW = usableW * 0.148f
        healthBarToggleBounds.set(
            safeL + usableW * 0.5f - hbW * 0.5f,
            safeB + usableH * 0.305f,
            hbW,
            handH
        )
        sportsWeaponsBounds.set(
            safeL + usableW * 0.5f - usableW * 0.085f,
            safeB + usableH * 0.382f,
            usableW * 0.170f,
            handH
        )
        sportsDurationBounds.set(
            safeL + usableW * 0.5f - usableW * 0.085f,
            safeB + usableH * 0.456f,
            usableW * 0.170f,
            handH
        )
        val wifiW = usableW * 0.220f
        wifiButtonBounds.set(
            safeL + usableW * 0.5f - wifiW * 0.5f,
            safeB + usableH * 0.382f,
            wifiW,
            handH * 1.06f
        )
        val goW = usableW * 0.155f
        val goH = usableH * 0.120f
        goButton.bounds.set(
            safeL + usableW * 0.5f - goW * 0.5f,
            safeB + usableH * 0.065f,
            goW,
            goH
        )

        // Random dice bars under each stickman
        val randW = usableW * 0.145f
        val randH = usableH * 0.064f
        val randY = safeB + usableH * 0.065f
        p1RandomBounds.set(p1PreviewCx - randW * 0.5f, randY, randW, randH)
        p2RandomBounds.set(p2PreviewCx - randW * 0.5f, randY, randW, randH)
    }

    fun update(dt: Float) {
        elapsed += dt
        if (p1PopTimer > 0f) p1PopTimer = (p1PopTimer - dt).coerceAtLeast(0f)
        if (p2PopTimer > 0f) p2PopTimer = (p2PopTimer - dt).coerceAtLeast(0f)
        if (wifiNoticeTimer > 0f) {
            wifiNoticeTimer = (wifiNoticeTimer - dt).coerceAtLeast(0f)
            if (wifiNoticeTimer == 0f) wifiNoticeText = null
        }
        goButton.update(dt)
    }

    fun touchDown(x: Float, y: Float): Boolean {
        if (goButton.bounds.contains(x, y)) {
            goButton.pressed = true
        }
        return true
    }

    fun touchUp(x: Float, y: Float, mode: GameModeType): Boolean {
        val goWasPressed = goButton.pressed
        goButton.pressed = false
        if (goWasPressed && goButton.bounds.contains(x, y)) {
            onStartMatch()
            return true
        }

        if (homeBtn.contains(x, y)) {
            onBackHome()
            return true
        }
        if (settingsBtn.contains(x, y)) {
            onOpenSettings()
            return true
        }
        if (handToggleBounds.contains(x, y)) {
            onToggleHandedness()
            return true
        }
        if (healthBarToggleBounds.contains(x, y)) {
            saveManager.setShowHealthBars(!saveManager.isShowHealthBars())
            return true
        }
        val isSports = mode == GameModeType.FOOTBALL || mode == GameModeType.BASKETBALL
        if (isSports && sportsWeaponsBounds.contains(x, y)) {
            onToggleSportsUnarmed()
            return true
        }
        if (isSports && sportsDurationBounds.contains(x, y)) {
            val nextDur = when (saveManager.getSportsDurationSeconds()) {
                60 -> 90
                90 -> 120
                else -> 60
            }
            val nextScore = when (nextDur) {
                60 -> 3
                90 -> 5
                else -> 7
            }
            saveManager.setSportsDurationSeconds(nextDur)
            saveManager.setSportsTargetScore(nextScore)
            return true
        }
        val isMultiLocal = mode == GameModeType.TWO_PLAYER_LOCAL ||
            mode == GameModeType.THREE_PLAYER_LOCAL ||
            mode == GameModeType.FOUR_PLAYER_LOCAL
        if (isMultiLocal && wifiButtonBounds.contains(x, y)) {
            if (saveManager.getPlayerLevel() >= WifiLanService.UNLOCK_LEVEL) {
                onOpenWifiLobby()
            } else {
                wifiNoticeText = "Reach Level ${WifiLanService.UNLOCK_LEVEL} to unlock WiFi!"
                wifiNoticeTimer = 2.2f
            }
            return true
        }

        if (p1Dropdown.bounds.contains(x, y)) {
            onOpenPicker(PickerKind.WEAPON, 0)
            triggerP1Pop()
            return true
        }
        if (p2Dropdown.bounds.contains(x, y)) {
            if (isSports) {
                onToggleSportsTwoPlayer()
            } else if (mode == GameModeType.ONE_VS_AI) {
                onCycleDifficulty()
            } else {
                onOpenPicker(PickerKind.WEAPON, 1)
            }
            triggerP2Pop()
            return true
        }

        if (mapPrevArrowBounds.contains(x, y) || mapNextArrowBounds.contains(x, y)) {
            if (isSports) {
                onCycleSportsKind()
            } else if (randomMapSelected) {
                randomMapSelected = false
            } else {
                onCycleMap()
            }
            return true
        }
        if (mapCardBounds.contains(x, y)) {
            onOpenPicker(PickerKind.MAP, 0)
            return true
        }

        if (p1RandomBounds.contains(x, y)) {
            val diceSplitX = p1RandomBounds.x + p1RandomBounds.width * 0.72f
            if (x < diceSplitX) {
                onOpenPicker(PickerKind.WEAPON, 0)
            } else {
                onCycleP1Weapon()
            }
            triggerP1Pop()
            return true
        }
        if (p2RandomBounds.contains(x, y)) {
            val diceSplitX = p2RandomBounds.x + p2RandomBounds.width * 0.72f
            if (x < diceSplitX) {
                onOpenPicker(PickerKind.WEAPON, 1)
            } else {
                onCycleP2Weapon()
            }
            triggerP2Pop()
            return true
        }

        val hideWeapons = isSports && sportsUnarmedProvider()
        leftDiamondRects.forEachIndexed { idx, rect ->
            if (idx == 0 && hideWeapons) return@forEachIndexed
            if (rect.contains(x, y)) {
                val kind = when (idx) {
                    0 -> PickerKind.WEAPON
                    1 -> PickerKind.HEAD
                    2 -> PickerKind.COLOR_1
                    else -> PickerKind.COLOR_2
                }
                onOpenPicker(kind, 0)
                return true
            }
        }
        rightDiamondRects.forEachIndexed { idx, rect ->
            if (idx == 0 && hideWeapons) return@forEachIndexed
            if (rect.contains(x, y)) {
                val kind = when (idx) {
                    0 -> PickerKind.WEAPON
                    1 -> PickerKind.HEAD
                    2 -> PickerKind.COLOR_1
                    else -> PickerKind.COLOR_2
                }
                onOpenPicker(kind, 1)
                return true
            }
        }
        return false
    }

    fun render(
        sr: ShapeRenderer,
        camera: OrthographicCamera,
        mode: GameModeType,
        p1Char: CharacterDefinition,
        p2Char: CharacterDefinition,
        p1WpnName: String,
        p2WpnName: String,
        map: MapDefinition,
        difficulty: AiDifficulty
    ) {
        val currentAssets = assets ?: DesignAssets(relScale).also { assets = it }

        val isSports = mode == GameModeType.FOOTBALL || mode == GameModeType.BASKETBALL
        val hideWeapons = isSports && sportsUnarmedProvider()
        p1Dropdown.label = "Player"
        p2Dropdown.label = when {
            isSports && sportsTwoPlayerProvider() -> "Player"
            isSports -> "CPU-${difficulty.name.lowercase()}"
            mode == GameModeType.ONE_VS_AI -> "CPU-${difficulty.name.lowercase()}"
            else -> "Player"
        }

        sr.projectionMatrix = camera.combined
        // Clean vertical blue gradient (no top bar strip on Match Setup)
        BackgroundRenderer.drawGradientAndTopBar(sr, width, height, 0f)

        sr.begin(ShapeRenderer.ShapeType.Filled)
        drawCornerButtons(sr)
        p1Dropdown.renderShape(sr, relScale)
        p2Dropdown.renderShape(sr, relScale)

        val visibleLeft = if (hideWeapons) leftDiamonds.drop(1) else leftDiamonds
        val visibleRight = if (hideWeapons) rightDiamonds.drop(1) else rightDiamonds
        visibleLeft.forEach { it.renderShape(sr, relScale) }
        visibleRight.forEach { it.renderShape(sr, relScale) }
        drawDiamondVectorIcons(sr, hideWeapons)

        drawMapCardShapes(sr, map)
        drawHandToggleShapes(sr)
        // Health Bar:on / off pill (matches reference screenshot 2)
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, healthBarToggleBounds.x - 2f, healthBarToggleBounds.y - 2f, healthBarToggleBounds.width + 4f, healthBarToggleBounds.height + 4f, healthBarToggleBounds.height * 0.5f)
        sr.color = if (saveManager.isShowHealthBars()) DesignTokens.Colors.tileRed else DesignTokens.Colors.tileSlate
        UiPrimitives.drawRoundedRect(sr, healthBarToggleBounds.x, healthBarToggleBounds.y, healthBarToggleBounds.width, healthBarToggleBounds.height, healthBarToggleBounds.height * 0.45f)

        if (isSports) {
            sr.color = DesignTokens.Colors.navyOutline
            UiPrimitives.drawRoundedRect(sr, sportsWeaponsBounds.x - 2f, sportsWeaponsBounds.y - 2f, sportsWeaponsBounds.width + 4f, sportsWeaponsBounds.height + 4f, sportsWeaponsBounds.height * 0.5f)
            sr.color = if (sportsUnarmedProvider()) DesignTokens.Colors.tileSlate else DesignTokens.Colors.tileGreen
            UiPrimitives.drawRoundedRect(sr, sportsWeaponsBounds.x, sportsWeaponsBounds.y, sportsWeaponsBounds.width, sportsWeaponsBounds.height, sportsWeaponsBounds.height * 0.45f)

            sr.color = DesignTokens.Colors.navyOutline
            UiPrimitives.drawRoundedRect(sr, sportsDurationBounds.x - 2f, sportsDurationBounds.y - 2f, sportsDurationBounds.width + 4f, sportsDurationBounds.height + 4f, sportsDurationBounds.height * 0.5f)
            sr.color = DesignTokens.Colors.tileBlue
            UiPrimitives.drawRoundedRect(sr, sportsDurationBounds.x, sportsDurationBounds.y, sportsDurationBounds.width, sportsDurationBounds.height, sportsDurationBounds.height * 0.45f)
        }
        val isMultiLocal = mode == GameModeType.TWO_PLAYER_LOCAL ||
            mode == GameModeType.THREE_PLAYER_LOCAL ||
            mode == GameModeType.FOUR_PLAYER_LOCAL
        val wifiUnlocked = saveManager.getPlayerLevel() >= WifiLanService.UNLOCK_LEVEL
        if (isMultiLocal) {
            sr.color = DesignTokens.Colors.navyOutline
            UiPrimitives.drawRoundedRect(sr, wifiButtonBounds.x - 2f, wifiButtonBounds.y - 2f, wifiButtonBounds.width + 4f, wifiButtonBounds.height + 4f, wifiButtonBounds.height * 0.5f)
            sr.color = if (wifiUnlocked) DesignTokens.Colors.tileBlue else DesignTokens.Colors.tileSlate
            UiPrimitives.drawRoundedRect(sr, wifiButtonBounds.x, wifiButtonBounds.y, wifiButtonBounds.width, wifiButtonBounds.height, wifiButtonBounds.height * 0.45f)
        }
        drawGoGlow(sr)
        goButton.renderShape(sr, relScale)
        drawRandomBarShapes(sr, p1RandomBounds)
        drawRandomBarShapes(sr, p2RandomBounds)

        // Two big stickmen with thick black outline, idle animation & pop scale
        val p1Pop = 1f + sin((p1PopTimer / 0.22f) * PI.toFloat()) * 0.14f
        val p2Pop = 1f + sin((p2PopTimer / 0.22f) * PI.toFloat()) * 0.14f
        val figScale = usableH * 0.0037f
        drawBigStickman(
            sr, p1PreviewCx, previewCy, figScale * p1Pop,
            p1Color1, p1Color2,
            p1HeadStyle, p1WpnName, facingRight = true, phase = 0f
        )
        drawBigStickman(
            sr, p2PreviewCx, previewCy, figScale * p2Pop,
            p2Color1, p2Color2,
            p2HeadStyle, p2WpnName, facingRight = false, phase = 1.4f
        )
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        p1Dropdown.renderLabel(batch, currentAssets.fonts.body, relScale)
        p2Dropdown.renderLabel(batch, currentAssets.fonts.body, relScale)

        drawDiamondLabels(batch, currentAssets, hideWeapons)
        drawMapCardOverlay(batch, currentAssets, map, mode)

        val hbLabel = if (saveManager.isShowHealthBars()) "Health Bar:on" else "Health Bar:off"
        BigOutlinedText.drawCenteredFit(
            batch, currentAssets.fonts.small, hbLabel,
            healthBarToggleBounds.x + 6f * relScale, healthBarToggleBounds.y,
            healthBarToggleBounds.width - 12f * relScale, healthBarToggleBounds.height
        )

        if (isSports) {
            val wpnToggleLbl = if (sportsUnarmedProvider()) "No weapons" else "With weapons"
            BigOutlinedText.drawCenteredFit(
                batch, currentAssets.fonts.small, wpnToggleLbl,
                sportsWeaponsBounds.x + 6f * relScale, sportsWeaponsBounds.y,
                sportsWeaponsBounds.width - 12f * relScale, sportsWeaponsBounds.height
            )
            val durLbl = "${saveManager.getSportsDurationSeconds()}s / ${saveManager.getSportsTargetScore()}pt"
            BigOutlinedText.drawCenteredFit(
                batch, currentAssets.fonts.small, durLbl,
                sportsDurationBounds.x + 6f * relScale, sportsDurationBounds.y,
                sportsDurationBounds.width - 12f * relScale, sportsDurationBounds.height
            )
        }
        if (isMultiLocal) {
            var textX = wifiButtonBounds.x + 8f * relScale
            var textW = wifiButtonBounds.width - 16f * relScale
            if (!wifiUnlocked) {
                currentAssets.icon("icon_lock")?.let { lock ->
                    val lsz = wifiButtonBounds.height * 0.68f
                    batch.draw(lock, wifiButtonBounds.x + 8f * relScale, wifiButtonBounds.y + (wifiButtonBounds.height - lsz) * 0.5f, lsz, lsz)
                    textX += lsz + 4f * relScale
                    textW -= lsz + 4f * relScale
                }
            }
            BigOutlinedText.drawCenteredFit(
                batch, currentAssets.fonts.small, "Play online on WiFi",
                textX, wifiButtonBounds.y, textW, wifiButtonBounds.height
            )
        }
        wifiNoticeText?.let { msg ->
            BigOutlinedText.drawCentered(
                batch, currentAssets.fonts.small, msg,
                safeL + usableW * 0.25f, safeB + usableH * 0.41f, usableW * 0.50f, usableH * 0.06f
            )
        }

        val handLabel = if (saveManager.isLeftHanded()) "Lefty" else "Righty"
        BigOutlinedText.drawCentered(
            batch, currentAssets.fonts.small, handLabel,
            handToggleBounds.x, handToggleBounds.y,
            handToggleBounds.width * 0.82f, handToggleBounds.height
        )

        goButton.renderLabel(batch, currentAssets.fonts.big, relScale)

        drawRandomBarOverlay(batch, currentAssets, p1RandomBounds, p1WpnName)
        drawRandomBarOverlay(batch, currentAssets, p2RandomBounds, p2WpnName)
        batch.end()
    }

    private fun drawCornerButtons(sr: ShapeRenderer) {
        // Home button (white rounded square)
        val r = 10f * relScale
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, homeBtn.x - 2f, homeBtn.y - 2f, homeBtn.width + 4f, homeBtn.height + 4f, r + 2f)
        sr.color = Color.WHITE
        UiPrimitives.drawRoundedRect(sr, homeBtn.x, homeBtn.y, homeBtn.width, homeBtn.height, r)
        // Roof & door cutout
        val hx = homeBtn.x + homeBtn.width * 0.5f
        val hy = homeBtn.y + homeBtn.height * 0.5f
        val hs = homeBtn.width * 0.30f
        sr.color = DesignTokens.Colors.topBar
        sr.triangle(hx - hs, hy + hs * 0.1f, hx + hs, hy + hs * 0.1f, hx, hy + hs * 0.95f)
        sr.rect(hx - hs * 0.65f, hy - hs * 0.75f, hs * 1.30f, hs * 0.88f)
        sr.color = Color.WHITE
        sr.rect(hx - hs * 0.22f, hy - hs * 0.75f, hs * 0.44f, hs * 0.48f)

        // Settings gear icon
        val gx = settingsBtn.x + settingsBtn.width * 0.5f
        val gy = settingsBtn.y + settingsBtn.height * 0.5f
        val gr = settingsBtn.width * 0.34f
        sr.color = DesignTokens.Colors.navyOutline
        for (i in 0 until 8) {
            val a = i * 45f
            sr.rect(gx - gr * 0.25f, gy - gr * 1.28f, gr * 0.25f, gr * 1.28f, gr * 0.5f, gr * 2.56f, 1.12f, 1.12f, a)
        }
        sr.circle(gx, gy, gr + 2.5f * relScale, 20)
        sr.color = Color.WHITE
        for (i in 0 until 8) {
            val a = i * 45f
            sr.rect(gx - gr * 0.22f, gy - gr * 1.22f, gr * 0.22f, gr * 1.22f, gr * 0.44f, gr * 2.44f, 1f, 1f, a)
        }
        sr.circle(gx, gy, gr, 20)
        sr.color = DesignTokens.Colors.bgTop
        sr.circle(gx, gy, gr * 0.42f, 16)
    }

    private fun drawDiamondVectorIcons(sr: ShapeRenderer, hideWeapons: Boolean = false) {
        val list = if (hideWeapons) leftDiamonds.drop(1) + rightDiamonds.drop(1) else leftDiamonds + rightDiamonds
        list.forEach { d ->
            val cx = d.centerX
            val cy = d.centerY
            val s = d.sizeDp * relScale * 0.44f
            when (d.iconName) {
                "icon_sword" -> {
                    // Sword blade + gold crossguard
                    sr.color = Color.valueOf("#E8F2FF")
                    sr.rectLine(cx - s * 0.5f, cy - s * 0.5f, cx + s * 0.65f, cy + s * 0.65f, 5f * relScale)
                    sr.color = DesignTokens.Colors.tileYellow
                    sr.rectLine(cx - s * 0.55f, cy + s * 0.05f, cx + s * 0.05f, cy - s * 0.55f, 4f * relScale)
                }
                "icon_hat" -> {
                    // Top hat with crisp contrast
                    sr.color = Color.valueOf("#627B9C")
                    sr.rect(cx - s * 0.85f, cy - s * 0.38f, s * 1.7f, s * 0.28f)
                    sr.rect(cx - s * 0.52f, cy - s * 0.14f, s * 1.04f, s * 0.90f)
                    sr.color = DesignTokens.Colors.tileRed
                    sr.rect(cx - s * 0.52f, cy - s * 0.10f, s * 1.04f, s * 0.20f)
                }
                "icon_bucket" -> {
                    // Paint bucket + red drop
                    sr.color = Color.valueOf("#D8E6F5")
                    sr.rect(cx - s * 0.45f, cy - s * 0.45f, s * 0.9f, s * 0.85f)
                    sr.color = DesignTokens.Colors.tileRed
                    sr.circle(cx + s * 0.52f, cy - s * 0.1f, s * 0.25f, 12)
                }
                "icon_brush" -> {
                    // Paintbrush
                    sr.color = Color.valueOf("#4A5568")
                    sr.rectLine(cx - s * 0.55f, cy - s * 0.55f, cx + s * 0.25f, cy + s * 0.25f, 4f * relScale)
                    sr.color = DesignTokens.Colors.tileRed
                    sr.circle(cx + s * 0.42f, cy + s * 0.42f, s * 0.28f, 12)
                }
            }
        }
    }

    private fun drawDiamondLabels(batch: SpriteBatch, assets: DesignAssets, hideWeapons: Boolean = false) {
        val list = if (hideWeapons) leftDiamonds.drop(1) + rightDiamonds.drop(1) else leftDiamonds + rightDiamonds
        list.forEach { d ->
            val s = d.sizeDp * relScale
            BigOutlinedText.drawCentered(
                batch,
                assets.fonts.small,
                d.label,
                d.centerX - 55f * relScale,
                d.centerY - s * 1.08f,
                110f * relScale,
                22f * relScale
            )
        }
    }

    private fun drawMapCardShapes(sr: ShapeRenderer, map: MapDefinition) {
        val x = mapCardBounds.x
        val y = mapCardBounds.y
        val w = mapCardBounds.width
        val h = mapCardBounds.height
        val stripH = h * 0.22f

        // Dark outline + White border
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, x - 3f * relScale, y - 3f * relScale, w + 6f * relScale, h + 6f * relScale, 8f * relScale)
        sr.color = Color.WHITE
        UiPrimitives.drawRoundedRect(sr, x, y, w, h, 6f * relScale)

        val pad = 4f * relScale
        val innerX = x + pad
        val innerY = y + pad + stripH
        val innerW = w - pad * 2f
        val innerH = h - pad * 2f - stripH

        // Thumbnail background
        if (randomMapSelected) {
            sr.color = Color.BLACK
            sr.rect(innerX, innerY, innerW, innerH)
        } else {
            UiPrimitives.drawMapMiniPreview(sr, map, Rectangle(innerX, innerY, innerW, innerH))
        }

        // Bottom label strip
        sr.color = Color.valueOf("#13264D")
        sr.rect(innerX, y + pad, innerW, stripH)

        // Left & right orange arrow triangles
        val aw = w * 0.08f
        val ah = h * 0.14f
        val ay = innerY + innerH * 0.5f
        sr.color = DesignTokens.Colors.tileOrange
        sr.triangle(innerX + 6f * relScale, ay, innerX + 6f * relScale + aw, ay + ah * 0.5f, innerX + 6f * relScale + aw, ay - ah * 0.5f)
        sr.triangle(innerX + innerW - 6f * relScale, ay, innerX + innerW - 6f * relScale - aw, ay + ah * 0.5f, innerX + innerW - 6f * relScale - aw, ay - ah * 0.5f)
    }

    private fun drawMapCardOverlay(batch: SpriteBatch, assets: DesignAssets, map: MapDefinition, mode: GameModeType = GameModeType.ONE_VS_AI) {
        val stripH = mapCardBounds.height * 0.22f
        val isSports = mode == GameModeType.FOOTBALL || mode == GameModeType.BASKETBALL
        val label = when {
            mode == GameModeType.FOOTBALL -> "Soccer"
            mode == GameModeType.BASKETBALL -> "BasketBall"
            randomMapSelected -> "Random"
            else -> map.name
        }
        if (randomMapSelected && !isSports) {
            val prevX = assets.fonts.big.data.scaleX
            val prevY = assets.fonts.big.data.scaleY
            assets.fonts.big.data.setScale(prevX * 1.45f, prevY * 1.45f)
            BigOutlinedText.drawCentered(
                batch,
                assets.fonts.big,
                "?",
                mapCardBounds.x,
                mapCardBounds.y + stripH,
                mapCardBounds.width,
                mapCardBounds.height - stripH
            )
            assets.fonts.big.data.setScale(prevX, prevY)
        }
        BigOutlinedText.drawCenteredFit(
            batch,
            assets.fonts.body,
            label,
            mapCardBounds.x + 8f * relScale,
            mapCardBounds.y + 4f * relScale,
            mapCardBounds.width - 16f * relScale,
            stripH
        )
    }

    private fun drawHandToggleShapes(sr: ShapeRenderer) {
        val x = handToggleBounds.x
        val y = handToggleBounds.y
        val w = handToggleBounds.width
        val h = handToggleBounds.height
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, x - 2f, y - 2f, w + 4f, h + 4f, h * 0.5f)
        sr.color = DesignTokens.Colors.tileBlue
        UiPrimitives.drawRoundedRect(sr, x, y, w, h, h * 0.45f)
        // Small pointer/hand badge on right
        val hx = x + w * 0.85f
        val hy = y + h * 0.5f
        sr.color = Color.WHITE
        sr.circle(hx, hy, h * 0.30f, 12)
    }

    private fun drawGoGlow(sr: ShapeRenderer) {
        val pulse = 0.5f + 0.5f * sin(elapsed * 4.2f)
        val pad = (7f + pulse * 5f) * relScale
        // Opaque blended glow color avoids overlapping corner-circle alpha seams
        val mix = 0.28f + pulse * 0.22f
        val bg = DesignTokens.Colors.bgBottom
        sr.color = Color(
            bg.r + (1f - bg.r) * mix,
            bg.g + (0.84f - bg.g) * mix,
            bg.b + (0.18f - bg.b) * mix,
            1f
        )
        UiPrimitives.drawRoundedRect(
            sr,
            goButton.bounds.x - pad,
            goButton.bounds.y - pad - 4f * relScale,
            goButton.bounds.width + pad * 2f,
            goButton.bounds.height + pad * 2f + 4f * relScale,
            (DesignTokens.Radii.buttonDp + 6f) * relScale
        )
    }

    private fun drawRandomBarShapes(sr: ShapeRenderer, rect: Rectangle) {
        sr.color = DesignTokens.Colors.pillBg
        UiPrimitives.drawRoundedRect(sr, rect.x, rect.y, rect.width, rect.height, 8f * relScale)
    }

    private fun drawRandomBarOverlay(batch: SpriteBatch, assets: DesignAssets, rect: Rectangle, label: String) {
        BigOutlinedText.drawCenteredFit(
            batch,
            assets.fonts.body,
            label,
            rect.x + 4f * relScale,
            rect.y,
            rect.width * 0.70f,
            rect.height
        )
        assets.icon("icon_dice")?.let { dice ->
            val dsz = rect.height * 1.25f
            batch.draw(dice, rect.x + rect.width - dsz * 0.82f, rect.y - (dsz - rect.height) * 0.5f, dsz, dsz)
        }
    }

    private fun drawBigStickman(
        sr: ShapeRenderer,
        cx: Float,
        cy: Float,
        s: Float,
        color1: Color,
        color2: Color,
        headStyle: String,
        weaponName: String,
        facingRight: Boolean,
        phase: Float
    ) {
        val bob = sin(elapsed * 2.6f + phase) * 3.0f * s
        val armWave = sin(elapsed * 2.6f + phase) * 2.5f * s

        val hipX = cx
        val hipY = cy - 18f * s + bob
        val neckX = cx
        val neckY = hipY + 46f * s
        val headY = neckY + 22f * s

        val lShoulderX = neckX - 4f * s
        val rShoulderX = neckX + 4f * s
        val shoulderY = neckY - 4f * s
        val lElbowX = cx - 22f * s
        val lElbowY = shoulderY - 22f * s
        val lHandX = cx - 32f * s
        val lHandY = lElbowY - 12f * s + armWave

        val rElbowX = cx + 22f * s
        val rElbowY = shoulderY - 22f * s
        val rHandX = cx + 32f * s
        val rHandY = lElbowY - 12f * s - armWave

        val lKneeX = cx - 16f * s
        val lKneeY = hipY - 30f * s
        val lFootX = cx - 20f * s
        val lFootY = hipY - 68f * s

        val rKneeX = cx + 16f * s
        val rKneeY = hipY - 30f * s
        val rFootX = cx + 20f * s
        val rFootY = hipY - 68f * s

        val limbW = 12f * s
        val outlinePad = 6.5f * s

        // Pass 1: Thick black outline
        sr.color = DesignTokens.Colors.navyOutline
        drawCapsule(sr, hipX, hipY, neckX, neckY, limbW + outlinePad)
        sr.circle(neckX, headY, 17f * s + outlinePad * 0.55f, 24)
        drawCapsule(sr, lShoulderX, shoulderY, lElbowX, lElbowY, limbW + outlinePad)
        drawCapsule(sr, lElbowX, lElbowY, lHandX, lHandY, limbW + outlinePad)
        drawCapsule(sr, rShoulderX, shoulderY, rElbowX, rElbowY, limbW + outlinePad)
        drawCapsule(sr, rElbowX, rElbowY, rHandX, rHandY, limbW + outlinePad)
        drawCapsule(sr, hipX, hipY, lKneeX, lKneeY, limbW + outlinePad)
        drawCapsule(sr, lKneeX, lKneeY, lFootX, lFootY, limbW + outlinePad)
        drawCapsule(sr, hipX, hipY, rKneeX, rKneeY, limbW + outlinePad)
        drawCapsule(sr, rKneeX, rKneeY, rFootX, rFootY, limbW + outlinePad)

        // Pass 2: Flat color fill
        sr.color = color1
        drawCapsule(sr, hipX, hipY, neckX, neckY, limbW)
        sr.circle(neckX, headY, 17f * s, 24)
        drawCapsule(sr, lShoulderX, shoulderY, lElbowX, lElbowY, limbW)
        drawCapsule(sr, lElbowX, lElbowY, lHandX, lHandY, limbW)
        drawCapsule(sr, rShoulderX, shoulderY, rElbowX, rElbowY, limbW)
        drawCapsule(sr, rElbowX, rElbowY, rHandX, rHandY, limbW)
        drawCapsule(sr, hipX, hipY, lKneeX, lKneeY, limbW)
        drawCapsule(sr, lKneeX, lKneeY, lFootX, lFootY, limbW)
        drawCapsule(sr, hipX, hipY, rKneeX, rKneeY, limbW)
        drawCapsule(sr, rKneeX, rKneeY, rFootX, rFootY, limbW)

        // Optional head accessory with color2 trim
        when (headStyle) {
            "TOP_HAT" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.rect(neckX - 20f * s, headY + 13f * s, 40f * s, 7f * s)
                sr.rect(neckX - 13f * s, headY + 18f * s, 26f * s, 20f * s)
                sr.color = color2
                sr.rect(neckX - 13f * s, headY + 19f * s, 26f * s, 5f * s)
            }
            "CROWN" -> {
                sr.color = DesignTokens.Colors.tileYellow
                sr.triangle(neckX - 14f * s, headY + 15f * s, neckX - 6f * s, headY + 15f * s, neckX - 12f * s, headY + 29f * s)
                sr.triangle(neckX - 6f * s, headY + 15f * s, neckX + 6f * s, headY + 15f * s, neckX, headY + 32f * s)
                sr.triangle(neckX + 6f * s, headY + 15f * s, neckX + 14f * s, headY + 15f * s, neckX + 12f * s, headY + 29f * s)
            }
            "HEADBAND" -> {
                sr.color = color2
                sr.rect(neckX - 17f * s, headY + 3f * s, 34f * s, 6f * s)
            }
            "WIZARD_HAT" -> {
                sr.color = Color.valueOf("#5E35B1")
                sr.rect(neckX - 22f * s, headY + 13f * s, 44f * s, 6f * s)
                sr.triangle(neckX - 14f * s, headY + 18f * s, neckX + 14f * s, headY + 18f * s, neckX + 2f * s, headY + 44f * s)
            }
            "VIKING_HELM" -> {
                sr.color = Color.valueOf("#90A4AE")
                sr.circle(neckX, headY + 12f * s, 14f * s, 14)
                sr.color = Color.WHITE
                sr.triangle(neckX - 12f * s, headY + 14f * s, neckX - 7f * s, headY + 20f * s, neckX - 24f * s, headY + 34f * s)
                sr.triangle(neckX + 12f * s, headY + 14f * s, neckX + 7f * s, headY + 20f * s, neckX + 24f * s, headY + 34f * s)
            }
            "HALO" -> {
                sr.color = DesignTokens.Colors.tileYellow
                sr.ellipse(neckX - 16f * s, headY + 22f * s, 32f * s, 9f * s)
                sr.color = DesignTokens.Colors.bgTop
                sr.ellipse(neckX - 11f * s, headY + 24f * s, 22f * s, 5f * s)
            }
            "CAP" -> {
                sr.color = color2
                sr.circle(neckX, headY + 12f * s, 14f * s, 14)
                sr.color = DesignTokens.Colors.navyOutline
                val dir = if (facingRight) 1f else -1f
                sr.rect(neckX, headY + 10f * s, 22f * s * dir, 5f * s)
            }
            "NINJA_HOOD" -> {
                sr.color = Color.valueOf("#263238")
                sr.circle(neckX, headY, 17f * s, 18)
                sr.color = color2
                sr.rect(neckX - 10f * s, headY - 2f * s, 20f * s, 7f * s)
            }
        }
    }

    private fun drawCapsule(sr: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, width: Float) {
        sr.rectLine(x1, y1, x2, y2, width)
        sr.circle(x1, y1, width * 0.5f, 14)
        sr.circle(x2, y2, width * 0.5f, 14)
    }

    fun dispose() {
        batch.dispose()
        assets?.dispose()
        assets = null
    }
}
