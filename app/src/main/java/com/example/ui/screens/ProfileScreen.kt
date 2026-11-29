package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.FeedPost
import com.example.data.model.RelationshipInfo
import com.example.data.model.RelationshipStatusType
import com.example.data.model.UserProfile
import com.example.data.network.ProgressiveState
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.BableMediaView
import com.example.ui.components.BablePillButton
import com.example.ui.components.CommentsListSkeleton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.NetworkErrorRetryCard
import com.example.ui.components.ProfileDetailsSkeleton
import com.example.ui.components.ProfileGridSkeleton
import com.example.ui.components.RelationshipPill
import com.example.ui.components.VerifiedBeingDot
import com.example.ui.components.formatCompactCount
import com.example.ui.components.shareTextViaAndroid
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.motion.bablePressScale
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: UserProfile,
    isCurrentUser: Boolean,
    allUsers: Map<String, UserProfile>,
    userPosts: List<FeedPost>,
    savedPosts: List<FeedPost>,
    profileStage: ProgressiveState<Unit> = ProgressiveState.Ready(Unit),
    hapticsEnabled: Boolean,
    listState: LazyListState = rememberLazyListState(),
    onRetry: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onToggleFollow: () -> Unit,
    onMessageUser: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (FeedPost) -> Unit,
    onUpdateProfile: (displayName: String, bio: String) -> Unit,
    onUpdateBeing: (DigitalBeingConfig) -> Unit,
    onUpdateRelationship: (RelationshipInfo) -> Unit,
    onRequestMutualLink: (String, RelationshipStatusType) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCustomizer by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showFollowOptionsSheet by remember { mutableStateOf(false) }
    var heroEntered by remember(user.id) { mutableStateOf(isCurrentUser) }

    LaunchedEffect(user.id) {
        heroEntered = true
    }

    // Shared-element-style morph scale on avatar arrival
    val avatarMorphScale by animateFloatAsState(
        targetValue = if (heroEntered) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "profile_avatar_morph",
    )

    val displayedPosts = if (isCurrentUser && selectedTab == 1) savedPosts else userPosts
    val isProgressiveLoading = !isCurrentUser && profileStage is ProgressiveState.Loading && profileStage.cached == null
    val isProgressiveError = !isCurrentUser && profileStage is ProgressiveState.Error && profileStage.cached == null

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(
                primaryTint = user.being.bodyColor,
                secondaryTint = tokens.primary,
                alphaScale = 0.85f,
            )
            .statusBarsPadding()
            .testTag(if (isCurrentUser) "my_being_screen" else "profile_${user.id}"),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        // Minimal Top Header
        item(key = "profile_topbar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (onBack != null) {
                    BableIconCircleButton(
                        icon = BableIconType.BACK,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                } else {
                    Text(
                        text = "@${user.username}",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BableIconCircleButton(
                        icon = BableIconType.SHARE,
                        contentDescription = "Share profile",
                        onClick = {
                            shareTextViaAndroid(
                                context = context,
                                title = "Share Bable Being",
                                text = "Sync with ${user.displayName} (@${user.username}) on Bable — ${user.bio}",
                            )
                        },
                    )
                    if (isCurrentUser) {
                        BableIconCircleButton(
                            icon = BableIconType.SETTINGS,
                            contentDescription = "Settings",
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button"),
                        )
                    }
                }
            }
        }

        // Stage 1/2: Immediate Digital Being Identity Header (morphs smoothly from tapped user)
        item(key = "profile_identity") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DigitalBeingAvatar(
                    being = user.being,
                    size = 104.dp,
                    showOnlineDot = user.isOnline,
                    animateFloat = true,
                    interactiveBounce = true,
                    personalAtmosphere = true,
                    contentDescription = "${user.displayName} Digital Being",
                    onClick = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    modifier = Modifier.graphicsLayer {
                        scaleX = avatarMorphScale
                        scaleY = avatarMorphScale
                    },
                )

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(tokens.surfaceElevated)
                        .bableLuminousEdge(
                            cornerRadius = BableRadii.pill,
                            active = true,
                            accentColor = user.being.bodyColor,
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = user.being.moodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = tokens.textPrimary,
                    )
                    if (user.isVerifiedBeing) VerifiedBeingDot()
                }

                Text(
                    text = "@${user.username}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                )

                Spacer(Modifier.height(12.dp))

                // Stage 3 -> Stage 5: Progressive details (Bio, Relationship, Stats)
                AnimatedContent(
                    targetState = Pair(isProgressiveLoading, isProgressiveError),
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "profile_details_stage",
                ) { (loading, isErr) ->
                    when {
                        loading -> ProfileDetailsSkeleton()
                        isErr -> NetworkErrorRetryCard(
                            message = (profileStage as? ProgressiveState.Error)?.message ?: "Could not load profile details",
                            onRetry = onRetry,
                        )
                        else -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (user.bio.isNotBlank()) {
                                Text(
                                    text = user.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            RelationshipPill(
                                relationship = user.relationship,
                                isOwner = isCurrentUser,
                                onLinkedUserClick = onOpenProfile,
                            )

                            Spacer(Modifier.height(18.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(BableRadii.lg))
                                    .background(tokens.surface)
                                    .bableLuminousEdge(cornerRadius = BableRadii.lg)
                                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                ProfileStatItem(label = "Posts", value = formatCompactCount(userPosts.size.coerceAtLeast(user.postsCount)))
                                ProfileStatItem(label = "Followers", value = formatCompactCount(user.followersCount))
                                ProfileStatItem(label = "Following", value = formatCompactCount(user.followingCount))
                            }
                        }
                    }
                }

                // Primary Action Buttons
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isCurrentUser) {
                        BablePillButton(
                            text = "Customize Being",
                            filled = true,
                            onClick = { showCustomizer = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("customize_being_button"),
                        )
                        BablePillButton(
                            text = "Edit & Status",
                            filled = false,
                            onClick = { showEditSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_profile_button"),
                        )
                    } else {
                        BablePillButton(
                            text = if (user.isFollowing) "Synced ▾" else "Sync",
                            filled = !user.isFollowing,
                            onClick = {
                                if (user.isFollowing) showFollowOptionsSheet = true else onToggleFollow()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_follow_button"),
                        )
                        BablePillButton(
                            text = "Message",
                            filled = false,
                            onClick = onMessageUser,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_message_button"),
                        )
                    }
                }
            }
        }

        // Segmented Posts / Saved Collections Tabs
        item(key = "profile_tabs") {
            Column(modifier = Modifier.padding(top = 14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProfileTabPill(
                        label = "Moments (${userPosts.size})",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    if (isCurrentUser) {
                        ProfileTabPill(
                            label = "Saved (${savedPosts.size})",
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("saved_collections_tab"),
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = tokens.borderSubtle,
                    modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
                )
            }
        }

        // Posts Grid (Skeleton during progressive load -> smooth grid)
        if (isProgressiveLoading) {
            item(key = "profile_grid_skeleton") {
                ProfileGridSkeleton()
            }
        } else if (displayedPosts.isEmpty()) {
            item(key = "profile_empty_posts") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (selectedTab == 1) "Saved moments will appear in your collection." else "No moments shared yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                    )
                }
            }
        } else {
            val rows = displayedPosts.chunked(2)
            items(rows.size, key = { "grid_row_$it" }) { idx ->
                val pair = rows[idx]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { post ->
                        val media = post.mediaItems.firstOrNull()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .bablePressScale(0.96f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(BableRadii.md))
                                .background(tokens.surfaceElevated)
                                .clickable { onOpenPost(post) },
                        ) {
                            if (media != null) {
                                BableMediaView(
                                    media = media,
                                    textTitle = post.textCardTitle,
                                    filterTag = post.filterTag,
                                    contentDescription = post.caption,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    // Polished Follow Options Bottom Sheet
    if (showFollowOptionsSheet && !isCurrentUser) {
        ModalBottomSheet(
            onDismissRequest = { showFollowOptionsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Synced with @${user.username}",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.md))
                        .clickable {
                            showFollowOptionsSheet = false
                            onMessageUser()
                        }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BableDimensionalIcon(type = BableIconType.MESSAGES, size = 20.dp, selected = true)
                    Text("Send a message", style = MaterialTheme.typography.bodyLarge, color = tokens.textPrimary)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.md))
                        .clickable {
                            showFollowOptionsSheet = false
                            onToggleFollow()
                        }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BableDimensionalIcon(type = BableIconType.CLOSE, size = 20.dp, accentColor = tokens.accentRose)
                    Text("Unsync from ${user.displayName.substringBefore(" ")}", style = MaterialTheme.typography.bodyLarge, color = tokens.accentRose)
                }
            }
        }
    }

    if (showCustomizer && isCurrentUser) {
        BeingCustomizerSheet(
            initialConfig = user.being,
            onDismiss = { showCustomizer = false },
            onSave = { updated ->
                onUpdateBeing(updated)
                showCustomizer = false
            },
        )
    }

    if (showEditSheet && isCurrentUser) {
        EditProfileAndRelationshipSheet(
            user = user,
            otherUsers = allUsers.values.filter { it.id != user.id },
            onDismiss = { showEditSheet = false },
            onSaveProfile = onUpdateProfile,
            onSaveRelationship = onUpdateRelationship,
            onRequestMutualLink = onRequestMutualLink,
        )
    }
}

@Composable
private fun ProfileStatItem(label: String, value: String) {
    val tokens = BableThemeTokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = tokens.textPrimary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
        )
    }
}

@Composable
private fun ProfileTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Box(
        modifier = modifier
            .bableInteractiveLight(
                glowColor = tokens.primary,
                pressedScale = 0.96f,
                restingGlowAlpha = if (selected) 0.14f else 0f,
                spread = 10.dp,
            )
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(if (selected) tokens.primarySoft else tokens.surface)
            .bableLuminousEdge(
                cornerRadius = BableRadii.pill,
                active = selected,
                accentColor = tokens.primary,
            )
            .border(
                1.dp,
                if (selected) tokens.primary else tokens.borderSubtle,
                RoundedCornerShape(BableRadii.pill),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) tokens.primary else tokens.textSecondary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BeingCustomizerSheet(
    initialConfig: DigitalBeingConfig,
    onDismiss: () -> Unit,
    onSave: (DigitalBeingConfig) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    var draft by remember { mutableStateOf(initialConfig) }

    val paletteOptions = listOf(
        0xFF9C86FAL to 0xFFD9CFFFL,
        0xFF79CBB0L to 0xFFC5F2E2L,
        0xFFF29BB3L to 0xFFFFD8E4L,
        0xFF81B4F5L to 0xFFD2E6FFL,
        0xFFE9B977L to 0xFFFFE7C2L,
        0xFFA8A3C7L to 0xFFE5E2F5L,
    )
    val moods = listOf("Creating", "In sync", "Listening", "Exploring", "Resting", "Dreaming")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Digital Being Studio",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary,
            )

            DigitalBeingAvatar(
                being = draft,
                size = 112.dp,
                animateFloat = true,
                interactiveBounce = true,
            )

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Shell Tone", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    paletteOptions.forEach { (body, aura) ->
                        val active = draft.bodyColorHex == body
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(body))
                                .border(
                                    width = if (active) 3.dp else 1.dp,
                                    color = if (active) tokens.textPrimary else tokens.border,
                                    shape = CircleShape,
                                )
                                .clickable { draft = draft.copy(bodyColorHex = body, auraColorHex = aura) },
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Accessory", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BeingAccessory.entries) { acc ->
                        val active = draft.accessory == acc
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                .border(1.dp, if (active) tokens.primary else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                .clickable { draft = draft.copy(accessory = acc) }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(acc.label, style = MaterialTheme.typography.labelSmall, color = if (active) tokens.primary else tokens.textPrimary)
                        }
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Expression", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BeingExpression.entries) { expr ->
                        val active = draft.expression == expr
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                .border(1.dp, if (active) tokens.primary else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                .clickable { draft = draft.copy(expression = expr) }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(expr.label, style = MaterialTheme.typography.labelSmall, color = if (active) tokens.primary else tokens.textPrimary)
                        }
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sync Mood", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(moods) { mood ->
                        val active = draft.moodLabel == mood
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                .clickable { draft = draft.copy(moodLabel = mood) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(mood, style = MaterialTheme.typography.labelSmall, color = if (active) tokens.primary else tokens.textSecondary)
                        }
                    }
                }
            }

            BablePillButton(
                text = "Save Being",
                onClick = { onSave(draft) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_being_button"),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileAndRelationshipSheet(
    user: UserProfile,
    otherUsers: List<UserProfile>,
    onDismiss: () -> Unit,
    onSaveProfile: (String, String) -> Unit,
    onSaveRelationship: (RelationshipInfo) -> Unit,
    onRequestMutualLink: (String, RelationshipStatusType) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    var displayName by remember { mutableStateOf(user.displayName) }
    var bio by remember { mutableStateOf(user.bio) }
    var statusType by remember { mutableStateOf(user.relationship.statusType) }
    var customStatus by remember { mutableStateOf(user.relationship.customStatus) }
    var isPublic by remember { mutableStateOf(user.relationship.isPublic) }
    var selectedPartnerId by remember { mutableStateOf(user.relationship.linkedUserId) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Edit Profile & Relationship",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary,
                )
            }
            item {
                ProfileEditInput(label = "Display Name", value = displayName, onValueChange = { displayName = it })
            }
            item {
                ProfileEditInput(label = "Bio", value = bio, onValueChange = { bio = it }, singleLine = false)
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Relationship Status",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textPrimary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RelationshipStatusType.entries) { type ->
                            val active = type == statusType
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                    .border(1.dp, if (active) tokens.primary else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                    .clickable { statusType = type }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) tokens.primary else tokens.textSecondary,
                                )
                            }
                        }
                    }

                    if (statusType == RelationshipStatusType.CUSTOM) {
                        ProfileEditInput(
                            label = "Custom Status",
                            value = customStatus,
                            onValueChange = { customStatus = it },
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(BableRadii.md))
                            .background(tokens.surfaceElevated)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show status on profile",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary,
                            )
                            Text(
                                text = "Private status is never visible to others",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                            )
                        }
                        Switch(
                            checked = isPublic,
                            onCheckedChange = { isPublic = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary),
                        )
                    }

                    if (statusType in setOf(
                            RelationshipStatusType.IN_A_RELATIONSHIP,
                            RelationshipStatusType.ENGAGED,
                            RelationshipStatusType.MARRIED,
                        )
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Link with a Bable user (mutual confirmation required)",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(otherUsers, key = { it.id }) { candidate ->
                                val picked = selectedPartnerId == candidate.id
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(BableRadii.pill))
                                        .background(if (picked) tokens.primarySoft else tokens.surfaceElevated)
                                        .border(1.dp, if (picked) tokens.primary else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                        .clickable { selectedPartnerId = candidate.id }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DigitalBeingAvatar(being = candidate.being, size = 24.dp)
                                    Text(
                                        text = "@${candidate.username}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (picked) tokens.primary else tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                BablePillButton(
                    text = "Save Changes",
                    onClick = {
                        onSaveProfile(displayName, bio)
                        val partnerChanged = selectedPartnerId != null && selectedPartnerId != user.relationship.linkedUserId
                        val shouldLink = statusType in setOf(
                            RelationshipStatusType.IN_A_RELATIONSHIP,
                            RelationshipStatusType.ENGAGED,
                            RelationshipStatusType.MARRIED,
                        )
                        if (shouldLink && partnerChanged && selectedPartnerId != null) {
                            onSaveRelationship(
                                user.relationship.copy(
                                    statusType = statusType,
                                    customStatus = customStatus,
                                    isPublic = isPublic,
                                ),
                            )
                            onRequestMutualLink(selectedPartnerId!!, statusType)
                        } else {
                            onSaveRelationship(
                                user.relationship.copy(
                                    statusType = statusType,
                                    customStatus = customStatus,
                                    isPublic = isPublic,
                                    linkedUserId = if (shouldLink) user.relationship.linkedUserId else null,
                                    linkedUsername = if (shouldLink) user.relationship.linkedUsername else null,
                                    linkedDisplayName = if (shouldLink) user.relationship.linkedDisplayName else null,
                                    isMutuallyConfirmed = if (shouldLink) user.relationship.isMutuallyConfirmed else false,
                                ),
                            )
                        }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ProfileEditInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
) {
    val tokens = BableThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(BableRadii.md))
                .background(tokens.surfaceElevated)
                .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.md))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                cursorBrush = SolidColor(tokens.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Expanded Post View with preserved tapped post context, progressive inline skeleton comments,
 * and smooth return to the underlying feed scroll position.
 */
@Composable
fun PostDetailOverlay(
    post: FeedPost,
    author: UserProfile,
    commentsStage: ProgressiveState<Unit>,
    onRetryComments: () -> Unit,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleSave: () -> Unit,
    onAddComment: (String) -> Unit,
    onToggleCommentLike: (String) -> Unit,
    onHidePost: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    var draftComment by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("post_detail_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BableIconCircleButton(
                icon = BableIconType.BACK,
                contentDescription = "Back",
                onClick = onBack,
            )
            Column {
                Text(
                    text = "Moment",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                )
                Text(
                    text = "@${author.username}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }
        }
        HorizontalDivider(thickness = 0.7.dp, color = tokens.borderSubtle)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item(key = "expanded_post_card") {
                FeedPostItem(
                    post = post,
                    author = author,
                    onAuthorClick = { onOpenProfile(author.id) },
                    onToggleLike = onToggleLike,
                    onDoubleTapLike = onDoubleTapLike,
                    onOpenComments = {},
                    onShare = {
                        shareTextViaAndroid(context, "Share Bable Moment", "${author.displayName}: ${post.caption}")
                    },
                    onToggleSave = onToggleSave,
                    onMoreOptions = onHidePost,
                )
            }

            item(key = "inline_comments_header") {
                HorizontalDivider(
                    thickness = 0.7.dp,
                    color = tokens.borderSubtle,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Text(
                    text = "Comments (${post.comments.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }

            // Stage 3/4/5: Inline progressive skeleton comments
            if (commentsStage is ProgressiveState.Loading && commentsStage.cached == null) {
                item(key = "inline_comments_skeleton") {
                    CommentsListSkeleton(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                }
            } else if (commentsStage is ProgressiveState.Error && commentsStage.cached == null) {
                item(key = "inline_comments_error") {
                    NetworkErrorRetryCard(message = commentsStage.message, onRetry = onRetryComments)
                }
            } else if (post.comments.isEmpty()) {
                item(key = "inline_comments_empty") {
                    Text(
                        text = "No comments yet — leave a gentle note below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    )
                }
            } else {
                items(post.comments, key = { it.id }) { comment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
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
                                .bablePressScale(0.88f)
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

        // Inline Comment Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.surface)
                .border(width = 0.8.dp, color = tokens.borderSubtle)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(tokens.surfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                BasicTextField(
                    value = draftComment,
                    onValueChange = { draftComment = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                    cursorBrush = SolidColor(tokens.primary),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (draftComment.isEmpty()) {
                            Text(
                                text = "Add a comment…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textTertiary,
                            )
                        }
                        inner()
                    },
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .bableInteractiveLight(
                        glowColor = tokens.primary,
                        pressedScale = 0.90f,
                        enabled = draftComment.isNotBlank(),
                        restingGlowAlpha = if (draftComment.isNotBlank()) 0.22f else 0f,
                        spread = 9.dp,
                    )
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
                    contentDescription = "Send comment",
                )
            }
        }
    }
}
