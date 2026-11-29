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

enum class ProfileAtmosphere(
    val label: String,
    val subtitle: String,
    val lightPrimaryHex: Long,
    val lightSecondaryHex: Long,
    val darkPrimaryHex: Long,
    val darkSecondaryHex: Long,
    val swatchHex: Long,
) {
    SOFT_PASTEL(
        label = "Soft Pastel",
        subtitle = "Warm pearl & whisper blush",
        lightPrimaryHex = 0xFFE9D8FD,
        lightSecondaryHex = 0xFFFADCE8,
        darkPrimaryHex = 0xFF6B5A9E,
        darkSecondaryHex = 0xFF8C5A76,
        swatchHex = 0xFFE6CCF8,
    ),
    LAVENDER(
        label = "Lavender",
        subtitle = "Signature Bable cosmic veil",
        lightPrimaryHex = 0xFF9C86FA,
        lightSecondaryHex = 0xFFD9CFFF,
        darkPrimaryHex = 0xFF8E79F5,
        darkSecondaryHex = 0xFF6178C7,
        swatchHex = 0xFF9C86FA,
    ),
    MIDNIGHT(
        label = "Midnight",
        subtitle = "Deep indigo & starlight blue",
        lightPrimaryHex = 0xFF8AA4E6,
        lightSecondaryHex = 0xFFADB8EE,
        darkPrimaryHex = 0xFF475B9E,
        darkSecondaryHex = 0xFF34406E,
        swatchHex = 0xFF5668A8,
    ),
    MINT(
        label = "Mint",
        subtitle = "Calm seafoam & frosted jade",
        lightPrimaryHex = 0xFF79CBB0,
        lightSecondaryHex = 0xFFC5F2E2,
        darkPrimaryHex = 0xFF4B9E85,
        darkSecondaryHex = 0xFF3E6F88,
        swatchHex = 0xFF79CBB0,
    ),
    ROSE(
        label = "Rose",
        subtitle = "Soft petal & muted dusk",
        lightPrimaryHex = 0xFFF29BB3,
        lightSecondaryHex = 0xFFFFD8E4,
        darkPrimaryHex = 0xFFB86B84,
        darkSecondaryHex = 0xFF75559E,
        swatchHex = 0xFFF29BB3,
    ),
    NEUTRAL(
        label = "Neutral",
        subtitle = "Minimalist serene stone",
        lightPrimaryHex = 0xFFD4D0DE,
        lightSecondaryHex = 0xFFE8E6EE,
        darkPrimaryHex = 0xFF58556B,
        darkSecondaryHex = 0xFF3E3C4F,
        swatchHex = 0xFFAFAAB9,
    ),
}

enum class ProfileBackgroundStyle(val label: String, val alphaScale: Float) {
    CLEAN("Clean", 0.35f),
    SOFT_VEIL("Soft Veil", 0.78f),
    COSMIC_MIST("Cosmic Mist", 1.15f),
}

enum class ProfileGridColumns(val label: String, val columns: Int) {
    CLASSIC_THREE("3-Column", 3),
    EDITORIAL_TWO("2-Column", 2),
}

@Immutable
data class ProfileAvatarMedia(
    val photoUri: String? = null,
    val videoUri: String? = null,
    val videoCoverUri: String? = null,
    val videoDurationMs: Long = 0L,
    val videoTrimStartMs: Long = 0L,
    val videoTrimEndMs: Long = 0L,
    val preferVideoAvatar: Boolean = false,
) {
    val hasCustomPhoto: Boolean get() = !photoUri.isNullOrBlank()
    val hasProfileVideo: Boolean get() = !videoUri.isNullOrBlank() && videoDurationMs in 1L..10_000L
    val activeVideoEnabled: Boolean get() = preferVideoAvatar && hasProfileVideo
    val fallbackImageUri: String? get() = if (preferVideoAvatar && !videoCoverUri.isNullOrBlank()) videoCoverUri else photoUri ?: videoCoverUri
}

@Immutable
data class ProfileCustomization(
    val atmosphere: ProfileAtmosphere = ProfileAtmosphere.LAVENDER,
    val backgroundStyle: ProfileBackgroundStyle = ProfileBackgroundStyle.SOFT_VEIL,
    val accentColorHex: Long? = null,
    val gridColumns: ProfileGridColumns = ProfileGridColumns.CLASSIC_THREE,
    val showMoodChip: Boolean = true,
    val showHighlightsRow: Boolean = true,
) {
    val customAccentColor: Color? get() = accentColorHex?.let { Color(it) }
}

@Immutable
data class ProfilePrivacySettings(
    val isPrivateAccount: Boolean = false,
    val showPronounsPublicly: Boolean = true,
    val showWebsitePublicly: Boolean = true,
    val allowProfileVideoAutoplay: Boolean = true,
    val showTaggedPostsPublicly: Boolean = true,
)

enum class HighlightCoverStyle(val label: String) {
    ORB("Orb"),
    SPARKLE("Sparkle"),
    HEART("Heart"),
    PRISM("Prism"),
    WAVE("Wave"),
    CUSTOM_PHOTO("Photo"),
}

@Immutable
data class StoryHighlight(
    val id: String,
    val title: String,
    val coverPhotoUri: String? = null,
    @DrawableRes val coverDrawableRes: Int? = null,
    val coverStyle: HighlightCoverStyle = HighlightCoverStyle.SPARKLE,
    val coverAccentHex: Long = 0xFF9C86FA,
    val slides: List<PulseSlide> = emptyList(),
) {
    val coverAccentColor: Color get() = Color(coverAccentHex)
}

@Immutable
data class UserProfile(
    val id: String,
    val displayName: String,
    val username: String,
    val bio: String,
    val pronouns: String = "",
    val website: String = "",
    val being: DigitalBeingConfig,
    val avatarMedia: ProfileAvatarMedia = ProfileAvatarMedia(),
    val customization: ProfileCustomization = ProfileCustomization(),
    val privacy: ProfilePrivacySettings = ProfilePrivacySettings(),
    val highlights: List<StoryHighlight> = emptyList(),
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
    data class ContentUri(
        val uriString: String,
        val posterUri: String? = null,
        val durationLabel: String? = null,
    ) : MediaSource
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
    val taggedUserIds: List<String> = emptyList(),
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
