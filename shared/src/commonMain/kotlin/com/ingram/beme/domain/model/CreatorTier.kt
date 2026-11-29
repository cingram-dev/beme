package com.ingram.beme.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class CreatorTier(
    val title: String,
    val subtitle: String,
    val badgeSymbol: String,
    val minFollowers: Int,
    val minLikes: Int,
    val perks: List<String>
) {
    RADIANCE_MEMBER(
        title = "Radiance Member",
        subtitle = "Rising Beauty Collector",
        badgeSymbol = "✦",
        minFollowers = 0,
        minLikes = 0,
        perks = listOf("Bespoke Vanity Shelf", "Community Look Discussions", "Direct Formulation Links")
    ),
    LUXE_STYLIST(
        title = "Luxe Stylist",
        subtitle = "Curated Beauty Influencer",
        badgeSymbol = "✦✦ Bronze",
        minFollowers = 250,
        minLikes = 2500,
        perks = listOf("Custom Monogram Profile", "Early Access Brand Drops", "Priority Direct Messaging")
    ),
    HAUTE_CREATOR(
        title = "Haute Creator",
        subtitle = "Verified Runway Artist",
        badgeSymbol = "✦✦✦ Silver",
        minFollowers = 1000,
        minLikes = 10000,
        perks = listOf("Verified Creator Badge", "Explore Grid Spotlights", "Client Consultation Direct Bookings")
    ),
    EDITORIAL_ICON(
        title = "Editorial Icon",
        subtitle = "High-Fashion Tastemaker",
        badgeSymbol = "✦✦✦✦ Gold",
        minFollowers = 5000,
        minLikes = 50000,
        perks = listOf("Official BeMe Brand Partner", "Top Feed Feature Placement", "Bespoke Vanity Collaboration")
    ),
    COUTURE_LEGEND(
        title = "Couture Legend",
        subtitle = "Global Fashion Authority",
        badgeSymbol = "💎 Couture Legend",
        minFollowers = 25000,
        minLikes = 250000,
        perks = listOf("Masterclass Host Privileges", "Global Editorial Showcase", "Signature Product Partnerships")
    );

    companion object {
        fun resolve(followers: Int, likes: Int): CreatorTier {
            return when {
                followers >= COUTURE_LEGEND.minFollowers || likes >= COUTURE_LEGEND.minLikes -> COUTURE_LEGEND
                followers >= EDITORIAL_ICON.minFollowers || likes >= EDITORIAL_ICON.minLikes -> EDITORIAL_ICON
                followers >= HAUTE_CREATOR.minFollowers || likes >= HAUTE_CREATOR.minLikes -> HAUTE_CREATOR
                followers >= LUXE_STYLIST.minFollowers || likes >= LUXE_STYLIST.minLikes -> LUXE_STYLIST
                else -> RADIANCE_MEMBER
            }
        }

        fun nextTier(current: CreatorTier): CreatorTier? {
            val tiers = values()
            val nextIndex = current.ordinal + 1
            return if (nextIndex < tiers.size) tiers[nextIndex] else null
        }
    }
}
