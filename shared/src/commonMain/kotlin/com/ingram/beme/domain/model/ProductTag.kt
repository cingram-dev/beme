package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class FacialZone {
    PINPOINT,
    CHEEKBONES,
    EYES,
    LIPS,
    BROWS,
    BASE_SKIN,
    CONTOUR
}

@Serializable
data class ProductTag(
    val id: String,
    val zone: FacialZone,
    val xPercent: Float, // 0.0f - 1.0f relative image coordinates
    val yPercent: Float, // 0.0f - 1.0f relative image coordinates
    val brand: String,
    val productName: String,
    val shadeName: String,
    val shadeHex: String,
    val retailPrice: Double,
    val affiliateUrl: String,
    val muaApproved: Boolean = true,
    val techniqueNote: String? = null
)
