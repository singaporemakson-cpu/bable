package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.FeedPost
import com.example.data.model.ProfileAtmosphere
import com.example.data.model.ProfileAvatarMedia
import com.example.data.model.ProfileBackgroundStyle
import com.example.data.model.ProfileCustomization
import com.example.data.model.ProfileGridColumns
import com.example.data.model.ProfilePrivacySettings
import com.example.data.model.PulseSlide
import com.example.data.model.RelationshipInfo
import com.example.data.model.RelationshipStatusType
import com.example.data.model.StoryHighlight
import com.example.data.model.UserProfile
import com.example.media.ProfileMediaProcessor
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.BablePillButton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.HighlightCoverCircle
import com.example.ui.components.HighlightEditorSheet
import com.example.ui.components.PhotoCropEditorDialog
import com.example.ui.components.ProfileAvatarMediaView
import com.example.ui.components.ProfileVideoTrimmerDialog
import com.example.ui.components.RelationshipPill
import com.example.ui.components.VerifiedBeingDot
import com.example.ui.components.formatCompactCount
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableLuminousEdge
import com.example.ui.theme.rememberLuminousTextBrush

private enum class PendingCameraAction { PHOTO, VIDEO }

/**
 * Dedicated full-screen Edit Being experience with live profile preview, photo cropping,
 * strict 10-second muted profile video trimming/cover selection, atmosphere customization,
 * bio & identity validation, relationship linking, highlights management, and privacy controls.
 */
@Composable
fun EditBeingScreen(
    user: UserProfile,
    otherUsers: List<UserProfile>,
    availableSlides: List<PulseSlide>,
    userPosts: List<FeedPost>,
    onBack: () -> Unit,
    onSaveFullProfile: (
        displayName: String,
        username: String,
        pronouns: String,
        bio: String,
        website: String,
        avatarMedia: ProfileAvatarMedia,
        customization: ProfileCustomization,
        privacy: ProfilePrivacySettings,
        relationship: RelationshipInfo,
        pendingMutualPartnerId: String?,
        pendingMutualStatus: RelationshipStatusType?,
    ) -> Unit,
    onUpdateBeing: (DigitalBeingConfig) -> Unit,
    onSaveHighlight: (StoryHighlight) -> Unit,
    onDeleteHighlight: (String) -> Unit,
    onReorderHighlights: (List<String>) -> Unit,
) {
    BackHandler(onBack = onBack)

    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val headingBrush = rememberLuminousTextBrush(accent = tokens.primary)

    // Editable draft states
    var displayName by remember(user.id) { mutableStateOf(user.displayName) }
    var username by remember(user.id) { mutableStateOf(user.username) }
    var pronouns by remember(user.id) { mutableStateOf(user.pronouns) }
    var bio by remember(user.id) { mutableStateOf(user.bio) }
    var website by remember(user.id) { mutableStateOf(user.website) }
    var avatarMedia by remember(user.id) { mutableStateOf(user.avatarMedia) }
    var customization by remember(user.id) { mutableStateOf(user.customization) }
    var privacy by remember(user.id) { mutableStateOf(user.privacy) }

    var statusType by remember(user.id) { mutableStateOf(user.relationship.statusType) }
    var customStatus by remember(user.id) { mutableStateOf(user.relationship.customStatus) }
    var relationshipPublic by remember(user.id) { mutableStateOf(user.relationship.isPublic) }
    var selectedPartnerId by remember(user.id) { mutableStateOf(user.relationship.linkedUserId) }

    // Media editor overlays
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingVideoUri by remember { mutableStateOf<Uri?>(null) }
    var cameraErrorMessage by remember { mutableStateOf<String?>(null) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraAction by remember { mutableStateOf<PendingCameraAction?>(null) }

    // Sub-sheets
    var showBeingStudio by remember { mutableStateOf(false) }
    var editingHighlight by remember { mutableStateOf<StoryHighlight?>(null) }
    var showCreateHighlight by remember { mutableStateOf(false) }

    // Validation
    val takenUsernames = remember(otherUsers) { otherUsers.map { it.username.lowercase() }.toSet() }
    val displayNameError = ProfileMediaProcessor.validateDisplayName(displayName)
    val usernameError = ProfileMediaProcessor.validateUsername(username, takenUsernames, user.username)
    val pronounsError = ProfileMediaProcessor.validatePronouns(pronouns)
    val bioError = ProfileMediaProcessor.validateBio(bio)
    val websiteError = ProfileMediaProcessor.validateWebsite(website)
    val hasValidationError = displayNameError != null || usernameError != null ||
        pronounsError != null || bioError != null || websiteError != null

    // Zero-permission Android Photo Picker (Images)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            cameraErrorMessage = null
            pendingCropUri = uri
        }
    }

    // Zero-permission Android Photo Picker (Videos)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            cameraErrorMessage = null
            pendingVideoUri = uri
        }
    }

    // Native Camera Photo Capture via FileProvider
    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            cameraErrorMessage = null
            pendingCropUri = uri
        }
    }

    // Native Camera Video Capture (10-second hardware duration limit)
    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: pendingCaptureUri
            if (uri != null) {
                cameraErrorMessage = null
                pendingVideoUri = uri
            }
        }
    }

    fun launchCameraPhoto() {
        runCatching {
            val (uri, _) = ProfileMediaProcessor.createTempCaptureUri(context, isVideo = false)
            pendingCaptureUri = uri
            takePhotoLauncher.launch(uri)
        }.onFailure {
            cameraErrorMessage = "Camera is unavailable on this device."
        }
    }

    fun launchCameraVideo() {
        runCatching {
            val (uri, _) = ProfileMediaProcessor.createTempCaptureUri(context, isVideo = true)
            pendingCaptureUri = uri
            val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                putExtra(MediaStore.EXTRA_DURATION_LIMIT, 10)
                putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            captureVideoLauncher.launch(intent)
        }.onFailure {
            cameraErrorMessage = "Video capture is unavailable on this device."
        }
    }

    // Runtime CAMERA permission request (strictly on-demand!)
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingCameraAction
        pendingCameraAction = null
        if (granted) {
            when (action) {
                PendingCameraAction.PHOTO -> launchCameraPhoto()
                PendingCameraAction.VIDEO -> launchCameraVideo()
                null -> Unit
            }
        } else {
            cameraErrorMessage = "Camera permission is needed to capture a photo or video. You can still pick from your gallery."
        }
    }

    fun requestCameraFor(action: PendingCameraAction) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (action == PendingCameraAction.PHOTO) launchCameraPhoto() else launchCameraVideo()
        } else {
            pendingCameraAction = action
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val effectiveAccent = customization.customAccentColor ?: tokens.primary
    val previewRelationship = user.relationship.copy(
        statusType = statusType,
        customStatus = customStatus,
        isPublic = relationshipPublic,
    )

    val atmospherePrimary = if (tokens.isDark) {
        Color(customization.atmosphere.darkPrimaryHex)
    } else {
        Color(customization.atmosphere.lightPrimaryHex)
    }
    val atmosphereSecondary = if (tokens.isDark) {
        Color(customization.atmosphere.darkSecondaryHex)
    } else {
        Color(customization.atmosphere.lightSecondaryHex)
    }

    val curatedAccentSwatches = listOf(
        null to "Default",
        0xFF8B74F9L to "Lavender",
        0xFF5FA5E6L to "Sky",
        0xFF52B896L to "Mint",
        0xFFE47B9BL to "Rose",
        0xFFD99A4EL to "Amber",
    )

    val pronounPresets = listOf("she/her", "he/him", "they/them", "she/they", "he/they")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(
                primaryTint = atmospherePrimary,
                secondaryTint = atmosphereSecondary,
                alphaScale = customization.backgroundStyle.alphaScale,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("edit_being_screen"),
    ) {
        // Sticky Header with Cancel & Luminous Save
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BableIconCircleButton(
                    icon = BableIconType.CLOSE,
                    contentDescription = "Cancel editing profile",
                    onClick = onBack,
                    modifier = Modifier.testTag("edit_being_cancel_button"),
                )
                Text(
                    text = "Edit Being",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        brush = headingBrush,
                    ),
                )
            }

            BablePillButton(
                text = "Save",
                filled = true,
                enabled = !hasValidationError,
                onClick = {
                    val shouldLink = statusType in setOf(
                        RelationshipStatusType.IN_A_RELATIONSHIP,
                        RelationshipStatusType.ENGAGED,
                        RelationshipStatusType.MARRIED,
                    )
                    val partnerChanged = selectedPartnerId != null && selectedPartnerId != user.relationship.linkedUserId
                    val finalRelationship = user.relationship.copy(
                        statusType = statusType,
                        customStatus = customStatus.trim(),
                        isPublic = relationshipPublic,
                        linkedUserId = if (shouldLink) user.relationship.linkedUserId else null,
                        linkedUsername = if (shouldLink) user.relationship.linkedUsername else null,
                        linkedDisplayName = if (shouldLink) user.relationship.linkedDisplayName else null,
                        isMutuallyConfirmed = if (shouldLink) user.relationship.isMutuallyConfirmed else false,
                    )
                    onSaveFullProfile(
                        displayName,
                        username,
                        pronouns,
                        bio,
                        website,
                        avatarMedia,
                        customization,
                        privacy,
                        finalRelationship,
                        if (shouldLink && partnerChanged) selectedPartnerId else null,
                        if (shouldLink && partnerChanged) statusType else null,
                    )
                    onBack()
                },
                modifier = Modifier.testTag("edit_being_save_button"),
            )
        }

        HorizontalDivider(thickness = 0.7.dp, color = tokens.borderSubtle)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. LIVE PROFILE PREVIEW CARD
            item(key = "live_preview") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.xl))
                        .background(tokens.surface)
                        .bableCosmicBackdrop(
                            primaryTint = atmospherePrimary,
                            secondaryTint = atmosphereSecondary,
                            alphaScale = customization.backgroundStyle.alphaScale,
                        )
                        .bableLuminousEdge(
                            cornerRadius = BableRadii.xl,
                            active = true,
                            accentColor = effectiveAccent,
                        )
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.xl))
                        .padding(16.dp)
                        .testTag("edit_being_live_preview"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "LIVE PROFILE PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = effectiveAccent,
                        )
                        Text(
                            text = "${customization.atmosphere.label} · ${customization.backgroundStyle.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ProfileAvatarMediaView(
                            being = user.being,
                            avatarMedia = avatarMedia,
                            size = 76.dp,
                            accentColor = effectiveAccent,
                            showOnlineDot = user.isOnline,
                            personalAtmosphere = true,
                            enableVideoPlayback = true,
                            allowVideoAutoplay = privacy.allowProfileVideoAutoplay,
                            contentDescription = "Live profile avatar preview",
                        )

                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            PreviewMiniStat("Posts", formatCompactCount(userPosts.size.coerceAtLeast(user.postsCount)))
                            PreviewMiniStat("Followers", formatCompactCount(user.followersCount))
                            PreviewMiniStat("Following", formatCompactCount(user.followingCount))
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = displayName.ifBlank { user.displayName },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (user.isVerifiedBeing) VerifiedBeingDot()
                            if (pronouns.isNotBlank()) {
                                Text(
                                    text = pronouns.trim(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary,
                                )
                            }
                        }
                        Text(
                            text = "@${username.trim().lowercase().ifBlank { user.username }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                        )
                        if (bio.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = bio,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                            )
                        }
                        if (website.isNotBlank() && websiteError == null) {
                            Text(
                                text = ProfileMediaProcessor.displayWebsiteLabel(website),
                                style = MaterialTheme.typography.labelMedium,
                                color = effectiveAccent,
                            )
                        }
                    }

                    RelationshipPill(
                        relationship = previewRelationship,
                        isOwner = true,
                    )
                }
            }

            // 2. PROFILE PICTURE & 10-SECOND PROFILE VIDEO
            item(key = "avatar_media_section") {
                EditSectionCard(
                    title = "Profile Picture & 10s Video",
                    subtitle = "Use a photo, a muted 10-second video loop, or your 3D Digital Being.",
                ) {
                    if (cameraErrorMessage != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(BableRadii.md))
                                .background(tokens.accentRoseSoft)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = cameraErrorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.accentRose,
                            )
                        }
                    }

                    // Photo controls
                    Text("Profile Picture", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BablePillButton(
                            text = "Gallery Photo",
                            filled = false,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("pick_avatar_photo_button"),
                        )
                        BablePillButton(
                            text = "Take Photo",
                            filled = false,
                            onClick = { requestCameraFor(PendingCameraAction.PHOTO) },
                            modifier = Modifier.weight(1f).testTag("take_avatar_photo_button"),
                        )
                    }

                    if (avatarMedia.hasCustomPhoto) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BablePillButton(
                                text = "Adjust Crop",
                                filled = false,
                                onClick = {
                                    avatarMedia.photoUri?.let { pendingCropUri = Uri.parse(it) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BablePillButton(
                                text = "Remove Photo",
                                filled = false,
                                destructive = true,
                                onClick = {
                                    avatarMedia = avatarMedia.copy(photoUri = null)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.7.dp, color = tokens.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))

                    // 10-Second Profile Video controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("10-Second Profile Video", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                            Text(
                                text = if (avatarMedia.hasProfileVideo) {
                                    "Active clip: ${String.format("%.1fs", avatarMedia.videoDurationMs / 1000f)} · Muted"
                                } else {
                                    "Strictly capped at 10s · Plays muted in profile avatar only"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textTertiary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BablePillButton(
                            text = if (avatarMedia.hasProfileVideo) "Replace Video" else "Gallery Video",
                            filled = false,
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("pick_avatar_video_button"),
                        )
                        BablePillButton(
                            text = "Record ≤10s",
                            filled = false,
                            onClick = { requestCameraFor(PendingCameraAction.VIDEO) },
                            modifier = Modifier.weight(1f).testTag("record_avatar_video_button"),
                        )
                    }

                    if (avatarMedia.hasProfileVideo) {
                        EditToggleRow(
                            title = "Use Profile Video as Avatar",
                            subtitle = "Turn off to show your static photo or 3D Digital Being instead",
                            checked = avatarMedia.preferVideoAvatar,
                            onCheckedChange = { avatarMedia = avatarMedia.copy(preferVideoAvatar = it) },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BablePillButton(
                                text = "Trim / Cover",
                                filled = false,
                                onClick = {
                                    avatarMedia.videoUri?.let { pendingVideoUri = Uri.parse(it) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BablePillButton(
                                text = "Remove Video",
                                filled = false,
                                destructive = true,
                                onClick = {
                                    avatarMedia = avatarMedia.copy(
                                        videoUri = null,
                                        videoCoverUri = null,
                                        videoDurationMs = 0L,
                                        preferVideoAvatar = false,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.7.dp, color = tokens.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))

                    // Digital Being Fallback Studio shortcut
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(BableRadii.md))
                            .background(tokens.surfaceElevated)
                            .clickable { showBeingStudio = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DigitalBeingAvatar(being = user.being, size = 38.dp)
                            Column {
                                Text("3D Digital Being Identity", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                                Text("Shell tone, accessory, expression & mood", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                            }
                        }
                        Text("Open →", style = MaterialTheme.typography.labelMedium, color = effectiveAccent)
                    }
                }
            }

            // 3. IDENTITY & BIO
            item(key = "identity_bio_section") {
                EditSectionCard(
                    title = "Identity & Bio",
                    subtitle = "Shown directly beneath your profile statistics row.",
                ) {
                    ValidatedEditField(
                        label = "Display Name",
                        value = displayName,
                        onValueChange = { if (it.length <= ProfileMediaProcessor.MAX_DISPLAY_NAME_CHARS) displayName = it },
                        counter = "${displayName.length}/${ProfileMediaProcessor.MAX_DISPLAY_NAME_CHARS}",
                        error = displayNameError,
                        placeholder = "Your name on Bable",
                        testTag = "edit_display_name_input",
                    )

                    ValidatedEditField(
                        label = "Username",
                        value = username,
                        onValueChange = { next ->
                            if (next.length <= ProfileMediaProcessor.MAX_USERNAME_CHARS) {
                                username = next.replace(" ", "").lowercase()
                            }
                        },
                        counter = "${username.length}/${ProfileMediaProcessor.MAX_USERNAME_CHARS}",
                        error = usernameError,
                        placeholder = "your.handle",
                        prefix = "@",
                        testTag = "edit_username_input",
                    )

                    ValidatedEditField(
                        label = "Pronouns (Optional)",
                        value = pronouns,
                        onValueChange = { if (it.length <= ProfileMediaProcessor.MAX_PRONOUNS_CHARS) pronouns = it },
                        counter = "${pronouns.length}/${ProfileMediaProcessor.MAX_PRONOUNS_CHARS}",
                        error = pronounsError,
                        placeholder = "e.g. she/her, they/them",
                        testTag = "edit_pronouns_input",
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(pronounPresets) { preset ->
                            val picked = pronouns.equals(preset, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (picked) tokens.primarySoft else tokens.surfaceElevated)
                                    .border(1.dp, if (picked) effectiveAccent else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                    .clickable { pronouns = if (picked) "" else preset }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            ) {
                                Text(preset, style = MaterialTheme.typography.labelSmall, color = if (picked) effectiveAccent else tokens.textSecondary)
                            }
                        }
                    }

                    ValidatedEditField(
                        label = "Bio (supports line breaks)",
                        value = bio,
                        onValueChange = { if (it.length <= ProfileMediaProcessor.MAX_BIO_CHARS) bio = it },
                        counter = "${bio.length}/${ProfileMediaProcessor.MAX_BIO_CHARS}",
                        error = bioError,
                        placeholder = "Share what you're syncing with…",
                        singleLine = false,
                        minHeightDp = 82,
                        testTag = "edit_bio_input",
                    )

                    ValidatedEditField(
                        label = "Website / Link (Optional)",
                        value = website,
                        onValueChange = { if (it.length <= ProfileMediaProcessor.MAX_WEBSITE_CHARS) website = it },
                        error = websiteError,
                        placeholder = "yourportfolio.design",
                        testTag = "edit_website_input",
                    )
                }
            }

            // 4. RELATIONSHIP STATUS
            item(key = "relationship_section") {
                EditSectionCard(
                    title = "Relationship Status",
                    subtitle = "Optional and privacy-controlled. Partner links require mutual confirmation.",
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RelationshipStatusType.entries) { type ->
                            val active = type == statusType
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                    .border(1.dp, if (active) effectiveAccent else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                    .clickable { statusType = type }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) effectiveAccent else tokens.textSecondary,
                                )
                            }
                        }
                    }

                    if (statusType == RelationshipStatusType.CUSTOM) {
                        ValidatedEditField(
                            label = "Custom Status",
                            value = customStatus,
                            onValueChange = { if (it.length <= 40) customStatus = it },
                            placeholder = "e.g. Synced with studio projects",
                        )
                    }

                    EditToggleRow(
                        title = "Show Relationship Status on Profile",
                        subtitle = "Turn off to keep your relationship status completely private",
                        checked = relationshipPublic,
                        onCheckedChange = { relationshipPublic = it },
                    )

                    if (statusType in setOf(
                            RelationshipStatusType.IN_A_RELATIONSHIP,
                            RelationshipStatusType.ENGAGED,
                            RelationshipStatusType.MARRIED,
                        )
                    ) {
                        Text(
                            text = "Connect with a Bable user (mutual confirmation required)",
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
                                        .border(1.dp, if (picked) effectiveAccent else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                        .clickable { selectedPartnerId = if (picked) null else candidate.id }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DigitalBeingAvatar(being = candidate.being, size = 24.dp)
                                    Text(
                                        text = "@${candidate.username}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (picked) effectiveAccent else tokens.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. PROFILE ATMOSPHERE, ACCENT & LAYOUT PREFERENCES
            item(key = "atmosphere_section") {
                EditSectionCard(
                    title = "Profile Atmosphere & Layout",
                    subtitle = "Subtle restrained cosmic lighting calibrated for readability in Light & Dark modes.",
                ) {
                    Text("Header Atmosphere", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(ProfileAtmosphere.entries) { atm ->
                            val selected = customization.atmosphere == atm
                            Column(
                                modifier = Modifier
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(BableRadii.md))
                                    .background(if (selected) tokens.primarySoft else tokens.surfaceElevated)
                                    .border(
                                        width = if (selected) 1.8.dp else 1.dp,
                                        color = if (selected) effectiveAccent else tokens.borderSubtle,
                                        shape = RoundedCornerShape(BableRadii.md),
                                    )
                                    .clickable { customization = customization.copy(atmosphere = atm) }
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(atm.swatchHex))
                                        .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                                )
                                Text(
                                    text = atm.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) effectiveAccent else tokens.textPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Text("Background Style", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileBackgroundStyle.entries.forEach { bgStyle ->
                            val active = customization.backgroundStyle == bgStyle
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                    .border(1.dp, if (active) effectiveAccent else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                    .clickable { customization = customization.copy(backgroundStyle = bgStyle) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = bgStyle.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) effectiveAccent else tokens.textSecondary,
                                )
                            }
                        }
                    }

                    Text("Profile Accent Color", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        curatedAccentSwatches.forEach { (hex, label) ->
                            val active = customization.accentColorHex == hex
                            val swatchColor = hex?.let { Color(it) } ?: tokens.primary
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable {
                                    customization = customization.copy(accentColorHex = hex)
                                },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (active) 2.6.dp else 1.dp,
                                            color = if (active) tokens.textPrimary else tokens.border,
                                            shape = CircleShape,
                                        ),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) tokens.textPrimary else tokens.textTertiary,
                                )
                            }
                        }
                    }

                    Text("Profile Grid Density", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileGridColumns.entries.forEach { cols ->
                            val active = customization.gridColumns == cols
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                    .border(1.dp, if (active) effectiveAccent else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                    .clickable { customization = customization.copy(gridColumns = cols) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = cols.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) effectiveAccent else tokens.textSecondary,
                                )
                            }
                        }
                    }

                    EditToggleRow(
                        title = "Show Sync Mood Pill",
                        subtitle = "Display your Digital Being mood beside your name",
                        checked = customization.showMoodChip,
                        onCheckedChange = { customization = customization.copy(showMoodChip = it) },
                    )
                    EditToggleRow(
                        title = "Show Story Highlights Row",
                        subtitle = "Display curated highlight circles above your posts grid",
                        checked = customization.showHighlightsRow,
                        onCheckedChange = { customization = customization.copy(showHighlightsRow = it) },
                    )
                }
            }

            // 6. STORY HIGHLIGHTS COVERS & MANAGEMENT
            item(key = "highlights_manage_section") {
                EditSectionCard(
                    title = "Story Highlights",
                    subtitle = "Tap any highlight to customize its cover, stories, or order.",
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        item(key = "add_hl_btn") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.clickable { showCreateHighlight = true },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(tokens.surfaceElevated)
                                        .border(1.4.dp, effectiveAccent.copy(alpha = 0.6f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("+", style = MaterialTheme.typography.titleLarge, color = effectiveAccent)
                                }
                                Text("New", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                        }
                        items(user.highlights, key = { it.id }) { hl ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .width(64.dp)
                                    .clickable { editingHighlight = hl },
                            ) {
                                HighlightCoverCircle(highlight = hl, size = 58.dp)
                                Text(
                                    text = hl.title,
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

            // 7. PROFILE PRIVACY OPTIONS
            item(key = "privacy_section") {
                EditSectionCard(
                    title = "Profile Privacy",
                    subtitle = "Control what other Bable beings can see on your profile.",
                ) {
                    EditToggleRow(
                        title = "Private Being Account",
                        subtitle = "Require sync approval before others see your moments",
                        checked = privacy.isPrivateAccount,
                        onCheckedChange = { privacy = privacy.copy(isPrivateAccount = it) },
                    )
                    EditToggleRow(
                        title = "Show Pronouns Publicly",
                        subtitle = "Display pronouns beside your display name",
                        checked = privacy.showPronounsPublicly,
                        onCheckedChange = { privacy = privacy.copy(showPronounsPublicly = it) },
                    )
                    EditToggleRow(
                        title = "Show Website Link Publicly",
                        subtitle = "Allow visitors to open your external link",
                        checked = privacy.showWebsitePublicly,
                        onCheckedChange = { privacy = privacy.copy(showWebsitePublicly = it) },
                    )
                    EditToggleRow(
                        title = "Show Tagged Posts Tab",
                        subtitle = "Let others browse moments you are tagged in",
                        checked = privacy.showTaggedPostsPublicly,
                        onCheckedChange = { privacy = privacy.copy(showTaggedPostsPublicly = it) },
                    )
                    EditToggleRow(
                        title = "Play Profile Video (Muted)",
                        subtitle = "Allow subtle muted playback in your profile avatar only",
                        checked = privacy.allowProfileVideoAutoplay,
                        onCheckedChange = { privacy = privacy.copy(allowProfileVideoAutoplay = it) },
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }

    // Photo Crop & Position Editor Dialog
    pendingCropUri?.let { uri ->
        PhotoCropEditorDialog(
            sourceUri = uri,
            onDismiss = { pendingCropUri = null },
            onCropped = { savedUri ->
                avatarMedia = avatarMedia.copy(
                    photoUri = savedUri,
                    preferVideoAvatar = false,
                )
                pendingCropUri = null
            },
        )
    }

    // 10-Second Profile Video Trimmer & Cover Picker Dialog
    pendingVideoUri?.let { uri ->
        ProfileVideoTrimmerDialog(
            sourceUri = uri,
            onDismiss = { pendingVideoUri = null },
            onTrimmed = { trimmed ->
                avatarMedia = avatarMedia.copy(
                    videoUri = trimmed.videoUri,
                    videoCoverUri = trimmed.coverUri ?: avatarMedia.videoCoverUri,
                    videoDurationMs = trimmed.durationMs,
                    videoTrimStartMs = trimmed.trimStartMs,
                    videoTrimEndMs = trimmed.trimEndMs,
                    preferVideoAvatar = true,
                )
                pendingVideoUri = null
            },
        )
    }

    // 3D Digital Being Studio Sheet
    if (showBeingStudio) {
        BeingCustomizerSheet(
            initialConfig = user.being,
            onDismiss = { showBeingStudio = false },
            onSave = { updated ->
                onUpdateBeing(updated)
                showBeingStudio = false
            },
        )
    }

    // Create / Edit Story Highlight Sheet
    if (showCreateHighlight || editingHighlight != null) {
        HighlightEditorSheet(
            existingHighlight = editingHighlight,
            allHighlights = user.highlights,
            availableSlides = availableSlides,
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
private fun PreviewMiniStat(label: String, value: String) {
    val tokens = BableThemeTokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = tokens.textPrimary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
        )
    }
}

@Composable
private fun EditSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    val tokens = BableThemeTokens.colors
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
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
            )
        }
        content()
    }
}

@Composable
private fun ValidatedEditField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    prefix: String = "",
    counter: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
    minHeightDp: Int = 0,
    testTag: String? = null,
) {
    val tokens = BableThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            if (counter != null) {
                Text(
                    text = counter,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (error != null) tokens.accentRose else tokens.textTertiary,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (minHeightDp > 0) Modifier.height(minHeightDp.dp) else Modifier)
                .clip(RoundedCornerShape(BableRadii.md))
                .background(tokens.surfaceElevated)
                .border(
                    width = 1.dp,
                    color = if (error != null) tokens.accentRose else tokens.border,
                    shape = RoundedCornerShape(BableRadii.md),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
                if (prefix.isNotEmpty()) {
                    Text(
                        text = prefix,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textTertiary,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                    cursorBrush = SolidColor(tokens.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                    decorationBox = { inner ->
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textTertiary,
                            )
                        }
                        inner()
                    },
                )
            }
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.accentRose,
            )
        }
    }
}

@Composable
private fun EditToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BableRadii.md))
            .background(tokens.surfaceElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = tokens.primary),
        )
    }
}
