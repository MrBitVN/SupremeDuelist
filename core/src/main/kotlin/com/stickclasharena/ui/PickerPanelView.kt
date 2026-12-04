package com.stickclasharena.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.stickclasharena.data.CosmeticsConfig
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.SaveManager
import com.stickclasharena.data.WeaponDefinition
import com.stickclasharena.ui.design.BigOutlinedText
import com.stickclasharena.ui.design.CoinCounter
import com.stickclasharena.ui.design.DesignAssets
import com.stickclasharena.ui.design.DesignTokens
import com.stickclasharena.ui.design.GameButton
import com.stickclasharena.ui.design.Popup
import com.stickclasharena.ui.design.SlidePanel
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

enum class PickerKind { WEAPON, HEAD, COLOR_1, COLOR_2, MAP }

data class PickerEntry(
    val id: String,
    val name: String,
    val unlockCost: Int,
    val colorHex: String,
    val style: String = "",
    val isRandom: Boolean = false
)

/**
 * Slide-in 3-column grid picker for Weapons, Colors, and Head cosmetics.
 * Supports smooth momentum scrolling, card press scale, live preview updates,
 * and a coin/rewarded-ad purchase popup for locked items.
 */
class PickerPanelView(
    private val saveManager: SaveManager,
    private val weapons: List<WeaponDefinition>,
    private val cosmetics: CosmeticsConfig,
    private val onEquipWeapon: (playerIdx: Int, weaponId: String) -> Unit,
    private val onEquipColor: (playerIdx: Int, slot: Int, hex: String) -> Unit,
    private val onEquipHead: (playerIdx: Int, style: String) -> Unit,
    private val onWatchUnlockAd: (onUnlocked: () -> Unit) -> Unit,
    private val maps: List<MapDefinition> = emptyList(),
    private val onSelectMap: (mapId: String, isRandom: Boolean) -> Unit = { _, _ -> }
) {
    private val batch = SpriteBatch()
    private var assets: DesignAssets? = null
    private var relScale = 1f

    var isOpen = false
        private set
    var activeKind = PickerKind.WEAPON
        private set
    var activePlayerIdx = 0 // 0 = P1, 1 = P2
        private set

    private var width = 1280f
    private var height = 720f
    private var safeL = 0f
    private var safeR = 0f
    private var safeT = 0f
    private var safeB = 0f
    private var usableW = 1280f
    private var usableH = 720f

    private val slidePanel = SlidePanel(Rectangle(), fromRight = true)
    private val coinCounter = CoinCounter(Rectangle(), 0)
    private val closeBounds = Rectangle()
    private val gridViewport = Rectangle()

    private var entries: List<PickerEntry> = emptyList()
    private var equippedId: String = "random"

    // Scroll & momentum state
    private var scrollY = 0f
    private var maxScrollY = 0f
    private var scrollVelocity = 0f
    private var isDragging = false
    private var dragStartY = 0f
    private var lastTouchY = 0f
    private var totalDragDist = 0f
    private var pressedCardIdx = -1

    // Purchase popup state
    private var pendingLockedEntry: PickerEntry? = null
    private val purchasePopup = Popup(Rectangle(), "")
    private val popupCloseBounds = Rectangle()
    private val buyCoinsBtn = GameButton(Rectangle(), "BUY", DesignTokens.Colors.tileYellow)
    private val watchAdBtn = GameButton(Rectangle(), "FREE (AD)", DesignTokens.Colors.tileGreen)

    fun open(kind: PickerKind, playerIdx: Int, currentEquippedId: String, skipSlide: Boolean = false) {
        activeKind = kind
        activePlayerIdx = playerIdx
        equippedId = currentEquippedId
        isOpen = true
        pendingLockedEntry = null
        scrollY = 0f
        scrollVelocity = 0f
        pressedCardIdx = -1

        // Color picker slides from left; Weapon, Head, & Map slide from right (or opposite P2)
        val fromRight = when (kind) {
            PickerKind.COLOR_1, PickerKind.COLOR_2 -> false
            PickerKind.WEAPON, PickerKind.HEAD -> playerIdx == 0
            PickerKind.MAP -> true
        }
        slidePanel.fromRight = fromRight
        slidePanel.isOpen = true
        slidePanel.snapTo(if (skipSlide) 1f else 0f)
        rebuildEntries()
        layoutPanel(fromRight)
    }

    fun close() {
        isOpen = false
        slidePanel.isOpen = false
        pendingLockedEntry = null
        pressedCardIdx = -1
    }

    private fun rebuildEntries() {
        val list = mutableListOf(
            PickerEntry(id = "random", name = "Random", unlockCost = 0, colorHex = "#64B5F6", isRandom = true)
        )
        when (activeKind) {
            PickerKind.WEAPON -> weapons.forEach { w ->
                list.add(PickerEntry(w.id, w.name, w.unlockCost, w.colorHex, style = w.type))
            }
            PickerKind.COLOR_1, PickerKind.COLOR_2 -> cosmetics.colors.forEach { c ->
                list.add(PickerEntry(c.id, c.name, c.unlockCost, c.hex))
            }
            PickerKind.HEAD -> cosmetics.heads.forEach { h ->
                list.add(PickerEntry(h.id, h.name, h.unlockCost, "#627B9C", style = h.style))
            }
            PickerKind.MAP -> maps.forEach { m ->
                list.add(PickerEntry(m.id, m.name, 0, "#5496E8", style = m.theme))
            }
        }
        entries = list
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
        if (assets == null || abs(newScale - relScale) > 0.08f) {
            relScale = newScale
            assets?.dispose()
            assets = DesignAssets(relScale)
        }

        val fromRight = when (activeKind) {
            PickerKind.COLOR_1, PickerKind.COLOR_2 -> false
            PickerKind.WEAPON, PickerKind.HEAD -> activePlayerIdx == 0
            PickerKind.MAP -> true
        }
        layoutPanel(fromRight)
    }

    private fun layoutPanel(fromRight: Boolean) {
        val panelW = usableW * 0.365f
        val panelH = usableH * 0.96f
        val panelY = safeB + usableH * 0.02f
        val panelX = if (fromRight) safeL + usableW - panelW - usableW * 0.01f else safeL + usableW * 0.01f
        slidePanel.targetBounds.set(panelX, panelY, panelW, panelH)

        val headerH = panelH * 0.115f
        gridViewport.set(
            panelX + panelW * 0.03f,
            panelY + panelH * 0.025f,
            panelW * 0.94f,
            panelH - headerH - panelH * 0.045f
        )

        val rows = ceil(entries.size / 3f).toInt().coerceAtLeast(1)
        val cellGap = gridViewport.width * 0.035f
        val cardW = (gridViewport.width - cellGap * 2f) / 3f
        val cardH = cardW * 1.15f
        val contentH = rows * cardH + (rows - 1).coerceAtLeast(0) * cellGap
        maxScrollY = max(0f, contentH - gridViewport.height)
        scrollY = scrollY.coerceIn(0f, maxScrollY)

        // Purchase popup centered on screen
        val popW = usableW * 0.38f
        val popH = usableH * 0.42f
        val popX = safeL + (usableW - popW) * 0.5f
        val popY = safeB + (usableH - popH) * 0.5f
        purchasePopup.bounds.set(popX, popY, popW, popH)
        val closeSz = 26f * relScale
        popupCloseBounds.set(popX + popW - closeSz - 8f * relScale, popY + popH - closeSz - 8f * relScale, closeSz, closeSz)

        val btnW = popW * 0.40f
        val btnH = popH * 0.24f
        val btnY = popY + popH * 0.14f
        buyCoinsBtn.bounds.set(popX + popW * 0.07f, btnY, btnW, btnH)
        watchAdBtn.bounds.set(popX + popW * 0.53f, btnY, btnW, btnH)
    }

    fun update(dt: Float) {
        if (!isOpen) return
        slidePanel.update(dt)
        coinCounter.targetCoins = saveManager.getCoins()
        coinCounter.update(dt)

        if (!isDragging && abs(scrollVelocity) > 1f) {
            scrollY = (scrollY + scrollVelocity * dt).coerceIn(0f, maxScrollY)
            if (scrollY <= 0f || scrollY >= maxScrollY) {
                scrollVelocity = 0f
            } else {
                scrollVelocity *= 0.06f.pow(dt)
            }
        }
        buyCoinsBtn.update(dt)
        watchAdBtn.update(dt)
    }

    fun touchDown(x: Float, y: Float): Boolean {
        if (!isOpen) return false

        pendingLockedEntry?.let {
            if (buyCoinsBtn.bounds.contains(x, y)) buyCoinsBtn.pressed = true
            if (watchAdBtn.bounds.contains(x, y)) watchAdBtn.pressed = true
            return true
        }

        val curX = slidePanel.currentX()
        val panelRect = Rectangle(curX, slidePanel.targetBounds.y, slidePanel.targetBounds.width, slidePanel.targetBounds.height)
        if (!panelRect.contains(x, y)) {
            close()
            return true
        }

        if (gridViewport.contains(x, y)) {
            isDragging = true
            dragStartY = y
            lastTouchY = y
            totalDragDist = 0f
            scrollVelocity = 0f
            pressedCardIdx = cardIndexAt(x, y, curX)
        }
        return true
    }

    fun touchDragged(x: Float, y: Float): Boolean {
        if (!isOpen || !isDragging) return isOpen
        val dy = y - lastTouchY
        lastTouchY = y
        totalDragDist += abs(dy)
        if (totalDragDist > 22f * relScale) {
            pressedCardIdx = -1
        }
        // Dragging finger up scrolls down (increases scrollY)
        scrollY = (scrollY + dy).coerceIn(0f, maxScrollY)
        scrollVelocity = dy / 0.016f
        return true
    }

    fun touchUp(x: Float, y: Float): Boolean {
        if (!isOpen) return false

        val locked = pendingLockedEntry
        if (locked != null) {
            val buyWas = buyCoinsBtn.pressed
            val adWas = watchAdBtn.pressed
            buyCoinsBtn.pressed = false
            watchAdBtn.pressed = false

            if (popupCloseBounds.contains(x, y) || !purchasePopup.bounds.contains(x, y)) {
                pendingLockedEntry = null
                return true
            }
            if (buyWas && buyCoinsBtn.bounds.contains(x, y)) {
                val ok = when (activeKind) {
                    PickerKind.WEAPON -> saveManager.unlockWeaponWithCoins(locked.id, locked.unlockCost)
                    else -> saveManager.unlockCosmeticWithCoins(locked.id, locked.unlockCost)
                }
                if (ok) {
                    equipEntry(locked)
                    pendingLockedEntry = null
                }
                return true
            }
            if (adWas && watchAdBtn.bounds.contains(x, y)) {
                onWatchUnlockAd {
                    when (activeKind) {
                        PickerKind.WEAPON -> saveManager.unlockWeaponByAd(locked.id)
                        else -> saveManager.unlockCosmeticByAd(locked.id)
                    }
                    equipEntry(locked)
                    pendingLockedEntry = null
                }
                return true
            }
            return true
        }

        isDragging = false
        val headerClose = closeRectFor(slidePanel.currentX())
        if (headerClose.contains(x, y)) {
            close()
            return true
        }

        if (totalDragDist < 12f * relScale && gridViewport.contains(x, y)) {
            val idx = cardIndexAt(x, y, slidePanel.currentX())
            if (idx in entries.indices) {
                val entry = entries[idx]
                if (isUnlocked(entry)) {
                    equipEntry(entry)
                } else {
                    pendingLockedEntry = entry
                }
            }
        }
        pressedCardIdx = -1
        return true
    }

    private fun isUnlocked(entry: PickerEntry): Boolean {
        if (entry.isRandom || entry.unlockCost <= 0) return true
        return when (activeKind) {
            PickerKind.WEAPON -> saveManager.isWeaponUnlocked(entry.id, entry.unlockCost)
            else -> saveManager.isCosmeticUnlocked(entry.id, entry.unlockCost)
        }
    }

    private fun equipEntry(entry: PickerEntry) {
        val chosen = if (entry.isRandom) {
            val unlockedPool = entries.filter { !it.isRandom && isUnlocked(it) }
            unlockedPool.randomOrNull(Random) ?: entries.firstOrNull { !it.isRandom } ?: entry
        } else {
            entry
        }
        equippedId = chosen.id
        when (activeKind) {
            PickerKind.WEAPON -> onEquipWeapon(activePlayerIdx, chosen.id)
            PickerKind.COLOR_1 -> onEquipColor(activePlayerIdx, 0, chosen.colorHex)
            PickerKind.COLOR_2 -> onEquipColor(activePlayerIdx, 1, chosen.colorHex)
            PickerKind.HEAD -> onEquipHead(activePlayerIdx, chosen.style)
            PickerKind.MAP -> {
                onSelectMap(chosen.id, entry.isRandom)
                close()
            }
        }
    }

    private fun closeRectFor(panelX: Float): Rectangle {
        val headerH = slidePanel.targetBounds.height * 0.115f
        val sz = headerH * 0.56f
        return Rectangle(
            panelX + slidePanel.targetBounds.width - sz - slidePanel.targetBounds.width * 0.05f,
            slidePanel.targetBounds.y + slidePanel.targetBounds.height - headerH * 0.5f - sz * 0.5f,
            sz,
            sz
        )
    }

    private fun cardBoundsAt(index: Int, panelX: Float): Rectangle {
        val gw = slidePanel.targetBounds.width * 0.94f
        val gx = panelX + slidePanel.targetBounds.width * 0.03f
        val cellGap = gw * 0.035f
        val cardW = (gw - cellGap * 2f) / 3f
        val cardH = cardW * 1.15f

        val col = index % 3
        val row = index / 3
        val x = gx + col * (cardW + cellGap)
        val topY = gridViewport.y + gridViewport.height + scrollY
        val y = topY - (row + 1) * cardH - row * cellGap
        return Rectangle(x, y, cardW, cardH)
    }

    private fun cardIndexAt(x: Float, y: Float, panelX: Float): Int {
        for (i in entries.indices) {
            if (cardBoundsAt(i, panelX).contains(x, y)) return i
        }
        return -1
    }

    fun render(sr: ShapeRenderer, camera: OrthographicCamera) {
        if (!isOpen) return
        val currentAssets = assets ?: DesignAssets(relScale).also { assets = it }
        val panelX = slidePanel.currentX()
        val panelY = slidePanel.targetBounds.y
        val panelW = slidePanel.targetBounds.width
        val panelH = slidePanel.targetBounds.height
        val headerH = panelH * 0.115f

        // Update coinCounter bounds inside header
        val coinW = panelW * 0.44f
        val coinH = headerH * 0.56f
        coinCounter.bounds.set(
            panelX + panelW * 0.24f,
            panelY + panelH - headerH * 0.5f - coinH * 0.5f,
            coinW,
            coinH
        )
        closeBounds.set(closeRectFor(panelX))

        sr.projectionMatrix = camera.combined
        sr.begin(ShapeRenderer.ShapeType.Filled)
        // Panel background
        sr.color = DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, panelX - 3f * relScale, panelY - 3f * relScale, panelW + 6f * relScale, panelH + 6f * relScale, 14f * relScale)
        sr.color = DesignTokens.Colors.topBar
        UiPrimitives.drawRoundedRect(sr, panelX, panelY, panelW, panelH, 12f * relScale)

        coinCounter.renderShape(sr)
        // Close X icon shape
        val cx = closeBounds.x + closeBounds.width * 0.5f
        val cy = closeBounds.y + closeBounds.height * 0.5f
        val cr = closeBounds.width * 0.38f
        sr.color = Color.WHITE
        sr.rectLine(cx - cr, cy - cr, cx + cr, cy + cr, 5f * relScale)
        sr.rectLine(cx - cr, cy + cr, cx + cr, cy - cr, 5f * relScale)
        sr.end()

        // Scissored grid cards (convert world/camera units to physical backbuffer pixels)
        val scaleX = Gdx.graphics.backBufferWidth.toFloat() / width.coerceAtLeast(1f)
        val scaleY = Gdx.graphics.backBufferHeight.toFloat() / height.coerceAtLeast(1f)
        val sx = ((panelX + panelW * 0.02f) * scaleX).toInt().coerceAtLeast(0)
        val sy = (gridViewport.y * scaleY).toInt().coerceAtLeast(0)
        val sw = ((panelW * 0.96f) * scaleX).toInt().coerceAtLeast(1)
        val sh = (gridViewport.height * scaleY).toInt().coerceAtLeast(1)

        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glScissor(sx, sy, sw, sh)

        sr.begin(ShapeRenderer.ShapeType.Filled)
        for (i in entries.indices) {
            val rect = cardBoundsAt(i, panelX)
            if (rect.y + rect.height < gridViewport.y || rect.y > gridViewport.y + gridViewport.height) continue
            renderCardShapes(sr, entries[i], rect, i == pressedCardIdx)
        }
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        for (i in entries.indices) {
            val rect = cardBoundsAt(i, panelX)
            if (rect.y + rect.height < gridViewport.y || rect.y > gridViewport.y + gridViewport.height) continue
            renderCardOverlay(batch, currentAssets, entries[i], rect, i == pressedCardIdx)
        }
        batch.end()

        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)

        // Header overlay (unclipped)
        batch.begin()
        coinCounter.renderOverlay(batch, currentAssets, relScale)
        batch.end()

        // Purchase popup modal
        pendingLockedEntry?.let { locked ->
            sr.begin(ShapeRenderer.ShapeType.Filled)
            sr.color = Color(0f, 0f, 0f, 0.55f)
            sr.rect(0f, 0f, width, height)
            purchasePopup.renderShape(sr, relScale)
            buyCoinsBtn.enabled = saveManager.getCoins() >= locked.unlockCost
            buyCoinsBtn.label = "BUY ${locked.unlockCost}"
            buyCoinsBtn.renderShape(sr, relScale)
            watchAdBtn.renderShape(sr, relScale)
            sr.end()

            batch.begin()
            purchasePopup.renderOverlay(batch, currentAssets, relScale)
            BigOutlinedText.drawCenteredFit(
                batch,
                currentAssets.fonts.title,
                "Unlock ${locked.name}?",
                purchasePopup.bounds.x + 16f * relScale,
                purchasePopup.bounds.y + purchasePopup.bounds.height * 0.48f,
                purchasePopup.bounds.width - 32f * relScale,
                purchasePopup.bounds.height * 0.24f
            )
            buyCoinsBtn.renderLabel(batch, currentAssets.fonts.small, relScale)
            watchAdBtn.renderLabel(batch, currentAssets.fonts.small, relScale)
            batch.end()
        }
    }

    private fun renderCardShapes(sr: ShapeRenderer, entry: PickerEntry, baseRect: Rectangle, isPressed: Boolean) {
        val scale = if (isPressed) 0.94f else 1f
        val w = baseRect.width * scale
        val h = baseRect.height * scale
        val x = baseRect.x + (baseRect.width - w) * 0.5f
        val y = baseRect.y + (baseRect.height - h) * 0.5f

        val r = 8f * relScale
        val isSelected = entry.id == equippedId
        sr.color = if (isSelected) DesignTokens.Colors.tileYellow else DesignTokens.Colors.navyOutline
        UiPrimitives.drawRoundedRect(sr, x - 2.5f * relScale, y - 2.5f * relScale, w + 5f * relScale, h + 5f * relScale, r + 2f)

        sr.color = DesignTokens.Colors.cardBody
        UiPrimitives.drawRoundedRect(sr, x, y, w, h, r)

        val stripH = h * 0.19f
        sr.color = DesignTokens.Colors.pillBg
        sr.rect(x, y + h - stripH, w, stripH)
        sr.rect(x, y, w, stripH)

        // Center art inside light-blue area
        val artCx = x + w * 0.5f
        val artCy = y + stripH + (h - stripH * 2f) * 0.5f
        val artSize = (h - stripH * 2f) * 0.68f
        if (!entry.isRandom) {
            when (activeKind) {
                PickerKind.WEAPON -> drawWeaponArt(sr, entry, artCx, artCy, artSize)
                PickerKind.COLOR_1, PickerKind.COLOR_2 -> {
                    val col = runCatching { Color.valueOf(entry.colorHex) }.getOrDefault(Color.CYAN)
                    sr.color = DesignTokens.Colors.navyOutline
                    UiPrimitives.drawRoundedRect(sr, artCx - artSize * 0.54f, artCy - artSize * 0.54f, artSize * 1.08f, artSize * 1.08f, 8f * relScale)
                    sr.color = col
                    UiPrimitives.drawRoundedRect(sr, artCx - artSize * 0.46f, artCy - artSize * 0.46f, artSize * 0.92f, artSize * 0.92f, 6f * relScale)
                }
                PickerKind.HEAD -> drawHeadArt(sr, entry.style, artCx, artCy, artSize)
                PickerKind.MAP -> {
                    val mapDef = maps.firstOrNull { it.id == entry.id }
                    if (mapDef != null) {
                        UiPrimitives.drawMapMiniPreview(
                            sr, mapDef,
                            Rectangle(x + 4f * relScale, y + stripH + 3f * relScale, w - 8f * relScale, h - stripH * 2f - 6f * relScale)
                        )
                    }
                }
            }
        }
    }

    private fun renderCardOverlay(batch: SpriteBatch, assets: DesignAssets, entry: PickerEntry, baseRect: Rectangle, isPressed: Boolean) {
        val scale = if (isPressed) 0.94f else 1f
        val w = baseRect.width * scale
        val h = baseRect.height * scale
        val x = baseRect.x + (baseRect.width - w) * 0.5f
        val y = baseRect.y + (baseRect.height - h) * 0.5f
        val stripH = h * 0.19f

        BigOutlinedText.drawCenteredFit(batch, assets.fonts.small, entry.name, x + 3f * relScale, y + h - stripH, w - 6f * relScale, stripH)

        if (entry.isRandom) {
            assets.icon("icon_dice")?.let { dice ->
                val sz = (h - stripH * 2f) * 0.72f
                batch.draw(dice, x + w * 0.5f - sz * 0.5f, y + stripH + (h - stripH * 2f - sz) * 0.5f, sz, sz)
            }
        }

        // Footer left: dice icon
        assets.icon("icon_dice")?.let { dice ->
            val fsz = stripH * 0.85f
            batch.draw(dice, x + 4f * relScale, y + (stripH - fsz) * 0.5f, fsz, fsz)
        }

        // Footer right: check when unlocked, or price + lock when locked
        val unlocked = isUnlocked(entry)
        val fsz = stripH * 0.82f
        if (unlocked) {
            assets.icon("icon_check")?.let { chk ->
                batch.draw(chk, x + w - fsz - 4f * relScale, y + (stripH - fsz) * 0.5f, fsz, fsz)
            }
        } else {
            assets.icon("icon_lock")?.let { lock ->
                batch.draw(lock, x + w - fsz - 4f * relScale, y + (stripH - fsz) * 0.5f, fsz, fsz)
            }
            BigOutlinedText.drawCenteredFit(
                batch,
                assets.fonts.small,
                "${entry.unlockCost}",
                x + fsz + 6f * relScale,
                y,
                w - fsz * 2f - 12f * relScale,
                stripH
            )
        }
    }

    private fun drawWeaponArt(sr: ShapeRenderer, entry: PickerEntry, cx: Float, cy: Float, s: Float) {
        val c = runCatching { Color.valueOf(entry.colorHex) }.getOrDefault(Color.WHITE)
        val r = s * 0.45f
        when (entry.id) {
            "hammer", "anchor", "axe" -> {
                sr.color = Color.valueOf("#7A5230")
                sr.rectLine(cx - r * 0.7f, cy - r * 0.7f, cx + r * 0.4f, cy + r * 0.4f, 4.5f * relScale)
                sr.color = DesignTokens.Colors.navyOutline
                sr.rect(cx - r * 0.05f, cy + r * 0.05f, r * 0.78f, r * 0.52f)
                sr.color = c
                sr.rect(cx, cy + r * 0.1f, r * 0.68f, r * 0.42f)
            }
            "flail" -> {
                sr.color = Color.LIGHT_GRAY
                sr.rectLine(cx - r * 0.65f, cy - r * 0.65f, cx + r * 0.30f, cy + r * 0.30f, 3f * relScale)
                sr.color = DesignTokens.Colors.navyOutline
                sr.circle(cx + r * 0.42f, cy + r * 0.42f, r * 0.38f, 12)
                sr.color = c
                sr.circle(cx + r * 0.42f, cy + r * 0.42f, r * 0.28f, 12)
            }
            "circular_saw" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.circle(cx, cy, r * 0.72f, 16)
                sr.color = c
                sr.circle(cx, cy, r * 0.60f, 16)
                sr.color = DesignTokens.Colors.tileRed
                sr.circle(cx, cy, r * 0.22f, 10)
            }
            "boots" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.rect(cx - r * 0.45f, cy - r * 0.45f, r * 0.55f, r * 0.90f)
                sr.rect(cx - r * 0.45f, cy - r * 0.45f, r * 0.95f, r * 0.42f)
                sr.color = c
                sr.rect(cx - r * 0.38f, cy - r * 0.38f, r * 0.42f, r * 0.76f)
                sr.rect(cx - r * 0.38f, cy - r * 0.38f, r * 0.82f, r * 0.30f)
            }
            "boxing_gloves" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.circle(cx, cy + r * 0.08f, r * 0.65f, 14)
                sr.color = c
                sr.circle(cx, cy + r * 0.08f, r * 0.54f, 14)
                sr.color = Color.WHITE
                sr.rect(cx - r * 0.35f, cy - r * 0.62f, r * 0.70f, r * 0.24f)
            }
            "bow", "harp" -> {
                sr.color = c
                sr.rectLine(cx - r * 0.25f, cy - r * 0.75f, cx + r * 0.35f, cy, 4f * relScale)
                sr.rectLine(cx + r * 0.35f, cy, cx - r * 0.25f, cy + r * 0.75f, 4f * relScale)
                sr.color = Color.WHITE
                sr.rectLine(cx - r * 0.25f, cy - r * 0.75f, cx - r * 0.25f, cy + r * 0.75f, 2f * relScale)
            }
            "gun", "warp_gun" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.rect(cx - r * 0.55f, cy, r * 1.15f, r * 0.38f)
                sr.rect(cx - r * 0.50f, cy - r * 0.45f, r * 0.34f, r * 0.50f)
                sr.color = c
                sr.rect(cx - r * 0.48f, cy + r * 0.06f, r * 1.00f, r * 0.26f)
            }
            "boomerang" -> {
                sr.color = c
                sr.rectLine(cx - r * 0.55f, cy - r * 0.45f, cx + r * 0.45f, cy + r * 0.15f, 6f * relScale)
                sr.rectLine(cx + r * 0.45f, cy + r * 0.15f, cx - r * 0.25f, cy + r * 0.65f, 6f * relScale)
            }
            "energy_shield" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.circle(cx, cy, r * 0.85f, 16)
                sr.color = c
                sr.circle(cx, cy, r * 0.72f, 16)
                sr.color = Color.WHITE
                sr.circle(cx, cy, r * 0.34f, 12)
            }
            "ice_cream" -> {
                sr.color = Color.valueOf("#E6B87A")
                sr.triangle(cx, cy - r * 0.75f, cx - r * 0.42f, cy + r * 0.05f, cx + r * 0.42f, cy + r * 0.05f)
                sr.color = c
                sr.circle(cx, cy + r * 0.28f, r * 0.46f, 14)
            }
            "bomb", "football", "basketball", "snowball" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.circle(cx, cy - r * 0.08f, r * 0.72f, 16)
                sr.color = if (entry.id == "bomb") Color.valueOf("#37474F") else c
                sr.circle(cx, cy - r * 0.08f, r * 0.62f, 16)
                sr.color = Color.valueOf("#FFB74D")
                if (entry.id == "bomb") sr.circle(cx + r * 0.35f, cy + r * 0.60f, r * 0.18f, 10)
            }
            "guitar" -> {
                sr.color = c
                sr.circle(cx - r * 0.22f, cy - r * 0.22f, r * 0.42f, 14)
                sr.circle(cx - r * 0.04f, cy - r * 0.04f, r * 0.28f, 14)
                sr.color = Color.valueOf("#3E2723")
                sr.rectLine(cx + r * 0.05f, cy + r * 0.05f, cx + r * 0.72f, cy + r * 0.72f, 4f * relScale)
            }
            "laptop" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.rect(cx - r * 0.65f, cy - r * 0.38f, r * 1.3f, r * 0.85f)
                sr.color = c
                sr.rect(cx - r * 0.55f, cy - r * 0.28f, r * 1.1f, r * 0.65f)
            }
            else -> {
                // Sword / Katana / Rapier / Dagger / Scythe / Lance / Nunchucks / Kunai / Grapple / Scepter / Thunderbolt / Magnet
                sr.color = DesignTokens.Colors.navyOutline
                sr.rectLine(cx - r * 0.65f, cy - r * 0.65f, cx + r * 0.70f, cy + r * 0.70f, 7f * relScale)
                sr.color = c
                sr.rectLine(cx - r * 0.60f, cy - r * 0.60f, cx + r * 0.65f, cy + r * 0.65f, 4.5f * relScale)
                sr.color = DesignTokens.Colors.tileYellow
                sr.rectLine(cx - r * 0.55f, cy - r * 0.05f, cx - r * 0.05f, cy - r * 0.55f, 4f * relScale)
            }
        }
    }

    private fun drawHeadArt(sr: ShapeRenderer, style: String, cx: Float, cy: Float, s: Float) {
        val r = s * 0.45f
        when (style) {
            "TOP_HAT" -> {
                sr.color = DesignTokens.Colors.navyOutline
                sr.rect(cx - r * 0.85f, cy - r * 0.35f, r * 1.7f, r * 0.24f)
                sr.rect(cx - r * 0.52f, cy - r * 0.14f, r * 1.04f, r * 0.85f)
                sr.color = DesignTokens.Colors.tileRed
                sr.rect(cx - r * 0.52f, cy - r * 0.12f, r * 1.04f, r * 0.18f)
            }
            "CROWN" -> {
                sr.color = DesignTokens.Colors.tileYellow
                sr.triangle(cx - r * 0.7f, cy - r * 0.3f, cx - r * 0.1f, cy - r * 0.3f, cx - r * 0.6f, cy + r * 0.55f)
                sr.triangle(cx - r * 0.35f, cy - r * 0.3f, cx + r * 0.35f, cy - r * 0.3f, cx, cy + r * 0.7f)
                sr.triangle(cx + r * 0.1f, cy - r * 0.3f, cx + r * 0.7f, cy - r * 0.3f, cx + r * 0.6f, cy + r * 0.55f)
            }
            "HEADBAND" -> {
                sr.color = DesignTokens.Colors.tileRed
                sr.rect(cx - r * 0.75f, cy - r * 0.18f, r * 1.5f, r * 0.36f)
            }
            "WIZARD_HAT" -> {
                sr.color = Color.valueOf("#5E35B1")
                sr.rect(cx - r * 0.85f, cy - r * 0.40f, r * 1.7f, r * 0.22f)
                sr.triangle(cx - r * 0.55f, cy - r * 0.20f, cx + r * 0.55f, cy - r * 0.20f, cx + r * 0.1f, cy + r * 0.80f)
            }
            "VIKING_HELM" -> {
                sr.color = Color.valueOf("#90A4AE")
                sr.circle(cx, cy - r * 0.1f, r * 0.55f, 14)
                sr.color = Color.WHITE
                sr.triangle(cx - r * 0.45f, cy + r * 0.05f, cx - r * 0.25f, cy + r * 0.25f, cx - r * 0.85f, cy + r * 0.70f)
                sr.triangle(cx + r * 0.45f, cy + r * 0.05f, cx + r * 0.25f, cy + r * 0.25f, cx + r * 0.85f, cy + r * 0.70f)
            }
            "HALO" -> {
                sr.color = DesignTokens.Colors.tileYellow
                sr.ellipse(cx - r * 0.65f, cy - r * 0.15f, r * 1.3f, r * 0.42f)
                sr.color = DesignTokens.Colors.cardBody
                sr.ellipse(cx - r * 0.45f, cy - r * 0.05f, r * 0.9f, r * 0.22f)
            }
            "CAP" -> {
                sr.color = DesignTokens.Colors.tileBlue
                sr.circle(cx - r * 0.08f, cy - r * 0.05f, r * 0.52f, 14)
                sr.color = DesignTokens.Colors.navyOutline
                sr.rect(cx, cy - r * 0.25f, r * 0.85f, r * 0.20f)
            }
            "NINJA_HOOD" -> {
                sr.color = Color.valueOf("#263238")
                sr.circle(cx, cy, r * 0.62f, 14)
                sr.color = Color.valueOf("#FFCCBC")
                sr.rect(cx - r * 0.35f, cy - r * 0.05f, r * 0.70f, r * 0.22f)
            }
            else -> {
                sr.color = Color.WHITE
                sr.rectLine(cx - r * 0.45f, cy, cx + r * 0.45f, cy, 4f * relScale)
            }
        }
    }

    fun dispose() {
        batch.dispose()
        assets?.dispose()
        assets = null
    }
}
