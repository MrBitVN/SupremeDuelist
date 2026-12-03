package com.stickclasharena.maps

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.utils.JsonReader
import com.stickclasharena.data.MapDefinition

data class MapLayerSpec(
    val file: String,
    val parallax: Float,
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float
)

data class LoadedMapLayer(
    val spec: MapLayerSpec,
    val texture: Texture
)

data class MapVisualConfig(
    val folder: String,
    val mood: String,
    val skyTop: Color,
    val skyBottom: Color,
    val platformFill: Color,
    val platformTop: Color,
    val platformOutline: Color,
    val animatedElement: String,
    val layerSpecs: List<MapLayerSpec>
)

/**
 * Lazy-loads one active map's layered PNGs and layers.json at a time,
 * disposing the previous map's textures to stay strictly under the 4 MB map texture budget.
 */
class MapAssetManager {
    private val jsonReader = JsonReader()
    private var loadedFolder: String? = null
    var visualConfig: MapVisualConfig? = null
        private set
    var layers: List<LoadedMapLayer> = emptyList()
        private set
    var platformTexture: Texture? = null
        private set

    val estimatedTextureMemoryBytes: Long
        get() {
            var bytes = 0L
            for (l in layers) bytes += l.texture.width.toLong() * l.texture.height.toLong() * 4L
            platformTexture?.let { bytes += it.width.toLong() * it.height.toLong() * 4L }
            return bytes
        }

    fun resolveFolder(map: MapDefinition): String {
        val direct = "maps/${map.id}/layers.json"
        if (Gdx.files != null && Gdx.files.internal(direct).exists()) return map.id
        return when (map.theme) {
            "STEPS" -> "steps_platform"
            "DOCK" -> "moving_dock"
            "BOUNCE" -> "bounce_pad"
            "HAZARD" -> "hazard_zone"
            else -> "arena_classic"
        }
    }

    fun ensureLoaded(map: MapDefinition) {
        val folder = resolveFolder(map)
        if (folder == loadedFolder && visualConfig != null) return
        disposeCurrent()

        val jsonPath = "maps/$folder/layers.json"
        val cfg = parseLayersJson(folder, Gdx.files.internal(jsonPath).readString("UTF-8"))
        visualConfig = cfg

        val loaded = mutableListOf<LoadedMapLayer>()
        for (spec in cfg.layerSpecs) {
            val tex = Texture(Gdx.files.internal("maps/$folder/${spec.file}")).apply {
                setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge)
            }
            loaded.add(LoadedMapLayer(spec, tex))
        }
        layers = loaded

        val platFile = Gdx.files.internal("maps/$folder/platform.png")
        if (platFile.exists()) {
            platformTexture = Texture(platFile).apply {
                setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge)
            }
        }
        loadedFolder = folder
    }

    fun parseLayersJson(folder: String, jsonText: String): MapVisualConfig {
        val root = jsonReader.parse(jsonText)
        val specs = mutableListOf<MapLayerSpec>()
        var node = root.get("layers")?.child
        while (node != null) {
            specs.add(
                MapLayerSpec(
                    file = node.getString("file"),
                    parallax = node.getFloat("parallax", 0.2f),
                    offsetX = node.getFloat("offsetX", 0f),
                    offsetY = node.getFloat("offsetY", 0f),
                    scale = node.getFloat("scale", 1f)
                )
            )
            node = node.next
        }
        return MapVisualConfig(
            folder = folder,
            mood = root.getString("mood", "CLASSIC"),
            skyTop = Color.valueOf(root.getString("skyTop", "#2B7DE0")),
            skyBottom = Color.valueOf(root.getString("skyBottom", "#84C2FF")),
            platformFill = Color.valueOf(root.getString("platformFill", "#D86A28")),
            platformTop = Color.valueOf(root.getString("platformTop", "#FFFFFF")),
            platformOutline = Color.valueOf(root.getString("platformOutline", "#0A1526")),
            animatedElement = root.getString("animatedElement", "MOTES"),
            layerSpecs = specs
        )
    }

    private fun disposeCurrent() {
        layers.forEach { it.texture.dispose() }
        layers = emptyList()
        platformTexture?.dispose()
        platformTexture = null
        visualConfig = null
        loadedFolder = null
    }

    fun dispose() {
        disposeCurrent()
    }
}
