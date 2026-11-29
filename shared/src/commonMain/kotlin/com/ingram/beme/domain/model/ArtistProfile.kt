package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ArtistProfile(
    val id: String,
    val handle: String,
    val displayName: String,
    val avatarUrl: String,
    val bio: String,
    val location: String,
    val isVerified: Boolean = true,
    val credentials: List<String> = emptyList(), // e.g. "Vogue Beauty", "Sephora Pro", "Met Gala"
    val followersCount: Int = 0,
    val looksCount: Int = 0,
    val artistRating: Float = 5.0f,
    val reviewsCount: Int = 0,
    val bookingEmail: String? = null,
    val proKitHolyGrails: List<ProductTag> = emptyList()
)
