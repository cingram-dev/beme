package com.ingram.beme.ui.components

import android.net.Uri
import android.util.Base64
import java.io.File
import java.nio.ByteBuffer
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingram.beme.R
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag
import com.ingram.beme.domain.util.TimeFormatter
import com.ingram.beme.ui.theme.*

/**
 * Shared image model resolver supporting:
 * - Firestore universal base64 data URIs (data:image/...;base64,...) -> ByteBuffer (natively supported by Coil 2.x ByteBufferFetcher)
 * - Firebase Storage & CDN HTTPS URLs
 * - Local Android content:// and file:// URIs / raw paths
 * - Drawable fallbacks
 */
fun resolveLookImageData(imageUrl: String, fallbackDrawable: Int): Any {
    if (imageUrl.startsWith("data:image", ignoreCase = true)) {
        val commaIdx = imageUrl.indexOf(',')
        if (commaIdx != -1) {
            return try {
                val bytes = Base64.decode(imageUrl.substring(commaIdx + 1), Base64.DEFAULT)
                ByteBuffer.wrap(bytes)
            } catch (_: Throwable) {
                fallbackDrawable
            }
        }
    }
    return when {
        imageUrl.startsWith("content:") || imageUrl.startsWith("file:") || imageUrl.startsWith("/") -> {
            if (imageUrl.startsWith("/")) Uri.fromFile(File(imageUrl)) else Uri.parse(imageUrl)
        }
        imageUrl.startsWith("http://") || imageUrl.startsWith("https://") -> imageUrl
        imageUrl.contains("smoky") -> R.drawable.look_smoky
        imageUrl.contains("sunset") -> R.drawable.look_sunset_glamour
        else -> fallbackDrawable
    }
}

@Composable
fun InteractiveLookCard(
    post: LookPost,
    onTagClicked: (ProductTag) -> Unit,
    onViewAllTags: () -> Unit,
    onLikeClicked: () -> Unit,
    onSaveToVanityClicked: () -> Unit,
    onCommentsClicked: () -> Unit = {},
    showFollowButton: Boolean = false,
    isFollowing: Boolean = false,
    onFollowToggle: () -> Unit = {},
    onCreatorClicked: () -> Unit = {},
    onReportPost: () -> Unit = {},
    onBlockUser: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showPins by remember { mutableStateOf(true) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val displayUsername = remember(post.artistHandle) { post.artistHandle.removePrefix("@") }
    val relativeTime = remember(post.timestampMs) {
        TimeFormatter.formatRelative(post.timestampMs, System.currentTimeMillis(), "")
    }

    val avatarRequest = remember(post.artistAvatarUrl) {
        val avatarData = resolveLookImageData(post.artistAvatarUrl, R.drawable.app_logo)
        ImageRequest.Builder(context)
            .data(avatarData)
            .memoryCacheKey("avatar_${post.artistHandle}_${post.artistAvatarUrl.hashCode()}")
            .crossfade(true)
            .placeholder(R.drawable.app_logo)
            .error(R.drawable.app_logo)
            .fallback(R.drawable.app_logo)
            .build()
    }

    val defaultDrawable = remember(post.id) {
        if (post.id.contains("smoky")) R.drawable.look_smoky else R.drawable.look_sunset_glamour
    }

    val photoRequest = remember(post.imageUrl, defaultDrawable) {
        val modelData: Any = resolveLookImageData(post.imageUrl, defaultDrawable)
        ImageRequest.Builder(context)
            .data(modelData)
            .memoryCacheKey("look_${post.id}_${post.imageUrl.hashCode()}")
            .crossfade(true)
            .error(defaultDrawable)
            .fallback(defaultDrawable)
            .build()
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLow),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
    ) {
        Column {
            // 1. Creator Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = avatarRequest,
                    contentDescription = displayUsername,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, ChampagneGold, CircleShape)
                        .clickable { onCreatorClicked() }
                )
                Spacer(modifier = Modifier.width(12.dp))
                val trimmedLocation = post.location?.trim().orEmpty()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onCreatorClicked() },
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayUsername,
                            color = SilkIvory,
                            fontSize = 15.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                        if (post.isVerifiedMUA) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "✦", color = ChampagneGold, fontSize = 12.sp)
                        }
                    }
                    val metaLine = listOf(trimmedLocation, relativeTime).filter { it.isNotBlank() }.joinToString(" • ")
                    if (metaLine.isNotEmpty()) {
                        Text(text = metaLine, color = TextMuted, fontSize = 12.sp)
                    }
                }
                if (showFollowButton) {
                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = if (isFollowing) SurfaceMid else ChampagneGold,
                        border = if (isFollowing) androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle) else null,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .clickable { onFollowToggle() }
                    ) {
                        Text(
                            text = if (isFollowing) "Following" else "Follow",
                            color = if (isFollowing) TextSecondary else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                if (post.tags.isNotEmpty()) {
                    if (showFollowButton) {
                        Spacer(modifier = Modifier.width(2.dp))
                    }
                    IconButton(onClick = { showPins = !showPins }, modifier = Modifier.size(36.dp)) {
                        Text(text = if (showPins) "🏷️" else "👁️", fontSize = 16.sp)
                    }
                }
                if (showFollowButton) {
                    Box {
                        IconButton(
                            onClick = { showOptionsMenu = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Post Options",
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false },
                            containerColor = SurfaceLow
                        ) {
                            DropdownMenuItem(
                                text = { Text("Report Post", color = TextPrimary, fontSize = 13.sp) },
                                onClick = {
                                    showOptionsMenu = false
                                    onReportPost()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Block $displayUsername", color = Color(0xFFD32F2F), fontSize = 13.sp) },
                                onClick = {
                                    showOptionsMenu = false
                                    onBlockUser()
                                }
                            )
                        }
                    }
                }
            }

            // 2. Interactive Photo Container with Pinch-to-Zoom & Floating Hotspot Pins
            var targetZoom by remember { mutableFloatStateOf(1f) }
            var targetPan by remember { mutableStateOf(Offset.Zero) }
            var isPinching by remember { mutableStateOf(false) }

            val animatedZoom by animateFloatAsState(
                targetValue = targetZoom,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "post_zoom"
            )
            val animatedPanX by animateFloatAsState(
                targetValue = targetPan.x,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "post_pan_x"
            )
            val animatedPanY by animateFloatAsState(
                targetValue = targetPan.y,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "post_pan_y"
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(post.imageAspectRatio)
                    .zIndex(if (isPinching || animatedZoom > 1.01f) 10f else 0f)
                    .background(Color.Black)
                    .pointerInput(post.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var zooming = false
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    zooming = true
                                    isPinching = true
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val newZoom = (targetZoom * zoomChange).coerceIn(1f, 3.5f)
                                    val maxOffsetX = (size.width * (newZoom - 1f)) / 2f
                                    val maxOffsetY = (size.height * (newZoom - 1f)) / 2f
                                    targetZoom = newZoom
                                    targetPan = if (newZoom > 1f) {
                                        Offset(
                                            x = (targetPan.x + panChange.x).coerceIn(-maxOffsetX, maxOffsetX),
                                            y = (targetPan.y + panChange.y).coerceIn(-maxOffsetY, maxOffsetY)
                                        )
                                    } else {
                                        Offset.Zero
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (zooming) {
                                    // Fingers releasing after pinch -> spring smoothly back to 1x
                                    break
                                }
                            } while (event.changes.any { it.pressed })

                            if (zooming) {
                                targetZoom = 1f
                                targetPan = Offset.Zero
                                isPinching = false
                            }
                        }
                    }
            ) {
                val containerWidth = maxWidth
                val containerHeight = maxHeight

                // High-resolution photo rendering via Coil with smooth pinch-to-zoom layer
                AsyncImage(
                    model = photoRequest,
                    contentDescription = post.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animatedZoom
                            scaleY = animatedZoom
                            translationX = animatedPanX
                            translationY = animatedPanY
                        }
                )

                // Overlay Glowing Hotspot Pins (hidden temporarily while pinching to zoom)
                if (showPins && !isPinching && post.tags.isNotEmpty()) {
                    post.tags.forEach { tag ->
                        val flipLeft = tag.xPercent > 0.62f
                        PulsingProductPin(
                            tag = tag,
                            flipLeft = flipLeft,
                            modifier = if (!flipLeft) {
                                Modifier
                                    .align(Alignment.TopStart)
                                    .offset(
                                        x = containerWidth * tag.xPercent - 12.dp,
                                        y = containerHeight * tag.yPercent - 12.dp
                                    )
                            } else {
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(
                                        x = -(containerWidth * (1f - tag.xPercent) - 12.dp),
                                        y = containerHeight * tag.yPercent - 12.dp
                                    )
                            },
                            onClick = { onTagClicked(tag) }
                        )
                    }
                }

                // Floating Action Pill: View Products (ONLY shown when at least 1 product is tagged)
                if (post.tags.isNotEmpty()) {
                    Button(
                        onClick = onViewAllTags,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceLow),
                        shape = RoundedCornerShape(9999.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(
                            text = "🛍️ View Products (${post.tags.size})",
                            color = ChampagneGold,
                            fontSize = 12.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                    }
                }
            }

            // 3. Action Bar & Caption
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Compose-style Like Button
                Row(
                    modifier = Modifier.clickable { onLikeClicked() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (post.isLikedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like Post",
                        tint = if (post.isLikedByMe) Color(0xFFE53935) else SilkIvory,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = post.likesCount.toString(),
                        color = SilkIvory,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                // Compose-style Comments Button (expands comments sheet)
                Row(
                    modifier = Modifier.clickable { onCommentsClicked() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Expand Comments",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = post.commentsCount.toString(),
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Compose-style Bookmark / Vanity Button
                Row(
                    modifier = Modifier.clickable { onSaveToVanityClicked() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (post.isSavedToVanity) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (post.isSavedToVanity) "Saved to Vanity" else "Save to Vanity",
                        tint = ChampagneGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (post.isSavedToVanity) "Saved" else "Save to Vanity",
                        color = ChampagneGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            val trimmedTitle = post.title.trim()
            val trimmedCaption = post.caption.trim()
            if (trimmedTitle.isNotEmpty() || trimmedCaption.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    if (trimmedTitle.isNotEmpty()) {
                        Text(
                            text = trimmedTitle,
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp
                        )
                    }
                    if (trimmedTitle.isNotEmpty() && trimmedCaption.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    if (trimmedCaption.isNotEmpty()) {
                        Text(
                            text = trimmedCaption,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PulsingProductPin(
    tag: ProductTag,
    onClick: () -> Unit,
    flipLeft: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    val dotContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, ChampagneGold, CircleShape)
            )
        }
    }

    val pillContent: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(9999.dp),
            color = SurfaceLow.copy(alpha = 0.9f),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle)
        ) {
            Text(
                text = "${tag.brand} • $${tag.retailPrice.toInt()}",
                color = SilkIvory,
                fontSize = 11.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }

    Row(
        modifier = modifier
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!flipLeft) {
            dotContent()
            pillContent()
        } else {
            pillContent()
            dotContent()
        }
    }
}
