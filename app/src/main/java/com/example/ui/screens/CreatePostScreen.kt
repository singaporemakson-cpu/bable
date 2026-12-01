package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.BableMediaPersistence
import com.example.data.model.DiscoverCategory
import com.example.data.model.DraftPost
import com.example.data.model.MediaSource
import com.example.data.model.PostPrivacy
import com.example.data.model.PostType
import com.example.ui.components.BableFeedVideoPlayer
import kotlinx.coroutines.launch
import com.example.ui.components.BableMediaView
import com.example.ui.components.BablePillButton
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge
import com.example.ui.theme.rememberLuminousTextBrush

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostScreen(
    drafts: List<DraftPost>,
    isPublishing: Boolean = false,
    onSaveDraft: (PostType, String, List<MediaSource>, PostPrivacy, String) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onPublish: (
        type: PostType,
        mediaItems: List<MediaSource>,
        caption: String,
        textCardTitle: String?,
        locationOrVibe: String?,
        privacy: PostPrivacy,
        category: DiscoverCategory,
        filterTag: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val headingBrush = rememberLuminousTextBrush(accent = glow.createGlow)
    var selectedType by remember { mutableStateOf(PostType.PHOTO) }
    var selectedMedia by remember {
        mutableStateOf<List<MediaSource>>(
            listOf(MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927)),
        )
    }
    var caption by remember { mutableStateOf("") }
    var textTitle by remember { mutableStateOf("Quiet reflection") }
    var vibeTag by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Natural") }
    var selectedPrivacy by remember { mutableStateOf(PostPrivacy.EVERYONE) }
    var selectedCategory by remember { mutableStateOf(DiscoverCategory.PHOTOGRAPHY) }
    var showDraftsSheet by remember { mutableStateOf(false) }

    val curatedSamples = remember {
        listOf(
            "Pavilion" to MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927),
            "Ceramics" to MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743),
            "Twilight" to MediaSource.Drawable(R.drawable.img_feed_travel_coast_1795922973030),
            "Synth" to MediaSource.Drawable(R.drawable.img_feed_music_synth_1795922975222),
        )
    }

    val singleMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val rawUri = uri.toString()
            selectedMedia = listOf(MediaSource.ContentUri(rawUri))
            if (selectedType == PostType.VIDEO) {
                coroutineScope.launch {
                    val prepared = BableMediaPersistence.prepareVideoForPlayback(context.applicationContext, rawUri)
                    val currentFirst = selectedMedia.firstOrNull() as? MediaSource.ContentUri
                    if (selectedType == PostType.VIDEO && currentFirst?.uriString == rawUri) {
                        selectedMedia = listOf(
                            MediaSource.ContentUri(
                                uriString = prepared.playableUri,
                                posterUri = prepared.posterDataUri,
                                durationLabel = prepared.durationLabel,
                            ),
                        )
                    }
                }
            }
        }
    }

    val multiMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5),
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedMedia = uris.map { MediaSource.ContentUri(it.toString()) }
        }
    }

    val canPublish = !isPublishing && when (selectedType) {
        PostType.TEXT -> caption.isNotBlank()
        PostType.VIDEO -> selectedMedia.any { it is MediaSource.ContentUri }
        else -> selectedMedia.isNotEmpty() || caption.isNotBlank()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(
                primaryTint = glow.createGlow,
                secondaryTint = glow.ambientWarm,
                alphaScale = 0.92f,
            )
            .statusBarsPadding()
            .imePadding()
            .testTag("create_post_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header Row
        item(key = "create_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Create Moment",
                        style = MaterialTheme.typography.headlineMedium.copy(brush = headingBrush),
                    )
                    Text(
                        text = "Sync a photo, video, text, or carousel",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .testTag("open_drafts_button")
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(tokens.surfaceElevated)
                        .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.pill))
                        .clickable { showDraftsSheet = true }
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Drafts (${drafts.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textPrimary,
                    )
                }
            }
        }

        // Format Mode Selector
        item(key = "format_selector") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(tokens.surface)
                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PostType.entries.forEach { mode ->
                    val active = mode == selectedType
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .bableInteractiveLight(
                                glowColor = glow.createGlow,
                                pressedScale = 0.95f,
                                restingGlowAlpha = if (active) 0.16f else 0f,
                                spread = 8.dp,
                            )
                            .testTag("create_mode_${mode.name.lowercase()}")
                            .clip(RoundedCornerShape(BableRadii.pill))
                            .background(if (active) tokens.primary else tokens.surface)
                            .clickable {
                                selectedType = mode
                                when (mode) {
                                    PostType.CAROUSEL -> {
                                        if (selectedMedia.size < 2) {
                                            selectedMedia = curatedSamples.take(3).map { it.second }
                                        }
                                    }
                                    PostType.VIDEO -> {
                                        if (selectedMedia.none { it is MediaSource.ContentUri }) {
                                            selectedMedia = emptyList()
                                        }
                                    }
                                    PostType.PHOTO -> {
                                        if (selectedMedia.isEmpty()) {
                                            selectedMedia = listOf(curatedSamples.first().second)
                                        }
                                    }
                                    PostType.TEXT -> Unit
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) tokens.onPrimary else tokens.textSecondary,
                        )
                    }
                }
            }
        }

        // Live Media Preview + Android Native Photo Picker
        item(key = "media_preview") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val previewSource = when {
                    selectedType == PostType.TEXT -> MediaSource.AmbientCanvas(
                        startColorHex = 0xFFEDE8FF,
                        endColorHex = 0xFFF9EFF6,
                        accentText = caption.ifBlank { "Write your synced thought below…" },
                    )
                    else -> selectedMedia.firstOrNull() ?: curatedSamples.first().second
                }

                val pickedVideo = if (selectedType == PostType.VIDEO) {
                    previewSource as? MediaSource.ContentUri
                } else {
                    null
                }
                val hasPickedVideo = pickedVideo != null

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (selectedType == PostType.TEXT) 16f / 9f else 4f / 3f)
                        .clip(RoundedCornerShape(BableRadii.lg))
                        .bableLuminousEdge(cornerRadius = BableRadii.lg, active = true)
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.lg)),
                ) {
                    if (pickedVideo != null) {
                        BableFeedVideoPlayer(
                            media = pickedVideo,
                            durationLabel = pickedVideo.durationLabel,
                            filterTag = selectedFilter,
                            autoPlay = true,
                            initiallyMuted = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (selectedType == PostType.VIDEO) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tokens.surfaceElevated)
                                .clickable {
                                    singleMediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                    )
                                }
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            BableDimensionalIcon(type = BableIconType.CAMERA, size = 34.dp, selected = true)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Pick a video from your device",
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Your video will play in preview and in the feed",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                            )
                        }
                    } else {
                        BableMediaView(
                            media = previewSource,
                            textTitle = if (selectedType == PostType.TEXT) textTitle else null,
                            filterTag = selectedFilter,
                            contentDescription = "Post preview",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (selectedType == PostType.CAROUSEL && selectedMedia.size > 1) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(tokens.scrim)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${selectedMedia.size} slides",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.onPrimary,
                            )
                        }
                    }
                    if (selectedType != PostType.TEXT && !hasPickedVideo) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .testTag("pick_gallery_media_button")
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(tokens.surface.copy(alpha = 0.94f))
                                .clickable {
                                    when (selectedType) {
                                        PostType.CAROUSEL -> multiMediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                        PostType.VIDEO -> singleMediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                        )
                                        else -> singleMediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BableDimensionalIcon(type = BableIconType.CAMERA, size = 17.dp, selected = true)
                            Text(
                                text = when (selectedType) {
                                    PostType.CAROUSEL -> "Pick Photos"
                                    PostType.VIDEO -> "Pick Video"
                                    else -> "Android Gallery"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textPrimary,
                            )
                        }
                    }
                }

                // When a video is selected, show Change Video pill cleanly outside the player chrome
                if (hasPickedVideo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Row(
                            modifier = Modifier
                                .testTag("pick_gallery_media_button")
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(tokens.surfaceElevated)
                                .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                .clickable {
                                    singleMediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BableDimensionalIcon(type = BableIconType.CAMERA, size = 16.dp, selected = true)
                            Text(
                                text = "Change Video",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textPrimary,
                            )
                        }
                    }
                }

                // Curated quick studio thumbnails & filter tone selector
                if (selectedType != PostType.TEXT) {
                    if (selectedType != PostType.VIDEO) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(curatedSamples) { (label, media) ->
                                val isSelected = selectedMedia.contains(media)
                                Box(
                                    modifier = Modifier
                                        .size(width = 78.dp, height = 56.dp)
                                        .clip(RoundedCornerShape(BableRadii.sm))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) tokens.primary else tokens.border,
                                            shape = RoundedCornerShape(BableRadii.sm),
                                        )
                                        .clickable {
                                            selectedMedia = if (selectedType == PostType.CAROUSEL) {
                                                if (isSelected && selectedMedia.size > 1) selectedMedia - media
                                                else (selectedMedia + media).distinct()
                                            } else {
                                                listOf(media)
                                            }
                                        },
                                ) {
                                    BableMediaView(
                                        media = media,
                                        contentDescription = label,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }

                    // Tone / Editing UI pills
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tone",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                        )
                        listOf("Natural", "Soft Pearl", "Warm Dusk", "Mono").forEach { tone ->
                            val active = tone == selectedFilter
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (active) tokens.primarySoft else tokens.surface)
                                    .border(
                                        1.dp,
                                        if (active) tokens.primary else tokens.borderSubtle,
                                        RoundedCornerShape(BableRadii.pill),
                                    )
                                    .clickable { selectedFilter = tone }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = tone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) tokens.primary else tokens.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Caption & Vibe Inputs
        item(key = "caption_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (selectedType == PostType.TEXT) {
                    CreateFieldBox(
                        value = textTitle,
                        onValueChange = { textTitle = it },
                        placeholder = "Thought card heading…",
                        singleLine = true,
                    )
                }
                CreateFieldBox(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = "Write a calm caption or reflection…",
                    minHeight = 96.dp,
                    modifier = Modifier.testTag("create_caption_input"),
                )
                CreateFieldBox(
                    value = vibeTag,
                    onValueChange = { vibeTag = it },
                    placeholder = "Location or vibe (e.g., Studio · Golden Hour)",
                    singleLine = true,
                )
            }
        }

        // Category & Privacy Settings
        item(key = "privacy_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Audience",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PostPrivacy.entries.forEach { privacy ->
                        val active = privacy == selectedPrivacy
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(if (active) tokens.primarySoft else tokens.surface)
                                .border(
                                    1.dp,
                                    if (active) tokens.primary else tokens.border,
                                    RoundedCornerShape(BableRadii.pill),
                                )
                                .clickable { selectedPrivacy = privacy }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = privacy.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) tokens.primary else tokens.textSecondary,
                            )
                        }
                    }
                }

                Text(
                    text = "Topic",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DiscoverCategory.entries.filter { it != DiscoverCategory.ALL }) { cat ->
                        val active = cat == selectedCategory
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(if (active) tokens.primarySoft else tokens.surface)
                                .border(
                                    1.dp,
                                    if (active) tokens.primary else tokens.borderSubtle,
                                    RoundedCornerShape(BableRadii.pill),
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) tokens.primary else tokens.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Action Row: Save Draft & Publish
        item(key = "publish_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BablePillButton(
                    text = "Save Draft",
                    filled = false,
                    onClick = {
                        onSaveDraft(selectedType, caption, selectedMedia, selectedPrivacy, selectedFilter)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_draft_button"),
                )
                BablePillButton(
                    text = if (isPublishing) "Publishing…" else "Publish",
                    filled = true,
                    enabled = canPublish,
                    onClick = {
                        val trimmedCaption = caption.trim()
                        val resolvedCaption = trimmedCaption.ifBlank {
                            "Synced a new ${selectedType.label.lowercase()} moment"
                        }
                        val payloadMedia = if (selectedType == PostType.TEXT) {
                            listOf(
                                MediaSource.AmbientCanvas(
                                    startColorHex = 0xFFEDE8FF,
                                    endColorHex = 0xFFF9EFF6,
                                    accentText = trimmedCaption.take(120),
                                ),
                            )
                        } else {
                            selectedMedia
                        }
                        onPublish(
                            selectedType,
                            payloadMedia,
                            resolvedCaption,
                            if (selectedType == PostType.TEXT) textTitle.trim().ifBlank { null } else null,
                            vibeTag.trim().ifBlank { null },
                            selectedPrivacy,
                            selectedCategory,
                            selectedFilter,
                        ) {
                            caption = ""
                            vibeTag = ""
                            if (selectedType == PostType.VIDEO) {
                                selectedMedia = emptyList()
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("publish_post_button"),
                )
            }
        }
    }

    if (showDraftsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDraftsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Saved Drafts",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary,
                )
                if (drafts.isEmpty()) {
                    Text(
                        text = "No drafts yet. Save unfinished ideas anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    drafts.forEach { draft ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(BableRadii.md))
                                .background(tokens.surfaceElevated)
                                .clickable {
                                    selectedType = draft.type
                                    caption = draft.caption
                                    if (draft.mediaItems.isNotEmpty()) selectedMedia = draft.mediaItems
                                    selectedPrivacy = draft.privacy
                                    selectedFilter = draft.filterTag
                                    showDraftsSheet = false
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${draft.type.label} · ${draft.savedAtLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.primary,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = draft.caption.ifBlank { "Untitled draft" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(tokens.surface)
                                    .clickable { onDeleteDraft(draft.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                BableDimensionalIcon(
                                    type = BableIconType.CLOSE,
                                    size = 14.dp,
                                    contentDescription = "Delete draft",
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
private fun CreateFieldBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minHeight: androidx.compose.ui.unit.Dp = 48.dp,
) {
    val tokens = BableThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BableRadii.md))
            .background(tokens.surface)
            .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.md))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
            cursorBrush = SolidColor(tokens.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(if (singleLine) 22.dp else minHeight),
            decorationBox = { inner ->
                if (value.isEmpty()) {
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
