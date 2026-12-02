package com.stickclasharena.data

data class WeaponsConfig(
    val weapons: List<WeaponDefinition>
)

data class WeaponDefinition(
    val id: String,
    val name: String,
    val type: String,
    val damage: Float,
    val knockback: Float,
    val knockbackAngleDeg: Float,
    val cooldown: Float,
    val range: Float,
    val hitboxRadius: Float,
    val activeSeconds: Float,
    val hitStunSeconds: Float,
    val hitStopSeconds: Float,
    val trailDuration: Float,
    val colorHex: String,
    val special: Map<String, Float>
) {
    fun specialFloat(key: String, defaultValue: Float = 0f): Float = special[key] ?: defaultValue
}
