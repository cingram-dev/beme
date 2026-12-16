package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class LookComment(
    val id: String,
    val lookId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String? = null,
    val isVerifiedMUA: Boolean = false,
    val content: String,
    val timestamp: String,
    val timestampMs: Long = 0L,
    val likesCount: Int = 0,
    val isLikedByMe: Boolean = false
)
