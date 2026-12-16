package com.ingram.beme

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.ingram.beme.data.BeMeFirebaseMessagingService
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
import kotlinx.coroutines.tasks.await

private enum class FeedMode { FOR_YOU, FOLLOWING }

private data class PendingReport(
    val targetType: String,
    val targetId: String,
    val targetAuthorHandle: String
)

class MainActivity : ComponentActivity() {

    private val repository = FakeBeMeRepository()
    private val firestoreFeedService by lazy { FirestoreFeedService(this) }
    private val firebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firebaseAnalytics by lazy { FirebaseAnalytics.getInstance(this) }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        BeMeFirebaseMessagingService.ensureNotificationChannel(this)

        setContent {
            val scope = rememberCoroutineScope()
            val context = LocalContext.current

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

            // Real Firebase Auth state (upgrades legacy pre-Build 34 local sessions cleanly)
            var currentUid by remember { mutableStateOf(firebaseAuth.currentUser?.uid.orEmpty()) }
            val needsAuthUpgrade = sessionManager.isLoggedIn && currentUid.isBlank()

            var isLoggedIn by remember { mutableStateOf(sessionManager.isLoggedIn && currentUid.isNotBlank()) }
            var currentUserName by remember { mutableStateOf(sessionManager.userName) }
            var currentUserHandle by remember { mutableStateOf(sessionManager.userHandle.removePrefix("@")) }
            var currentUserEmail by remember { mutableStateOf(firebaseAuth.currentUser?.email ?: sessionManager.userEmail) }
            var currentUserBio by remember { mutableStateOf(sessionManager.userBio) }
            var currentUserAvatarUrl by remember { mutableStateOf(sessionManager.userAvatarUrl) }
            var isMUAUser by remember { mutableStateOf(sessionManager.isMUA) }
            var hasCompletedTutorial by remember { mutableStateOf(sessionManager.hasCompletedTutorial) }
            var currentTab by remember { mutableStateOf(BeMeTab.FEED) }
            val tabBackStack = remember { mutableStateListOf<BeMeTab>() }

            // Request POST_NOTIFICATIONS runtime permission on Android 13+
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ -> }

            LaunchedEffect(isLoggedIn, currentUid) {
                if (isLoggedIn && currentUid.isNotBlank()) {
                    FirebaseCrashlytics.getInstance().setUserId(currentUid)
                    firestoreFeedService.registerFcmToken(currentUid)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
            }

            // Real-time cloud streams
            val realtimeCloudLooksOrNull by firestoreFeedService.observeGlobalLooks().collectAsState(initial = null)
            val realtimeCloudLooks = realtimeCloudLooksOrNull ?: emptyList()
            var manualRefreshedLooks by remember { mutableStateOf<List<LookPost>>(emptyList()) }
            var isRefreshingFeed by remember { mutableStateOf(false) }
            val localUserPosts by repository.getUserPosts().collectAsState(initial = emptyList())
            val userProfilesByHandle by firestoreFeedService.observeAllUserProfiles().collectAsState(initial = emptyMap())

            // Pluggable Feed Ranking Algorithms
            val feedRankingAlgorithm: FeedRankingAlgorithm = remember { ChronologicalUniversalFeedAlgorithm() }
            val followingFeedAlgorithm: FeedRankingAlgorithm = remember { FollowingFeedAlgorithm() }

            // Real-time cloud follow graph + optimistic local overrides
            val cloudFollowEdges by firestoreFeedService.observeAllFollows().collectAsState(initial = emptyList())
            val localFollowOverrides = remember(currentUid) { mutableStateMapOf<String, Boolean>() }

            // Per-user persistent likes + optimistic overrides
            val cloudLikedLookIds by remember(currentUid) {
                firestoreFeedService.observeUserLikedLookIds(currentUid)
            }.collectAsState(initial = emptySet())
            val localLikeOverrides = remember(currentUid) { mutableStateMapOf<String, Boolean>() }

            val effectiveLikedLookIds = remember(cloudLikedLookIds, localLikeOverrides.toMap()) {
                val set = cloudLikedLookIds.toMutableSet()
                localLikeOverrides.forEach { (id, liked) ->
                    if (liked) set.add(id) else set.remove(id)
                }
                set.toSet()
            }

            val cloudLikedCommentIds by remember(currentUid) {
                firestoreFeedService.observeUserLikedCommentIds(currentUid)
            }.collectAsState(initial = emptySet())
            val localCommentLikeOverrides = remember(currentUid) { mutableStateMapOf<String, Boolean>() }

            val effectiveLikedCommentIds = remember(cloudLikedCommentIds, localCommentLikeOverrides.toMap()) {
                val set = cloudLikedCommentIds.toMutableSet()
                localCommentLikeOverrides.forEach { (id, liked) ->
                    if (liked) set.add(id) else set.remove(id)
                }
                set.toSet()
            }

            // Moderation: real-time blocked users list
            val cloudBlockedHandles by remember(currentUid) {
                firestoreFeedService.observeBlockedHandles(currentUid)
            }.collectAsState(initial = emptySet())
            val localBlockedOverrides = remember(currentUid) { mutableStateMapOf<String, Boolean>() }
            val effectiveBlockedHandles = remember(cloudBlockedHandles, localBlockedOverrides.toMap()) {
                val set = cloudBlockedHandles.toMutableSet()
                localBlockedOverrides.forEach { (h, blocked) ->
                    if (blocked) set.add(h) else set.remove(h)
                }
                set.toSet()
            }

            val cloudLooks = remember(realtimeCloudLooks, manualRefreshedLooks) {
                if (realtimeCloudLooks.isNotEmpty()) realtimeCloudLooks else manualRefreshedLooks
            }

            // Navigation & modal states
            var activeSheetLook by remember { mutableStateOf<LookPost?>(null) }
            var activeCommentsLook by remember { mutableStateOf<LookPost?>(null) }
            var activeChatThread by remember { mutableStateOf<ChatThread?>(null) }
            var selectedProductTag by remember { mutableStateOf<ProductTag?>(null) }
            var isProfileOpen by remember { mutableStateOf(false) }
            var viewingCreatorHandle by remember { mutableStateOf<String?>(null) }
            var isCreatingPost by remember { mutableStateOf(false) }
            var feedMode by remember { mutableStateOf(FeedMode.FOR_YOU) }
            var pendingReport by remember { mutableStateOf<PendingReport?>(null) }
            var pendingBlockHandle by remember { mutableStateOf<String?>(null) }

            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val commentsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val productSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

            val myHandleLower = remember(currentUserHandle) {
                currentUserHandle.trim().removePrefix("@").lowercase()
            }

            // Real-time cloud DM threads
            val cloudChatThreads by remember(myHandleLower) {
                firestoreFeedService.observeUserThreads(myHandleLower)
            }.collectAsState(initial = emptyList())

            // Compute live followed handles & follower/following counts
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

            // Real-time cloud Saved Posts + Saved Vanity Products
            val cloudSavedLookIds by remember(myHandleLower) {
                firestoreFeedService.observeSavedLookIds(myHandleLower)
            }.collectAsState(initial = emptySet())
            val localSavedOverrides = remember(myHandleLower) { mutableStateMapOf<String, Boolean>() }

            val effectiveSavedLookIds = remember(cloudSavedLookIds, localSavedOverrides.toMap()) {
                val set = cloudSavedLookIds.toMutableSet()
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

            val followedHandles = remember(effectiveFollowEdges, myHandleLower) {
                if (myHandleLower.isBlank()) emptySet()
                else effectiveFollowEdges.filter { it.first == myHandleLower }.map { it.second }.toSet()
            }

            val myFollowersCount = remember(effectiveFollowEdges, myHandleLower) {
                if (myHandleLower.isBlank()) 0
                else effectiveFollowEdges.count { it.second == myHandleLower }
            }

            val myFollowingCount = remember(followedHandles) { followedHandles.size }

            val handleToggleLikePost: (LookPost) -> Unit = { look ->
                val willLike = !effectiveLikedLookIds.contains(look.id)
                localLikeOverrides[look.id] = willLike
                scope.launch {
                    firestoreFeedService.toggleLikeInCloud(look.id, willLike, currentUid)
                }
            }

            val handleToggleSavePost: (LookPost) -> Unit = { look ->
                val willSave = !effectiveSavedLookIds.contains(look.id)
                localSavedOverrides[look.id] = willSave
                scope.launch {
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
                    firebaseAnalytics.logEvent(if (willFollow) "follow_creator" else "unfollow_creator", null)
                    Toast.makeText(
                        this@MainActivity,
                        if (willFollow) "Following $targetClean" else "Unfollowed $targetClean",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            val handleOpenConversation: (String, String, Boolean) -> Unit = { targetHandle, targetName, targetMUA ->
                scope.launch {
                    val thread = firestoreFeedService.openOrCreateThread(
                        myHandle = currentUserHandle,
                        myName = currentUserName,
                        myIsMUA = isMUAUser,
                        targetHandle = targetHandle,
                        targetName = targetName,
                        targetIsMUA = targetMUA
                    )
                    viewingCreatorHandle = null
                    isProfileOpen = false
                    activeChatThread = thread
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

            // Root in-app navigation BackHandler
            val hasBackStack = isLoggedIn && hasCompletedTutorial && (
                pendingReport != null ||
                    pendingBlockHandle != null ||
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
                    pendingReport != null -> pendingReport = null
                    pendingBlockHandle != null -> pendingBlockHandle = null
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

            // Synchronize cloud UserProfile & username registry on authenticated login
            LaunchedEffect(isLoggedIn, currentUid) {
                if (isLoggedIn && currentUid.isNotBlank()) {
                    sessionManager.userId = currentUid
                    val synced = firestoreFeedService.syncUserProfile(
                        uid = currentUid,
                        username = currentUserHandle,
                        displayName = currentUserName,
                        email = currentUserEmail,
                        isMUA = isMUAUser,
                        bio = currentUserBio,
                        avatarUrl = currentUserAvatarUrl
                    )
                    if (synced.username.isNotBlank()) {
                        currentUserHandle = synced.username
                        sessionManager.userHandle = synced.username
                    }
                    if (synced.displayName.isNotBlank()) {
                        currentUserName = synced.displayName
                        sessionManager.userName = synced.displayName
                    }
                    currentUserBio = synced.bio
                    sessionManager.userBio = synced.bio
                    currentUserAvatarUrl = synced.avatarUrl
                    sessionManager.userAvatarUrl = synced.avatarUrl
                    isMUAUser = synced.isMUA
                    sessionManager.isMUA = synced.isMUA

                    repository.setCurrentUser(
                        name = currentUserName,
                        handle = currentUserHandle,
                        isMUA = isMUAUser
                    )
                    firestoreFeedService.ensureUsernameRegistered(
                        userId = currentUid,
                        username = currentUserHandle,
                        displayName = currentUserName
                    )
                }
            }

            // Self-heal any older posts published before Build 29 if their local photo still exists on this device
            LaunchedEffect(cloudLooks, isLoggedIn) {
                if (isLoggedIn && cloudLooks.any { it.imageUrl.startsWith("file:") || it.imageUrl.startsWith("/") }) {
                    firestoreFeedService.backfillLocalPhotosToCloud(cloudLooks)
                }
            }

            // Universal Feed (real cloud posts only, hydrated with live avatars, persistent likes, saved state, and block filter)
            val allUniversalLooks = remember(
                cloudLooks,
                localUserPosts,
                userProfilesByHandle,
                effectiveLikedLookIds,
                effectiveSavedLookIds,
                effectiveBlockedHandles
            ) {
                val cloudIds = cloudLooks.map { it.id }.toSet()
                val pendingLocalPublishes = localUserPosts.filter { it.id.startsWith("look_") && !cloudIds.contains(it.id) }

                (cloudLooks + pendingLocalPublishes)
                    .filterNot { post ->
                        val authorLower = post.artistHandle.trim().removePrefix("@").lowercase()
                        effectiveBlockedHandles.contains(authorLower)
                    }
                    .map { post ->
                        val authorLower = post.artistHandle.trim().removePrefix("@").lowercase()
                        val profile = userProfilesByHandle[authorLower]
                        val resolvedAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: post.artistAvatarUrl
                        post.copy(
                            artistAvatarUrl = resolvedAvatar,
                            isVerifiedMUA = profile?.isMUA ?: post.isVerifiedMUA,
                            isLikedByMe = effectiveLikedLookIds.contains(post.id),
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
                rankedLooks.map { FeedItem.Look(it) }
            }

            val userPosts = remember(allUniversalLooks, currentUserHandle) {
                allUniversalLooks.filter {
                    currentUserHandle.isNotBlank() &&
                        it.artistHandle.trim().removePrefix("@").equals(currentUserHandle.trim().removePrefix("@"), ignoreCase = true)
                }.sortedByDescending { it.timestampMs }
            }

            // Directory of creators available to message (from cloud profiles + active look authors, excluding self & blocked)
            val availableCreators = remember(userProfilesByHandle, allUniversalLooks, myHandleLower, effectiveBlockedHandles) {
                val map = linkedMapOf<String, Pair<String, String>>()
                userProfilesByHandle.values.forEach { p ->
                    val lower = p.username.lowercase()
                    if (lower.isNotBlank() && lower != myHandleLower && !effectiveBlockedHandles.contains(lower)) {
                        map[lower] = p.username to p.displayName
                    }
                }
                allUniversalLooks.forEach { post ->
                    val clean = post.artistHandle.trim().removePrefix("@")
                    val lower = clean.lowercase()
                    if (lower.isNotBlank() && lower != myHandleLower && !effectiveBlockedHandles.contains(lower) && !map.containsKey(lower)) {
                        map[lower] = clean to post.artistName
                    }
                }
                map.values.toList().sortedBy { it.first.lowercase() }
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
                    targetState = Triple(isLoggedIn, hasCompletedTutorial, currentUid),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "AppScreenNavigation"
                ) { (loggedIn, tutorialDone, _) ->
                    when {
                        // 1. Real Firebase Authentication Gate
                        !loggedIn -> {
                            AuthScreen(
                                prefillName = sessionManager.userName,
                                prefillHandle = sessionManager.userHandle,
                                prefillEmail = sessionManager.userEmail,
                                upgradePrompt = if (needsAuthUpgrade) {
                                    "Sign in with your password to enable secure cloud sync, direct messaging, and account protection."
                                } else null,
                                onAuthSuccess = { uid, name, userHandle, email ->
                                    val cleanHandle = userHandle.trim().removePrefix("@")
                                    sessionManager.userId = uid
                                    sessionManager.saveSession(
                                        name = name,
                                        handle = cleanHandle,
                                        email = email,
                                        isMUA = sessionManager.isMUA
                                    )
                                    currentUid = uid
                                    currentUserName = name
                                    currentUserHandle = cleanHandle
                                    currentUserEmail = email
                                    isLoggedIn = true
                                    firebaseAnalytics.logEvent(FirebaseAnalytics.Event.LOGIN, null)
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Welcome to BeMe, ${name.ifBlank { cleanHandle }}!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }

                        // 2. Onboarding Tutorial Walkthrough with Profile Type Selection
                        !tutorialDone -> {
                            TutorialScreen(
                                initialIsMUA = isMUAUser,
                                onCompleteTutorial = { chosenIsMUA ->
                                    sessionManager.isMUA = chosenIsMUA
                                    isMUAUser = chosenIsMUA
                                    sessionManager.completeTutorial()
                                    hasCompletedTutorial = true
                                    scope.launch {
                                        firestoreFeedService.updateProfileDetails(
                                            uid = currentUid,
                                            username = currentUserHandle,
                                            bio = currentUserBio,
                                            isMUA = chosenIsMUA
                                        )
                                    }
                                    repository.setCurrentUser(
                                        name = currentUserName,
                                        handle = currentUserHandle,
                                        isMUA = chosenIsMUA
                                    )
                                }
                            )
                        }

                        // 3. Main Authenticated BeMe Experience
                        else -> {
                            if (isCreatingPost) {
                                CreatePostScreen(
                                    onDismiss = { isCreatingPost = false },
                                    onPublish = { newTitle, newCaption, newLocation, imageUri, aspectRatio, tags ->
                                        scope.launch {
                                            val cleanHandle = currentUserHandle.trim().removePrefix("@").ifBlank { "creator" }
                                            val resolvedAvatar = currentUserAvatarUrl.ifBlank { "https://beme-782f8.web.app/assets/app-icon.png" }
                                            val newPost = LookPost(
                                                id = "look_${System.currentTimeMillis()}",
                                                artistId = "artist-$cleanHandle",
                                                artistHandle = cleanHandle,
                                                artistName = currentUserName.ifBlank { cleanHandle },
                                                artistAvatarUrl = resolvedAvatar,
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
                                            repository.publishLook(newPost)
                                            isCreatingPost = false
                                            isProfileOpen = false
                                            viewingCreatorHandle = null
                                            feedMode = FeedMode.FOR_YOU
                                            currentTab = BeMeTab.FEED
                                            Toast.makeText(this@MainActivity, "Publishing look...", Toast.LENGTH_SHORT).show()

                                            try {
                                                val cloudPost = firestoreFeedService.publishLookToCloud(newPost, imageUri)
                                                repository.publishLook(cloudPost)
                                                firebaseAnalytics.logEvent("publish_look", null)
                                                Toast.makeText(this@MainActivity, "Published to BeMe feed ✨", Toast.LENGTH_SHORT).show()
                                            } catch (t: Throwable) {
                                                Log.e("MainActivity", "Failed to sync look to cloud", t)
                                                FirebaseCrashlytics.getInstance().recordException(t)
                                                Toast.makeText(this@MainActivity, "Cloud sync issue: ${t.localizedMessage ?: "Check connection"}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                )
                            } else if (activeChatThread != null) {
                                val thread = activeChatThread!!
                                val liveMessages by remember(thread.id, myHandleLower) {
                                    firestoreFeedService.observeMessagesForThread(thread.id, myHandleLower)
                                }.collectAsState(initial = emptyList())
                                val liveThread = remember(thread, liveMessages) {
                                    thread.copy(messages = liveMessages)
                                }
                                MessageThreadView(
                                    thread = liveThread,
                                    onBack = { activeChatThread = null },
                                    onSendMessage = { text, attType, mediaRes, dur ->
                                        scope.launch {
                                            firestoreFeedService.sendMessageToCloud(
                                                threadId = thread.id,
                                                senderHandle = currentUserHandle,
                                                text = text,
                                                attachmentType = attType,
                                                attachmentMediaRes = mediaRes,
                                                videoDuration = dur
                                            )
                                        }
                                    }
                                )
                            } else {
                                Scaffold(
                                    topBar = {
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
                                                        fontWeight = FontWeight.Bold,
                                                        letterSpacing = 1.sp
                                                    )
                                                    val subtitle = when {
                                                        viewingCreatorHandle != null -> "CREATOR PROFILE"
                                                        isProfileOpen -> if (isMUAUser) "ARTIST PORTFOLIO" else "MEMBER PROFILE"
                                                        currentTab == BeMeTab.FEED -> ""
                                                        currentTab == BeMeTab.EXPLORE -> "EXPLORE & DISCOVER"
                                                        currentTab == BeMeTab.VANITY -> "MY VANITY SHELF"
                                                        currentTab == BeMeTab.INBOX -> "DIRECT MESSAGES"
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
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.width(10.dp))

                                                // Top-right Profile Avatar Circle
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
                                                    if (currentUserAvatarUrl.isNotBlank() && !currentUserAvatarUrl.endsWith("app-icon.png")) {
                                                        val avatarModel = remember(currentUserAvatarUrl) {
                                                            resolveLookImageData(currentUserAvatarUrl, R.drawable.app_logo)
                                                        }
                                                        AsyncImage(
                                                            model = ImageRequest.Builder(context)
                                                                .data(avatarModel)
                                                                .crossfade(true)
                                                                .error(R.drawable.app_logo)
                                                                .build(),
                                                            contentDescription = "Profile",
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Text(
                                                            text = profileInitials,
                                                            color = if (isProfileOpen) Color.White else ChampagneGold,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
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
                                            val creatorProfile = userProfilesByHandle[targetLower]
                                            val creatorFollowers = remember(effectiveFollowEdges, targetLower) {
                                                effectiveFollowEdges.count { it.second == targetLower }
                                            }
                                            val creatorFollowing = remember(effectiveFollowEdges, targetLower) {
                                                effectiveFollowEdges.count { it.first == targetLower }
                                            }
                                            val isFollowingCreator = followedHandles.contains(targetLower)
                                            val isOwnCreatorProfile = myHandleLower.isNotBlank() && myHandleLower == targetLower
                                            val resolvedCreatorHandle = creatorProfile?.username ?: creatorSample?.artistHandle?.removePrefix("@") ?: targetClean
                                            val resolvedCreatorName = creatorProfile?.displayName ?: creatorSample?.artistName ?: targetClean
                                            val resolvedCreatorMUA = creatorProfile?.isMUA ?: creatorSample?.isVerifiedMUA ?: false

                                            CreatorProfileContent(
                                                creatorHandle = resolvedCreatorHandle,
                                                creatorName = resolvedCreatorName,
                                                creatorAvatarUrl = creatorProfile?.avatarUrl ?: creatorSample?.artistAvatarUrl.orEmpty(),
                                                creatorBio = creatorProfile?.bio.orEmpty(),
                                                isVerifiedMUA = resolvedCreatorMUA,
                                                creatorPosts = creatorPosts,
                                                followersCount = creatorFollowers,
                                                followingCount = creatorFollowing,
                                                isFollowing = isFollowingCreator,
                                                isOwnProfile = isOwnCreatorProfile,
                                                onFollowToggle = { handleFollowToggle(resolvedCreatorHandle, !isFollowingCreator) },
                                                onMessageCreator = { handleOpenConversation(resolvedCreatorHandle, resolvedCreatorName, resolvedCreatorMUA) },
                                                onReportUser = {
                                                    pendingReport = PendingReport(
                                                        targetType = "user",
                                                        targetId = resolvedCreatorHandle,
                                                        targetAuthorHandle = resolvedCreatorHandle
                                                    )
                                                },
                                                onBlockUser = { pendingBlockHandle = resolvedCreatorHandle },
                                                onTagClicked = { tag -> selectedProductTag = tag },
                                                onViewAllTags = { look -> activeSheetLook = look },
                                                onLikeClicked = handleToggleLikePost,
                                                onSaveToVanityClicked = handleToggleSavePost,
                                                onCommentsClicked = { look -> activeCommentsLook = look }
                                            )
                                        } else if (isProfileOpen) {
                                            ProfileTabContent(
                                                name = currentUserName.ifBlank { currentUserHandle.removePrefix("@").ifBlank { "BeMe Member" } },
                                                handle = currentUserHandle.removePrefix("@").ifBlank { "BeMeMember" },
                                                email = currentUserEmail,
                                                bio = currentUserBio,
                                                avatarUrl = currentUserAvatarUrl,
                                                isMUA = isMUAUser,
                                                userPosts = userPosts,
                                                savedPosts = savedPosts,
                                                followersCount = myFollowersCount,
                                                followingCount = myFollowingCount,
                                                likesCount = userPosts.sumOf { it.likesCount },
                                                followedHandles = followedHandles,
                                                blockedHandles = effectiveBlockedHandles,
                                                onTagClicked = { tag -> selectedProductTag = tag },
                                                onViewAllTags = { look -> activeSheetLook = look },
                                                onLikeClicked = handleToggleLikePost,
                                                onSaveToVanityClicked = handleToggleSavePost,
                                                onCommentsClicked = { look -> activeCommentsLook = look },
                                                onFollowToggle = handleFollowToggle,
                                                onCreatorClicked = { creatorHandle ->
                                                    isProfileOpen = false
                                                    viewingCreatorHandle = creatorHandle
                                                },
                                                onReportPost = { post ->
                                                    pendingReport = PendingReport("look", post.id, post.artistHandle.removePrefix("@"))
                                                },
                                                onBlockUser = { handle -> pendingBlockHandle = handle },
                                                onCheckUsernameAvailable = { candidate ->
                                                    firestoreFeedService.checkUsernameAvailable(
                                                        candidateUsername = candidate,
                                                        currentUserId = currentUid,
                                                        currentUsername = currentUserHandle,
                                                        knownLooks = allUniversalLooks
                                                    )
                                                },
                                                onUpdateProfileName = { newDisplayName, newUsername, newBio, newIsMUA ->
                                                    val result = firestoreFeedService.updateUsernameInCloud(
                                                        userId = currentUid,
                                                        oldUsername = currentUserHandle,
                                                        newUsername = newUsername,
                                                        newDisplayName = newDisplayName,
                                                        knownLooks = allUniversalLooks
                                                    )
                                                    if (result.success) {
                                                        sessionManager.userName = result.newDisplayName
                                                        sessionManager.userHandle = result.newUsername
                                                        sessionManager.userBio = newBio
                                                        sessionManager.isMUA = newIsMUA
                                                        currentUserName = result.newDisplayName
                                                        currentUserHandle = result.newUsername
                                                        currentUserBio = newBio
                                                        isMUAUser = newIsMUA
                                                        firestoreFeedService.syncUserProfile(
                                                            uid = currentUid,
                                                            username = result.newUsername,
                                                            displayName = result.newDisplayName,
                                                            email = currentUserEmail,
                                                            isMUA = newIsMUA,
                                                            bio = newBio,
                                                            avatarUrl = currentUserAvatarUrl
                                                        )
                                                        firestoreFeedService.updateProfileDetails(
                                                            uid = currentUid,
                                                            username = result.newUsername,
                                                            bio = newBio,
                                                            isMUA = newIsMUA
                                                        )
                                                        repository.setCurrentUser(
                                                            name = result.newDisplayName,
                                                            handle = result.newUsername,
                                                            isMUA = newIsMUA
                                                        )
                                                        Toast.makeText(
                                                            this@MainActivity,
                                                            "Profile updated ✨",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                        true to null
                                                    } else {
                                                        false to (result.errorMessage ?: "Username is not available")
                                                    }
                                                },
                                                onUploadAvatar = { localUriString ->
                                                    scope.launch {
                                                        Toast.makeText(this@MainActivity, "Updating profile photo...", Toast.LENGTH_SHORT).show()
                                                        val uploadedUrl = firestoreFeedService.uploadProfileAvatar(
                                                            uid = currentUid,
                                                            username = currentUserHandle,
                                                            localUriString = localUriString
                                                        )
                                                        if (!uploadedUrl.isNullOrBlank()) {
                                                            currentUserAvatarUrl = uploadedUrl
                                                            sessionManager.userAvatarUrl = uploadedUrl
                                                            Toast.makeText(this@MainActivity, "Profile photo updated ✨", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(this@MainActivity, "Could not update photo", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                },
                                                onUnblockUser = { blockedHandle ->
                                                    localBlockedOverrides[blockedHandle.lowercase()] = false
                                                    scope.launch {
                                                        firestoreFeedService.unblockUserInCloud(currentUid, blockedHandle)
                                                    }
                                                    Toast.makeText(this@MainActivity, "Unblocked $blockedHandle", Toast.LENGTH_SHORT).show()
                                                },
                                                onDeleteAccount = {
                                                    scope.launch {
                                                        val uidToDelete = currentUid
                                                        val handleToDelete = currentUserHandle
                                                        firestoreFeedService.deleteAccountDataInCloud(uidToDelete, handleToDelete)
                                                        try {
                                                            firebaseAuth.currentUser?.delete()?.await()
                                                        } catch (t: Throwable) {
                                                            Log.w("MainActivity", "Auth delete required re-auth; signing out", t)
                                                            firebaseAuth.signOut()
                                                        }
                                                        sessionManager.clearSession()
                                                        isLoggedIn = false
                                                        currentUid = ""
                                                        currentUserName = ""
                                                        currentUserHandle = ""
                                                        currentUserEmail = ""
                                                        currentUserBio = ""
                                                        currentUserAvatarUrl = ""
                                                        isMUAUser = false
                                                        hasCompletedTutorial = false
                                                        isProfileOpen = false
                                                        viewingCreatorHandle = null
                                                        tabBackStack.clear()
                                                        Toast.makeText(this@MainActivity, "Account permanently deleted", Toast.LENGTH_LONG).show()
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
                                                    firebaseAuth.signOut()
                                                    sessionManager.clearSession()
                                                    isLoggedIn = false
                                                    currentUid = ""
                                                    currentUserName = ""
                                                    currentUserHandle = ""
                                                    currentUserEmail = ""
                                                    currentUserBio = ""
                                                    currentUserAvatarUrl = ""
                                                    isMUAUser = false
                                                    hasCompletedTutorial = false
                                                    isProfileOpen = false
                                                    viewingCreatorHandle = null
                                                    tabBackStack.clear()
                                                    localFollowOverrides.clear()
                                                    localLikeOverrides.clear()
                                                    localBlockedOverrides.clear()
                                                    repository.setCurrentUser("", "", false)
                                                    Toast.makeText(this@MainActivity, "Signed out of BeMe", Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        } else {
                                            when (currentTab) {
                                                BeMeTab.FEED -> {
                                                    Column(modifier = Modifier.fillMaxSize()) {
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
                                                                    fontWeight = FontWeight.Bold,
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
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                                                )
                                                            }
                                                        }

                                                        EditorialFeedList(
                                                            feedItems = feedItems,
                                                            onTagClicked = { tag -> selectedProductTag = tag },
                                                            onViewAllTags = { look -> activeSheetLook = look },
                                                            onLikeClicked = handleToggleLikePost,
                                                            onSaveToVanityClicked = handleToggleSavePost,
                                                            onCommentsClicked = { look -> activeCommentsLook = look },
                                                            onAdClicked = { _ -> },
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
                                                            onReportPost = { post ->
                                                                pendingReport = PendingReport("look", post.id, post.artistHandle.removePrefix("@"))
                                                            },
                                                            onBlockUser = { handle -> pendingBlockHandle = handle },
                                                            emptyStateTitle = if (feedMode == FeedMode.FOLLOWING) "Your Following Feed" else if (realtimeCloudLooksOrNull != null) "No Looks Yet" else null,
                                                            emptyStateMessage = if (feedMode == FeedMode.FOLLOWING) {
                                                                "Follow creators to see their latest posts pop up right here."
                                                            } else if (realtimeCloudLooksOrNull != null) {
                                                                "Be the first to share a beauty look with the BeMe community."
                                                            } else null,
                                                            emptyStateActionLabel = if (feedMode == FeedMode.FOLLOWING) "Browse For You" else if (realtimeCloudLooksOrNull != null) "Post Look" else null,
                                                            onEmptyStateAction = {
                                                                if (feedMode == FeedMode.FOLLOWING) feedMode = FeedMode.FOR_YOU
                                                                else isCreatingPost = true
                                                            },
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
                                                        onTagClicked = { tag -> selectedProductTag = tag },
                                                        onViewAllTags = { look -> activeSheetLook = look },
                                                        onLikeClicked = handleToggleLikePost,
                                                        onSaveToVanityClicked = handleToggleSavePost,
                                                        onCommentsClicked = { look -> activeCommentsLook = look },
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
                                                        onReportPost = { post ->
                                                            pendingReport = PendingReport("look", post.id, post.artistHandle.removePrefix("@"))
                                                        },
                                                        onBlockUser = { handle -> pendingBlockHandle = handle }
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
                                                        threads = cloudChatThreads,
                                                        availableCreators = availableCreators,
                                                        onSelectThread = { thread -> activeChatThread = thread },
                                                        onStartConversation = { targetHandle, targetName ->
                                                            val profile = userProfilesByHandle[targetHandle.lowercase()]
                                                            handleOpenConversation(targetHandle, targetName, profile?.isMUA ?: false)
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

                // Modal Bottom Sheet: Comments Section (Cloud-first, persistent likes, block-filtered)
                activeCommentsLook?.let { look ->
                    val cloudComments by remember(look.id) {
                        firestoreFeedService.observeCommentsForLook(look.id)
                    }.collectAsState(initial = emptyList())
                    val filteredComments = remember(cloudComments, effectiveLikedCommentIds, effectiveBlockedHandles) {
                        cloudComments
                            .filterNot { effectiveBlockedHandles.contains(it.authorHandle.trim().removePrefix("@").lowercase()) }
                            .distinctBy { it.id }
                            .map { c -> c.copy(isLikedByMe = effectiveLikedCommentIds.contains(c.id)) }
                            .sortedByDescending { it.likesCount }
                    }
                    CommentsBottomSheet(
                        look = look,
                        comments = filteredComments,
                        onDismiss = { activeCommentsLook = null },
                        onLikeComment = { commentId ->
                            val willLike = !effectiveLikedCommentIds.contains(commentId)
                            localCommentLikeOverrides[commentId] = willLike
                            scope.launch {
                                firestoreFeedService.toggleCommentLikeInCloud(look.id, commentId, willLike, currentUid)
                            }
                        },
                        onAddComment = { text ->
                            val authorName = currentUserName.ifBlank { "BeMe Member" }
                            val authorHandle = currentUserHandle.trim().removePrefix("@").ifBlank { "member" }
                            scope.launch {
                                firestoreFeedService.addCommentToCloud(
                                    lookId = look.id,
                                    content = text,
                                    authorName = authorName,
                                    authorHandle = authorHandle,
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
                            onBuyDirect = { tag -> selectedProductTag = tag },
                            onAddToVanity = handleAddProductToVanity
                        )
                    }
                }

                // Dedicated Product Detail Page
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

                // Moderation Dialog: Report Content
                pendingReport?.let { report ->
                    val reasons = listOf(
                        "Inappropriate or explicit content",
                        "Spam or misleading promotion",
                        "Harassment or hate speech",
                        "Counterfeit or unsafe beauty product"
                    )
                    AlertDialog(
                        onDismissRequest = { pendingReport = null },
                        containerColor = SurfaceLow,
                        title = {
                            Text("Report ${if (report.targetType == "user") "User" else "Post"}", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Select a reason for reporting ${report.targetAuthorHandle}:",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                reasons.forEach { reason ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = NeutralAlabaster,
                                        border = BorderStroke(1.dp, BorderSubtle),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val r = report
                                                pendingReport = null
                                                scope.launch {
                                                    firestoreFeedService.reportContentInCloud(
                                                        reporterUid = currentUid,
                                                        reporterHandle = currentUserHandle,
                                                        targetType = r.targetType,
                                                        targetId = r.targetId,
                                                        targetAuthorHandle = r.targetAuthorHandle,
                                                        reason = reason
                                                    )
                                                }
                                                Toast.makeText(this@MainActivity, "Report submitted. Thank you for keeping BeMe safe.", Toast.LENGTH_LONG).show()
                                            }
                                    ) {
                                        Text(
                                            text = reason,
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { pendingReport = null }) {
                                Text("Cancel", color = TextMuted)
                            }
                        }
                    )
                }

                // Moderation Dialog: Block User
                pendingBlockHandle?.let { target ->
                    AlertDialog(
                        onDismissRequest = { pendingBlockHandle = null },
                        containerColor = SurfaceLow,
                        title = {
                            Text("Block $target?", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        },
                        text = {
                            Text(
                                text = "You will no longer see posts or comments from $target. You can unblock them anytime from your Profile.",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val clean = target.trim().removePrefix("@")
                                    localBlockedOverrides[clean.lowercase()] = true
                                    pendingBlockHandle = null
                                    if (viewingCreatorHandle?.equals(clean, ignoreCase = true) == true) {
                                        viewingCreatorHandle = null
                                    }
                                    scope.launch {
                                        firestoreFeedService.blockUserInCloud(currentUid, clean)
                                    }
                                    Toast.makeText(this@MainActivity, "Blocked $clean", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                            ) {
                                Text("Block", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingBlockHandle = null }) {
                                Text("Cancel", color = TextMuted)
                            }
                        }
                    )
                }
            }
        }
    }
}
