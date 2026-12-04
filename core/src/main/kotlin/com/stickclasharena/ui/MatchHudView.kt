package com.stickclasharena.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.core.MatchPhase
import com.stickclasharena.core.MatchStateMachine
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.ui.design.BigOutlinedText
import com.stickclasharena.ui.design.DesignAssets
import com.stickclasharena.ui.design.DesignTokens
import com.stickclasharena.ui.design.GameButton
import kotlin.math.abs
import kotlin.math.min

/**
 * Cartoon HUD (top-left pause, top-center colored round score, top-right Lv & coins,
 * floating health bars above fighters) and staggered 3-map-card Result Overlay.
 */
class MatchHudView {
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

    val pauseBtnBounds = Rectangle()
    val resultMenuBtn = GameButton(Rectangle(), "Menu", DesignTokens.Colors.tileSlate)
    val resultAdBtn = GameButton(Rectangle(), "2x Coins", DesignTokens.Colors.tileYellow)

    val cardRects = Array(3) { Rectangle() }
    val playButtons = Array(3) { GameButton(Rectangle(), "Play", DesignTokens.Colors.tileGreen) }

    private var resultAnimTime = 0f
    private var wasMatchEnd = false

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
        if (assets == null || abs(newScale - relScale) > 0.08f) {
            relScale = newScale
            assets?.dispose()
            assets = DesignAssets(relScale)
        }

        val pauseSz = usableH * 0.090f
        pauseBtnBounds.set(
            safeL + usableW * 0.022f,
            safeB + usableH * 0.885f,
            pauseSz,
            pauseSz
        )

        // 3 map cards row in Result Overlay
        val cardW = usableW * 0.215f
        val cardH = usableH * 0.340f
        val gap = usableW * 0.032f
        val rowW = cardW * 3f + gap * 2f
        val startX = safeL + (usableW - rowW) * 0.5f
        val cardY = safeB + usableH * 0.295f
        val playH = usableH * 0.105f
        val playW = cardW * 0.84f

        for (i in 0 until 3) {
            val cx = startX + i * (cardW + gap)
            cardRects[i].set(cx, cardY, cardW, cardH)
            playButtons[i].bounds.set(
                cx + (cardW - playW) * 0.5f,
                cardY - playH - usableH * 0.030f,
                playW,
                playH
            )
        }

        val sideBtnW = usableW * 0.135f
        val sideBtnH = usableH * 0.085f
        resultMenuBtn.bounds.set(safeL + usableW * 0.03f, safeB + usableH * 0.04f, sideBtnW, sideBtnH)
        resultAdBtn.bounds.set(safeL + usableW * 0.97f - sideBtnW, safeB + usableH * 0.04f, sideBtnW, sideBtnH)
    }

    fun update(dt: Float, phase: MatchPhase) {
        if (phase == MatchPhase.MATCH_END) {
            if (!wasMatchEnd) {
                wasMatchEnd = true
                resultAnimTime = 0f
            }
            resultAnimTime += dt
        } else {
            wasMatchEnd = false
        }
        playButtons.forEach { it.update(dt) }
        resultMenuBtn.update(dt)
        resultAdBtn.update(dt)
    }

    fun skipResultAnimation() {
        wasMatchEnd = true
        resultAnimTime = 1.5f
    }

    fun cardScale(index: Int): Float {
        val delay = index * 0.075f // 75ms stagger
        val t = ((resultAnimTime - delay) / DesignTokens.Motion.transitionSeconds).coerceIn(0f, 1f)
        return 0.15f + 0.85f * DesignTokens.Motion.easeOutCubic(t)
    }

    fun renderHud(
        sr: ShapeRenderer,
        camera: OrthographicCamera,
        match: MatchStateMachine,
        p1Hurtbox: HurtboxComponent,
        p2Hurtbox: HurtboxComponent,
        p1BarX: Float,
        p1BarY: Float,
        p2BarX: Float,
        p2BarY: Float,
        level: Int,
        coins: Int,
        colorSafe: Boolean,
        showHealthBars: Boolean = true
    ) {
        val currentAssets = assets ?: DesignAssets(relScale).also { assets = it }
        val p1BarColor = if (colorSafe) Color(0.12f, 0.53f, 0.90f, 1f) else DesignTokens.Colors.tileGreen
        val p2BarColor = if (colorSafe) Color(0.98f, 0.55f, 0.0f, 1f) else DesignTokens.Colors.tileRed

        val barW = usableW * 0.095f
        val barH = usableH * 0.036f
        val p1Bx = (p1BarX - barW * 0.5f).coerceIn(safeL + 8f, safeL + usableW - barW - 8f)
        val p1By = p1BarY.coerceIn(safeB + 16f, safeB + usableH * 0.84f)
        val p2Bx = (p2BarX - barW * 0.5f).coerceIn(safeL + 8f, safeL + usableW - barW - 8f)
        val p2By = p2BarY.coerceIn(safeB + 16f, safeB + usableH * 0.84f)

        sr.projectionMatrix = camera.combined
        sr.begin(ShapeRenderer.ShapeType.Filled)
        drawPauseButton(sr)
        if (showHealthBars) {
            drawFloatingHpBar(sr, p1Bx, p1By, barW, barH, p1Hurtbox, p1BarColor)
            drawFloatingHpBar(sr, p2Bx, p2By, barW, barH, p2Hurtbox, p2BarColor)
        }
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()

        // Top-center colored round score ("1 : 0")
        val scoreY = safeB + usableH * 0.86f
        val scoreH = usableH * 0.11f
        val cx = safeL + usableW * 0.5f
        val p1ScoreColor = if (colorSafe) Color(0.12f, 0.72f, 1f, 1f) else Color.valueOf("#1CE8FF")
        val p2ScoreColor = if (colorSafe) Color(0.98f, 0.65f, 0.10f, 1f) else Color.valueOf("#FFE824")

        currentAssets.fonts.big.color = p1ScoreColor
        BigOutlinedText.drawCentered(batch, currentAssets.fonts.big, "${match.bo3.p1Wins}", cx - 58f * relScale, scoreY, 44f * relScale, scoreH)
        currentAssets.fonts.big.color = Color.WHITE
        BigOutlinedText.drawCentered(batch, currentAssets.fonts.big, ":", cx - 14f * relScale, scoreY, 28f * relScale, scoreH)
        currentAssets.fonts.big.color = p2ScoreColor
        BigOutlinedText.drawCentered(batch, currentAssets.fonts.big, "${match.bo3.p2Wins}", cx + 14f * relScale, scoreY, 44f * relScale, scoreH)
        currentAssets.fonts.big.color = Color.WHITE

        // Top-right: Lv <level> and coins + coin icon
        val rightY = safeB + usableH * 0.885f
        val rightH = usableH * 0.08f
        BigOutlinedText.drawCentered(
            batch, currentAssets.fonts.body, "Lv $level",
            safeL + usableW * 0.74f, rightY, usableW * 0.10f, rightH
        )
        BigOutlinedText.drawCentered(
            batch, currentAssets.fonts.body, "$coins",
            safeL + usableW * 0.845f, rightY, usableW * 0.085f, rightH
        )
        currentAssets.icon("icon_coin")?.let { coin ->
            val csz = rightH * 0.78f
            batch.draw(coin, safeL + usableW * 0.935f, rightY + (rightH - csz) * 0.5f, csz, csz)
        }

        // Floating HP numbers inside each bar
        if (showHealthBars) {
            BigOutlinedText.drawCentered(batch, currentAssets.fonts.small, "${p1Hurtbox.hp.toInt()}", p1Bx, p1By, barW, barH)
            BigOutlinedText.drawCentered(batch, currentAssets.fonts.small, "${p2Hurtbox.hp.toInt()}", p2Bx, p2By, barW, barH)
        }

        batch.end()
    }

    fun renderResultOverlay(
        sr: ShapeRenderer,
        camera: OrthographicCamera,
        match: MatchStateMachine,
        twoPlayerMode: Boolean,
        coinsEarned: Int,
        doubleCoinsClaimed: Boolean,
        prevMap: MapDefinition,
        currMap: MapDefinition,
        nextMap: MapDefinition
    ) {
        val currentAssets = assets ?: DesignAssets(relScale).also { assets = it }
        val maps = listOf(prevMap, currMap, nextMap)
        val labels = listOf(prevMap.name, "Play Again", nextMap.name)

        sr.projectionMatrix = camera.combined
        sr.begin(ShapeRenderer.ShapeType.Filled)
        // Slight scene dim
        sr.color = Color(0f, 0f, 0f, 0.48f)
        sr.rect(0f, 0f, width, height)

        for (i in 0 until 3) {
            val s = cardScale(i)
            val r = cardRects[i]
            val cw = r.width * s
            val ch = r.height * s
            val cx = r.x + (r.width - cw) * 0.5f
            val cy = r.y + (r.height - ch) * 0.5f
            val stripH = ch * 0.23f

            sr.color = DesignTokens.Colors.navyOutline
            UiPrimitives.drawRoundedRect(sr, cx - 3f * relScale, cy - 3f * relScale, cw + 6f * relScale, ch + 6f * relScale, 8f * relScale)
            sr.color = Color.WHITE
            UiPrimitives.drawRoundedRect(sr, cx, cy, cw, ch, 6f * relScale)

            val pad = 4f * relScale
            UiPrimitives.drawMapMiniPreview(sr, maps[i], Rectangle(cx + pad, cy + pad + stripH, cw - pad * 2f, ch - pad * 2f - stripH))
            sr.color = Color.valueOf("#13264D")
            sr.rect(cx + pad, cy + pad, cw - pad * 2f, stripH)

            // Green Play button underneath
            val pb = playButtons[i]
            val orig = Rectangle(pb.bounds)
            pb.bounds.set(
                orig.x + orig.width * (1f - s) * 0.5f,
                orig.y + orig.height * (1f - s) * 0.5f,
                orig.width * s,
                orig.height * s
            )
            pb.renderShape(sr, relScale)
            pb.bounds.set(orig)
        }

        resultMenuBtn.renderShape(sr, relScale)
        if (!twoPlayerMode && !doubleCoinsClaimed) {
            resultAdBtn.renderShape(sr, relScale)
        }
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        val p1Won = match.bo3.matchWinnerId == 1
        val title = if (twoPlayerMode) {
            if (p1Won) "P1 WINS!" else "P2 WINS!"
        } else {
            if (p1Won) "YOU WIN!" else "YOU LOSE!"
        }
        currentAssets.fonts.big.color = if (p1Won) Color.valueOf("#1CE8FF") else Color.valueOf("#FFE824")
        BigOutlinedText.drawCentered(
            batch, currentAssets.fonts.big, title,
            safeL + usableW * 0.25f, safeB + usableH * 0.75f, usableW * 0.50f, usableH * 0.12f
        )
        currentAssets.fonts.big.color = Color.WHITE

        // Floating "+2 coin" text + coin icon tightly centered
        if (!twoPlayerMode) {
            val coinLabel = "+$coinsEarned coin"
            val coinY = safeB + usableH * 0.665f
            val cx = safeL + usableW * 0.5f
            val textW = 140f * relScale
            val csz = usableH * 0.062f
            val groupX = cx - (textW + csz) * 0.5f
            currentAssets.fonts.title.color = Color.valueOf("#FFE824")
            BigOutlinedText.drawCentered(
                batch, currentAssets.fonts.title, coinLabel,
                groupX, coinY, textW, usableH * 0.08f
            )
            currentAssets.fonts.title.color = Color.WHITE
            currentAssets.icon("icon_coin")?.let { coin ->
                batch.draw(coin, groupX + textW + 4f * relScale, coinY + (usableH * 0.08f - csz) * 0.5f, csz, csz)
            }
        }

        for (i in 0 until 3) {
            val s = cardScale(i)
            if (s < 0.35f) continue
            val r = cardRects[i]
            val stripH = r.height * 0.23f
            BigOutlinedText.drawCenteredFit(
                batch, currentAssets.fonts.body, labels[i],
                r.x + 6f * relScale, r.y + 4f * relScale, r.width - 12f * relScale, stripH
            )
            playButtons[i].renderLabel(batch, currentAssets.fonts.title, relScale)
        }

        resultMenuBtn.renderLabel(batch, currentAssets.fonts.body, relScale)
        if (!twoPlayerMode && !doubleCoinsClaimed) {
            resultAdBtn.renderLabel(batch, currentAssets.fonts.small, relScale)
        }
        batch.end()
    }

    private fun drawPauseButton(sr: ShapeRenderer) {
        val x = pauseBtnBounds.x
        val y = pauseBtnBounds.y
        val w = pauseBtnBounds.width
        val h = pauseBtnBounds.height
        val r = 10f * relScale
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, x - 2f, y - 2f, w + 4f, h + 4f, r + 2f)
        sr.color = Color.WHITE
        UiPrimitives.drawRoundedRect(sr, x, y, w, h, r)
        sr.color = DesignTokens.Colors.topBar
        val bw = w * 0.16f
        val bh = h * 0.48f
        val by = y + (h - bh) * 0.5f
        sr.rect(x + w * 0.30f, by, bw, bh)
        sr.rect(x + w * 0.54f, by, bw, bh)
    }

    private fun drawFloatingHpBar(
        sr: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        hurtbox: HurtboxComponent,
        fillColor: Color
    ) {
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, x - 2f * relScale, y - 2f * relScale, w + 4f * relScale, h + 4f * relScale, 5f * relScale)
        sr.color = DesignTokens.Colors.pillBg
        UiPrimitives.drawRoundedRect(sr, x, y, w, h, 3f * relScale)

        val lagRatio = (hurtbox.lagHp / hurtbox.maxHp).coerceIn(0f, 1f)
        sr.color = Color(0.95f, 0.96f, 0.98f, 0.95f)
        sr.rect(x, y, w * lagRatio, h)

        val ratio = (hurtbox.hp / hurtbox.maxHp).coerceIn(0f, 1f)
        sr.color = fillColor
        sr.rect(x, y, w * ratio, h)
    }

    fun dispose() {
        batch.dispose()
        assets?.dispose()
        assets = null
    }
}
