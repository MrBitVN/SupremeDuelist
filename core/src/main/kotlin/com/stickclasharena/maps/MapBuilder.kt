package com.stickclasharena.maps

import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.PolygonShape
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.MapsConfig
import com.stickclasharena.data.RagdollConfig

class MapRegistry(config: MapsConfig) {
    val maps: List<MapDefinition> = config.maps

    fun get(id: String): MapDefinition = maps.firstOrNull { it.id == id } ?: maps.first()

    fun nextId(currentId: String): String {
        val idx = maps.indexOfFirst { it.id == currentId }
        val next = if (idx < 0) 0 else (idx + 1) % maps.size
        return maps[next].id
    }
}

/**
 * Builds Box2D terrain, one-way platforms, moving docks, bounce pads, hazards, and boundary walls.
 */
object MapBuilder {
    data class BuiltMap(
        val definition: MapDefinition,
        val staticBodies: List<Body>,
        val movingDocks: List<MovingDockEntity>,
        val bouncePads: List<BouncePadEntity>,
        val hazards: List<HazardEntity>,
        val portals: List<PortalPairEntity> = emptyList(),
        val directionalBlocks: List<DirectionalBlockEntity> = emptyList(),
        val breakablePlatforms: List<BreakablePlatformEntity> = emptyList(),
        val rotatingBlades: List<RotatingBladeEntity> = emptyList(),
        val conveyors: List<ConveyorPlatformEntity> = emptyList()
    ) {
        fun destroy(world: World) {
            staticBodies.forEach { world.destroyBody(it) }
            movingDocks.forEach { world.destroyBody(it.body) }
            breakablePlatforms.forEach { world.destroyBody(it.body) }
        }
    }

    fun build(world: World, map: MapDefinition, ragdollConfig: RagdollConfig): BuiltMap {
        val staticBodies = mutableListOf<Body>()

        for (p in map.platforms) {
            val bodyDef = BodyDef().apply {
                type = BodyDef.BodyType.StaticBody
                position.set(p.x, p.y)
            }
            val body = world.createBody(bodyDef)
            val shape = PolygonShape().apply {
                setAsBox(p.width * 0.5f, p.height * 0.5f)
            }
            val fixtureDef = FixtureDef().apply {
                this.shape = shape
                friction = p.friction
                restitution = p.restitution
                filter.categoryBits = ragdollConfig.terrainCategoryBits
            }
            val fixture = body.createFixture(fixtureDef)
            fixture.userData = PlatformTag(p.oneWay, p.y + p.height * 0.5f)
            shape.dispose()
            staticBodies.add(body)
        }

        val docks = map.movingDocks.map { dc ->
            val bodyDef = BodyDef().apply {
                type = BodyDef.BodyType.KinematicBody
                position.set(dc.startX, dc.startY)
            }
            val body = world.createBody(bodyDef)
            val shape = PolygonShape().apply {
                setAsBox(dc.width * 0.5f, dc.height * 0.5f)
            }
            val fixtureDef = FixtureDef().apply {
                this.shape = shape
                friction = dc.friction
                restitution = 0.05f
                filter.categoryBits = ragdollConfig.terrainCategoryBits
            }
            body.createFixture(fixtureDef)
            shape.dispose()
            MovingDockEntity(dc, body)
        }

        val pads = map.bouncePads.map { BouncePadEntity(it) }
        val hazards = map.hazards.map { HazardEntity(it) }
        val portals = map.portals.map { PortalPairEntity(it) }
        val dirBlocks = map.directionalBlocks.map { DirectionalBlockEntity(it) }
        val breakables = map.breakablePlatforms.map { bc ->
            val bodyDef = BodyDef().apply {
                type = BodyDef.BodyType.StaticBody
                position.set(bc.x, bc.y)
            }
            val body = world.createBody(bodyDef)
            val shape = PolygonShape().apply { setAsBox(bc.width * 0.5f, bc.height * 0.5f) }
            val fixtureDef = FixtureDef().apply {
                this.shape = shape
                friction = 0.6f
                restitution = 0.05f
                filter.categoryBits = ragdollConfig.terrainCategoryBits
            }
            val f = body.createFixture(fixtureDef)
            f.userData = PlatformTag(false, bc.y + bc.height * 0.5f)
            shape.dispose()
            BreakablePlatformEntity(bc, body)
        }
        val blades = map.rotatingBlades.map { RotatingBladeEntity(it) }
        val conveyors = map.platforms.filter { kotlin.math.abs(it.conveyorSpeed) >= 0.01f }.map { ConveyorPlatformEntity(it) }

        val b = map.bounds
        val wallHeight = b.maxY - b.minY
        val wallCenterY = (b.maxY + b.minY) * 0.5f
        val halfWall = b.wallThickness * 0.5f

        staticBodies.add(
            createWall(world, b.minX - halfWall, wallCenterY, b.wallThickness, wallHeight, ragdollConfig.wallCategoryBits)
        )
        staticBodies.add(
            createWall(world, b.maxX + halfWall, wallCenterY, b.wallThickness, wallHeight, ragdollConfig.wallCategoryBits)
        )

        return BuiltMap(map, staticBodies, docks, pads, hazards, portals, dirBlocks, breakables, blades, conveyors)
    }

    private fun createWall(
        world: World,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        categoryBits: Short
    ): Body {
        val bodyDef = BodyDef().apply {
            type = BodyDef.BodyType.StaticBody
            position.set(x, y)
        }
        val body = world.createBody(bodyDef)
        val shape = PolygonShape().apply {
            setAsBox(width * 0.5f, height * 0.5f)
        }
        val fixtureDef = FixtureDef().apply {
            this.shape = shape
            friction = 0f
            restitution = 0.2f
            filter.categoryBits = categoryBits
        }
        body.createFixture(fixtureDef)
        shape.dispose()
        return body
    }
}
