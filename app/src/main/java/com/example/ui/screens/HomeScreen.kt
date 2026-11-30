package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FeedPost
import com.example.data.model.PulseStory
import com.example.data.model.UserProfile
import com.example.data.network.ConnectivityBannerState
import com.example.data.network.ProgressiveState
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.ConnectivityStatusPill
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.FeedPostItem
import com.example.ui.components.FeedPostSkeleton
import com.example.ui.components.NetworkErrorRetryCard
import com.example.ui.components.PostOptionsBottomSheet
import com.example.ui.components.PulseRingState
import com.example.ui.components.PulsesStripSkeleton
import com.example.ui.components.SharePostBottomSheet
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    currentUserId: String,
    users: Map<String, UserProfile>,
    posts: List<FeedPost>,
    pulses: List<PulseStory>,
    feedStage: ProgressiveState<Unit>,
    commentsStages: Map<String, ProgressiveState<Unit>>,
    connectivityState: ConnectivityBannerState,
    unreadNotificationsCount: Int,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasMoreFeed: Boolean,
    hapticsEnabled: Boolean,
    listState: LazyListState = rememberLazyListState(),
    onRefresh: () -> Unit,
    onRetryFeed: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPulse: (String) -> Unit,
    onCreatePulse: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (FeedPost) -> Unit,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onLoadComments: (String, Boolean) -> Unit,
    onAddComment: (String, String) -> Unit,
    onToggleCommentLike: (String, String) -> Unit,
    onShareToBeing: (participantId: String, post: FeedPost, authorName: String) -> Unit,
    onHidePost: (String) -> Unit,
    onDeletePost: (String) -> Unit = {},
    onReportPost: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val haptics = LocalHapticFeedback.current

    var commentSheetPostId by remember { mutableStateOf<String?>(null) }
    var shareSheetPost by remember { mutableStateOf<FeedPost?>(null) }
    var optionsSheetPost by remember { mutableStateOf<FeedPost?>(null) }

    // Smooth infinite scroll auto-trigger near the end of feed
    val shouldLoadMore by remember(hasMoreFeed, isLoadingMore) {
        derivedStateOf {
            if (!hasMoreFeed || isLoadingMore) return@derivedStateOf false
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 2 && lastVisible >= total - 2
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 0.90f)
            .statusBarsPadding(),
    ) {
        // Minimal Compact Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BableBrandMark()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BableIconCircleButton(
                    icon = BableIconType.SEARCH,
                    contentDescription = "Search Bable",
                    onClick = onOpenSearch,
                    modifier = Modifier.testTag("home_search_button"),
                )
                BableIconCircleButton(
                    icon = BableIconType.NOTIFICATIONS,
                    contentDescription = "Notifications",
                    onClick = onOpenNotifications,
                    badgeCount = unreadNotificationsCount,
                    modifier = Modifier.testTag("home_notifications_button"),
                )
            }
        }

        // Subtle connectivity pill only when offline or slow
        AnimatedVisibility(visible = connectivityState != ConnectivityBannerState.ONLINE) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                ConnectivityStatusPill(state = connectivityState)
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            val showInitialSkeletons = feedStage is ProgressiveState.Loading && feedStage.cached == null

            LazyColumn(
                state = listState,
                flingBehavior = ScrollableDefaults.flingBehavior(),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_feed_list"),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (feedStage is ProgressiveState.Error && feedStage.cached == null) {
                    item(key = "feed_error", contentType = "error") {
                        NetworkErrorRetryCard(
                            message = feedStage.message,
                            onRetry = onRetryFeed,
                        )
                    }
                } else if (showInitialSkeletons) {
                    item(key = "pulses_skeleton", contentType = "pulses_skeleton") {
                        PulsesStripSkeleton(modifier = Modifier.widthIn(max = 640.dp))
                    }
                    items(2, key = { "post_skel_$it" }, contentType = { "post_skeleton" }) {
                        FeedPostSkeleton(modifier = Modifier.widthIn(max = 640.dp))
                    }
                } else {
                    // Pulses (Stories) Horizontal Strip
                    item(key = "pulses_row", contentType = "pulses_row") {
                        PulsesStrip(
                            currentUserId = currentUserId,
                            users = users,
                            pulses = pulses,
                            onOpenPulse = onOpenPulse,
                            onCreatePulse = onCreatePulse,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp),
                        )
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = tokens.borderSubtle,
                            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                        )
                    }

                    // Feed Items — typed by PostType for optimal Compose subcomposition recycling during fast flings
                    items(
                        items = posts,
                        key = { it.id },
                        contentType = { post -> post.type },
                    ) { post ->
                        val author = users[post.authorId] ?: remember(post.authorId) {
                            UserProfile(
                                id = post.authorId,
                                displayName = "Bable Being",
                                username = "being_${post.authorId.take(6).ifBlank { "user" }}",
                                bio = "",
                                being = com.example.data.model.DigitalBeingConfig(
                                    bodyColorHex = 0xFF9C86FAL,
                                    auraColorHex = 0xFFD9CFFFL,
                                ),
                                followersCount = 0,
                                followingCount = 0,
                                postsCount = 0,
                            )
                        }
                        FeedPostItem(
                            post = post,
                            author = author,
                            onAuthorClick = { onOpenProfile(author.id) },
                            onOpenPost = { onOpenPost(post) },
                            onToggleLike = {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleLike(post.id)
                            },
                            onDoubleTapLike = {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDoubleTapLike(post.id)
                            },
                            onOpenComments = {
                                commentSheetPostId = post.id
                                onLoadComments(post.id, false)
                            },
                            onShare = { shareSheetPost = post },
                            onToggleSave = {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSave(post.id)
                            },
                            onMoreOptions = { optionsSheetPost = post },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp),
                        )
                    }

                    // Smooth Infinite Scroll Footer
                    item(key = "feed_pagination", contentType = "pagination") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                isLoadingMore -> FeedPostSkeleton()
                                hasMoreFeed -> Text(
                                    text = "Scroll for earlier moments",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textTertiary,
                                    modifier = Modifier
                                        .testTag("load_more_posts_button")
                                        .clickable(onClick = onLoadMore)
                                        .padding(8.dp),
                                )
                                else -> Text(
                                    text = "You're fully synced",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Comments Modal Bottom Sheet
    val activeCommentPost = commentSheetPostId?.let { id -> posts.firstOrNull { it.id == id } }
    if (activeCommentPost != null) {
        CommentsBottomSheet(
            post = activeCommentPost,
            loadStage = commentsStages[activeCommentPost.id] ?: ProgressiveState.Ready(Unit),
            onRetry = { onLoadComments(activeCommentPost.id, true) },
            onDismiss = { commentSheetPostId = null },
            onAddComment = { text -> onAddComment(activeCommentPost.id, text) },
            onToggleCommentLike = { commentId -> onToggleCommentLike(activeCommentPost.id, commentId) },
            onOpenProfile = { userId ->
                commentSheetPostId = null
                onOpenProfile(userId)
            },
        )
    }

    // Share Modal Bottom Sheet
    val activeSharePost = shareSheetPost
    if (activeSharePost != null) {
        val shareAuthor = users[activeSharePost.authorId]
        val recipients = remember(users, currentUserId) {
            users.values.filter { it.id != currentUserId }
        }
        SharePostBottomSheet(
            post = activeSharePost,
            author = shareAuthor,
            recipients = recipients,
            onDismiss = { shareSheetPost = null },
            onShareToBeing = onShareToBeing,
        )
    }

    // Post More Options Sheet
    val activeOptionsPost = optionsSheetPost
    if (activeOptionsPost != null) {
        PostOptionsBottomSheet(
            post = activeOptionsPost,
            author = users[activeOptionsPost.authorId],
            isOwnPost = activeOptionsPost.authorId == currentUserId,
            onDismiss = { optionsSheetPost = null },
            onOpenProfile = onOpenProfile,
            onShare = { shareSheetPost = activeOptionsPost },
            onToggleSave = { onToggleSave(activeOptionsPost.id) },
            onDeletePost = { onDeletePost(activeOptionsPost.id) },
            onHidePost = { onHidePost(activeOptionsPost.id) },
            onReportPost = { onReportPost(activeOptionsPost.id) },
        )
    }
}

@Composable
private fun PulsesStrip(
    currentUserId: String,
    users: Map<String, UserProfile>,
    pulses: List<PulseStory>,
    onOpenPulse: (String) -> Unit,
    onCreatePulse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val myProfile = users[currentUserId]
    val myPulse = remember(pulses, currentUserId) { pulses.firstOrNull { it.userId == currentUserId } }
    val otherPulses = remember(pulses, currentUserId) { pulses.filter { it.userId != currentUserId } }

    LazyRow(
        modifier = modifier,
        flingBehavior = ScrollableDefaults.flingBehavior(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (myProfile != null) {
            item(key = "my_pulse") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(72.dp)
                        .testTag("your_pulse_item"),
                ) {
                    DigitalBeingAvatar(
                        being = myProfile.being,
                        size = 58.dp,
                        ringState = if (myPulse != null && !myPulse.isSeen) PulseRingState.UNSEEN else PulseRingState.SEEN,
                        showAddBadge = true,
                        animateFloat = false,
                        contentDescription = "Your Pulse",
                        onClick = {
                            if (myPulse != null) onOpenPulse(myPulse.id) else onCreatePulse()
                        },
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Your Pulse",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "+ Add",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                        modifier = Modifier
                            .testTag("add_pulse_button")
                            .clickable(onClick = onCreatePulse)
                            .padding(top = 1.dp),
                    )
                }
            }
        }

        items(otherPulses, key = { it.id }) { pulse ->
            val user = users[pulse.userId] ?: return@items
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(70.dp)
                    .testTag("pulse_${pulse.id}"),
            ) {
                DigitalBeingAvatar(
                    being = user.being,
                    size = 58.dp,
                    ringState = if (pulse.isSeen) PulseRingState.SEEN else PulseRingState.UNSEEN,
                    showOnlineDot = user.isOnline,
                    contentDescription = "${user.displayName} Pulse",
                    onClick = { onOpenPulse(pulse.id) },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = user.displayName.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pulse.isSeen) tokens.textSecondary else tokens.textPrimary,
                    fontWeight = if (pulse.isSeen) FontWeight.Normal else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
