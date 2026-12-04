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
import com.stickclasharena.characters.FighterController
import com.stickclasharena.characters.StickmanRenderer
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.core.InputSource
import com.stickclasharena.core.MatchPhase
import com.stickclasharena.core.MatchStateMachine
import com.stickclasharena.data.BalanceConfig
import com.stickclasharena.data.CharacterDefinition
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.modes.SurvivalMode
import com.stickclasharena.modes.SurvivalState
import kotlin.math.ceil
import kotlin.math.max

/**
 * Manages 1P and 2P Local split-screen touch clusters, safe-area-aware Top HUD,
 * Pre-Match setup overlay (character/weapon/map + Swap Sides), Pause, and Result screens.
 */
class TouchControlsOverlay(
    private val balance: BalanceConfig,
    private val onToggleDebug: () -> Unit,
    private val onPause: () -> Unit,
    private val onResume: () -> Unit,
    private val onRestartMatch: () -> Unit,
    private val onOpenPreMatch: () -> Unit,
    private val onStartMatch: () -> Unit,
    private val onToggleMode: () -> Unit,
    private val onSwapSides: () -> Unit,
    private val onCycleP1Char: () -> Unit,
    private val onCycleP2Char: () -> Unit,
    private val onChangeMap: () -> Unit,
    private val onCycleDifficulty: () -> Unit,
    private val onCycleP1Weapon: () -> Unit,
    private val onCycleP2Weapon: () -> Unit,
    private val onSelectBuff: (Int) -> Unit,
    private val onOpenShop: () -> Unit,
    private val onCloseShop: () -> Unit,
    private val onShopPrevChar: () -> Unit,
    private val onShopNextChar: () -> Unit,
    private val onShopUnlockOrEquip: () -> Unit,
    private val onDoubleCoinsAd: () -> Unit,
    private val onSurvivalReviveAd: () -> Unit,
    private val onSelectMapAndPlay: (Int) -> Unit = { _ -> onRestartMatch() }
) : InputAdapter() {

    private val camera = OrthographicCamera()
    private val batch = SpriteBatch()
    private val font = BitmapFont().apply { data.setScale(1.25f) }
    private val timerFont = BitmapFont().apply { data.setScale(2.0f) }
    private val bannerFont = BitmapFont().apply { data.setScale(2.4f) }
    private val scoreFont = BitmapFont().apply { data.setScale(2.2f) }
    private val touchPoint = Vector3()

    val matchHudView = MatchHudView()

    // Debug frame-time ring buffer (120 frames, zero allocations)
    private val frameTimesMs = FloatArray(120)
    private var frameTimeHead = 0
    var lastPhysicsStepMs = 0f
    var lastDrawCalls = 0

    // Floating +coin pool
    private class CoinFloatSlot {
        var active = false; var x = 0f; var y = 0f; var life = 0f; var text = ""
    }
    private val coinFloats = Array(8) { CoinFloatSlot() }

    fun spawnFloatingCoin(amount: Int) {
        val slot = coinFloats.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = camera.viewportWidth * 0.5f - 30f * density
        slot.y = camera.viewportHeight * 0.55f
        slot.life = 1.1f
        slot.text = "+$amount"
    }

    fun recordFrameTime(deltaSeconds: Float, physicsMs: Float, drawCalls: Int) {
        matchHudView.update(deltaSeconds, currentPhase)
        frameTimesMs[frameTimeHead] = (deltaSeconds * 1000f).coerceIn(0f, 50f)
        frameTimeHead = (frameTimeHead + 1) % frameTimesMs.size
        lastPhysicsStepMs = physicsMs
        lastDrawCalls = drawCalls
        for (cf in coinFloats) {
            if (!cf.active) continue
            cf.life -= deltaSeconds
            cf.y += 42f * density * deltaSeconds
            if (cf.life <= 0f) cf.active = false
        }
    }

    private var density = 1f
    private var safeLeft = 0f
    private var safeRight = 0f
    private var safeTop = 0f
    private var safeBottom = 0f

    val p1Cluster = TouchCluster(balance.controls, mirrored = false, Color(0f, 0.9f, 1f, 1f))
    val p2Cluster = TouchCluster(balance.controls, mirrored = true, Color(1f, 0.35f, 0.35f, 1f))

    val p1InputSource: InputSource = p1Cluster
    val p2InputSource: InputSource = p2Cluster

    var twoPlayerMode: Boolean = false
        set(value) {
            field = value
            relayoutClusters()
        }
    var survivalModeEnabled: Boolean = false
    var modeLabelText: String = "Mode: 2P Local"
    var inPreMatch: Boolean = false
    var inShop: Boolean = false
    var debugEnabled: Boolean = false
    var showFpsEnabled: Boolean = false
    var leftHandedEnabled: Boolean = false
    var colorSafeBarsEnabled: Boolean = false
    var showHealthBarsEnabled: Boolean = true
    var joystickScaleSetting: Float = 1.0f
    private var previewTime: Float = 0f
    var currentPhase: MatchPhase = MatchPhase.INTRO
    var currentSurvivalState: SurvivalState = SurvivalState.FIGHTING

    // Top HUD & Debug row
    private val pauseBtn = Rectangle()
    private val diffBtn = Rectangle()
    private val p1WpnBtn = Rectangle()
    private val p2WpnBtn = Rectangle()
    private val mapBtn = Rectangle()
    private val debugBtn = Rectangle()

    // Pause Overlay buttons
    private val resumeBtn = Rectangle()
    private val restartBtn = Rectangle()
    private val quitBtn = Rectangle()

    // Result Overlay buttons
    private val rematchBtn = Rectangle()
    private val changeMapBtn = Rectangle()
    private val menuBtn = Rectangle()
    private val rewardAdBtn = Rectangle()
    var doubleCoinsClaimed: Boolean = false
    var survivalReviveAvailable: Boolean = false

    // Pre-Match Setup Overlay buttons
    private val modeBtn = Rectangle()
    private val preP1CharBtn = Rectangle()
    private val preP2CharBtn = Rectangle()
    private val preP1WpnBtn = Rectangle()
    private val preP2WpnBtn = Rectangle()
    private val preMapBtn = Rectangle()
    private val swapSidesBtn = Rectangle()
    private val startMatchBtn = Rectangle()
    private val openShopBtn = Rectangle()

    // Shop / Character Select buttons
    private val shopPrevBtn = Rectangle()
    private val shopNextBtn = Rectangle()
    private val shopActionBtn = Rectangle()
    private val shopBackBtn = Rectangle()

    // Survival Buff cards
    private val buffBtns = listOf(Rectangle(), Rectangle(), Rectangle())

    fun resize(width: Int, height: Int) {
        camera.setToOrtho(false, width.toFloat(), height.toFloat())
        camera.update()
        density = max(1f, Gdx.graphics.density)
        safeLeft = Gdx.graphics.safeInsetLeft.toFloat()
        safeRight = Gdx.graphics.safeInsetRight.toFloat()
        safeTop = Gdx.graphics.safeInsetTop.toFloat()
        safeBottom = Gdx.graphics.safeInsetBottom.toFloat()

        relayoutClusters()
        matchHudView.resize(width, height, safeLeft, safeRight, safeTop, safeBottom)

        val pauseSize = 48f * density
        pauseBtn.set(width - safeRight - 14f * density - pauseSize, height - safeTop - 12f * density - pauseSize, pauseSize, pauseSize)

        val btnH = 28f * density
        val rowY = height - safeTop - 74f * density
        val gap = 6f * density
        val w1 = 104f * density
        val w2 = 122f * density
        val w3 = 122f * density
        val w4 = 140f * density
        val w5 = 72f * density
        val totalW = w1 + w2 + w3 + w4 + w5 + gap * 4
        var sx = (width - totalW) * 0.5f
        diffBtn.set(sx, rowY, w1, btnH); sx += w1 + gap
        p1WpnBtn.set(sx, rowY, w2, btnH); sx += w2 + gap
        p2WpnBtn.set(sx, rowY, w3, btnH); sx += w3 + gap
        mapBtn.set(sx, rowY, w4, btnH); sx += w4 + gap
        debugBtn.set(sx, rowY, w5, btnH)

        val modalW = 200f * density
        val modalH = 48f * density
        val cx = width * 0.5f - modalW * 0.5f
        val cy = height * 0.5f
        resumeBtn.set(cx, cy + 20f * density, modalW, modalH)
        restartBtn.set(cx, cy - 40f * density, modalW, modalH)
        quitBtn.set(cx, cy - 100f * density, modalW, modalH)

        val resW = 155f * density
        val resGap = 14f * density
        val resTotal = resW * 3 + resGap * 2
        var rx = width * 0.5f - resTotal * 0.5f
        val ry = height * 0.30f
        rematchBtn.set(rx, ry, resW, modalH); rx += resW + resGap
        changeMapBtn.set(rx, ry, resW, modalH); rx += resW + resGap
        menuBtn.set(rx, ry, resW, modalH)
        rewardAdBtn.set(width * 0.5f - 105f * density, ry - 58f * density, 210f * density, 42f * density)

        // Pre-match layout
        val colW = 210f * density
        val rowH = 44f * density
        val leftColX = width * 0.25f - colW * 0.5f
        val rightColX = width * 0.75f - colW * 0.5f
        val midX = width * 0.5f - 95f * density
        modeBtn.set(midX, height - safeTop - 105f * density, 190f * density, rowH)

        preP1CharBtn.set(leftColX, height * 0.54f, colW, rowH)
        preP1WpnBtn.set(leftColX, height * 0.40f, colW, rowH)
        preP2CharBtn.set(rightColX, height * 0.54f, colW, rowH)
        preP2WpnBtn.set(rightColX, height * 0.40f, colW, rowH)

        swapSidesBtn.set(width * 0.5f - 85f * density, height * 0.47f, 170f * density, rowH)
        preMapBtn.set(width * 0.5f - 135f * density, height * 0.24f, 270f * density, rowH)
        startMatchBtn.set(width * 0.5f - 110f * density, safeBottom + 24f * density, 220f * density, 50f * density)
        openShopBtn.set(width - safeRight - 175f * density, height - safeTop - 58f * density, 160f * density, 40f * density)

        shopPrevBtn.set(width * 0.22f - 60f * density, height * 0.45f, 120f * density, 48f * density)
        shopNextBtn.set(width * 0.78f - 60f * density, height * 0.45f, 120f * density, 48f * density)
        shopActionBtn.set(width * 0.5f - 125f * density, safeBottom + 86f * density, 250f * density, 48f * density)
        shopBackBtn.set(safeLeft + 18f * density, height - safeTop - 58f * density, 110f * density, 40f * density)

        val buffW = 165f * density
        val buffH = 72f * density
        val buffGap = 16f * density
        var bx = width * 0.5f - (buffW * 3 + buffGap * 2) * 0.5f
        val by = height * 0.44f
        for (b in buffBtns) {
            b.set(bx, by, buffW, buffH)
            bx += buffW + buffGap
        }
    }

    fun applySettings(
        joyScale: Float,
        joyOpacity: Float,
        leftHanded: Boolean,
        showFps: Boolean,
        textScale: Float = 1.0f,
        colorSafeBars: Boolean = false
    ) {
        joystickScaleSetting = joyScale
        leftHandedEnabled = leftHanded
        showFpsEnabled = showFps
        colorSafeBarsEnabled = colorSafeBars
        font.data.setScale(1.25f * textScale)
        p1Cluster.opacity = joyOpacity
        p2Cluster.opacity = joyOpacity
        relayoutClusters()
    }

    private fun relayoutClusters() {
        val w = camera.viewportWidth
        if (w <= 0f) return
        if (twoPlayerMode) {
            p1Cluster.mirrored = false
            p2Cluster.mirrored = true
            val halfW = w * 0.5f
            val s = balance.controls.twoPlayerScale * joystickScaleSetting
            p1Cluster.layout(safeLeft, halfW, safeBottom, s, density)
            p2Cluster.layout(halfW, w - safeRight, safeBottom, s, density)
        } else {
            p1Cluster.mirrored = leftHandedEnabled
            p1Cluster.layout(safeLeft, w - safeRight, safeBottom, joystickScaleSetting, density)
        }
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
        val x = touchPoint.x
        val y = touchPoint.y

        if (inShop) {
            if (shopPrevBtn.contains(x, y)) { onShopPrevChar(); return true }
            if (shopNextBtn.contains(x, y)) { onShopNextChar(); return true }
            if (shopActionBtn.contains(x, y)) { onShopUnlockOrEquip(); return true }
            if (shopBackBtn.contains(x, y)) { onCloseShop(); return true }
            return true
        }

        if (inPreMatch) {
            if (openShopBtn.contains(x, y)) { onOpenShop(); return true }
            if (modeBtn.contains(x, y)) { onToggleMode(); return true }
            if (preP1CharBtn.contains(x, y)) { onCycleP1Char(); return true }
            if (!survivalModeEnabled && preP2CharBtn.contains(x, y)) { onCycleP2Char(); return true }
            if (preP1WpnBtn.contains(x, y)) { onCycleP1Weapon(); return true }
            if (!survivalModeEnabled && preP2WpnBtn.contains(x, y)) { onCycleP2Weapon(); return true }
            if (!survivalModeEnabled && swapSidesBtn.contains(x, y)) { onSwapSides(); return true }
            if (preMapBtn.contains(x, y)) { onChangeMap(); return true }
            if (startMatchBtn.contains(x, y)) { onStartMatch(); return true }
            return true
        }

        if (survivalModeEnabled) {
            if (currentSurvivalState == SurvivalState.PAUSED) {
                if (resumeBtn.contains(x, y)) { onResume(); return true }
                if (restartBtn.contains(x, y)) { onRestartMatch(); return true }
                if (quitBtn.contains(x, y)) { onOpenPreMatch(); return true }
                return true
            }
            if (currentSurvivalState == SurvivalState.BUFF_SELECT) {
                buffBtns.forEachIndexed { idx, rect ->
                    if (rect.contains(x, y)) { onSelectBuff(idx); return true }
                }
                return true
            }
            if (currentSurvivalState == SurvivalState.GAME_OVER) {
                if (survivalReviveAvailable && rewardAdBtn.contains(x, y)) { onSurvivalReviveAd(); return true }
                if (!doubleCoinsClaimed && rewardAdBtn.contains(x, y)) { onDoubleCoinsAd(); return true }
                if (rematchBtn.contains(x, y)) { onRestartMatch(); return true }
                if (changeMapBtn.contains(x, y)) { onChangeMap(); return true }
                if (menuBtn.contains(x, y)) { onOpenPreMatch(); return true }
                return true
            }
        }

        if (currentPhase == MatchPhase.PAUSED) {
            if (resumeBtn.contains(x, y)) { onResume(); return true }
            if (restartBtn.contains(x, y)) { onRestartMatch(); return true }
            if (quitBtn.contains(x, y)) { onOpenPreMatch(); return true }
            return true
        }

        if (currentPhase == MatchPhase.MATCH_END) {
            if (!twoPlayerMode && !doubleCoinsClaimed && matchHudView.resultAdBtn.bounds.contains(x, y)) {
                onDoubleCoinsAd(); return true
            }
            if (matchHudView.resultMenuBtn.bounds.contains(x, y)) {
                onOpenPreMatch(); return true
            }
            for (i in 0 until 3) {
                if (matchHudView.playButtons[i].bounds.contains(x, y) || matchHudView.cardRects[i].contains(x, y)) {
                    onSelectMapAndPlay(i - 1) // -1 = prev, 0 = current, +1 = next
                    return true
                }
            }
            return true
        }

        val pad = 14f * density
        val hudPauseHit = matchHudView.pauseBtnBounds.let {
            x >= it.x - pad && x <= it.x + it.width + pad && y >= it.y - pad && y <= it.y + it.height + pad
        }
        if (hudPauseHit || pauseBtn.contains(x, y)) { onPause(); return true }
        if (!survivalModeEnabled && !twoPlayerMode && diffBtn.contains(x, y)) { onCycleDifficulty(); return true }
        if (p1WpnBtn.contains(x, y)) { onCycleP1Weapon(); return true }
        if (!survivalModeEnabled && p2WpnBtn.contains(x, y)) { onCycleP2Weapon(); return true }
        if (mapBtn.contains(x, y)) { onChangeMap(); return true }
        if (debugBtn.contains(x, y)) { onToggleDebug(); return true }

        return if (twoPlayerMode) {
            val halfW = camera.viewportWidth * 0.5f
            if (x < halfW) {
                p1Cluster.onTouchDown(x, y, pointer)
            } else {
                p2Cluster.onTouchDown(x, y, pointer)
            }
        } else {
            p1Cluster.onTouchDown(x, y, pointer)
        }
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
        val x = touchPoint.x
        val y = touchPoint.y
        return if (twoPlayerMode) {
            p1Cluster.onTouchDragged(x, y, pointer) || p2Cluster.onTouchDragged(x, y, pointer)
        } else {
            p1Cluster.onTouchDragged(x, y, pointer)
        }
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        return if (twoPlayerMode) {
            p1Cluster.onTouchUp(pointer) || p2Cluster.onTouchUp(pointer)
        } else {
            p1Cluster.onTouchUp(pointer)
        }
    }

    fun render(
        shapeRenderer: ShapeRenderer,
        match: MatchStateMachine,
        p1: FighterController,
        p2: FighterController,
        p1Hurtbox: HurtboxComponent,
        p2Hurtbox: HurtboxComponent,
        p1CharName: String,
        p2CharName: String,
        p1Color: Color,
        p2Color: Color,
        difficultyLabel: String,
        mapName: String,
        coinsEarned: Int,
        playerLevel: Int = 1,
        playerCoins: Int = 0,
        p1ScreenX: Float = camera.viewportWidth * 0.35f,
        p1ScreenY: Float = camera.viewportHeight * 0.58f,
        p2ScreenX: Float = camera.viewportWidth * 0.65f,
        p2ScreenY: Float = camera.viewportHeight * 0.58f,
        prevMap: MapDefinition? = null,
        currMap: MapDefinition? = null,
        nextMap: MapDefinition? = null
    ) {
        currentPhase = match.phase
        val w = camera.viewportWidth
        val h = camera.viewportHeight

        shapeRenderer.projectionMatrix = camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        if (inPreMatch) {
            renderPreMatchShapes(shapeRenderer, w, h, p1Color, p2Color)
            shapeRenderer.end()
            renderPreMatchText(w, h, p1CharName, p2CharName, p1.weapon.definition.name, p2.weapon.definition.name, mapName)
            return
        }

        if (twoPlayerMode) {
            shapeRenderer.color = Color(1f, 1f, 1f, balance.controls.twoPlayerDividerAlpha)
            shapeRenderer.rect(w * 0.5f - 1.5f, 0f, 3f, h * 0.45f)
            p1Cluster.renderShapes(shapeRenderer, p1)
            p2Cluster.renderShapes(shapeRenderer, p2)
        } else {
            p1Cluster.renderShapes(shapeRenderer, p1)
        }

        val barY = h - safeTop - 16f * density - 18f * density
        val padL = safeLeft + 16f * density

        if (match.phase == MatchPhase.PAUSED) {
            shapeRenderer.color = Color(0.03f, 0.04f, 0.06f, 0.72f)
            shapeRenderer.rect(0f, 0f, w, h)
            UiPrimitives.drawCartoonButton(shapeRenderer, resumeBtn, Color(0.20f, 0.52f, 0.82f, 1f))
            UiPrimitives.drawCartoonButton(shapeRenderer, restartBtn, Color(0.28f, 0.34f, 0.44f, 1f))
            UiPrimitives.drawCartoonButton(shapeRenderer, quitBtn, Color(0.65f, 0.25f, 0.28f, 1f))
        }
        if (debugEnabled || showFpsEnabled) {
            // Frame time graph + physics step + draw calls
            val gx = padL
            val gy = barY - 76f * density
            val gw = 160f * density
            val gh = 38f * density
            shapeRenderer.color = Color(0.05f, 0.07f, 0.11f, 0.80f)
            shapeRenderer.rect(gx, gy, gw, gh)
            // 16.67ms 60fps reference line
            shapeRenderer.color = Color(0.25f, 0.90f, 0.45f, 0.65f)
            shapeRenderer.rect(gx, gy + (16.67f / 33.3f) * gh, gw, 1.5f)
            val barStep = gw / frameTimesMs.size
            for (i in frameTimesMs.indices) {
                val ms = frameTimesMs[(frameTimeHead + i) % frameTimesMs.size]
                val barH = ((ms / 33.3f) * gh).coerceIn(1f, gh)
                shapeRenderer.color = if (ms <= 17.5f) Color(0.3f, 0.9f, 0.5f, 0.9f) else Color(1f, 0.35f, 0.3f, 0.9f)
                shapeRenderer.rect(gx + i * barStep, gy, barStep.coerceAtLeast(1f), barH)
            }
        }
        shapeRenderer.end()

        // Rebuilt HUD (pause top-left, colored round score top-center, Lv + coins top-right, floating HP bars)
        matchHudView.renderHud(
            sr = shapeRenderer,
            camera = camera,
            match = match,
            p1Hurtbox = p1Hurtbox,
            p2Hurtbox = p2Hurtbox,
            p1BarX = p1ScreenX,
            p1BarY = p1ScreenY,
            p2BarX = p2ScreenX,
            p2BarY = p2ScreenY,
            level = playerLevel,
            coins = playerCoins,
            colorSafe = colorSafeBarsEnabled,
            showHealthBars = showHealthBarsEnabled
        )

        if (match.phase == MatchPhase.MATCH_END && prevMap != null && currMap != null && nextMap != null) {
            matchHudView.renderResultOverlay(
                sr = shapeRenderer,
                camera = camera,
                match = match,
                twoPlayerMode = twoPlayerMode,
                coinsEarned = coinsEarned,
                doubleCoinsClaimed = doubleCoinsClaimed,
                prevMap = prevMap,
                currMap = currMap,
                nextMap = nextMap
            )
        }

        batch.projectionMatrix = camera.combined
        batch.begin()
        font.color = Color.WHITE
        p1Cluster.renderLabels(batch, font, p1, density)
        if (twoPlayerMode) p2Cluster.renderLabels(batch, font, p2, density)

        if (debugEnabled || showFpsEnabled) {
            font.color = Color(0.45f, 1f, 0.55f, 1f)
            font.draw(
                batch,
                "FPS:${Gdx.graphics.framesPerSecond} Phys:${String.format("%.2f", lastPhysicsStepMs)}ms DC:$lastDrawCalls",
                padL,
                barY - 82f * density
            )
        }

        // Floating +coin text
        for (cf in coinFloats) {
            if (!cf.active) continue
            font.setColor(1f, 0.88f, 0.25f, (cf.life / 1.1f).coerceIn(0f, 1f))
            font.draw(batch, cf.text, cf.x, cf.y)
        }

        match.bannerText?.let { banner ->
            if (banner == "GO!" && match.fightBannerTimer > 0f) {
                val p = 1f - (match.fightBannerTimer / match.fightBannerDuration).coerceIn(0f, 1f)
                val bounceScale = (2.6f + kotlin.math.sin(p * kotlin.math.PI.toFloat()) * 1.4f)
                bannerFont.data.setScale(bounceScale)
                bannerFont.setColor(1f, 0.9f, 0.2f, (1f - p * 0.85f).coerceIn(0f, 1f))
            } else {
                bannerFont.data.setScale(2.4f)
                bannerFont.color = Color(1f, 0.9f, 0.25f, 1f)
            }
            bannerFont.draw(batch, banner, w * 0.5f - banner.length * 10f * density, h * 0.62f)
            bannerFont.data.setScale(2.4f)
        }

        if (match.phase == MatchPhase.PAUSED) {
            bannerFont.color = Color.WHITE
            bannerFont.draw(batch, "PAUSED", w * 0.5f - 75f * density, h * 0.72f)
            font.color = Color.WHITE
            font.draw(batch, "Resume", resumeBtn.x + 62f * density, resumeBtn.y + 30f * density)
            font.draw(batch, "Restart", restartBtn.x + 62f * density, restartBtn.y + 30f * density)
            font.draw(batch, "Menu", quitBtn.x + 70f * density, quitBtn.y + 30f * density)
        }

        batch.end()
    }

    private fun renderPreMatchShapes(sr: ShapeRenderer, w: Float, h: Float, p1Color: Color, p2Color: Color) {
        sr.color = Color(0.05f, 0.06f, 0.09f, 0.88f)
        sr.rect(0f, 0f, w, h)

        sr.color = Color(0.22f, 0.34f, 0.52f, 0.95f)
        sr.rect(modeBtn.x, modeBtn.y, modeBtn.width, modeBtn.height)

        sr.color = Color(p1Color.r * 0.45f, p1Color.g * 0.45f, p1Color.b * 0.45f, 0.95f)
        sr.rect(preP1CharBtn.x, preP1CharBtn.y, preP1CharBtn.width, preP1CharBtn.height)
        sr.rect(preP1WpnBtn.x, preP1WpnBtn.y, preP1WpnBtn.width, preP1WpnBtn.height)

        sr.color = Color(p2Color.r * 0.45f, p2Color.g * 0.45f, p2Color.b * 0.45f, 0.95f)
        sr.rect(preP2CharBtn.x, preP2CharBtn.y, preP2CharBtn.width, preP2CharBtn.height)
        sr.rect(preP2WpnBtn.x, preP2WpnBtn.y, preP2WpnBtn.width, preP2WpnBtn.height)

        sr.color = Color(0.32f, 0.28f, 0.48f, 0.95f)
        sr.rect(swapSidesBtn.x, swapSidesBtn.y, swapSidesBtn.width, swapSidesBtn.height)

        sr.color = Color(0.20f, 0.25f, 0.35f, 0.95f)
        sr.rect(preMapBtn.x, preMapBtn.y, preMapBtn.width, preMapBtn.height)

        sr.color = Color(0.20f, 0.68f, 0.42f, 0.98f)
        sr.rect(startMatchBtn.x, startMatchBtn.y, startMatchBtn.width, startMatchBtn.height)

        sr.color = Color(0.75f, 0.52f, 0.14f, 0.95f)
        sr.rect(openShopBtn.x, openShopBtn.y, openShopBtn.width, openShopBtn.height)
    }

    fun renderShop(
        sr: ShapeRenderer,
        stickmanRenderer: StickmanRenderer,
        dt: Float,
        character: CharacterDefinition,
        unlocked: Boolean,
        equipped: Boolean,
        coins: Int
    ) {
        previewTime += dt
        val w = camera.viewportWidth
        val h = camera.viewportHeight

        sr.projectionMatrix = camera.combined
        sr.begin(ShapeRenderer.ShapeType.Filled)
        sr.color = Color(0.05f, 0.06f, 0.10f, 0.94f)
        sr.rect(0f, 0f, w, h)

        stickmanRenderer.renderIdlePreview(sr, w * 0.5f, h * 0.56f, 68f * density, character, previewTime)

        sr.color = Color(0.22f, 0.28f, 0.38f, 0.95f)
        sr.rect(shopPrevBtn.x, shopPrevBtn.y, shopPrevBtn.width, shopPrevBtn.height)
        sr.rect(shopNextBtn.x, shopNextBtn.y, shopNextBtn.width, shopNextBtn.height)
        sr.rect(shopBackBtn.x, shopBackBtn.y, shopBackBtn.width, shopBackBtn.height)

        sr.color = when {
            equipped -> Color(0.22f, 0.55f, 0.35f, 0.95f)
            unlocked -> Color(0.20f, 0.55f, 0.85f, 0.95f)
            coins >= character.unlockCost -> Color(0.82f, 0.58f, 0.14f, 0.95f)
            else -> Color(0.30f, 0.24f, 0.24f, 0.85f)
        }
        sr.rect(shopActionBtn.x, shopActionBtn.y, shopActionBtn.width, shopActionBtn.height)
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        bannerFont.color = character.bodyColor
        bannerFont.draw(batch, character.name, w * 0.5f - character.name.length * 9f * density, h - safeTop - 28f * density)

        font.color = Color(1f, 0.88f, 0.3f, 1f)
        font.draw(batch, "Coins: $coins", w - safeRight - 140f * density, h - safeTop - 30f * density)

        font.color = Color.WHITE
        font.draw(batch, "< Prev", shopPrevBtn.x + 28f * density, shopPrevBtn.y + 30f * density)
        font.draw(batch, "Next >", shopNextBtn.x + 28f * density, shopNextBtn.y + 30f * density)
        font.draw(batch, "Back", shopBackBtn.x + 32f * density, shopBackBtn.y + 26f * density)

        font.color = Color(0.82f, 0.90f, 1f, 1f)
        font.draw(batch, "Perk: ${character.statSummary}  |  ${character.accessory}", w * 0.5f - 150f * density, safeBottom + 158f * density)

        val actionLabel = when {
            equipped -> "EQUIPPED"
            unlocked -> "EQUIP"
            else -> "UNLOCK (${character.unlockCost} Coins)"
        }
        font.color = Color.WHITE
        font.draw(batch, actionLabel, shopActionBtn.x + 28f * density, shopActionBtn.y + 30f * density)
        batch.end()
    }

    private fun renderPreMatchText(
        w: Float, h: Float,
        p1Char: String, p2Char: String,
        p1Wpn: String, p2Wpn: String,
        mapName: String
    ) {
        batch.projectionMatrix = camera.combined
        batch.begin()
        bannerFont.color = Color.WHITE
        bannerFont.draw(batch, "MATCH SETUP", w * 0.5f - 115f * density, h - safeTop - 24f * density)

        font.color = Color.WHITE
        font.draw(batch, modeLabelText, modeBtn.x + 22f * density, modeBtn.y + 28f * density)

        font.draw(batch, "P1 Char: $p1Char", preP1CharBtn.x + 16f * density, preP1CharBtn.y + 28f * density)
        font.draw(batch, "P1 Wpn: $p1Wpn", preP1WpnBtn.x + 16f * density, preP1WpnBtn.y + 28f * density)
        if (!survivalModeEnabled) {
            val p2Tag = if (twoPlayerMode) "P2" else "AI"
            font.draw(batch, "$p2Tag Char: $p2Char", preP2CharBtn.x + 16f * density, preP2CharBtn.y + 28f * density)
            font.draw(batch, "$p2Tag Wpn: $p2Wpn", preP2WpnBtn.x + 16f * density, preP2WpnBtn.y + 28f * density)
            font.draw(batch, "Swap Sides", swapSidesBtn.x + 36f * density, swapSidesBtn.y + 28f * density)
        } else {
            font.draw(batch, "Endless Waves", preP2CharBtn.x + 24f * density, preP2CharBtn.y + 28f * density)
            font.draw(batch, "Boss every 10", preP2WpnBtn.x + 24f * density, preP2WpnBtn.y + 28f * density)
        }

        font.draw(batch, "Map: $mapName", preMapBtn.x + 36f * density, preMapBtn.y + 28f * density)
        font.draw(batch, "START MATCH", startMatchBtn.x + 48f * density, startMatchBtn.y + 32f * density)
        font.draw(batch, "Characters/Shop", openShopBtn.x + 14f * density, openShopBtn.y + 26f * density)
        batch.end()
    }

    fun renderSurvival(
        shapeRenderer: ShapeRenderer,
        survival: SurvivalMode,
        player: FighterController,
        p1Color: Color,
        mapName: String
    ) {
        currentSurvivalState = survival.state
        val w = camera.viewportWidth
        val h = camera.viewportHeight

        shapeRenderer.projectionMatrix = camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        if (inPreMatch) {
            renderPreMatchShapes(shapeRenderer, w, h, p1Color, Color.DARK_GRAY)
            shapeRenderer.end()
            renderPreMatchText(w, h, "Player", "-", player.weapon.definition.name, "-", mapName)
            return
        }

        p1Cluster.renderShapes(shapeRenderer, player)

        val barW = 220f * density
        val barH = 18f * density
        val padL = safeLeft + 16f * density
        val barY = h - safeTop - 16f * density - barH
        drawHpBar(shapeRenderer, padL, barY, barW, barH, player.hurtbox, p1Color, false)

        shapeRenderer.color = Color(0.18f, 0.22f, 0.30f, 0.85f)
        shapeRenderer.rect(pauseBtn.x, pauseBtn.y, pauseBtn.width, pauseBtn.height)

        shapeRenderer.color = Color(0.14f, 0.17f, 0.24f, 0.82f)
        listOf(p1WpnBtn, mapBtn, debugBtn).forEach { shapeRenderer.rect(it.x, it.y, it.width, it.height) }

        if (survival.state == SurvivalState.PAUSED) {
            shapeRenderer.color = Color(0.03f, 0.04f, 0.06f, 0.72f)
            shapeRenderer.rect(0f, 0f, w, h)
            shapeRenderer.color = Color(0.20f, 0.45f, 0.75f, 0.95f)
            shapeRenderer.rect(resumeBtn.x, resumeBtn.y, resumeBtn.width, resumeBtn.height)
            shapeRenderer.color = Color(0.24f, 0.28f, 0.36f, 0.95f)
            shapeRenderer.rect(restartBtn.x, restartBtn.y, restartBtn.width, restartBtn.height)
            shapeRenderer.rect(quitBtn.x, quitBtn.y, quitBtn.width, quitBtn.height)
        } else if (survival.state == SurvivalState.BUFF_SELECT) {
            shapeRenderer.color = Color(0.03f, 0.04f, 0.06f, 0.76f)
            shapeRenderer.rect(0f, 0f, w, h)
            for (b in buffBtns) {
                shapeRenderer.color = Color(0.18f, 0.38f, 0.58f, 0.95f)
                shapeRenderer.rect(b.x, b.y, b.width, b.height)
            }
        } else if (survival.state == SurvivalState.GAME_OVER) {
            survivalReviveAvailable = survival.revivesRemaining > 0
            shapeRenderer.color = Color(0.03f, 0.04f, 0.06f, 0.80f)
            shapeRenderer.rect(0f, 0f, w, h)
            UiPrimitives.drawCartoonButton(shapeRenderer, rematchBtn, Color(0.20f, 0.62f, 0.88f, 1f))
            UiPrimitives.drawCartoonButton(shapeRenderer, changeMapBtn, Color(0.28f, 0.34f, 0.44f, 1f))
            UiPrimitives.drawCartoonButton(shapeRenderer, menuBtn, Color(0.32f, 0.36f, 0.48f, 1f))
            if (survivalReviveAvailable || (!doubleCoinsClaimed && survival.coinsEarned > 0)) {
                UiPrimitives.drawCartoonButton(shapeRenderer, rewardAdBtn, Color(0.86f, 0.58f, 0.14f, 1f))
            }
        }
        shapeRenderer.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        font.color = Color.WHITE
        p1Cluster.renderLabels(batch, font, player, density)
        font.draw(batch, "||", pauseBtn.x + pauseBtn.width * 0.38f, pauseBtn.y + pauseBtn.height * 0.62f)
        font.draw(batch, "HP: ${player.hurtbox.hp.toInt()}/${player.hurtbox.maxHp.toInt()}", padL, barY - 6f * density)

        timerFont.color = Color(1f, 0.85f, 0.25f, 1f)
        timerFont.draw(batch, "WAVE ${survival.wave}", w * 0.5f - 58f * density, h - safeTop - 16f * density)
        font.draw(batch, "Enemies: ${survival.remainingEnemiesCount}", w * 0.5f - 48f * density, h - safeTop - 48f * density)

        font.draw(batch, "P1: ${player.weapon.definition.name}", p1WpnBtn.x + 6f * density, p1WpnBtn.y + 19f * density)
        font.draw(batch, mapName, mapBtn.x + 8f * density, mapBtn.y + 19f * density)
        font.draw(batch, "Debug", debugBtn.x + 12f * density, debugBtn.y + 19f * density)

        if (debugEnabled || showFpsEnabled) {
            font.color = Color(0.45f, 1f, 0.55f, 1f)
            font.draw(batch, "FPS: ${Gdx.graphics.framesPerSecond}", padL, barY - 30f * density)
        }

        if (survival.state == SurvivalState.PAUSED) {
            bannerFont.color = Color.WHITE
            bannerFont.draw(batch, "PAUSED", w * 0.5f - 75f * density, h * 0.72f)
            font.draw(batch, "Resume", resumeBtn.x + 62f * density, resumeBtn.y + 30f * density)
            font.draw(batch, "Restart", restartBtn.x + 62f * density, restartBtn.y + 30f * density)
            font.draw(batch, "Menu", quitBtn.x + 70f * density, quitBtn.y + 30f * density)
        } else if (survival.state == SurvivalState.BUFF_SELECT) {
            bannerFont.color = Color(0.4f, 0.95f, 1f, 1f)
            bannerFont.draw(batch, "WAVE CLEARED! PICK A BUFF", w * 0.5f - 210f * density, h * 0.68f)
            font.color = Color.WHITE
            survival.offeredBuffs.forEachIndexed { idx, buff ->
                val b = buffBtns[idx]
                font.draw(batch, buff.label, b.x + 16f * density, b.y + b.height * 0.58f)
            }
        } else if (survival.state == SurvivalState.GAME_OVER) {
            bannerFont.color = Color(1f, 0.35f, 0.35f, 1f)
            bannerFont.draw(batch, "SURVIVAL OVER", w * 0.5f - 135f * density, h * 0.72f)
            font.color = Color.WHITE
            font.draw(batch, "Wave Reached: ${survival.wave}   Best: ${survival.bestWaveForWeapon}", w * 0.5f - 125f * density, h * 0.60f)
            if (survival.isNewHighScore) {
                font.color = Color(0.4f, 1f, 0.55f, 1f)
                font.draw(batch, "NEW HIGH SCORE!", w * 0.5f - 75f * density, h * 0.54f)
            }
            font.color = Color(1f, 0.88f, 0.3f, 1f)
            font.draw(batch, "Coins Earned: +${survival.coinsEarned}", w * 0.5f - 75f * density, h * 0.48f)
            font.color = Color.WHITE
            font.draw(batch, "Retry", rematchBtn.x + 52f * density, rematchBtn.y + 30f * density)
            font.draw(batch, "Change Map", changeMapBtn.x + 28f * density, changeMapBtn.y + 30f * density)
            font.draw(batch, "Menu", menuBtn.x + 50f * density, menuBtn.y + 30f * density)
            if (survivalReviveAvailable) {
                font.draw(batch, "Revive (Ad)", rewardAdBtn.x + 48f * density, rewardAdBtn.y + 26f * density)
            } else if (!doubleCoinsClaimed && survival.coinsEarned > 0) {
                font.draw(batch, "2x Coins (Ad)", rewardAdBtn.x + 38f * density, rewardAdBtn.y + 26f * density)
            }
        }
        batch.end()
    }

    private fun drawRoundPips(sr: ShapeRenderer, startX: Float, y: Float, wins: Int, total: Int, dir: Float) {
        val r = 6f * density
        val step = 18f * density * dir
        for (i in 0 until total) {
            sr.color = if (i < wins) Color(1f, 0.85f, 0.25f, 1f) else Color(0.30f, 0.34f, 0.42f, 0.85f)
            sr.circle(startX + i * step, y, r, 14)
        }
    }

    private fun drawHpBar(sr: ShapeRenderer, x: Float, y: Float, w: Float, h: Float, hurtbox: HurtboxComponent, fillColor: Color, alignRight: Boolean) {
        sr.color = Color(0.10f, 0.12f, 0.18f, 0.92f)
        sr.rect(x, y, w, h)
        // White damage-lag bar draining behind the active HP bar
        val lagRatio = (hurtbox.lagHp / hurtbox.maxHp).coerceIn(0f, 1f)
        val lagW = w * lagRatio
        val lagX = if (alignRight) x + (w - lagW) else x
        sr.color = Color(0.96f, 0.96f, 0.98f, 0.9f)
        sr.rect(lagX, y, lagW, h)

        val ratio = (hurtbox.hp / hurtbox.maxHp).coerceIn(0f, 1f)
        val fillW = w * ratio
        val fillX = if (alignRight) x + (w - fillW) else x
        sr.color = fillColor
        sr.rect(fillX, y, fillW, h)
    }

    fun dispose() {
        matchHudView.dispose()
        batch.dispose()
        font.dispose()
        timerFont.dispose()
        bannerFont.dispose()
        scoreFont.dispose()
    }
}
