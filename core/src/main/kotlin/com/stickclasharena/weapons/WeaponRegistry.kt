package com.stickclasharena.weapons

import com.stickclasharena.data.WeaponDefinition
import com.stickclasharena.data.WeaponsConfig

class WeaponRegistry(config: WeaponsConfig) {
    val definitions: List<WeaponDefinition> = config.weapons

    fun create(id: String): Weapon {
        val def = definitions.firstOrNull { it.id == id } ?: definitions.first()
        return when (def.id) {
            "sword", "laptop", "nunchucks", "guitar", "boxing_gloves", "twin_edge", "scythe", "mace" -> SwordWeapon(def)
            "hammer", "anchor", "battle_axe" -> HammerWeapon(def)
            "spear", "rapier", "staff", "trident" -> SpearWeapon(def)
            "bow", "kunai", "snowball", "boomerang", "shuriken" -> BowWeapon(def)
            "shield", "energy_shield" -> ShieldWeapon(def)
            "bomb", "football_wpn", "basketball_wpn", "gravity_orb" -> BombWeapon(def)
            "hook", "magnet" -> HookWeapon(def)
            "lightning_wand", "thunderbolt", "harp", "flamethrower" -> LightningWandWeapon(def)
            else -> SwordWeapon(def)
        }
    }

    fun nextId(currentId: String): String {
        val idx = definitions.indexOfFirst { it.id == currentId }
        val nextIdx = if (idx < 0) 0 else (idx + 1) % definitions.size
        return definitions[nextIdx].id
    }
}
