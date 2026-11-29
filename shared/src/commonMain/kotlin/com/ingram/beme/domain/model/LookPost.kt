package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class LookPost(
    val id: String,
    val artistId: String,
    val artistHandle: String,
    val artistName: String,
    val artistAvatarUrl: String,
    val isVerifiedMUA: Boolean = true,
    val location: String? = null,
    val title: String,
    val caption: String,
    val imageUrl: String,
    val imageAspectRatio: Float = 0.75f, // 3:4 or 4:5 editorial portrait
    val timestampMs: Long,
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val bookmarksCount: Int = 0,
    val isLikedByMe: Boolean = false,
    val isSavedToVanity: Boolean = false,
    val tags: List<ProductTag> = emptyList(),
    val totalBundlePrice: Double = tags.sumOf { it.retailPrice }
)
