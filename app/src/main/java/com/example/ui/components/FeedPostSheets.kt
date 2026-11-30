package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.links.BableDeepLinks
import com.example.data.model.FeedPost
import com.example.data.model.UserProfile
import com.example.data.network.ProgressiveState
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousTopHairline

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
