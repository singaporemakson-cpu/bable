package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DiscoverCategory
import com.example.data.model.FeedPost
import com.example.data.model.UserProfile
import com.example.data.network.ConnectivityBannerState
import com.example.data.network.NetworkSimulationProfile
import com.example.data.network.ProgressiveState
import com.example.ui.components.BableMediaView
import com.example.ui.components.BablePillButton
import com.example.ui.components.ConnectivityStatusPill
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.DiscoverGridSkeleton
import com.example.ui.components.NetworkErrorRetryCard
import com.example.ui.components.VerifiedBeingDot
import com.example.ui.components.formatCompactCount
import androidx.compose.ui.focus.onFocusChanged
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge
import com.example.ui.theme.rememberLuminousTextBrush
import kotlinx.coroutines.delay

@Composable
fun DiscoverScreen(
    currentUserId: String,
    users: Map<String, UserProfile>,
    posts: List<FeedPost>,
    discoverStage: ProgressiveState<Unit>,
    connectivityState: ConnectivityBannerState,
    devProfile: NetworkSimulationProfile,
    listState: LazyListState = rememberLazyListState(),
    onRetry: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenPost: (FeedPost) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val headingBrush = rememberLuminousTextBrush(accent = glow.discoverGlow)
    var searchQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(DiscoverCategory.ALL) }
    var isSearching by remember { mutableStateOf(false) }

    // Smooth debounced search shimmer when network simulation has latency
    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            isSearching = false
        } else if (devProfile != NetworkSimulationProfile.CACHED) {
            isSearching = true
            delay((devProfile.latencyMs / 2).coerceIn(120L, 480L))
            isSearching = false
        }
    }

    val suggestedBeings = remember(users, searchQuery, selectedCategory) {
        users.values
            .filter { it.id != currentUserId }
            .filter { user ->
                val matchesQuery = searchQuery.isBlank() ||
                    user.displayName.contains(searchQuery, ignoreCase = true) ||
                    user.username.contains(searchQuery, ignoreCase = true) ||
                    user.bio.contains(searchQuery, ignoreCase = true)
                val matchesCategory = selectedCategory == DiscoverCategory.ALL ||
                    selectedCategory in user.interests
                matchesQuery && matchesCategory
            }
    }

    val filteredPosts = remember(posts, users, searchQuery, selectedCategory) {
        posts.filter { post ->
            val author = users[post.authorId]
            val matchesQuery = searchQuery.isBlank() ||
                post.caption.contains(searchQuery, ignoreCase = true) ||
                (author?.displayName?.contains(searchQuery, ignoreCase = true) == true) ||
                (post.locationOrVibe?.contains(searchQuery, ignoreCase = true) == true)
            val matchesCategory = selectedCategory == DiscoverCategory.ALL || post.category == selectedCategory
            matchesQuery && matchesCategory
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(
                primaryTint = glow.discoverGlow,
                secondaryTint = glow.ambientPrimary,
                alphaScale = 1.0f,
            )
            .statusBarsPadding()
            .testTag("discover_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        // Stage 1: Layout header & search always immediately interactive
        item(key = "discover_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Discover",
                        style = MaterialTheme.typography.headlineMedium.copy(brush = headingBrush),
                    )
                    AnimatedVisibility(visible = connectivityState != ConnectivityBannerState.ONLINE) {
                        ConnectivityStatusPill(state = connectivityState)
                    }
                }
                val searchLit = searchFocused || searchQuery.isNotEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bableAmbientAura(
                            active = searchLit,
                            color = glow.discoverGlow,
                            spread = 10.dp,
                            alphaMultiplier = 0.70f,
                        )
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(tokens.surface)
                        .bableLuminousEdge(
                            cornerRadius = BableRadii.pill,
                            active = searchLit,
                            accentColor = glow.discoverGlow,
                        )
                        .border(
                            width = 1.dp,
                            color = if (searchLit) tokens.primary.copy(alpha = 0.55f) else tokens.border,
                            shape = RoundedCornerShape(BableRadii.pill),
                        )
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BableDimensionalIcon(
                        type = BableIconType.SEARCH,
                        size = 19.dp,
                        selected = searchLit,
                    )
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(tokens.primary),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { searchFocused = it.isFocused }
                            .testTag("discover_search_input"),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search beings, art, photography, music…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textTertiary,
                                )
                            }
                            inner()
                        },
                    )
                    if (searchQuery.isNotEmpty()) {
                        BableDimensionalIcon(
                            type = BableIconType.CLOSE,
                            size = 16.dp,
                            contentDescription = "Clear search",
                            modifier = Modifier.clickable { searchQuery = "" },
                        )
                    }
                }
            }
        }

        // Interest Category Pills
        item(key = "discover_categories") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(DiscoverCategory.entries) { category ->
                    val selected = category == selectedCategory
                    Box(
                        modifier = Modifier
                            .bableInteractiveLight(
                                glowColor = glow.discoverGlow,
                                pressedScale = 0.94f,
                                restingGlowAlpha = if (selected) 0.18f else 0f,
                                spread = 10.dp,
                            )
                            .testTag("category_${category.name.lowercase()}")
                            .clip(RoundedCornerShape(BableRadii.pill))
                            .background(if (selected) tokens.primary else tokens.surface)
                            .bableLuminousEdge(
                                cornerRadius = BableRadii.pill,
                                active = selected,
                                accentColor = if (selected) Color.White.copy(alpha = 0.55f) else glow.discoverGlow,
                            )
                            .border(
                                1.dp,
                                if (selected) tokens.primary else tokens.border,
                                RoundedCornerShape(BableRadii.pill),
                            )
                            .clickable { selectedCategory = category }
                            .padding(horizontal = 15.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) tokens.onPrimary else tokens.textSecondary,
                        )
                    }
                }
            }
        }

        // Stage 3 / 4 / 5 Progressive Content Area
        val showSkeleton = (discoverStage is ProgressiveState.Loading && discoverStage.cached == null) || isSearching
        val showError = discoverStage is ProgressiveState.Error && discoverStage.cached == null

        if (showError) {
            item(key = "discover_error") {
                NetworkErrorRetryCard(
                    message = (discoverStage as ProgressiveState.Error).message,
                    onRetry = onRetry,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        } else if (showSkeleton) {
            item(key = "discover_skeleton") {
                DiscoverGridSkeleton(modifier = Modifier.padding(top = 18.dp))
            }
        } else {
            if (suggestedBeings.isNotEmpty()) {
                item(key = "recommended_beings") {
                    Column(modifier = Modifier.padding(top = 18.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recommended Beings",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                            )
                            Text(
                                text = "${suggestedBeings.size} nearby",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textTertiary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(suggestedBeings, key = { it.id }) { beingUser ->
                                SuggestedBeingCard(
                                    user = beingUser,
                                    onOpenProfile = { onOpenProfile(beingUser.id) },
                                    onToggleFollow = { onToggleFollow(beingUser.id) },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "trending_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 22.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (selectedCategory == DiscoverCategory.ALL) "Trending Moments" else "${selectedCategory.label} Highlights",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = "${filteredPosts.size} posts",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary,
                    )
                }
            }

            if (filteredPosts.isEmpty()) {
                item(key = "discover_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No moments matched that vibe yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                        )
                    }
                }
            } else {
                val hero = filteredPosts.first()
                item(key = "hero_${hero.id}") {
                    DiscoverPostTile(
                        post = hero,
                        author = users[hero.authorId],
                        aspectRatio = 16f / 10f,
                        onClick = { onOpenPost(hero) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp),
                    )
                }

                val remainingPairs = filteredPosts.drop(1).chunked(2)
                items(remainingPairs.size, key = { "pair_$it" }) { idx ->
                    val pair = remainingPairs[idx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { post ->
                            DiscoverPostTile(
                                post = post,
                                author = users[post.authorId],
                                aspectRatio = 0.88f,
                                onClick = { onOpenPost(post) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestedBeingCard(
    user: UserProfile,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    val tokens = BableThemeTokens.colors
    Column(
        modifier = Modifier
            .width(152.dp)
            .bableInteractiveLight(
                glowColor = user.being.bodyColor,
                pressedScale = 0.96f,
                spread = 10.dp,
            )
            .clip(RoundedCornerShape(BableRadii.lg))
            .background(tokens.surface)
            .bableLuminousEdge(cornerRadius = BableRadii.lg)
            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
            .clickable(onClick = onOpenProfile)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DigitalBeingAvatar(
            being = user.being,
            size = 56.dp,
            showOnlineDot = user.isOnline,
            animateFloat = true,
            personalAtmosphere = true,
            contentDescription = user.displayName,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = user.displayName.substringBefore(" "),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user.isVerifiedBeing) VerifiedBeingDot()
        }
        Text(
            text = "@${user.username}",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = user.being.moodLabel,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.primary,
        )
        Spacer(Modifier.height(10.dp))
        BablePillButton(
            text = if (user.isFollowing) "Synced" else "Sync",
            filled = !user.isFollowing,
            onClick = onToggleFollow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("discover_follow_${user.id}"),
        )
    }
}

@Composable
private fun DiscoverPostTile(
    post: FeedPost,
    author: UserProfile?,
    aspectRatio: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val media = post.mediaItems.firstOrNull() ?: com.example.data.model.MediaSource.AmbientCanvas(
        startColorHex = 0xFFEDE7FFL,
        endColorHex = 0xFFD9C9FFL,
        accentText = post.caption.ifBlank { "Moment" }.take(80),
    )
    Box(
        modifier = modifier
            .bableInteractiveLight(
                glowColor = tokens.primary,
                pressedScale = 0.97f,
                spread = 10.dp,
            )
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(BableRadii.lg))
            .background(tokens.surfaceElevated)
            .bableLuminousEdge(cornerRadius = BableRadii.lg)
            .clickable(onClick = onClick),
    ) {
        BableMediaView(
            media = media,
            textTitle = post.textCardTitle,
            contentDescription = post.caption,
            filterTag = post.filterTag,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent, Color(0xA6141220)),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(BableRadii.pill))
                .background(Color(0x80181624))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = post.category.label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "@${author?.username ?: "bable"}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                BableDimensionalIcon(
                    type = BableIconType.LIKE,
                    size = 13.dp,
                    selected = true,
                    accentColor = Color.White,
                )
                Text(
                    text = formatCompactCount(post.likesCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }
    }
}
