package com.example.data.firebase

/**
 * Single source of truth for Bable's Cloud Firestore collection paths, subcollections,
 * well-known document IDs, and canonical field names.
 *
 * Matches `firestore.rules` and the shared Bable Web companion (`web/app.js`) 1:1.
 * Keeping every path and field constant centralized prevents typos and drift across
 * real-time listeners, writes, deep-link lookups, and migration utilities.
 */
object FirestoreSchema {

    object Collections {
        const val USERS = "users"
        const val USERNAMES = "usernames"
        const val POSTS = "posts"
        const val STORIES = "stories"
        const val CONVERSATIONS = "conversations"
        const val REPORTS = "reports"
    }

    object Subcollections {
        const val PRIVATE = "private"
        const val FOLLOWING = "following"
        const val FOLLOWERS = "followers"
        const val SAVED = "saved"
        const val LIKED_POSTS = "likedPosts"
        const val SEEN_STORIES = "seenStories"
        const val NOTIFICATIONS = "notifications"
        const val DRAFTS = "drafts"
        const val COMMENTS = "comments"
        const val LIKES = "likes"
        const val MESSAGES = "messages"
    }

    object Docs {
        const val PRIVATE_ACCOUNT = "account"
    }

    object Fields {
        // Common metadata
        const val UID = "uid"
        const val OWNER_ID = "ownerId"
        const val CREATED_AT = "createdAt"
        const val UPDATED_AT = "updatedAt"

        // Users & discovery
        const val USERNAME = "username"
        const val DISPLAY_NAME = "displayName"
        const val BIO = "bio"
        const val DISCOVERABLE = "discoverable"
        const val HIDDEN_POST_IDS = "hiddenPostIds"
        const val BLOCKED_USER_IDS = "blockedUserIds"
        const val EMAIL = "email"
        const val POSTS_COUNT = "postsCount"
        const val FOLLOWING_COUNT = "followingCount"
        const val FOLLOWERS_COUNT = "followersCount"

        // Posts & comments
        const val POST_ID = "postId"
        const val AUTHOR_ID = "authorId"
        const val VISIBILITY = "visibility"
        const val LIKES_COUNT = "likesCount"
        const val COMMENTS_COUNT = "commentsCount"

        // Stories (Pulses)
        const val USER_ID = "userId"
        const val STORY_ID = "storyId"
        const val SEEN_AT = "seenAt"
        const val EXPIRES_AT = "expiresAt"

        // Conversations & messages
        const val MEMBER_UIDS = "memberUids"
        const val UNREAD_COUNTS = "unreadCounts"
        const val MUTED_BY = "mutedBy"
        const val TYPING_BY = "typingBy"
        const val LAST_MESSAGE_AT = "lastMessageAt"
        const val LAST_MESSAGE_TEXT = "lastMessageText"
        const val LAST_MESSAGE_SENDER_ID = "lastMessageSenderId"
        const val READ = "read"
        const val REACTION = "reaction"

        // Notifications
        const val ACTION_RESOLVED = "actionResolved"
        const val ACTION_OUTCOME_LABEL = "actionOutcomeLabel"
    }
}
