package com.example.data.firebase

import android.util.Log
import com.example.data.migration.BableBackendProvider
import com.example.data.migration.BableDataMigrationManager
import com.example.data.migration.BableMigrationReport
import com.example.data.migration.BableMigrationSnapshot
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
import com.example.data.model.UserProfile
import kotlinx.coroutines.CancellationException

/**
 * Encapsulates Bable's database-agnostic migration snapshot assembly and deduplicated restore
 * logic so `FirestoreBableRepository` stays focused on live streams and domain CRUD.
 */
internal object FirestoreMigrationHelper {
    private const val TAG = "BableMigration"

    fun buildSnapshot(
        backendProvider: BableBackendProvider,
        databaseId: String,
        ownerUserId: String,
        ownerEmail: String,
        users: List<UserProfile>,
        posts: List<FeedPost>,
        pulses: List<PulseStory>,
        conversations: List<Conversation>,
        drafts: List<DraftPost>,
        notifications: List<NotificationItem>,
        followingIds: Set<String>,
        likedPostIds: Set<String>,
        savedPostIds: Set<String>,
    ): BableMigrationSnapshot = BableMigrationSnapshot(
        schemaVersion = BableMigrationSnapshot.CURRENT_SCHEMA_VERSION,
        exportedAtIso = BableDataMigrationManager.currentUtcIso(),
        sourceBackend = backendProvider.name,
        sourceDatabaseId = databaseId,
        ownerUserId = ownerUserId,
        ownerEmail = ownerEmail,
        users = users,
        posts = posts,
        pulses = pulses,
        conversations = conversations,
        drafts = drafts,
        notifications = notifications,
        followingIds = followingIds.toList(),
        likedPostIds = likedPostIds.toList(),
        savedPostIds = savedPostIds.toList(),
    )

    suspend fun importSnapshot(
        snapshot: BableMigrationSnapshot,
        currentUid: String,
        backendProvider: BableBackendProvider,
        existingPosts: List<FeedPost>,
        existingDrafts: List<DraftPost>,
        onRestoreProfile: suspend (displayName: String, bio: String) -> Unit,
        onRestoreBeing: suspend (being: DigitalBeingConfig) -> Unit,
        onPublishPost: suspend (
            type: PostType,
            mediaItems: List<MediaSource>,
            caption: String,
            textCardTitle: String?,
            locationOrVibe: String?,
            privacy: PostPrivacy,
            category: DiscoverCategory,
            filterTag: String,
        ) -> Unit,
        onSaveDraft: suspend (
            type: PostType,
            caption: String,
            mediaItems: List<MediaSource>,
            privacy: PostPrivacy,
            filterTag: String,
        ) -> Unit,
    ): BableMigrationReport {
        var importedPosts = 0
        var importedDrafts = 0
        var skipped = 0

        // 1. Restore owner profile details (displayName, bio, being) if present in snapshot
        val ownerProfile = snapshot.users.firstOrNull { it.id == snapshot.ownerUserId }
            ?: snapshot.users.firstOrNull { it.id == currentUid }
        if (ownerProfile != null) {
            runCatching {
                onRestoreProfile(ownerProfile.displayName, ownerProfile.bio)
                onRestoreBeing(ownerProfile.being)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Owner profile restore partial skip: ${err.message}")
            }
        }

        // 2. Import owner-authored posts (deduplicated by type + normalized caption)
        val existingSignatures = existingPosts
            .filter { it.authorId == currentUid }
            .map { "${it.type.name}|${it.caption.trim()}" }
            .toMutableSet()

        val postsToImport = snapshot.posts.filter {
            it.authorId == snapshot.ownerUserId || it.authorId == currentUid || snapshot.ownerUserId.isBlank()
        }
        for (post in postsToImport) {
            val sig = "${post.type.name}|${post.caption.trim()}"
            if (sig in existingSignatures) {
                skipped++
                continue
            }
            onPublishPost(
                post.type,
                post.mediaItems,
                post.caption,
                post.textCardTitle,
                post.locationOrVibe,
                post.privacy,
                post.category,
                post.filterTag,
            )
            existingSignatures.add(sig)
            importedPosts++
        }

        // 3. Import drafts (deduplicated)
        val existingDraftSigs = existingDrafts
            .map { "${it.type.name}|${it.caption.trim()}" }
            .toMutableSet()
        for (draft in snapshot.drafts) {
            val sig = "${draft.type.name}|${draft.caption.trim()}"
            if (sig in existingDraftSigs) {
                skipped++
                continue
            }
            onSaveDraft(
                draft.type,
                draft.caption,
                draft.mediaItems,
                draft.privacy,
                draft.filterTag,
            )
            existingDraftSigs.add(sig)
            importedDrafts++
        }

        return BableMigrationReport(
            action = "IMPORT",
            schemaVersion = snapshot.schemaVersion,
            usersCount = if (ownerProfile != null) 1 else 0,
            postsCount = importedPosts,
            commentsCount = 0,
            pulsesCount = 0,
            conversationsCount = 0,
            draftsCount = importedDrafts,
            skippedCount = skipped,
            details = "Migrated $importedPosts posts and $importedDrafts drafts into ${backendProvider.displayName}" +
                if (skipped > 0) " ($skipped duplicates skipped)." else ".",
        )
    }
}
