package com.example.data.firebase

import com.example.data.media.BableMediaPersistence
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.ChatMessage
import com.example.data.model.CommentItem
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.DiscoverCategory
import com.example.data.model.DraftPost
import com.example.data.model.FeedPost
import com.example.data.model.HighlightCoverStyle
import com.example.data.model.MediaSource
import com.example.data.model.MessageDeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.NotificationGroup
import com.example.data.model.NotificationItem
import com.example.data.model.NotificationType
import com.example.data.model.PostPrivacy
import com.example.data.model.PostType
import com.example.data.model.ProfileAtmosphere
import com.example.data.model.ProfileAvatarMedia
import com.example.data.model.ProfileBackgroundStyle
import com.example.data.model.ProfileCustomization
import com.example.data.model.ProfileGridColumns
import com.example.data.model.ProfilePrivacySettings
import com.example.data.model.PulseSlide
import com.example.data.model.PulseStory
import com.example.data.model.RelationshipInfo
import com.example.data.model.RelationshipStatusType
import com.example.data.model.StoryHighlight
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.util.concurrent.TimeUnit

internal object FirestoreMappers {

    private val ESTIMATE = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun formatRelativeTime(timestamp: Timestamp?): String {
        val ts = timestamp ?: return "Just now"
        val diffMs = (System.currentTimeMillis() - ts.toDate().time).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
        val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
        val days = TimeUnit.MILLISECONDS.toDays(diffMs)
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m"
            hours < 24L -> "${hours}h"
            days < 7L -> "${days}d"
            else -> "${days / 7}w"
        }
    }

    fun isToday(timestamp: Timestamp?): Boolean {
        val ts = timestamp ?: return true
        val diffMs = (System.currentTimeMillis() - ts.toDate().time).coerceAtLeast(0L)
        return diffMs < TimeUnit.HOURS.toMillis(24L)
    }

    private fun Map<String, Any?>.str(key: String, default: String = ""): String =
        (this[key] as? String) ?: default

    private fun Map<String, Any?>.optStr(key: String): String? =
        (this[key] as? String)?.takeIf { it.isNotBlank() }

    private fun Map<String, Any?>.bool(key: String, default: Boolean = false): Boolean =
        (this[key] as? Boolean) ?: default

    private fun Map<String, Any?>.int(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.long(key: String, default: Long = 0L): Long =
        (this[key] as? Number)?.toLong() ?: default

    private fun Map<String, Any?>.optLong(key: String): Long? =
        (this[key] as? Number)?.toLong()

    private fun Map<String, Any?>.strList(key: String): List<String> =
        (this[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    private fun Map<String, Any?>.mapList(key: String): List<Map<String, Any?>> =
        (this[key] as? List<*>)?.mapNotNull { raw ->
            @Suppress("UNCHECKED_CAST")
            raw as? Map<String, Any?>
        } ?: emptyList()

    private inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    fun mediaSourceToMap(source: MediaSource): Map<String, Any> {
        val raw: Map<String, Any?> = when (source) {
            is MediaSource.ContentUri -> {
                val uriCap = if (BableMediaPersistence.isDataImageUri(source.uriString)) 240_000 else 1024
                val posterCap = if (BableMediaPersistence.isDataImageUri(source.posterUri)) 160_000 else 1024
                mapOf(
                    "kind" to "URI",
                    "uri" to source.uriString.take(uriCap),
                    "posterUri" to source.posterUri?.take(posterCap)?.ifBlank { null },
                    "durationLabel" to source.durationLabel?.take(24)?.ifBlank { null },
                )
            }
            is MediaSource.AmbientCanvas -> mapOf(
                "kind" to "AMBIENT",
                "startColorHex" to source.startColorHex,
                "endColorHex" to source.endColorHex,
                "accentText" to source.accentText.take(120),
            )
            is MediaSource.Drawable -> {
                val bundledKey = BableMediaPersistence.drawableResToBundledKey(source.resId)
                if (bundledKey != null) {
                    mapOf(
                        "kind" to "BUNDLED",
                        "drawableKey" to bundledKey,
                    )
                } else {
                    mapOf(
                        "kind" to "AMBIENT",
                        "startColorHex" to 0xFF9C86FAL,
                        "endColorHex" to 0xFFD9CFFFL,
                        "accentText" to "",
                    )
                }
            }
        }
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    fun mapToMediaSource(data: Map<String, Any?>): MediaSource {
        return when (data.str("kind")) {
            "URI" -> MediaSource.ContentUri(
                uriString = data.str("uri"),
                posterUri = data.optStr("posterUri"),
                durationLabel = data.optStr("durationLabel"),
            )
            "BUNDLED" -> {
                val res = BableMediaPersistence.bundledKeyToDrawableRes(data.optStr("drawableKey"))
                if (res != null) {
                    MediaSource.Drawable(res)
                } else {
                    MediaSource.AmbientCanvas(
                        startColorHex = 0xFF9C86FAL,
                        endColorHex = 0xFFD9CFFFL,
                        accentText = "",
                    )
                }
            }
            else -> MediaSource.AmbientCanvas(
                startColorHex = data.long("startColorHex", 0xFF9C86FAL),
                endColorHex = data.long("endColorHex", 0xFFD9CFFFL),
                accentText = data.str("accentText"),
            )
        }
    }

    fun highlightToMap(highlight: StoryHighlight): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "id" to highlight.id,
            "title" to highlight.title.take(32),
            "coverPhotoUri" to highlight.coverPhotoUri?.take(480),
            "coverStyle" to highlight.coverStyle.name,
            "coverAccentHex" to highlight.coverAccentHex,
            "slides" to highlight.slides.take(10).map { slideToMap(it) },
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    fun mapToHighlight(data: Map<String, Any?>): StoryHighlight {
        return StoryHighlight(
            id = data.str("id", "hl_${data.hashCode()}"),
            title = data.str("title", "Highlight"),
            coverPhotoUri = data.optStr("coverPhotoUri"),
            coverStyle = safeEnum(data.optStr("coverStyle"), HighlightCoverStyle.SPARKLE),
            coverAccentHex = data.long("coverAccentHex", 0xFF9C86FAL),
            slides = data.mapList("slides").map { mapToSlide(it) },
        )
    }

    fun slideToMap(slide: PulseSlide): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "id" to slide.id,
            "media" to mediaSourceToMap(slide.media),
            "caption" to slide.caption.take(280),
            "timestampLabel" to slide.timestampLabel.take(32),
            "moodTag" to slide.moodTag?.take(40),
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    fun mapToSlide(data: Map<String, Any?>): PulseSlide {
        @Suppress("UNCHECKED_CAST")
        val mediaMap = (data["media"] as? Map<String, Any?>) ?: emptyMap()
        return PulseSlide(
            id = data.str("id", "slide_${data.hashCode()}"),
            media = mapToMediaSource(mediaMap),
            caption = data.str("caption"),
            timestampLabel = data.str("timestampLabel", "Just now"),
            moodTag = data.optStr("moodTag"),
        )
    }

    fun newUserDocumentMap(
        uid: String,
        displayName: String,
        usernameNormalized: String,
        bio: String,
        being: DigitalBeingConfig,
        avatarPhotoUri: String? = null,
    ): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "uid" to uid,
            "displayName" to displayName.trim().take(50),
            "username" to usernameNormalized,
            "bio" to bio.trim().take(180),
            "pronouns" to "",
            "website" to "",
            "discoverable" to true,
            "privateAccount" to false,
            "showPronounsPublicly" to true,
            "showWebsitePublicly" to true,
            "allowProfileVideoAutoplay" to true,
            "showTaggedPostsPublicly" to true,
            "beingBodyColorHex" to being.bodyColorHex,
            "beingAuraColorHex" to being.auraColorHex,
            "beingCheekColorHex" to being.cheekColorHex,
            "beingAccessory" to being.accessory.name,
            "beingExpression" to being.expression.name,
            "beingMoodLabel" to being.moodLabel.take(40),
            "avatarPhotoUri" to avatarPhotoUri?.take(480),
            "avatarVideoDurationMs" to 0L,
            "avatarVideoTrimStartMs" to 0L,
            "avatarVideoTrimEndMs" to 0L,
            "preferVideoAvatar" to false,
            "atmosphere" to ProfileAtmosphere.LAVENDER.name,
            "backgroundStyle" to ProfileBackgroundStyle.SOFT_VEIL.name,
            "gridColumns" to ProfileGridColumns.CLASSIC_THREE.name,
            "showMoodChip" to true,
            "showHighlightsRow" to true,
            "relationshipStatus" to RelationshipStatusType.SINGLE.name,
            "relationshipCustomStatus" to "",
            "relationshipPublic" to true,
            "relationshipMutuallyConfirmed" to false,
            "highlights" to emptyList<Map<String, Any>>(),
            "interests" to listOf(DiscoverCategory.PHOTOGRAPHY.name, DiscoverCategory.ART.name),
            "followersCount" to 0,
            "followingCount" to 0,
            "postsCount" to 0,
            "online" to true,
            "verifiedBeing" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    fun snapshotToUserProfile(doc: DocumentSnapshot, isFollowing: Boolean): UserProfile? {
        if (!doc.exists()) return null
        val data = doc.getData(ESTIMATE) ?: return null
        val uid = doc.id
        return UserProfile(
            id = uid,
            displayName = data.str("displayName", "Bable Being"),
            username = data.str("username", "being_${uid.take(6)}"),
            bio = data.str("bio"),
            pronouns = data.str("pronouns"),
            website = data.str("website"),
            being = DigitalBeingConfig(
                bodyColorHex = data.long("beingBodyColorHex", 0xFF9C86FAL),
                auraColorHex = data.long("beingAuraColorHex", 0xFFD9CFFFL),
                cheekColorHex = data.long("beingCheekColorHex", 0xFFFFA8BEL),
                accessory = safeEnum(data.optStr("beingAccessory"), BeingAccessory.HALO),
                expression = safeEnum(data.optStr("beingExpression"), BeingExpression.HAPPY),
                moodLabel = data.str("beingMoodLabel", "In sync"),
            ),
            avatarMedia = ProfileAvatarMedia(
                photoUri = data.optStr("avatarPhotoUri"),
                videoUri = data.optStr("avatarVideoUri"),
                videoCoverUri = data.optStr("avatarVideoCoverUri"),
                videoDurationMs = data.long("avatarVideoDurationMs", 0L),
                videoTrimStartMs = data.long("avatarVideoTrimStartMs", 0L),
                videoTrimEndMs = data.long("avatarVideoTrimEndMs", 0L),
                preferVideoAvatar = data.bool("preferVideoAvatar", false),
            ),
            customization = ProfileCustomization(
                atmosphere = safeEnum(data.optStr("atmosphere"), ProfileAtmosphere.LAVENDER),
                backgroundStyle = safeEnum(data.optStr("backgroundStyle"), ProfileBackgroundStyle.SOFT_VEIL),
                accentColorHex = data.optLong("accentColorHex"),
                gridColumns = safeEnum(data.optStr("gridColumns"), ProfileGridColumns.CLASSIC_THREE),
                showMoodChip = data.bool("showMoodChip", true),
                showHighlightsRow = data.bool("showHighlightsRow", true),
            ),
            privacy = ProfilePrivacySettings(
                isPrivateAccount = data.bool("privateAccount", false),
                showPronounsPublicly = data.bool("showPronounsPublicly", true),
                showWebsitePublicly = data.bool("showWebsitePublicly", true),
                allowProfileVideoAutoplay = data.bool("allowProfileVideoAutoplay", true),
                showTaggedPostsPublicly = data.bool("showTaggedPostsPublicly", true),
            ),
            highlights = data.mapList("highlights").map { mapToHighlight(it) },
            followersCount = data.int("followersCount", 0),
            followingCount = data.int("followingCount", 0),
            postsCount = data.int("postsCount", 0),
            isFollowing = isFollowing,
            isOnline = data.bool("online", false),
            isVerifiedBeing = data.bool("verifiedBeing", false),
            relationship = RelationshipInfo(
                statusType = safeEnum(data.optStr("relationshipStatus"), RelationshipStatusType.SINGLE),
                customStatus = data.str("relationshipCustomStatus"),
                isPublic = data.bool("relationshipPublic", true),
                linkedUserId = data.optStr("relationshipLinkedUserId"),
                linkedUsername = data.optStr("relationshipLinkedUsername"),
                linkedDisplayName = data.optStr("relationshipLinkedDisplayName"),
                isMutuallyConfirmed = data.bool("relationshipMutuallyConfirmed", false),
            ),
            interests = data.strList("interests").mapNotNull { raw ->
                runCatching { enumValueOf<DiscoverCategory>(raw) }.getOrNull()
            },
        )
    }

    data class RawPostRecord(
        val post: FeedPost,
        val createdAtMillis: Long,
    )

    fun snapshotToRawPost(
        doc: DocumentSnapshot,
        likedPostIds: Set<String>,
        savedPostIds: Set<String>,
        comments: List<CommentItem>,
    ): RawPostRecord? {
        if (!doc.exists()) return null
        val data = doc.getData(ESTIMATE) ?: return null
        val createdTs = doc.getTimestamp("createdAt", ESTIMATE)
        val mediaItems = data.mapList("mediaItems").map { mapToMediaSource(it) }
        val inferredDuration = data.optStr("videoDurationLabel")
            ?: (mediaItems.firstOrNull() as? MediaSource.ContentUri)?.durationLabel
        val post = FeedPost(
            id = doc.id,
            authorId = data.str("authorId"),
            type = safeEnum(data.optStr("type"), PostType.PHOTO),
            mediaItems = mediaItems,
            caption = data.str("caption"),
            textCardTitle = data.optStr("textCardTitle"),
            videoDurationLabel = inferredDuration,
            locationOrVibe = data.optStr("locationOrVibe"),
            timestampLabel = formatRelativeTime(createdTs),
            likesCount = data.int("likesCount", 0),
            isLiked = doc.id in likedPostIds,
            isSaved = doc.id in savedPostIds,
            comments = comments,
            privacy = safeEnum(data.optStr("visibility"), PostPrivacy.EVERYONE),
            category = safeEnum(data.optStr("category"), DiscoverCategory.PHOTOGRAPHY),
            filterTag = data.str("filterTag", "Natural"),
            taggedUserIds = data.strList("taggedUserIds"),
        )
        return RawPostRecord(
            post = post,
            createdAtMillis = createdTs?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }

    data class RawCommentRecord(
        val comment: CommentItem,
        val createdAtMillis: Long,
    )

    fun snapshotToRawComment(doc: DocumentSnapshot, likedIds: Set<String>): RawCommentRecord? {
        if (!doc.exists()) return null
        val data = doc.getData(ESTIMATE) ?: return null
        val createdTs = doc.getTimestamp("createdAt", ESTIMATE)
        val comment = CommentItem(
            id = doc.id,
            authorId = data.str("authorId"),
            authorName = data.str("authorName", "Being"),
            authorUsername = data.str("authorUsername", "being"),
            authorBeing = DigitalBeingConfig(
                bodyColorHex = data.long("authorBeingBodyHex", 0xFF9C86FAL),
                auraColorHex = data.long("authorBeingAuraHex", 0xFFD9CFFFL),
                accessory = safeEnum(data.optStr("authorBeingAccessory"), BeingAccessory.HALO),
                expression = safeEnum(data.optStr("authorBeingExpression"), BeingExpression.HAPPY),
            ),
            text = data.str("text"),
            timestampLabel = formatRelativeTime(createdTs),
            likesCount = data.int("likesCount", 0),
            isLiked = doc.id in likedIds,
        )
        return RawCommentRecord(
            comment = comment,
            createdAtMillis = createdTs?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }

    data class RawStoryRecord(
        val story: PulseStory,
        val createdAtMillis: Long,
        val expiresAtMillis: Long,
    )

    fun snapshotToRawStory(doc: DocumentSnapshot, seenStoryIds: Set<String>): RawStoryRecord? {
        if (!doc.exists()) return null
        val data = doc.getData(ESTIMATE) ?: return null
        val createdTs = doc.getTimestamp("createdAt", ESTIMATE)
        val expiresTs = doc.getTimestamp("expiresAt", ESTIMATE)
        val slides = data.mapList("slides").map { mapToSlide(it) }
        if (slides.isEmpty()) return null
        return RawStoryRecord(
            story = PulseStory(
                id = doc.id,
                userId = data.str("userId"),
                slides = slides,
                isSeen = doc.id in seenStoryIds,
            ),
            createdAtMillis = createdTs?.toDate()?.time ?: System.currentTimeMillis(),
            expiresAtMillis = expiresTs?.toDate()?.time ?: (System.currentTimeMillis() + 86_400_000L),
        )
    }

    data class RawMessageRecord(
        val message: ChatMessage,
        val createdAtMillis: Long,
    )

    fun snapshotToRawMessage(doc: DocumentSnapshot): RawMessageRecord? {
        if (!doc.exists()) return null
        val data = doc.getData(ESTIMATE) ?: return null
        val createdTs = doc.getTimestamp("createdAt", ESTIMATE)
        val mediaKind = data.optStr("mediaKind")
        val mediaUri = data.optStr("mediaUri")
        val media: MediaSource? = when {
            mediaKind == "URI" && !mediaUri.isNullOrBlank() -> MediaSource.ContentUri(mediaUri)
            mediaKind == "AMBIENT" -> MediaSource.AmbientCanvas(0xFF9C86FAL, 0xFFD9CFFFL, "")
            else -> null
        }
        val read = data.bool("read", false)
        return RawMessageRecord(
            message = ChatMessage(
                id = doc.id,
                senderId = data.str("senderId"),
                type = safeEnum(data.optStr("type"), MessageType.TEXT),
                text = data.str("text"),
                media = media,
                voiceDurationSec = data.int("voiceDurationSec", 0),
                timestampLabel = formatRelativeTime(createdTs),
                isRead = read,
                deliveryStatus = if (read) MessageDeliveryStatus.SEEN else MessageDeliveryStatus.DELIVERED,
                reaction = data.optStr("reaction"),
            ),
            createdAtMillis = createdTs?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }

    fun snapshotToDraft(doc: DocumentSnapshot): DraftPost? {
        if (!doc.exists()) return null
        val data = doc.getData(ESTIMATE) ?: return null
        val updatedTs = doc.getTimestamp("updatedAt", ESTIMATE)
        return DraftPost(
            id = doc.id,
            type = safeEnum(data.optStr("type"), PostType.PHOTO),
            caption = data.str("caption"),
            mediaItems = data.mapList("mediaItems").map { mapToMediaSource(it) },
            privacy = safeEnum(data.optStr("privacy"), PostPrivacy.EVERYONE),
            filterTag = data.str("filterTag", "Natural"),
            savedAtLabel = formatRelativeTime(updatedTs),
        )
    }

    data class RawNotificationRecord(
        val item: NotificationItem,
        val createdAtMillis: Long,
    )

    fun snapshotToNotification(doc: DocumentSnapshot): RawNotificationRecord? {
        if (!doc.exists()) return null
        val data = doc.getData(ESTIMATE) ?: return null
        val createdTs = doc.getTimestamp("createdAt", ESTIMATE)
        val item = NotificationItem(
            id = doc.id,
            type = safeEnum(data.optStr("type"), NotificationType.LIKE),
            actorId = data.str("actorId"),
            message = data.str("message"),
            timestampLabel = formatRelativeTime(createdTs),
            group = if (isToday(createdTs)) NotificationGroup.TODAY else NotificationGroup.EARLIER,
            isRead = data.bool("read", false),
            targetPostId = data.optStr("targetPostId"),
            proposedRelationshipStatus = data.optStr("proposedRelationshipStatus")?.let {
                runCatching { enumValueOf<RelationshipStatusType>(it) }.getOrNull()
            },
            actionResolved = data.bool("actionResolved", false),
            actionOutcomeLabel = data.optStr("actionOutcomeLabel"),
        )
        return RawNotificationRecord(
            item = item,
            createdAtMillis = createdTs?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }
}
