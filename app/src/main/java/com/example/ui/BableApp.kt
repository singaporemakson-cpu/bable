package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.links.BableDeepLinkTarget
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.UserProfile
import com.example.data.network.ProgressiveState
import com.example.ui.components.BableBottomNavigationBar
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableConnectingStatusPill
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.BableNavigationRail
import com.example.ui.components.BableTab
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.icons.BableIconType
import com.example.ui.motion.BableMotion
import com.example.ui.motion.rememberReducedMotion
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.CreatePulseSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EditBeingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostDetailOverlay
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PulseViewerOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableLuminousEdge
import com.example.viewmodel.BableViewModel
import kotlinx.coroutines.delay

private sealed interface BableDestination {
    data class UserProfile(val userId: String) : BableDestination
    data object EditBeing : BableDestination
    data class Chat(val conversationId: String) : BableDestination
    data object Notifications : BableDestination
    data object Settings : BableDestination
    data class PostDetail(val postId: String) : BableDestination
    data class PulseViewer(val pulseId: String) : BableDestination
}

@Composable
fun BableApp(
    viewModel: BableViewModel,
    pendingDeepLink: BableDeepLinkTarget? = null,
    onConsumeDeepLink: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val tokens = BableThemeTokens.colors
    val reducedMotion = rememberReducedMotion()

    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val pulses by viewModel.pulses.collectAsStateWithLifecycle()
    val hasMoreFeed by viewModel.hasMoreFeed.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val connectivityState by viewModel.connectivityState.collectAsStateWithLifecycle()
    val devNetworkProfile by viewModel.devNetworkProfile.collectAsStateWithLifecycle()
    val isMigrationBusy by viewModel.isMigrationBusy.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishing.collectAsStateWithLifecycle()
    val lastMigrationReport by viewModel.lastMigrationReport.collectAsStateWithLifecycle()

    val feedStage by viewModel.feedStage.collectAsStateWithLifecycle()
    val discoverStage by viewModel.discoverStage.collectAsStateWithLifecycle()
    val messagesStage by viewModel.messagesStage.collectAsStateWithLifecycle()
    val notificationsStage by viewModel.notificationsStage.collectAsStateWithLifecycle()
    val profileStages by viewModel.profileStages.collectAsStateWithLifecycle()
    val commentsStages by viewModel.commentsStages.collectAsStateWithLifecycle()
    val chatStages by viewModel.chatStages.collectAsStateWithLifecycle()

    // Hoisted scroll states preserve exact scroll position across tabs AND overlays!
    val homeListState = rememberLazyListState()
    val discoverListState = rememberLazyListState()
    val messagesListState = rememberLazyListState()
    val myBeingListState = rememberLazyListState()

    var selectedTab by remember { mutableStateOf(BableTab.HOME) }
    val overlayStack = remember { mutableStateListOf<BableDestination>() }
    var showCreatePulseSheet by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2400)
            viewModel.clearBanner()
        }
    }

    // Trigger progressive loading cleanly when entering Discover or Messages
    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            BableTab.DISCOVER -> viewModel.loadDiscoverProgressively()
            BableTab.MESSAGES -> viewModel.loadMessagesProgressively()
            else -> Unit
        }
    }

    // Route incoming shareable links (https://bable.app/@username or https://bable.app/p/{postId})
    LaunchedEffect(pendingDeepLink, currentUserId) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        onConsumeDeepLink()
        viewModel.resolveDeepLink(target) { resolvedUserId, resolvedPostId ->
            when {
                resolvedUserId != null -> {
                    if (resolvedUserId == currentUserId) {
                        overlayStack.clear()
                        selectedTab = BableTab.MY_BEING
                    } else {
                        overlayStack.add(BableDestination.UserProfile(resolvedUserId))
                    }
                }
                resolvedPostId != null -> {
                    overlayStack.add(BableDestination.PostDetail(resolvedPostId))
                }
            }
        }
    }

    val unreadNotifications = remember(notifications) { notifications.count { !it.isRead } }
    val unreadMessages = remember(conversations) { conversations.sumOf { it.unreadCount } }

    fun pushOverlay(dest: BableDestination) {
        overlayStack.add(dest)
    }

    fun popOverlay() {
        if (overlayStack.isNotEmpty()) {
            overlayStack.removeAt(overlayStack.lastIndex)
        }
    }

    val activeOverlay = overlayStack.lastOrNull()
    val hasOverlay = activeOverlay != null

    // Deferred iOS-style background depth shift (read strictly inside graphicsLayer & drawBehind -> ZERO root recompositions!)
    val baseScaleState = animateFloatAsState(
        targetValue = if (hasOverlay && !reducedMotion) 0.968f else 1f,
        animationSpec = BableMotion.iosScaleSpring,
        label = "base_depth_scale",
    )
    val baseDimAlphaState = animateFloatAsState(
        targetValue = if (hasOverlay) 0.22f else 0f,
        animationSpec = tween(180),
        label = "base_dim_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background),
    ) {
        // Layer 1: Always-mounted 5-tab shell (preserves feed scroll position & tab state!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = baseScaleState.value
                    scaleX = s
                    scaleY = s
                },
        ) {
            val isExpanded = maxWidth >= 840.dp

            val tabContent: @Composable (Modifier) -> Unit = { contentModifier ->
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        fadeIn(tween(if (reducedMotion) 70 else 115)) togetherWith
                            fadeOut(tween(if (reducedMotion) 60 else 95))
                    },
                    modifier = contentModifier,
                    label = "tab_switch",
                ) { tab ->
                    when (tab) {
                        BableTab.HOME -> HomeScreen(
                            currentUserId = currentUserId,
                            users = users,
                            posts = posts,
                            pulses = pulses,
                            feedStage = feedStage,
                            commentsStages = commentsStages,
                            connectivityState = connectivityState,
                            unreadNotificationsCount = unreadNotifications,
                            isRefreshing = isRefreshing,
                            isLoadingMore = isLoadingMore,
                            hasMoreFeed = hasMoreFeed,
                            hapticsEnabled = appPreferences.hapticsEnabled,
                            listState = homeListState,
                            onRefresh = viewModel::refreshFeed,
                            onRetryFeed = { viewModel.loadFeedProgressively(forceRefresh = true) },
                            onLoadMore = viewModel::loadMorePosts,
                            onOpenSearch = { selectedTab = BableTab.DISCOVER },
                            onOpenNotifications = { pushOverlay(BableDestination.Notifications) },
                            onOpenPulse = { pulseId -> pushOverlay(BableDestination.PulseViewer(pulseId)) },
                            onCreatePulse = { showCreatePulseSheet = true },
                            onOpenProfile = { uid ->
                                if (uid == currentUserId) selectedTab = BableTab.MY_BEING
                                else pushOverlay(BableDestination.UserProfile(uid))
                            },
                            onOpenPost = { post -> pushOverlay(BableDestination.PostDetail(post.id)) },
                            onToggleLike = viewModel::toggleLike,
                            onDoubleTapLike = viewModel::doubleTapLike,
                            onToggleSave = viewModel::toggleSave,
                            onLoadComments = viewModel::loadCommentsProgressively,
                            onAddComment = viewModel::addComment,
                            onToggleCommentLike = viewModel::toggleCommentLike,
                            onShareToBeing = viewModel::sharePostToBeing,
                            onHidePost = viewModel::hidePost,
                            onDeletePost = viewModel::deleteOwnPost,
                            onReportPost = { postId -> viewModel.reportPost(postId) },
                        )

                        BableTab.DISCOVER -> DiscoverScreen(
                            currentUserId = currentUserId,
                            users = users,
                            posts = posts,
                            discoverStage = discoverStage,
                            connectivityState = connectivityState,
                            devProfile = devNetworkProfile,
                            listState = discoverListState,
                            onRetry = { viewModel.loadDiscoverProgressively(forceRefresh = true) },
                            onOpenProfile = { uid ->
                                if (uid == currentUserId) selectedTab = BableTab.MY_BEING
                                else pushOverlay(BableDestination.UserProfile(uid))
                            },
                            onToggleFollow = viewModel::toggleFollow,
                            onOpenPost = { post -> pushOverlay(BableDestination.PostDetail(post.id)) },
                        )

                        BableTab.CREATE -> CreatePostScreen(
                            drafts = drafts,
                            isPublishing = isPublishing,
                            onSaveDraft = viewModel::saveDraft,
                            onDeleteDraft = viewModel::deleteDraft,
                            onPublish = { type, media, caption, title, vibe, privacy, cat, filter, onSuccess ->
                                viewModel.publishPost(
                                    type = type,
                                    mediaItems = media,
                                    caption = caption,
                                    textCardTitle = title,
                                    locationOrVibe = vibe,
                                    privacy = privacy,
                                    category = cat,
                                    filterTag = filter,
                                    onPublished = {
                                        onSuccess()
                                        selectedTab = BableTab.HOME
                                    },
                                )
                            },
                        )

                        BableTab.MESSAGES -> MessagesScreen(
                            currentUserId = currentUserId,
                            users = users,
                            conversations = conversations,
                            messagesStage = messagesStage,
                            connectivityState = connectivityState,
                            listState = messagesListState,
                            onRetry = { viewModel.loadMessagesProgressively(forceRefresh = true) },
                            onOpenConversation = { convId ->
                                viewModel.markConversationRead(convId)
                                pushOverlay(BableDestination.Chat(convId))
                            },
                            onStartConversationWithUser = { uid ->
                                viewModel.openOrCreateConversation(uid) { convId ->
                                    pushOverlay(BableDestination.Chat(convId))
                                }
                            },
                        )

                        BableTab.MY_BEING -> {
                            val me = users[currentUserId]
                            if (me != null) {
                                val mySlides = remember(pulses, me.id) {
                                    pulses.filter { it.userId == me.id }.flatMap { it.slides }
                                }
                                val myPosts = remember(posts, me.id) { posts.filter { it.authorId == me.id } }
                                val myTagged = remember(posts, me.id) { posts.filter { me.id in it.taggedUserIds } }
                                val mySaved = remember(posts) { posts.filter { it.isSaved } }
                                ProfileScreen(
                                    user = me,
                                    isCurrentUser = true,
                                    userPosts = myPosts,
                                    taggedPosts = myTagged,
                                    savedPosts = mySaved,
                                    availableHighlightSlides = mySlides,
                                    hapticsEnabled = appPreferences.hapticsEnabled,
                                    listState = myBeingListState,
                                    onOpenSettings = { pushOverlay(BableDestination.Settings) },
                                    onOpenEditBeing = { pushOverlay(BableDestination.EditBeing) },
                                    onToggleFollow = {},
                                    onMessageUser = {},
                                    onOpenProfile = { uid ->
                                        if (uid != currentUserId) pushOverlay(BableDestination.UserProfile(uid))
                                    },
                                    onOpenPost = { post -> pushOverlay(BableDestination.PostDetail(post.id)) },
                                    onUpdateBeing = viewModel::updateDigitalBeing,
                                    onSaveHighlight = viewModel::saveHighlight,
                                    onDeleteHighlight = viewModel::deleteHighlight,
                                    onReorderHighlights = viewModel::reorderHighlights,
                                )
                            }
                        }
                    }
                }
            }

            if (isExpanded) {
                Row(modifier = Modifier.fillMaxSize()) {
                    BableNavigationRail(
                        selectedTab = selectedTab,
                        unreadMessagesCount = unreadMessages,
                        onSelectTab = { selectedTab = it },
                    )
                    tabContent(Modifier.weight(1f).fillMaxSize())
                }
            } else {
                Scaffold(
                    containerColor = tokens.background,
                    bottomBar = {
                        BableBottomNavigationBar(
                            selectedTab = selectedTab,
                            unreadMessagesCount = unreadMessages,
                            onSelectTab = { selectedTab = it },
                        )
                    },
                ) { innerPadding ->
                    tabContent(Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding()))
                }
            }
        }

        // Subtle GPU scrim behind active overlay (deferred drawBehind read -> zero root recomposition)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = baseDimAlphaState.value
                    if (alpha > 0.005f) {
                        drawRect(Color.Black.copy(alpha = alpha))
                    }
                },
        )

        // Layer 2: Animated Overlays (Slide Push, Modal Expand, or Pulse Zoom) with auto request cancellation
        AnimatedContent(
            targetState = activeOverlay,
            transitionSpec = {
                when {
                    targetState is BableDestination.PulseViewer ->
                        BableMotion.pulseEnter(reducedMotion) togetherWith fadeOut(tween(120))
                    initialState is BableDestination.PulseViewer && targetState == null ->
                        fadeIn(tween(120)) togetherWith BableMotion.pulseExit(reducedMotion)
                    targetState is BableDestination.PostDetail ->
                        BableMotion.modalExpandEnter(reducedMotion) togetherWith fadeOut(tween(120))
                    initialState is BableDestination.PostDetail && targetState == null ->
                        fadeIn(tween(120)) togetherWith BableMotion.modalExpandExit(reducedMotion)
                    targetState != null ->
                        BableMotion.screenPushEnter(reducedMotion) togetherWith fadeOut(tween(140))
                    else ->
                        fadeIn(tween(120)) togetherWith BableMotion.screenPushExit(reducedMotion)
                }
            },
            label = "overlay_stack_transition",
        ) { destination ->
            when (destination) {
                null -> Unit

                is BableDestination.UserProfile -> {
                    val uid = destination.userId
                    LaunchedEffect(uid) { viewModel.loadProfileProgressively(uid) }
                    DisposableEffect(uid) { onDispose { viewModel.cancelRequest("profile_$uid") } }

                    val profileUser = users[uid]
                    if (profileUser != null) {
                        val userSlides = pulses.filter { it.userId == profileUser.id }.flatMap { it.slides }
                        ProfileScreen(
                            user = profileUser,
                            isCurrentUser = profileUser.id == currentUserId,
                            userPosts = posts.filter { it.authorId == profileUser.id },
                            taggedPosts = posts.filter { profileUser.id in it.taggedUserIds },
                            savedPosts = posts.filter { it.isSaved },
                            availableHighlightSlides = userSlides,
                            profileStage = profileStages[uid] ?: ProgressiveState.Loading(),
                            hapticsEnabled = appPreferences.hapticsEnabled,
                            onRetry = { viewModel.loadProfileProgressively(uid, forceRefresh = true) },
                            onBack = { popOverlay() },
                            onOpenSettings = { pushOverlay(BableDestination.Settings) },
                            onOpenEditBeing = { pushOverlay(BableDestination.EditBeing) },
                            onToggleFollow = { viewModel.toggleFollow(profileUser.id) },
                            onMessageUser = {
                                viewModel.openOrCreateConversation(profileUser.id) { convId ->
                                    pushOverlay(BableDestination.Chat(convId))
                                }
                            },
                            onOpenProfile = { nextUid ->
                                if (nextUid != profileUser.id) pushOverlay(BableDestination.UserProfile(nextUid))
                            },
                            onOpenPost = { post -> pushOverlay(BableDestination.PostDetail(post.id)) },
                            onUpdateBeing = viewModel::updateDigitalBeing,
                            onSaveHighlight = viewModel::saveHighlight,
                            onDeleteHighlight = viewModel::deleteHighlight,
                            onReorderHighlights = viewModel::reorderHighlights,
                        )
                    } else {
                        DeepLinkOverlayFallback(
                            label = "Syncing profile…",
                            onBack = { popOverlay() },
                        )
                    }
                }

                BableDestination.EditBeing -> {
                    val me = users[currentUserId]
                    if (me != null) {
                        val mySlides = pulses.filter { it.userId == me.id }.flatMap { it.slides }
                        EditBeingScreen(
                            user = me,
                            otherUsers = users.values.filter { it.id != me.id },
                            availableSlides = mySlides,
                            userPosts = posts.filter { it.authorId == me.id },
                            onBack = { popOverlay() },
                            onSaveFullProfile = viewModel::saveFullProfile,
                            onUpdateBeing = viewModel::updateDigitalBeing,
                            onSaveHighlight = viewModel::saveHighlight,
                            onDeleteHighlight = viewModel::deleteHighlight,
                            onReorderHighlights = viewModel::reorderHighlights,
                        )
                    }
                }

                is BableDestination.Chat -> {
                    val cid = destination.conversationId
                    LaunchedEffect(cid) { viewModel.loadChatProgressively(cid) }
                    DisposableEffect(cid) { onDispose { viewModel.cancelRequest("chat_$cid") } }

                    val conv = conversations.firstOrNull { it.id == cid }
                    val participant = conv?.let { users[it.participantId] }
                    if (conv != null && participant != null) {
                        ChatDetailScreen(
                            currentUserId = currentUserId,
                            conversation = conv,
                            participant = participant,
                            chatStage = chatStages[cid] ?: ProgressiveState.Loading(),
                            onRetry = { viewModel.loadChatProgressively(cid, forceRefresh = true) },
                            onBack = { popOverlay() },
                            onOpenProfile = { uid -> pushOverlay(BableDestination.UserProfile(uid)) },
                            onSendText = { text -> viewModel.sendTextMessage(conv.id, text) },
                            onSendMedia = { uri -> viewModel.sendMediaMessage(conv.id, uri) },
                            onSendVoice = { sec -> viewModel.sendVoiceMessage(conv.id, sec) },
                            onReactMessage = { msgId, emoji -> viewModel.reactToMessage(conv.id, msgId, emoji) },
                            onToggleMute = { viewModel.toggleMuteConversation(conv.id) },
                            onClearChat = { viewModel.clearConversation(conv.id) },
                        )
                    }
                }

                BableDestination.Notifications -> {
                    LaunchedEffect(Unit) { viewModel.loadNotificationsProgressively() }
                    DisposableEffect(Unit) { onDispose { viewModel.cancelRequest("notifications_list") } }

                    NotificationsScreen(
                        notifications = notifications,
                        users = users,
                        notificationsStage = notificationsStage,
                        onRetry = { viewModel.loadNotificationsProgressively(forceRefresh = true) },
                        onBack = { popOverlay() },
                        onMarkAllRead = viewModel::markAllNotificationsRead,
                        onOpenProfile = { uid -> pushOverlay(BableDestination.UserProfile(uid)) },
                        onRespondFollowRequest = viewModel::respondToFollowRequest,
                        onRespondRelationshipRequest = viewModel::respondToRelationshipRequest,
                    )
                }

                BableDestination.Settings -> {
                    SettingsScreen(
                        currentUser = users[currentUserId],
                        preferences = appPreferences,
                        devNetworkProfile = devNetworkProfile,
                        activeBackend = viewModel.activeBackendProvider,
                        isMigrationBusy = isMigrationBusy,
                        lastMigrationReport = lastMigrationReport,
                        onBack = { popOverlay() },
                        onSelectTheme = viewModel::setThemeMode,
                        onSelectGlowIntensity = viewModel::setGlowIntensity,
                        onToggleHaptics = viewModel::setHapticsEnabled,
                        onTogglePushAlerts = viewModel::setPushAlertsEnabled,
                        onSelectDevProfile = viewModel::setDevNetworkProfile,
                        onClearDevCaches = viewModel::clearLoadingCaches,
                        onExportMigrationSnapshot = viewModel::exportMigrationSnapshotJson,
                        onImportMigrationSnapshot = viewModel::importMigrationSnapshotJson,
                        onSignOut = {
                            popOverlay()
                            onSignOut()
                        },
                    )
                }

                is BableDestination.PostDetail -> {
                    val pid = destination.postId
                    LaunchedEffect(pid) { viewModel.loadCommentsProgressively(pid) }
                    DisposableEffect(pid) { onDispose { viewModel.cancelRequest("comments_$pid") } }

                    val post = posts.firstOrNull { it.id == pid }
                    if (post != null) {
                        val author = users[post.authorId] ?: UserProfile(
                            id = post.authorId,
                            displayName = "Bable Being",
                            username = "being",
                            bio = "",
                            being = DigitalBeingConfig(
                                bodyColorHex = 0xFF9C86FAL,
                                auraColorHex = 0xFFD9CFFFL,
                            ),
                            followersCount = 0,
                            followingCount = 0,
                            postsCount = 0,
                        )
                        PostDetailOverlay(
                            post = post,
                            author = author,
                            isOwnPost = post.authorId == currentUserId,
                            commentsStage = commentsStages[pid] ?: ProgressiveState.Loading(),
                            onRetryComments = { viewModel.loadCommentsProgressively(pid, forceRefresh = true) },
                            onBack = { popOverlay() },
                            onOpenProfile = { uid -> pushOverlay(BableDestination.UserProfile(uid)) },
                            onToggleLike = { viewModel.toggleLike(post.id) },
                            onDoubleTapLike = { viewModel.doubleTapLike(post.id) },
                            onToggleSave = { viewModel.toggleSave(post.id) },
                            onAddComment = { text -> viewModel.addComment(post.id, text) },
                            onToggleCommentLike = { cid -> viewModel.toggleCommentLike(post.id, cid) },
                            onHidePost = {
                                viewModel.hidePost(post.id)
                                popOverlay()
                            },
                            onDeletePost = {
                                viewModel.deleteOwnPost(post.id)
                                popOverlay()
                            },
                            onReportPost = {
                                viewModel.reportPost(post.id)
                            },
                        )
                    } else {
                        DeepLinkOverlayFallback(
                            label = "Syncing moment…",
                            onBack = { popOverlay() },
                        )
                    }
                }

                is BableDestination.PulseViewer -> {
                    PulseViewerOverlay(
                        pulses = pulses,
                        initialPulseId = destination.pulseId,
                        users = users,
                        onMarkSeen = viewModel::markPulseSeen,
                        onReply = viewModel::replyToPulse,
                        onClose = { popOverlay() },
                    )
                }
            }
        }

        // Create Pulse Sheet
        if (showCreatePulseSheet) {
            CreatePulseSheet(
                onDismiss = { showCreatePulseSheet = false },
                onPublish = { media, caption, mood ->
                    viewModel.publishPulse(media, caption, mood)
                },
            )
        }

        // Subtle Floating Luminous Toast Banner
        AnimatedVisibility(
            visible = statusBanner != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 24.dp, end = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .bableAmbientAura(
                        active = statusBanner != null,
                        color = tokens.primary,
                        spread = 12.dp,
                        alphaMultiplier = 0.75f,
                    )
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(tokens.surfaceElevated)
                    .bableLuminousEdge(cornerRadius = BableRadii.pill, active = true)
                    .border(1.dp, tokens.primary.copy(alpha = 0.4f), RoundedCornerShape(BableRadii.pill))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = statusBanner.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun DeepLinkOverlayFallback(
    label: String,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val tokens = BableThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 0.85f)
            .statusBarsPadding()
            .padding(16.dp),
    ) {
        BableIconCircleButton(
            icon = BableIconType.BACK,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart),
        )
        BableConnectingStatusPill(
            visible = true,
            label = label,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}
