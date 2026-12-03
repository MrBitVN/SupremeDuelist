package com.stickclasharena.data

data class MapsConfig(
    val maps: List<MapDefinition>
)

data class MapDefinition(
    val id: String,
    val name: String,
    val theme: String,
    val bounds: MapBounds,
    val camera: MapCameraConfig,
    val spawnPoints: List<Vec2Config>,
    val platforms: List<PlatformConfig>,
    val movingDocks: List<MovingDockConfig>,
    val bouncePads: List<BouncePadConfig>,
    val hazards: List<HazardConfig>,
    val portals: List<PortalPairConfig> = emptyList(),
    val directionalBlocks: List<DirectionalBlockConfig> = emptyList(),
    val breakablePlatforms: List<BreakablePlatformConfig> = emptyList(),
    val rotatingBlades: List<RotatingBladeConfig> = emptyList(),
    val musicTag: String = "battle_theme"
)

data class BreakablePlatformConfig(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val maxHp: Float = 30f,
    val respawnSeconds: Float = 4.0f
)

data class RotatingBladeConfig(
    val x: Float,
    val y: Float,
    val radius: Float = 0.85f,
    val angularSpeedDeg: Float = 180f,
    val damage: Float = 14f,
    val knockback: Float = 65f,
    val cooldownSeconds: Float = 0.7f
)

data class PortalPairConfig(
    val ax: Float,
    val ay: Float,
    val bx: Float,
    val by: Float,
    val radius: Float = 0.85f,
    val cooldownSeconds: Float = 1.1f
)

data class DirectionalBlockConfig(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val dirX: Float,
    val dirY: Float,
    val force: Float
)

data class MapBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val oobY: Float,
    val wallThickness: Float
)

data class MapCameraConfig(
    val minWidth: Float,
    val minHeight: Float,
    val maxWidth: Float,
    val padding: Float,
    val smoothSpeed: Float,
    val offsetY: Float
)

data class Vec2Config(
    val x: Float,
    val y: Float
)

data class PlatformConfig(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val friction: Float,
    val restitution: Float,
    val oneWay: Boolean,
    val surface: String = "NORMAL",
    val conveyorSpeed: Float = 0f
)

data class MovingDockConfig(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val width: Float,
    val height: Float,
    val speed: Float,
    val friction: Float
)

data class BouncePadConfig(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val launchVelocityY: Float,
    val cooldownSeconds: Float
)

data class HazardConfig(
    val kind: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val cycleSeconds: Float,
    val telegraphSeconds: Float,
    val activeSeconds: Float,
    val damage: Float,
    val knockbackX: Float,
    val knockbackY: Float,
    val hitStunSeconds: Float,
    val cooldownSeconds: Float
)
