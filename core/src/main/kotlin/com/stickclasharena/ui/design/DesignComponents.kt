package com.stickclasharena.ui.design

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.stickclasharena.ui.UiPrimitives
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class DesignAssets(density: Float) {
    val uiAtlas = TextureAtlas("atlases/ui.atlas")
    val gameAtlas = TextureAtlas("atlases/game.atlas")
    val fonts = DesignFonts(density)

    fun icon(name: String): TextureRegion? = uiAtlas.findRegion(name)

    fun dispose() {
        uiAtlas.dispose()
        gameAtlas.dispose()
        fonts.dispose()
    }
}

object BackgroundRenderer {
    fun drawGradientAndTopBar(
        sr: ShapeRenderer,
        w: Float,
        h: Float,
        topBarHeight: Float
    ) {
        sr.begin(ShapeRenderer.ShapeType.Filled)
        sr.rect(
            0f, 0f, w, h,
            DesignTokens.Colors.bgBottom, DesignTokens.Colors.bgBottom,
            DesignTokens.Colors.bgTop, DesignTokens.Colors.bgTop
        )
        // Top bar strip
        sr.color = DesignTokens.Colors.topBar
        sr.rect(0f, h - topBarHeight, w, topBarHeight)
        // Soft bottom shadow under top bar
        val sh = DesignTokens.Elevation.topBarShadowDp * (topBarHeight / 58f)
        val cTop = Color(0f, 0f, 0f, 0.35f)
        val cBot = Color(0f, 0f, 0f, 0f)
        sr.rect(0f, h - topBarHeight - sh, w, sh, cBot, cBot, cTop, cTop)
        sr.end()
    }
}

open class GameButton(
    val bounds: Rectangle,
    var label: String,
    var fillColor: Color,
    var enabled: Boolean = true
) {
    var pressed: Boolean = false
    private var pressAnim = 0f
    private var bounceTimer = 0f

    fun update(dt: Float) {
        val target = if (pressed && enabled) 1f else 0f
        val speed = 1f / DesignTokens.Motion.pressSeconds
        if (pressAnim < target) {
            pressAnim = (pressAnim + dt * speed).coerceAtMost(1f)
        } else if (pressAnim > target) {
            pressAnim = (pressAnim - dt * speed).coerceAtLeast(0f)
            if (pressAnim == 0f) bounceTimer = 0.14f
        }
        if (bounceTimer > 0f) {
            bounceTimer = (bounceTimer - dt).coerceAtLeast(0f)
        }
    }

    fun renderShape(sr: ShapeRenderer, density: Float, bobOffsetY: Float = 0f) {
        val bevel = DesignTokens.Elevation.bevelDepthDp * density
        val radius = DesignTokens.Radii.buttonDp * density
        val scale = 1f - (1f - DesignTokens.Elevation.pressScale) * pressAnim +
            (if (bounceTimer > 0f) sin(bounceTimer * 35f) * 0.025f else 0f)
        val dy = -DesignTokens.Elevation.pressOffsetDp * density * pressAnim + bobOffsetY

        val bw = bounds.width * scale
        val bh = bounds.height * scale
        val bx = bounds.x + (bounds.width - bw) * 0.5f
        val by = bounds.y + (bounds.height - bh) * 0.5f + dy

        val base = if (enabled) fillColor else Color(0.28f, 0.33f, 0.40f, 0.85f)
        val bevelColor = DesignTokens.Colors.bevelFor(base)
        val hiColor = DesignTokens.Colors.highlightFor(base)

        // Outline
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, bx - 2f, by - bevel - 2f, bw + 4f, bh + bevel + 4f, radius + 2f)
        // Thick darker bottom edge (6dp)
        sr.color = bevelColor
        UiPrimitives.drawRoundedRect(sr, bx, by - bevel, bw, bh, radius)
        // Main fill
        sr.color = base
        UiPrimitives.drawRoundedRect(sr, bx, by, bw, bh, radius)
        // Top highlight strip
        sr.color = hiColor
        UiPrimitives.drawRoundedRect(sr, bx + 4f, by + bh - 8f * density, bw - 8f, 5f * density, 3f * density)
    }

    fun renderLabel(batch: SpriteBatch, font: BitmapFont, density: Float, bobOffsetY: Float = 0f) {
        val dy = -DesignTokens.Elevation.pressOffsetDp * density * pressAnim + bobOffsetY
        BigOutlinedText.drawCentered(batch, font, label, bounds.x, bounds.y + dy, bounds.width, bounds.height)
    }
}

class MenuTile(
    bounds: Rectangle,
    label: String,
    fillColor: Color,
    val iconName: String,
    var badgeNew: Boolean = false,
    var hexBadgeNumber: Int? = null,
    var lockedText: String? = null,
    var badgeRedDot: Boolean = false
) : GameButton(bounds, label, fillColor, enabled = lockedText == null) {

    fun renderTileShape(sr: ShapeRenderer, density: Float, timeSeconds: Float, slideOffsetX: Float = 0f) {
        val bob = if (enabled) sin(timeSeconds * DesignTokens.Motion.idleBobSpeed) * DesignTokens.Motion.idleBobAmplitudeDp * density else 0f
        val origX = bounds.x
        bounds.x = origX + slideOffsetX
        renderShape(sr, density, bob)

        if (badgeNew) {
            val bw = 42f * density
            val bh = 18f * density
            val bx = bounds.x + bounds.width - bw + 2f * density
            val by = bounds.y + bounds.height - bh * 0.65f + bob
            sr.color = DesignTokens.Colors.navyOutline
            UiPrimitives.drawRoundedRect(sr, bx - 2f, by - 2f, bw + 4f, bh + 4f, 5f * density)
            sr.color = DesignTokens.Colors.badgeNew
            UiPrimitives.drawRoundedRect(sr, bx, by, bw, bh, 4f * density)
        }
        hexBadgeNumber?.let {
            val r = 13f * density
            val hx = bounds.x + bounds.width - r * 0.85f
            val hy = bounds.y + bounds.height - r * 0.25f + bob
            sr.color = DesignTokens.Colors.navyOutline
            sr.circle(hx, hy, r + 2f * density, 6)
            sr.color = DesignTokens.Colors.badgeHex
            sr.circle(hx, hy, r, 6)
        }
        if (badgeRedDot) {
            val r = 7.5f * density
            val dx = bounds.x + bounds.width - r * 0.65f
            val dy = bounds.y + bounds.height - r * 0.35f + bob
            sr.color = DesignTokens.Colors.navyOutline
            sr.circle(dx, dy, r + 2f * density, 16)
            sr.color = DesignTokens.Colors.badgeNew
            sr.circle(dx, dy, r, 16)
        }
        bounds.x = origX
    }

    fun renderTileOverlay(batch: SpriteBatch, assets: DesignAssets, density: Float, timeSeconds: Float, slideOffsetX: Float = 0f) {
        val bob = if (enabled) sin(timeSeconds * DesignTokens.Motion.idleBobSpeed) * DesignTokens.Motion.idleBobAmplitudeDp * density else 0f
        val drawX = bounds.x + slideOffsetX
        val iconRegion = assets.icon(if (lockedText != null) "icon_lock" else iconName)
        if (iconRegion != null) {
            val isize = (bounds.height * 0.68f).coerceAtLeast(28f * density)
            // Icon overlaps the top edge by ~25-35%
            val ix = drawX + bounds.width * 0.5f - isize * 0.5f
            val iy = bounds.y + bounds.height - isize * 0.60f + bob
            batch.draw(iconRegion, ix, iy, isize, isize)
        }

        val textToDraw = lockedText ?: label
        BigOutlinedText.drawCenteredFit(
            batch,
            assets.fonts.small,
            textToDraw,
            drawX + 6f * density,
            bounds.y + 3f * density + bob,
            bounds.width - 12f * density,
            bounds.height * 0.54f
        )

        if (badgeNew) {
            val bw = 42f * density
            val bh = 18f * density
            val bx = drawX + bounds.width - bw + 2f * density
            val by = bounds.y + bounds.height - bh * 0.65f + bob
            BigOutlinedText.drawCentered(batch, assets.fonts.small, "NEW", bx, by, bw, bh)
        }
        hexBadgeNumber?.let { num ->
            val r = 13f * density
            val hx = drawX + bounds.width - r * 0.85f
            val hy = bounds.y + bounds.height - r * 0.25f + bob
            BigOutlinedText.drawCentered(batch, assets.fonts.small, num.toString(), hx - r, hy - r, r * 2f, r * 2f)
        }
    }
}

class IconDiamondButton(
    val centerX: Float,
    val centerY: Float,
    val sizeDp: Float,
    val iconName: String,
    val label: String
) {
    fun renderShape(sr: ShapeRenderer, density: Float) {
        val s = sizeDp * density
        sr.color = DesignTokens.Colors.navyOutline
        sr.rect(centerX - s * 0.5f, centerY - s * 0.5f, s * 0.5f, s * 0.5f, s, s, 1.08f, 1.08f, 45f)
        sr.color = DesignTokens.Colors.tileSlate
        sr.rect(centerX - s * 0.5f, centerY - s * 0.5f, s * 0.5f, s * 0.5f, s, s, 1f, 1f, 45f)
    }

    fun renderOverlay(batch: SpriteBatch, assets: DesignAssets, density: Float) {
        val icon = assets.icon(iconName)
        if (icon != null) {
            val isz = sizeDp * 0.78f * density
            batch.draw(icon, centerX - isz * 0.5f, centerY - isz * 0.5f, isz, isz)
        }
        BigOutlinedText.drawCentered(
            batch,
            assets.fonts.small,
            label,
            centerX - 45f * density,
            centerY - sizeDp * 0.95f * density,
            90f * density,
            22f * density
        )
    }
}

class PillDropdown(
    val bounds: Rectangle,
    var label: String,
    var textColor: Color = DesignTokens.Colors.tileBlue
) {
    fun renderShape(sr: ShapeRenderer, density: Float) {
        sr.color = DesignTokens.Colors.pillBg
        UiPrimitives.drawRoundedRect(sr, bounds.x, bounds.y, bounds.width, bounds.height, bounds.height * 0.5f)
    }

    fun renderLabel(batch: SpriteBatch, font: BitmapFont, density: Float) {
        font.color = textColor
        BigOutlinedText.drawCentered(batch, font, "$label  v", bounds.x, bounds.y, bounds.width, bounds.height)
        font.color = Color.WHITE
    }
}

class CoinCounter(val bounds: Rectangle, initialCoins: Int) {
    private var displayCoins = initialCoins.toFloat()
    var targetCoins = initialCoins

    fun update(dt: Float) {
        if (displayCoins < targetCoins) {
            val step = ((targetCoins - displayCoins) * 6f * dt).coerceAtLeast(25f * dt)
            displayCoins = min(targetCoins.toFloat(), displayCoins + step)
        } else if (displayCoins > targetCoins) {
            displayCoins = targetCoins.toFloat()
        }
    }

    fun renderShape(sr: ShapeRenderer) {
        sr.color = DesignTokens.Colors.pillBg
        UiPrimitives.drawRoundedRect(sr, bounds.x, bounds.y, bounds.width, bounds.height, bounds.height * 0.5f)
    }

    fun renderOverlay(batch: SpriteBatch, assets: DesignAssets, density: Float) {
        assets.icon("icon_coin")?.let { coin ->
            val sz = bounds.height * 1.15f
            batch.draw(coin, bounds.x + bounds.width - sz * 0.85f, bounds.y - (sz - bounds.height) * 0.5f, sz, sz)
        }
        BigOutlinedText.drawCentered(
            batch,
            assets.fonts.body,
            displayCoins.toInt().toString(),
            bounds.x,
            bounds.y,
            bounds.width - bounds.height * 0.8f,
            bounds.height
        )
    }
}

class LevelBadge(val bounds: Rectangle, var level: Int, var xpRatio: Float) {
    fun renderShape(sr: ShapeRenderer, density: Float) {
        val hexR = bounds.height * 0.68f
        val hx = bounds.x + hexR
        val hy = bounds.y + bounds.height * 0.5f
        // XP bar track
        val barX = hx + hexR * 0.6f
        val barW = (bounds.width - hexR * 1.4f).coerceAtLeast(40f)
        val barH = 14f * density
        sr.color = DesignTokens.Colors.pillBg
        UiPrimitives.drawRoundedRect(sr, barX, bounds.y + 4f * density, barW, barH, 4f * density)
        sr.color = DesignTokens.Colors.tileBlue
        UiPrimitives.drawRoundedRect(sr, barX + 2f, bounds.y + 6f * density, (barW - 4f) * xpRatio.coerceIn(0f, 1f), barH - 4f, 3f * density)

        // Hexagon
        sr.color = DesignTokens.Colors.navyOutline
        sr.circle(hx, hy, hexR, 6)
        sr.color = DesignTokens.Colors.badgeHex
        sr.circle(hx, hy, hexR - 2.5f * density, 6)
    }

    fun renderOverlay(batch: SpriteBatch, assets: DesignAssets, density: Float) {
        val hexR = bounds.height * 0.68f
        val hx = bounds.x + hexR
        val hy = bounds.y + bounds.height * 0.5f
        BigOutlinedText.drawCentered(batch, assets.fonts.body, level.toString(), hx - hexR, hy - hexR * 0.5f, hexR * 2f, hexR)
        assets.fonts.small.draw(batch, "LEVEL", hx + hexR + 4f * density, bounds.y + bounds.height)
    }
}

class ItemCard(
    val bounds: Rectangle,
    val title: String,
    val iconName: String,
    var unlocked: Boolean = true,
    var selected: Boolean = false
) {
    fun renderShape(sr: ShapeRenderer, density: Float) {
        val r = DesignTokens.Radii.cardDp * density
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, bounds.x - 2f, bounds.y - 2f, bounds.width + 4f, bounds.height + 4f, r + 2f)
        // Body
        sr.color = DesignTokens.Colors.cardBody
        UiPrimitives.drawRoundedRect(sr, bounds.x, bounds.y, bounds.width, bounds.height, r)
        // Header strip
        val stripH = 22f * density
        sr.color = DesignTokens.Colors.pillBg
        sr.rect(bounds.x, bounds.y + bounds.height - stripH, bounds.width, stripH)
        // Footer strip
        sr.rect(bounds.x, bounds.y, bounds.width, stripH)
    }

    fun renderOverlay(batch: SpriteBatch, assets: DesignAssets, density: Float) {
        val stripH = 22f * density
        BigOutlinedText.drawCentered(batch, assets.fonts.small, title, bounds.x, bounds.y + bounds.height - stripH, bounds.width, stripH)
        assets.icon(iconName)?.let { icon ->
            val sz = (bounds.height - stripH * 2f) * 0.78f
            batch.draw(icon, bounds.x + bounds.width * 0.5f - sz * 0.5f, bounds.y + stripH + (bounds.height - stripH * 2f - sz) * 0.5f, sz, sz)
        }
        assets.icon("icon_dice")?.let { dice ->
            val fsz = stripH * 0.85f
            batch.draw(dice, bounds.x + 6f * density, bounds.y + 2f * density, fsz, fsz)
        }
        val statusIcon = assets.icon(if (unlocked) "icon_check" else "icon_lock")
        if (statusIcon != null) {
            val fsz = stripH * 0.85f
            batch.draw(statusIcon, bounds.x + bounds.width - fsz - 6f * density, bounds.y + 2f * density, fsz, fsz)
        }
    }
}

class SlidePanel(val targetBounds: Rectangle, var fromRight: Boolean = true) {
    private var progress = 1f
    var isOpen: Boolean = true

    fun snapTo(p: Float) {
        progress = p.coerceIn(0f, 1f)
    }

    fun update(dt: Float) {
        val target = if (isOpen) 1f else 0f
        val speed = 1f / DesignTokens.Motion.transitionSeconds
        progress = if (progress < target) min(1f, progress + dt * speed) else (progress - dt * speed).coerceAtLeast(target)
    }

    fun currentX(): Float {
        val eased = DesignTokens.Motion.easeOutCubic(progress)
        val offset = (1f - eased) * (targetBounds.width + 40f) * (if (fromRight) 1f else -1f)
        return targetBounds.x + offset
    }

    fun renderShape(sr: ShapeRenderer, density: Float) {
        if (progress <= 0.01f) return
        val x = currentX()
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, x - 3f, targetBounds.y - 3f, targetBounds.width + 6f, targetBounds.height + 6f, 14f * density)
        sr.color = DesignTokens.Colors.topBar
        UiPrimitives.drawRoundedRect(sr, x, targetBounds.y, targetBounds.width, targetBounds.height, 12f * density)
    }
}

class Popup(val bounds: Rectangle, val title: String) {
    fun renderShape(sr: ShapeRenderer, density: Float) {
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, bounds.x - 4f, bounds.y - 4f, bounds.width + 8f, bounds.height + 8f, 16f * density)
        sr.color = DesignTokens.Colors.topBar
        UiPrimitives.drawRoundedRect(sr, bounds.x, bounds.y, bounds.width, bounds.height, 14f * density)
        sr.color = DesignTokens.Colors.tileRed
        val closeSz = 26f * density
        UiPrimitives.drawRoundedRect(sr, bounds.x + bounds.width - closeSz - 8f * density, bounds.y + bounds.height - closeSz - 8f * density, closeSz, closeSz, 6f * density)
    }

    fun renderOverlay(batch: SpriteBatch, assets: DesignAssets, density: Float) {
        BigOutlinedText.drawCentered(batch, assets.fonts.title, title, bounds.x, bounds.y + bounds.height - 42f * density, bounds.width, 36f * density)
        assets.icon("icon_close")?.let { xIcon ->
            val closeSz = 20f * density
            batch.draw(xIcon, bounds.x + bounds.width - closeSz - 11f * density, bounds.y + bounds.height - closeSz - 11f * density, closeSz, closeSz)
        }
    }
}

object BigOutlinedText {
    private val layout = GlyphLayout()

    fun drawCentered(
        batch: SpriteBatch,
        font: BitmapFont,
        text: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float
    ) {
        layout.setText(font, text)
        val tx = x + (w - layout.width) * 0.5f
        val ty = y + (h + layout.height) * 0.5f
        font.draw(batch, layout, tx, ty)
    }

    fun drawCenteredFit(
        batch: SpriteBatch,
        font: BitmapFont,
        text: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float
    ) {
        val prevX = font.data.scaleX
        val prevY = font.data.scaleY
        layout.setText(font, text)
        if (layout.width > w && w > 1f) {
            val fit = (w / layout.width).coerceIn(0.55f, 1f)
            font.data.setScale(prevX * fit, prevY * fit)
            layout.setText(font, text)
        }
        val tx = x + (w - layout.width) * 0.5f
        val ty = y + (h + layout.height) * 0.5f
        font.draw(batch, layout, tx, ty)
        font.data.setScale(prevX, prevY)
    }
}
