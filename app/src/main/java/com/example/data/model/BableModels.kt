package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class BeingAccessory(val label: String) {
    HALO("Halo"),
    CAT_EARS("Ears"),
    SPROUT("Sprout"),
    ANTENNA("Orb"),
    CROWN("Crown"),
    NONE("Pure"),
}

enum class BeingExpression(val label: String) {
    HAPPY("Happy"),
    DREAMY("Dreamy"),
    STARRY("Starry"),
    WINK("Wink"),
    COZY("Cozy"),
}

@Immutable
data class DigitalBeingConfig(
    val bodyColorHex: Long,
    val auraColorHex: Long,
    val cheekColorHex: Long = 0xFFFFA8BE,
    val accessory: BeingAccessory = BeingAccessory.HALO,
    val expression: BeingExpression = BeingExpression.HAPPY,
    val moodLabel: String = "In sync",
) {
    val bodyColor: Color get() = Color(bodyColorHex)
    val auraColor: Color get() = Color(auraColorHex)
    val cheekColor: Color get() = Color(cheekColorHex)
}

enum class RelationshipStatusType(val label: String) {
    SINGLE("Single"),
    IN_A_RELATIONSHIP("In a relationship"),
    ENGAGED("Engaged"),
    MARRIED("Married"),
    COMPLICATED("It's complicated"),
    CUSTOM("Custom"),
}

@Immutable
data class RelationshipInfo(
    val statusType: RelationshipStatusType = RelationshipStatusType.SINGLE,
    val customStatus: String = "",
    val isPublic: Boolean = true,
    val linkedUserId: String? = null,
    val linkedUsername: String? = null,
    val linkedDisplayName: String? = null,
    val isMutuallyConfirmed: Boolean = false,
) {
    val displayLabel: String
        get() = when {
            statusType == RelationshipStatusType.CUSTOM && customStatus.isNotBlank() -> customStatus
            else -> statusType.label
        }
}

@Immutable
data class UserProfile(
    val id: String,
    val displayName: String,
    val username: String,
    val bio: String,
    val being: DigitalBeingConfig,
    val followersCount: Int,
    val followingCount: Int,
    val postsCount: Int,
    val isFollowing: Boolean = false,
    val isOnline: Boolean = false,
    val isVerifiedBeing: Boolean = false,
    val relationship: RelationshipInfo = RelationshipInfo(),
    val interests: List<DiscoverCategory> = emptyList(),
)

enum class DiscoverCategory(val label: String) {
    ALL("For You"),
    PHOTOGRAPHY("Photography"),
    ART("Art"),
    TRAVEL("Travel"),
    MUSIC("Music"),
    CULTURE("Culture"),
    COMMUNITIES("Communities"),
}

sealed interface MediaSource {
    data class Drawable(@DrawableRes val resId: Int) : MediaSource
    data class ContentUri(val uriString: String) : MediaSource
    data class AmbientCanvas(
        val startColorHex: Long,
        val endColorHex: Long,
        val accentText: String = "",
    ) : MediaSource
}

enum class PostType(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
    TEXT("Text"),
    CAROUSEL("Carousel"),
}

enum class PostPrivacy(val label: String) {
    EVERYONE("Everyone"),
    FOLLOWERS("Synced Beings"),
    CLOSE_BEINGS("Inner Circle"),
}

@Immutable
data class CommentItem(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val authorBeing: DigitalBeingConfig,
    val text: String,
    val timestampLabel: String,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
)

@Immutable
data class FeedPost(
    val id: String,
    val authorId: String,
    val type: PostType,
    val mediaItems: List<MediaSource>,
    val caption: String,
    val textCardTitle: String? = null,
    val videoDurationLabel: String? = null,
    val locationOrVibe: String? = null,
    val timestampLabel: String,
    val likesCount: Int,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val comments: List<CommentItem> = emptyList(),
    val privacy: PostPrivacy = PostPrivacy.EVERYONE,
    val category: DiscoverCategory = DiscoverCategory.PHOTOGRAPHY,
    val filterTag: String = "Natural",
)

@Immutable
data class PulseSlide(
    val id: String,
    val media: MediaSource,
    val caption: String,
    val timestampLabel: String,
    val moodTag: String? = null,
)

@Immutable
data class PulseStory(
    val id: String,
    val userId: String,
    val slides: List<PulseSlide>,
    val isSeen: Boolean = false,
)

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    VOICE,
    PULSE_REPLY,
}

enum class MessageDeliveryStatus(val label: String) {
    SENDING("Sending…"),
    SENT("Sent"),
    DELIVERED("Delivered"),
    SEEN("Seen"),
    FAILED("Tap to retry"),
}

@Immutable
data class ChatMessage(
    val id: String,
    val senderId: String,
    val type: MessageType,
    val text: String = "",
    val media: MediaSource? = null,
    val voiceDurationSec: Int = 0,
    val timestampLabel: String,
    val isRead: Boolean = true,
    val deliveryStatus: MessageDeliveryStatus = if (isRead) MessageDeliveryStatus.SEEN else MessageDeliveryStatus.DELIVERED,
    val reaction: String? = null,
)

@Immutable
data class Conversation(
    val id: String,
    val participantId: String,
    val messages: List<ChatMessage>,
    val unreadCount: Int = 0,
    val isTyping: Boolean = false,
    val isMuted: Boolean = false,
) {
    val lastMessage: ChatMessage? get() = messages.lastOrNull()
}

enum class NotificationType {
    LIKE,
    COMMENT,
    FOLLOW,
    FOLLOW_REQUEST,
    MENTION,
    MESSAGE,
    RELATIONSHIP_REQUEST,
    RELATIONSHIP_CONFIRMED,
}

enum class NotificationGroup(val title: String) {
    TODAY("Today"),
    EARLIER("Earlier"),
}

@Immutable
data class NotificationItem(
    val id: String,
    val type: NotificationType,
    val actorId: String,
    val message: String,
    val timestampLabel: String,
    val group: NotificationGroup,
    val isRead: Boolean = false,
    val targetPostId: String? = null,
    val proposedRelationshipStatus: RelationshipStatusType? = null,
    val actionResolved: Boolean = false,
    val actionOutcomeLabel: String? = null,
)

@Immutable
data class DraftPost(
    val id: String,
    val type: PostType,
    val caption: String,
    val mediaItems: List<MediaSource>,
    val privacy: PostPrivacy,
    val filterTag: String,
    val savedAtLabel: String,
)
