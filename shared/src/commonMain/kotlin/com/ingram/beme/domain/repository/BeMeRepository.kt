package com.ingram.beme.domain.repository

import com.ingram.beme.domain.model.*
import kotlinx.coroutines.flow.Flow

interface BeMeRepository {
    fun getEditorialFeed(): Flow<List<LookPost>>
    fun getUnifiedFeed(): Flow<List<FeedItem>>
    fun getLookById(lookId: String): Flow<LookPost?>
    fun getArtistProfile(handle: String): Flow<ArtistProfile?>
    suspend fun toggleLikeLook(lookId: String)
    suspend fun toggleSaveToVanity(lookId: String)
    suspend fun publishLook(post: LookPost)
    suspend fun trackAdClick(adId: String, destinationUrl: String)

    // Comments sorted with most liked at the top
    fun getCommentsForLook(lookId: String): Flow<List<LookComment>>
    suspend fun addComment(lookId: String, content: String, authorName: String, authorHandle: String, isMUA: Boolean)
    suspend fun toggleCommentLike(commentId: String)

    // Personal user posts for gallery & editing/deleting & tagging
    fun getUserPosts(): Flow<List<LookPost>>
    suspend fun updateUserPost(postId: String, newTitle: String, newCaption: String, newLocation: String? = null)
    suspend fun deleteUserPost(postId: String)
    suspend fun updateLookTags(lookId: String, tags: List<ProductTag>)

    // Direct Messaging with photos & videos
    fun getChatThreads(): Flow<List<ChatThread>>
    suspend fun sendMessage(threadId: String, text: String, attachmentType: AttachmentType, attachmentMediaRes: String?, videoDuration: String?)

    // Tier stats
    fun getUserFollowersCount(): Int
    fun getUserTotalLikes(): Int
}
