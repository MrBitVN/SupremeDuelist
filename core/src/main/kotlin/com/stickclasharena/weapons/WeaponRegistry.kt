package com.stickclasharena.weapons

import com.stickclasharena.data.WeaponDefinition
import com.stickclasharena.data.WeaponsConfig

class WeaponRegistry(config: WeaponsConfig) {
    val definitions: List<WeaponDefinition> = config.weapons

    private val legacyAliases = mapOf(
        "spear" to "lance",
        "shield" to "energy_shield",
        "hook" to "grapple",
        "lightning_wand" to "thunderbolt",
        "football_wpn" to "football",
        "basketball_wpn" to "basketball"
    )

    fun create(id: String): Weapon {
        val resolvedId = legacyAliases[id] ?: id
        val def = definitions.firstOrNull { it.id == resolvedId } ?: definitions.first()
        return when (def.behavior) {
            "MELEE_SWING" -> MeleeSwingWeapon(def)
            "THRUST" -> ThrustWeapon(def)
            "HEAVY_SLAM" -> HeavySlamWeapon(def)
            "CHAIN_FLAIL" -> ChainFlailWeapon(def)
            "CONTINUOUS_SAW" -> ContinuousSawWeapon(def)
            "CHARGED_SHOT" -> ChargedShotWeapon(def)
            "RAPID_FIRE" -> RapidFireWeapon(def)
            "RETURNING_PROJECTILE" -> ReturningProjectileWeapon(def)
            "THROWN_PROJECTILE" -> ThrownProjectileWeapon(def)
            "SHIELD_BLOCK" -> ShieldBlockWeapon(def)
            "GRAPPLE" -> GrappleWeapon(def)
            "AREA_PULSE" -> AreaPulseWeapon(def)
            "FIELD_EFFECT" -> FieldEffectWeapon(def)
            else -> MeleeSwingWeapon(def)
        }
    }

    fun nextId(currentId: String): String {
        val resolvedId = legacyAliases[currentId] ?: currentId
        val idx = definitions.indexOfFirst { it.id == resolvedId }
        val nextIdx = if (idx < 0) 0 else (idx + 1) % definitions.size
        return definitions[nextIdx].id
    }
}
