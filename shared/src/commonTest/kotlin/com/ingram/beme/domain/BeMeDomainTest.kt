package com.ingram.beme.domain

import com.ingram.beme.domain.model.CreatorTier
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.ranking.ChronologicalUniversalFeedAlgorithm
import com.ingram.beme.domain.ranking.FeedViewerContext
import com.ingram.beme.domain.ranking.FollowingFeedAlgorithm
import com.ingram.beme.domain.util.TimeFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BeMeDomainTest {

    private fun samplePost(id: String, handle: String, ts: Long) = LookPost(
        id = id,
        artistId = "artist-$handle",
        artistHandle = handle,
        artistName = handle,
        artistAvatarUrl = "",
        title = "Look $id",
        caption = "Caption $id",
        imageUrl = "",
        timestampMs = ts
    )

    @Test
    fun universalFeed_deduplicatesAndBoostsFollowedCreators() {
        val algo = ChronologicalUniversalFeedAlgorithm()
        val p1 = samplePost("1", "alice", 1_000_000L)
        val p1Dup = samplePost("1", "alice", 1_000_000L)
        val p2 = samplePost("2", "@Bob", 2_000_000L)
        val p3 = samplePost("3", "charlie", 3_000_000L)

        val ranked = algo.rank(
            posts = listOf(p1, p1Dup, p2, p3),
            viewer = FeedViewerContext(viewerHandle = "viewer", followedHandles = setOf("bob"))
        )

        assertEquals(3, ranked.size)
        assertEquals("2", ranked[0].id, "Followed creator Bob should be boosted to top")
        assertEquals("3", ranked[1].id, "Newer unfollowed post comes next")
        assertEquals("1", ranked[2].id)
    }

    @Test
    fun followingFeed_filtersStrictlyToFollowedHandlesCaseInsensitive() {
        val algo = FollowingFeedAlgorithm()
        val p1 = samplePost("1", "@Chr1st3nd0", 1_000L)
        val p2 = samplePost("2", "BeautyCollector", 2_000L)
        val p3 = samplePost("3", "someoneElse", 3_000L)

        val emptyRanked = algo.rank(listOf(p1, p2, p3), FeedViewerContext(followedHandles = emptySet()))
        assertTrue(emptyRanked.isEmpty())

        val ranked = algo.rank(
            listOf(p1, p2, p3),
            FeedViewerContext(followedHandles = setOf("chr1st3nd0", "@beautycollector"))
        )
        assertEquals(listOf("2", "1"), ranked.map { it.id })
    }

    @Test
    fun timeFormatter_formatsRelativeIntervalsAccurately() {
        val now = 1_800_000_000_000L
        assertEquals("Just now", TimeFormatter.formatRelative(now - 10_000L, now))
        assertEquals("5m ago", TimeFormatter.formatRelative(now - 5 * 60_000L, now))
        assertEquals("3h ago", TimeFormatter.formatRelative(now - 3 * 3_600_000L, now))
        assertEquals("2d ago", TimeFormatter.formatRelative(now - 2 * 86_400_000L, now))
        assertEquals("2w ago", TimeFormatter.formatRelative(now - 14 * 86_400_000L, now))
        assertEquals("Recently", TimeFormatter.formatRelative(0L, now, "Recently"))
    }

    @Test
    fun creatorTier_resolvesMilestonesCorrectly() {
        assertEquals(CreatorTier.RADIANCE_MEMBER, CreatorTier.resolve(0, 0))
        assertEquals(CreatorTier.LUXE_STYLIST, CreatorTier.resolve(300, 0))
        assertEquals(CreatorTier.HAUTE_CREATOR, CreatorTier.resolve(1_500, 0))
        assertEquals(CreatorTier.BEAUTY_ICON, CreatorTier.resolve(6_000, 0))
        assertEquals(CreatorTier.COUTURE_LEGEND, CreatorTier.resolve(30_000, 0))
    }
}
