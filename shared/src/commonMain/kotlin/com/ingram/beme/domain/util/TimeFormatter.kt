package com.ingram.beme.domain.util

/**
 * Pure Kotlin Multiplatform relative timestamp formatter for posts, comments, and direct messages.
 */
object TimeFormatter {
    fun formatRelative(timestampMs: Long, nowMs: Long, fallback: String = "Just now"): String {
        if (timestampMs <= 0L) return fallback
        val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
        val seconds = diffMs / 1000L
        val minutes = seconds / 60L
        val hours = minutes / 60L
        val days = hours / 24L
        val weeks = days / 7L
        val months = days / 30L
        val years = days / 365L

        return when {
            seconds < 45L -> "Just now"
            minutes < 60L -> "${minutes.coerceAtLeast(1L)}m ago"
            hours < 24L -> "${hours}h ago"
            days < 7L -> "${days}d ago"
            weeks < 5L -> "${weeks}w ago"
            months < 12L -> "${months}mo ago"
            else -> "${years}y ago"
        }
    }
}
