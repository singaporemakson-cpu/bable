package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.migration.BableBackendProvider
import com.example.data.migration.BableMigrationReport
import com.example.data.migration.BableMigrationSnapshot
import com.example.data.model.NotificationGroup
import com.example.data.model.NotificationItem
import com.example.data.model.NotificationType
import com.example.data.model.UserProfile
import com.example.data.network.NetworkSimulationProfile
import com.example.data.network.ProgressiveState
import com.example.data.preferences.AppPreferences
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.BablePillButton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.NetworkErrorRetryCard
import com.example.ui.components.NotificationsListSkeleton
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.motion.bablePressScale
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.GlowIntensity
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    users: Map<String, UserProfile>,
    notificationsStage: ProgressiveState<Unit>,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onRespondFollowRequest: (notificationId: String, accept: Boolean) -> Unit,
    onRespondRelationshipRequest: (notificationId: String, accept: Boolean) -> Unit,
) {
    BackHandler(onBack = onBack)
    val tokens = BableThemeTokens.colors
    val todayItems = notifications.filter { it.group == NotificationGroup.TODAY }
    val earlierItems = notifications.filter { it.group == NotificationGroup.EARLIER }

    val unreadCount = notifications.count { !it.isRead }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 0.85f)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("notifications_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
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
                    text = "Activity",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary,
                )
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .bableAmbientAura(
                                active = true,
                                color = tokens.accentRose,
                                spread = 6.dp,
                                alphaMultiplier = 0.85f,
                            )
                            .clip(RoundedCornerShape(BableRadii.pill))
                            .background(tokens.accentRoseSoft)
                            .bableLuminousEdge(
                                cornerRadius = BableRadii.pill,
                                active = true,
                                accentColor = tokens.accentRose,
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "$unreadCount new",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentRose,
                        )
                    }
                }
            }
            Text(
                text = "Mark all read",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.primary,
                modifier = Modifier
                    .clickable(onClick = onMarkAllRead)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        HorizontalDivider(thickness = 0.8.dp, color = tokens.borderSubtle)

        AnimatedContent(
            targetState = notificationsStage,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            modifier = Modifier.fillMaxSize(),
            label = "notif_stage",
        ) { stage ->
            when {
                stage is ProgressiveState.Loading && stage.cached == null -> {
                    NotificationsListSkeleton()
                }
                stage is ProgressiveState.Error && stage.cached == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NetworkErrorRetryCard(message = stage.message, onRetry = onRetry)
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 12.dp),
                    ) {
                        if (todayItems.isNotEmpty()) {
                            item(key = "header_today") {
                                Text(
                                    text = NotificationGroup.TODAY.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                )
                            }
                            items(todayItems, key = { it.id }) { item ->
                                NotificationRow(
                                    item = item,
                                    actor = users[item.actorId],
                                    onOpenProfile = { onOpenProfile(item.actorId) },
                                    onRespondFollowRequest = onRespondFollowRequest,
                                    onRespondRelationshipRequest = onRespondRelationshipRequest,
                                )
                            }
                        }

                        if (earlierItems.isNotEmpty()) {
                            item(key = "header_earlier") {
                                Text(
                                    text = NotificationGroup.EARLIER.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                    modifier = Modifier
                                        .padding(horizontal = 18.dp)
                                        .padding(top = 16.dp, bottom = 8.dp),
                                )
                            }
                            items(earlierItems, key = { it.id }) { item ->
                                NotificationRow(
                                    item = item,
                                    actor = users[item.actorId],
                                    onOpenProfile = { onOpenProfile(item.actorId) },
                                    onRespondFollowRequest = onRespondFollowRequest,
                                    onRespondRelationshipRequest = onRespondRelationshipRequest,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    actor: UserProfile?,
    onOpenProfile: () -> Unit,
    onRespondFollowRequest: (String, Boolean) -> Unit,
    onRespondRelationshipRequest: (String, Boolean) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    val iconType = when (item.type) {
        NotificationType.LIKE -> BableIconType.LIKE
        NotificationType.COMMENT -> BableIconType.COMMENT
        NotificationType.FOLLOW, NotificationType.FOLLOW_REQUEST -> BableIconType.FOLLOW
        NotificationType.MENTION -> BableIconType.SPARKLE
        NotificationType.MESSAGE -> BableIconType.MESSAGES
        NotificationType.RELATIONSHIP_REQUEST, NotificationType.RELATIONSHIP_CONFIRMED -> BableIconType.LINK_HEART
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (!item.isRead) tokens.primarySoft.copy(alpha = 0.28f) else tokens.background)
            .clickable(onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box {
            if (actor != null) {
                DigitalBeingAvatar(being = actor.being, size = 44.dp)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(tokens.surface)
                    .border(1.dp, tokens.borderSubtle, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                BableDimensionalIcon(
                    type = iconType,
                    size = 12.dp,
                    selected = true,
                    accentColor = when (item.type) {
                        NotificationType.LIKE, NotificationType.RELATIONSHIP_REQUEST, NotificationType.RELATIONSHIP_CONFIRMED -> tokens.accentRose
                        else -> tokens.primary
                    },
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)) {
                        append(actor?.displayName ?: "Bable Being")
                        append(" ")
                    }
                    withStyle(SpanStyle(color = tokens.textPrimary)) {
                        append(item.message)
                    }
                    withStyle(SpanStyle(color = tokens.textTertiary)) {
                        append("  ")
                        append(item.timestampLabel)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
            )

            if ((item.type == NotificationType.FOLLOW_REQUEST || item.type == NotificationType.RELATIONSHIP_REQUEST) && !item.actionResolved) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BablePillButton(
                        text = if (item.type == NotificationType.RELATIONSHIP_REQUEST) "Confirm Link" else "Accept",
                        filled = true,
                        onClick = {
                            if (item.type == NotificationType.RELATIONSHIP_REQUEST) {
                                onRespondRelationshipRequest(item.id, true)
                            } else {
                                onRespondFollowRequest(item.id, true)
                            }
                        },
                    )
                    BablePillButton(
                        text = "Decline",
                        filled = false,
                        onClick = {
                            if (item.type == NotificationType.RELATIONSHIP_REQUEST) {
                                onRespondRelationshipRequest(item.id, false)
                            } else {
                                onRespondFollowRequest(item.id, false)
                            }
                        },
                    )
                }
            } else if (!item.actionOutcomeLabel.isNullOrBlank()) {
                Text(
                    text = item.actionOutcomeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentMint,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    currentUser: UserProfile? = null,
    preferences: AppPreferences,
    devNetworkProfile: NetworkSimulationProfile,
    activeBackend: BableBackendProvider = BableBackendProvider.FIREBASE_FIRESTORE,
    isMigrationBusy: Boolean = false,
    lastMigrationReport: BableMigrationReport? = null,
    onBack: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectGlowIntensity: (GlowIntensity) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onTogglePushAlerts: (Boolean) -> Unit,
    onSelectDevProfile: (NetworkSimulationProfile) -> Unit,
    onClearDevCaches: () -> Unit,
    onExportMigrationSnapshot: (onReady: (json: String, report: BableMigrationReport) -> Unit) -> Unit = {},
    onImportMigrationSnapshot: (rawJson: String) -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var devLabExpanded by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var localMigrationNotice by remember { mutableStateOf<String?>(null) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && !json.isNullOrBlank()) {
            localMigrationNotice = "Saving snapshot file…"
            coroutineScope.launch {
                val writeRes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open destination file")
                    }
                }
                localMigrationNotice = if (writeRes.isSuccess) {
                    "Snapshot file saved successfully. Keep this JSON file to migrate to any future database."
                } else {
                    "Could not write snapshot file: ${writeRes.exceptionOrNull()?.message ?: "unknown error"}"
                }
            }
        }
    }

    val importDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            localMigrationNotice = "Reading snapshot file…"
            coroutineScope.launch {
                val readRes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            ?: error("Could not open snapshot file")
                    }
                }
                readRes.onSuccess { rawJson ->
                    localMigrationNotice = null
                    onImportMigrationSnapshot(rawJson)
                }.onFailure { err ->
                    localMigrationNotice = "Could not read file: ${err.message ?: "invalid selection"}"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 0.85f)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("settings_screen"),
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
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary,
            )
        }
        HorizontalDivider(thickness = 0.8.dp, color = tokens.borderSubtle)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Theme & Ambient Illumination Switcher
            item(key = "theme_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.lg))
                        .background(tokens.surface)
                        .bableLuminousEdge(cornerRadius = BableRadii.lg)
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = "Choose how Bable's luminous light and midnight cosmic dark themes adapt to your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = preferences.themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .bableInteractiveLight(
                                        glowColor = tokens.primary,
                                        pressedScale = 0.95f,
                                        restingGlowAlpha = if (selected) 0.16f else 0f,
                                        spread = 10.dp,
                                    )
                                    .testTag("theme_mode_${mode.name.lowercase()}")
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (selected) tokens.primary else tokens.surfaceElevated)
                                    .border(
                                        1.dp,
                                        if (selected) tokens.primary else tokens.borderSubtle,
                                        RoundedCornerShape(BableRadii.pill),
                                    )
                                    .clickable { onSelectTheme(mode) }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) tokens.onPrimary else tokens.textPrimary,
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.6.dp, color = tokens.borderSubtle)

                    Text(
                        text = "Ambient Illumination",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = "Tune the softness of Bable's contextual cosmic glow across icons, buttons, and avatars.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlowIntensity.entries.forEach { tier ->
                            val selected = preferences.glowIntensity == tier
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .bableInteractiveLight(
                                        glowColor = tokens.primary,
                                        pressedScale = 0.95f,
                                        restingGlowAlpha = if (selected) 0.16f else 0f,
                                        spread = 10.dp,
                                    )
                                    .testTag("glow_tier_${tier.name.lowercase()}")
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (selected) tokens.primarySoft else tokens.surfaceElevated)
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
                                    .clickable { onSelectGlowIntensity(tier) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tier.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) tokens.primary else tokens.textPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // Experience & Privacy Controls
            item(key = "controls_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.lg))
                        .background(tokens.surface)
                        .bableLuminousEdge(cornerRadius = BableRadii.lg)
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Android Experience",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    SettingToggleRow(
                        title = "Tactile Haptics",
                        subtitle = "Subtle spring vibration on likes, pulses, and avatar taps",
                        checked = preferences.hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                    )
                    HorizontalDivider(thickness = 0.6.dp, color = tokens.borderSubtle)
                    SettingToggleRow(
                        title = "Push Notification Architecture",
                        subtitle = "Alerts for messages, synced beings, and mutual links",
                        checked = preferences.pushAlertsEnabled,
                        onCheckedChange = onTogglePushAlerts,
                    )
                }
            }

            // Development-Only Loading Simulation Lab (strictly excluded from release builds)
            if (BuildConfig.DEBUG) {
                item(key = "dev_loading_simulation") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(BableRadii.lg))
                            .background(tokens.surface)
                            .border(1.dp, tokens.primary.copy(alpha = 0.28f), RoundedCornerShape(BableRadii.lg))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { devLabExpanded = !devLabExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "DEV · Network & Loading Lab",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.primary,
                                )
                                Text(
                                    text = "Active: ${devNetworkProfile.label} (${devNetworkProfile.description})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                )
                            }
                            Text(
                                text = if (devLabExpanded) "Hide" else "Configure",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.primary,
                            )
                        }

                        AnimatedVisibility(visible = devLabExpanded) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 6.dp),
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    NetworkSimulationProfile.entries.forEach { profile ->
                                        val selected = profile == devNetworkProfile
                                        Box(
                                            modifier = Modifier
                                                .bablePressScale(0.95f)
                                                .testTag("dev_net_${profile.name.lowercase()}")
                                                .clip(RoundedCornerShape(BableRadii.pill))
                                                .background(if (selected) tokens.primary else tokens.surfaceElevated)
                                                .border(
                                                    1.dp,
                                                    if (selected) tokens.primary else tokens.borderSubtle,
                                                    RoundedCornerShape(BableRadii.pill),
                                                )
                                                .clickable { onSelectDevProfile(profile) }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = profile.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) tokens.onPrimary else tokens.textPrimary,
                                            )
                                        }
                                    }
                                }
                                BablePillButton(
                                    text = "Clear In-Memory Caches (Re-test Skeletons)",
                                    filled = false,
                                    onClick = onClearDevCaches,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            // Data Portability & Future Database Migration
            item(key = "data_migration_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.lg))
                        .background(tokens.surface)
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
                        .padding(16.dp)
                        .testTag("data_migration_card"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Data Migration & Portability",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(tokens.primarySoft)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "Schema v${BableMigrationSnapshot.CURRENT_SCHEMA_VERSION}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.primary,
                            )
                        }
                    }

                    Text(
                        text = "Active database: ${activeBackend.displayName}. Bable uses a database-agnostic repository layer so you can export all profiles, posts, comments, pulses, messages, and drafts as portable JSON and migrate cleanly to another database (PostgreSQL, Supabase, or a custom cloud cluster) as Bable scales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BablePillButton(
                            text = if (isMigrationBusy) "Working…" else "Export Snapshot",
                            filled = true,
                            enabled = !isMigrationBusy,
                            onClick = {
                                localMigrationNotice = null
                                onExportMigrationSnapshot { json, _ ->
                                    pendingExportJson = json
                                    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                                        .format(java.util.Date())
                                    exportDocLauncher.launch("bable-migration-$stamp.json")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("migration_export_button"),
                        )
                        BablePillButton(
                            text = "Import Snapshot",
                            filled = false,
                            enabled = !isMigrationBusy,
                            onClick = {
                                importDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("migration_import_button"),
                        )
                    }

                    val statusText = localMigrationNotice ?: lastMigrationReport?.details
                    if (!statusText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(BableRadii.md))
                                .background(tokens.surfaceElevated)
                                .border(1.dp, tokens.primary.copy(alpha = 0.28f), RoundedCornerShape(BableRadii.md))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                            )
                        }
                    }
                }
            }

            // Account & Real-Time Cloud Session
            item(key = "account_session") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.lg))
                        .background(tokens.surface)
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Bable Account",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = if (currentUser != null) {
                            "Signed in as ${currentUser.displayName} (@${currentUser.username}) · Synced live with Firebase Cloud Firestore."
                        } else {
                            "Synced live with Firebase Cloud Firestore."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                    // Intentionally clean, non-glowing destructive button per Bable glow restraint guidelines
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                            .clip(RoundedCornerShape(BableRadii.pill))
                            .background(tokens.surfaceElevated)
                            .border(1.dp, tokens.accentRose.copy(alpha = 0.55f), RoundedCornerShape(BableRadii.pill))
                            .clickable { showSignOutConfirm = true }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Sign Out",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.accentRose,
                        )
                    }
                }
            }

            // About Card
            item(key = "about_bable") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.lg))
                        .background(tokens.surfaceElevated)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BableBrandMark(showTagline = true)
                    Text(
                        text = "Version 1.0 · Real-time Digital Being Social Network powered by Firebase Authentication and Cloud Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = tokens.surface,
            title = {
                Text(
                    text = "Sign out of Bable?",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                )
            },
            text = {
                Text(
                    text = "Your profile, moments, and messages stay safely synced in Cloud Firestore until you sign back in.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text("Sign Out", color = tokens.accentRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary),
        )
    }
}
