package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.FirestoreBableRepository
import com.example.data.firebase.GoogleAuthManager
import com.example.data.firebase.ProfileBootstrapState
import com.example.data.firebase.UsernameAlreadyTakenException
import com.example.data.firebase.UsernameStatus
import com.example.data.links.BableDeepLinkTarget
import com.example.data.migration.BableBackendProvider
import com.example.data.migration.BableBackendRepository
import com.example.data.migration.BableDataMigrationManager
import com.example.data.migration.BableMigrationReport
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
import com.example.data.service.NotificationService
import com.example.data.service.PostService
import com.example.data.service.ProfileService
import com.example.data.service.RelationshipService
import com.example.ui.theme.GlowIntensity
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BableViewModel(
    appContext: Context,
    databaseId: String,
    userId: String,
    userEmail: String,
    userDisplayName: String = "",
    userPhotoUrl: String? = null,
) : ViewModel() {

    private val repository = FirestoreBableRepository(
        db = FirebaseFirestore.getInstance(databaseId),
        uid = userId,
        userEmail = userEmail,
        userDisplayName = userDisplayName,
        userPhotoUrl = userPhotoUrl,
        appContext = appContext.applicationContext,
        databaseId = databaseId,
    )
    private val backendRepository: BableBackendRepository = repository
    val activeBackendProvider: BableBackendProvider = backendRepository.backendProvider
    private val authService: AuthService = backendRepository
    private val profileService: ProfileService = repository
    private val feedService: FeedService = repository
    private val postService: PostService = repository
    private val interactionService: InteractionService = repository
    private val followerService: FollowerService = repository
    private val relationshipService: RelationshipService = repository
    private val messagingService: MessagingService = repository
    private val notificationService: NotificationService = repository
    private val mediaUploadService: MediaUploadService = repository

    private val preferencesRepo = ThemePreferencesRepository(appContext)
    val loadingEngine = ProgressiveLoadingEngine(appContext)

    val profileBootstrapState: StateFlow<ProfileBootstrapState> = repository.profileBootstrapState
    val lastSyncError: StateFlow<String?> = repository.lastSyncError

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

    // Progressive Stage States per destination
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

    private val _isMigrationBusy = MutableStateFlow(false)
    val isMigrationBusy: StateFlow<Boolean> = _isMigrationBusy.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _lastMigrationReport = MutableStateFlow<BableMigrationReport?>(null)
    val lastMigrationReport: StateFlow<BableMigrationReport?> = _lastMigrationReport.asStateFlow()

    private val activeJobs = mutableMapOf<String, Job>()

    init {
        loadFeedProgressively(forceRefresh = false)
    }

    override fun onCleared() {
        super.onCleared()
        activeJobs.values.forEach { it.cancel() }
        repository.close()
        loadingEngine.release()
    }

    fun signOut(context: Context) {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        repository.close()
        viewModelScope.launch {
            GoogleAuthManager.signOut(context)
        }
    }

    fun retryBootstrap() {
        repository.retryBootstrap()
    }

    suspend fun checkUsernameAvailability(rawUsername: String): UsernameStatus {
        return repository.checkUsernameAvailability(rawUsername)
    }

    suspend fun completeBeingOnboarding(
        displayName: String,
        username: String,
        bio: String,
        being: DigitalBeingConfig,
    ): Result<Unit> {
        return repository.completeBeingOnboarding(
            displayName = displayName,
            rawUsername = username,
            bio = bio,
            being = being,
        )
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

    private inline fun launchSafe(
        errorMessage: String = "Action could not be completed. Please try again.",
        crossinline block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: UsernameAlreadyTakenException) {
                showBanner(e.message ?: "That username is already taken.")
            } catch (e: Exception) {
                showBanner(errorMessage)
            }
        }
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
        repository.observeCommentsForPost(postId)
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
        repository.ensureMessagesListener(conversationId)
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
        launchSafe {
            _isLoadingMore.value = true
            try {
                feedService.loadNextPage()
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun toggleLike(postId: String) = launchSafe("Could not update like") {
        interactionService.toggleLike(postId)
    }

    fun doubleTapLike(postId: String) = launchSafe("Could not like moment") {
        interactionService.setLiked(postId)
    }

    fun toggleSave(postId: String) = launchSafe("Could not update saved state") {
        interactionService.toggleSave(postId)
    }

    fun addComment(postId: String, text: String) = launchSafe("Could not post comment") {
        interactionService.addComment(postId, text)
    }

    fun toggleCommentLike(postId: String, commentId: String) = launchSafe("Could not update comment like") {
        interactionService.toggleCommentLike(postId, commentId)
    }

    fun hidePost(postId: String) = launchSafe("Could not hide moment") {
        postService.hidePost(postId)
        showBanner("Post hidden from your feed")
    }

    fun deleteOwnPost(postId: String) = launchSafe("Could not delete moment") {
        repository.deleteOwnPost(postId)
        showBanner("Moment deleted")
    }

    fun reportPost(postId: String, reason: String = "Reported from feed") = launchSafe("Could not send report") {
        repository.reportTarget("POST", postId, reason)
        showBanner("Report submitted for review")
    }

    fun sharePostToBeing(participantId: String, post: FeedPost, authorName: String) =
        launchSafe("Could not share moment") {
            val convId = messagingService.getOrCreateConversation(participantId)
            messagingService.sendTextMessage(
                convId,
                "Shared $authorName's moment: \"${post.caption.take(72)}\"",
            )
            showBanner("Shared moment to Messages")
        }

    fun markPulseSeen(pulseId: String) = launchSafe {
        feedService.markPulseSeen(pulseId)
    }

    fun publishPulse(media: MediaSource, caption: String, moodTag: String?) =
        launchSafe("Could not publish Pulse") {
            val preparedMedia = if (media is MediaSource.ContentUri) {
                mediaUploadService.prepareMedia(media.uriString)
            } else {
                media
            }
            feedService.publishPulse(preparedMedia, caption, moodTag)
            showBanner("Your Pulse is live for 24h")
        }

    fun replyToPulse(participantId: String, pulseCaption: String, replyText: String) =
        launchSafe("Could not send reply") {
            messagingService.sendPulseReply(participantId, pulseCaption, replyText)
            showBanner("Reply sent to messages")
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
        if (_isPublishing.value) return
        viewModelScope.launch {
            _isPublishing.value = true
            try {
                val prepared = mediaItems.map { item ->
                    if (item is MediaSource.ContentUri) {
                        when (type) {
                            PostType.VIDEO -> repository.prepareVideoMedia(item.uriString)
                            PostType.CAROUSEL -> repository.prepareCarouselPhoto(item.uriString)
                            else -> mediaUploadService.prepareMedia(item.uriString)
                        }
                    } else {
                        item
                    }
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
                showBanner("Moment saved online to Bable")
                onPublished()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showBanner(e.message ?: "Could not publish moment. Check your connection.")
            } finally {
                _isPublishing.value = false
            }
        }
    }

    fun exportMigrationSnapshotJson(onReady: (json: String, report: BableMigrationReport) -> Unit) {
        if (_isMigrationBusy.value) return
        viewModelScope.launch {
            _isMigrationBusy.value = true
            try {
                val snapshot = backendRepository.exportMigrationSnapshot()
                val json = BableDataMigrationManager.serializeSnapshot(snapshot)
                val report = BableMigrationReport(
                    action = "EXPORT",
                    schemaVersion = snapshot.schemaVersion,
                    usersCount = snapshot.users.size,
                    postsCount = snapshot.posts.size,
                    commentsCount = snapshot.totalCommentsCount,
                    pulsesCount = snapshot.pulses.size,
                    conversationsCount = snapshot.conversations.size,
                    draftsCount = snapshot.drafts.size,
                    details = "Exported ${snapshot.users.size} profiles, ${snapshot.posts.size} posts, " +
                        "${snapshot.totalCommentsCount} comments, and ${snapshot.conversations.size} threads (schema v${snapshot.schemaVersion}).",
                )
                _lastMigrationReport.value = report
                onReady(json, report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showBanner(e.message ?: "Could not build migration snapshot")
            } finally {
                _isMigrationBusy.value = false
            }
        }
    }

    fun importMigrationSnapshotJson(rawJson: String) {
        if (_isMigrationBusy.value) return
        viewModelScope.launch {
            _isMigrationBusy.value = true
            try {
                val parsed = BableDataMigrationManager.parseSnapshot(rawJson).getOrElse { err ->
                    showBanner(err.message ?: "Invalid Bable migration snapshot file")
                    return@launch
                }
                val report = backendRepository.importMigrationSnapshot(parsed)
                _lastMigrationReport.value = report
                showBanner(report.details)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showBanner(e.message ?: "Migration import failed")
            } finally {
                _isMigrationBusy.value = false
            }
        }
    }

    fun resolveDeepLink(
        target: BableDeepLinkTarget,
        onResolved: (userId: String?, postId: String?) -> Unit,
    ) = launchSafe("Could not open link") {
        when (target) {
            is BableDeepLinkTarget.Profile -> {
                val uid = repository.resolveUsernameToUserId(target.username)
                if (uid != null) {
                    onResolved(uid, null)
                } else {
                    showBanner("Profile @${target.username} not found")
                }
            }
            is BableDeepLinkTarget.Post -> {
                val found = repository.ensurePostLoaded(target.postId)
                if (found) {
                    onResolved(null, target.postId)
                } else {
                    showBanner("Moment not found or private")
                }
            }
        }
    }

    fun saveDraft(
        type: PostType,
        caption: String,
        mediaItems: List<MediaSource>,
        privacy: PostPrivacy,
        filterTag: String,
    ) = launchSafe("Could not save draft") {
        postService.saveDraft(type, caption, mediaItems, privacy, filterTag)
        showBanner("Draft saved to cloud")
    }

    fun deleteDraft(draftId: String) = launchSafe("Could not delete draft") {
        postService.deleteDraft(draftId)
    }

    fun toggleFollow(targetUserId: String) = launchSafe("Could not update follow status") {
        followerService.toggleFollow(targetUserId)
    }

    fun respondToFollowRequest(notificationId: String, accept: Boolean) = launchSafe {
        followerService.respondToFollowRequest(notificationId, accept)
    }

    fun updateProfile(displayName: String, bio: String) = launchSafe("Could not update profile") {
        profileService.updateCurrentUserProfile(displayName, bio)
        showBanner("Profile updated")
    }

    fun updateDigitalBeing(config: DigitalBeingConfig) = launchSafe("Could not sync Digital Being") {
        profileService.updateCurrentUserBeing(config)
        showBanner("Digital Being synced")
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
    ) = launchSafe("Could not save profile changes") {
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
            showBanner("Profile synced")
        }
    }

    fun updateAvatarMedia(avatarMedia: ProfileAvatarMedia, feedbackMessage: String = "Profile avatar updated") =
        launchSafe("Could not update avatar") {
            profileService.updateAvatarMedia(avatarMedia)
            showBanner(feedbackMessage)
        }

    fun saveHighlight(highlight: StoryHighlight) = launchSafe("Could not save highlight") {
        profileService.saveHighlight(highlight)
        showBanner("Highlight \"${highlight.title}\" saved")
    }

    fun deleteHighlight(highlightId: String) = launchSafe("Could not remove highlight") {
        profileService.deleteHighlight(highlightId)
        showBanner("Highlight removed")
    }

    fun reorderHighlights(orderedIds: List<String>) = launchSafe("Could not reorder highlights") {
        profileService.reorderHighlights(orderedIds)
        showBanner("Highlights order updated")
    }

    fun updateRelationship(info: RelationshipInfo) = launchSafe("Could not save relationship status") {
        relationshipService.updateRelationship(info)
        showBanner("Relationship preferences saved")
    }

    fun requestMutualRelationshipLink(targetUserId: String, statusType: RelationshipStatusType) =
        launchSafe("Could not send relationship request") {
            relationshipService.requestMutualLink(targetUserId, statusType)
            showBanner("Mutual confirmation sent")
        }

    fun respondToRelationshipRequest(notificationId: String, accept: Boolean) = launchSafe {
        relationshipService.respondToRelationshipRequest(notificationId, accept)
        if (accept) showBanner("Relationship mutually linked")
    }

    fun openOrCreateConversation(participantId: String, onReady: (String) -> Unit) =
        launchSafe("Could not open conversation") {
            val id = messagingService.getOrCreateConversation(participantId)
            messagingService.markConversationRead(id)
            onReady(id)
        }

    fun markConversationRead(conversationId: String) = launchSafe {
        messagingService.markConversationRead(conversationId)
    }

    fun sendTextMessage(conversationId: String, text: String) = launchSafe("Could not send message") {
        messagingService.sendTextMessage(conversationId, text)
    }

    fun sendMediaMessage(conversationId: String, uriString: String, caption: String = "") =
        launchSafe("Could not send media") {
            val media = mediaUploadService.prepareMedia(uriString)
            messagingService.sendMediaMessage(conversationId, media, caption)
        }

    fun sendVoiceMessage(conversationId: String, durationSec: Int) = launchSafe("Could not send voice note") {
        messagingService.sendVoiceMessage(conversationId, durationSec)
    }

    fun reactToMessage(conversationId: String, messageId: String, reaction: String?) = launchSafe {
        messagingService.reactToMessage(conversationId, messageId, reaction)
    }

    fun toggleMuteConversation(conversationId: String) = launchSafe {
        messagingService.toggleMuteConversation(conversationId)
    }

    fun clearConversation(conversationId: String) = launchSafe("Could not clear messages") {
        messagingService.clearConversation(conversationId)
        showBanner("Your messages were cleared")
    }

    fun markAllNotificationsRead() = launchSafe {
        notificationService.markAllRead()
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

    companion object {
        fun factory(
            appContext: Context,
            databaseId: String,
            userId: String,
            userEmail: String,
            userDisplayName: String = "",
            userPhotoUrl: String? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                BableViewModel(
                    appContext = appContext.applicationContext,
                    databaseId = databaseId,
                    userId = userId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                    userPhotoUrl = userPhotoUrl,
                )
            }
        }
    }
}
