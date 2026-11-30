package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.links.BableDeepLinks
import com.example.data.model.FeedPost
import com.example.data.model.PostType
import com.example.data.model.UserProfile
import com.example.data.network.ProgressiveState
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousTopHairline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shared post share copy builder so Home feed and Post Detail always produce identical, canonical Bable links.
 */
fun buildPostShareBody(post: FeedPost, author: UserProfile?): String {
    val postLink = BableDeepLinks.postUrl(post.id)
    val captionSnippet = post.caption.take(120)
    return if (captionSnippet.isNotBlank()) {
        "${author?.displayName ?: "Bable"} (@${author?.username ?: "bable"}): \"$captionSnippet\"\n$postLink"
    } else {
        "View this moment on Bable: $postLink"
    }
}

/**
 * High-performance, 120Hz-ready feed post card shared across HomeScreen and PostDetailOverlay.
 * - Zero idle animations or touch-down pointerInput interceptors on headers/buttons -> finger-matched scroll physics.
 * - Stable Instagram-style action icon bar (liking never shifts Comment, Share, or Save horizontally).
 * - Double-tap heart burst only allocated while visible.
 */
@Composable
fun FeedPostItem(
    post: FeedPost,
    author: UserProfile,
    onAuthorClick: () -> Unit,
    onOpenPost: (() -> Unit)? = null,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onToggleSave: () -> Unit,
    onMoreOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    var showHeartBurst by remember(post.id) { mutableStateOf(false) }
    var captionExpanded by remember(post.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .padding(vertical = 12.dp)
            .testTag("feed_post_${post.id}"),
    ) {
        // Post Header (lightweight native clickable -> zero scroll gesture contention)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(BableRadii.md))
                    .clickable(onClick = onAuthorClick)
                    .padding(vertical = 2.dp),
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                    .size(48.dp)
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

        // Media Presentation (Double-tap like, single-tap opens Post Detail for non-video)
        val mediaContainerModifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(BableRadii.lg))
            .then(
                if (post.type != PostType.VIDEO) {
                    Modifier.pointerInput(post.id) {
                        detectTapGestures(
                            onDoubleTap = {
                                showHeartBurst = true
                                onDoubleTapLike()
                            },
                            onTap = {
                                onOpenPost?.invoke()
                            },
                        )
                    }
                } else {
                    Modifier
                },
            )

        Box(modifier = mediaContainerModifier) {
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
                    BableFeedVideoPlayer(
                        media = media,
                        durationLabel = post.videoDurationLabel,
                        filterTag = post.filterTag,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f),
                    )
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

            // Double-Tap Heart Burst — composed ONLY when active (zero idle Animatables per feed item!)
            if (showHeartBurst) {
                DoubleTapHeartBurstOverlay(
                    accentColor = tokens.accentRose,
                    onFinished = { showHeartBurst = false },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        // Fixed-position Instagram-style icon bar (liking NEVER shifts Comment, Share, or Save)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FixedActionIconButton(
                    icon = BableIconType.LIKE,
                    selected = post.isLiked,
                    accentColor = tokens.accentRose,
                    contentDescription = "Like post",
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("like_button_${post.id}"),
                )
                FixedActionIconButton(
                    icon = BableIconType.COMMENT,
                    selected = false,
                    accentColor = tokens.primary,
                    contentDescription = "Comments",
                    onClick = onOpenComments,
                    modifier = Modifier.testTag("comment_button_${post.id}"),
                )
                FixedActionIconButton(
                    icon = BableIconType.SHARE,
                    selected = false,
                    accentColor = tokens.primary,
                    contentDescription = "Share post",
                    onClick = onShare,
                    modifier = Modifier.testTag("share_button_${post.id}"),
                )
            }

            FixedActionIconButton(
                icon = BableIconType.SAVE,
                selected = post.isSaved,
                accentColor = tokens.primary,
                contentDescription = "Save post",
                onClick = onToggleSave,
                modifier = Modifier.testTag("save_button_${post.id}"),
            )
        }

        // Dedicated Likes Row directly beneath the fixed icon bar
        if (post.likesCount > 0) {
            val likeLabel = remember(post.likesCount) {
                if (post.likesCount == 1) "1 like" else "${formatCompactCount(post.likesCount)} likes"
            }
            Text(
                text = likeLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 2.dp)
                    .testTag("like_count_${post.id}"),
            )
        }

        // Caption (Expandable)
        if (post.caption.isNotBlank()) {
            val isLong = post.caption.length > 108
            val shownCaption = if (captionExpanded || !isLong) post.caption else post.caption.take(104) + "…"
            val captionText = remember(author.username, shownCaption, isLong, captionExpanded, tokens.textPrimary, tokens.textSecondary) {
                buildAnnotatedString {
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
                }
            }
            Text(
                text = captionText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (isLong) captionExpanded = !captionExpanded else onOpenPost?.invoke()
                    }
                    .padding(horizontal = 18.dp, vertical = 2.dp),
            )
        }

        // Comment Preview
        if (post.comments.isNotEmpty()) {
            val preview = post.comments.first()
            val previewText = remember(preview.authorUsername, preview.text, tokens.textPrimary, tokens.textSecondary) {
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)) {
                        append(preview.authorUsername)
                        append(" ")
                    }
                    withStyle(SpanStyle(color = tokens.textSecondary)) {
                        append(preview.text)
                    }
                }
            }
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
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DoubleTapHeartBurstOverlay(
    accentColor: Color,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(0.45f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(90, easing = LinearOutSlowInEasing)) }
        scale.animateTo(
            targetValue = 1.12f,
            animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
        )
        delay(260)
        launch { scale.animateTo(0.86f, tween(200)) }
        alpha.animateTo(0f, tween(200))
        onFinished()
    }

    Box(
        modifier = modifier
            .size(112.dp)
            .graphicsLayer {
                this.alpha = alpha.value
                scaleX = scale.value
                scaleY = scale.value
            },
        contentAlignment = Alignment.Center,
    ) {
        BableDimensionalIcon(
            type = BableIconType.LIKE,
            size = 82.dp,
            selected = true,
            accentColor = accentColor,
            glowMultiplier = 1.25f,
        )
    }
}

@Composable
private fun FixedActionIconButton(
    icon: BableIconType,
    selected: Boolean,
    accentColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Ultra-lightweight 48dp touch target: native Material ripple, zero pointerInput/Animatable bloat per recycled card
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BableDimensionalIcon(
            type = icon,
            size = 22.dp,
            selected = selected,
            accentColor = accentColor,
            contentDescription = contentDescription,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePostBottomSheet(
    post: FeedPost,
    author: UserProfile?,
    recipients: List<UserProfile>,
    onDismiss: () -> Unit,
    onShareToBeing: (participantId: String, post: FeedPost, authorName: String) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .bableLuminousTopHairline()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Share Moment",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
            )
            Text(
                text = "Send directly to a synced Digital Being",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(recipients, key = { it.id }) { being ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(66.dp)
                            .clip(RoundedCornerShape(BableRadii.md))
                            .clickable {
                                onShareToBeing(being.id, post, author?.displayName ?: "Bable")
                                onDismiss()
                            }
                            .padding(vertical = 4.dp),
                    ) {
                        DigitalBeingAvatar(
                            being = being.being,
                            size = 50.dp,
                            showOnlineDot = being.isOnline,
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = being.displayName.substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.7.dp, color = tokens.borderSubtle)
            val postLink = BableDeepLinks.postUrl(post.id)
            Text(
                text = postLink,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SheetActionRow(
                icon = BableIconType.LINK_HEART,
                label = "Copy post link",
                onClick = {
                    copyTextToClipboard(context, "Bable Post Link", postLink)
                    onDismiss()
                },
            )
            SheetActionRow(
                icon = BableIconType.SHARE,
                label = "Share link via Android apps…",
                onClick = {
                    onDismiss()
                    shareTextViaAndroid(
                        context = context,
                        title = "Share from Bable",
                        text = buildPostShareBody(post, author),
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostOptionsBottomSheet(
    post: FeedPost,
    author: UserProfile?,
    isOwnPost: Boolean,
    onDismiss: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onShare: () -> Unit,
    onToggleSave: () -> Unit,
    onDeletePost: () -> Unit,
    onHidePost: () -> Unit,
    onReportPost: () -> Unit,
) {
    val tokens = BableThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                    onDismiss()
                    if (author != null) onOpenProfile(author.id)
                },
            )
            SheetActionRow(
                icon = BableIconType.SHARE,
                label = "Share moment",
                onClick = {
                    onDismiss()
                    onShare()
                },
            )
            SheetActionRow(
                icon = BableIconType.SAVE,
                label = if (post.isSaved) "Remove from Saved" else "Save to Collection",
                onClick = {
                    onToggleSave()
                    onDismiss()
                },
            )
            if (isOwnPost) {
                SheetActionRow(
                    icon = BableIconType.CLOSE,
                    label = "Delete moment",
                    tint = tokens.accentRose,
                    onClick = {
                        onDeletePost()
                        onDismiss()
                    },
                )
            } else {
                SheetActionRow(
                    icon = BableIconType.CLOSE,
                    label = "Hide moment from feed",
                    onClick = {
                        onHidePost()
                        onDismiss()
                    },
                )
                SheetActionRow(
                    icon = BableIconType.CLOSE,
                    label = "Report moment",
                    tint = tokens.accentRose,
                    onClick = {
                        onReportPost()
                        onDismiss()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    post: FeedPost,
    loadStage: ProgressiveState<Unit> = ProgressiveState.Ready(Unit),
    onRetry: () -> Unit = {},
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

            AnimatedContent(
                targetState = loadStage,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "comments_stage",
            ) { stage ->
                when {
                    stage is ProgressiveState.Loading && stage.cached == null -> {
                        CommentsListSkeleton(modifier = Modifier.height(220.dp))
                    }
                    stage is ProgressiveState.Error && stage.cached == null -> {
                        NetworkErrorRetryCard(message = stage.message, onRetry = onRetry)
                    }
                    post.comments.isEmpty() -> {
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
                    }
                    else -> {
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
                                            .clip(CircleShape)
                                            .clickable { onToggleCommentLike(comment.id) }
                                            .padding(6.dp),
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
                        .bableInteractiveLight(
                            glowColor = tokens.primary,
                            pressedScale = 0.90f,
                            enabled = draftComment.isNotBlank(),
                            restingGlowAlpha = if (draftComment.isNotBlank()) 0.22f else 0f,
                            spread = 9.dp,
                        )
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
fun SheetActionRow(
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
