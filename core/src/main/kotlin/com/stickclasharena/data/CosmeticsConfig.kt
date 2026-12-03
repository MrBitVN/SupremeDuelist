package com.stickclasharena.data

data class CosmeticsConfig(
    val colors: List<ColorCosmetic>,
    val heads: List<HeadCosmetic>
)

data class ColorCosmetic(
    val id: String,
    val name: String,
    val hex: String,
    val unlockCost: Int = 0
)

data class HeadCosmetic(
    val id: String,
    val name: String,
    val style: String,
    val unlockCost: Int = 0
)
