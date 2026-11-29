package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.model.FeedPost
import com.example.data.model.PostType
import com.example.data.model.PulseStory
import com.example.data.model.UserProfile
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.BableMediaView
import com.example.ui.components.BablePillButton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.PulseRingState
import com.example.ui.components.VerifiedBeingDot
import com.example.ui.components.formatCompactCount
import com.example.ui.components.shareTextViaAndroid
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    currentUserId: String,
    users: Map<String, UserProfile>,
    posts: List<FeedPost>,
    pulses: List<PulseStory>,
    unreadNotificationsCount: Int,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasMoreFeed: Boolean,
    hapticsEnabled: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPulse: (String) -> Unit,
    onCreatePulse: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onToggleCommentLike: (String, String) -> Unit,
    onHidePost: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var commentSheetPostId by remember { mutableStateOf<String?>(null) }
    var optionsSheetPost by remember { mutableStateOf<FeedPost?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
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

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_feed_list"),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Pulses (Stories) Horizontal Strip
                item(key = "pulses_row") {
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

                // Feed Items
                items(posts, key = { it.id }) { post ->
                    val author = users[post.authorId]
                    if (author != null) {
                        FeedPostItem(
                            post = post,
                            author = author,
                            onAuthorClick = { onOpenProfile(author.id) },
                            onToggleLike = {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleLike(post.id)
                            },
                            onDoubleTapLike = {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDoubleTapLike(post.id)
                            },
                            onOpenComments = { commentSheetPostId = post.id },
                            onShare = {
                                shareTextViaAndroid(
                                    context = context,
                                    title = "Share from Bable",
                                    text = "${author.displayName} (@${author.username}) on Bable: \"${post.caption}\"",
                                )
                            },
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
                }

                // Feed Pagination Footer
                item(key = "feed_pagination") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            isLoadingMore -> CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = tokens.primary,
                                strokeWidth = 2.4.dp,
                            )
                            hasMoreFeed -> BablePillButton(
                                text = "Load earlier moments",
                                filled = false,
                                onClick = onLoadMore,
                                modifier = Modifier.testTag("load_more_posts_button"),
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

    // Comments Modal Bottom Sheet
    val activeCommentPost = commentSheetPostId?.let { id -> posts.firstOrNull { it.id == id } }
    if (activeCommentPost != null) {
        CommentsBottomSheet(
            post = activeCommentPost,
            onDismiss = { commentSheetPostId = null },
            onAddComment = { text -> onAddComment(activeCommentPost.id, text) },
            onToggleCommentLike = { commentId -> onToggleCommentLike(activeCommentPost.id, commentId) },
            onOpenProfile = { userId ->
                commentSheetPostId = null
                onOpenProfile(userId)
            },
        )
    }

    // Post More Options Sheet
    val activeOptionsPost = optionsSheetPost
    if (activeOptionsPost != null) {
        val author = users[activeOptionsPost.authorId]
        ModalBottomSheet(
            onDismissRequest = { optionsSheetPost = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Post options",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                SheetActionRow(
                    icon = BableIconType.MY_BEING,
                    label = "View ${author?.displayName ?: "Being"}'s profile",
                    onClick = {
                        optionsSheetPost = null
                        if (author != null) onOpenProfile(author.id)
                    },
                )
                SheetActionRow(
                    icon = BableIconType.SHARE,
                    label = "Share via Android",
                    onClick = {
                        optionsSheetPost = null
                        shareTextViaAndroid(
                            context,
                            "Share Bable Post",
                            "${author?.displayName ?: "Bable"}: ${activeOptionsPost.caption}",
                        )
                    },
                )
                SheetActionRow(
                    icon = BableIconType.SAVE,
                    label = if (activeOptionsPost.isSaved) "Remove from Saved" else "Save to Collection",
                    onClick = {
                        onToggleSave(activeOptionsPost.id)
                        optionsSheetPost = null
                    },
                )
                SheetActionRow(
                    icon = BableIconType.CLOSE,
                    label = "Hide moment from feed",
                    tint = tokens.accentRose,
                    onClick = {
                        onHidePost(activeOptionsPost.id)
                        optionsSheetPost = null
                    },
                )
            }
        }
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
    val myPulse = pulses.firstOrNull { it.userId == currentUserId }
    val otherPulses = pulses.filter { it.userId != currentUserId }

    LazyRow(
        modifier = modifier,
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
                        animateFloat = true,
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

@Composable
fun FeedPostItem(
    post: FeedPost,
    author: UserProfile,
    onAuthorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onToggleSave: () -> Unit,
    onMoreOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    var showHeartBurst by remember { mutableStateOf(false) }
    var captionExpanded by remember { mutableStateOf(false) }
    var isVideoPlaying by remember(post.id) { mutableStateOf(false) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(680)
            showHeartBurst = false
        }
    }

    val heartScale by animateFloatAsState(
        targetValue = if (showHeartBurst) 1.15f else 0.4f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "double_tap_heart",
    )

    Column(
        modifier = modifier
            .padding(vertical = 12.dp)
            .testTag("feed_post_${post.id}"),
    ) {
        // Post Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onAuthorClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DigitalBeingAvatar(
                    being = author.being,
                    size = 40.dp,
                    showOnlineDot = author.isOnline,
                    contentDescription = author.displayName,
                )
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = author.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textPrimary,
                        )
                        if (author.isVerifiedBeing) {
                            VerifiedBeingDot()
                        }
                        Text(
                            text = "· ${post.timestampLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textTertiary,
                        )
                    }
                    if (!post.locationOrVibe.isNullOrBlank()) {
                        Text(
                            text = post.locationOrVibe,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMoreOptions),
                contentAlignment = Alignment.Center,
            ) {
                BableDimensionalIcon(
                    type = BableIconType.MORE_OPTIONS,
                    size = 20.dp,
                    contentDescription = "More options",
                )
            }
        }

        // Media Presentation
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(BableRadii.lg))
                .pointerInput(post.id) {
                    detectTapGestures(
                        onDoubleTap = {
                            showHeartBurst = true
                            onDoubleTapLike()
                        },
                        onTap = {
                            if (post.type == PostType.VIDEO) {
                                isVideoPlaying = !isVideoPlaying
                            }
                        },
                    )
                },
        ) {
            when (post.type) {
                PostType.CAROUSEL -> {
                    val pagerState = rememberPagerState(pageCount = { post.mediaItems.size.coerceAtLeast(1) })
                    Box {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f),
                        ) { page ->
                            BableMediaView(
                                media = post.mediaItems[page],
                                contentDescription = "Carousel image ${page + 1}",
                                filterTag = post.filterTag,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // Refined slide counter badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(Color(0x99161422))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1}/${post.mediaItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                        // Pill dot indicators
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(Color(0x66161422))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            repeat(post.mediaItems.size) { index ->
                                val active = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .height(5.dp)
                                        .width(if (active) 16.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else Color.White.copy(alpha = 0.45f)),
                                )
                            }
                        }
                    }
                }
                PostType.VIDEO -> {
                    val media = post.mediaItems.firstOrNull()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f),
                    ) {
                        if (media != null) {
                            BableMediaView(
                                media = media,
                                contentDescription = "Video moment",
                                filterTag = post.filterTag,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // Ambient video scrubber overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Transparent, Color(0x8814121F)),
                                    ),
                                ),
                        )
                        // Center play/pause dimensional orb
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xAA1B1829))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                .clickable { isVideoPlaying = !isVideoPlaying },
                            contentAlignment = Alignment.Center,
                        ) {
                            BableDimensionalIcon(
                                type = if (isVideoPlaying) BableIconType.PAUSE else BableIconType.PLAY,
                                size = 24.dp,
                                selected = true,
                                accentColor = Color.White,
                                contentDescription = if (isVideoPlaying) "Pause video" else "Play video",
                            )
                        }
                        // Duration & animated progress bar
                        val infinite = rememberInfiniteTransition(label = "vid_prog")
                        val animProgress by infinite.animateFloat(
                            initialValue = 0.12f,
                            targetValue = 0.94f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 8000, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart,
                            ),
                            label = "vid_bar",
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.3f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(if (isVideoPlaying) animProgress else 0.18f)
                                        .height(3.5.dp)
                                        .clip(CircleShape)
                                        .background(tokens.primary),
                                )
                            }
                            Text(
                                text = if (isVideoPlaying) "Playing" else (post.videoDurationLabel ?: "0:30"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
                PostType.TEXT -> {
                    val media = post.mediaItems.firstOrNull()
                    if (media != null) {
                        BableMediaView(
                            media = media,
                            textTitle = post.textCardTitle,
                            contentDescription = post.caption,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                        )
                    }
                }
                PostType.PHOTO -> {
                    val media = post.mediaItems.firstOrNull()
                    if (media != null) {
                        BableMediaView(
                            media = media,
                            contentDescription = post.caption,
                            filterTag = post.filterTag,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f),
                        )
                    }
                }
            }

            // Double-Tap Dimensional Heart Burst
            androidx.compose.animation.AnimatedVisibility(
                visible = showHeartBurst,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(240)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                BableDimensionalIcon(
                    type = BableIconType.LIKE,
                    size = 84.dp,
                    selected = true,
                    accentColor = tokens.accentRose,
                    modifier = Modifier.graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    },
                )
            }
        }

        // Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ActionMetricButton(
                    icon = BableIconType.LIKE,
                    count = post.likesCount,
                    selected = post.isLiked,
                    accentColor = tokens.accentRose,
                    contentDescription = "Like post",
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("like_button_${post.id}"),
                )
                ActionMetricButton(
                    icon = BableIconType.COMMENT,
                    count = post.comments.size,
                    selected = false,
                    accentColor = tokens.primary,
                    contentDescription = "Comments",
                    onClick = onOpenComments,
                    modifier = Modifier.testTag("comment_button_${post.id}"),
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onShare),
                    contentAlignment = Alignment.Center,
                ) {
                    BableDimensionalIcon(
                        type = BableIconType.SHARE,
                        size = 21.dp,
                        contentDescription = "Share post",
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .testTag("save_button_${post.id}")
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSave),
                contentAlignment = Alignment.Center,
            ) {
                BableDimensionalIcon(
                    type = BableIconType.SAVE,
                    size = 22.dp,
                    selected = post.isSaved,
                    accentColor = tokens.primary,
                    contentDescription = "Save post",
                )
            }
        }

        // Caption (Expandable)
        if (post.caption.isNotBlank()) {
            val isLong = post.caption.length > 108
            val shownCaption = if (captionExpanded || !isLong) post.caption else post.caption.take(104) + "…"
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)) {
                        append(author.username)
                        append("  ")
                    }
                    withStyle(SpanStyle(color = tokens.textPrimary)) {
                        append(shownCaption)
                    }
                    if (isLong && !captionExpanded) {
                        withStyle(SpanStyle(color = tokens.textSecondary, fontWeight = FontWeight.Medium)) {
                            append(" more")
                        }
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { if (isLong) captionExpanded = !captionExpanded }
                    .padding(horizontal = 18.dp, vertical = 2.dp),
            )
        }

        // Comment Preview
        if (post.comments.isNotEmpty()) {
            val preview = post.comments.first()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenComments)
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (post.comments.size > 1) {
                    Text(
                        text = "View all ${post.comments.size} comments",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                    )
                }
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)) {
                            append(preview.authorUsername)
                            append(" ")
                        }
                        withStyle(SpanStyle(color = tokens.textSecondary)) {
                            append(preview.text)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ActionMetricButton(
    icon: BableIconType,
    count: Int,
    selected: Boolean,
    accentColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(BableRadii.pill))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BableDimensionalIcon(
            type = icon,
            size = 22.dp,
            selected = selected,
            accentColor = accentColor,
            contentDescription = contentDescription,
        )
        if (count > 0) {
            Text(
                text = formatCompactCount(count),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accentColor else tokens.textSecondary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    post: FeedPost,
    onDismiss: () -> Unit,
    onAddComment: (String) -> Unit,
    onToggleCommentLike: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    var draftComment by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = "Comments (${post.comments.size})",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            if (post.comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Start the conversation with a kind note.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(post.comments, key = { it.id }) { comment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            DigitalBeingAvatar(
                                being = comment.authorBeing,
                                size = 34.dp,
                                onClick = { onOpenProfile(comment.authorId) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = comment.authorUsername,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.textPrimary,
                                    )
                                    Text(
                                        text = comment.timestampLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textTertiary,
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary,
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { onToggleCommentLike(comment.id) }
                                    .padding(4.dp),
                            ) {
                                BableDimensionalIcon(
                                    type = BableIconType.LIKE,
                                    size = 16.dp,
                                    selected = comment.isLiked,
                                    accentColor = tokens.accentRose,
                                    contentDescription = "Like comment",
                                )
                                if (comment.likesCount > 0) {
                                    Text(
                                        text = comment.likesCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textTertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(tokens.surfaceElevated)
                    .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.pill))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = draftComment,
                    onValueChange = { draftComment = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                    cursorBrush = SolidColor(tokens.primary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input_field"),
                    decorationBox = { inner ->
                        if (draftComment.isEmpty()) {
                            Text(
                                text = "Add a thoughtful comment…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textTertiary,
                            )
                        }
                        inner()
                    },
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("send_comment_button")
                        .clip(CircleShape)
                        .background(if (draftComment.isNotBlank()) tokens.primary else tokens.surfaceSubtle)
                        .clickable(enabled = draftComment.isNotBlank()) {
                            onAddComment(draftComment)
                            draftComment = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BableDimensionalIcon(
                        type = BableIconType.SEND,
                        size = 16.dp,
                        selected = true,
                        accentColor = if (draftComment.isNotBlank()) tokens.onPrimary else tokens.textTertiary,
                        contentDescription = "Post comment",
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: BableIconType,
    label: String,
    onClick: () -> Unit,
    tint: Color? = null,
) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BableRadii.md))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BableDimensionalIcon(
            type = icon,
            size = 20.dp,
            selected = tint != null,
            accentColor = tint ?: tokens.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint ?: tokens.textPrimary,
        )
    }
}
