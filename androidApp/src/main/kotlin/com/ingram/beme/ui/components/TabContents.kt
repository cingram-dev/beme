package com.ingram.beme.ui.components

import android.net.Uri
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Sell
import com.ingram.beme.domain.model.FacialZone
import com.ingram.beme.domain.model.ProductTag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingram.beme.R
import com.ingram.beme.domain.model.ChatThread
import com.ingram.beme.domain.model.CreatorTier
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ExploreTabContent(
    looks: List<LookPost>,
    onTagClicked: (ProductTag) -> Unit,
    onViewAllTags: (LookPost) -> Unit,
    onLikeClicked: (LookPost) -> Unit,
    onSaveToVanityClicked: (LookPost) -> Unit,
    onCommentsClicked: (LookPost) -> Unit,
    currentUserHandle: String = "",
    followedHandles: Set<String> = emptySet(),
    onFollowToggle: (targetHandle: String, willFollow: Boolean) -> Unit = { _, _ -> },
    onCreatorClicked: (creatorHandle: String) -> Unit = {},
    onReportPost: (LookPost) -> Unit = {},
    onBlockUser: (targetHandle: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedLookId by remember { mutableStateOf<String?>(null) }

    val selectedLook = remember(looks, selectedLookId) {
        selectedLookId?.let { id -> looks.firstOrNull { it.id == id } }
    }

    val filteredLooks = remember(looks, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            looks
        } else {
            looks.filter { post ->
                post.title.contains(q, ignoreCase = true) ||
                    post.caption.contains(q, ignoreCase = true) ||
                    post.artistHandle.contains(q, ignoreCase = true) ||
                    post.artistName.contains(q, ignoreCase = true) ||
                    (post.location?.contains(q, ignoreCase = true) == true) ||
                    post.tags.any { tag ->
                        tag.brand.contains(q, ignoreCase = true) ||
                            tag.productName.contains(q, ignoreCase = true) ||
                            tag.shadeName.contains(q, ignoreCase = true)
                    }
            }
        }
    }

    BackHandler(enabled = selectedLook != null) {
        selectedLookId = null
    }

    if (selectedLook != null) {
        // ─── OPENED POST DETAIL VIEW (FULL INTERACTIVE CARD) ────────────────
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(NeutralAlabaster)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedLookId = null }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Explore",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedLook.artistHandle.removePrefix("@"),
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "EXPLORE",
                        color = ChampagneGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }
            HorizontalDivider(color = BorderSubtle)

            val myHandleLower = currentUserHandle.trim().removePrefix("@").lowercase()
            val authorClean = selectedLook.artistHandle.trim().removePrefix("@")
            val authorLower = authorClean.lowercase()
            val isOwnPost = myHandleLower.isNotBlank() && authorLower == myHandleLower
            val isFollowing = followedHandles.contains(authorLower)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                InteractiveLookCard(
                    post = selectedLook,
                    onTagClicked = onTagClicked,
                    onViewAllTags = { onViewAllTags(selectedLook) },
                    onLikeClicked = { onLikeClicked(selectedLook) },
                    onSaveToVanityClicked = { onSaveToVanityClicked(selectedLook) },
                    onCommentsClicked = { onCommentsClicked(selectedLook) },
                    showFollowButton = !isOwnPost && authorClean.isNotBlank(),
                    isFollowing = isFollowing,
                    onFollowToggle = { onFollowToggle(authorClean, !isFollowing) },
                    onCreatorClicked = { onCreatorClicked(authorClean) },
                    onReportPost = { onReportPost(selectedLook) },
                    onBlockUser = {
                        selectedLookId = null
                        onBlockUser(authorClean)
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    } else {
        // ─── IMAGE-FIRST 3-COLUMN EXPLORE GALLERY ───────────────────────────
        Column(
            modifier = modifier.fillMaxSize()
        ) {
            // Search Input (Categories removed)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text("Search looks, brands, or artists...", color = TextMuted, fontSize = 13.sp) },
                leadingIcon = { Text("🔍", fontSize = 14.sp) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Search",
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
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
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(52.dp)
            )

            if (filteredLooks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No looks match \"$searchQuery\"" else "No looks to explore yet.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredLooks, key = { it.id }) { post ->
                        ProfileGridTile(
                            post = post,
                            onClick = { selectedLookId = post.id },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.8f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VanityTabContent(
    looks: List<LookPost>,
    savedProducts: List<ProductTag> = emptyList(),
    onProductClicked: (ProductTag) -> Unit = {},
    onRemoveProduct: (ProductTag) -> Unit = {},
    onLookClicked: (LookPost) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                border = BorderStroke(1.dp, BorderSubtle),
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
                            text = "My Vanity Shelf",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (savedProducts.isEmpty()) {
                                "Save tagged products from any look"
                            } else {
                                "${savedProducts.size} Saved Beauty Products • Tap any item to open"
                            },
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        if (savedProducts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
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
                        Text(
                            text = "No Products Saved Yet",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap any glowing product tag on a look and choose 'Save Shade to My Vanity Shelf' to keep your favorite products here.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "SAVED BEAUTY PRODUCTS",
                    color = ChampagneGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            items(savedProducts, key = { "${it.id}_${it.brand}_${it.productName}" }) { product ->
                val swatchColor = remember(product.shadeHex) {
                    try {
                        Color(android.graphics.Color.parseColor(product.shadeHex))
                    } catch (_: Exception) {
                        ChampagneGold
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onProductClicked(product) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(2.dp, ChampagneGold, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${product.brand} • ${product.productName}",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Shade: ${product.shadeName} • $${product.retailPrice.toInt()}",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Open Product Page",
                                color = ChampagneGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = { onRemoveProduct(product) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove from Vanity",
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InboxTabContent(
    threads: List<ChatThread>,
    availableCreators: List<Pair<String, String>> = emptyList(),
    onSelectThread: (ChatThread) -> Unit,
    onStartConversation: (targetHandle: String, targetName: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var showNewMessageDialog by remember { mutableStateOf(false) }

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
                Column {
                    Text(
                        text = "DIRECT MESSAGES",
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
                if (availableCreators.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = ChampagneGold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .clickable { showNewMessageDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "New Message",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Message",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (threads.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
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
                        Icon(
                            imageVector = Icons.Default.MailOutline,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No Messages Yet",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap any creator's profile or use '+ Message' above to start a real-time direct conversation.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                }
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

    if (showNewMessageDialog) {
        AlertDialog(
            onDismissRequest = { showNewMessageDialog = false },
            containerColor = SurfaceLow,
            title = {
                Text("New Message", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableCreators, key = { it.first }) { (creatorHandle, creatorName) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NeutralAlabaster,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showNewMessageDialog = false
                                    onStartConversation(creatorHandle, creatorName)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceMid)
                                        .border(1.dp, ChampagneGold, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = creatorHandle.take(2).uppercase(),
                                        color = ChampagneGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(creatorHandle, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    if (creatorName.isNotBlank() && !creatorName.equals(creatorHandle, ignoreCase = true)) {
                                        Text(creatorName, color = TextMuted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewMessageDialog = false }) {
                    Text("Close", color = TextMuted)
                }
            }
        )
    }
}

private enum class ProfileGridTab { POSTS, SAVED }

@Composable
fun ProfileTabContent(
    name: String,
    handle: String,
    email: String = "",
    bio: String = "",
    avatarUrl: String = "",
    isMUA: Boolean,
    userPosts: List<LookPost>,
    savedPosts: List<LookPost> = emptyList(),
    followersCount: Int,
    followingCount: Int = 0,
    likesCount: Int = 0,
    followedHandles: Set<String> = emptySet(),
    blockedHandles: Set<String> = emptySet(),
    onCheckUsernameAvailable: suspend (candidateUsername: String) -> Pair<Boolean, String?> = { true to null },
    onUpdateProfileName: suspend (newDisplayName: String, newUsername: String, newBio: String, newIsMUA: Boolean) -> Pair<Boolean, String?> = { _, _, _, _ -> true to null },
    onUploadAvatar: (localUriString: String) -> Unit = {},
    onUnblockUser: (handle: String) -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onEditPost: (postId: String, newTitle: String, newCaption: String, newLocation: String, newTags: List<ProductTag>) -> Unit,
    onDeletePost: (postId: String) -> Unit,
    onTagClicked: (ProductTag) -> Unit = {},
    onViewAllTags: (LookPost) -> Unit = {},
    onLikeClicked: (LookPost) -> Unit = {},
    onSaveToVanityClicked: (LookPost) -> Unit = {},
    onCommentsClicked: (LookPost) -> Unit = {},
    onFollowToggle: (targetHandle: String, willFollow: Boolean) -> Unit = { _, _ -> },
    onCreatorClicked: (creatorHandle: String) -> Unit = {},
    onReportPost: (LookPost) -> Unit = {},
    onBlockUser: (targetHandle: String) -> Unit = {},
    onOpenPostCreator: () -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingPost by remember { mutableStateOf<LookPost?>(null) }
    var deletingPost by remember { mutableStateOf<LookPost?>(null) }
    var isEditingName by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var activeGridTab by remember { mutableStateOf(ProfileGridTab.POSTS) }
    var viewingSavedPostId by remember { mutableStateOf<String?>(null) }
    val cleanHandle = remember(handle) { handle.trim().removePrefix("@") }
    val myHandleLower = remember(cleanHandle) { cleanHandle.lowercase() }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadAvatar(uri.toString())
        }
    }

    val viewingSavedPost = remember(savedPosts, viewingSavedPostId) {
        viewingSavedPostId?.let { id -> savedPosts.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = viewingSavedPost != null) {
        viewingSavedPostId = null
    }

    if (viewingSavedPost != null) {
        val authorClean = viewingSavedPost.artistHandle.trim().removePrefix("@")
        val authorLower = authorClean.lowercase()
        val isOwnPost = myHandleLower.isNotBlank() && authorLower == myHandleLower
        val isFollowing = followedHandles.contains(authorLower)

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(NeutralAlabaster)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewingSavedPostId = null }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Saved Posts",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = authorClean,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "SAVED POST",
                        color = ChampagneGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }
            HorizontalDivider(color = BorderSubtle)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                InteractiveLookCard(
                    post = viewingSavedPost,
                    onTagClicked = onTagClicked,
                    onViewAllTags = { onViewAllTags(viewingSavedPost) },
                    onLikeClicked = { onLikeClicked(viewingSavedPost) },
                    onSaveToVanityClicked = { onSaveToVanityClicked(viewingSavedPost) },
                    onCommentsClicked = { onCommentsClicked(viewingSavedPost) },
                    showFollowButton = !isOwnPost && authorClean.isNotBlank(),
                    isFollowing = isFollowing,
                    onFollowToggle = { onFollowToggle(authorClean, !isFollowing) },
                    onCreatorClicked = {
                        viewingSavedPostId = null
                        onCreatorClicked(authorClean)
                    },
                    onReportPost = { onReportPost(viewingSavedPost) },
                    onBlockUser = {
                        viewingSavedPostId = null
                        onBlockUser(authorClean)
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        return
    }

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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Uploadable Profile Avatar (Photo or Initials)
        item {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clickable {
                        avatarPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(SurfaceMid)
                        .border(2.dp, ChampagneGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarUrl.isNotBlank() && !avatarUrl.endsWith("app-icon.png")) {
                        val avatarModel = remember(avatarUrl) {
                            resolveLookImageData(avatarUrl, R.drawable.app_logo)
                        }
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(avatarModel)
                                .crossfade(true)
                                .error(R.drawable.app_logo)
                                .build(),
                            contentDescription = "Profile Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = initials,
                            color = ChampagneGold,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(ChampagneGold)
                        .border(2.dp, NeutralAlabaster, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Change Profile Photo",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Name, Handle & Bio
        item {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = name.ifBlank { cleanHandle },
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = cleanHandle,
                    color = ChampagneGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bio,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                if (email.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = email,
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Verified Badge
                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = ChampagneGold.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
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

                    // Edit Profile Button (Name, Username, Bio, Role)
                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = SurfaceLow,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .clickable { isEditingName = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Profile",
                                tint = TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Edit Profile",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // ─── PROFILE STATS ROW ────────────────────────────────────────────────
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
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
                    Box(modifier = Modifier.height(24.dp).width(1.dp).background(BorderSubtle))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "%,d".format(followingCount),
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "Following", color = TextMuted, fontSize = 11.sp)
                    }
                    Box(modifier = Modifier.height(24.dp).width(1.dp).background(BorderSubtle))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = userPosts.size.toString(),
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "Posts", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // ─── POST LOOK BUTTON ───────────────────────────────────────────────
        item {
            Button(
                onClick = onOpenPostCreator,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                shape = RoundedCornerShape(9999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .height(48.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Post Look",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Post Look",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        // ─── INSTAGRAM-STYLE GRID TAB BAR (POSTS | SAVED) ──────────────────
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = BorderSubtle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // POSTS Tab
                    val isPostsSelected = activeGridTab == ProfileGridTab.POSTS
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { activeGridTab = ProfileGridTab.POSTS }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GridOn,
                                contentDescription = "Posts Grid",
                                tint = if (isPostsSelected) TextPrimary else TextMuted,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "POSTS (${userPosts.size})",
                                color = if (isPostsSelected) TextPrimary else TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (isPostsSelected) ChampagneGold else Color.Transparent)
                        )
                    }

                    // SAVED Tab
                    val isSavedSelected = activeGridTab == ProfileGridTab.SAVED
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { activeGridTab = ProfileGridTab.SAVED }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = "Saved Posts",
                                tint = if (isSavedSelected) TextPrimary else TextMuted,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "SAVED (${savedPosts.size})",
                                color = if (isSavedSelected) TextPrimary else TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (isSavedSelected) ChampagneGold else Color.Transparent)
                        )
                    }
                }
                HorizontalDivider(color = BorderSubtle)
            }
        }

        // ─── EDGE-TO-EDGE 3-COLUMN PHOTO GRID (POSTS OR SAVED) ─────────────
        val displayedGridPosts = if (activeGridTab == ProfileGridTab.POSTS) userPosts else savedPosts
        if (displayedGridPosts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activeGridTab == ProfileGridTab.POSTS) {
                                "No posts published yet.\nTap 'Post Look' above to share your first look!"
                            } else {
                                "No saved posts yet.\nTap 'Save to Vanity' on any post in the feed to save it here."
                            },
                            color = TextMuted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            val postRows = displayedGridPosts.chunked(3)
            items(postRows.size, key = { rowIndex -> "${activeGridTab.name}_row_${rowIndex}_${postRows[rowIndex].first().id}" }) { rowIndex ->
                val rowPosts = postRows[rowIndex]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (col in 0 until 3) {
                        if (col < rowPosts.size) {
                            val post = rowPosts[col]
                            ProfileGridTile(
                                post = post,
                                onClick = {
                                    if (activeGridTab == ProfileGridTab.POSTS) {
                                        editingPost = post
                                    } else {
                                        viewingSavedPostId = post.id
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.8f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Account & Privacy Controls (Blocked Users, Sign Out, Delete Account)
        item {
            Spacer(modifier = Modifier.height(22.dp))
            if (blockedHandles.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showBlockedUsersDialog = true },
                    shape = RoundedCornerShape(9999.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(44.dp)
                ) {
                    Text(text = "Blocked Users (${blockedHandles.size})", color = TextSecondary, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(9999.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .height(46.dp)
            ) {
                Text(text = "Sign Out of BeMe", color = TextMuted, fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = { showDeleteAccountDialog = true }) {
                Text(text = "Delete Account", color = Color(0xFFD32F2F), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // ─── EDIT PROFILE DIALOG (USERNAME, DISPLAY NAME, BIO, ROLE) ────────────
    if (isEditingName) {
        EditProfileNameDialog(
            currentDisplayName = name,
            currentUsername = cleanHandle,
            currentBio = bio,
            currentIsMUA = isMUA,
            onDismiss = { isEditingName = false },
            onCheckAvailable = onCheckUsernameAvailable,
            onSave = { newDisplayName, newUsername, newBio, newIsMUA ->
                val result = onUpdateProfileName(newDisplayName, newUsername, newBio, newIsMUA)
                if (result.first) {
                    isEditingName = false
                }
                result
            }
        )
    }

    if (showBlockedUsersDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedUsersDialog = false },
            containerColor = SurfaceLow,
            title = { Text("Blocked Users", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    blockedHandles.sorted().forEach { blocked ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(blocked, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            TextButton(onClick = { onUnblockUser(blocked) }) {
                                Text("Unblock", color = ChampagneGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedUsersDialog = false }) {
                    Text("Done", color = TextMuted)
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = SurfaceLow,
            title = { Text("Delete Account?", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "This permanently deletes your BeMe account, profile, posts, saved items, and likes. This action cannot be undone.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("Delete Permanently", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    // ─── FULL-SCREEN EDIT POST MODAL (OPENED ON GRID TILE CLICK) ────────────
    editingPost?.let { post ->
        EditPostDialog(
            post = post,
            onDismiss = { editingPost = null },
            onSave = { newTitle, newCaption, newLocation, newTags ->
                onEditPost(post.id, newTitle, newCaption, newLocation, newTags)
                editingPost = null
            },
            onRequestDelete = {
                editingPost = null
                deletingPost = post
            }
        )
    }

    // ─── DELETE POST CONFIRMATION DIALOG ────────────────────────────────────
    deletingPost?.let { post ->
        AlertDialog(
            onDismissRequest = { deletingPost = null },
            title = {
                Text(text = "Delete Post?", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Are you sure you want to remove \"${post.title}\" from your profile? This will also remove it from the community feed.",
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
}

private fun resolveLookImageModel(post: LookPost): Any {
    val defaultDrawable = if (post.id.contains("smoky")) R.drawable.look_smoky else R.drawable.look_sunset_glamour
    return resolveLookImageData(post.imageUrl, defaultDrawable)
}

@Composable
private fun ProfileGridTile(
    post: LookPost,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val defaultDrawable = if (post.id.contains("smoky")) R.drawable.look_smoky else R.drawable.look_sunset_glamour
    val thumbModel = remember(post.imageUrl, post.id) { resolveLookImageModel(post) }

    Box(
        modifier = modifier
            .background(SurfaceMid)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(thumbModel)
                .crossfade(true)
                .error(defaultDrawable)
                .fallback(defaultDrawable)
                .build(),
            contentDescription = post.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle Instagram-style top-right product tag badge if tagged
        if (post.tags.isNotEmpty()) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.52f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sell,
                        contentDescription = "Tagged Products",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = post.tags.size.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun EditPostDialog(
    post: LookPost,
    onDismiss: () -> Unit,
    onSave: (title: String, caption: String, location: String, tags: List<ProductTag>) -> Unit,
    onRequestDelete: () -> Unit
) {
    val context = LocalContext.current
    var editTitle by remember(post.id) { mutableStateOf(post.title) }
    var editCaption by remember(post.id) { mutableStateOf(post.caption) }
    var editLocation by remember(post.id) { mutableStateOf(post.location ?: "") }
    val editedTags = remember(post.id) { mutableStateListOf<ProductTag>().apply { addAll(post.tags) } }
    var isAddingTag by remember { mutableStateOf(false) }
    var editingTag by remember { mutableStateOf<ProductTag?>(null) }
    var isDraggingPin by remember { mutableStateOf(false) }
    var pendingPinX by remember { mutableFloatStateOf(0.5f) }
    var pendingPinY by remember { mutableFloatStateOf(0.5f) }

    val defaultDrawable = if (post.id.contains("smoky")) R.drawable.look_smoky else R.drawable.look_sunset_glamour
    val photoModel = remember(post.imageUrl, post.id) { resolveLookImageModel(post) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { w ->
                WindowCompat.getInsetsController(w, w.decorView).apply {
                    isAppearanceLightStatusBars = true
                    isAppearanceLightNavigationBars = true
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = NeutralAlabaster
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // ─── TOP ACTION BAR ─────────────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextPrimary
                        )
                    }

                    Text(
                        text = "EDIT POST",
                        color = ChampagneGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )

                    IconButton(onClick = onRequestDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Post",
                            tint = Color(0xFFD32F2F)
                        )
                    }
                }
                HorizontalDivider(color = BorderSubtle)

                // ─── SCROLLABLE EDIT FORM ───────────────────────────────────
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .imePadding()
                        .verticalScroll(rememberScrollState(), enabled = !isDraggingPin)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Full Aspect-Ratio Interactive Photo Canvas with Smooth 1:1 Pin Dragging
                    InteractiveTaggingCanvas(
                        imageModel = photoModel,
                        fallbackDrawable = defaultDrawable,
                        contentDescription = post.title,
                        aspectRatio = post.imageAspectRatio,
                        tags = editedTags,
                        onUpdateTagPosition = { tagId, newX, newY ->
                            val idx = editedTags.indexOfFirst { it.id == tagId }
                            if (idx != -1) {
                                editedTags[idx] = editedTags[idx].copy(xPercent = newX, yPercent = newY)
                            }
                        },
                        onTapEmpty = { tapX, tapY ->
                            pendingPinX = tapX
                            pendingPinY = tapY
                            isAddingTag = true
                        },
                        onDragStateChanged = { dragging -> isDraggingPin = dragging }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = SurfaceMid,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(
                            text = "✨ Touch photo to add tag • Drag pins to reposition",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Title Input
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        singleLine = true,
                        label = { Text("Title", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = SurfaceLow,
                            unfocusedContainerColor = SurfaceLow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Description Input
                    OutlinedTextField(
                        value = editCaption,
                        onValueChange = { editCaption = it },
                        minLines = 3,
                        maxLines = 5,
                        label = { Text("Description", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = SurfaceLow,
                            unfocusedContainerColor = SurfaceLow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Live Location Autocomplete Input
                    LocationAutocompleteField(
                        value = editLocation,
                        onValueChange = { editLocation = it }
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Tagged Beauty Products Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TAGGED BEAUTY PRODUCTS (${editedTags.size})",
                            color = ChampagneGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        TextButton(
                            onClick = {
                                pendingPinX = 0.5f
                                pendingPinY = 0.5f
                                isAddingTag = true
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create Custom Tag", color = ChampagneGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (editedTags.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceLow,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No products tagged yet. Touch the photo above to drop a pin!",
                                color = TextMuted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            editedTags.forEach { tag ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingTag = tag }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = ChampagneGold.copy(alpha = 0.15f),
                                            modifier = Modifier.size(34.dp),
                                            contentColor = ChampagneGold
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Sell, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${tag.brand} • ${tag.productName}",
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${tag.shadeName} • $${tag.retailPrice.toInt()} • Tap to edit",
                                                color = TextMuted,
                                                fontSize = 11.sp
                                            )
                                        }
                                        IconButton(
                                            onClick = { editingTag = tag },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit Tag",
                                                tint = ChampagneGold,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { editedTags.remove(tag) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remove Tag",
                                                tint = Color(0xFFD32F2F),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Save Changes Primary Button
                    Button(
                        onClick = {
                            onSave(
                                editTitle.trim(),
                                editCaption.trim(),
                                editLocation.trim(),
                                editedTags.toList()
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Save Changes",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (isAddingTag) {
        CreateProductTagDialog(
            initialXPercent = pendingPinX,
            initialYPercent = pendingPinY,
            onDismiss = { isAddingTag = false },
            onTagCreated = { newTag ->
                editedTags.add(newTag)
                isAddingTag = false
            }
        )
    }

    editingTag?.let { tagToEdit ->
        CreateProductTagDialog(
            initialXPercent = tagToEdit.xPercent,
            initialYPercent = tagToEdit.yPercent,
            existingTag = tagToEdit,
            onDismiss = { editingTag = null },
            onTagCreated = { updatedTag ->
                val idx = editedTags.indexOfFirst { it.id == tagToEdit.id }
                if (idx != -1) {
                    editedTags[idx] = updatedTag
                }
                editingTag = null
            }
        )
    }
}

@Composable
private fun EditProfileNameDialog(
    currentDisplayName: String,
    currentUsername: String,
    currentBio: String = "",
    currentIsMUA: Boolean = false,
    onDismiss: () -> Unit,
    onCheckAvailable: suspend (candidateUsername: String) -> Pair<Boolean, String?>,
    onSave: suspend (newDisplayName: String, newUsername: String, newBio: String, newIsMUA: Boolean) -> Pair<Boolean, String?>
) {
    val scope = rememberCoroutineScope()
    var displayName by remember { mutableStateOf(currentDisplayName) }
    var username by remember { mutableStateOf(currentUsername.removePrefix("@")) }
    var bio by remember { mutableStateOf(currentBio) }
    var isMUA by remember { mutableStateOf(currentIsMUA) }
    var isChecking by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isAvailable by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(username) {
        val candidate = username.trim().removePrefix("@")
        if (candidate.equals(currentUsername.removePrefix("@"), ignoreCase = true)) {
            isChecking = false
            isAvailable = true
            statusMessage = null
            return@LaunchedEffect
        }
        isChecking = true
        statusMessage = "Checking availability..."
        delay(350)
        val (available, err) = onCheckAvailable(candidate)
        isAvailable = available
        statusMessage = if (available) "Username is available" else (err ?: "Username is not available")
        isChecking = false
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = SurfaceLow,
        title = {
            Text(
                text = "Edit Profile",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { input ->
                        username = input.replace("@", "").replace(" ", "")
                    },
                    singleLine = true,
                    label = { Text("Username", color = TextMuted) },
                    placeholder = { Text("Enter username", color = TextMuted.copy(alpha = 0.6f)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = if (isAvailable) ChampagneGold else Color(0xFFD32F2F),
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = NeutralAlabaster,
                        unfocusedContainerColor = NeutralAlabaster
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!statusMessage.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.5.dp,
                                color = ChampagneGold
                            )
                        }
                        Text(
                            text = when {
                                isChecking -> statusMessage!!
                                isAvailable -> "✓ ${statusMessage!!}"
                                else -> "✕ ${statusMessage!!}"
                            },
                            color = when {
                                isChecking -> TextMuted
                                isAvailable -> Color(0xFF2E7D32)
                                else -> Color(0xFFD32F2F)
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    singleLine = true,
                    label = { Text("Display Name", color = TextMuted) },
                    placeholder = { Text("Your display name", color = TextMuted.copy(alpha = 0.6f)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = NeutralAlabaster,
                        unfocusedContainerColor = NeutralAlabaster
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 160) bio = it },
                    minLines = 2,
                    maxLines = 3,
                    label = { Text("Bio", color = TextMuted) },
                    placeholder = { Text("Share your style or artistry specialty...", color = TextMuted.copy(alpha = 0.6f)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = NeutralAlabaster,
                        unfocusedContainerColor = NeutralAlabaster
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Profile Role Switcher (Beauty Lover vs Makeup Artist Pro)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NeutralAlabaster)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Makeup Artist Pro", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Show MUA badge on your profile & posts", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = isMUA,
                        onCheckedChange = { isMUA = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ChampagneGold
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isChecking || !isAvailable || isSaving) return@Button
                    scope.launch {
                        isSaving = true
                        val cleanUser = username.trim().removePrefix("@")
                        val cleanDisplay = displayName.trim().ifBlank { cleanUser }
                        val (ok, err) = onSave(cleanDisplay, cleanUser, bio.trim(), isMUA)
                        if (!ok) {
                            isAvailable = false
                            statusMessage = err ?: "Could not save profile"
                        }
                        isSaving = false
                    }
                },
                enabled = !isChecking && !isSaving && isAvailable && username.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                shape = RoundedCornerShape(9999.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}

@Composable
fun CreatorProfileContent(
    creatorHandle: String,
    creatorName: String,
    creatorAvatarUrl: String = "",
    creatorBio: String = "",
    isVerifiedMUA: Boolean,
    creatorPosts: List<LookPost>,
    followersCount: Int,
    followingCount: Int,
    isFollowing: Boolean,
    isOwnProfile: Boolean,
    onFollowToggle: () -> Unit,
    onMessageCreator: () -> Unit = {},
    onReportUser: () -> Unit = {},
    onBlockUser: () -> Unit = {},
    onTagClicked: (ProductTag) -> Unit,
    onViewAllTags: (LookPost) -> Unit,
    onLikeClicked: (LookPost) -> Unit,
    onSaveToVanityClicked: (LookPost) -> Unit,
    onCommentsClicked: (LookPost) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedPostId by remember(creatorHandle) { mutableStateOf<String?>(null) }
    val selectedPost = remember(creatorPosts, selectedPostId) {
        selectedPostId?.let { id -> creatorPosts.firstOrNull { it.id == id } }
    }
    val cleanHandle = remember(creatorHandle) { creatorHandle.trim().removePrefix("@") }
    val initials = remember(creatorName, cleanHandle) {
        val words = creatorName.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (words.size >= 2) "${words[0].first().uppercase()}${words[1].first().uppercase()}"
        else cleanHandle.take(2).uppercase().ifBlank { "BM" }
    }

    BackHandler(enabled = selectedPost != null) {
        selectedPostId = null
    }

    if (selectedPost != null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(NeutralAlabaster)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedPostId = null }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Profile",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = cleanHandle,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = BorderSubtle)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                InteractiveLookCard(
                    post = selectedPost,
                    onTagClicked = onTagClicked,
                    onViewAllTags = { onViewAllTags(selectedPost) },
                    onLikeClicked = { onLikeClicked(selectedPost) },
                    onSaveToVanityClicked = { onSaveToVanityClicked(selectedPost) },
                    onCommentsClicked = { onCommentsClicked(selectedPost) },
                    showFollowButton = !isOwnProfile,
                    isFollowing = isFollowing,
                    onFollowToggle = onFollowToggle
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(SurfaceMid)
                        .border(2.dp, ChampagneGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (creatorAvatarUrl.isNotBlank() && !creatorAvatarUrl.endsWith("app-icon.png")) {
                        val avatarModel = remember(creatorAvatarUrl) {
                            resolveLookImageData(creatorAvatarUrl, R.drawable.app_logo)
                        }
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(avatarModel)
                                .crossfade(true)
                                .error(R.drawable.app_logo)
                                .build(),
                            contentDescription = cleanHandle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = initials,
                            color = ChampagneGold,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            item {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = cleanHandle,
                            color = TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (isVerifiedMUA) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(text = "✦", color = ChampagneGold, fontSize = 14.sp)
                        }
                    }
                    if (creatorName.isNotBlank() && !creatorName.equals(cleanHandle, ignoreCase = true)) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = creatorName,
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                    if (creatorBio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = creatorBio,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceLow),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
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
                        Box(modifier = Modifier.height(24.dp).width(1.dp).background(BorderSubtle))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "%,d".format(followingCount),
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "Following", color = TextMuted, fontSize = 11.sp)
                        }
                        Box(modifier = Modifier.height(24.dp).width(1.dp).background(BorderSubtle))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = creatorPosts.size.toString(),
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "Posts", color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (!isOwnProfile) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onFollowToggle,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFollowing) SurfaceMid else ChampagneGold
                            ),
                            border = if (isFollowing) BorderStroke(1.dp, BorderSubtle) else null,
                            shape = RoundedCornerShape(9999.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(
                                text = if (isFollowing) "Following" else "Follow",
                                color = if (isFollowing) TextPrimary else Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onMessageCreator,
                            shape = RoundedCornerShape(9999.dp),
                            border = BorderStroke(1.dp, ChampagneGold),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MailOutline,
                                contentDescription = "Message",
                                tint = ChampagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Message",
                                color = ChampagneGold,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(onClick = onReportUser) {
                            Text("Report", color = TextMuted, fontSize = 11.sp)
                        }
                        TextButton(onClick = onBlockUser) {
                            Text("Block $cleanHandle", color = Color(0xFFD32F2F), fontSize = 11.sp)
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = BorderSubtle)
            }

            if (creatorPosts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No posts yet.",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                val postRows = creatorPosts.chunked(3)
                items(postRows.size, key = { idx -> "creator_grid_${idx}_${postRows[idx].first().id}" }) { rowIndex ->
                    val rowPosts = postRows[rowIndex]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (col in 0 until 3) {
                            if (col < rowPosts.size) {
                                val post = rowPosts[col]
                                ProfileGridTile(
                                    post = post,
                                    onClick = { selectedPostId = post.id },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.8f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
