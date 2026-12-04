package com.ingram.beme.domain.ranking

import com.ingram.beme.domain.model.LookPost

/**
 * Context about the current viewer passed to the universal feed ranking algorithm.
 * Ready to power personalized ranking signals (follows, preferred brands, location, engagement history).
 */
data class FeedViewerContext(
    val viewerHandle: String = "",
    val isMUA: Boolean = false,
    val followedHandles: Set<String> = emptySet(),
    val preferredBrands: Set<String> = emptySet(),
    val location: String? = null
)

/**
 * Pluggable ranking contract for BeMe's Universal Feed.
 * Swap implementations later to introduce personalized, trending, or hybrid recommendation ranking
 * without modifying any UI or data-sync layers.
 */
interface FeedRankingAlgorithm {
    fun rank(posts: List<LookPost>, viewer: FeedViewerContext): List<LookPost>
}

/**
 * Universal Feed algorithm: deduplicates all global posts and orders newest-first,
 * prioritizing posts from creators the viewer follows while still surfacing universal discovery.
 */
class ChronologicalUniversalFeedAlgorithm : FeedRankingAlgorithm {
    override fun rank(posts: List<LookPost>, viewer: FeedViewerContext): List<LookPost> {
        val followedNormalized = viewer.followedHandles
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        return posts
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<LookPost> { post ->
                    val authorNorm = post.artistHandle.trim().removePrefix("@").lowercase()
                    val isFollowed = followedNormalized.contains(authorNorm)
                    // Give followed creators a recency boost (e.g. +24h priority window) so their posts pop up at the top
                    if (isFollowed) post.timestampMs + 86_400_000L else post.timestampMs
                }.thenByDescending { it.timestampMs }
            )
    }
}

/**
 * Following-only Feed algorithm: shows posts strictly from users the viewer follows, newest first.
 */
class FollowingFeedAlgorithm : FeedRankingAlgorithm {
    override fun rank(posts: List<LookPost>, viewer: FeedViewerContext): List<LookPost> {
        val followedNormalized = viewer.followedHandles
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        if (followedNormalized.isEmpty()) return emptyList()

        return posts
            .distinctBy { it.id }
            .filter { post ->
                followedNormalized.contains(post.artistHandle.trim().removePrefix("@").lowercase())
            }
            .sortedByDescending { it.timestampMs }
    }
}
