package com.ingram.beme.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ingram.beme.domain.model.FeedItem
import com.ingram.beme.domain.model.InlineAd
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag
import com.ingram.beme.ui.theme.*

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
    currentUserHandle: String = "",
    followedHandles: Set<String> = emptySet(),
    onFollowToggle: (targetHandle: String, willFollow: Boolean) -> Unit = { _, _ -> },
    onCreatorClicked: (creatorHandle: String) -> Unit = {},
    onReportPost: (LookPost) -> Unit = {},
    onBlockUser: (targetHandle: String) -> Unit = {},
    emptyStateTitle: String? = null,
    emptyStateMessage: String? = null,
    emptyStateActionLabel: String? = null,
    onEmptyStateAction: () -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val myHandleLower = remember(currentUserHandle) { currentUserHandle.trim().removePrefix("@").lowercase() }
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
        if (feedItems.isEmpty() && emptyStateMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!emptyStateTitle.isNullOrBlank()) {
                            Text(
                                text = emptyStateTitle,
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            text = emptyStateMessage,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                        if (!emptyStateActionLabel.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = onEmptyStateAction,
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                                shape = RoundedCornerShape(9999.dp)
                            ) {
                                Text(
                                    text = emptyStateActionLabel,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        } else {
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
                            val authorClean = item.post.artistHandle.trim().removePrefix("@")
                            val authorLower = authorClean.lowercase()
                            val isOwnPost = myHandleLower.isNotBlank() && authorLower == myHandleLower
                            val isFollowing = followedHandles.contains(authorLower)

                            InteractiveLookCard(
                                post = item.post,
                                onTagClicked = onTagClicked,
                                onViewAllTags = { onViewAllTags(item.post) },
                                onLikeClicked = { onLikeClicked(item.post) },
                                onSaveToVanityClicked = { onSaveToVanityClicked(item.post) },
                                onCommentsClicked = { onCommentsClicked(item.post) },
                                showFollowButton = !isOwnPost && authorClean.isNotBlank(),
                                isFollowing = isFollowing,
                                onFollowToggle = { onFollowToggle(authorClean, !isFollowing) },
                                onCreatorClicked = { onCreatorClicked(authorClean) },
                                onReportPost = { onReportPost(item.post) },
                                onBlockUser = { onBlockUser(authorClean) }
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
}
