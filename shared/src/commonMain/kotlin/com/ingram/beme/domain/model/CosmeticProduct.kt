package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class CosmeticProduct(
    val id: String,
    val brand: String,
    val name: String,
    val category: String, // "Blush", "Palette", "Lipstick", "Primer", "Foundation"
    val retailPrice: Double,
    val availableShades: List<ProductShade> = emptyList(),
    val retailerUrl: String,
    val affiliateRatePercent: Double = 12.0
)

@Serializable
data class ProductShade(
    val name: String,
    val hexColor: String,
    val finish: String // "Dewy", "Matte", "Shimmer", "Metallic"
)
