package com.ingram.beme

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import com.ingram.beme.domain.ranking.ChronologicalUniversalFeedAlgorithm
import com.ingram.beme.domain.ranking.FeedRankingAlgorithm
import com.ingram.beme.domain.ranking.FeedViewerContext
import com.ingram.beme.domain.ranking.FollowingFeedAlgorithm
import com.ingram.beme.domain.repository.FakeBeMeRepository
import com.ingram.beme.ui.components.*
import com.ingram.beme.ui.screens.AuthScreen
import com.ingram.beme.ui.screens.TutorialScreen
import com.ingram.beme.ui.theme.*
import kotlinx.coroutines.launch

private enum class FeedMode { FOR_YOU, FOLLOWING }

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
            val realtimeCloudLooksOrNull by firestoreFeedService.observeGlobalLooks().collectAsState(initial = null)
            val realtimeCloudLooks = realtimeCloudLooksOrNull ?: emptyList()
            var manualRefreshedLooks by remember { mutableStateOf<List<LookPost>>(emptyList()) }
            var isRefreshingFeed by remember { mutableStateOf(false) }
            val chatThreads by repository.getChatThreads().collectAsState(initial = emptyList())
            val localUserPosts by repository.getUserPosts().collectAsState(initial = emptyList())

            // Pluggable Feed Ranking Algorithms (Universal "For You" + "Following")
            val feedRankingAlgorithm: FeedRankingAlgorithm = remember { ChronologicalUniversalFeedAlgorithm() }
            val followingFeedAlgorithm: FeedRankingAlgorithm = remember { FollowingFeedAlgorithm() }

            // Real-time cloud follow graph + optimistic local follow overrides
            val cloudFollowEdges by firestoreFeedService.observeAllFollows().collectAsState(initial = emptyList())
            val localFollowOverrides = remember { mutableStateMapOf<String, Boolean>() }

            // Local viewer interaction states layered onto universal cloud posts
            val likedLookIds = remember { mutableStateListOf<String>() }
            val savedLookIds = remember { mutableStateListOf<String>() }
            val likedCommentIds = remember { mutableStateListOf<String>() }

            // Merge real-time stream + any manual server refresh snapshot
            val cloudLooks = remember(realtimeCloudLooks, manualRefreshedLooks) {
                if (realtimeCloudLooks.isNotEmpty()) realtimeCloudLooks else manualRefreshedLooks
            }

            var activeSheetLook by remember { mutableStateOf<LookPost?>(null) }
            var activeCommentsLook by remember { mutableStateOf<LookPost?>(null) }
            var activeChatThread by remember { mutableStateOf<ChatThread?>(null) }
            var selectedProductTag by remember { mutableStateOf<ProductTag?>(null) }
            var isProfileOpen by remember { mutableStateOf(false) }
            var viewingCreatorHandle by remember { mutableStateOf<String?>(null) }
            var isCreatingPost by remember { mutableStateOf(false) }
            var feedMode by remember { mutableStateOf(FeedMode.FOR_YOU) }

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
            var currentUserHandle by remember { mutableStateOf(sessionManager.userHandle.removePrefix("@")) }
            var currentUserEmail by remember { mutableStateOf(sessionManager.userEmail) }
            var isMUAUser by remember { mutableStateOf(sessionManager.isMUA) }
            var hasCompletedTutorial by remember { mutableStateOf(sessionManager.hasCompletedTutorial) }
            var currentTab by remember { mutableStateOf(BeMeTab.FEED) }
            val tabBackStack = remember { mutableStateListOf<BeMeTab>() }

            val myHandleLower = remember(currentUserHandle) {
                currentUserHandle.trim().removePrefix("@").lowercase()
            }

            // Compute live followed handles & follower/following counts from Firestore + optimistic overrides
            val effectiveFollowEdges = remember(cloudFollowEdges, localFollowOverrides.toMap(), myHandleLower) {
                val edgeSet = cloudFollowEdges.toMutableSet()
                if (myHandleLower.isNotBlank()) {
                    localFollowOverrides.forEach { (targetLower, shouldFollow) ->
                        val pair = myHandleLower to targetLower
                        if (shouldFollow) edgeSet.add(pair) else edgeSet.remove(pair)
                    }
                }
                edgeSet.toList()
            }

            // Real-time cloud Saved Posts + Saved Vanity Products for current user
            val cloudSavedLookIds by remember(myHandleLower) {
                firestoreFeedService.observeSavedLookIds(myHandleLower)
            }.collectAsState(initial = emptySet())
            val localSavedOverrides = remember(myHandleLower) { mutableStateMapOf<String, Boolean>() }

            val effectiveSavedLookIds = remember(cloudSavedLookIds, localSavedOverrides.toMap(), savedLookIds.toList()) {
                val set = (cloudSavedLookIds + savedLookIds).toMutableSet()
                localSavedOverrides.forEach { (lookId, isSaved) ->
                    if (isSaved) set.add(lookId) else set.remove(lookId)
                }
                set.toSet()
            }

            val cloudVanityProducts by remember(myHandleLower) {
                firestoreFeedService.observeVanityProducts(myHandleLower)
            }.collectAsState(initial = emptyList())
            val localVanityProducts = remember(myHandleLower) { mutableStateListOf<ProductTag>() }
            val removedVanityKeys = remember(myHandleLower) { mutableStateListOf<String>() }

            val effectiveVanityProducts = remember(cloudVanityProducts, localVanityProducts.toList(), removedVanityKeys.toList()) {
                val seen = mutableSetOf<String>()
                val merged = mutableListOf<ProductTag>()
                (localVanityProducts + cloudVanityProducts).forEach { tag ->
                    val key = "${tag.brand.lowercase()}|${tag.productName.lowercase()}|${tag.shadeName.lowercase()}"
                    if (!removedVanityKeys.contains(key) && seen.add(key)) {
                        merged.add(tag)
                    }
                }
                merged
            }

            val handleToggleSavePost: (LookPost) -> Unit = { look ->
                val willSave = !effectiveSavedLookIds.contains(look.id)
                localSavedOverrides[look.id] = willSave
                if (willSave) {
                    if (!savedLookIds.contains(look.id)) savedLookIds.add(look.id)
                } else {
                    savedLookIds.remove(look.id)
                }
                scope.launch {
                    repository.toggleSaveToVanity(look.id)
                    firestoreFeedService.toggleSavedPostInCloud(currentUserHandle, look.id, willSave)
                }
                Toast.makeText(
                    this@MainActivity,
                    if (willSave) "Saved to Profile" else "Removed from Saved",
                    Toast.LENGTH_SHORT
                ).show()
            }

            val handleAddProductToVanity: (ProductTag) -> Unit = { tag ->
                val key = "${tag.brand.lowercase()}|${tag.productName.lowercase()}|${tag.shadeName.lowercase()}"
                removedVanityKeys.remove(key)
                if (localVanityProducts.none { "${it.brand.lowercase()}|${it.productName.lowercase()}|${it.shadeName.lowercase()}" == key }) {
                    localVanityProducts.add(0, tag)
                }
                scope.launch {
                    firestoreFeedService.saveVanityProductToCloud(currentUserHandle, tag)
                }
                Toast.makeText(
                    this@MainActivity,
                    "${tag.brand} ${tag.productName} saved to Vanity Shelf",
                    Toast.LENGTH_SHORT
                ).show()
            }

            val handleRemoveProductFromVanity: (ProductTag) -> Unit = { tag ->
                val key = "${tag.brand.lowercase()}|${tag.productName.lowercase()}|${tag.shadeName.lowercase()}"
                if (!removedVanityKeys.contains(key)) removedVanityKeys.add(key)
                localVanityProducts.removeAll { "${it.brand.lowercase()}|${it.productName.lowercase()}|${it.shadeName.lowercase()}" == key }
                scope.launch {
                    firestoreFeedService.removeVanityProductFromCloud(currentUserHandle, tag)
                }
                Toast.makeText(
                    this@MainActivity,
                    "Removed ${tag.productName} from Vanity",
                    Toast.LENGTH_SHORT
                ).show()
            }

            val followedHandles = remember(effectiveFollowEdges, myHandleLower) {
                if (myHandleLower.isBlank()) emptySet()
                else effectiveFollowEdges.filter { it.first == myHandleLower }.map { it.second }.toSet()
            }

            val myFollowersCount = remember(effectiveFollowEdges, myHandleLower) {
                if (myHandleLower.isBlank()) 0
                else effectiveFollowEdges.count { it.second == myHandleLower }
            }

            val myFollowingCount = remember(followedHandles) { followedHandles.size }

            val handleFollowToggle: (String, Boolean) -> Unit = { targetHandle, willFollow ->
                val targetClean = targetHandle.trim().removePrefix("@")
                val targetLower = targetClean.lowercase()
                if (myHandleLower.isNotBlank() && targetLower.isNotBlank() && targetLower != myHandleLower) {
                    localFollowOverrides[targetLower] = willFollow
                    scope.launch {
                        firestoreFeedService.toggleFollowInCloud(
                            followerHandle = currentUserHandle,
                            targetHandle = targetClean,
                            follow = willFollow
                        )
                    }
                    Toast.makeText(
                        this@MainActivity,
                        if (willFollow) "Following $targetClean" else "Unfollowed $targetClean",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            val navigateToTab: (BeMeTab) -> Unit = { tab ->
                isProfileOpen = false
                viewingCreatorHandle = null
                if (tab != currentTab) {
                    tabBackStack.add(currentTab)
                    if (tabBackStack.size > 20) {
                        tabBackStack.removeAt(0)
                    }
                    currentTab = tab
                }
            }

            // Root in-app navigation BackHandler: unwinds overlays, profile, and tab history
            // before allowing Android to exit the app at the exhausted root stack.
            val hasBackStack = isLoggedIn && hasCompletedTutorial && (
                selectedProductTag != null ||
                    activeSheetLook != null ||
                    activeCommentsLook != null ||
                    activeChatThread != null ||
                    isCreatingPost ||
                    viewingCreatorHandle != null ||
                    isProfileOpen ||
                    tabBackStack.isNotEmpty() ||
                    (currentTab == BeMeTab.FEED && feedMode == FeedMode.FOLLOWING) ||
                    currentTab != BeMeTab.FEED
                )

            BackHandler(enabled = hasBackStack) {
                when {
                    selectedProductTag != null -> selectedProductTag = null
                    activeSheetLook != null -> activeSheetLook = null
                    activeCommentsLook != null -> activeCommentsLook = null
                    activeChatThread != null -> activeChatThread = null
                    isCreatingPost -> isCreatingPost = false
                    viewingCreatorHandle != null -> viewingCreatorHandle = null
                    isProfileOpen -> isProfileOpen = false
                    tabBackStack.isNotEmpty() -> {
                        currentTab = tabBackStack.removeAt(tabBackStack.lastIndex)
                    }
                    currentTab == BeMeTab.FEED && feedMode == FeedMode.FOLLOWING -> {
                        feedMode = FeedMode.FOR_YOU
                    }
                    currentTab != BeMeTab.FEED -> {
                        currentTab = BeMeTab.FEED
                    }
                }
            }

            // Dynamically synchronize repository and cloud username registry with authenticated user
            LaunchedEffect(isLoggedIn, currentUserName, currentUserHandle, isMUAUser) {
                if (isLoggedIn && currentUserHandle.isNotBlank()) {
                    repository.setCurrentUser(
                        name = currentUserName,
                        handle = currentUserHandle,
                        isMUA = isMUAUser
                    )
                    firestoreFeedService.ensureUsernameRegistered(
                        userId = sessionManager.userId,
                        username = currentUserHandle,
                        displayName = currentUserName
                    )
                }
            }

            // Self-heal any older posts published before Build 29 if their local photo still exists on this device
            LaunchedEffect(cloudLooks) {
                if (cloudLooks.any { it.imageUrl.startsWith("file:") || it.imageUrl.startsWith("/") }) {
                    firestoreFeedService.backfillLocalPhotosToCloud(cloudLooks)
                }
            }

            // Universal Feed + Following Feed ranked through FeedRankingAlgorithm
            val allUniversalLooks = remember(
                cloudLooks,
                localFeedItems,
                likedLookIds.toList(),
                effectiveSavedLookIds
            ) {
                val cloudIds = cloudLooks.map { it.id }.toSet()
                val localLooksToInclude = if (cloudLooks.isEmpty()) {
                    localFeedItems.filterIsInstance<FeedItem.Look>().map { it.post }
                } else {
                    localFeedItems
                        .filterIsInstance<FeedItem.Look>()
                        .map { it.post }
                        .filter { it.id.startsWith("look_") && !cloudIds.contains(it.id) }
                }

                (cloudLooks + localLooksToInclude).map { post ->
                    post.copy(
                        isLikedByMe = likedLookIds.contains(post.id) || post.isLikedByMe,
                        isSavedToVanity = effectiveSavedLookIds.contains(post.id)
                    )
                }
            }

            val savedPosts = remember(allUniversalLooks, effectiveSavedLookIds) {
                allUniversalLooks
                    .filter { effectiveSavedLookIds.contains(it.id) }
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestampMs }
            }

            val feedItems = remember(
                allUniversalLooks,
                localFeedItems,
                currentUserHandle,
                isMUAUser,
                followedHandles,
                feedMode
            ) {
                val viewerContext = FeedViewerContext(
                    viewerHandle = currentUserHandle,
                    isMUA = isMUAUser,
                    followedHandles = followedHandles
                )
                val rankedLooks = when (feedMode) {
                    FeedMode.FOR_YOU -> feedRankingAlgorithm.rank(allUniversalLooks, viewerContext)
                    FeedMode.FOLLOWING -> followingFeedAlgorithm.rank(allUniversalLooks, viewerContext)
                }
                val ads = if (feedMode == FeedMode.FOR_YOU) {
                    localFeedItems.filterIsInstance<FeedItem.Ad>()
                } else {
                    emptyList()
                }

                val combined = mutableListOf<FeedItem>()
                rankedLooks.forEachIndexed { idx, post ->
                    combined.add(FeedItem.Look(post))
                    if (idx == 0 && ads.isNotEmpty()) {
                        combined.add(ads[0])
                    } else if (idx == 3 && ads.size > 1) {
                        combined.add(ads[1])
                    }
                }
                combined
            }

            val userPosts = remember(cloudLooks, localUserPosts, currentUserHandle) {
                val myCloudPosts = cloudLooks.filter {
                    it.artistHandle.equals(currentUserHandle, ignoreCase = true) ||
                    (currentUserHandle.isNotBlank() && it.artistHandle.removePrefix("@").equals(currentUserHandle.removePrefix("@"), ignoreCase = true))
                }
                val cloudIds = myCloudPosts.map { it.id }.toSet()
                (myCloudPosts + localUserPosts.filter { !cloudIds.contains(it.id) })
                    .sortedByDescending { it.timestampMs }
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
                                    val cleanHandle = userHandle.trim().removePrefix("@")
                                    sessionManager.saveSession(
                                        name = name,
                                        handle = cleanHandle,
                                        email = email,
                                        isMUA = false
                                    )
                                    currentUserName = name
                                    currentUserHandle = cleanHandle
                                    currentUserEmail = email
                                    isMUAUser = false
                                    isLoggedIn = true
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Welcome to BeMe, ${name.ifBlank { cleanHandle }}!",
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
                                            val cleanHandle = currentUserHandle.trim().removePrefix("@").ifBlank { "creator" }
                                            val newPost = LookPost(
                                                id = "look_${System.currentTimeMillis()}",
                                                artistId = "artist-$cleanHandle",
                                                artistHandle = cleanHandle,
                                                artistName = currentUserName.ifBlank { "BeMe Creator" },
                                                artistAvatarUrl = "https://beme-782f8.web.app/assets/app-icon.png",
                                                isVerifiedMUA = isMUAUser,
                                                location = newLocation,
                                                title = newTitle,
                                                caption = newCaption,
                                                imageUrl = imageUri,
                                                imageAspectRatio = aspectRatio,
                                                timestampMs = System.currentTimeMillis(),
                                                likesCount = 0,
                                                commentsCount = 0,
                                                bookmarksCount = 0,
                                                isLikedByMe = false,
                                                tags = tags
                                            )
                                            // Immediate local optimistic update
                                            repository.publishLook(newPost)
                                            isCreatingPost = false
                                            isProfileOpen = false
                                            viewingCreatorHandle = null
                                            feedMode = FeedMode.FOR_YOU
                                            currentTab = BeMeTab.FEED
                                            Toast.makeText(this@MainActivity, "Publishing look to global feed...", Toast.LENGTH_SHORT).show()

                                            // Sync to Firebase Storage & Firestore so all users see it
                                            try {
                                                val cloudPost = firestoreFeedService.publishLookToCloud(newPost, imageUri)
                                                repository.publishLook(cloudPost)
                                                Toast.makeText(this@MainActivity, "Published to universal BeMe feed ✨", Toast.LENGTH_SHORT).show()
                                            } catch (t: Throwable) {
                                                Log.e("MainActivity", "Failed to sync look to cloud", t)
                                                Toast.makeText(this@MainActivity, "Cloud sync issue: ${t.localizedMessage ?: "Check connection"}", Toast.LENGTH_LONG).show()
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
                                        // Top Header with Safe Area Insets Padding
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
                                                if (isProfileOpen || viewingCreatorHandle != null) {
                                                    IconButton(
                                                        onClick = {
                                                            if (viewingCreatorHandle != null) {
                                                                viewingCreatorHandle = null
                                                            } else {
                                                                isProfileOpen = false
                                                            }
                                                        },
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
                                                        viewingCreatorHandle != null -> "CREATOR PROFILE"
                                                        isProfileOpen -> if (isMUAUser) "ARTIST PORTFOLIO" else "MEMBER PROFILE"
                                                        currentTab == BeMeTab.FEED -> ""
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

                                                // Profile Circle Icon in Top Right
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isProfileOpen) ChampagneGold else SurfaceLow)
                                                        .border(1.5.dp, ChampagneGold, CircleShape)
                                                        .clickable {
                                                            viewingCreatorHandle = null
                                                            isProfileOpen = !isProfileOpen
                                                        },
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
                                        if (!isProfileOpen && viewingCreatorHandle == null) {
                                            BeMeBottomBar(
                                                currentTab = currentTab,
                                                onTabSelected = navigateToTab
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
                                    if (viewingCreatorHandle != null) {
                                        val targetClean = viewingCreatorHandle!!.trim().removePrefix("@")
                                        val targetLower = targetClean.lowercase()
                                        val creatorPosts = remember(allUniversalLooks, targetLower) {
                                            allUniversalLooks
                                                .filter { it.artistHandle.trim().removePrefix("@").lowercase() == targetLower }
                                                .sortedByDescending { it.timestampMs }
                                        }
                                        val creatorSample = creatorPosts.firstOrNull()
                                        val creatorFollowers = remember(effectiveFollowEdges, targetLower) {
                                            effectiveFollowEdges.count { it.second == targetLower }
                                        }
                                        val creatorFollowing = remember(effectiveFollowEdges, targetLower) {
                                            effectiveFollowEdges.count { it.first == targetLower }
                                        }
                                        val isFollowingCreator = followedHandles.contains(targetLower)
                                        val isOwnCreatorProfile = myHandleLower.isNotBlank() && myHandleLower == targetLower

                                        CreatorProfileContent(
                                            creatorHandle = creatorSample?.artistHandle?.removePrefix("@") ?: targetClean,
                                            creatorName = creatorSample?.artistName ?: targetClean,
                                            isVerifiedMUA = creatorSample?.isVerifiedMUA ?: false,
                                            creatorPosts = creatorPosts,
                                            followersCount = creatorFollowers,
                                            followingCount = creatorFollowing,
                                            isFollowing = isFollowingCreator,
                                            isOwnProfile = isOwnCreatorProfile,
                                            onFollowToggle = { handleFollowToggle(targetClean, !isFollowingCreator) },
                                            onTagClicked = { tag -> selectedProductTag = tag },
                                            onViewAllTags = { look -> activeSheetLook = look },
                                            onLikeClicked = { look ->
                                                val willLike = !likedLookIds.contains(look.id)
                                                if (willLike) likedLookIds.add(look.id) else likedLookIds.remove(look.id)
                                                scope.launch {
                                                    repository.toggleLikeLook(look.id)
                                                    firestoreFeedService.toggleLikeInCloud(look.id, willLike)
                                                }
                                            },
                                            onSaveToVanityClicked = handleToggleSavePost,
                                            onCommentsClicked = { look -> activeCommentsLook = look }
                                        )
                                    } else if (isProfileOpen) {
                                        ProfileTabContent(
                                            name = currentUserName.ifBlank { currentUserHandle.removePrefix("@").ifBlank { "BeMe Member" } },
                                            handle = currentUserHandle.removePrefix("@").ifBlank { "BeMeMember" },
                                            email = currentUserEmail,
                                            isMUA = isMUAUser,
                                            userPosts = userPosts,
                                            savedPosts = savedPosts,
                                            followersCount = myFollowersCount,
                                            followingCount = myFollowingCount,
                                            likesCount = userPosts.sumOf { it.likesCount },
                                            followedHandles = followedHandles,
                                            onTagClicked = { tag -> selectedProductTag = tag },
                                            onViewAllTags = { look -> activeSheetLook = look },
                                            onLikeClicked = { look ->
                                                val willLike = !likedLookIds.contains(look.id)
                                                if (willLike) likedLookIds.add(look.id) else likedLookIds.remove(look.id)
                                                scope.launch {
                                                    repository.toggleLikeLook(look.id)
                                                    firestoreFeedService.toggleLikeInCloud(look.id, willLike)
                                                }
                                            },
                                            onSaveToVanityClicked = handleToggleSavePost,
                                            onCommentsClicked = { look -> activeCommentsLook = look },
                                            onFollowToggle = handleFollowToggle,
                                            onCreatorClicked = { creatorHandle ->
                                                isProfileOpen = false
                                                viewingCreatorHandle = creatorHandle
                                            },
                                            onCheckUsernameAvailable = { candidate ->
                                                firestoreFeedService.checkUsernameAvailable(
                                                    candidateUsername = candidate,
                                                    currentUserId = sessionManager.userId,
                                                    currentUsername = currentUserHandle,
                                                    knownLooks = allUniversalLooks
                                                )
                                            },
                                            onUpdateProfileName = { newDisplayName, newUsername ->
                                                val result = firestoreFeedService.updateUsernameInCloud(
                                                    userId = sessionManager.userId,
                                                    oldUsername = currentUserHandle,
                                                    newUsername = newUsername,
                                                    newDisplayName = newDisplayName,
                                                    knownLooks = allUniversalLooks
                                                )
                                                if (result.success) {
                                                    sessionManager.userName = result.newDisplayName
                                                    sessionManager.userHandle = result.newUsername
                                                    currentUserName = result.newDisplayName
                                                    currentUserHandle = result.newUsername
                                                    repository.setCurrentUser(
                                                        name = result.newDisplayName,
                                                        handle = result.newUsername,
                                                        isMUA = isMUAUser
                                                    )
                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        "Updated name to ${result.newUsername} ✨",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    true to null
                                                } else {
                                                    false to (result.errorMessage ?: "Username is not available")
                                                }
                                            },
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
                                                viewingCreatorHandle = null
                                                tabBackStack.clear()
                                                localFollowOverrides.clear()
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
                                                Column(modifier = Modifier.fillMaxSize()) {
                                                    // For You / Following Feed Mode Bar
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(NeutralAlabaster)
                                                            .padding(horizontal = 20.dp, vertical = 6.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(9999.dp),
                                                            color = if (feedMode == FeedMode.FOR_YOU) ChampagneGold else SurfaceLow,
                                                            border = if (feedMode == FeedMode.FOR_YOU) null else BorderStroke(1.dp, BorderSubtle),
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(9999.dp))
                                                                .clickable { feedMode = FeedMode.FOR_YOU }
                                                        ) {
                                                            Text(
                                                                text = "For You",
                                                                color = if (feedMode == FeedMode.FOR_YOU) Color.White else TextSecondary,
                                                                fontSize = 12.sp,
                                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                                            )
                                                        }

                                                        Surface(
                                                            shape = RoundedCornerShape(9999.dp),
                                                            color = if (feedMode == FeedMode.FOLLOWING) ChampagneGold else SurfaceLow,
                                                            border = if (feedMode == FeedMode.FOLLOWING) null else BorderStroke(1.dp, BorderSubtle),
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(9999.dp))
                                                                .clickable { feedMode = FeedMode.FOLLOWING }
                                                        ) {
                                                            Text(
                                                                text = if (myFollowingCount > 0) "Following ($myFollowingCount)" else "Following",
                                                                color = if (feedMode == FeedMode.FOLLOWING) Color.White else TextSecondary,
                                                                fontSize = 12.sp,
                                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                                            )
                                                        }
                                                    }

                                                    EditorialFeedList(
                                                        feedItems = feedItems,
                                                        onTagClicked = { tag ->
                                                            selectedProductTag = tag
                                                        },
                                                        onViewAllTags = { look ->
                                                            activeSheetLook = look
                                                        },
                                                        onLikeClicked = { look ->
                                                            val willLike = !likedLookIds.contains(look.id)
                                                            if (willLike) likedLookIds.add(look.id) else likedLookIds.remove(look.id)
                                                            scope.launch {
                                                                repository.toggleLikeLook(look.id)
                                                                firestoreFeedService.toggleLikeInCloud(look.id, willLike)
                                                            }
                                                        },
                                                        onSaveToVanityClicked = handleToggleSavePost,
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
                                                        currentUserHandle = currentUserHandle,
                                                        followedHandles = followedHandles,
                                                        onFollowToggle = handleFollowToggle,
                                                        onCreatorClicked = { creatorHandle ->
                                                            if (creatorHandle.equals(currentUserHandle.removePrefix("@"), ignoreCase = true)) {
                                                                isProfileOpen = true
                                                            } else {
                                                                viewingCreatorHandle = creatorHandle
                                                            }
                                                        },
                                                        emptyStateTitle = if (feedMode == FeedMode.FOLLOWING) "Your Following Feed" else null,
                                                        emptyStateMessage = if (feedMode == FeedMode.FOLLOWING) {
                                                            "Follow creators to see their latest posts pop up right here."
                                                        } else null,
                                                        emptyStateActionLabel = if (feedMode == FeedMode.FOLLOWING) "Browse For You" else null,
                                                        onEmptyStateAction = { feedMode = FeedMode.FOR_YOU },
                                                        isRefreshing = isRefreshingFeed,
                                                        onRefresh = {
                                                            scope.launch {
                                                                isRefreshingFeed = true
                                                                val fresh = firestoreFeedService.fetchGlobalLooksFromServer()
                                                                if (fresh.isNotEmpty()) {
                                                                    manualRefreshedLooks = fresh
                                                                }
                                                                isRefreshingFeed = false
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                            BeMeTab.EXPLORE -> {
                                                ExploreTabContent(
                                                    looks = allUniversalLooks.sortedByDescending { it.timestampMs },
                                                    onTagClicked = { tag ->
                                                        selectedProductTag = tag
                                                    },
                                                    onViewAllTags = { look ->
                                                        activeSheetLook = look
                                                    },
                                                    onLikeClicked = { look ->
                                                        val willLike = !likedLookIds.contains(look.id)
                                                        if (willLike) likedLookIds.add(look.id) else likedLookIds.remove(look.id)
                                                        scope.launch {
                                                            repository.toggleLikeLook(look.id)
                                                            firestoreFeedService.toggleLikeInCloud(look.id, willLike)
                                                        }
                                                    },
                                                    onSaveToVanityClicked = handleToggleSavePost,
                                                    onCommentsClicked = { look ->
                                                        activeCommentsLook = look
                                                    },
                                                    currentUserHandle = currentUserHandle,
                                                    followedHandles = followedHandles,
                                                    onFollowToggle = handleFollowToggle,
                                                    onCreatorClicked = { creatorHandle ->
                                                        if (creatorHandle.equals(currentUserHandle.removePrefix("@"), ignoreCase = true)) {
                                                            isProfileOpen = true
                                                        } else {
                                                            viewingCreatorHandle = creatorHandle
                                                        }
                                                    }
                                                )
                                            }
                                            BeMeTab.VANITY -> {
                                                VanityTabContent(
                                                    looks = allUniversalLooks,
                                                    savedProducts = effectiveVanityProducts,
                                                    onProductClicked = { tag -> selectedProductTag = tag },
                                                    onRemoveProduct = handleRemoveProductFromVanity,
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

                // Modal Bottom Sheet: Comments Section (Universal Cloud + Local fallback, Sorted by Likes)
                activeCommentsLook?.let { look ->
                    val isCloudLook = remember(cloudLooks, look.id) { cloudLooks.any { it.id == look.id } }
                    val localComments by remember(look.id) {
                        repository.getCommentsForLook(look.id)
                    }.collectAsState(initial = emptyList())
                    val cloudComments by remember(look.id) {
                        firestoreFeedService.observeCommentsForLook(look.id)
                    }.collectAsState(initial = emptyList())
                    val mergedComments = remember(cloudComments, localComments, isCloudLook, likedCommentIds.toList()) {
                        val sourceComments = if (isCloudLook) {
                            cloudComments
                        } else {
                            val cloudIds = cloudComments.map { it.id }.toSet()
                            cloudComments + localComments.filterNot { cloudIds.contains(it.id) }
                        }
                        sourceComments
                            .distinctBy { it.id }
                            .map { c -> c.copy(isLikedByMe = likedCommentIds.contains(c.id) || c.isLikedByMe) }
                            .sortedByDescending { it.likesCount }
                    }
                    CommentsBottomSheet(
                        look = look,
                        comments = mergedComments,
                        onDismiss = { activeCommentsLook = null },
                        onLikeComment = { commentId ->
                            val willLike = !likedCommentIds.contains(commentId)
                            if (willLike) likedCommentIds.add(commentId) else likedCommentIds.remove(commentId)
                            scope.launch {
                                if (!isCloudLook) {
                                    repository.toggleCommentLike(commentId)
                                }
                                firestoreFeedService.toggleCommentLikeInCloud(look.id, commentId, willLike)
                            }
                        },
                        onAddComment = { text ->
                            val authorName = currentUserName.ifBlank { "BeMe Member" }
                            val authorHandle = currentUserHandle.trim().removePrefix("@").ifBlank { "member" }
                            scope.launch {
                                if (isCloudLook) {
                                    // Firestore real-time listener immediately shows latency-compensated write once
                                    firestoreFeedService.addCommentToCloud(
                                        lookId = look.id,
                                        content = text,
                                        authorName = authorName,
                                        authorHandle = authorHandle,
                                        isMUA = isMUAUser
                                    )
                                } else {
                                    repository.addComment(
                                        lookId = look.id,
                                        content = text,
                                        authorName = authorName,
                                        authorHandle = authorHandle,
                                        isMUA = isMUAUser
                                    )
                                }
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
                            onAddToVanity = handleAddProductToVanity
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
                            onAddToVanity = handleAddProductToVanity
                        )
                    }
                }
            }
        }
    }
}
