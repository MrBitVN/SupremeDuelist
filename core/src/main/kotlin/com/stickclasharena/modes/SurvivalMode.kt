package com.stickclasharena.modes

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.World
import com.stickclasharena.ai.AiController
import com.stickclasharena.characters.FighterController
import com.stickclasharena.combat.CombatEffectManager
import com.stickclasharena.combat.ExplosionSystem
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.ProjectileManager
import com.stickclasharena.data.AiConfig
import com.stickclasharena.data.BalanceConfig
import com.stickclasharena.data.SaveManager
import com.stickclasharena.data.SurvivalBuffConfig
import com.stickclasharena.data.SurvivalConfig
import com.stickclasharena.data.SurvivalEnemyTypeConfig
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.physics.OutOfBoundsDetector
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.RagdollState
import com.stickclasharena.weapons.WeaponContext
import com.stickclasharena.weapons.WeaponRegistry
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

enum class SurvivalState {
    FIGHTING,
    BUFF_SELECT,
    GAME_OVER,
    PAUSED
}

data class SurvivalEnemy(
    val fighter: FighterController,
    val ai: AiController,
    val typeConfig: SurvivalEnemyTypeConfig,
    val weaponCtx: WeaponContext,
    val color: Color,
    var offStageTimer: Float = 0f
)

/**
 * Endless Survival Waves mode with hard simultaneous enemy cap,
 * Boss waves every 10 waves, 1-of-3 random buffs, off-stage safeguard,
 * and persistent per-weapon high scores.
 */
class SurvivalMode(
    private val balance: BalanceConfig,
    private val aiConfig: AiConfig,
    private val weaponRegistry: WeaponRegistry,
    private val saveManager: SaveManager
) {
    val cfg: SurvivalConfig = aiConfig.survival

    var state: SurvivalState = SurvivalState.FIGHTING
        private set
    private var stateBeforePause: SurvivalState = SurvivalState.FIGHTING

    var wave: Int = 1
        private set
    var coinsEarned: Int = 0
        private set
    var isNewHighScore: Boolean = false
        private set
    var bestWaveForWeapon: Int = 0
        private set
    var revivesRemaining: Int = 1
        private set

    var offeredBuffs: List<SurvivalBuffConfig> = emptyList()
        private set

    val activeEnemies = mutableListOf<SurvivalEnemy>()
    private val pendingQueue = mutableListOf<SurvivalEnemyTypeConfig>()
    private var spawnTimer = 0f
    private var nextEnemyFighterId = 10

    val remainingEnemiesCount: Int
        get() = activeEnemies.size + pendingQueue.size

    fun startRun(
        world: World,
        builtMap: MapBuilder.BuiltMap,
        player: FighterController,
        playerWeaponId: String
    ) {
        clearEnemies(world)
        wave = 1
        coinsEarned = 0
        isNewHighScore = false
        revivesRemaining = aiConfig.survival.let { 1 }
        bestWaveForWeapon = saveManager.getBestWave(playerWeaponId)
        nextEnemyFighterId = 10
        player.atkMultiplier = player.character?.stats?.damageMultiplier ?: 1f
        player.speedMultiplier = player.character?.stats?.speedMultiplier ?: 1f
        val startMaxHp = balance.combat.baseMaxHp * (player.character?.stats?.hpMultiplier ?: 1f)
        player.hurtbox.reset(startMaxHp)
        startWave(builtMap)
    }

    fun pause() {
        if (state == SurvivalState.PAUSED || state == SurvivalState.GAME_OVER) return
        stateBeforePause = state
        state = SurvivalState.PAUSED
    }

    fun resume() {
        if (state != SurvivalState.PAUSED) return
        state = stateBeforePause
    }

    fun totalEnemiesForWave(waveNum: Int): Int {
        return min(cfg.maxEnemiesPerWave, cfg.baseEnemyCount + (waveNum - 1) / cfg.enemiesPerWaveStep)
    }

    fun pickThreeRandomBuffs(random: Random = Random.Default): List<SurvivalBuffConfig> {
        return cfg.buffs.shuffled(random).take(3)
    }

    private fun startWave(builtMap: MapBuilder.BuiltMap) {
        state = SurvivalState.FIGHTING
        pendingQueue.clear()
        val total = totalEnemiesForWave(wave)
        val regularTypes = cfg.enemyTypes.filter { it.id != "BOSS" }
        val bossType = cfg.enemyTypes.firstOrNull { it.id == "BOSS" }

        val isBossWave = cfg.bossWaveInterval > 0 && wave % cfg.bossWaveInterval == 0
        if (isBossWave && bossType != null) {
            pendingQueue.add(bossType)
        }
        while (pendingQueue.size < total) {
            pendingQueue.add(regularTypes[Random.nextInt(regularTypes.size)])
        }
        spawnTimer = 0f
    }

    fun update(
        dt: Float,
        world: World,
        builtMap: MapBuilder.BuiltMap,
        oobDetector: OutOfBoundsDetector,
        player: FighterController,
        playerWeaponId: String,
        activeHitboxes: MutableList<HitboxComponent>,
        projectileManager: ProjectileManager,
        explosionSystem: ExplosionSystem,
        effectManager: CombatEffectManager
    ) {
        if (state != SurvivalState.FIGHTING) return

        // Check player death / OOB
        oobDetector.check(player.rig) {
            player.hurtbox.hp = 0f
        }
        if (player.hurtbox.isDefeated || player.rig.state == RagdollState.KO || player.rig.state == RagdollState.OOB) {
            endRun(playerWeaponId)
            return
        }

        // Remove defeated or OOB enemies
        val iter = activeEnemies.iterator()
        while (iter.hasNext()) {
            val enemy = iter.next()
            oobDetector.check(enemy.fighter.rig) {
                enemy.fighter.hurtbox.hp = 0f
            }
            if (enemy.fighter.hurtbox.isDefeated ||
                enemy.fighter.rig.state == RagdollState.KO ||
                enemy.fighter.rig.state == RagdollState.OOB
            ) {
                enemy.fighter.rig.destroy(world)
                iter.remove()
            }
        }

        // Off-stage stuck safeguard
        val mainPlatform = builtMap.definition.platforms.firstOrNull()
        val safeHalfW = (mainPlatform?.width ?: 16f) * 0.48f
        val safeFloorY = (mainPlatform?.y ?: -2.2f) - 0.5f
        for (enemy in activeEnemies) {
            val pos = enemy.fighter.rig.torso.position
            if (abs(pos.x) > safeHalfW || pos.y < safeFloorY) {
                enemy.offStageTimer += dt
                if (enemy.offStageTimer >= cfg.offStageRelocateSeconds) {
                    enemy.offStageTimer = 0f
                    val sp = builtMap.definition.spawnPoints[Random.nextInt(builtMap.definition.spawnPoints.size)]
                    for (body in enemy.fighter.rig.allBodies) {
                        body.setTransform(sp.x, sp.y, 0f)
                        body.setLinearVelocity(0f, 0f)
                        body.angularVelocity = 0f
                    }
                    enemy.fighter.rig.state = RagdollState.ALIVE
                }
            } else {
                enemy.offStageTimer = 0f
            }
        }

        // Spawn queued enemies up to maxSimultaneousEnemies
        if (pendingQueue.isNotEmpty() && activeEnemies.size < cfg.maxSimultaneousEnemies) {
            spawnTimer -= dt
            if (spawnTimer <= 0f) {
                spawnNextEnemy(
                    world, builtMap, player,
                    activeHitboxes, projectileManager, explosionSystem, effectManager
                )
                spawnTimer = cfg.spawnDelaySeconds
            }
        }

        // Update enemy AI inputs
        for (enemy in activeEnemies) {
            enemy.ai.update(dt)
            enemy.fighter.captureFrameInput(enemy.ai.poll())
        }

        // Check wave cleared
        if (pendingQueue.isEmpty() && activeEnemies.isEmpty()) {
            coinsEarned += cfg.coinsPerWaveCleared + wave * 2
            offeredBuffs = pickThreeRandomBuffs()
            state = SurvivalState.BUFF_SELECT
        }
    }

    fun selectBuff(index: Int, player: FighterController, builtMap: MapBuilder.BuiltMap) {
        if (state != SurvivalState.BUFF_SELECT || index !in offeredBuffs.indices) return
        val buff = offeredBuffs[index]
        when (buff.id) {
            "MAX_HP" -> {
                player.hurtbox.maxHp += buff.value
                player.hurtbox.hp = (player.hurtbox.hp + buff.value).coerceAtMost(player.hurtbox.maxHp)
            }
            "ATK_UP" -> player.atkMultiplier += buff.value
            "SPEED_UP" -> player.speedMultiplier += buff.value
            "HEAL" -> {
                val healMult = player.character?.stats?.healMultiplier ?: 1f
                val healAmt = player.hurtbox.maxHp * buff.value * healMult
                player.hurtbox.hp = (player.hurtbox.hp + healAmt).coerceAtMost(player.hurtbox.maxHp)
            }
        }
        wave++
        startWave(builtMap)
    }

    private fun spawnNextEnemy(
        world: World,
        builtMap: MapBuilder.BuiltMap,
        player: FighterController,
        activeHitboxes: MutableList<HitboxComponent>,
        projectileManager: ProjectileManager,
        explosionSystem: ExplosionSystem,
        effectManager: CombatEffectManager
    ) {
        val typeCfg = pendingQueue.removeAt(0)
        val spawns = builtMap.definition.spawnPoints
        val sp = spawns[nextEnemyFighterId % spawns.size]
        val fid = nextEnemyFighterId++

        val rig = RagdollBuilder.build(world, fid, Vector2(sp.x, sp.y), balance.ragdoll)
        val hpScale = 1f + (wave - 1) * cfg.hpScalePerWave
        val dmgScale = 1f + (wave - 1) * cfg.damageScalePerWave
        val spdScale = 1f + (wave - 1) * cfg.speedScalePerWave

        val maxHp = balance.combat.baseMaxHp * typeCfg.hpMultiplier * hpScale
        val hurtbox = HurtboxComponent(fid, rig, maxHp)
        val weaponId = typeCfg.weapons[Random.nextInt(typeCfg.weapons.size)]
        val fighter = FighterController(fid, rig, hurtbox, balance, weaponRegistry.create(weaponId)).apply {
            atkMultiplier = typeCfg.damageMultiplier * dmgScale
            speedMultiplier = typeCfg.speedMultiplier * spdScale
        }

        lateinit var enemyRef: SurvivalEnemy
        val ai = AiController(
            difficulty = aiConfig.get(typeCfg.difficulty),
            selfProvider = { enemyRef.fighter },
            targetProvider = { player },
            mapProvider = { builtMap }
        )
        val hurtboxProvider = { listOf(player.hurtbox) + activeEnemies.map { it.fighter.hurtbox } }
        val ctx = WeaponContext(
            fighter, world, activeHitboxes, projectileManager,
            explosionSystem, effectManager, hurtboxProvider
        )
        enemyRef = SurvivalEnemy(fighter, ai, typeCfg, ctx, Color.valueOf(typeCfg.colorHex))
        activeEnemies.add(enemyRef)
    }

    fun revivePlayer(player: FighterController, builtMap: MapBuilder.BuiltMap) {
        if (state != SurvivalState.GAME_OVER || revivesRemaining <= 0) return
        revivesRemaining--
        val sp = builtMap.definition.spawnPoints.first()
        for (body in player.rig.allBodies) {
            body.setTransform(sp.x, sp.y, 0f)
            body.setLinearVelocity(0f, 0f)
            body.angularVelocity = 0f
        }
        player.rig.state = RagdollState.ALIVE
        player.hurtbox.hp = player.hurtbox.maxHp
        player.hurtbox.invulnerableTimer = 2.0f
        state = SurvivalState.FIGHTING
    }

    private fun endRun(playerWeaponId: String) {
        state = SurvivalState.GAME_OVER
        saveManager.addCoins(coinsEarned)
        isNewHighScore = saveManager.recordSurvivalWave(playerWeaponId, wave)
        bestWaveForWeapon = saveManager.getBestWave(playerWeaponId)
    }

    fun clearEnemies(world: World) {
        activeEnemies.forEach { it.fighter.rig.destroy(world) }
        activeEnemies.clear()
        pendingQueue.clear()
    }
}
