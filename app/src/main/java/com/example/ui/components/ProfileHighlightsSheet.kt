package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.FeedPost
import com.example.data.model.HighlightCoverStyle
import com.example.data.model.MediaSource
import com.example.data.model.PulseSlide
import com.example.data.model.StoryHighlight
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge

/**
 * Circular Story Highlight cover supporting custom photos, bundled images,
 * and Bable's signature minimalist dimensional cover art styles.
 */
@Composable
fun HighlightCoverCircle(
    highlight: StoryHighlight,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val accent = highlight.coverAccentColor

    Box(
        modifier = modifier
            .size(size)
            .bableAmbientAura(
                active = true,
                color = accent,
                spread = 7.dp,
                alphaMultiplier = 0.48f,
            )
            .clip(CircleShape)
            .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.72f),
                        tokens.border,
                        accent.copy(alpha = 0.35f),
                    ),
                ),
                shape = CircleShape,
            )
            .padding(3.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(
                        accent.copy(alpha = if (tokens.isDark) 0.36f else 0.24f),
                        tokens.surfaceElevated,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            highlight.coverStyle == HighlightCoverStyle.CUSTOM_PHOTO && !highlight.coverPhotoUri.isNullOrBlank() -> {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(highlight.coverPhotoUri)
                        .crossfade(200)
                        .build(),
                    contentDescription = highlight.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            highlight.coverStyle == HighlightCoverStyle.CUSTOM_PHOTO && highlight.coverDrawableRes != null -> {
                Image(
                    painter = painterResource(id = highlight.coverDrawableRes),
                    contentDescription = highlight.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                BableHighlightArt(
                    style = highlight.coverStyle,
                    accent = accent,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun BableHighlightArt(
    style: HighlightCoverStyle,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.28f

        when (style) {
            HighlightCoverStyle.ORB -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, accent, accent.copy(alpha = 0.65f)),
                        center = Offset(cx - r * 0.32f, cy - r * 0.32f),
                        radius = r * 1.45f,
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )
            }
            HighlightCoverStyle.SPARKLE -> {
                val star = Path().apply {
                    moveTo(cx, cy - r * 1.15f)
                    quadraticTo(cx, cy, cx + r * 1.15f, cy)
                    quadraticTo(cx, cy, cx, cy + r * 1.15f)
                    quadraticTo(cx, cy, cx - r * 1.15f, cy)
                    quadraticTo(cx, cy, cx, cy - r * 1.15f)
                    close()
                }
                drawPath(
                    star,
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f), accent)),
                )
            }
            HighlightCoverStyle.HEART -> {
                val heart = Path().apply {
                    moveTo(cx, cy + r * 0.92f)
                    cubicTo(cx - r * 1.35f, cy + r * 0.12f, cx - r * 0.95f, cy - r * 0.95f, cx, cy - r * 0.28f)
                    cubicTo(cx + r * 0.95f, cy - r * 0.95f, cx + r * 1.35f, cy + r * 0.12f, cx, cy + r * 0.92f)
                    close()
                }
                drawPath(
                    heart,
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), accent)),
                )
            }
            HighlightCoverStyle.PRISM -> {
                val diamond = Path().apply {
                    moveTo(cx, cy - r * 1.12f)
                    lineTo(cx + r * 0.95f, cy)
                    lineTo(cx, cy + r * 1.12f)
                    lineTo(cx - r * 0.95f, cy)
                    close()
                }
                drawPath(
                    diamond,
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), accent)),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.55f),
                    start = Offset(cx, cy - r * 1.12f),
                    end = Offset(cx, cy + r * 1.12f),
                    strokeWidth = 1.4.dp.toPx(),
                )
            }
            HighlightCoverStyle.WAVE -> {
                for (i in -1..1) {
                    val yOff = cy + i * r * 0.52f
                    val wave = Path().apply {
                        moveTo(cx - r * 1.05f, yOff)
                        quadraticTo(cx - r * 0.5f, yOff - r * 0.35f, cx, yOff)
                        quadraticTo(cx + r * 0.5f, yOff + r * 0.35f, cx + r * 1.05f, yOff)
                    }
                    drawPath(
                        wave,
                        color = if (i == 0) accent else accent.copy(alpha = if (tokens.isDark) 0.65f else 0.55f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            HighlightCoverStyle.CUSTOM_PHOTO -> {
                drawCircle(color = accent.copy(alpha = 0.5f), radius = r, center = Offset(cx, cy))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HighlightEditorSheet(
    existingHighlight: StoryHighlight?,
    allHighlights: List<StoryHighlight>,
    availableSlides: List<PulseSlide>,
    availablePosts: List<FeedPost>,
    onDismiss: () -> Unit,
    onSave: (StoryHighlight) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onReorder: ((List<String>) -> Unit)? = null,
) {
    val tokens = BableThemeTokens.colors
    var title by remember { mutableStateOf(existingHighlight?.title ?: "") }
    var coverStyle by remember { mutableStateOf(existingHighlight?.coverStyle ?: HighlightCoverStyle.SPARKLE) }
    var coverAccentHex by remember { mutableLongStateOf(existingHighlight?.coverAccentHex ?: 0xFF9C86FAL) }
    var coverPhotoUri by remember { mutableStateOf(existingHighlight?.coverPhotoUri) }
    var coverDrawableRes by remember { mutableStateOf(existingHighlight?.coverDrawableRes) }
    var titleError by remember { mutableStateOf<String?>(null) }

    // Combine available pulse slides + user's post media as selectable highlight stories
    val selectableStories = remember(availableSlides, availablePosts) {
        val fromPosts = availablePosts.mapNotNull { post ->
            val firstMedia = post.mediaItems.firstOrNull() ?: return@mapNotNull null
            PulseSlide(
                id = "post_slide_${post.id}",
                media = firstMedia,
                caption = post.caption.take(90),
                timestampLabel = post.timestampLabel,
                moodTag = post.locationOrVibe,
            )
        }
        (availableSlides + fromPosts).distinctBy { it.id }
    }

    val selectedSlides = remember {
        mutableStateListOf<PulseSlide>().apply {
            if (existingHighlight != null && existingHighlight.slides.isNotEmpty()) {
                addAll(existingHighlight.slides)
            } else if (selectableStories.isNotEmpty()) {
                add(selectableStories.first())
            }
        }
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            coverPhotoUri = uri.toString()
            coverStyle = HighlightCoverStyle.CUSTOM_PHOTO
        }
    }

    val accentSwatches = listOf(
        0xFF9C86FAL,
        0xFF81B4F5L,
        0xFF79CBB0L,
        0xFFF29BB3L,
        0xFFE9B977L,
        0xFFA8A3C7L,
    )

    val previewHighlight = StoryHighlight(
        id = existingHighlight?.id ?: "hl_preview",
        title = title.ifBlank { "Highlight" },
        coverPhotoUri = coverPhotoUri,
        coverDrawableRes = coverDrawableRes,
        coverStyle = coverStyle,
        coverAccentHex = coverAccentHex,
        slides = selectedSlides.toList(),
    )

    val existingIndex = existingHighlight?.let { target -> allHighlights.indexOfFirst { it.id == target.id } } ?: -1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .testTag("highlight_editor_sheet"),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (existingHighlight == null) "Create Highlight" else "Edit Highlight",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary,
                    )
                    HighlightCoverCircle(highlight = previewHighlight, size = 78.dp)
                    Text(
                        text = title.ifBlank { "Untitled Highlight" },
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary,
                    )
                }
            }

            // Title input
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Highlight Title", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                        Text("${title.length}/20", style = MaterialTheme.typography.labelSmall, color = tokens.textTertiary)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(BableRadii.md))
                            .background(tokens.surfaceElevated)
                            .border(
                                1.dp,
                                if (titleError != null) tokens.accentRose else tokens.border,
                                RoundedCornerShape(BableRadii.md),
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        BasicTextField(
                            value = title,
                            onValueChange = {
                                if (it.length <= 20) {
                                    title = it
                                    titleError = null
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                            cursorBrush = SolidColor(tokens.primary),
                            modifier = Modifier.fillMaxWidth().testTag("highlight_title_input"),
                            decorationBox = { inner ->
                                if (title.isEmpty()) {
                                    Text("e.g. Studio, Trips, Music…", style = MaterialTheme.typography.bodyMedium, color = tokens.textTertiary)
                                }
                                inner()
                            },
                        )
                    }
                    if (titleError != null) {
                        Text(titleError!!, style = MaterialTheme.typography.bodySmall, color = tokens.accentRose)
                    }
                }
            }

            // Cover Style & Custom Photo
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Cover Style", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(tokens.primarySoft)
                                .clickable {
                                    coverPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("Choose Photo", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HighlightCoverStyle.entries.filterNot { it == HighlightCoverStyle.CUSTOM_PHOTO }) { style ->
                            val active = coverStyle == style
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(BableRadii.pill))
                                    .background(if (active) tokens.primarySoft else tokens.surfaceElevated)
                                    .border(1.dp, if (active) tokens.primary else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                    .clickable { coverStyle = style }
                                    .padding(horizontal = 13.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) tokens.primary else tokens.textPrimary,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        accentSwatches.forEach { hex ->
                            val active = coverAccentHex == hex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) tokens.textPrimary else tokens.border,
                                        shape = CircleShape,
                                    )
                                    .clickable { coverAccentHex = hex },
                            )
                        }
                    }
                }
            }

            // Reorder existing highlight position
            if (existingHighlight != null && existingIndex >= 0 && allHighlights.size > 1 && onReorder != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Position in Profile Strip", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BablePillButton(
                                text = "← Move Earlier",
                                filled = false,
                                enabled = existingIndex > 0,
                                onClick = {
                                    val ids = allHighlights.map { it.id }.toMutableList()
                                    val prev = ids[existingIndex - 1]
                                    ids[existingIndex - 1] = ids[existingIndex]
                                    ids[existingIndex] = prev
                                    onReorder(ids)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BablePillButton(
                                text = "Move Later →",
                                filled = false,
                                enabled = existingIndex < allHighlights.lastIndex,
                                onClick = {
                                    val ids = allHighlights.map { it.id }.toMutableList()
                                    val next = ids[existingIndex + 1]
                                    ids[existingIndex + 1] = ids[existingIndex]
                                    ids[existingIndex] = next
                                    onReorder(ids)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Stories / Moments selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Include Stories (${selectedSlides.size} selected)",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(selectableStories, key = { it.id }) { slide ->
                            val isPicked = selectedSlides.any { it.id == slide.id }
                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .aspectRatio(0.78f)
                                    .clip(RoundedCornerShape(BableRadii.md))
                                    .border(
                                        width = if (isPicked) 2.4.dp else 1.dp,
                                        color = if (isPicked) tokens.primary else tokens.borderSubtle,
                                        shape = RoundedCornerShape(BableRadii.md),
                                    )
                                    .clickable {
                                        if (isPicked) {
                                            selectedSlides.removeAll { it.id == slide.id }
                                        } else {
                                            selectedSlides.add(slide)
                                        }
                                    },
                            ) {
                                BableMediaView(
                                    media = slide.media,
                                    contentDescription = slide.caption,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(if (isPicked) tokens.primary else Color.Black.copy(alpha = 0.45f))
                                        .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isPicked) {
                                        Text("✓", color = tokens.onPrimary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BablePillButton(
                        text = if (existingHighlight == null) "Save Highlight" else "Update Highlight",
                        filled = true,
                        onClick = {
                            if (title.trim().isEmpty()) {
                                titleError = "Give your highlight a short title."
                                return@BablePillButton
                            }
                            val slidesToSave = if (selectedSlides.isNotEmpty()) {
                                selectedSlides.toList()
                            } else {
                                listOf(
                                    PulseSlide(
                                        id = "hl_auto_${System.currentTimeMillis()}",
                                        media = MediaSource.AmbientCanvas(
                                            startColorHex = 0xFFECE8FF,
                                            endColorHex = 0xFFF7EFF6,
                                            accentText = title.trim(),
                                        ),
                                        caption = title.trim(),
                                        timestampLabel = "Just now",
                                    ),
                                )
                            }
                            onSave(
                                StoryHighlight(
                                    id = existingHighlight?.id ?: "hl_${System.currentTimeMillis()}",
                                    title = title.trim(),
                                    coverPhotoUri = coverPhotoUri,
                                    coverDrawableRes = coverDrawableRes,
                                    coverStyle = coverStyle,
                                    coverAccentHex = coverAccentHex,
                                    slides = slidesToSave,
                                ),
                            )
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_highlight_button"),
                    )

                    if (existingHighlight != null && onDelete != null) {
                        BablePillButton(
                            text = "Delete Highlight",
                            filled = false,
                            destructive = true,
                            onClick = {
                                onDelete(existingHighlight.id)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth().testTag("delete_highlight_button"),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Story Highlight Viewer with segmented progress bar, tap navigation, and owner edit shortcut.
 */
@Composable
fun HighlightViewerOverlay(
    highlight: StoryHighlight,
    isOwner: Boolean,
    onEdit: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val tokens = BableThemeTokens.colors
    var currentIndex by remember(highlight.id) { mutableIntStateOf(0) }
    val slides = highlight.slides.ifEmpty {
        listOf(
            PulseSlide(
                id = "fallback",
                media = MediaSource.AmbientCanvas(0xFFECE8FF, 0xFFF6F0FA, highlight.title),
                caption = highlight.title,
                timestampLabel = "Highlight",
            ),
        )
    }
    val safeIndex = currentIndex.coerceIn(0, slides.lastIndex)
    val slide = slides[safeIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0D17))
            .testTag("highlight_viewer_overlay"),
    ) {
        BableMediaView(
            media = slide.media,
            contentDescription = slide.caption,
            modifier = Modifier.fillMaxSize(),
        )

        // Tap left / right zones to navigate highlight slides
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable {
                        if (safeIndex > 0) currentIndex = safeIndex - 1 else onClose()
                    },
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable {
                        if (safeIndex < slides.lastIndex) currentIndex = safeIndex + 1 else onClose()
                    },
            )
        }

        // Top progress + highlight header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)),
                )
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                slides.forEachIndexed { idx, _ ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.6.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx <= safeIndex) Color.White else Color.White.copy(alpha = 0.30f),
                            ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HighlightCoverCircle(highlight = highlight, size = 36.dp)
                    Column {
                        Text(
                            text = highlight.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = slide.timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isOwner) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BableRadii.pill))
                                .background(Color.White.copy(alpha = 0.16f))
                                .bableLuminousEdge(BableRadii.pill, active = true, accentColor = Color.White.copy(alpha = 0.5f))
                                .clickable(onClick = onEdit)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("Edit", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .bableInteractiveLight(glowColor = tokens.primary, pressedScale = 0.9f)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        BableDimensionalIcon(
                            type = BableIconType.CLOSE,
                            size = 16.dp,
                            selected = true,
                            accentColor = Color.White,
                            contentDescription = "Close highlight",
                        )
                    }
                }
            }
        }

        // Bottom caption veil
        if (slide.caption.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!slide.moodTag.isNullOrBlank()) {
                        Text(
                            text = slide.moodTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = highlight.coverAccentColor,
                        )
                    }
                    Text(
                        text = slide.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
