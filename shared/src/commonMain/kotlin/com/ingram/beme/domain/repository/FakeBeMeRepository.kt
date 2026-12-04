package com.ingram.beme.domain.repository

import com.ingram.beme.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class FakeBeMeRepository : BeMeRepository {

    private var currentUserName = "Christopher Ingram"
    private var currentUserHandle = "@chr1st3nd0"
    private var isMUA = false

    private var userFollowers = 1450
    private var userLikes = 18200

    private val sampleTags = listOf(
        ProductTag(
            id = "tag-rare-beauty-joy",
            zone = FacialZone.CHEEKBONES,
            xPercent = 0.68f,
            yPercent = 0.44f,
            brand = "Rare Beauty",
            productName = "Soft Pinch Liquid Blush",
            shadeName = "Joy (Dewy Peach)",
            shadeHex = "#F88379",
            retailPrice = 23.00,
            affiliateUrl = "https://sephora.com/product/rare-beauty-soft-pinch-liquid-blush",
            muaApproved = true,
            techniqueNote = "Dabbed on high cheekbones for that sunkissed golden hour radiance."
        ),
        ProductTag(
            id = "tag-natasha-denona-bronze",
            zone = FacialZone.EYES,
            xPercent = 0.42f,
            yPercent = 0.38f,
            brand = "Natasha Denona",
            productName = "Bronze Eyeshadow Palette",
            shadeName = "Suntan & Silk Foil (15 Pans)",
            shadeHex = "#C68E64",
            retailPrice = 69.00,
            affiliateUrl = "https://sephora.com/product/natasha-denona-bronze-palette",
            muaApproved = true,
            techniqueNote = "Used shades 'Suntan' & 'Silk' for the warm Parisian cut crease."
        ),
        ProductTag(
            id = "tag-fenty-gloss-bomb",
            zone = FacialZone.LIPS,
            xPercent = 0.52f,
            yPercent = 0.64f,
            brand = "Fenty Beauty",
            productName = "Gloss Bomb Universal Lip Luminizer",
            shadeName = "Fenty Glow (Shimmering Rose Nude)",
            shadeHex = "#B3675A",
            retailPrice = 21.00,
            affiliateUrl = "https://fentybeauty.com/products/gloss-bomb",
            muaApproved = true,
            techniqueNote = "High-shine wet reflection tapped on center lip."
        )
    )

    private val sunsetLook = LookPost(
        id = "look-sunset-glamour-01",
        artistId = "artist-beme-beauty",
        artistHandle = "BeMeBeauty",
        artistName = "BeMe Beauty Collective",
        artistAvatarUrl = "https://beme-782f8.web.app/assets/app-icon.png",
        isVerifiedMUA = true,
        location = "Paris Haute Couture Week",
        title = "Sunset Glamour Look",
        caption = "Golden hour radiance meets warm bronze glamour ✨ Recreated this Parisian sunset glow using my favorite products. What do you think of this bronze cut-crease? #BeMeBeauty #SunsetGlam #SunsetLook #CleanLuxury",
        imageUrl = "https://beme-782f8.web.app/assets/phone-screenshot-1.png",
        timestampMs = 1700000002000L,
        likesCount = 14200,
        commentsCount = 4,
        bookmarksCount = 3120,
        isLikedByMe = true,
        isSavedToVanity = false,
        tags = sampleTags
    )

    private val smokyLook = LookPost(
        id = "look-midnight-smoky-02",
        artistId = "artist-pat-mcgrath",
        artistHandle = "PatMcGrathReal",
        artistName = "Pat McGrath",
        artistAvatarUrl = "https://beme-782f8.web.app/assets/app-icon.png",
        isVerifiedMUA = true,
        location = "Milan Runway Backstage",
        title = "Midnight Shimmer Smoky Eye",
        caption = "Couture drama reimagined. Deep espresso pigments layered with ultra-fine celestial glitter. Radiate power.",
        imageUrl = "https://beme-782f8.web.app/assets/phone-screenshot-3.png",
        timestampMs = 1700000001000L,
        likesCount = 28400,
        commentsCount = 2,
        bookmarksCount = 8400,
        isLikedByMe = false,
        isSavedToVanity = true,
        tags = sampleTags.take(2)
    )

    private val sampleInlineAd = InlineAd(
        id = "ad-sephora-pro-collection-01",
        sponsorName = "Sephora Collection",
        sponsorLogoUrl = "https://beme-782f8.web.app/assets/app-icon.png",
        badgeLabel = "Sponsored",
        headline = "The New Haute Radiance Base",
        bodyText = "Infused with botanical squalane and light-refracting pearls. 48 couture formulations crafted for studio cameras.",
        creativeImageUrl = "https://beme-782f8.web.app/assets/phone-screenshot-5.png",
        ctaText = "Explore Collection",
        destinationUrl = "https://sephora.com/brand/sephora-collection",
        isNativeAdMob = true,
        adMobUnitId = "ca-app-pub-3940256099942544/2247696110"
    )

    private val sampleAdMobBeautyBanner = InlineAd(
        id = "ad-charlotte-tilbury-drop-02",
        sponsorName = "Charlotte Tilbury Beauty",
        sponsorLogoUrl = "https://beme-782f8.web.app/assets/app-icon.png",
        badgeLabel = "Ad",
        headline = "Pillow Talk Multi-Glow Highlighter",
        bodyText = "Discover the viral dream glow finish loved by red-carpet makeup artists worldwide.",
        creativeImageUrl = "https://beme-782f8.web.app/assets/phone-screenshot-4.png",
        ctaText = "Shop VIP Access",
        destinationUrl = "https://charlottetilbury.com/pillow-talk",
        isNativeAdMob = true,
        adMobUnitId = "ca-app-pub-3940256099942544/2247696110"
    )

    private val feedState = MutableStateFlow(listOf(sunsetLook, smokyLook))

    // Personal user posts
    private val userPostsState = MutableStateFlow(
        listOf(
            sunsetLook.copy(
                id = "look-my-post-01",
                artistId = "artist-me",
                artistHandle = "chr1st3nd0",
                artistName = "Christopher Ingram",
                title = "Parisian Golden Hour Glow",
                caption = "Sunset couture radiance created with warm bronze palettes and peach liquid blush. My go-to signature look for runway events.",
                likesCount = 840,
                commentsCount = 28
            ),
            smokyLook.copy(
                id = "look-my-post-02",
                artistId = "artist-me",
                artistHandle = "chr1st3nd0",
                artistName = "Christopher Ingram",
                title = "Celestial Shimmer Cut Crease",
                caption = "Deep espresso layered with starlight shimmer. Bold, structural eye artistry crafted for evening galas.",
                likesCount = 612,
                commentsCount = 14
            )
        )
    )

    // Comments database
    private val commentsState = MutableStateFlow<Map<String, List<LookComment>>>(
        mapOf(
            "look-sunset-glamour-01" to listOf(
                LookComment(
                    id = "c1",
                    lookId = "look-sunset-glamour-01",
                    authorName = "Sofia Laurent",
                    authorHandle = "@sofialaurent_mua",
                    isVerifiedMUA = true,
                    content = "The skin finish is completely breathtaking. Did you layer squalane primer beneath the base?",
                    timestamp = "1h ago",
                    likesCount = 184,
                    isLikedByMe = true
                ),
                LookComment(
                    id = "c2",
                    lookId = "look-sunset-glamour-01",
                    authorName = "Elena Rostova",
                    authorHandle = "@elena_couture",
                    isVerifiedMUA = true,
                    content = "That bronze palette blends like silk velvet. A true masterclass in Parisian golden warmth ✦",
                    timestamp = "3h ago",
                    likesCount = 112,
                    isLikedByMe = false
                ),
                LookComment(
                    id = "c3",
                    lookId = "look-sunset-glamour-01",
                    authorName = "Chloe Bennett",
                    authorHandle = "@chloe_beauty",
                    isVerifiedMUA = false,
                    content = "Obsessed with that center-lip wet shine! Immediately adding Fenty Glow to my Vanity Shelf ✨",
                    timestamp = "5h ago",
                    likesCount = 76,
                    isLikedByMe = false
                ),
                LookComment(
                    id = "c4",
                    lookId = "look-sunset-glamour-01",
                    authorName = "Marcus Vance",
                    authorHandle = "@marcusv_art",
                    isVerifiedMUA = false,
                    content = "The lighting captures every nuance of the cut crease. Absolutely stellar work.",
                    timestamp = "6h ago",
                    likesCount = 39,
                    isLikedByMe = false
                )
            ),
            "look-midnight-smoky-02" to listOf(
                LookComment(
                    id = "c5",
                    lookId = "look-midnight-smoky-02",
                    authorName = "Julian Vance",
                    authorHandle = "@julian_beauty",
                    isVerifiedMUA = true,
                    content = "Iconic Pat McGrath signature drama. The espresso pigment payoff is unrivaled 🖤",
                    timestamp = "2h ago",
                    likesCount = 245,
                    isLikedByMe = true
                ),
                LookComment(
                    id = "c6",
                    lookId = "look-midnight-smoky-02",
                    authorName = "Sasha Grey",
                    authorHandle = "@sasha_glam",
                    isVerifiedMUA = false,
                    content = "That celestial glitter reflection on the center lid is hypnotic!",
                    timestamp = "4h ago",
                    likesCount = 89,
                    isLikedByMe = false
                )
            )
        )
    )

    // Chat threads
    private val chatThreadsState = MutableStateFlow(
        listOf(
            ChatThread(
                id = "thread-beme-studio",
                recipientName = "BeMe Studio Concierge",
                recipientHandle = "BeMeBeauty",
                isVerifiedMUA = true,
                lastMessage = "Your Paris masterclass invitation is confirmed! ✨",
                lastTimestamp = "12m ago",
                unreadCount = 1,
                messages = listOf(
                    ChatMessage(
                        id = "m1",
                        senderHandle = "BeMeBeauty",
                        text = "Welcome to BeMe Haute Beauty! We've unlocked your bespoke creator suite.",
                        timestamp = "10:30 AM",
                        isMe = false
                    ),
                    ChatMessage(
                        id = "m2",
                        senderHandle = "chr1st3nd0",
                        text = "Thank you! Thrilled to showcase my curated portfolio looks here ✨",
                        timestamp = "10:32 AM",
                        isMe = true
                    ),
                    ChatMessage(
                        id = "m3",
                        senderHandle = "BeMeBeauty",
                        text = "Here is the masterclass inspiration board for this season's couture runway:",
                        timestamp = "10:35 AM",
                        isMe = false,
                        attachmentType = AttachmentType.PHOTO,
                        attachmentMediaRes = "look_sunset_glamour"
                    ),
                    ChatMessage(
                        id = "m4",
                        senderHandle = "BeMeBeauty",
                        text = "Your Paris masterclass invitation is confirmed! ✨",
                        timestamp = "10:45 AM",
                        isMe = false
                    )
                )
            ),
            ChatThread(
                id = "thread-pat-mcgrath",
                recipientName = "Pat McGrath",
                recipientHandle = "@PatMcGrathReal",
                isVerifiedMUA = true,
                lastMessage = "Sending you the backstage swatch video right now!",
                lastTimestamp = "2h ago",
                unreadCount = 0,
                messages = listOf(
                    ChatMessage(
                        id = "pm1",
                        senderHandle = "@PatMcGrathReal",
                        text = "Darling! Have you tested the new celestial shimmer pigment layered over espresso?",
                        timestamp = "8:15 AM",
                        isMe = false
                    ),
                    ChatMessage(
                        id = "pm2",
                        senderHandle = "@chr1st3nd0",
                        text = "Yes, Pat! The multi-dimensional light reflection is extraordinary under studio flash.",
                        timestamp = "8:20 AM",
                        isMe = true
                    ),
                    ChatMessage(
                        id = "pm3",
                        senderHandle = "@PatMcGrathReal",
                        text = "Sending you the backstage swatch video right now!",
                        timestamp = "8:25 AM",
                        isMe = false,
                        attachmentType = AttachmentType.VIDEO,
                        attachmentMediaRes = "look_smoky",
                        videoDuration = "0:38"
                    )
                )
            ),
            ChatThread(
                id = "thread-sephora-concierge",
                recipientName = "Sephora Pro Concierge",
                recipientHandle = "@SephoraPro",
                isVerifiedMUA = true,
                lastMessage = "Your exact curated formulations from Sunset Glamour are in stock.",
                lastTimestamp = "4h ago",
                unreadCount = 0,
                messages = listOf(
                    ChatMessage(
                        id = "s1",
                        senderHandle = "@SephoraPro",
                        text = "Hello! Your Vanity Shelf formulation alerts have been updated.",
                        timestamp = "6:00 AM",
                        isMe = false
                    ),
                    ChatMessage(
                        id = "s2",
                        senderHandle = "@SephoraPro",
                        text = "Your exact curated formulations from Sunset Glamour are in stock.",
                        timestamp = "6:05 AM",
                        isMe = false
                    )
                )
            )
        )
    )

    override fun getEditorialFeed(): Flow<List<LookPost>> = feedState.asStateFlow()

    override fun getUnifiedFeed(): Flow<List<FeedItem>> = feedState.map { posts ->
        val items = mutableListOf<FeedItem>()
        posts.forEachIndexed { index, post ->
            items.add(FeedItem.Look(post))
            if (index == 0) {
                items.add(FeedItem.Ad(sampleInlineAd))
            } else if (index == 2) {
                items.add(FeedItem.Ad(sampleAdMobBeautyBanner))
            }
        }
        items
    }

    override fun getLookById(lookId: String): Flow<LookPost?> =
        feedState.map { posts -> posts.find { it.id == lookId } }

    override fun getArtistProfile(handle: String): Flow<ArtistProfile?> =
        MutableStateFlow(null)

    override suspend fun toggleLikeLook(lookId: String) {
        feedState.value = feedState.value.map { post ->
            if (post.id == lookId) {
                val newLiked = !post.isLikedByMe
                post.copy(
                    isLikedByMe = newLiked,
                    likesCount = if (newLiked) post.likesCount + 1 else post.likesCount - 1
                )
            } else post
        }
    }

    override suspend fun toggleSaveToVanity(lookId: String) {
        feedState.value = feedState.value.map { post ->
            if (post.id == lookId) {
                post.copy(isSavedToVanity = !post.isSavedToVanity)
            } else post
        }
    }

    fun setCurrentUser(name: String, handle: String, isMUA: Boolean) {
        val cleanHandle = handle.trim().removePrefix("@")
        val oldCleanHandle = this.currentUserHandle.trim().removePrefix("@")
        this.currentUserName = name
        this.currentUserHandle = cleanHandle
        this.isMUA = isMUA

        // Update any local posts authored by the old handle when user renames
        if (oldCleanHandle.isNotBlank() && cleanHandle.isNotBlank() && !oldCleanHandle.equals(cleanHandle, ignoreCase = true)) {
            feedState.value = feedState.value.map { post ->
                if (post.artistHandle.removePrefix("@").equals(oldCleanHandle, ignoreCase = true)) {
                    post.copy(artistHandle = cleanHandle, artistName = name.ifBlank { cleanHandle })
                } else post
            }
            userPostsState.value = userPostsState.value.map { post ->
                if (post.artistHandle.removePrefix("@").equals(oldCleanHandle, ignoreCase = true)) {
                    post.copy(artistHandle = cleanHandle, artistName = name.ifBlank { cleanHandle })
                } else post
            }
        }

        if (isMUA && cleanHandle.isNotBlank()) {
            val userPost = sunsetLook.copy(
                id = "look-user-featured-01",
                artistId = "artist-$cleanHandle",
                artistHandle = cleanHandle,
                artistName = name.ifBlank { cleanHandle },
                location = "Verified Haute Artistry",
                caption = "Golden hour radiance meets warm bronze glamour ✨ Recreated this Parisian sunset glow using my favorite products. What do you think of this bronze cut-crease? #BeMeBeauty #SunsetGlam #CleanLuxury"
            )
            feedState.value = listOf(userPost, smokyLook)
        } else {
            feedState.value = listOf(sunsetLook, smokyLook)
        }
    }

    override suspend fun publishLook(post: LookPost) {
        feedState.value = listOf(post) + feedState.value.filterNot { it.id == post.id }
        userPostsState.value = listOf(post) + userPostsState.value.filterNot { it.id == post.id }
    }

    override suspend fun trackAdClick(adId: String, destinationUrl: String) {
        println("Inline Ad click logged: $adId -> $destinationUrl")
    }

    // ─── COMMENTS ─────────────────────────────────────────────────────────────
    override fun getCommentsForLook(lookId: String): Flow<List<LookComment>> =
        commentsState.map { map ->
            (map[lookId] ?: emptyList()).sortedByDescending { it.likesCount }
        }

    override suspend fun addComment(
        lookId: String,
        content: String,
        authorName: String,
        authorHandle: String,
        isMUA: Boolean
    ) {
        val newComment = LookComment(
            id = "c-${System.currentTimeMillis()}",
            lookId = lookId,
            authorName = authorName,
            authorHandle = authorHandle,
            isVerifiedMUA = isMUA,
            content = content,
            timestamp = "Just now",
            likesCount = 0,
            isLikedByMe = false
        )
        val currentList = commentsState.value[lookId] ?: emptyList()
        val updatedMap = commentsState.value.toMutableMap()
        updatedMap[lookId] = listOf(newComment) + currentList
        commentsState.value = updatedMap

        // Increment count on look
        feedState.value = feedState.value.map { post ->
            if (post.id == lookId) post.copy(commentsCount = post.commentsCount + 1) else post
        }
        userPostsState.value = userPostsState.value.map { post ->
            if (post.id == lookId) post.copy(commentsCount = post.commentsCount + 1) else post
        }
    }

    override suspend fun toggleCommentLike(commentId: String) {
        val updatedMap = commentsState.value.mapValues { (_, comments) ->
            comments.map { comment ->
                if (comment.id == commentId) {
                    val newLiked = !comment.isLikedByMe
                    comment.copy(
                        isLikedByMe = newLiked,
                        likesCount = if (newLiked) comment.likesCount + 1 else comment.likesCount - 1
                    )
                } else comment
            }
        }
        commentsState.value = updatedMap
    }

    // ─── PERSONAL POSTS ───────────────────────────────────────────────────────
    override fun getUserPosts(): Flow<List<LookPost>> = userPostsState.asStateFlow()

    override suspend fun updateUserPost(postId: String, newTitle: String, newCaption: String, newLocation: String?) {
        userPostsState.value = userPostsState.value.map { post ->
            if (post.id == postId) post.copy(
                title = newTitle,
                caption = newCaption,
                location = newLocation ?: post.location
            ) else post
        }
        feedState.value = feedState.value.map { post ->
            if (post.id == postId) post.copy(
                title = newTitle,
                caption = newCaption,
                location = newLocation ?: post.location
            ) else post
        }
    }

    override suspend fun deleteUserPost(postId: String) {
        userPostsState.value = userPostsState.value.filter { it.id != postId }
        feedState.value = feedState.value.filter { it.id != postId }
    }

    override suspend fun updateLookTags(lookId: String, tags: List<ProductTag>) {
        userPostsState.value = userPostsState.value.map { post ->
            if (post.id == lookId) post.copy(tags = tags) else post
        }
        feedState.value = feedState.value.map { post ->
            if (post.id == lookId) post.copy(tags = tags) else post
        }
    }

    // ─── CHAT & DIRECT MESSAGING ──────────────────────────────────────────────
    override fun getChatThreads(): Flow<List<ChatThread>> = chatThreadsState.asStateFlow()

    override suspend fun sendMessage(
        threadId: String,
        text: String,
        attachmentType: AttachmentType,
        attachmentMediaRes: String?,
        videoDuration: String?
    ) {
        val newMsg = ChatMessage(
            id = "m-${System.currentTimeMillis()}",
            senderHandle = currentUserHandle,
            text = text,
            timestamp = "Just now",
            isMe = true,
            attachmentType = attachmentType,
            attachmentMediaRes = attachmentMediaRes,
            videoDuration = videoDuration
        )
        chatThreadsState.value = chatThreadsState.value.map { thread ->
            if (thread.id == threadId) {
                thread.copy(
                    lastMessage = when (attachmentType) {
                        AttachmentType.PHOTO -> if (text.isNotBlank()) text else "📷 Photo attached"
                        AttachmentType.VIDEO -> if (text.isNotBlank()) text else "📹 Video attached ($videoDuration)"
                        else -> text
                    },
                    lastTimestamp = "Just now",
                    messages = thread.messages + newMsg
                )
            } else thread
        }
    }

    // ─── CREATOR TIERS ────────────────────────────────────────────────────────
    override fun getUserFollowersCount(): Int = userFollowers
    override fun getUserTotalLikes(): Int = userLikes
}
