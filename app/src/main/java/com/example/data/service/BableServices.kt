package com.example.data.service

import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.DiscoverCategory
import com.example.data.model.DraftPost
import com.example.data.model.FeedPost
import com.example.data.model.MediaSource
import com.example.data.model.NotificationItem
import com.example.data.model.PostPrivacy
import com.example.data.model.PostType
import com.example.data.model.PulseStory
import com.example.data.model.RelationshipInfo
import com.example.data.model.RelationshipStatusType
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.StateFlow

/**
 * Typed replaceable service contracts designed for seamless future backend integration.
 * UI components never interact with mock data directly; they depend on these contracts.
 */

interface AuthService {
    val currentUserId: StateFlow<String>
    val isAuthenticated: StateFlow<Boolean>
}

interface ProfileService {
    val users: StateFlow<Map<String, UserProfile>>
    fun getProfile(userId: String): UserProfile?
    suspend fun updateCurrentUserProfile(displayName: String, bio: String)
    suspend fun updateCurrentUserBeing(being: DigitalBeingConfig)
    suspend fun updateFullProfile(
        displayName: String,
        username: String,
        pronouns: String,
        bio: String,
        website: String,
        avatarMedia: com.example.data.model.ProfileAvatarMedia,
        customization: com.example.data.model.ProfileCustomization,
        privacy: com.example.data.model.ProfilePrivacySettings,
    )
    suspend fun updateAvatarMedia(avatarMedia: com.example.data.model.ProfileAvatarMedia)
    suspend fun saveHighlight(highlight: com.example.data.model.StoryHighlight)
    suspend fun deleteHighlight(highlightId: String)
    suspend fun reorderHighlights(orderedIds: List<String>)
}

interface FeedService {
    val posts: StateFlow<List<FeedPost>>
    val pulses: StateFlow<List<PulseStory>>
    val hasMoreFeed: StateFlow<Boolean>
    suspend fun refreshFeed()
    suspend fun loadNextPage()
    suspend fun markPulseSeen(pulseId: String)
    suspend fun publishPulse(media: MediaSource, caption: String, moodTag: String?)
}

interface PostService {
    val drafts: StateFlow<List<DraftPost>>
    suspend fun publishPost(
        type: PostType,
        mediaItems: List<MediaSource>,
        caption: String,
        textCardTitle: String?,
        locationOrVibe: String?,
        privacy: PostPrivacy,
        category: DiscoverCategory,
        filterTag: String,
    ): FeedPost

    suspend fun saveDraft(
        type: PostType,
        caption: String,
        mediaItems: List<MediaSource>,
        privacy: PostPrivacy,
        filterTag: String,
    )

    suspend fun deleteDraft(draftId: String)
    suspend fun hidePost(postId: String)
}

interface InteractionService {
    suspend fun toggleLike(postId: String)
    suspend fun setLiked(postId: String)
    suspend fun toggleSave(postId: String)
    suspend fun addComment(postId: String, text: String)
    suspend fun toggleCommentLike(postId: String, commentId: String)
}

interface FollowerService {
    suspend fun toggleFollow(targetUserId: String)
    suspend fun respondToFollowRequest(notificationId: String, accept: Boolean)
}

interface RelationshipService {
    suspend fun updateRelationship(info: RelationshipInfo)
    suspend fun requestMutualLink(targetUserId: String, statusType: RelationshipStatusType)
    suspend fun respondToRelationshipRequest(notificationId: String, accept: Boolean)
}

interface MessagingService {
    val conversations: StateFlow<List<Conversation>>
    suspend fun getOrCreateConversation(participantId: String): String
    suspend fun sendTextMessage(conversationId: String, text: String)
    suspend fun sendMediaMessage(conversationId: String, media: MediaSource, caption: String = "")
    suspend fun sendVoiceMessage(conversationId: String, durationSec: Int)
    suspend fun sendPulseReply(participantId: String, pulseCaption: String, replyText: String)
    suspend fun reactToMessage(conversationId: String, messageId: String, reaction: String?)
    suspend fun markConversationRead(conversationId: String)
    suspend fun toggleMuteConversation(conversationId: String)
    suspend fun clearConversation(conversationId: String)
}

interface NotificationService {
    val notifications: StateFlow<List<NotificationItem>>
    suspend fun markAllRead()
}

interface MediaUploadService {
    suspend fun prepareMedia(localUri: String): MediaSource
}
