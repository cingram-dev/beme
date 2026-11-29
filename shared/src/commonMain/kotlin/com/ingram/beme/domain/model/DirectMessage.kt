package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AttachmentType {
    NONE, PHOTO, VIDEO
}

@Serializable
data class ChatMessage(
    val id: String,
    val senderHandle: String,
    val text: String,
    val timestamp: String,
    val isMe: Boolean,
    val attachmentType: AttachmentType = AttachmentType.NONE,
    val attachmentMediaRes: String? = null,
    val videoDuration: String? = null
)

@Serializable
data class ChatThread(
    val id: String,
    val recipientName: String,
    val recipientHandle: String,
    val recipientAvatarRes: Int? = null,
    val isVerifiedMUA: Boolean = false,
    val lastMessage: String,
    val lastTimestamp: String,
    val unreadCount: Int = 0,
    val messages: List<ChatMessage> = emptyList()
)
