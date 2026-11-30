package com.example.data.migration

import com.example.data.media.BableMediaPersistence
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.ChatMessage
import com.example.data.model.CommentItem
import com.example.data.model.Conversation
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.DiscoverCategory
import com.example.data.model.DraftPost
import com.example.data.model.FeedPost
import com.example.data.model.MediaSource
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
import com.example.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure Kotlin serializer & validator for Bable's portable JSON v1.0 migration snapshots.
 * Because snapshots use clean, documented JSON with explicit schema versions, they can be
 * imported into PostgreSQL, Supabase, MongoDB, DynamoDB, or back into Firebase Firestore.
 */
object BableDataMigrationManager {

    fun currentUtcIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date())
    }

    fun serializeSnapshot(snapshot: BableMigrationSnapshot): String {
        val root = JSONObject().apply {
            put("app", "Bable")
            put("schemaVersion", snapshot.schemaVersion)
            put("exportedAtIso", snapshot.exportedAtIso)
            put("sourceBackend", snapshot.sourceBackend)
            put("sourceDatabaseId", snapshot.sourceDatabaseId)
            put("owner", JSONObject().apply {
                put("userId", snapshot.ownerUserId)
                put("email", snapshot.ownerEmail)
            })
            put("users", JSONArray().apply {
                snapshot.users.forEach { put(userToJson(it)) }
            })
            put("posts", JSONArray().apply {
                snapshot.posts.forEach { put(postToJson(it)) }
            })
            put("pulses", JSONArray().apply {
                snapshot.pulses.forEach { put(pulseToJson(it)) }
            })
            put("conversations", JSONArray().apply {
                snapshot.conversations.forEach { put(conversationToJson(it)) }
            })
            put("drafts", JSONArray().apply {
                snapshot.drafts.forEach { put(draftToJson(it)) }
            })
            put("notifications", JSONArray().apply {
                snapshot.notifications.forEach { put(notificationToJson(it)) }
            })
            put("relationships", JSONObject().apply {
                put("followingIds", JSONArray(snapshot.followingIds))
                put("likedPostIds", JSONArray(snapshot.likedPostIds))
                put("savedPostIds", JSONArray(snapshot.savedPostIds))
            })
        }
        return root.toString(2)
    }

    fun parseSnapshot(rawJson: String): Result<BableMigrationSnapshot> = runCatching {
        val root = JSONObject(rawJson)
        val appName = root.optString("app", "")
        require(appName.equals("Bable", ignoreCase = true)) {
            "Not a valid Bable migration snapshot file."
        }
        val schemaVersion = root.optString("schemaVersion", "")
        require(schemaVersion.isNotBlank()) {
            "Snapshot is missing schemaVersion."
        }

        val ownerObj = root.optJSONObject("owner") ?: JSONObject()
        val relObj = root.optJSONObject("relationships") ?: JSONObject()

        val users = root.optJSONArray("users").toJsonObjectList().map(::jsonToUser)
        val posts = root.optJSONArray("posts").toJsonObjectList().map(::jsonToPost)
        val pulses = root.optJSONArray("pulses").toJsonObjectList().map(::jsonToPulse)
        val conversations = root.optJSONArray("conversations").toJsonObjectList().map(::jsonToConversation)
        val drafts = root.optJSONArray("drafts").toJsonObjectList().map(::jsonToDraft)
        val notifications = root.optJSONArray("notifications").toJsonObjectList().map(::jsonToNotification)

        BableMigrationSnapshot(
            schemaVersion = schemaVersion,
            exportedAtIso = root.optString("exportedAtIso", currentUtcIso()),
            sourceBackend = root.optString("sourceBackend", "UNKNOWN"),
            sourceDatabaseId = root.optString("sourceDatabaseId", ""),
            ownerUserId = ownerObj.optString("userId", ""),
            ownerEmail = ownerObj.optString("email", ""),
            users = users,
            posts = posts,
            pulses = pulses,
            conversations = conversations,
            drafts = drafts,
            notifications = notifications,
            followingIds = relObj.optJSONArray("followingIds").toStringList(),
            likedPostIds = relObj.optJSONArray("likedPostIds").toStringList(),
            savedPostIds = relObj.optJSONArray("savedPostIds").toStringList(),
        )
    }

    private fun userToJson(user: UserProfile): JSONObject = JSONObject().apply {
        put("id", user.id)
        put("displayName", user.displayName)
        put("username", user.username)
        put("bio", user.bio)
        put("pronouns", user.pronouns)
        put("website", user.website)
        put("followersCount", user.followersCount)
        put("followingCount", user.followingCount)
        put("postsCount", user.postsCount)
        put("isVerifiedBeing", user.isVerifiedBeing)
        put("being", JSONObject().apply {
            put("bodyColorHex", user.being.bodyColorHex)
            put("auraColorHex", user.being.auraColorHex)
            put("cheekColorHex", user.being.cheekColorHex)
            put("accessory", user.being.accessory.name)
            put("expression", user.being.expression.name)
            put("moodLabel", user.being.moodLabel)
        })
        put("avatarMedia", JSONObject().apply {
            put("photoUri", user.avatarMedia.photoUri ?: JSONObject.NULL)
            put("videoUri", user.avatarMedia.videoUri ?: JSONObject.NULL)
            put("videoCoverUri", user.avatarMedia.videoCoverUri ?: JSONObject.NULL)
            put("videoDurationMs", user.avatarMedia.videoDurationMs)
            put("preferVideoAvatar", user.avatarMedia.preferVideoAvatar)
        })
        put("customization", JSONObject().apply {
            put("atmosphere", user.customization.atmosphere.name)
            put("backgroundStyle", user.customization.backgroundStyle.name)
            put("accentColorHex", user.customization.accentColorHex ?: JSONObject.NULL)
            put("gridColumns", user.customization.gridColumns.name)
            put("showMoodChip", user.customization.showMoodChip)
            put("showHighlightsRow", user.customization.showHighlightsRow)
        })
        put("privacy", JSONObject().apply {
            put("isPrivateAccount", user.privacy.isPrivateAccount)
            put("showPronounsPublicly", user.privacy.showPronounsPublicly)
            put("showWebsitePublicly", user.privacy.showWebsitePublicly)
            put("allowProfileVideoAutoplay", user.privacy.allowProfileVideoAutoplay)
            put("showTaggedPostsPublicly", user.privacy.showTaggedPostsPublicly)
        })
        put("relationship", JSONObject().apply {
            put("statusType", user.relationship.statusType.name)
            put("customStatus", user.relationship.customStatus)
            put("isPublic", user.relationship.isPublic)
            put("linkedUserId", user.relationship.linkedUserId ?: JSONObject.NULL)
            put("linkedUsername", user.relationship.linkedUsername ?: JSONObject.NULL)
            put("linkedDisplayName", user.relationship.linkedDisplayName ?: JSONObject.NULL)
            put("isMutuallyConfirmed", user.relationship.isMutuallyConfirmed)
        })
    }

    private fun jsonToUser(obj: JSONObject): UserProfile {
        val beingObj = obj.optJSONObject("being") ?: JSONObject()
        val avatarObj = obj.optJSONObject("avatarMedia") ?: JSONObject()
        val custObj = obj.optJSONObject("customization") ?: JSONObject()
        val privObj = obj.optJSONObject("privacy") ?: JSONObject()
        val relObj = obj.optJSONObject("relationship") ?: JSONObject()
        return UserProfile(
            id = obj.optString("id"),
            displayName = obj.optString("displayName", "Bable Being"),
            username = obj.optString("username", "being"),
            bio = obj.optString("bio", ""),
            pronouns = obj.optString("pronouns", ""),
            website = obj.optString("website", ""),
            being = DigitalBeingConfig(
                bodyColorHex = beingObj.optLong("bodyColorHex", 0xFF9C86FAL),
                auraColorHex = beingObj.optLong("auraColorHex", 0xFFD9CFFFL),
                cheekColorHex = beingObj.optLong("cheekColorHex", 0xFFFFA8BEL),
                accessory = enumOrDefault(beingObj.optString("accessory"), BeingAccessory.HALO),
                expression = enumOrDefault(beingObj.optString("expression"), BeingExpression.HAPPY),
                moodLabel = beingObj.optString("moodLabel", "In sync"),
            ),
            avatarMedia = ProfileAvatarMedia(
                photoUri = avatarObj.optNullableString("photoUri"),
                videoUri = avatarObj.optNullableString("videoUri"),
                videoCoverUri = avatarObj.optNullableString("videoCoverUri"),
                videoDurationMs = avatarObj.optLong("videoDurationMs", 0L),
                preferVideoAvatar = avatarObj.optBoolean("preferVideoAvatar", false),
            ),
            customization = ProfileCustomization(
                atmosphere = enumOrDefault(custObj.optString("atmosphere"), ProfileAtmosphere.LAVENDER),
                backgroundStyle = enumOrDefault(custObj.optString("backgroundStyle"), ProfileBackgroundStyle.SOFT_VEIL),
                accentColorHex = if (custObj.isNull("accentColorHex")) null else custObj.optLong("accentColorHex"),
                gridColumns = enumOrDefault(custObj.optString("gridColumns"), ProfileGridColumns.CLASSIC_THREE),
                showMoodChip = custObj.optBoolean("showMoodChip", true),
                showHighlightsRow = custObj.optBoolean("showHighlightsRow", true),
            ),
            privacy = ProfilePrivacySettings(
                isPrivateAccount = privObj.optBoolean("isPrivateAccount", false),
                showPronounsPublicly = privObj.optBoolean("showPronounsPublicly", true),
                showWebsitePublicly = privObj.optBoolean("showWebsitePublicly", true),
                allowProfileVideoAutoplay = privObj.optBoolean("allowProfileVideoAutoplay", true),
                showTaggedPostsPublicly = privObj.optBoolean("showTaggedPostsPublicly", true),
            ),
            followersCount = obj.optInt("followersCount", 0),
            followingCount = obj.optInt("followingCount", 0),
            postsCount = obj.optInt("postsCount", 0),
            isVerifiedBeing = obj.optBoolean("isVerifiedBeing", false),
            relationship = RelationshipInfo(
                statusType = enumOrDefault(relObj.optString("statusType"), RelationshipStatusType.SINGLE),
                customStatus = relObj.optString("customStatus", ""),
                isPublic = relObj.optBoolean("isPublic", true),
                linkedUserId = relObj.optNullableString("linkedUserId"),
                linkedUsername = relObj.optNullableString("linkedUsername"),
                linkedDisplayName = relObj.optNullableString("linkedDisplayName"),
                isMutuallyConfirmed = relObj.optBoolean("isMutuallyConfirmed", false),
            ),
        )
    }

    private fun postToJson(post: FeedPost): JSONObject = JSONObject().apply {
        put("id", post.id)
        put("authorId", post.authorId)
        put("type", post.type.name)
        put("mediaItems", JSONArray().apply {
            post.mediaItems.forEach { put(mediaToJson(it)) }
        })
        put("caption", post.caption)
        put("textCardTitle", post.textCardTitle ?: JSONObject.NULL)
        put("videoDurationLabel", post.videoDurationLabel ?: JSONObject.NULL)
        put("locationOrVibe", post.locationOrVibe ?: JSONObject.NULL)
        put("timestampLabel", post.timestampLabel)
        put("likesCount", post.likesCount)
        put("privacy", post.privacy.name)
        put("category", post.category.name)
        put("filterTag", post.filterTag)
        put("taggedUserIds", JSONArray(post.taggedUserIds))
        put("comments", JSONArray().apply {
            post.comments.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("authorId", c.authorId)
                    put("authorName", c.authorName)
                    put("authorUsername", c.authorUsername)
                    put("text", c.text)
                    put("timestampLabel", c.timestampLabel)
                    put("likesCount", c.likesCount)
                })
            }
        })
    }

    private fun jsonToPost(obj: JSONObject): FeedPost = FeedPost(
        id = obj.optString("id"),
        authorId = obj.optString("authorId"),
        type = enumOrDefault(obj.optString("type"), PostType.PHOTO),
        mediaItems = obj.optJSONArray("mediaItems").toJsonObjectList().map(::jsonToMedia),
        caption = obj.optString("caption", ""),
        textCardTitle = obj.optNullableString("textCardTitle"),
        videoDurationLabel = obj.optNullableString("videoDurationLabel"),
        locationOrVibe = obj.optNullableString("locationOrVibe"),
        timestampLabel = obj.optString("timestampLabel", "Imported"),
        likesCount = obj.optInt("likesCount", 0),
        privacy = enumOrDefault(obj.optString("privacy"), PostPrivacy.EVERYONE),
        category = enumOrDefault(obj.optString("category"), DiscoverCategory.PHOTOGRAPHY),
        filterTag = obj.optString("filterTag", "Natural"),
        taggedUserIds = obj.optJSONArray("taggedUserIds").toStringList(),
        comments = obj.optJSONArray("comments").toJsonObjectList().map { c ->
            CommentItem(
                id = c.optString("id"),
                authorId = c.optString("authorId"),
                authorName = c.optString("authorName", "Bable Being"),
                authorUsername = c.optString("authorUsername", "being"),
                authorBeing = DigitalBeingConfig(0xFF9C86FAL, 0xFFD9CFFFL),
                text = c.optString("text", ""),
                timestampLabel = c.optString("timestampLabel", "Imported"),
                likesCount = c.optInt("likesCount", 0),
            )
        },
    )

    private fun pulseToJson(pulse: PulseStory): JSONObject = JSONObject().apply {
        put("id", pulse.id)
        put("userId", pulse.userId)
        put("slides", JSONArray().apply {
            pulse.slides.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("media", mediaToJson(s.media))
                    put("caption", s.caption)
                    put("timestampLabel", s.timestampLabel)
                    put("moodTag", s.moodTag ?: JSONObject.NULL)
                })
            }
        })
    }

    private fun jsonToPulse(obj: JSONObject): PulseStory = PulseStory(
        id = obj.optString("id"),
        userId = obj.optString("userId"),
        slides = obj.optJSONArray("slides").toJsonObjectList().map { s ->
            PulseSlide(
                id = s.optString("id"),
                media = s.optJSONObject("media")?.let(::jsonToMedia)
                    ?: MediaSource.AmbientCanvas(0xFFEDE8FF, 0xFFF9EFF6, s.optString("caption", "")),
                caption = s.optString("caption", ""),
                timestampLabel = s.optString("timestampLabel", "Imported"),
                moodTag = s.optNullableString("moodTag"),
            )
        },
    )

    private fun conversationToJson(conv: Conversation): JSONObject = JSONObject().apply {
        put("id", conv.id)
        put("participantId", conv.participantId)
        put("isMuted", conv.isMuted)
        put("messages", JSONArray().apply {
            conv.messages.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("senderId", m.senderId)
                    put("type", m.type.name)
                    put("text", m.text)
                    put("media", m.media?.let(::mediaToJson) ?: JSONObject.NULL)
                    put("voiceDurationSec", m.voiceDurationSec)
                    put("timestampLabel", m.timestampLabel)
                    put("reaction", m.reaction ?: JSONObject.NULL)
                })
            }
        })
    }

    private fun jsonToConversation(obj: JSONObject): Conversation = Conversation(
        id = obj.optString("id"),
        participantId = obj.optString("participantId"),
        isMuted = obj.optBoolean("isMuted", false),
        messages = obj.optJSONArray("messages").toJsonObjectList().map { m ->
            ChatMessage(
                id = m.optString("id"),
                senderId = m.optString("senderId"),
                type = enumOrDefault(m.optString("type"), MessageType.TEXT),
                text = m.optString("text", ""),
                media = m.optJSONObject("media")?.let(::jsonToMedia),
                voiceDurationSec = m.optInt("voiceDurationSec", 0),
                timestampLabel = m.optString("timestampLabel", "Imported"),
                reaction = m.optNullableString("reaction"),
            )
        },
    )

    private fun draftToJson(draft: DraftPost): JSONObject = JSONObject().apply {
        put("id", draft.id)
        put("type", draft.type.name)
        put("caption", draft.caption)
        put("mediaItems", JSONArray().apply {
            draft.mediaItems.forEach { put(mediaToJson(it)) }
        })
        put("privacy", draft.privacy.name)
        put("filterTag", draft.filterTag)
        put("savedAtLabel", draft.savedAtLabel)
    }

    private fun jsonToDraft(obj: JSONObject): DraftPost = DraftPost(
        id = obj.optString("id"),
        type = enumOrDefault(obj.optString("type"), PostType.PHOTO),
        caption = obj.optString("caption", ""),
        mediaItems = obj.optJSONArray("mediaItems").toJsonObjectList().map(::jsonToMedia),
        privacy = enumOrDefault(obj.optString("privacy"), PostPrivacy.EVERYONE),
        filterTag = obj.optString("filterTag", "Natural"),
        savedAtLabel = obj.optString("savedAtLabel", "Imported"),
    )

    private fun notificationToJson(notif: NotificationItem): JSONObject = JSONObject().apply {
        put("id", notif.id)
        put("type", notif.type.name)
        put("actorId", notif.actorId)
        put("message", notif.message)
        put("timestampLabel", notif.timestampLabel)
        put("isRead", notif.isRead)
        put("targetPostId", notif.targetPostId ?: JSONObject.NULL)
    }

    private fun jsonToNotification(obj: JSONObject): NotificationItem = NotificationItem(
        id = obj.optString("id"),
        type = enumOrDefault(obj.optString("type"), NotificationType.LIKE),
        actorId = obj.optString("actorId"),
        message = obj.optString("message", ""),
        timestampLabel = obj.optString("timestampLabel", "Imported"),
        group = NotificationGroup.EARLIER,
        isRead = obj.optBoolean("isRead", true),
        targetPostId = obj.optNullableString("targetPostId"),
    )

    private fun mediaToJson(media: MediaSource): JSONObject = JSONObject().apply {
        when (media) {
            is MediaSource.ContentUri -> {
                put("kind", "URI")
                put("uri", media.uriString)
                if (!media.posterUri.isNullOrBlank()) {
                    put("posterUri", media.posterUri)
                }
                if (!media.durationLabel.isNullOrBlank()) {
                    put("durationLabel", media.durationLabel)
                }
            }
            is MediaSource.Drawable -> {
                val bundledKey = BableMediaPersistence.drawableResToBundledKey(media.resId)
                if (bundledKey != null) {
                    put("kind", "BUNDLED")
                    put("drawableKey", bundledKey)
                } else {
                    put("kind", "AMBIENT")
                    put("startColorHex", 0xFFEDE8FFL)
                    put("endColorHex", 0xFFF9EFF6L)
                    put("accentText", "")
                }
            }
            is MediaSource.AmbientCanvas -> {
                put("kind", "AMBIENT")
                put("startColorHex", media.startColorHex)
                put("endColorHex", media.endColorHex)
                put("accentText", media.accentText)
            }
        }
    }

    private fun jsonToMedia(obj: JSONObject): MediaSource {
        return when (obj.optString("kind", "AMBIENT")) {
            "URI" -> MediaSource.ContentUri(
                uriString = obj.optString("uri", ""),
                posterUri = obj.optNullableString("posterUri"),
                durationLabel = obj.optNullableString("durationLabel"),
            )
            "BUNDLED" -> {
                val res = BableMediaPersistence.bundledKeyToDrawableRes(obj.optString("drawableKey"))
                if (res != null) MediaSource.Drawable(res)
                else MediaSource.AmbientCanvas(0xFFEDE8FFL, 0xFFF9EFF6L, "")
            }
            else -> MediaSource.AmbientCanvas(
                startColorHex = obj.optLong("startColorHex", 0xFFEDE8FFL),
                endColorHex = obj.optLong("endColorHex", 0xFFF9EFF6L),
                accentText = obj.optString("accentText", ""),
            )
        }
    }

    private fun JSONArray?.toJsonObjectList(): List<JSONObject> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                optJSONObject(i)?.let { add(it) }
            }
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                val value = optString(i, "")
                if (value.isNotBlank()) add(value)
            }
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key, "")
        return value.ifBlank { null }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
