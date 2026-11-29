package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class InlineAd(
    val id: String,
    val sponsorName: String,
    val sponsorLogoUrl: String,
    val badgeLabel: String = "Sponsored", // "Ad" / "Sponsored"
    val headline: String,
    val bodyText: String,
    val creativeImageUrl: String,
    val creativeAspectRatio: Float = 1.33f, // 4:3 or 16:9
    val ctaText: String = "Shop Now",
    val destinationUrl: String,
    val isNativeAdMob: Boolean = false,
    val adMobUnitId: String? = null
)

@Serializable
sealed interface FeedItem {
    @Serializable
    data class Look(val post: LookPost) : FeedItem

    @Serializable
    data class Ad(val ad: InlineAd) : FeedItem
}
