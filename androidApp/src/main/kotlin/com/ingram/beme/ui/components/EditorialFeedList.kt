package com.ingram.beme.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ingram.beme.domain.model.FeedItem
import com.ingram.beme.domain.model.InlineAd
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorialFeedList(
    feedItems: List<FeedItem>,
    onTagClicked: (ProductTag) -> Unit,
    onViewAllTags: (LookPost) -> Unit,
    onLikeClicked: (LookPost) -> Unit,
    onSaveToVanityClicked: (LookPost) -> Unit,
    onCommentsClicked: (LookPost) -> Unit = {},
    onAdClicked: (InlineAd) -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val topItemKey = remember(feedItems) {
        when (val first = feedItems.firstOrNull()) {
            is FeedItem.Look -> first.post.id
            is FeedItem.Ad -> first.ad.id
            null -> null
        }
    }
    var previousTopKey by remember { mutableStateOf<String?>(null) }

    // Always snap to index 0 when the newest universal post arrives at the top
    // (prevents LazyColumn key-anchoring from hiding newly loaded posts above the viewport)
    LaunchedEffect(topItemKey) {
        if (topItemKey != null && topItemKey != previousTopKey) {
            listState.scrollToItem(0)
            previousTopKey = topItemKey
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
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
}
