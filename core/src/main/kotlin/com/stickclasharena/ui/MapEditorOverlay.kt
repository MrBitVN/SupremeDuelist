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
import com.stickclasharena.data.BouncePadConfig
import com.stickclasharena.data.DirectionalBlockConfig
import com.stickclasharena.data.HazardConfig
import com.stickclasharena.data.MapBounds
import com.stickclasharena.data.MapCameraConfig
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.MovingDockConfig
import com.stickclasharena.data.PlatformConfig
import com.stickclasharena.data.PortalPairConfig
import com.stickclasharena.data.Vec2Config
import kotlin.math.max

enum class EditorTool(val label: String) {
    PLATFORM("Platform"),
    MOVING_BLOCK("Moving Block"),
    PORTAL("Portal Pair"),
    LASER("Laser"),
    DIRECTIONAL("Dir Block"),
    BOUNCE("Bounce Pad");

    fun next(): EditorTool = values()[(ordinal + 1) % values().size]
}

/**
 * Interactive Map Editor allowing placement of platforms, moving blocks,
 * portal pairs, lasers, directional blocks, and bounce pads.
 */
class MapEditorOverlay(
    private val onBack: () -> Unit,
    private val onPlayCustomMap: (MapDefinition) -> Unit
) : InputAdapter() {

    private val camera = OrthographicCamera()
    private val batch by lazy { SpriteBatch() }
    private val font by lazy { BitmapFont().apply { data.setScale(1.2f) } }
    private val touchPoint = Vector3()
    private var glInitialized = false
    private var density = 1f

    var activeTool: EditorTool = EditorTool.PLATFORM
        private set

    private val platforms = mutableListOf(
        PlatformConfig(0f, -2.4f, 18f, 1.1f, 0.8f, 0.05f, false)
    )
    private val movingDocks = mutableListOf<MovingDockConfig>()
    private val portals = mutableListOf<PortalPairConfig>()
    private val hazards = mutableListOf<HazardConfig>()
    private val dirBlocks = mutableListOf<DirectionalBlockConfig>()
    private val bouncePads = mutableListOf<BouncePadConfig>()

    private val backBtn = Rectangle()
    private val toolBtn = Rectangle()
    private val clearBtn = Rectangle()
    private val playBtn = Rectangle()
    private val canvasRect = Rectangle()

    fun resize(width: Int, height: Int) {
        camera.setToOrtho(false, width.toFloat(), height.toFloat())
        camera.update()
        density = max(1f, Gdx.graphics.density)

        val bh = 38f * density
        val topY = height - bh - 12f * density
        backBtn.set(14f * density, topY, 90f * density, bh)
        toolBtn.set(116f * density, topY, 190f * density, bh)
        clearBtn.set(318f * density, topY, 96f * density, bh)
        playBtn.set(width - 130f * density, topY, 116f * density, bh)
        canvasRect.set(14f * density, 14f * density, width - 28f * density, topY - 24f * density)
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        camera.unproject(touchPoint.set(screenX.toFloat(), screenY.toFloat(), 0f))
        val x = touchPoint.x
        val y = touchPoint.y

        if (backBtn.contains(x, y)) { onBack(); return true }
        if (toolBtn.contains(x, y)) { activeTool = activeTool.next(); return true }
        if (clearBtn.contains(x, y)) {
            platforms.clear()
            platforms.add(PlatformConfig(0f, -2.4f, 18f, 1.1f, 0.8f, 0.05f, false))
            movingDocks.clear(); portals.clear(); hazards.clear(); dirBlocks.clear(); bouncePads.clear()
            return true
        }
        if (playBtn.contains(x, y)) {
            onPlayCustomMap(buildMapDefinition())
            return true
        }
        if (canvasRect.contains(x, y)) {
            val wx = ((x - canvasRect.x) / canvasRect.width - 0.5f) * 28f
            val wy = ((y - canvasRect.y) / canvasRect.height - 0.45f) * 16f
            placeItem(wx, wy)
            return true
        }
        return true
    }

    fun placeItem(wx: Float, wy: Float) {
        when (activeTool) {
            EditorTool.PLATFORM -> platforms.add(PlatformConfig(wx, wy, 4.5f, 0.45f, 0.8f, 0.05f, true))
            EditorTool.MOVING_BLOCK -> movingDocks.add(MovingDockConfig(wx - 2f, wy, wx + 2f, wy, 3.6f, 0.5f, 1.4f, 0.9f))
            EditorTool.PORTAL -> portals.add(PortalPairConfig(wx, wy, -wx, wy, 0.85f, 1.1f))
            EditorTool.LASER -> hazards.add(HazardConfig("LASER", wx, wy, 6.0f, 0.32f, 4.5f, 0.8f, 1.2f, 14f, 40f, 40f, 0.35f, 0.6f))
            EditorTool.DIRECTIONAL -> dirBlocks.add(DirectionalBlockConfig(wx, wy, 2.4f, 2.0f, 0f, 1f, 340f))
            EditorTool.BOUNCE -> bouncePads.add(BouncePadConfig(wx, wy, 2.2f, 0.35f, 18.5f, 0.35f))
        }
    }

    fun buildMapDefinition(): MapDefinition = MapDefinition(
        id = "custom_editor_map",
        name = "Custom Arena",
        theme = "CLASSIC",
        bounds = MapBounds(-16.5f, 16.5f, -10f, 15f, -7.8f, 1f),
        camera = MapCameraConfig(27f, 15.5f, 35f, 5.5f, 6f, 1.5f),
        spawnPoints = listOf(Vec2Config(-4.5f, 0.2f), Vec2Config(4.5f, 0.2f), Vec2Config(-2f, 0.2f), Vec2Config(2f, 0.2f)),
        platforms = platforms.toList(),
        movingDocks = movingDocks.toList(),
        bouncePads = bouncePads.toList(),
        hazards = hazards.toList(),
        portals = portals.toList(),
        directionalBlocks = dirBlocks.toList()
    )

    fun render(sr: ShapeRenderer) {
        glInitialized = true
        sr.projectionMatrix = camera.combined
        sr.begin(ShapeRenderer.ShapeType.Filled)
        sr.color = Color(0.06f, 0.08f, 0.12f, 1f)
        sr.rect(0f, 0f, camera.viewportWidth, camera.viewportHeight)

        UiPrimitives.drawMapMiniPreview(sr, buildMapDefinition(), canvasRect)
        UiPrimitives.drawCartoonButton(sr, backBtn, Color(0.30f, 0.36f, 0.46f, 1f))
        UiPrimitives.drawCartoonButton(sr, toolBtn, Color(0.22f, 0.46f, 0.78f, 1f))
        UiPrimitives.drawCartoonButton(sr, clearBtn, Color(0.72f, 0.28f, 0.28f, 1f))
        UiPrimitives.drawCartoonButton(sr, playBtn, Color(0.20f, 0.72f, 0.42f, 1f))
        sr.end()

        batch.projectionMatrix = camera.combined
        batch.begin()
        font.color = Color.WHITE
        font.draw(batch, "Back", backBtn.x + 22f * density, backBtn.y + 24f * density)
        font.draw(batch, "Tool: ${activeTool.label}", toolBtn.x + 12f * density, toolBtn.y + 24f * density)
        font.draw(batch, "Clear", clearBtn.x + 24f * density, clearBtn.y + 24f * density)
        font.draw(batch, "Play Map", playBtn.x + 18f * density, playBtn.y + 24f * density)
        font.draw(batch, "Tap canvas to place ${activeTool.label}", canvasRect.x + 14f * density, canvasRect.y + 24f * density)
        batch.end()
    }

    fun dispose() {
        if (glInitialized) {
            batch.dispose()
            font.dispose()
        }
    }
}
