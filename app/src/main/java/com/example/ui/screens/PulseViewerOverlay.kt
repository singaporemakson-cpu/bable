package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import coil.request.ImageRequest
import com.example.data.model.MediaSource
import com.example.data.model.PulseStory
import com.example.data.model.UserProfile
import com.example.ui.components.BableMediaView
import com.example.ui.components.BablePillButton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.motion.bablePressScale
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge
import kotlinx.coroutines.delay

/**
 * Fluid fullscreen Pulse (Stories) viewer featuring:
 * - Rubber-band vertical swipe-down-to-close with smooth scale & scrim fade
 * - Animated horizontal transition between story users
 * - Automatic preloading of the next story's media via Coil
 * - Multi-segment progress bar, tap to advance, hold to pause, reactions & DM replies
 */
@Composable
fun PulseViewerOverlay(
    pulses: List<PulseStory>,
    initialPulseId: String,
    users: Map<String, UserProfile>,
    onMarkSeen: (String) -> Unit,
    onReply: (participantId: String, pulseCaption: String, replyText: String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val initialIndex = pulses.indexOfFirst { it.id == initialPulseId }.coerceAtLeast(0)
    var storyIndex by remember { mutableIntStateOf(initialIndex) }
    var slideIndex by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var isPaused by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var floatingReaction by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "pulse_drag_y",
    )
    val dragScale = (1f - (animatedDragY / 1600f)).coerceIn(0.86f, 1f)
    val scrimAlpha = (1f - (animatedDragY / 700f)).coerceIn(0.25f, 1f)
    val cornerDp = ((animatedDragY / 18f).coerceIn(0f, 26f)).dp

    val currentStory = pulses.getOrNull(storyIndex) ?: run {
        onClose()
        return
    }
    val currentSlide = currentStory.slides.getOrNull(slideIndex) ?: currentStory.slides.first()
    val author = users[currentStory.userId]

    // Preload next story's media smoothly
    LaunchedEffect(storyIndex, slideIndex) {
        val nextMedia = currentStory.slides.getOrNull(slideIndex + 1)?.media
            ?: pulses.getOrNull(storyIndex + 1)?.slides?.firstOrNull()?.media
        if (nextMedia is MediaSource.ContentUri) {
            val req = ImageRequest.Builder(context).data(nextMedia.uriString).build()
            context.imageLoader.enqueue(req)
        }
    }

    LaunchedEffect(currentStory.id) {
        onMarkSeen(currentStory.id)
    }

    LaunchedEffect(floatingReaction) {
        if (floatingReaction != null) {
            delay(850)
            floatingReaction = null
        }
    }

    LaunchedEffect(storyIndex, slideIndex, isPaused) {
        if (isPaused) return@LaunchedEffect
        val stepMs = 40L
        val totalMs = 5200L
        while (progress < 1f) {
            delay(stepMs)
            progress = (progress + stepMs.toFloat() / totalMs).coerceAtMost(1f)
        }
        if (slideIndex + 1 < currentStory.slides.size) {
            slideIndex += 1
            progress = 0f
        } else if (storyIndex + 1 < pulses.size) {
            storyIndex += 1
            slideIndex = 0
            progress = 0f
        } else {
            onClose()
        }
    }

    fun goNext() {
        if (slideIndex + 1 < currentStory.slides.size) {
            slideIndex += 1
            progress = 0f
        } else if (storyIndex + 1 < pulses.size) {
            storyIndex += 1
            slideIndex = 0
            progress = 0f
        } else {
            onClose()
        }
    }

    fun goPrevious() {
        if (slideIndex > 0) {
            slideIndex -= 1
            progress = 0f
        } else if (storyIndex > 0) {
            storyIndex -= 1
            slideIndex = 0
            progress = 0f
        } else {
            progress = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0A14).copy(alpha = scrimAlpha)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = animatedDragY
                    scaleX = dragScale
                    scaleY = dragScale
                }
                .clip(RoundedCornerShape(cornerDp))
                .background(Color(0xFF100E18))
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { isPaused = true },
                        onVerticalDrag = { _, dragAmount ->
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                        },
                        onDragEnd = {
                            if (dragOffsetY > 180f) {
                                onClose()
                            } else {
                                dragOffsetY = 0f
                                isPaused = false
                            }
                        },
                        onDragCancel = {
                            dragOffsetY = 0f
                            isPaused = false
                        },
                    )
                }
                .pointerInput(storyIndex, slideIndex) {
                    detectTapGestures(
                        onPress = {
                            isPaused = true
                            tryAwaitRelease()
                            isPaused = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.32f) goPrevious() else goNext()
                        },
                    )
                },
        ) {
            // Smooth transition between story users & slides
            AnimatedContent(
                targetState = Triple(storyIndex, slideIndex, currentSlide),
                transitionSpec = {
                    val forward = targetState.first > initialState.first ||
                        (targetState.first == initialState.first && targetState.second >= initialState.second)
                    if (targetState.first != initialState.first) {
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(tween(240)) { it / 3 * dir } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 4 * dir } + fadeOut(tween(160)))
                    } else {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    }
                },
                label = "pulse_slide_transition",
            ) { (_, _, slide) ->
                BableMediaView(
                    media = slide.media,
                    contentDescription = slide.caption,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Readability gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xAA100E18),
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xCC100E18),
                            ),
                        ),
                    ),
            )

            // Top progress + author bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    currentStory.slides.forEachIndexed { idx, _ ->
                        val segProgress = when {
                            idx < slideIndex -> 1f
                            idx == slideIndex -> progress
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(segProgress)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (author != null) {
                            DigitalBeingAvatar(being = author.being, size = 38.dp)
                        }
                        Column {
                            Text(
                                text = author?.displayName ?: "Bable Being",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                            Text(
                                text = buildString {
                                    append(currentSlide.timestampLabel)
                                    if (!currentSlide.moodTag.isNullOrBlank()) {
                                        append(" · ")
                                        append(currentSlide.moodTag)
                                    }
                                    if (isPaused) append(" · Paused")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .bablePressScale(0.90f)
                            .testTag("close_pulse_button")
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        BableDimensionalIcon(
                            type = BableIconType.CLOSE,
                            size = 18.dp,
                            accentColor = Color.White,
                            contentDescription = "Close Pulse",
                        )
                    }
                }
            }

            // Floating reaction burst
            AnimatedVisibility(
                visible = floatingReaction != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text(
                    text = floatingReaction.orEmpty(),
                    fontSize = 68.sp,
                )
            }

            // Bottom caption, quick reactions & reply bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (currentSlide.caption.isNotBlank()) {
                    Text(
                        text = currentSlide.caption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("🤍", "✨", "🌿", "🎶").forEach { reaction ->
                        Box(
                            modifier = Modifier
                                .bablePressScale(0.86f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable {
                                    floatingReaction = reaction
                                    if (author != null) {
                                        onReply(author.id, currentSlide.caption, reaction)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(text = reaction, fontSize = 16.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(Color.White.copy(alpha = 0.16f))
                        .bableLuminousEdge(
                            cornerRadius = BableRadii.pill,
                            active = replyText.isNotEmpty(),
                            accentColor = Color(0xFFA996FF),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(BableRadii.pill))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = replyText,
                        onValueChange = {
                            replyText = it
                            isPaused = it.isNotEmpty()
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (replyText.isEmpty()) {
                                Text(
                                    text = "Send a note to ${author?.displayName?.substringBefore(" ") ?: "being"}…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.7f),
                                )
                            }
                            inner()
                        },
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .bableInteractiveLight(
                                glowColor = Color(0xFFA996FF),
                                pressedScale = 0.90f,
                                enabled = replyText.isNotBlank(),
                                restingGlowAlpha = if (replyText.isNotBlank()) 0.28f else 0f,
                                spread = 10.dp,
                            )
                            .clip(CircleShape)
                            .background(if (replyText.isNotBlank()) Color(0xFFA996FF) else Color.White.copy(alpha = 0.12f))
                            .clickable(enabled = replyText.isNotBlank()) {
                                if (author != null) {
                                    onReply(author.id, currentSlide.caption, replyText)
                                }
                                replyText = ""
                                isPaused = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BableDimensionalIcon(
                            type = BableIconType.SEND,
                            size = 16.dp,
                            selected = true,
                            accentColor = Color.White,
                            contentDescription = "Send Pulse reply",
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePulseSheet(
    onDismiss: () -> Unit,
    onPublish: (MediaSource, String, String?) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    var caption by remember { mutableStateOf("") }
    var selectedMood by remember { mutableStateOf("In sync") }
    var selectedUri by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) selectedUri = uri.toString()
    }

    val moods = listOf("In sync", "Quiet light", "Creating", "Listening", "Wandering")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Share a Pulse",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary,
            )

            val previewMedia: MediaSource = selectedUri?.let { MediaSource.ContentUri(it) }
                ?: MediaSource.AmbientCanvas(
                    startColorHex = 0xFFEDE8FF,
                    endColorHex = 0xFFFCEEF5,
                    accentText = caption.ifBlank { "Sync a quiet moment with your circle" },
                )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(BableRadii.lg))
                    .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.lg)),
            ) {
                BableMediaView(
                    media = previewMedia,
                    contentDescription = "Pulse preview",
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .bablePressScale(0.94f)
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(tokens.surface.copy(alpha = 0.92f))
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BableDimensionalIcon(type = BableIconType.CAMERA, size = 16.dp, selected = true)
                        Text(
                            text = if (selectedUri == null) "Pick photo" else "Change photo",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(BableRadii.md))
                    .background(tokens.surfaceElevated)
                    .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.md))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                BasicTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                    cursorBrush = SolidColor(tokens.primary),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (caption.isEmpty()) {
                            Text(
                                text = "Add a short pulse caption…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textTertiary,
                            )
                        }
                        inner()
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                moods.take(4).forEach { mood ->
                    val active = mood == selectedMood
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(BableRadii.pill))
                            .background(if (active) tokens.primarySoft else tokens.surfaceSubtle)
                            .border(
                                1.dp,
                                if (active) tokens.primary else tokens.borderSubtle,
                                RoundedCornerShape(BableRadii.pill),
                            )
                            .clickable { selectedMood = mood }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = mood,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) tokens.primary else tokens.textSecondary,
                        )
                    }
                }
            }

            BablePillButton(
                text = "Share Pulse",
                onClick = {
                    onPublish(previewMedia, caption, selectedMood)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_pulse_button"),
            )
        }
    }
}
