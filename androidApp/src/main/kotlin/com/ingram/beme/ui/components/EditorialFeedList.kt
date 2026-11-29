package com.ingram.beme.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ingram.beme.domain.model.FeedItem
import com.ingram.beme.domain.model.InlineAd
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag

@Composable
fun EditorialFeedList(
    feedItems: List<FeedItem>,
    onTagClicked: (ProductTag) -> Unit,
    onViewAllTags: (LookPost) -> Unit,
    onLikeClicked: (LookPost) -> Unit,
    onSaveToVanityClicked: (LookPost) -> Unit,
    onCommentsClicked: (LookPost) -> Unit = {},
    onAdClicked: (InlineAd) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        items(
            items = feedItems,
            key = { item ->
                when (item) {
                    is FeedItem.Look -> "look_${item.post.id}"
                    is FeedItem.Ad -> "ad_${item.ad.id}"
                }
            },
            contentType = { item ->
                when (item) {
                    is FeedItem.Look -> "LOOK_CARD"
                    is FeedItem.Ad -> "AD_CARD"
                }
            }
        ) { item ->
            when (item) {
                is FeedItem.Look -> {
                    InteractiveLookCard(
                        post = item.post,
                        onTagClicked = onTagClicked,
                        onViewAllTags = { onViewAllTags(item.post) },
                        onLikeClicked = { onLikeClicked(item.post) },
                        onSaveToVanityClicked = { onSaveToVanityClicked(item.post) },
                        onCommentsClicked = { onCommentsClicked(item.post) }
                    )
                }
                is FeedItem.Ad -> {
                    InlineAdCard(
                        ad = item.ad,
                        onAdClicked = onAdClicked
                    )
                }
            }
        }
    }
}
