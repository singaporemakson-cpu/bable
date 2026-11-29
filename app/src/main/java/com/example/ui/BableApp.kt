package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BableBottomNavigationBar
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableNavigationRail
import com.example.ui.components.BableTab
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.CreatePulseSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostDetailOverlay
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PulseViewerOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.viewmodel.BableViewModel
import kotlinx.coroutines.delay

private sealed interface BableDestination {
    data class UserProfile(val userId: String) : BableDestination
    data class Chat(val conversationId: String) : BableDestination
    data object Notifications : BableDestination
    data object Settings : BableDestination
    data class PostDetail(val postId: String) : BableDestination
    data class PulseViewer(val pulseId: String) : BableDestination
}

@Composable
fun BableApp(viewModel: BableViewModel) {
    val tokens = BableThemeTokens.colors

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

    var selectedTab by remember { mutableStateOf(BableTab.HOME) }
    val overlayStack = remember { mutableStateListOf<BableDestination>() }
    var showCreatePulseSheet by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(650)
        showSplash = false
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2400)
            viewModel.clearBanner()
        }
    }

    val unreadNotifications = notifications.count { !it.isRead }
    val unreadMessages = conversations.sumOf { it.unreadCount }

    fun pushOverlay(dest: BableDestination) {
        overlayStack.add(dest)
    }

    fun popOverlay() {
        if (overlayStack.isNotEmpty()) {
            overlayStack.removeAt(overlayStack.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp
            val activeOverlay = overlayStack.lastOrNull()

            if (activeOverlay != null) {
                when (activeOverlay) {
                    is BableDestination.UserProfile -> {
                        val profileUser = users[activeOverlay.userId]
                        if (profileUser != null) {
                            ProfileScreen(
                                user = profileUser,
                                isCurrentUser = profileUser.id == currentUserId,
                                allUsers = users,
                                userPosts = posts.filter { it.authorId == profileUser.id },
                                savedPosts = posts.filter { it.isSaved },
                                hapticsEnabled = appPreferences.hapticsEnabled,
                                onBack = { popOverlay() },
                                onOpenSettings = { pushOverlay(BableDestination.Settings) },
                                onToggleFollow = { viewModel.toggleFollow(profileUser.id) },
                                onMessageUser = {
                                    viewModel.openOrCreateConversation(profileUser.id) { convId ->
                                        pushOverlay(BableDestination.Chat(convId))
                                    }
                                },
                                onOpenProfile = { uid ->
                                    if (uid != profileUser.id) pushOverlay(BableDestination.UserProfile(uid))
                                },
                                onOpenPost = { post -> pushOverlay(BableDestination.PostDetail(post.id)) },
                                onUpdateProfile = viewModel::updateProfile,
                                onUpdateBeing = viewModel::updateDigitalBeing,
                                onUpdateRelationship = viewModel::updateRelationship,
                                onRequestMutualLink = viewModel::requestMutualRelationshipLink,
                            )
                        } else {
                            popOverlay()
                        }
                    }

                    is BableDestination.Chat -> {
                        val conv = conversations.firstOrNull { it.id == activeOverlay.conversationId }
                        val participant = conv?.let { users[it.participantId] }
                        if (conv != null && participant != null) {
                            ChatDetailScreen(
                                currentUserId = currentUserId,
                                conversation = conv,
                                participant = participant,
                                onBack = { popOverlay() },
                                onOpenProfile = { uid -> pushOverlay(BableDestination.UserProfile(uid)) },
                                onSendText = { text -> viewModel.sendTextMessage(conv.id, text) },
                                onSendMedia = { uri -> viewModel.sendMediaMessage(conv.id, uri) },
                                onSendVoice = { sec -> viewModel.sendVoiceMessage(conv.id, sec) },
                                onReactMessage = { msgId, emoji -> viewModel.reactToMessage(conv.id, msgId, emoji) },
                                onToggleMute = { viewModel.toggleMuteConversation(conv.id) },
                                onClearChat = { viewModel.clearConversation(conv.id) },
                            )
                        } else {
                            popOverlay()
                        }
                    }

                    BableDestination.Notifications -> {
                        NotificationsScreen(
                            notifications = notifications,
                            users = users,
                            onBack = { popOverlay() },
                            onMarkAllRead = viewModel::markAllNotificationsRead,
                            onOpenProfile = { uid -> pushOverlay(BableDestination.UserProfile(uid)) },
                            onRespondFollowRequest = viewModel::respondToFollowRequest,
                            onRespondRelationshipRequest = viewModel::respondToRelationshipRequest,
                        )
                    }

                    BableDestination.Settings -> {
                        SettingsScreen(
                            preferences = appPreferences,
                            onBack = { popOverlay() },
                            onSelectTheme = viewModel::setThemeMode,
                            onToggleHaptics = viewModel::setHapticsEnabled,
                            onTogglePushAlerts = viewModel::setPushAlertsEnabled,
                        )
                    }

                    is BableDestination.PostDetail -> {
                        val post = posts.firstOrNull { it.id == activeOverlay.postId }
                        val author = post?.let { users[it.authorId] }
                        if (post != null && author != null) {
                            PostDetailOverlay(
                                post = post,
                                author = author,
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
                            )
                        } else {
                            popOverlay()
                        }
                    }

                    is BableDestination.PulseViewer -> {
                        PulseViewerOverlay(
                            pulses = pulses,
                            initialPulseId = activeOverlay.pulseId,
                            users = users,
                            onMarkSeen = viewModel::markPulseSeen,
                            onReply = viewModel::replyToPulse,
                            onClose = { popOverlay() },
                        )
                    }
                }
            } else {
                // Main 5-destination shell (NavigationRail on Expanded, BottomBar on Compact/Medium)
                val tabContent: @Composable (Modifier) -> Unit = { contentModifier ->
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        modifier = contentModifier,
                        label = "tab_switch",
                    ) { tab ->
                        when (tab) {
                            BableTab.HOME -> HomeScreen(
                                currentUserId = currentUserId,
                                users = users,
                                posts = posts,
                                pulses = pulses,
                                unreadNotificationsCount = unreadNotifications,
                                isRefreshing = isRefreshing,
                                isLoadingMore = isLoadingMore,
                                hasMoreFeed = hasMoreFeed,
                                hapticsEnabled = appPreferences.hapticsEnabled,
                                onRefresh = viewModel::refreshFeed,
                                onLoadMore = viewModel::loadMorePosts,
                                onOpenSearch = { selectedTab = BableTab.DISCOVER },
                                onOpenNotifications = { pushOverlay(BableDestination.Notifications) },
                                onOpenPulse = { pulseId -> pushOverlay(BableDestination.PulseViewer(pulseId)) },
                                onCreatePulse = { showCreatePulseSheet = true },
                                onOpenProfile = { uid ->
                                    if (uid == currentUserId) selectedTab = BableTab.MY_BEING
                                    else pushOverlay(BableDestination.UserProfile(uid))
                                },
                                onToggleLike = viewModel::toggleLike,
                                onDoubleTapLike = viewModel::doubleTapLike,
                                onToggleSave = viewModel::toggleSave,
                                onAddComment = viewModel::addComment,
                                onToggleCommentLike = viewModel::toggleCommentLike,
                                onHidePost = viewModel::hidePost,
                            )

                            BableTab.DISCOVER -> DiscoverScreen(
                                currentUserId = currentUserId,
                                users = users,
                                posts = posts,
                                onOpenProfile = { uid ->
                                    if (uid == currentUserId) selectedTab = BableTab.MY_BEING
                                    else pushOverlay(BableDestination.UserProfile(uid))
                                },
                                onToggleFollow = viewModel::toggleFollow,
                                onOpenPost = { post -> pushOverlay(BableDestination.PostDetail(post.id)) },
                            )

                            BableTab.CREATE -> CreatePostScreen(
                                drafts = drafts,
                                onSaveDraft = viewModel::saveDraft,
                                onDeleteDraft = viewModel::deleteDraft,
                                onPublish = { type, media, caption, title, vibe, privacy, cat, filter ->
                                    viewModel.publishPost(
                                        type = type,
                                        mediaItems = media,
                                        caption = caption,
                                        textCardTitle = title,
                                        locationOrVibe = vibe,
                                        privacy = privacy,
                                        category = cat,
                                        filterTag = filter,
                                        onPublished = { selectedTab = BableTab.HOME },
                                    )
                                },
                            )

                            BableTab.MESSAGES -> MessagesScreen(
                                currentUserId = currentUserId,
                                users = users,
                                conversations = conversations,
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
                                    ProfileScreen(
                                        user = me,
                                        isCurrentUser = true,
                                        allUsers = users,
                                        userPosts = posts.filter { it.authorId == me.id },
                                        savedPosts = posts.filter { it.isSaved },
                                        hapticsEnabled = appPreferences.hapticsEnabled,
                                        onOpenSettings = { pushOverlay(BableDestination.Settings) },
                                        onToggleFollow = {},
                                        onMessageUser = {},
                                        onOpenProfile = { uid ->
                                            if (uid != currentUserId) pushOverlay(BableDestination.UserProfile(uid))
                                        },
                                        onOpenPost = { post -> pushOverlay(BableDestination.PostDetail(post.id)) },
                                        onUpdateProfile = viewModel::updateProfile,
                                        onUpdateBeing = viewModel::updateDigitalBeing,
                                        onUpdateRelationship = viewModel::updateRelationship,
                                        onRequestMutualLink = viewModel::requestMutualRelationshipLink,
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

        // Subtle Floating Toast Banner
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
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(tokens.surfaceElevated)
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

        // Native-Feel Animated Launch Splash Overlay
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(tween(320)),
        ) {
            val myBeing = users[currentUserId]?.being
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.background),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (myBeing != null) {
                        DigitalBeingAvatar(being = myBeing, size = 96.dp, animateFloat = true)
                        Spacer(Modifier.height(16.dp))
                    }
                    BableBrandMark(showTagline = true)
                }
            }
        }
    }
}
