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
 * Default Universal Feed algorithm: deduplicates all global posts and orders newest-first
 * so every user immediately sees posts from all other users in real time.
 */
class ChronologicalUniversalFeedAlgorithm : FeedRankingAlgorithm {
    override fun rank(posts: List<LookPost>, viewer: FeedViewerContext): List<LookPost> {
        return posts
            .distinctBy { it.id }
            .sortedByDescending { it.timestampMs }
    }
}
