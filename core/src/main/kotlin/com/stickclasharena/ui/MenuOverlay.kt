package com.stickclasharena.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector3
import com.stickclasharena.characters.StickmanRenderer
import com.stickclasharena.core.GameModeType
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.CharacterDefinition
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.CosmeticsConfig
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.SaveManager
import com.stickclasharena.data.WeaponDefinition
import kotlin.math.max
import kotlin.math.min

enum class AppScreen {
    SPLASH,
    MAIN_MENU,
    PRE_MATCH,
    SHOP,
    SETTINGS,
    MAP_EDITOR,
    WIFI_LOBBY,
    DESIGN_GALLERY,
    IN_GAME
}

/**
 * Safe-area-aware cartoon menu system: Splash, Main Menu, Pre-Match (with map preview),
 * Character Shop (with idle ragdoll preview), and Settings.
 */
class MenuOverlay(
    private val saveManager: SaveManager,
    private val onSelectModeAndOpenPreMatch: (GameModeType) -> Unit,
    private val onStartMatch: () -> Unit,
    private val onCycleP1Char: () -> Unit,
    private val onCycleP2Char: () -> Unit,
    private val onCycleP1Weapon: () -> Unit,
    private val onCycleP2Weapon: () -> Unit,
    private val onSwapSides: () -> Unit,
    private val onCycleMap: () -> Unit,
    private val onCycleDifficulty: () -> Unit,
    private val onShopPrevChar: () -> Unit,
    private val onShopNextChar: () -> Unit,
    private val onShopUnlockOrEquip: () -> Unit,
    private val onSettingsChanged: () -> Unit,
    private val onRestorePurchases: () -> Unit,
    private val onPurchaseProduct: (String) -> Unit,
    private val onResetProgress: () -> Unit,
    private val onHostWifi: () -> Unit = {},
    private val onJoinWifi: () -> Unit = {},
    private val onToggleSportsUnarmed: () -> Unit = {},
    var wifiStatusProvider: () -> String = { "Offline" },
    var sportsUnarmedProvider: () -> Boolean = { true },
    private val onWatchRewardedCoins: () -> Unit = {},
    private val weaponsList: List<WeaponDefinition> = ConfigLoader.loadWeapons().weapons,
    private val cosmeticsConfig: CosmeticsConfig = ConfigLoader.loadCosmetics(),
    private val onSelectWeapon: (playerIdx: Int, weaponId: String) -> Unit = { _, _ -> },
    private val onWatchUnlockAd: (onUnlocked: () -> Unit) -> Unit = { it() },
    private val mapsList: List<MapDefinition> = ConfigLoader.loadMaps().maps,
    private val onSelectMap: (mapId: String) -> Unit = {},
    private val onToggleSportsTwoPlayer: () -> Unit = {},
    private val sportsTwoPlayerProvider: () -> Boolean = { false }
) : InputAdapter() {

    private val camera = OrthographicCamera()
    private val batch = SpriteBatch()
    private val font = BitmapFont().apply { data.setScale(1.25f) }
    private val titleFont = BitmapFont().apply { data.setScale(2.5f) }
    private val touchPoint = Vector3()

    private var density = 1f
    private var uiScale = 1f
    private var safeL = 0f
    private var safeR = 0f
    private var safeT = 0f
    private var safeB = 0f

    var screen: AppScreen = AppScreen.SPLASH
    var splashTimer: Float = 1.15f
    private var previewTime: Float = 0f
    private var settingsNotice: String? = null
    private var resetConfirmPending = false
    private var privacyVisible = false
    private var secretTapCount = 0
    private var currentMode: GameModeType = GameModeType.ONE_VS_AI

    val mainMenuView: MainMenuView = MainMenuView(
        saveManager = saveManager,
        onSelectMode = { mode ->
            currentMode = mode
            onSelectModeAndOpenPreMatch(mode)
            screen = AppScreen.PRE_MATCH
            matchSetupView.onEnter()
        },
        onOpenShop = { screen = AppScreen.SHOP },
        onOpenSettings = {
            settingsNotice = null
            resetConfirmPending = false
            privacyVisible = false
            screen = AppScreen.SETTINGS
        },
        onWatchRewardedCoins = onWatchRewardedCoins,
        onOpenDesignGallery = { screen = AppScreen.DESIGN_GALLERY },
        onOpenMapEditor = { screen = AppScreen.MAP_EDITOR },
        onOpenBattleMode = {
            currentMode = GameModeType.ONE_VS_AI
            onSelectModeAndOpenPreMatch(GameModeType.ONE_VS_AI)
            screen = AppScreen.PRE_MATCH
            matchSetupView.onEnter()
        },
        onOpenBossFight = {
            currentMode = GameModeType.ONE_VS_AI
            onSelectModeAndOpenPreMatch(GameModeType.ONE_VS_AI)
            screen = AppScreen.PRE_MATCH
            matchSetupView.onEnter()
        }
    )

    val matchSetupView: MatchSetupView = MatchSetupView(
        saveManager = saveManager,
        onBackHome = {
            screen = AppScreen.MAIN_MENU
            mainMenuView.onEnter()
        },
        onOpenSettings = {
            settingsNotice = null
            resetConfirmPending = false
            privacyVisible = false
            screen = AppScreen.SETTINGS
        },
        onStartMatch = {
            onStartMatch()
            screen = AppScreen.IN_GAME
        },
        onCycleP1Char = onCycleP1Char,
        onCycleP2Char = onCycleP2Char,
        onCycleP1Weapon = onCycleP1Weapon,
        onCycleP2Weapon = onCycleP2Weapon,
        onCycleMap = onCycleMap,
        onCycleDifficulty = onCycleDifficulty,
        onToggleHandedness = {
            saveManager.setLeftHanded(!saveManager.isLeftHanded())
            onSettingsChanged()
        },
        onOpenPicker = { kind, playerIdx ->
            val currentId = when (kind) {
                PickerKind.WEAPON -> if (playerIdx == 0) saveManager.getLastP1Weapon() else saveManager.getLastP2Weapon()
                PickerKind.MAP -> if (matchSetupView.randomMapSelected) "random" else saveManager.getLastMapId()
                else -> "random"
            }
            pickerPanel.open(kind, playerIdx, currentId)
        },
        onToggleSportsUnarmed = onToggleSportsUnarmed,
        sportsUnarmedProvider = sportsUnarmedProvider,
        onCycleSportsKind = {
            val next = if (currentMode == GameModeType.FOOTBALL) GameModeType.BASKETBALL else GameModeType.FOOTBALL
            currentMode = next
            onSelectModeAndOpenPreMatch(next)
        },
        onToggleSportsTwoPlayer = {
            if (currentMode == GameModeType.FOOTBALL || currentMode == GameModeType.BASKETBALL) {
                if (!sportsTwoPlayerProvider()) {
                    // Cycle Easy -> Normal -> Hard -> 2P Player
                    onCycleDifficulty()
                    if (lastSportCycleCount++ >= 2) {
                        lastSportCycleCount = 0
                        onToggleSportsTwoPlayer()
                    }
                } else {
                    onToggleSportsTwoPlayer()
                }
            }
        },
        sportsTwoPlayerProvider = sportsTwoPlayerProvider,
        onOpenWifiLobby = { screen = AppScreen.WIFI_LOBBY }
    )

    private var lastSportCycleCount = 0

    val pickerPanel: PickerPanelView = PickerPanelView(
        saveManager = saveManager,
        weapons = weaponsList,
        cosmetics = cosmeticsConfig,
        onEquipWeapon = { playerIdx, weaponId ->
            onSelectWeapon(playerIdx, weaponId)
            if (playerIdx == 0) matchSetupView.triggerP1Pop() else matchSetupView.triggerP2Pop()
        },
        onEquipColor = { playerIdx, slot, hex ->
            matchSetupView.setPlayerColor(playerIdx, slot, hex)
        },
        onEquipHead = { playerIdx, style ->
            matchSetupView.setPlayerHead(playerIdx, style)
        },
        onWatchUnlockAd = onWatchUnlockAd,
        maps = mapsList,
        onSelectMap = { mapId, isRandom ->
            matchSetupView.randomMapSelected = isRandom
            onSelectMap(mapId)
        }
    )

    // Main Menu buttons
    private val btn1v1 = Rectangle()
    private val btn2p = Rectangle()
    private val btn3p4p = Rectangle()
    private val btnSurvival = Rectangle()
    private val btnSports = Rectangle()
    private val btnWifi = Rectangle()
    private val btnEditor = Rectangle()
    private val btnShop = Rectangle()
    private val btnSettings = Rectangle()

    // WiFi Lobby buttons
    private val wifiBackBtn = Rectangle()
    private val wifiHostBtn = Rectangle()
    private val wifiJoinBtn = Rectangle()
    private val wifiStartBtn = Rectangle()

    // Pre-Match buttons
    private val preBackBtn = Rectangle()
    private val preP1CharBtn = Rectangle()
    private val preP2CharBtn = Rectangle()
    private val preP1WpnBtn = Rectangle()
    private val preP2WpnBtn = Rectangle()
    private val preSwapBtn = Rectangle()
    private val preDiffBtn = Rectangle()
    private val preMapBtn = Rectangle()
    private val preMapPreviewRect = Rectangle()
    private val preStartBtn = Rectangle()

    // Shop buttons
    private val shopBackBtn = Rectangle()
    private val shopPrevBtn = Rectangle()
    private val shopNextBtn = Rectangle()
    private val shopActionBtn = Rectangle()
    private val shopIapNoAdsBtn = Rectangle()
    private val shopIapPackSBtn = Rectangle()
    private val shopIapPackMBtn = Rectangle()
    private val shopIapPackLBtn = Rectangle()

    // Settings buttons (2 columns)
    private val setBackBtn = Rectangle()
    private val setSoundBtn = Rectangle()
    private val setMusicBtn = Rectangle()
    private val setVibBtn = Rectangle()
    private val setJoySizeBtn = Rectangle()
    private val setJoyAlphaBtn = Rectangle()
    private val setLeftHandBtn = Rectangle()
    private val setFpsBtn = Rectangle()
    private val setTextScaleBtn = Rectangle()
    private val setColorSafeBtn = Rectangle()
    private val setRestoreBtn = Rectangle()
    private val setPrivacyBtn = Rectangle()
    private val setResetBtn = Rectangle()

    fun resize(width: Int, height: Int) {
        camera.setToOrtho(false, width.toFloat(), height.toFloat())
        camera.update()
        density = max(1f, Gdx.graphics.density)
        safeL = Gdx.graphics.safeInsetLeft.toFloat()
        safeR = Gdx.graphics.safeInsetRight.toFloat()
        safeT = Gdx.graphics.safeInsetTop.toFloat()
        safeB = Gdx.graphics.safeInsetBottom.toFloat()

        val usableW = (width - safeL - safeR).coerceAtLeast(320f)
        val usableH = (height - safeT - safeB).coerceAtLeast(240f)
        uiScale = min(usableW / (760f * density), usableH / (380f * density)).coerceIn(0.65f, 1.35f) * density
        mainMenuView.resize(width, height, safeL, safeR, safeT, safeB)
        matchSetupView.resize(width, height, safeL, safeR, safeT, safeB)
        pickerPanel.resize(width, height, safeL, safeR, safeT, safeB)

        // Main Menu layout (3x3 compact cartoon grid)
        val bw = 175f * uiScale
        val bh = 46f * uiScale
        val gapX = 14f * uiScale
        val gapY = 12f * uiScale
        val cx = safeL + usableW * 0.5f
        val row1Y = safeB + usableH * 0.56f
        val row2Y = row1Y - bh - gapY
        val row3Y = row2Y - bh - gapY

        btn1v1.set(cx - bw * 1.5f - gapX, row1Y, bw, bh)
        btn2p.set(cx - bw * 0.5f, row1Y, bw, bh)
        btn3p4p.set(cx + bw * 0.5f + gapX, row1Y, bw, bh)

        btnSurvival.set(cx - bw * 1.5f - gapX, row2Y, bw, bh)
        btnSports.set(cx - bw * 0.5f, row2Y, bw, bh)
        btnWifi.set(cx + bw * 0.5f + gapX, row2Y, bw, bh)

        btnEditor.set(cx - bw * 1.5f - gapX, row3Y, bw, bh)
        btnShop.set(cx - bw * 0.5f, row3Y, bw, bh)
        btnSettings.set(cx + bw * 0.5f + gapX, row3Y, bw, bh)

        wifiBackBtn.set(safeL + 14f * uiScale, height - safeT - 50f * uiScale, 96f * uiScale, 36f * uiScale)
        wifiHostBtn.set(cx - 190f * uiScale, safeB + usableH * 0.52f, 175f * uiScale, 46f * uiScale)
        wifiJoinBtn.set(cx + 15f * uiScale, safeB + usableH * 0.52f, 175f * uiScale, 46f * uiScale)
        wifiStartBtn.set(cx - 100f * uiScale, safeB + 32f * uiScale, 200f * uiScale, 46f * uiScale)

        // Pre-Match layout
        val smallH = 42f * uiScale
        val colW = 200f * uiScale
        val leftX = safeL + usableW * 0.19f - colW * 0.5f
        val rightX = safeL + usableW * 0.81f - colW * 0.5f
        preBackBtn.set(safeL + 14f * uiScale, height - safeT - 50f * uiScale, 96f * uiScale, 36f * uiScale)
        preP1CharBtn.set(leftX, safeB + usableH * 0.62f, colW, smallH)
        preP1WpnBtn.set(leftX, safeB + usableH * 0.46f, colW, smallH)
        preP2CharBtn.set(rightX, safeB + usableH * 0.62f, colW, smallH)
        preP2WpnBtn.set(rightX, safeB + usableH * 0.46f, colW, smallH)
        preSwapBtn.set(cx - 80f * uiScale, safeB + usableH * 0.62f, 160f * uiScale, smallH)
        preDiffBtn.set(cx - 80f * uiScale, safeB + usableH * 0.62f, 160f * uiScale, smallH)

        preMapPreviewRect.set(cx - 110f * uiScale, safeB + usableH * 0.27f, 220f * uiScale, 96f * uiScale)
        preMapBtn.set(cx - 125f * uiScale, safeB + usableH * 0.14f, 250f * uiScale, 38f * uiScale)
        preStartBtn.set(cx - 100f * uiScale, safeB + 12f * uiScale, 200f * uiScale, 44f * uiScale)

        // Shop layout
        shopBackBtn.set(safeL + 14f * uiScale, height - safeT - 50f * uiScale, 96f * uiScale, 36f * uiScale)
        shopPrevBtn.set(safeL + usableW * 0.22f - 55f * uiScale, safeB + usableH * 0.45f, 110f * uiScale, 44f * uiScale)
        shopNextBtn.set(safeL + usableW * 0.78f - 55f * uiScale, safeB + usableH * 0.45f, 110f * uiScale, 44f * uiScale)
        shopActionBtn.set(cx - 125f * uiScale, safeB + 74f * uiScale, 250f * uiScale, 44f * uiScale)
        val iapW = 128f * uiScale
        val iapH = 34f * uiScale
        val iapGap = 10f * uiScale
        var ix = cx - (iapW * 4 + iapGap * 3) * 0.5f
        val iy = safeB + 16f * uiScale
        listOf(shopIapNoAdsBtn, shopIapPackSBtn, shopIapPackMBtn, shopIapPackLBtn).forEach {
            it.set(ix, iy, iapW, iapH); ix += iapW + iapGap
        }

        // Settings layout (2 columns x 6 rows)
        setBackBtn.set(safeL + 14f * uiScale, height - safeT - 50f * uiScale, 96f * uiScale, 36f * uiScale)
        val sw = 260f * uiScale
        val sh = 34f * uiScale
        val sGap = 8f * uiScale
        val col1X = cx - sw - 12f * uiScale
        val col2X = cx + 12f * uiScale
        val topSetY = safeB + usableH * 0.72f
        val leftBtns = listOf(setSoundBtn, setMusicBtn, setVibBtn, setJoySizeBtn, setJoyAlphaBtn, setTextScaleBtn)
        val rightBtns = listOf(setLeftHandBtn, setColorSafeBtn, setFpsBtn, setRestoreBtn, setPrivacyBtn, setResetBtn)
        leftBtns.forEachIndexed { i, r -> r.set(col1X, topSetY - i * (sh + sGap), sw, sh) }
        rightBtns.forEachIndexed { i, r -> r.set(col2X, topSetY - i * (sh + sGap), sw, sh) }
    }

    fun update(dt: Float) {
        previewTime += dt
        if (screen == AppScreen.SPLASH) {
            splashTimer -= dt
            if (splashTimer <= 0f) {
                screen = AppScreen.MAIN_MENU
                mainMenuView.onEnter()
            }
        }
        if (screen == AppScreen.MAIN_MENU) {
            mainMenuView.update(dt)
        }
        if (screen == AppScreen.PRE_MATCH) {
            matchSetupView.update(dt)
            pickerPanel.update(dt)
        }
    }

    fun handleBackKey(): Boolean {
        return when (screen) {
            AppScreen.SPLASH -> { screen = AppScreen.MAIN_MENU; mainMenuView.onEnter(); true }
            AppScreen.PRE_MATCH -> {
                if (pickerPanel.isOpen) pickerPanel.close() else { screen = AppScreen.MAIN_MENU; mainMenuView.onEnter() }
                true
            }
            AppScreen.SHOP, AppScreen.MAP_EDITOR, AppScreen.WIFI_LOBBY, AppScreen.DESIGN_GALLERY -> {
                screen = AppScreen.MAIN_MENU
                mainMenuView.onEnter()
                true
            }
            AppScreen.SETTINGS -> {
                if (privacyVisible) { privacyVisible = false; true } else { screen = AppScreen.MAIN_MENU; mainMenuView.onEnter(); true }
            }
            AppScreen.MAIN_MENU, AppScreen.IN_GAME -> false
        }
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
        val x = touchPoint.x
        val y = touchPoint.y

        when (screen) {
            AppScreen.SPLASH -> {
                screen = AppScreen.MAIN_MENU
                mainMenuView.onEnter()
                return true
            }
            AppScreen.MAIN_MENU -> return mainMenuView.touchDown(x, y)
            AppScreen.WIFI_LOBBY -> {
                if (wifiBackBtn.contains(x, y)) { screen = AppScreen.MAIN_MENU; return true }
                if (wifiHostBtn.contains(x, y)) { onHostWifi(); return true }
                if (wifiJoinBtn.contains(x, y)) { onJoinWifi(); return true }
                if (wifiStartBtn.contains(x, y)) { onSelectModeAndOpenPreMatch(GameModeType.TWO_PLAYER_LOCAL); onStartMatch(); screen = AppScreen.IN_GAME; return true }
            }
            AppScreen.MAP_EDITOR, AppScreen.DESIGN_GALLERY -> return false
            AppScreen.PRE_MATCH -> {
                if (pickerPanel.isOpen) return pickerPanel.touchDown(x, y)
                return matchSetupView.touchDown(x, y)
            }
            AppScreen.SHOP -> {
                if (shopBackBtn.contains(x, y)) { screen = AppScreen.MAIN_MENU; mainMenuView.onEnter(); return true }
                if (shopPrevBtn.contains(x, y)) { onShopPrevChar(); return true }
                if (shopNextBtn.contains(x, y)) { onShopNextChar(); return true }
                if (shopActionBtn.contains(x, y)) { onShopUnlockOrEquip(); return true }
                if (shopIapNoAdsBtn.contains(x, y)) { onPurchaseProduct("remove_ads"); return true }
                if (shopIapPackSBtn.contains(x, y)) { onPurchaseProduct("coins_s"); return true }
                if (shopIapPackMBtn.contains(x, y)) { onPurchaseProduct("coins_m"); return true }
                if (shopIapPackLBtn.contains(x, y)) { onPurchaseProduct("coins_l"); return true }
            }
            AppScreen.SETTINGS -> {
                if (privacyVisible) { privacyVisible = false; return true }
                if (setBackBtn.contains(x, y)) { screen = AppScreen.MAIN_MENU; mainMenuView.onEnter(); return true }
                if (setSoundBtn.contains(x, y)) { saveManager.setSfxEnabled(!saveManager.isSfxEnabled()); onSettingsChanged(); return true }
                if (setMusicBtn.contains(x, y)) { saveManager.setMusicEnabled(!saveManager.isMusicEnabled()); onSettingsChanged(); return true }
                if (setVibBtn.contains(x, y)) { saveManager.setVibrationEnabled(!saveManager.isVibrationEnabled()); onSettingsChanged(); return true }
                if (setJoySizeBtn.contains(x, y)) {
                    val next = when {
                        saveManager.getJoystickScale() < 0.95f -> 1.0f
                        saveManager.getJoystickScale() < 1.1f -> 1.2f
                        else -> 0.85f
                    }
                    saveManager.setJoystickScale(next); onSettingsChanged(); return true
                }
                if (setJoyAlphaBtn.contains(x, y)) {
                    val next = when {
                        saveManager.getJoystickOpacity() < 0.45f -> 0.65f
                        saveManager.getJoystickOpacity() < 0.78f -> 0.85f
                        else -> 0.35f
                    }
                    saveManager.setJoystickOpacity(next); onSettingsChanged(); return true
                }
                if (setLeftHandBtn.contains(x, y)) { saveManager.setLeftHanded(!saveManager.isLeftHanded()); onSettingsChanged(); return true }
                if (setColorSafeBtn.contains(x, y)) { saveManager.setColorSafeBars(!saveManager.isColorSafeBars()); onSettingsChanged(); return true }
                if (setTextScaleBtn.contains(x, y)) {
                    val next = if (saveManager.getTextScale() < 1.1f) 1.25f else 1.0f
                    saveManager.setTextScale(next); onSettingsChanged(); return true
                }
                if (setFpsBtn.contains(x, y)) { saveManager.setShowFps(!saveManager.isShowFps()); onSettingsChanged(); return true }
                if (setRestoreBtn.contains(x, y)) { onRestorePurchases(); settingsNotice = "Restore requested..."; return true }
                if (setPrivacyBtn.contains(x, y)) { privacyVisible = true; return true }
                if (setResetBtn.contains(x, y)) {
                    if (!resetConfirmPending) {
                        resetConfirmPending = true
                        settingsNotice = "Tap Reset Progress again to confirm!"
                    } else {
                        resetConfirmPending = false
                        onResetProgress()
                        settingsNotice = "Progress Reset."
                    }
                    return true
                }
            }
            AppScreen.IN_GAME -> return false
        }
        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (screen == AppScreen.PRE_MATCH && pickerPanel.isOpen) {
            camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
            return pickerPanel.touchDragged(touchPoint.x, touchPoint.y)
        }
        return false
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (screen == AppScreen.MAIN_MENU) {
            camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
            return mainMenuView.touchUp(touchPoint.x, touchPoint.y)
        }
        if (screen == AppScreen.PRE_MATCH) {
            camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
            if (pickerPanel.isOpen) return pickerPanel.touchUp(touchPoint.x, touchPoint.y)
            return matchSetupView.touchUp(touchPoint.x, touchPoint.y, currentMode)
        }
        return false
    }

    fun render(
        sr: ShapeRenderer,
        stickmanRenderer: StickmanRenderer,
        mode: GameModeType,
        p1Char: CharacterDefinition,
        p2Char: CharacterDefinition,
        p1WpnName: String,
        p2WpnName: String,
        map: MapDefinition,
        difficulty: AiDifficulty,
        shopChar: CharacterDefinition,
        shopUnlocked: Boolean,
        shopEquipped: Boolean
    ) {
        currentMode = mode
        if (screen == AppScreen.MAIN_MENU) {
            mainMenuView.render(sr, camera)
            return
        }
        if (screen == AppScreen.PRE_MATCH) {
            matchSetupView.render(sr, camera, mode, p1Char, p2Char, p1WpnName, p2WpnName, map, difficulty)
            pickerPanel.render(sr, camera)
            return
        }

        val w = camera.viewportWidth
        val h = camera.viewportHeight
        val cx = safeL + (w - safeL - safeR) * 0.5f

        sr.projectionMatrix = camera.combined
        sr.begin(ShapeRenderer.ShapeType.Filled)
        sr.color = Color(0.07f, 0.09f, 0.14f, 1f)
        sr.rect(0f, 0f, w, h)

        when (screen) {
            AppScreen.SPLASH -> Unit
            AppScreen.MAIN_MENU -> {
                UiPrimitives.drawCartoonButton(sr, btn1v1, Color(0.18f, 0.58f, 0.88f, 1f))
                UiPrimitives.drawCartoonButton(sr, btn2p, Color(0.92f, 0.42f, 0.25f, 1f))
                UiPrimitives.drawCartoonButton(sr, btn3p4p, Color(0.24f, 0.68f, 0.48f, 1f))
                UiPrimitives.drawCartoonButton(sr, btnSurvival, Color(0.55f, 0.32f, 0.85f, 1f))
                UiPrimitives.drawCartoonButton(sr, btnSports, Color(0.18f, 0.62f, 0.72f, 1f))
                UiPrimitives.drawCartoonButton(sr, btnWifi, Color(0.38f, 0.42f, 0.62f, 1f))
                UiPrimitives.drawCartoonButton(sr, btnEditor, Color(0.65f, 0.42f, 0.22f, 1f))
                UiPrimitives.drawCartoonButton(sr, btnShop, Color(0.88f, 0.62f, 0.16f, 1f))
                UiPrimitives.drawCartoonButton(sr, btnSettings, Color(0.32f, 0.40f, 0.52f, 1f))
            }
            AppScreen.WIFI_LOBBY -> {
                UiPrimitives.drawCartoonButton(sr, wifiBackBtn, Color(0.30f, 0.36f, 0.46f, 1f))
                UiPrimitives.drawCartoonButton(sr, wifiHostBtn, Color(0.22f, 0.56f, 0.84f, 1f))
                UiPrimitives.drawCartoonButton(sr, wifiJoinBtn, Color(0.84f, 0.48f, 0.22f, 1f))
                UiPrimitives.drawCartoonButton(sr, wifiStartBtn, Color(0.20f, 0.72f, 0.42f, 1f))
            }
            AppScreen.MAP_EDITOR, AppScreen.DESIGN_GALLERY -> Unit
            AppScreen.PRE_MATCH -> {
                UiPrimitives.drawCartoonButton(sr, preBackBtn, Color(0.30f, 0.36f, 0.46f, 1f))
                UiPrimitives.drawCartoonButton(sr, preP1CharBtn, Color(p1Char.bodyColor.r * 0.65f, p1Char.bodyColor.g * 0.65f, p1Char.bodyColor.b * 0.65f, 1f))
                UiPrimitives.drawCartoonButton(sr, preP1WpnBtn, Color(0.22f, 0.34f, 0.50f, 1f))
                if (mode != GameModeType.SURVIVAL) {
                    UiPrimitives.drawCartoonButton(sr, preP2CharBtn, Color(p2Char.bodyColor.r * 0.65f, p2Char.bodyColor.g * 0.65f, p2Char.bodyColor.b * 0.65f, 1f))
                    UiPrimitives.drawCartoonButton(sr, preP2WpnBtn, Color(0.36f, 0.26f, 0.44f, 1f))
                }
                if (mode == GameModeType.TWO_PLAYER_LOCAL) {
                    UiPrimitives.drawCartoonButton(sr, preSwapBtn, Color(0.50f, 0.32f, 0.68f, 1f))
                } else if (mode == GameModeType.ONE_VS_AI) {
                    UiPrimitives.drawCartoonButton(sr, preDiffBtn, Color(0.75f, 0.45f, 0.18f, 1f))
                }
                UiPrimitives.drawMapMiniPreview(sr, map, preMapPreviewRect)
                UiPrimitives.drawCartoonButton(sr, preMapBtn, Color(0.22f, 0.28f, 0.38f, 1f))
                UiPrimitives.drawCartoonButton(sr, preStartBtn, Color(0.20f, 0.72f, 0.42f, 1f))
            }
            AppScreen.SHOP -> {
                stickmanRenderer.renderIdlePreview(sr, cx, safeB + (h - safeT - safeB) * 0.55f, 64f * uiScale, shopChar, previewTime)
                UiPrimitives.drawCartoonButton(sr, shopBackBtn, Color(0.30f, 0.36f, 0.46f, 1f))
                UiPrimitives.drawCartoonButton(sr, shopPrevBtn, Color(0.24f, 0.32f, 0.44f, 1f))
                UiPrimitives.drawCartoonButton(sr, shopNextBtn, Color(0.24f, 0.32f, 0.44f, 1f))
                val actColor = when {
                    shopEquipped -> Color(0.20f, 0.62f, 0.38f, 1f)
                    shopUnlocked -> Color(0.20f, 0.56f, 0.86f, 1f)
                    saveManager.getCoins() >= shopChar.unlockCost -> Color(0.86f, 0.58f, 0.14f, 1f)
                    else -> Color(0.35f, 0.25f, 0.25f, 1f)
                }
                UiPrimitives.drawCartoonButton(sr, shopActionBtn, actColor)
                UiPrimitives.drawCartoonButton(sr, shopIapNoAdsBtn, if (saveManager.isAdsRemoved()) Color(0.22f, 0.45f, 0.30f, 1f) else Color(0.65f, 0.28f, 0.72f, 1f))
                UiPrimitives.drawCartoonButton(sr, shopIapPackSBtn, Color(0.24f, 0.46f, 0.68f, 1f))
                UiPrimitives.drawCartoonButton(sr, shopIapPackMBtn, Color(0.24f, 0.46f, 0.68f, 1f))
                UiPrimitives.drawCartoonButton(sr, shopIapPackLBtn, Color(0.24f, 0.46f, 0.68f, 1f))
            }
            AppScreen.SETTINGS -> {
                UiPrimitives.drawCartoonButton(sr, setBackBtn, Color(0.30f, 0.36f, 0.46f, 1f))
                listOf(setSoundBtn, setMusicBtn, setVibBtn, setJoySizeBtn, setJoyAlphaBtn, setTextScaleBtn, setLeftHandBtn, setColorSafeBtn, setFpsBtn, setRestoreBtn, setPrivacyBtn).forEach {
                    UiPrimitives.drawCartoonButton(sr, it, Color(0.22f, 0.28f, 0.38f, 1f))
                }
                UiPrimitives.drawCartoonButton(sr, setResetBtn, Color(0.75f, 0.24f, 0.24f, 1f))
                if (privacyVisible) {
                    val modal = Rectangle(cx - 220f * uiScale, h * 0.5f - 80f * uiScale, 440f * uiScale, 160f * uiScale)
                    UiPrimitives.drawCartoonPanel(sr, modal, Color(0.10f, 0.13f, 0.20f, 0.98f), Color(0.45f, 0.72f, 1f, 1f))
                }
            }
            AppScreen.IN_GAME -> Unit
        }
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        font.color = Color.WHITE
        when (screen) {
            AppScreen.SPLASH -> {
                titleFont.color = Color(1f, 0.86f, 0.28f, 1f)
                titleFont.draw(batch, "STICK CLASH ARENA", cx - 175f * uiScale, h * 0.54f)
                font.draw(batch, "Tap anywhere to continue", cx - 95f * uiScale, h * 0.38f)
            }
            AppScreen.MAIN_MENU -> {
                titleFont.color = Color(1f, 0.86f, 0.28f, 1f)
                titleFont.draw(batch, "STICK CLASH ARENA", cx - 175f * uiScale, h - safeT - 28f * uiScale)
                font.color = Color(1f, 0.88f, 0.3f, 1f)
                font.draw(batch, "Lv.${saveManager.getPlayerLevel()}  |  Coins: ${saveManager.getCoins()}", w - safeR - 210f * uiScale, h - safeT - 20f * uiScale)
                font.color = Color.WHITE
                drawCentered(btn1v1, "1v1 vs AI")
                drawCentered(btn2p, "2P Local")
                drawCentered(btn3p4p, "3P / 4P Local")
                drawCentered(btnSurvival, "Survival Horde")
                drawCentered(btnSports, "Football / Hoops")
                drawCentered(btnWifi, "WiFi LAN (Beta)")
                drawCentered(btnEditor, "Map Editor")
                drawCentered(btnShop, "Shop")
                drawCentered(btnSettings, "Settings")
                settingsNotice?.let {
                    font.color = Color(1f, 0.72f, 0.28f, 1f)
                    font.draw(batch, it, cx - 180f * uiScale, safeB + 22f * uiScale)
                }
            }
            AppScreen.WIFI_LOBBY -> {
                titleFont.color = Color.WHITE
                titleFont.draw(batch, "WIFI LAN (BETA)", cx - 120f * uiScale, h - safeT - 24f * uiScale)
                drawCentered(wifiBackBtn, "Back")
                drawCentered(wifiHostBtn, "Host Room")
                drawCentered(wifiJoinBtn, "Join Localhost")
                drawCentered(wifiStartBtn, "Start Match")
                font.color = Color(0.75f, 0.92f, 1f, 1f)
                font.draw(batch, "Status: ${wifiStatusProvider()}", cx - 120f * uiScale, safeB + 115f * uiScale)
            }
            AppScreen.MAP_EDITOR, AppScreen.DESIGN_GALLERY -> Unit
            AppScreen.PRE_MATCH -> {
                titleFont.color = Color.WHITE
                titleFont.draw(batch, mode.label().removePrefix("Mode: "), cx - 70f * uiScale, h - safeT - 16f * uiScale)
                drawCentered(preBackBtn, "Back")
                drawCentered(preP1CharBtn, "P1: ${p1Char.name}")
                drawCentered(preP1WpnBtn, "Wpn: $p1WpnName")
                if (mode != GameModeType.SURVIVAL) {
                    val tag = if (mode == GameModeType.TWO_PLAYER_LOCAL) "P2" else "AI"
                    drawCentered(preP2CharBtn, "$tag: ${p2Char.name}")
                    drawCentered(preP2WpnBtn, "Wpn: $p2WpnName")
                }
                if (mode == GameModeType.TWO_PLAYER_LOCAL) drawCentered(preSwapBtn, "Swap Sides")
                else if (mode == GameModeType.ONE_VS_AI) drawCentered(preDiffBtn, "AI: ${difficulty.name}")
                drawCentered(preMapBtn, "Map: ${map.name}")
                drawCentered(preStartBtn, "START")
            }
            AppScreen.SHOP -> {
                titleFont.color = shopChar.bodyColor
                titleFont.draw(batch, shopChar.name, cx - shopChar.name.length * 9f * uiScale, h - safeT - 20f * uiScale)
                font.color = Color(1f, 0.88f, 0.3f, 1f)
                font.draw(batch, "Coins: ${saveManager.getCoins()}", w - safeR - 135f * uiScale, h - safeT - 24f * uiScale)
                font.color = Color.WHITE
                drawCentered(shopBackBtn, "Back")
                drawCentered(shopPrevBtn, "< Prev")
                drawCentered(shopNextBtn, "Next >")
                font.draw(batch, "Perk: ${shopChar.statSummary}", cx - 95f * uiScale, safeB + 92f * uiScale)
                val act = when {
                    shopEquipped -> "EQUIPPED"
                    shopUnlocked -> "EQUIP"
                    else -> "UNLOCK (${shopChar.unlockCost})"
                }
                drawCentered(shopActionBtn, act)
                drawCentered(shopIapNoAdsBtn, if (saveManager.isAdsRemoved()) "Ads Off" else "No Ads $2.99")
                drawCentered(shopIapPackSBtn, "+500 $0.99")
                drawCentered(shopIapPackMBtn, "+1800 $2.99")
                drawCentered(shopIapPackLBtn, "+4000 $4.99")
            }
            AppScreen.SETTINGS -> {
                titleFont.color = Color.WHITE
                titleFont.draw(batch, "SETTINGS", cx - 75f * uiScale, h - safeT - 16f * uiScale)
                drawCentered(setBackBtn, "Back")
                drawCentered(setSoundBtn, "Sound: ${onOff(saveManager.isSfxEnabled())}")
                drawCentered(setMusicBtn, "Music: ${onOff(saveManager.isMusicEnabled())}")
                drawCentered(setVibBtn, "Vibration: ${onOff(saveManager.isVibrationEnabled())}")
                val sizeLbl = when {
                    saveManager.getJoystickScale() < 0.95f -> "Small"
                    saveManager.getJoystickScale() < 1.1f -> "Medium"
                    else -> "Large"
                }
                drawCentered(setJoySizeBtn, "Joystick Size: $sizeLbl")
                drawCentered(setJoyAlphaBtn, "Opacity: ${(saveManager.getJoystickOpacity() * 100).toInt()}%")
                drawCentered(setLeftHandBtn, "Left-Handed: ${onOff(saveManager.isLeftHanded())}")
                drawCentered(setColorSafeBtn, "Color-Safe HP: ${onOff(saveManager.isColorSafeBars())}")
                drawCentered(setTextScaleBtn, "Text Scale: ${if (saveManager.getTextScale() > 1.1f) "Large" else "Normal"}")
                drawCentered(setFpsBtn, "Show FPS: ${onOff(saveManager.isShowFps())}")
                drawCentered(setRestoreBtn, "Restore Purchases")
                drawCentered(setPrivacyBtn, "Privacy Policy")
                drawCentered(setResetBtn, if (resetConfirmPending) "Confirm Reset?" else "Reset Progress")
                settingsNotice?.let {
                    font.color = Color(1f, 0.88f, 0.3f, 1f)
                    font.draw(batch, it, cx - 120f * uiScale, safeB + 26f * uiScale)
                }
                if (privacyVisible) {
                    font.color = Color.WHITE
                    font.draw(batch, "Offline game. Zero personal data collected.", cx - 165f * uiScale, h * 0.5f + 22f * uiScale)
                    font.draw(batch, "Tap anywhere to close.", cx - 85f * uiScale, h * 0.5f - 22f * uiScale)
                }
            }
            AppScreen.IN_GAME -> Unit
        }
        batch.end()
    }

    private fun onOff(v: Boolean): String = if (v) "ON" else "OFF"

    private fun drawCentered(r: Rectangle, text: String) {
        font.draw(batch, text, r.x + r.width * 0.5f - text.length * 4.4f * uiScale, r.y + r.height * 0.62f)
    }

    fun dispose() {
        mainMenuView.dispose()
        matchSetupView.dispose()
        pickerPanel.dispose()
        batch.dispose()
        font.dispose()
        titleFont.dispose()
    }
}
