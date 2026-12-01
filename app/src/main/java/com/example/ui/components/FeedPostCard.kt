package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.links.BableDeepLinks
import com.example.data.model.FeedPost
import com.example.data.model.MediaSource
import com.example.data.model.PostType
import com.example.data.model.UserProfile
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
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
 * - Fixed-width like & comment count slots on the action bar -> liking NEVER shifts Comment, Share, or Save.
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
                    val itemsToShow = post.mediaItems
                    if (itemsToShow.isNotEmpty()) {
                        val pagerState = rememberPagerState(pageCount = { itemsToShow.size })
                        Box {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f),
                            ) { page ->
                                BableMediaView(
                                    media = itemsToShow[page],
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
                                    text = "${pagerState.currentPage + 1}/${itemsToShow.size}",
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
                                repeat(itemsToShow.size) { index ->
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
                }
                PostType.VIDEO -> {
                    val media = post.mediaItems.firstOrNull()
                    BableFeedVideoPlayer(
                        media = media,
                        durationLabel = post.videoDurationLabel,
                        filterTag = post.filterTag,
                        autoPlay = true,
                        initiallyMuted = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f),
                    )
                }
                PostType.TEXT -> {
                    val media = post.mediaItems.firstOrNull() ?: remember(post.id, post.caption, post.textCardTitle) {
                        MediaSource.AmbientCanvas(
                            startColorHex = 0xFFEDE8FF,
                            endColorHex = 0xFFF9EFF6,
                            accentText = post.caption.ifBlank { post.textCardTitle ?: "Bable Moment" },
                        )
                    }
                    BableMediaView(
                        media = media,
                        textTitle = post.textCardTitle,
                        contentDescription = post.caption,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    )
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

            // Double-Tap Heart Burst — composed ONLY when active (zero idle Animatables per feed item)
            if (showHeartBurst) {
                DoubleTapHeartBurstOverlay(
                    accentColor = tokens.accentRose,
                    onFinished = { showHeartBurst = false },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        // Fixed-width action bar: liking NEVER shifts Comment, Share, or Save horizontally or vertically
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FixedActionIconButton(
                    icon = BableIconType.LIKE,
                    selected = post.isLiked,
                    accentColor = tokens.accentRose,
                    contentDescription = "Like post",
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("like_button_${post.id}"),
                )
                // Fixed-width like count slot guarantees zero horizontal shift regardless of 0 / 1 / 99 / 1.2k
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .testTag("like_count_${post.id}"),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (post.likesCount > 0) {
                        Text(
                            text = formatCompactCount(post.likesCount),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (post.isLiked) tokens.accentRose else tokens.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                FixedActionIconButton(
                    icon = BableIconType.COMMENT,
                    selected = false,
                    accentColor = tokens.primary,
                    contentDescription = "Comments",
                    onClick = onOpenComments,
                    modifier = Modifier.testTag("comment_button_${post.id}"),
                )
                Box(
                    modifier = Modifier.width(34.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (post.comments.isNotEmpty()) {
                        Text(
                            text = formatCompactCount(post.comments.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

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
