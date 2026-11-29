package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Conversation
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.DiscoverCategory
import com.example.data.model.DraftPost
import com.example.data.model.FeedPost
import com.example.data.model.MediaSource
import com.example.data.model.NotificationItem
import com.example.data.model.PostPrivacy
import com.example.data.model.PostType
import com.example.data.model.ProfileAvatarMedia
import com.example.data.model.ProfileCustomization
import com.example.data.model.ProfilePrivacySettings
import com.example.data.model.PulseStory
import com.example.data.model.RelationshipInfo
import com.example.data.model.RelationshipStatusType
import com.example.data.model.StoryHighlight
import com.example.data.model.UserProfile
import com.example.data.network.ConnectivityBannerState
import com.example.data.network.NetworkSimulationProfile
import com.example.data.network.ProgressiveLoadingEngine
import com.example.data.network.ProgressiveState
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.service.AuthService
import com.example.data.service.FeedService
import com.example.data.service.FollowerService
import com.example.data.service.InteractionService
import com.example.data.service.MediaUploadService
import com.example.data.service.MessagingService
import com.example.data.service.MockBableRepository
import com.example.data.service.NotificationService
import com.example.data.service.PostService
import com.example.data.service.ProfileService
import com.example.data.service.RelationshipService
import com.example.ui.theme.GlowIntensity
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BableViewModel(application: Application) : AndroidViewModel(application) {

    // Replaceable service bindings (backed by deterministic MockBableRepository in phase 1)
    private val repository = MockBableRepository()
    private val authService: AuthService = repository
    private val profileService: ProfileService = repository
    private val feedService: FeedService = repository
    private val postService: PostService = repository
    private val interactionService: InteractionService = repository
    private val followerService: FollowerService = repository
    private val relationshipService: RelationshipService = repository
    private val messagingService: MessagingService = repository
    private val notificationService: NotificationService = repository
    private val mediaUploadService: MediaUploadService = repository

    private val preferencesRepo = ThemePreferencesRepository(application.applicationContext)
    val loadingEngine = ProgressiveLoadingEngine(application.applicationContext)

    val currentUserId: StateFlow<String> = authService.currentUserId
    val users: StateFlow<Map<String, UserProfile>> = profileService.users
    val posts: StateFlow<List<FeedPost>> = feedService.posts
    val pulses: StateFlow<List<PulseStory>> = feedService.pulses
    val hasMoreFeed: StateFlow<Boolean> = feedService.hasMoreFeed
    val conversations: StateFlow<List<Conversation>> = messagingService.conversations
    val notifications: StateFlow<List<NotificationItem>> = notificationService.notifications
    val drafts: StateFlow<List<DraftPost>> = postService.drafts

    val devNetworkProfile: StateFlow<NetworkSimulationProfile> = loadingEngine.devProfile

    val connectivityState: StateFlow<ConnectivityBannerState> = combine(
        loadingEngine.systemOnline,
        loadingEngine.devProfile,
    ) { online, profile ->
        when {
            !online || profile == NetworkSimulationProfile.OFFLINE -> ConnectivityBannerState.OFFLINE
            profile == NetworkSimulationProfile.SLOW -> ConnectivityBannerState.SLOW
            else -> ConnectivityBannerState.ONLINE
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ConnectivityBannerState.ONLINE,
    )

    val appPreferences: StateFlow<AppPreferences> = preferencesRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    // Progressive Stage States per destination (supporting Stage 1-5 + Retry + Cancellation)
    private val _feedStage = MutableStateFlow<ProgressiveState<Unit>>(ProgressiveState.Ready(Unit))
    val feedStage: StateFlow<ProgressiveState<Unit>> = _feedStage.asStateFlow()

    private val _discoverStage = MutableStateFlow<ProgressiveState<Unit>>(ProgressiveState.Idle)
    val discoverStage: StateFlow<ProgressiveState<Unit>> = _discoverStage.asStateFlow()

    private val _messagesStage = MutableStateFlow<ProgressiveState<Unit>>(ProgressiveState.Idle)
    val messagesStage: StateFlow<ProgressiveState<Unit>> = _messagesStage.asStateFlow()

    private val _notificationsStage = MutableStateFlow<ProgressiveState<Unit>>(ProgressiveState.Idle)
    val notificationsStage: StateFlow<ProgressiveState<Unit>> = _notificationsStage.asStateFlow()

    private val _profileStages = MutableStateFlow<Map<String, ProgressiveState<Unit>>>(emptyMap())
    val profileStages: StateFlow<Map<String, ProgressiveState<Unit>>> = _profileStages.asStateFlow()

    private val _commentsStages = MutableStateFlow<Map<String, ProgressiveState<Unit>>>(emptyMap())
    val commentsStages: StateFlow<Map<String, ProgressiveState<Unit>>> = _commentsStages.asStateFlow()

    private val _chatStages = MutableStateFlow<Map<String, ProgressiveState<Unit>>>(emptyMap())
    val chatStages: StateFlow<Map<String, ProgressiveState<Unit>>> = _chatStages.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Track active cancellable screen jobs so leaving a screen cancels in-flight requests
    private val activeJobs = mutableMapOf<String, Job>()

    init {
        // Warm initial home feed progressively on first launch
        loadFeedProgressively(forceRefresh = false)
    }

    override fun onCleared() {
        super.onCleared()
        activeJobs.values.forEach { it.cancel() }
        loadingEngine.release()
    }

    fun cancelRequest(key: String) {
        activeJobs.remove(key)?.cancel()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun setDevNetworkProfile(profile: NetworkSimulationProfile) {
        loadingEngine.setDevProfile(profile)
        showBanner("Dev Network: ${profile.label}")
    }

    fun clearLoadingCaches() {
        loadingEngine.clearCaches()
        _discoverStage.value = ProgressiveState.Idle
        _messagesStage.value = ProgressiveState.Idle
        _notificationsStage.value = ProgressiveState.Idle
        _profileStages.value = emptyMap()
        _commentsStages.value = emptyMap()
        _chatStages.value = emptyMap()
        showBanner("Cleared in-memory caches")
    }

    fun loadFeedProgressively(forceRefresh: Boolean = false) {
        val key = "feed_home"
        activeJobs[key]?.cancel()
        activeJobs[key] = viewModelScope.launch {
            loadingEngine.executeProgressive(
                requestKey = key,
                cachedData = Unit,
                forceRefresh = forceRefresh,
                onState = { _feedStage.value = it },
                loader = { Unit },
            )
        }
    }

    fun loadDiscoverProgressively(forceRefresh: Boolean = false) {
        val key = "discover_main"
        if (!forceRefresh && _discoverStage.value is ProgressiveState.Ready) return
        activeJobs[key]?.cancel()
        activeJobs[key] = viewModelScope.launch {
            loadingEngine.executeProgressive(
                requestKey = key,
                cachedData = if (loadingEngine.isCached(key)) Unit else null,
                forceRefresh = forceRefresh,
                onState = { _discoverStage.value = it },
                loader = { Unit },
            )
        }
    }

    fun loadMessagesProgressively(forceRefresh: Boolean = false) {
        val key = "messages_inbox"
        if (!forceRefresh && _messagesStage.value is ProgressiveState.Ready) return
        activeJobs[key]?.cancel()
        activeJobs[key] = viewModelScope.launch {
            loadingEngine.executeProgressive(
                requestKey = key,
                cachedData = if (loadingEngine.isCached(key)) Unit else null,
                forceRefresh = forceRefresh,
                onState = { _messagesStage.value = it },
                loader = { Unit },
            )
        }
    }

    fun loadNotificationsProgressively(forceRefresh: Boolean = false) {
        val key = "notifications_list"
        activeJobs[key]?.cancel()
        activeJobs[key] = viewModelScope.launch {
            loadingEngine.executeProgressive(
                requestKey = key,
                cachedData = if (loadingEngine.isCached(key)) Unit else null,
                forceRefresh = forceRefresh,
                onState = { _notificationsStage.value = it },
                loader = { Unit },
            )
        }
    }

    fun loadProfileProgressively(userId: String, forceRefresh: Boolean = false) {
        val key = "profile_$userId"
        activeJobs[key]?.cancel()
        activeJobs[key] = viewModelScope.launch {
            loadingEngine.executeProgressive(
                requestKey = key,
                cachedData = if (loadingEngine.isCached(key)) Unit else null,
                forceRefresh = forceRefresh,
                onState = { state -> _profileStages.update { it + (userId to state) } },
                loader = { Unit },
            )
        }
    }

    fun loadCommentsProgressively(postId: String, forceRefresh: Boolean = false) {
        val key = "comments_$postId"
        activeJobs[key]?.cancel()
        activeJobs[key] = viewModelScope.launch {
            loadingEngine.executeProgressive(
                requestKey = key,
                cachedData = if (loadingEngine.isCached(key)) Unit else null,
                forceRefresh = forceRefresh,
                onState = { state -> _commentsStages.update { it + (postId to state) } },
                loader = { Unit },
            )
        }
    }

    fun loadChatProgressively(conversationId: String, forceRefresh: Boolean = false) {
        val key = "chat_$conversationId"
        activeJobs[key]?.cancel()
        activeJobs[key] = viewModelScope.launch {
            loadingEngine.executeProgressive(
                requestKey = key,
                cachedData = if (loadingEngine.isCached(key)) Unit else null,
                forceRefresh = forceRefresh,
                onState = { state -> _chatStages.update { it + (conversationId to state) } },
                loader = { Unit },
            )
        }
    }

    fun refreshFeed() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            loadingEngine.executeProgressive(
                requestKey = "feed_refresh",
                cachedData = Unit,
                forceRefresh = true,
                onState = { state ->
                    if (state is ProgressiveState.Error) {
                        showBanner(state.message)
                    } else if (state is ProgressiveState.Ready) {
                        showBanner("Feed synced just now")
                    }
                },
                loader = {
                    feedService.refreshFeed()
                },
            )
            _isRefreshing.value = false
        }
    }

    fun loadMorePosts() {
        if (_isLoadingMore.value || !hasMoreFeed.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            feedService.loadNextPage()
            _isLoadingMore.value = false
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch { interactionService.toggleLike(postId) }
    }

    fun doubleTapLike(postId: String) {
        viewModelScope.launch { interactionService.setLiked(postId) }
    }

    fun toggleSave(postId: String) {
        viewModelScope.launch { interactionService.toggleSave(postId) }
    }

    fun addComment(postId: String, text: String) {
        viewModelScope.launch { interactionService.addComment(postId, text) }
    }

    fun toggleCommentLike(postId: String, commentId: String) {
        viewModelScope.launch { interactionService.toggleCommentLike(postId, commentId) }
    }

    fun hidePost(postId: String) {
        viewModelScope.launch {
            postService.hidePost(postId)
            showBanner("Post hidden from your feed")
        }
    }

    fun sharePostToBeing(participantId: String, post: FeedPost, authorName: String) {
        viewModelScope.launch {
            val convId = messagingService.getOrCreateConversation(participantId)
            messagingService.sendTextMessage(
                convId,
                "Shared $authorName's moment: \"${post.caption.take(72)}\"",
            )
            showBanner("Shared moment to Messages")
        }
    }

    fun markPulseSeen(pulseId: String) {
        viewModelScope.launch { feedService.markPulseSeen(pulseId) }
    }

    fun publishPulse(media: MediaSource, caption: String, moodTag: String?) {
        viewModelScope.launch {
            feedService.publishPulse(media, caption, moodTag)
            showBanner("Your Pulse is live")
        }
    }

    fun replyToPulse(participantId: String, pulseCaption: String, replyText: String) {
        viewModelScope.launch {
            messagingService.sendPulseReply(participantId, pulseCaption, replyText)
            showBanner("Reply sent to messages")
        }
    }

    fun publishPost(
        type: PostType,
        mediaItems: List<MediaSource>,
        caption: String,
        textCardTitle: String?,
        locationOrVibe: String?,
        privacy: PostPrivacy,
        category: DiscoverCategory,
        filterTag: String,
        onPublished: () -> Unit,
    ) {
        viewModelScope.launch {
            val prepared = mediaItems.map { item ->
                if (item is MediaSource.ContentUri) mediaUploadService.prepareMedia(item.uriString) else item
            }
            postService.publishPost(
                type = type,
                mediaItems = prepared,
                caption = caption,
                textCardTitle = textCardTitle,
                locationOrVibe = locationOrVibe,
                privacy = privacy,
                category = category,
                filterTag = filterTag,
            )
            showBanner("Moment synced to Bable")
            onPublished()
        }
    }

    fun saveDraft(
        type: PostType,
        caption: String,
        mediaItems: List<MediaSource>,
        privacy: PostPrivacy,
        filterTag: String,
    ) {
        viewModelScope.launch {
            postService.saveDraft(type, caption, mediaItems, privacy, filterTag)
            showBanner("Draft saved")
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch { postService.deleteDraft(draftId) }
    }

    fun toggleFollow(targetUserId: String) {
        viewModelScope.launch { followerService.toggleFollow(targetUserId) }
    }

    fun respondToFollowRequest(notificationId: String, accept: Boolean) {
        viewModelScope.launch { followerService.respondToFollowRequest(notificationId, accept) }
    }

    fun updateProfile(displayName: String, bio: String) {
        viewModelScope.launch {
            profileService.updateCurrentUserProfile(displayName, bio)
            showBanner("Profile updated")
        }
    }

    fun updateDigitalBeing(config: DigitalBeingConfig) {
        viewModelScope.launch {
            profileService.updateCurrentUserBeing(config)
            showBanner("Digital Being synced")
        }
    }

    fun saveFullProfile(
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
    ) {
        viewModelScope.launch {
            profileService.updateFullProfile(
                displayName = displayName,
                username = username,
                pronouns = pronouns,
                bio = bio,
                website = website,
                avatarMedia = avatarMedia,
                customization = customization,
                privacy = privacy,
            )
            relationshipService.updateRelationship(relationship)
            if (pendingMutualPartnerId != null && pendingMutualStatus != null) {
                relationshipService.requestMutualLink(pendingMutualPartnerId, pendingMutualStatus)
                showBanner("Profile saved · Mutual confirmation sent")
            } else {
                showBanner("Profile synced ✨")
            }
        }
    }

    fun updateAvatarMedia(avatarMedia: ProfileAvatarMedia, feedbackMessage: String = "Profile avatar updated") {
        viewModelScope.launch {
            profileService.updateAvatarMedia(avatarMedia)
            showBanner(feedbackMessage)
        }
    }

    fun saveHighlight(highlight: StoryHighlight) {
        viewModelScope.launch {
            profileService.saveHighlight(highlight)
            showBanner("Highlight \"${highlight.title}\" saved")
        }
    }

    fun deleteHighlight(highlightId: String) {
        viewModelScope.launch {
            profileService.deleteHighlight(highlightId)
            showBanner("Highlight removed")
        }
    }

    fun reorderHighlights(orderedIds: List<String>) {
        viewModelScope.launch {
            profileService.reorderHighlights(orderedIds)
            showBanner("Highlights order updated")
        }
    }

    fun updateRelationship(info: RelationshipInfo) {
        viewModelScope.launch {
            relationshipService.updateRelationship(info)
            showBanner("Relationship preferences saved")
        }
    }

    fun requestMutualRelationshipLink(targetUserId: String, statusType: RelationshipStatusType) {
        viewModelScope.launch {
            relationshipService.requestMutualLink(targetUserId, statusType)
            showBanner("Mutual confirmation sent — check Notifications")
        }
    }

    fun respondToRelationshipRequest(notificationId: String, accept: Boolean) {
        viewModelScope.launch {
            relationshipService.respondToRelationshipRequest(notificationId, accept)
            if (accept) showBanner("Relationship mutually linked")
        }
    }

    fun openOrCreateConversation(participantId: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val id = messagingService.getOrCreateConversation(participantId)
            messagingService.markConversationRead(id)
            onReady(id)
        }
    }

    fun markConversationRead(conversationId: String) {
        viewModelScope.launch { messagingService.markConversationRead(conversationId) }
    }

    fun sendTextMessage(conversationId: String, text: String) {
        viewModelScope.launch { messagingService.sendTextMessage(conversationId, text) }
    }

    fun sendMediaMessage(conversationId: String, uriString: String, caption: String = "") {
        viewModelScope.launch {
            val media = mediaUploadService.prepareMedia(uriString)
            messagingService.sendMediaMessage(conversationId, media, caption)
        }
    }

    fun sendVoiceMessage(conversationId: String, durationSec: Int) {
        viewModelScope.launch { messagingService.sendVoiceMessage(conversationId, durationSec) }
    }

    fun reactToMessage(conversationId: String, messageId: String, reaction: String?) {
        viewModelScope.launch { messagingService.reactToMessage(conversationId, messageId, reaction) }
    }

    fun toggleMuteConversation(conversationId: String) {
        viewModelScope.launch { messagingService.toggleMuteConversation(conversationId) }
    }

    fun clearConversation(conversationId: String) {
        viewModelScope.launch {
            messagingService.clearConversation(conversationId)
            showBanner("Conversation cleared")
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { notificationService.markAllRead() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepo.setThemeMode(mode) }
    }

    fun setGlowIntensity(intensity: GlowIntensity) {
        viewModelScope.launch { preferencesRepo.setGlowIntensity(intensity) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setHapticsEnabled(enabled) }
    }

    fun setPushAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setPushAlertsEnabled(enabled) }
    }
}
