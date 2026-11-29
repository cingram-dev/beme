package com.ingram.beme.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingram.beme.R
import com.ingram.beme.domain.model.ChatThread
import com.ingram.beme.domain.model.CreatorTier
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.ui.theme.*

@Composable
fun ExploreTabContent(
    onLookClicked: (LookPost) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val categories = listOf("All Categories", "Eye Artistry", "Dewy Glass Skin", "Sultry Lip Gloss", "Runway Glam", "Soft Neutral")
    var selectedCategory by remember { mutableStateOf("All Categories") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search formulations, brands, or verified MUAs...", color = TextMuted, fontSize = 13.sp) },
            leadingIcon = { Text("🔍", fontSize = 14.sp) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceLow,
                unfocusedContainerColor = SurfaceLow,
                focusedBorderColor = ChampagneGold,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            shape = RoundedCornerShape(9999.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Horizontal Category Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                val isSelected = cat == selectedCategory
                Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = if (isSelected) ChampagneGold else SurfaceLow,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isSelected) ChampagneGold else BorderSubtle
                    ),
                    modifier = Modifier.clickable { selectedCategory = cat }
                ) {
                    Text(
                        text = cat,
                        color = if (isSelected) Color.White else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "TRENDING FORMULATIONS",
            color = ChampagneGold,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceLow),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "🔥", fontSize = 16.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "WET SHINE LIP GLASS",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = "✦ Trending #1", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "High-shine mirror reflection achieved with Fenty Beauty Gloss Bomb in 'Fenty Glow'. Tap look card to shop directly.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
fun VanityTabContent(
    looks: List<LookPost>,
    onLookClicked: (LookPost) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SurfaceMid),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "💄", fontSize = 24.sp)
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Bespoke Vanity Shelf",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "3 Curated Formulations Saved",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "SAVED BEAUTY HOLY GRAILS",
                color = ChampagneGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(text = "Rare Beauty • Soft Pinch Blush", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(text = "Shade: Joy (Dewy Peach) • $23", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Direct Retailer: Sephora Online Boutique", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(text = "Natasha Denona • Bronze Palette", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(text = "Shade: Suntan & Silk Foil • $69", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Direct Retailer: Brand Boutique Direct", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun InboxTabContent(
    threads: List<ChatThread>,
    onSelectThread: (ChatThread) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DIRECT MESSAGES & CONSULTATIONS",
                    color = ChampagneGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${threads.size} Conversations",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        items(threads, key = { it.id }) { thread ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectThread(thread) }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Recipient Avatar
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(SurfaceMid)
                            .border(1.5.dp, ChampagneGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = thread.recipientName.take(2).uppercase(),
                            color = ChampagneGold,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = thread.recipientName,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (thread.isVerifiedMUA) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "✦", color = ChampagneGold, fontSize = 11.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = thread.lastMessage,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = thread.lastTimestamp, color = TextMuted, fontSize = 11.sp)
                        if (thread.unreadCount > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(ChampagneGold),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = thread.unreadCount.toString(),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileTabContent(
    name: String,
    handle: String,
    email: String = "",
    isMUA: Boolean,
    userPosts: List<LookPost>,
    followersCount: Int,
    likesCount: Int,
    onEditPost: (postId: String, newTitle: String, newCaption: String) -> Unit,
    onDeletePost: (postId: String) -> Unit,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var editingPost by remember { mutableStateOf<LookPost?>(null) }
    var deletingPost by remember { mutableStateOf<LookPost?>(null) }
    var showPerksDialog by remember { mutableStateOf(false) }

    val initials = remember(name, handle) {
        val nameWords = name.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (nameWords.size >= 2) {
            "${nameWords[0].first().uppercase()}${nameWords[1].first().uppercase()}"
        } else if (nameWords.size == 1 && nameWords[0].isNotEmpty()) {
            nameWords[0].take(2).uppercase()
        } else {
            handle.removePrefix("@").take(2).uppercase().ifBlank { "BM" }
        }
    }

    // Resolve Creator Tier based on followers & likes
    val currentTier = remember(followersCount, likesCount) {
        CreatorTier.resolve(followersCount, likesCount)
    }
    val nextTier = remember(currentTier) {
        CreatorTier.nextTier(currentTier)
    }

    // Tier Progress calculation
    val tierProgress = remember(followersCount, likesCount, currentTier, nextTier) {
        if (nextTier == null) 1f
        else {
            val followerProgress = (followersCount - currentTier.minFollowers).toFloat() / (nextTier.minFollowers - currentTier.minFollowers).coerceAtLeast(1)
            val likeProgress = (likesCount - currentTier.minLikes).toFloat() / (nextTier.minLikes - currentTier.minLikes).coerceAtLeast(1)
            (followerProgress.coerceIn(0f, 1f) * 0.5f + likeProgress.coerceIn(0f, 1f) * 0.5f).coerceIn(0.05f, 1f)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Monogram Avatar displaying member's exact initials
        item {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(SurfaceMid)
                    .border(2.dp, ChampagneGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = ChampagneGold,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }
        }

        // Name & Handle
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = name.ifBlank { handle.removePrefix("@") },
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = handle,
                    color = ChampagneGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (email.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = email,
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Verified Badge (MOVED FROM TOP HEADER TO PROFILE PAGE)
                Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = ChampagneGold.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = "✦", color = ChampagneGold, fontSize = 12.sp)
                        Text(
                            text = if (isMUA) "VERIFIED MUA PRO" else "BEAUTY LOVER MEMBER",
                            color = ChampagneGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }

        // ─── TIER SYSTEM CARD ────────────────────────────────────────────────
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CREATOR TIER STATUS",
                                color = ChampagneGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = currentTier.title,
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(9999.dp),
                            color = ChampagneGold,
                            contentColor = Color.White
                        ) {
                            Text(
                                text = currentTier.badgeSymbol,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Follower & Likes Count
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "%,d".format(followersCount),
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "Followers", color = TextMuted, fontSize = 11.sp)
                        }
                        Box(modifier = Modifier.height(26.dp).width(1.dp).background(BorderSubtle))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "%,d".format(likesCount),
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "Total Likes", color = TextMuted, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Progress Bar to Next Tier
                    if (nextTier != null) {
                        val neededFollowers = (nextTier.minFollowers - followersCount).coerceAtLeast(0)
                        val neededLikes = (nextTier.minLikes - likesCount).coerceAtLeast(0)

                        Text(
                            text = "Next Tier: ${nextTier.title}",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { tierProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(9999.dp)),
                            color = ChampagneGold,
                            trackColor = SurfaceMid
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Need $neededFollowers more followers or ${"%,d".format(neededLikes)} likes to elevate",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    } else {
                        Text(
                            text = "✦ Highest Honor: Apex Couture Legend Tier Achieved",
                            color = ChampagneGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "View Tier Perks & Milestones ▾",
                        color = ChampagneGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .align(Alignment.End)
                            .clickable { showPerksDialog = true }
                    )
                }
            }
        }

        // ─── PERSONAL POSTS GALLERY HEADER ──────────────────────────────────
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MY EDITORIAL GALLERY (${userPosts.size})",
                    color = ChampagneGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Scrollable Gallery",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        // ─── GALLERY ITEMS ──────────────────────────────────────────────────
        if (userPosts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No portfolio looks published yet.\nCreate your first look to build your tier ranking!",
                            color = TextMuted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(userPosts, key = { it.id }) { post ->
                GalleryPostCard(
                    post = post,
                    onEdit = { editingPost = post },
                    onDelete = { deletingPost = post }
                )
            }
        }

        // Sign Out Button
        item {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(9999.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text(text = "Sign Out of BeMe", color = TextMuted, fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // ─── EDIT POST DIALOG ───────────────────────────────────────────────────
    editingPost?.let { post ->
        var editTitle by remember { mutableStateOf(post.title) }
        var editCaption by remember { mutableStateOf(post.caption) }

        AlertDialog(
            onDismissRequest = { editingPost = null },
            title = {
                Text(text = "Edit Editorial Look", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Look Title", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editCaption,
                        onValueChange = { editCaption = it },
                        label = { Text("Look Caption", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEditPost(post.id, editTitle.trim(), editCaption.trim())
                        editingPost = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold)
                ) {
                    Text("Save Changes", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPost = null }) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = SurfaceLow
        )
    }

    // ─── DELETE POST DIALOG ─────────────────────────────────────────────────
    deletingPost?.let { post ->
        AlertDialog(
            onDismissRequest = { deletingPost = null },
            title = {
                Text(text = "Delete Look?", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Are you sure you want to remove \"${post.title}\" from your gallery? This will also remove it from the community feed.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePost(post.id)
                        deletingPost = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPost = null }) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = SurfaceLow
        )
    }

    // ─── TIER PERKS DIALOG ──────────────────────────────────────────────────
    if (showPerksDialog) {
        AlertDialog(
            onDismissRequest = { showPerksDialog = false },
            title = {
                Text(
                    text = "BeMe Creator Tiers & Perks",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(CreatorTier.values().toList()) { tier ->
                        val isCurrent = tier == currentTier
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) ChampagneGold.copy(alpha = 0.15f) else SurfaceMid,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isCurrent) ChampagneGold else BorderSubtle
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${tier.badgeSymbol} ${tier.title}",
                                        color = if (isCurrent) ChampagneGold else TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isCurrent) {
                                        Text(text = "CURRENT", color = ChampagneGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = "${"%,d".format(tier.minFollowers)}+ Followers • ${"%,d".format(tier.minLikes)}+ Likes",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                tier.perks.forEach { perk ->
                                    Text(text = "• $perk", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPerksDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold)
                ) {
                    Text("Close", color = Color.White)
                }
            },
            containerColor = SurfaceLow
        )
    }
}

@Composable
private fun GalleryPostCard(
    post: LookPost,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLow),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Post Thumbnail
            val resId = if (post.id.contains("smoky")) R.drawable.look_smoky else R.drawable.look_sunset_glamour
            Image(
                painter = painterResource(id = resId),
                contentDescription = post.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = post.caption,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Likes",
                        tint = ChampagneGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = post.likesCount.toString(), color = TextMuted, fontSize = 11.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = post.commentsCount.toString(), color = TextMuted, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Action Buttons: Edit and Delete
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Look",
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete Look",
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
