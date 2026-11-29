package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.links.BableDeepLinks
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.FeedPost
import com.example.data.model.PostType
import com.example.data.model.PulseSlide
import com.example.data.model.StoryHighlight
import com.example.data.model.UserProfile
import com.example.data.network.ProgressiveState
import com.example.media.ProfileMediaProcessor
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.BableMediaView
import com.example.ui.components.BablePillButton
import com.example.ui.components.CommentsListSkeleton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.HighlightCoverCircle
import com.example.ui.components.HighlightEditorSheet
import com.example.ui.components.HighlightViewerOverlay
import com.example.ui.components.NetworkErrorRetryCard
import com.example.ui.components.ProfileAvatarMediaView
import com.example.ui.components.ProfileDetailsSkeleton
import com.example.ui.components.ProfileGridSkeleton
import com.example.ui.components.RelationshipPill
import com.example.ui.components.VerifiedBeingDot
import com.example.ui.components.copyTextToClipboard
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

private enum class ProfileMediaTab(val label: String) {
    POSTS("Posts"),
    VIDEOS("Videos"),
    TAGGED("Tagged"),
    SAVED("Saved"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: UserProfile,
    isCurrentUser: Boolean,
    userPosts: List<FeedPost>,
    taggedPosts: List<FeedPost>,
    savedPosts: List<FeedPost>,
    availableHighlightSlides: List<PulseSlide> = emptyList(),
    profileStage: ProgressiveState<Unit> = ProgressiveState.Ready(Unit),
    hapticsEnabled: Boolean,
    listState: LazyListState = rememberLazyListState(),
    onRetry: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onOpenEditBeing: () -> Unit = {},
    onToggleFollow: () -> Unit,
    onMessageUser: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (FeedPost) -> Unit,
    onUpdateBeing: (DigitalBeingConfig) -> Unit,
    onSaveHighlight: (StoryHighlight) -> Unit = {},
    onDeleteHighlight: (String) -> Unit = {},
    onReorderHighlights: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val availableTabs = remember(isCurrentUser, user.privacy.showTaggedPostsPublicly) {
        buildList {
            add(ProfileMediaTab.POSTS)
            add(ProfileMediaTab.VIDEOS)
            if (isCurrentUser || user.privacy.showTaggedPostsPublicly) {
                add(ProfileMediaTab.TAGGED)
            }
            if (isCurrentUser) {
                add(ProfileMediaTab.SAVED)
            }
        }
    }

    var selectedTabIndex by remember(user.id) { mutableIntStateOf(0) }
    val activeTab = availableTabs.getOrElse(selectedTabIndex) { ProfileMediaTab.POSTS }

    var showCustomizer by remember { mutableStateOf(false) }
    var showFollowOptionsSheet by remember { mutableStateOf(false) }
    var showAvatarQuickSheet by remember { mutableStateOf(false) }
    var viewingHighlight by remember { mutableStateOf<StoryHighlight?>(null) }
    var editingHighlight by remember { mutableStateOf<StoryHighlight?>(null) }
    var showCreateHighlight by remember { mutableStateOf(false) }

    var heroEntered by remember(user.id) { mutableStateOf(isCurrentUser) }
    LaunchedEffect(user.id) { heroEntered = true }

    val avatarMorphScale by animateFloatAsState(
        targetValue = if (heroEntered) 1f else 0.74f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "profile_avatar_morph",
    )

    val effectiveAccent = user.customization.customAccentColor ?: tokens.primary
    val atmospherePrimary = if (tokens.isDark) {
        Color(user.customization.atmosphere.darkPrimaryHex)
    } else {
        Color(user.customization.atmosphere.lightPrimaryHex)
    }
    val atmosphereSecondary = if (tokens.isDark) {
        Color(user.customization.atmosphere.darkSecondaryHex)
    } else {
        Color(user.customization.atmosphere.lightSecondaryHex)
    }

    val videoPosts = remember(userPosts) { userPosts.filter { it.type == PostType.VIDEO } }
    val displayedPosts = when (activeTab) {
        ProfileMediaTab.POSTS -> userPosts
        ProfileMediaTab.VIDEOS -> videoPosts
        ProfileMediaTab.TAGGED -> taggedPosts
        ProfileMediaTab.SAVED -> savedPosts
    }

    val isProgressiveLoading = !isCurrentUser && profileStage is ProgressiveState.Loading && profileStage.cached == null
    val isProgressiveError = !isCurrentUser && profileStage is ProgressiveState.Error && profileStage.cached == null
    val gridColumnCount = user.customization.gridColumns.columns

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background)
                .bableCosmicBackdrop(
                    primaryTint = atmospherePrimary,
                    secondaryTint = atmosphereSecondary,
                    alphaScale = user.customization.backgroundStyle.alphaScale,
                )
                .statusBarsPadding()
                .testTag(if (isCurrentUser) "my_being_screen" else "profile_${user.id}"),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            // 0. Minimal Top Bar (@username on left or Back, actions on right)
            item(key = "profile_topbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (onBack != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BableIconCircleButton(
                                icon = BableIconType.BACK,
                                contentDescription = "Back",
                                onClick = onBack,
                            )
                            Text(
                                text = "@${user.username}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (user.isVerifiedBeing) VerifiedBeingDot()
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 8.dp),
                        ) {
                            Text(
                                text = "@${user.username}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (user.isVerifiedBeing) VerifiedBeingDot()
                            if (user.privacy.isPrivateAccount) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(BableRadii.pill))
                                        .background(tokens.surfaceElevated)
                                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "Private",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary,
                                    )
                                }
                            }
                        }
                    }

                    val profileUrl = BableDeepLinks.profileUrl(user.username)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isCurrentUser) {
                            BableIconCircleButton(
                                icon = BableIconType.SHARE,
                                contentDescription = "Share profile link",
                                onClick = {
                                    copyTextToClipboard(context, "Bable Profile Link", profileUrl)
                                    shareTextViaAndroid(
                                        context = context,
                                        title = "Share Bable Profile",
                                        text = "Sync with ${user.displayName} (@${user.username}) on Bable\n$profileUrl",
                                    )
                                },
                                modifier = Modifier.testTag("share_own_profile_button"),
                            )
                            BableIconCircleButton(
                                icon = BableIconType.CREATE,
                                contentDescription = "Create highlight",
                                onClick = { showCreateHighlight = true },
                                modifier = Modifier.testTag("top_create_highlight_button"),
                            )
                            BableIconCircleButton(
                                icon = BableIconType.SETTINGS,
                                contentDescription = "Settings",
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("open_settings_button"),
                            )
                        } else {
                            BableIconCircleButton(
                                icon = BableIconType.SHARE,
                                contentDescription = "Share profile",
                                onClick = {
                                    copyTextToClipboard(context, "Bable Profile Link", profileUrl)
                                    shareTextViaAndroid(
                                        context = context,
                                        title = "Share Bable Being",
                                        text = "Sync with ${user.displayName} (@${user.username}) on Bable\n$profileUrl",
                                    )
                                },
                                modifier = Modifier.testTag("share_profile_button"),
                            )
                        }
                    }
                }
            }

            // 1. TOP PROFILE SECTION: Profile picture on left + Posts / Followers / Following stats on right
            item(key = "profile_top_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    ProfileAvatarMediaView(
                        being = user.being,
                        avatarMedia = user.avatarMedia,
                        size = 88.dp,
                        accentColor = effectiveAccent,
                        showOnlineDot = user.isOnline,
                        personalAtmosphere = true,
                        enableVideoPlayback = true,
                        allowVideoAutoplay = user.privacy.allowProfileVideoAutoplay,
                        contentDescription = "${user.displayName} profile avatar",
                        onClick = {
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isCurrentUser) showAvatarQuickSheet = true
                        },
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = avatarMorphScale
                                scaleY = avatarMorphScale
                            }
                            .testTag("profile_avatar_hero"),
                    )

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileStatColumn(
                            value = formatCompactCount(userPosts.size.coerceAtLeast(user.postsCount)),
                            label = "Posts",
                        )
                        ProfileStatColumn(
                            value = formatCompactCount(user.followersCount),
                            label = "Followers",
                        )
                        ProfileStatColumn(
                            value = formatCompactCount(user.followingCount),
                            label = "Following",
                        )
                    }
                }
            }

            // 2. BELOW STATS ROW: Display Name, Pronouns, Mood, Bio, Relationship Status, Website
            item(key = "profile_bio_section") {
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Display Name + Optional Pronouns + Optional Mood Pill
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = user.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val showPronouns = user.pronouns.isNotBlank() && (isCurrentUser || user.privacy.showPronounsPublicly)
                                if (showPronouns) {
                                    Text(
                                        text = user.pronouns,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.textSecondary,
                                        maxLines = 1,
                                    )
                                }
                                if (user.customization.showMoodChip && user.being.moodLabel.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(BableRadii.pill))
                                            .background(tokens.surfaceElevated)
                                            .bableLuminousEdge(
                                                cornerRadius = BableRadii.pill,
                                                active = true,
                                                accentColor = effectiveAccent,
                                            )
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = user.being.moodLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = effectiveAccent,
                                        )
                                    }
                                }
                            }

                            // Bio with preserved line breaks
                            if (user.bio.isNotBlank()) {
                                Text(
                                    text = user.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary,
                                )
                            }

                            // Relationship Status (if enabled/visible)
                            if (user.relationship.isPublic || isCurrentUser) {
                                Spacer(Modifier.height(2.dp))
                                RelationshipPill(
                                    relationship = user.relationship,
                                    isOwner = isCurrentUser,
                                    onLinkedUserClick = onOpenProfile,
                                )
                            }

                            // Website / External Link (if added & visible)
                            val showWebsite = user.website.isNotBlank() && (isCurrentUser || user.privacy.showWebsitePublicly)
                            if (showWebsite) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(BableRadii.sm))
                                        .clickable {
                                            val normalized = ProfileMediaProcessor.normalizeWebsiteUrl(user.website)
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                                            }
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    BableDimensionalIcon(
                                        type = BableIconType.SPARKLE,
                                        size = 13.dp,
                                        selected = true,
                                        accentColor = effectiveAccent,
                                    )
                                    Text(
                                        text = ProfileMediaProcessor.displayWebsiteLabel(user.website),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                        color = effectiveAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. BELOW BIO: Edit Profile / Share Profile / Additional Action Buttons
            item(key = "profile_action_buttons") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isCurrentUser) {
                        BablePillButton(
                            text = "Edit Profile",
                            filled = true,
                            onClick = onOpenEditBeing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_profile_button"),
                        )
                        BablePillButton(
                            text = "Share Profile",
                            filled = false,
                            onClick = {
                                shareTextViaAndroid(
                                    context = context,
                                    title = "Share Bable Being",
                                    text = "Sync with ${user.displayName} (@${user.username}) on Bable — ${user.bio}",
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_profile_button"),
                        )
                        Box(
                            modifier = Modifier
                                .bableInteractiveLight(
                                    glowColor = effectiveAccent,
                                    pressedScale = 0.92f,
                                    restingGlowAlpha = 0.12f,
                                    spread = 8.dp,
                                )
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(tokens.surfaceElevated)
                                .bableLuminousEdge(22.dp, active = true, accentColor = effectiveAccent)
                                .border(1.dp, tokens.borderSubtle, CircleShape)
                                .clickable { showCustomizer = true }
                                .testTag("customize_being_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            BableDimensionalIcon(
                                type = BableIconType.SPARKLE,
                                size = 19.dp,
                                selected = true,
                                accentColor = effectiveAccent,
                                contentDescription = "Customize 3D Digital Being",
                            )
                        }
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

            // 4. BELOW BUTTONS: Story Highlights Strip
            if (user.customization.showHighlightsRow && (isCurrentUser || user.highlights.isNotEmpty())) {
                item(key = "profile_highlights_row") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("profile_highlights_strip"),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (isCurrentUser) {
                            item(key = "new_highlight_tile") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .width(68.dp)
                                        .bablePressScale(0.94f)
                                        .clickable { showCreateHighlight = true }
                                        .testTag("add_highlight_button"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(tokens.surfaceElevated)
                                            .border(1.3.dp, tokens.border, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "+",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = effectiveAccent,
                                        )
                                    }
                                    Text(
                                        text = "New",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        items(user.highlights, key = { it.id }) { highlight ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .width(68.dp)
                                    .bablePressScale(0.94f)
                                    .clickable { viewingHighlight = highlight }
                                    .testTag("highlight_${highlight.id}"),
                            ) {
                                HighlightCoverCircle(
                                    highlight = highlight,
                                    size = 64.dp,
                                )
                                Text(
                                    text = highlight.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 5. MEDIA NAVIGATION TABS (Posts / Videos / Tagged / Saved)
            item(key = "profile_media_tabs") {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableTabs.forEachIndexed { idx, tab ->
                            val selected = idx == selectedTabIndex
                            val count = when (tab) {
                                ProfileMediaTab.POSTS -> userPosts.size
                                ProfileMediaTab.VIDEOS -> videoPosts.size
                                ProfileMediaTab.TAGGED -> taggedPosts.size
                                ProfileMediaTab.SAVED -> savedPosts.size
                            }
                            ProfileMediaTabButton(
                                label = tab.label,
                                count = count,
                                selected = selected,
                                accentColor = effectiveAccent,
                                onClick = { selectedTabIndex = idx },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = tokens.borderSubtle,
                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                    )
                }
            }

            // 6. CONTENT GRID (3-Column Classic or 2-Column Editorial with smooth badges & progressive skeletons)
            if (isProgressiveLoading) {
                item(key = "profile_grid_skeleton") {
                    ProfileGridSkeleton()
                }
            } else if (displayedPosts.isEmpty()) {
                item(key = "profile_empty_posts") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BableDimensionalIcon(
                                type = when (activeTab) {
                                    ProfileMediaTab.VIDEOS -> BableIconType.PLAY
                                    ProfileMediaTab.SAVED -> BableIconType.SAVE
                                    else -> BableIconType.SPARKLE
                                },
                                size = 28.dp,
                                selected = false,
                            )
                            Text(
                                text = when (activeTab) {
                                    ProfileMediaTab.POSTS -> "No moments shared yet."
                                    ProfileMediaTab.VIDEOS -> "No video moments yet."
                                    ProfileMediaTab.TAGGED -> "Moments you're tagged in will appear here."
                                    ProfileMediaTab.SAVED -> "Saved moments will appear in your private collection."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary,
                            )
                        }
                    }
                }
            } else {
                val rows = displayedPosts.chunked(gridColumnCount)
                val gridGap = if (gridColumnCount == 3) 3.dp else 10.dp
                val gridHorizontalPad = if (gridColumnCount == 3) 4.dp else 16.dp
                val tileRadius = if (gridColumnCount == 3) 8.dp else BableRadii.md

                items(rows.size, key = { "grid_${activeTab.name}_row_$it" }) { idx ->
                    val rowItems = rows[idx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = gridHorizontalPad, vertical = gridGap / 2f),
                        horizontalArrangement = Arrangement.spacedBy(gridGap),
                    ) {
                        rowItems.forEach { post ->
                            val media = post.mediaItems.firstOrNull()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .bablePressScale(0.96f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(tileRadius))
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

                                // Subtle media type badge (Video duration or Carousel indicator)
                                if (post.type == PostType.VIDEO) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(BableRadii.pill))
                                            .background(Color.Black.copy(alpha = 0.54f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = "▶ ${post.videoDurationLabel ?: "Video"}",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                } else if (post.type == PostType.CAROUSEL && post.mediaItems.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(BableRadii.pill))
                                            .background(Color.Black.copy(alpha = 0.54f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "1/${post.mediaItems.size}",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                        repeat(gridColumnCount - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Full-Screen Story Highlight Viewer Overlay
        viewingHighlight?.let { activeHighlight ->
            HighlightViewerOverlay(
                highlight = activeHighlight,
                isOwner = isCurrentUser,
                onEdit = {
                    viewingHighlight = null
                    editingHighlight = activeHighlight
                },
                onClose = { viewingHighlight = null },
            )
        }
    }

    // Quick Avatar Actions Bottom Sheet (when owner taps their circular profile avatar)
    if (showAvatarQuickSheet && isCurrentUser) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarQuickSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProfileAvatarMediaView(
                    being = user.being,
                    avatarMedia = user.avatarMedia,
                    size = 96.dp,
                    accentColor = effectiveAccent,
                    personalAtmosphere = true,
                    enableVideoPlayback = true,
                    allowVideoAutoplay = user.privacy.allowProfileVideoAutoplay,
                )
                Text(
                    text = "Profile Visual",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                )
                Text(
                    text = if (user.avatarMedia.activeVideoEnabled) {
                        "10-second muted profile video active"
                    } else if (user.avatarMedia.hasCustomPhoto) {
                        "Custom circular profile photo active"
                    } else {
                        "3D Digital Being active"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                )
                Spacer(Modifier.height(4.dp))
                BablePillButton(
                    text = "Change Photo or 10s Video",
                    filled = true,
                    onClick = {
                        showAvatarQuickSheet = false
                        onOpenEditBeing()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                BablePillButton(
                    text = "Customize 3D Digital Being",
                    filled = false,
                    onClick = {
                        showAvatarQuickSheet = false
                        showCustomizer = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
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

    // 3D Digital Being Customizer Sheet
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

    // Story Highlight Create / Edit Sheet
    if ((showCreateHighlight || editingHighlight != null) && isCurrentUser) {
        HighlightEditorSheet(
            existingHighlight = editingHighlight,
            allHighlights = user.highlights,
            availableSlides = availableHighlightSlides,
            availablePosts = userPosts,
            onDismiss = {
                showCreateHighlight = false
                editingHighlight = null
            },
            onSave = onSaveHighlight,
            onDelete = onDeleteHighlight,
            onReorder = onReorderHighlights,
        )
    }
}

@Composable
private fun ProfileStatColumn(value: String, label: String) {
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
private fun ProfileMediaTabButton(
    label: String,
    count: Int,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Column(
        modifier = modifier
            .bableInteractiveLight(
                glowColor = accentColor,
                pressedScale = 0.96f,
                restingGlowAlpha = if (selected) 0.14f else 0f,
                spread = 8.dp,
            )
            .clip(RoundedCornerShape(BableRadii.md))
            .background(if (selected) tokens.primarySoft.copy(alpha = 0.65f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) accentColor else tokens.textSecondary,
                maxLines = 1,
            )
            if (count > 0) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accentColor.copy(alpha = 0.85f) else tokens.textTertiary,
                )
            }
        }
        Box(
            modifier = Modifier
                .width(if (selected) 26.dp else 0.dp)
                .height(2.4.dp)
                .clip(CircleShape)
                .background(if (selected) accentColor else Color.Transparent),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BeingCustomizerSheet(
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
                personalAtmosphere = true,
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

/**
 * Expanded Post View with preserved tapped post context, progressive inline skeleton comments,
 * and smooth return to the underlying feed scroll position.
 */
@Composable
fun PostDetailOverlay(
    post: FeedPost,
    author: UserProfile,
    isOwnPost: Boolean = false,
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
    onDeletePost: () -> Unit = {},
    onReportPost: () -> Unit = {},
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
                        val postLink = BableDeepLinks.postUrl(post.id)
                        copyTextToClipboard(context, "Bable Post Link", postLink)
                        val snippet = post.caption.take(120)
                        val body = if (snippet.isNotBlank()) {
                            "${author.displayName} (@${author.username}): \"$snippet\"\n$postLink"
                        } else {
                            "View this moment on Bable: $postLink"
                        }
                        shareTextViaAndroid(context, "Share Bable Moment", body)
                    },
                    onToggleSave = onToggleSave,
                    onMoreOptions = {
                        if (isOwnPost) onDeletePost() else onReportPost()
                    },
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
