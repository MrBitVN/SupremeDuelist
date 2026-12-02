package com.stickclasharena.weapons

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.CombatEffectManager
import com.stickclasharena.combat.CombatEvent
import com.stickclasharena.combat.ExplosionSystem
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.ProjectileManager
import com.stickclasharena.core.FighterInputState
import com.stickclasharena.data.WeaponDefinition

class WeaponContext(
    val owner: FighterController,
    val world: World,
    val activeHitboxes: MutableList<HitboxComponent>,
    val projectileManager: ProjectileManager,
    val explosionSystem: ExplosionSystem,
    val effects: CombatEffectManager,
    val allHurtboxes: () -> List<HurtboxComponent>
)

interface Weapon {
    val definition: WeaponDefinition
    fun onAttack(ctx: WeaponContext, input: FighterInputState)
    fun onUpdate(ctx: WeaponContext, dt: Float, input: FighterInputState)
    fun onHit(ctx: WeaponContext, target: HurtboxComponent, hitEvent: CombatEvent.HitEvent)
    fun reset()

    val weaponColor: Color
        get() = Color.valueOf(definition.colorHex)
}
