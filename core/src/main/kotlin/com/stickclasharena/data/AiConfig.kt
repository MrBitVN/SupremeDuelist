package com.stickclasharena.data

enum class AiDifficulty(val key: String) {
    EASY("EASY"),
    NORMAL("NORMAL"),
    HARD("HARD");

    fun next(): AiDifficulty = when (this) {
        EASY -> NORMAL
        NORMAL -> HARD
        HARD -> EASY
    }
}

data class AiDifficultyConfig(
    val label: String,
    val reactionDelaySeconds: Float,
    val aimErrorDegrees: Float,
    val aggression: Float,
    val dodgeChance: Float,
    val blockChance: Float,
    val jumpProbability: Float,
    val recoveryJumpProbability: Float,
    val hazardAvoidRadius: Float,
    val preferredRangeScale: Float,
    val winCoins: Int,
    val loseCoins: Int
)

data class SurvivalEnemyTypeConfig(
    val id: String,
    val name: String,
    val hpMultiplier: Float,
    val damageMultiplier: Float,
    val speedMultiplier: Float,
    val difficulty: AiDifficulty,
    val weapons: List<String>,
    val colorHex: String
)

data class SurvivalBuffConfig(
    val id: String,
    val label: String,
    val value: Float
)

data class SurvivalConfig(
    val maxSimultaneousEnemies: Int,
    val baseEnemyCount: Int,
    val enemiesPerWaveStep: Int,
    val maxEnemiesPerWave: Int,
    val hpScalePerWave: Float,
    val damageScalePerWave: Float,
    val speedScalePerWave: Float,
    val bossWaveInterval: Int,
    val coinsPerWaveCleared: Int,
    val offStageRelocateSeconds: Float,
    val spawnDelaySeconds: Float,
    val enemyTypes: List<SurvivalEnemyTypeConfig>,
    val buffs: List<SurvivalBuffConfig>
)

data class AiConfig(
    val difficulties: Map<AiDifficulty, AiDifficultyConfig>,
    val survival: SurvivalConfig
) {
    fun get(difficulty: AiDifficulty): AiDifficultyConfig =
        difficulties[difficulty] ?: difficulties.values.first()
}
