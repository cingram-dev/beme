package com.ingram.beme

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ingram.beme.data.FirestoreFeedService
import com.ingram.beme.data.UserSessionManager
import com.ingram.beme.domain.model.ChatThread
import com.ingram.beme.domain.model.FeedItem
import com.ingram.beme.domain.model.LookPost
import com.ingram.beme.domain.model.ProductTag
import com.ingram.beme.domain.repository.FakeBeMeRepository
import com.ingram.beme.ui.components.*
import com.ingram.beme.ui.screens.AuthScreen
import com.ingram.beme.ui.screens.TutorialScreen
import com.ingram.beme.ui.theme.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val repository = FakeBeMeRepository()
    private val firestoreFeedService by lazy { FirestoreFeedService(this) }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        setContent {
            val scope = rememberCoroutineScope()
            val localFeedItems by repository.getUnifiedFeed().collectAsState(initial = emptyList())
            val cloudLooks by firestoreFeedService.observeGlobalLooks().collectAsState(initial = emptyList())
            val chatThreads by repository.getChatThreads().collectAsState(initial = emptyList())
            val localUserPosts by repository.getUserPosts().collectAsState(initial = emptyList())

            val feedItems = remember(cloudLooks, localFeedItems) {
                if (cloudLooks.isEmpty()) {
                    localFeedItems
                } else {
                    val cloudIds = cloudLooks.map { it.id }.toSet()
                    val lookItems = cloudLooks.map { FeedItem.Look(it) }
                    val filteredLocal = localFeedItems.filter { item ->
                        when (item) {
                            is FeedItem.Look -> !cloudIds.contains(item.post.id)
                            else -> true
                        }
                    }
                    val combined = mutableListOf<FeedItem>()
                    lookItems.forEachIndexed { idx, item ->
                        combined.add(item)
                        if (idx == 0) {
                            filteredLocal.firstOrNull { it is FeedItem.Ad }?.let { combined.add(it) }
                        }
                    }
                    filteredLocal.forEach { item ->
                        if (!combined.contains(item)) combined.add(item)
                    }
                    combined
                }
            }

            var activeSheetLook by remember { mutableStateOf<LookPost?>(null) }
            var activeCommentsLook by remember { mutableStateOf<LookPost?>(null) }
            var activeChatThread by remember { mutableStateOf<ChatThread?>(null) }
            var selectedProductTag by remember { mutableStateOf<ProductTag?>(null) }
            var isProfileOpen by remember { mutableStateOf(false) }
            var isCreatingPost by remember { mutableStateOf(false) }

            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val commentsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val productSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

            val sessionManager = remember {
                UserSessionManager(this@MainActivity).also { sm ->
                    if (sm.userHandle.contains("camill", ignoreCase = true) ||
                        sm.userName.contains("camill", ignoreCase = true) ||
                        sm.userEmail.contains("camill", ignoreCase = true) ||
                        sm.userHandle.contains("camille", ignoreCase = true) ||
                        sm.userName.contains("camille", ignoreCase = true) ||
                        sm.userEmail.contains("camille", ignoreCase = true)
                    ) {
                        sm.clearSession()
                    }
                }
            }

            // Authentication & Tutorial Gate State (Persistent across app restarts)
            var isLoggedIn by remember { mutableStateOf(sessionManager.isLoggedIn) }
            var currentUserName by remember { mutableStateOf(sessionManager.userName) }
            var currentUserHandle by remember { mutableStateOf(sessionManager.userHandle) }
            var currentUserEmail by remember { mutableStateOf(sessionManager.userEmail) }
            var isMUAUser by remember { mutableStateOf(sessionManager.isMUA) }
            var hasCompletedTutorial by remember { mutableStateOf(sessionManager.hasCompletedTutorial) }
            var currentTab by remember { mutableStateOf(BeMeTab.FEED) }

            // Dynamically synchronize repository with authenticated user
            LaunchedEffect(isLoggedIn, currentUserName, currentUserHandle, isMUAUser) {
                if (isLoggedIn && currentUserHandle.isNotBlank()) {
                    repository.setCurrentUser(
                        name = currentUserName,
                        handle = currentUserHandle,
                        isMUA = isMUAUser
                    )
                }
            }

            val userPosts = remember(cloudLooks, localUserPosts, currentUserHandle) {
                val myCloudPosts = cloudLooks.filter {
                    it.artistHandle.equals(currentUserHandle, ignoreCase = true) ||
                    (currentUserHandle.isNotBlank() && it.artistHandle.removePrefix("@").equals(currentUserHandle.removePrefix("@"), ignoreCase = true))
                }
                val cloudIds = myCloudPosts.map { it.id }.toSet()
                myCloudPosts + localUserPosts.filter { !cloudIds.contains(it.id) }
            }

            val profileInitials = remember(currentUserName, currentUserHandle) {
                val words = currentUserName.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                if (words.size >= 2) "${words[0].first().uppercase()}${words[1].first().uppercase()}"
                else currentUserHandle.removePrefix("@").take(2).uppercase().ifBlank { "BM" }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = CaviarObsidian
            ) {
                AnimatedContent(
                    targetState = Triple(isLoggedIn, hasCompletedTutorial, currentUserHandle),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "AppScreenNavigation"
                ) { (loggedIn, tutorialDone, handle) ->
                    when {
                        // 1. Mandatory Account Creation / Sign-In Gate with Official Google Button
                        !loggedIn -> {
                            AuthScreen(
                                onAuthSuccess = { name, userHandle, email ->
                                    sessionManager.saveSession(
                                        name = name,
                                        handle = userHandle,
                                        email = email,
                                        isMUA = false
                                    )
                                    currentUserName = name
                                    currentUserHandle = userHandle
                                    currentUserEmail = email
                                    isMUAUser = false
                                    isLoggedIn = true
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Welcome to BeMe, ${name.ifBlank { userHandle }}!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }

                        // 2. Interactive Onboarding Tutorial Walkthrough with Profile Type Selection
                        !tutorialDone -> {
                            TutorialScreen(
                                initialIsMUA = isMUAUser,
                                onCompleteTutorial = { chosenIsMUA ->
                                    sessionManager.isMUA = chosenIsMUA
                                    isMUAUser = chosenIsMUA
                                    sessionManager.completeTutorial()
                                    hasCompletedTutorial = true
                                    repository.setCurrentUser(
                                        name = currentUserName,
                                        handle = currentUserHandle,
                                        isMUA = chosenIsMUA
                                    )
                                }
                            )
                        }

                        // 3. Main Protected Experience with Top Profile Circle & 4-Tab Bottom Bar
                        else -> {
                            if (isCreatingPost) {
                                CreatePostScreen(
                                    onDismiss = { isCreatingPost = false },
                                    onPublish = { newTitle, newCaption, newLocation, imageUri, aspectRatio, tags ->
                                        scope.launch {
                                            val newPost = LookPost(
                                                id = "look_${System.currentTimeMillis()}",
                                                artistId = "artist-${currentUserHandle.removePrefix("@")}",
                                                artistHandle = currentUserHandle.ifBlank { "@creator" },
                                                artistName = currentUserName.ifBlank { "BeMe Creator" },
                                                artistAvatarUrl = "https://beme-782f8.web.app/assets/app-icon.png",
                                                isVerifiedMUA = isMUAUser,
                                                location = newLocation,
                                                title = newTitle,
                                                caption = newCaption,
                                                imageUrl = imageUri,
                                                imageAspectRatio = aspectRatio,
                                                timestampMs = System.currentTimeMillis(),
                                                likesCount = 1,
                                                commentsCount = 0,
                                                bookmarksCount = 0,
                                                tags = tags
                                            )
                                            // Immediate local optimistic update
                                            repository.publishLook(newPost)
                                            isCreatingPost = false
                                            isProfileOpen = false
                                            currentTab = BeMeTab.FEED
                                            Toast.makeText(this@MainActivity, "Publishing look to global feed...", Toast.LENGTH_SHORT).show()

                                            // Sync to Firebase Storage & Firestore so all testers see it
                                            try {
                                                val cloudPost = firestoreFeedService.publishLookToCloud(newPost, imageUri)
                                                repository.publishLook(cloudPost)
                                                Toast.makeText(this@MainActivity, "Published to global BeMe feed ✨", Toast.LENGTH_SHORT).show()
                                            } catch (t: Throwable) {
                                                Log.e("MainActivity", "Failed to sync look to cloud", t)
                                            }
                                        }
                                    }
                                )
                            } else if (activeChatThread != null) {
                                MessageThreadView(
                                    thread = activeChatThread!!,
                                    onBack = { activeChatThread = null },
                                    onSendMessage = { text, attType, mediaRes, dur ->
                                        scope.launch {
                                            repository.sendMessage(
                                                threadId = activeChatThread!!.id,
                                                text = text,
                                                attachmentType = attType,
                                                attachmentMediaRes = mediaRes,
                                                videoDuration = dur
                                            )
                                            // Refresh local reference
                                            activeChatThread = chatThreads.find { it.id == activeChatThread!!.id }
                                        }
                                    }
                                )
                            } else {
                                Scaffold(
                                    topBar = {
                                        // Editorial Header with Safe Area Insets Padding
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(NeutralAlabaster)
                                                .statusBarsPadding()
                                                .padding(horizontal = 20.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (isProfileOpen) {
                                                    IconButton(
                                                        onClick = { isProfileOpen = false },
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                            contentDescription = "Back",
                                                            tint = TextPrimary
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }

                                                Column {
                                                    Text(
                                                        text = "BeMe",
                                                        color = ChampagneGold,
                                                        fontSize = 24.sp,
                                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                                        letterSpacing = 1.sp
                                                    )
                                                    val subtitle = when {
                                                        isProfileOpen -> if (isMUAUser) "ARTIST PORTFOLIO" else "MEMBER PROFILE"
                                                        currentTab == BeMeTab.FEED -> "" // REMOVED "HAUTE BEAUTY FEED"
                                                        currentTab == BeMeTab.EXPLORE -> "EXPLORE & DISCOVER"
                                                        currentTab == BeMeTab.VANITY -> "MY VANITY SHELF"
                                                        currentTab == BeMeTab.INBOX -> if (isMUAUser) "CLIENT CONSULTATIONS" else "BEAUTY CONCIERGE"
                                                        else -> ""
                                                    }
                                                    if (subtitle.isNotBlank()) {
                                                        Text(
                                                            text = subtitle,
                                                            color = TextSecondary,
                                                            fontSize = 10.sp,
                                                            letterSpacing = 2.sp
                                                        )
                                                    }
                                                }
                                            }

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                // + Post Look Button in Top Bar
                                                Surface(
                                                    shape = RoundedCornerShape(9999.dp),
                                                    color = ChampagneGold.copy(alpha = 0.12f),
                                                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                                                    modifier = Modifier.clickable { isCreatingPost = true }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Add,
                                                            contentDescription = "Post Look",
                                                            tint = ChampagneGold,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Post",
                                                            color = ChampagneGold,
                                                            fontSize = 12.sp,
                                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.width(10.dp))

                                                // Profile Circle Icon in Top Right (replacing verified badge)
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isProfileOpen) ChampagneGold else SurfaceLow)
                                                        .border(1.5.dp, ChampagneGold, CircleShape)
                                                        .clickable { isProfileOpen = !isProfileOpen },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = profileInitials,
                                                        color = if (isProfileOpen) Color.White else ChampagneGold,
                                                        fontSize = 13.sp,
                                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    bottomBar = {
                                        if (!isProfileOpen) {
                                            BeMeBottomBar(
                                                currentTab = currentTab,
                                                onTabSelected = { tab ->
                                                    currentTab = tab
                                                }
                                            )
                                        }
                                    },
                                    containerColor = NeutralAlabaster
                                ) { innerPadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                    ) {
                                    if (isProfileOpen) {
                                        ProfileTabContent(
                                            name = currentUserName.ifBlank { currentUserHandle.removePrefix("@").ifBlank { "BeMe Member" } },
                                            handle = currentUserHandle.ifBlank { "@BeMeMember" },
                                            email = currentUserEmail,
                                            isMUA = isMUAUser,
                                            userPosts = userPosts,
                                            followersCount = repository.getUserFollowersCount(),
                                            likesCount = repository.getUserTotalLikes(),
                                            onEditPost = { postId, newTitle, newCaption, newLocation, newTags ->
                                                scope.launch {
                                                    repository.updateUserPost(postId, newTitle, newCaption, newLocation)
                                                    repository.updateLookTags(postId, newTags)
                                                    firestoreFeedService.updateLookInCloud(
                                                        postId = postId,
                                                        newTitle = newTitle,
                                                        newCaption = newCaption,
                                                        newLocation = newLocation,
                                                        newTags = newTags
                                                    )
                                                    Toast.makeText(this@MainActivity, "Post updated ✨", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            onDeletePost = { postId ->
                                                scope.launch {
                                                    repository.deleteUserPost(postId)
                                                    firestoreFeedService.deleteLookFromCloud(postId)
                                                    Toast.makeText(this@MainActivity, "Post deleted", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            onOpenPostCreator = { isCreatingPost = true },
                                            onSignOut = {
                                                sessionManager.clearSession()
                                                isLoggedIn = false
                                                currentUserName = ""
                                                currentUserHandle = ""
                                                currentUserEmail = ""
                                                isMUAUser = false
                                                hasCompletedTutorial = false
                                                isProfileOpen = false
                                                repository.setCurrentUser("", "", false)
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Signed out of BeMe",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                    } else {
                                        when (currentTab) {
                                            BeMeTab.FEED -> {
                                                EditorialFeedList(
                                                    feedItems = feedItems,
                                                    onTagClicked = { tag ->
                                                        selectedProductTag = tag
                                                    },
                                                    onViewAllTags = { look ->
                                                        activeSheetLook = look
                                                    },
                                                    onLikeClicked = { look ->
                                                        scope.launch {
                                                            repository.toggleLikeLook(look.id)
                                                        }
                                                    },
                                                    onSaveToVanityClicked = { look ->
                                                        scope.launch {
                                                            repository.toggleSaveToVanity(look.id)
                                                            Toast.makeText(
                                                                this@MainActivity,
                                                                if (look.isSavedToVanity) "Removed from Vanity" else "Saved to Vanity Shelf",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    },
                                                    onCommentsClicked = { look ->
                                                        activeCommentsLook = look
                                                    },
                                                    onAdClicked = { ad ->
                                                        scope.launch {
                                                            repository.trackAdClick(ad.id, ad.destinationUrl)
                                                            Toast.makeText(
                                                                this@MainActivity,
                                                                "Navigating to ${ad.sponsorName}...",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            BeMeTab.EXPLORE -> {
                                                ExploreTabContent(
                                                    looks = feedItems.filterIsInstance<FeedItem.Look>().map { it.post },
                                                    onTagClicked = { tag ->
                                                        selectedProductTag = tag
                                                    },
                                                    onViewAllTags = { look ->
                                                        activeSheetLook = look
                                                    },
                                                    onLikeClicked = { look ->
                                                        scope.launch {
                                                            repository.toggleLikeLook(look.id)
                                                        }
                                                    },
                                                    onSaveToVanityClicked = { look ->
                                                        scope.launch {
                                                            repository.toggleSaveToVanity(look.id)
                                                            Toast.makeText(
                                                                this@MainActivity,
                                                                if (look.isSavedToVanity) "Removed from Vanity" else "Saved to Vanity Shelf",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    },
                                                    onCommentsClicked = { look ->
                                                        activeCommentsLook = look
                                                    }
                                                )
                                            }
                                            BeMeTab.VANITY -> {
                                                VanityTabContent(
                                                    looks = feedItems.filterIsInstance<FeedItem.Look>().map { it.post },
                                                    onLookClicked = { activeSheetLook = it }
                                                )
                                            }
                                            BeMeTab.INBOX -> {
                                                InboxTabContent(
                                                    threads = chatThreads,
                                                    onSelectThread = { thread ->
                                                        activeChatThread = thread
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // Modal Bottom Sheet: Comments Section (Sorted by Likes)
                activeCommentsLook?.let { look ->
                    val comments by repository.getCommentsForLook(look.id).collectAsState(initial = emptyList())
                    CommentsBottomSheet(
                        look = look,
                        comments = comments,
                        onDismiss = { activeCommentsLook = null },
                        onLikeComment = { commentId ->
                            scope.launch {
                                repository.toggleCommentLike(commentId)
                            }
                        },
                        onAddComment = { text ->
                            scope.launch {
                                repository.addComment(
                                    lookId = look.id,
                                    content = text,
                                    authorName = currentUserName.ifBlank { "BeMe Member" },
                                    authorHandle = currentUserHandle.ifBlank { "@member" },
                                    isMUA = isMUAUser
                                )
                                Toast.makeText(this@MainActivity, "Comment published ✨", Toast.LENGTH_SHORT).show()
                            }
                        },
                        sheetState = commentsSheetState
                    )
                }

                // Modal Bottom Sheet: Product Breakdown Drawer
                activeSheetLook?.let { look ->
                    ModalBottomSheet(
                        onDismissRequest = { activeSheetLook = null },
                        sheetState = sheetState,
                        containerColor = CaviarObsidian,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        ProductTagSheet(
                            tags = look.tags,
                            totalBundlePrice = look.totalBundlePrice,
                            onShopCompleteLook = {
                                Toast.makeText(
                                    this@MainActivity,
                                    "Opening complete look bundle ($${look.totalBundlePrice.toInt()})...",
                                    Toast.LENGTH_LONG
                                ).show()
                                activeSheetLook = null
                            },
                            onBuyDirect = { tag ->
                                selectedProductTag = tag
                            },
                            onAddToVanity = { tag ->
                                Toast.makeText(
                                    this@MainActivity,
                                    "${tag.productName} added to Vanity Shelf",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }

                // Dedicated Product Detail Page for Tag Link Clicked on Photo
                selectedProductTag?.let { tag ->
                    ModalBottomSheet(
                        onDismissRequest = { selectedProductTag = null },
                        sheetState = productSheetState,
                        containerColor = NeutralAlabaster,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        ProductDetailPage(
                            tag = tag,
                            onClose = { selectedProductTag = null },
                            onAddToVanity = { savedTag ->
                                Toast.makeText(
                                    this@MainActivity,
                                    "${savedTag.brand} ${savedTag.productName} saved to Vanity Shelf",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }
            }
        }
    }
}
