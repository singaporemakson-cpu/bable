package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.MessageDeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.example.data.network.ConnectivityBannerState
import com.example.data.network.ProgressiveState
import com.example.ui.components.BableIconCircleButton
import com.example.ui.components.BableMediaView
import com.example.ui.components.ChatMessagesSkeleton
import com.example.ui.components.ConnectivityStatusPill
import com.example.ui.components.ConversationListSkeleton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.NetworkErrorRetryCard
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.motion.bablePressScale
import com.example.ui.motion.rememberReducedMotion
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge
import com.example.ui.theme.bableNotificationPulse
import com.example.ui.theme.rememberLuminousTextBrush
import kotlinx.coroutines.delay

@Composable
fun MessagesScreen(
    currentUserId: String,
    users: Map<String, UserProfile>,
    conversations: List<Conversation>,
    messagesStage: ProgressiveState<Unit>,
    connectivityState: ConnectivityBannerState,
    listState: LazyListState = rememberLazyListState(),
    onRetry: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartConversationWithUser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val headingBrush = rememberLuminousTextBrush(accent = tokens.primary)
    var searchQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }

    val activeBeings = remember(users, currentUserId) {
        users.values.filter { it.id != currentUserId && it.isOnline }
    }

    val filteredConversations = remember(conversations, users, searchQuery) {
        conversations.filter { conv ->
            val participant = users[conv.participantId]
            searchQuery.isBlank() ||
                (participant?.displayName?.contains(searchQuery, ignoreCase = true) == true) ||
                (participant?.username?.contains(searchQuery, ignoreCase = true) == true) ||
                (conv.lastMessage?.text?.contains(searchQuery, ignoreCase = true) == true)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 0.85f)
            .statusBarsPadding()
            .testTag("messages_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "messages_header") {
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
                        text = "Messages",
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
                            color = glow.selectedGlow,
                            spread = 9.dp,
                            alphaMultiplier = 0.65f,
                        )
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(tokens.surface)
                        .bableLuminousEdge(
                            cornerRadius = BableRadii.pill,
                            active = searchLit,
                            accentColor = glow.selectedGlow,
                        )
                        .border(
                            1.dp,
                            if (searchLit) tokens.primary.copy(alpha = 0.50f) else tokens.border,
                            RoundedCornerShape(BableRadii.pill),
                        )
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BableDimensionalIcon(type = BableIconType.SEARCH, size = 18.dp, selected = searchLit)
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(tokens.primary),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { searchFocused = it.isFocused }
                            .testTag("messages_search_input"),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search conversations…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textTertiary,
                                )
                            }
                            inner()
                        },
                    )
                }
            }
        }

        // Progressive loading stages
        if (messagesStage is ProgressiveState.Error && messagesStage.cached == null) {
            item(key = "messages_error") {
                NetworkErrorRetryCard(message = messagesStage.message, onRetry = onRetry)
            }
        } else if (messagesStage is ProgressiveState.Loading && messagesStage.cached == null) {
            item(key = "messages_skeleton") {
                ConversationListSkeleton(modifier = Modifier.padding(top = 12.dp))
            }
        } else {
            if (activeBeings.isNotEmpty()) {
                item(key = "online_beings") {
                    Column(modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)) {
                        Text(
                            text = "Synced Now",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(activeBeings, key = { it.id }) { beingUser ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(66.dp)
                                        .bablePressScale(0.94f)
                                        .clickable { onStartConversationWithUser(beingUser.id) },
                                ) {
                                    DigitalBeingAvatar(
                                        being = beingUser.being,
                                        size = 52.dp,
                                        showOnlineDot = true,
                                        animateFloat = true,
                                        contentDescription = beingUser.displayName,
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = beingUser.displayName.substringBefore(" "),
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
            }

            items(filteredConversations, key = { it.id }) { conv ->
                val participant = users[conv.participantId] ?: return@items
                val last = conv.lastMessage
                val hasUnread = conv.unreadCount > 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (hasUnread) tokens.primarySoft.copy(alpha = if (tokens.isDark) 0.22f else 0.34f) else Color.Transparent)
                        .testTag("conversation_${conv.id}")
                        .clickable { onOpenConversation(conv.id) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DigitalBeingAvatar(
                        being = participant.being,
                        size = 52.dp,
                        showOnlineDot = participant.isOnline,
                        contentDescription = participant.displayName,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = participant.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                                ),
                                color = tokens.textPrimary,
                            )
                            Text(
                                text = last?.timestampLabel ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasUnread) tokens.primary else tokens.textTertiary,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = when {
                                    conv.isTyping -> "typing…"
                                    last == null -> "Say hello to ${participant.displayName.substringBefore(" ")}"
                                    last.type == MessageType.VOICE -> "Voice note · 0:${last.voiceDurationSec.toString().padStart(2, '0')}"
                                    last.type == MessageType.IMAGE -> "Sent a photo"
                                    else -> last.text
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (conv.isTyping) tokens.primary else tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (hasUnread) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .bableAmbientAura(
                                            active = true,
                                            color = tokens.primary,
                                            spread = 7.dp,
                                            alphaMultiplier = 0.95f,
                                        )
                                        .size(21.dp)
                                        .clip(CircleShape)
                                        .background(tokens.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = conv.unreadCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.onPrimary,
                                    )
                                }
                            } else if (conv.isMuted) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Muted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textTertiary,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = tokens.borderSubtle,
                    modifier = Modifier.padding(start = 80.dp, end = 16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    currentUserId: String,
    conversation: Conversation,
    participant: UserProfile,
    chatStage: ProgressiveState<Unit>,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onSendText: (String) -> Unit,
    onSendMedia: (String) -> Unit,
    onSendVoice: (Int) -> Unit,
    onReactMessage: (String, String?) -> Unit,
    onToggleMute: () -> Unit,
    onClearChat: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val tokens = BableThemeTokens.colors
    var inputText by remember { mutableStateOf("") }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var reactTargetMessageId by remember { mutableStateOf<String?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onSendMedia(uri.toString())
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            recordingSeconds = 0
            while (isRecordingVoice) {
                delay(1000)
                recordingSeconds += 1
            }
        }
    }

    LaunchedEffect(conversation.messages.size, conversation.isTyping, chatStage) {
        if (chatStage !is ProgressiveState.Loading && conversation.messages.isNotEmpty()) {
            listState.animateScrollToItem(conversation.messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("chat_detail_screen"),
    ) {
        // Stage 1: Immediate Header with cached participant identity
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.surface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BableIconCircleButton(
                icon = BableIconType.BACK,
                contentDescription = "Back",
                onClick = onBack,
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenProfile(participant.id) }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DigitalBeingAvatar(
                    being = participant.being,
                    size = 40.dp,
                    showOnlineDot = participant.isOnline,
                )
                Column {
                    Text(
                        text = participant.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary,
                    )
                    Text(
                        text = when {
                            conversation.isTyping -> "Typing…"
                            participant.isOnline -> "Active now · ${participant.being.moodLabel}"
                            else -> "@${participant.username}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (participant.isOnline || conversation.isTyping) tokens.accentMint else tokens.textTertiary,
                    )
                }
            }
            BableIconCircleButton(
                icon = BableIconType.MORE_OPTIONS,
                contentDescription = "Conversation settings",
                onClick = { showSettingsSheet = true },
            )
        }
        HorizontalDivider(thickness = 0.8.dp, color = tokens.borderSubtle)

        // Progressive Chat Content (Skeleton -> Animated Message Bubbles)
        AnimatedContent(
            targetState = chatStage,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "chat_stage",
        ) { stage ->
            when {
                stage is ProgressiveState.Loading && stage.cached == null -> {
                    ChatMessagesSkeleton(modifier = Modifier.fillMaxSize())
                }
                stage is ProgressiveState.Error && stage.cached == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NetworkErrorRetryCard(message = stage.message, onRetry = onRetry)
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(conversation.messages, key = { it.id }) { msg ->
                            val isMe = msg.senderId == currentUserId
                            Box(modifier = Modifier.animateItem()) {
                                MessageBubbleRow(
                                    message = msg,
                                    isMe = isMe,
                                    onTapBubble = {
                                        reactTargetMessageId = if (reactTargetMessageId == msg.id) null else msg.id
                                    },
                                    showReactionPicker = reactTargetMessageId == msg.id,
                                    onSelectReaction = { emoji ->
                                        onReactMessage(msg.id, emoji)
                                        reactTargetMessageId = null
                                    },
                                )
                            }
                        }

                        if (conversation.isTyping) {
                            item(key = "typing_indicator") {
                                TypingIndicatorBubble()
                            }
                        }
                    }
                }
            }
        }

        // Composer Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.surface)
                .border(width = 0.8.dp, color = tokens.borderSubtle)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            AnimatedVisibility(visible = isRecordingVoice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(tokens.accentRoseSoft)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Recording voice note · 0:${recordingSeconds.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accentRose,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary,
                            modifier = Modifier.clickable { isRecordingVoice = false },
                        )
                        Text(
                            text = "Send",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.primary,
                            modifier = Modifier.clickable {
                                onSendVoice(recordingSeconds.coerceAtLeast(3))
                                isRecordingVoice = false
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .bablePressScale(0.90f)
                        .clip(CircleShape)
                        .background(tokens.surfaceElevated)
                        .clickable {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BableDimensionalIcon(
                        type = BableIconType.CAMERA,
                        size = 19.dp,
                        contentDescription = "Attach photo",
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(tokens.surfaceElevated)
                        .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(tokens.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_message_input"),
                        decorationBox = { inner ->
                            if (inputText.isEmpty()) {
                                Text(
                                    text = "Message ${participant.displayName.substringBefore(" ")}…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textTertiary,
                                )
                            }
                            inner()
                        },
                    )
                }

                if (inputText.isBlank()) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .bableNotificationPulse(
                                active = isRecordingVoice,
                                color = tokens.accentRose,
                                spread = 8.dp,
                            )
                            .bableInteractiveLight(
                                glowColor = if (isRecordingVoice) tokens.accentRose else tokens.primary,
                                pressedScale = 0.90f,
                                spread = 8.dp,
                            )
                            .clip(CircleShape)
                            .background(if (isRecordingVoice) tokens.accentRose else tokens.surfaceElevated)
                            .clickable { isRecordingVoice = !isRecordingVoice },
                        contentAlignment = Alignment.Center,
                    ) {
                        BableDimensionalIcon(
                            type = BableIconType.MIC,
                            size = 19.dp,
                            selected = isRecordingVoice,
                            accentColor = if (isRecordingVoice) tokens.onPrimary else tokens.primary,
                            contentDescription = "Voice message",
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .bableInteractiveLight(
                                glowColor = tokens.primary,
                                pressedScale = 0.90f,
                                restingGlowAlpha = 0.24f,
                                spread = 11.dp,
                            )
                            .testTag("chat_send_button")
                            .clip(CircleShape)
                            .background(tokens.primary)
                            .bableLuminousEdge(
                                cornerRadius = 21.dp,
                                active = true,
                                accentColor = Color.White.copy(alpha = 0.55f),
                            )
                            .clickable {
                                onSendText(inputText)
                                inputText = ""
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        BableDimensionalIcon(
                            type = BableIconType.SEND,
                            size = 18.dp,
                            selected = true,
                            accentColor = tokens.onPrimary,
                            contentDescription = "Send message",
                        )
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Conversation Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.md))
                        .clickable {
                            onOpenProfile(participant.id)
                            showSettingsSheet = false
                        }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BableDimensionalIcon(type = BableIconType.MY_BEING, size = 20.dp, selected = true)
                    Text("View Digital Being profile", style = MaterialTheme.typography.bodyLarge, color = tokens.textPrimary)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.md))
                        .clickable {
                            onToggleMute()
                            showSettingsSheet = false
                        }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BableDimensionalIcon(type = BableIconType.NOTIFICATIONS, size = 20.dp, selected = conversation.isMuted)
                    Text(
                        text = if (conversation.isMuted) "Unmute notifications" else "Mute notifications",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textPrimary,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(BableRadii.md))
                        .clickable {
                            onClearChat()
                            showSettingsSheet = false
                        }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BableDimensionalIcon(type = BableIconType.CLOSE, size = 20.dp, accentColor = tokens.accentRose)
                    Text("Clear conversation", style = MaterialTheme.typography.bodyLarge, color = tokens.accentRose)
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleRow(
    message: ChatMessage,
    isMe: Boolean,
    showReactionPicker: Boolean,
    onTapBubble: () -> Unit,
    onSelectReaction: (String) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    var playingVoice by remember(message.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
    ) {
        AnimatedVisibility(visible = showReactionPicker) {
            Row(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .bableAmbientAura(
                        active = showReactionPicker,
                        color = tokens.primary,
                        spread = 9.dp,
                        alphaMultiplier = 0.72f,
                    )
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(tokens.surfaceElevated)
                    .bableLuminousEdge(cornerRadius = BableRadii.pill, active = true)
                    .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.pill))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("🤍", "✨", "😊", "🌿", "👏").forEach { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 18.sp,
                        modifier = Modifier
                            .bablePressScale(0.84f)
                            .clickable { onSelectReaction(emoji) }
                            .padding(2.dp),
                    )
                }
            }
        }

        val bubbleBg = if (isMe) tokens.primary else tokens.surface
        val textColor = if (isMe) tokens.onPrimary else tokens.textPrimary
        val shape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (isMe) 20.dp else 6.dp,
            bottomEnd = if (isMe) 6.dp else 20.dp,
        )

        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(shape)
                .background(bubbleBg)
                .then(
                    if (isMe) {
                        Modifier.bableLuminousEdge(
                            cornerRadius = 20.dp,
                            active = true,
                            accentColor = Color.White.copy(alpha = if (tokens.isDark) 0.28f else 0.45f),
                        )
                    } else {
                        Modifier.border(1.dp, tokens.borderSubtle, shape)
                    },
                )
                .clickable(onClick = onTapBubble)
                .padding(if (message.type == MessageType.IMAGE) 6.dp else 13.dp),
        ) {
            when (message.type) {
                MessageType.IMAGE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (message.media != null) {
                            BableMediaView(
                                media = message.media,
                                contentDescription = message.text,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                MessageType.VOICE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isMe) tokens.onPrimary.copy(alpha = 0.2f) else tokens.primarySoft)
                                .clickable { playingVoice = !playingVoice },
                            contentAlignment = Alignment.Center,
                        ) {
                            BableDimensionalIcon(
                                type = if (playingVoice) BableIconType.PAUSE else BableIconType.PLAY,
                                size = 15.dp,
                                selected = true,
                                accentColor = if (isMe) tokens.onPrimary else tokens.primary,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(10, 18, 13, 22, 16, 11, 20, 14, 9, 17).forEachIndexed { i, h ->
                                val barH = if (playingVoice && i % 2 == 0) (h + 4).dp else h.dp
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(barH)
                                        .clip(CircleShape)
                                        .background(textColor.copy(alpha = if (playingVoice || i < 4) 0.9f else 0.4f)),
                                )
                            }
                        }
                        Text(
                            text = "0:${message.voiceDurationSec.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.85f),
                        )
                    }
                }
                else -> {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                    )
                }
            }
        }

        // Reaction + Timestamp + Live Delivery State
        Row(
            modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!message.reaction.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.surfaceElevated)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(text = message.reaction, fontSize = 12.sp)
                }
            }
            Text(
                text = buildString {
                    append(message.timestampLabel)
                    if (isMe) {
                        append(" · ")
                        append(message.deliveryStatus.label)
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isMe && message.deliveryStatus == MessageDeliveryStatus.SENDING -> tokens.primary
                    isMe && message.deliveryStatus == MessageDeliveryStatus.SEEN -> tokens.accentMint
                    else -> tokens.textTertiary
                },
            )
        }
    }
}

@Composable
private fun TypingIndicatorBubble() {
    val tokens = BableThemeTokens.colors
    val reducedMotion = rememberReducedMotion()
    val pulse = if (reducedMotion) {
        0.75f
    } else {
        val infinite = rememberInfiniteTransition(label = "typing")
        val value by infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
            label = "typing_alpha",
        )
        value
    }
    Row(
        modifier = Modifier
            .bableAmbientAura(
                active = true,
                color = tokens.primary,
                spread = 8.dp,
                alphaMultiplier = 0.55f,
            )
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.surface)
            .bableLuminousEdge(cornerRadius = 18.dp, active = true)
            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { idx ->
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tokens.primary.copy(alpha = if (idx == 1) 1f - pulse + 0.35f else pulse)),
            )
        }
    }
}
