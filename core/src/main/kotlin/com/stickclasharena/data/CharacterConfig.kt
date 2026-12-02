package com.stickclasharena.data

import com.badlogic.gdx.graphics.Color

data class CharacterStats(
    val hpMultiplier: Float = 1f,
    val damageMultiplier: Float = 1f,
    val speedMultiplier: Float = 1f,
    val knockbackMultiplier: Float = 1f,
    val dashMultiplier: Float = 1f,
    val rangeMultiplier: Float = 1f,
    val attackSpeedMultiplier: Float = 1f,
    val healMultiplier: Float = 1f,
    val armorReduction: Float = 0f,
    val jumpMultiplier: Float = 1f
)

data class CharacterDefinition(
    val id: String,
    val name: String,
    val bodyColorHex: String,
    val accentColorHex: String,
    val trailColorHex: String,
    val accessory: String,
    val trailType: String,
    val statSummary: String,
    val unlockCost: Int,
    val stats: CharacterStats
) {
    val bodyColor: Color get() = Color.valueOf(bodyColorHex)
    val accentColor: Color get() = Color.valueOf(accentColorHex)
    val trailColor: Color get() = Color.valueOf(trailColorHex)
}

data class CharactersConfig(
    val characters: List<CharacterDefinition>
)

class CharacterRegistry(config: CharactersConfig) {
    val all: List<CharacterDefinition> = config.characters

    fun get(id: String): CharacterDefinition =
        all.firstOrNull { it.id == id } ?: all.first()

    fun nextId(currentId: String): String {
        val idx = all.indexOfFirst { it.id == currentId }
        val next = if (idx < 0) 0 else (idx + 1) % all.size
        return all[next].id
    }
}
