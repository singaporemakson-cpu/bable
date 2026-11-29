package com.example.data.migration

import com.example.data.model.Conversation
import com.example.data.model.DraftPost
import com.example.data.model.FeedPost
import com.example.data.model.NotificationItem
import com.example.data.model.PulseStory
import com.example.data.model.UserProfile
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

/**
 * Supported backend targets for Bable's database-agnostic repository architecture.
 * Switching to PostgreSQL, Supabase, DynamoDB, or a custom hyperscale cluster only requires
 * implementing [BableBackendRepository] and migrating a [BableMigrationSnapshot].
 */
enum class BableBackendProvider(
    val displayName: String,
    val subtitle: String,
) {
    FIREBASE_FIRESTORE(
        displayName = "Firebase Cloud Firestore",
        subtitle = "Active real-time cloud backend",
    ),
    CUSTOM_POSTGRES_API(
        displayName = "PostgreSQL / Custom REST API",
        subtitle = "Future hyperscale adapter target",
    ),
    SUPABASE_COMPATIBLE(
        displayName = "Supabase / Open SQL",
        subtitle = "Future relational adapter target",
    ),
}

/**
 * Versioned, database-agnostic export snapshot of all Bable entities.
 * Designed so users and operators can migrate profiles, posts, comments, pulses,
 * conversations, drafts, follows, likes, and saved items to any future database engine.
 */
data class BableMigrationSnapshot(
    val schemaVersion: String = CURRENT_SCHEMA_VERSION,
    val exportedAtIso: String,
    val sourceBackend: String,
    val sourceDatabaseId: String,
    val ownerUserId: String,
    val ownerEmail: String,
    val users: List<UserProfile>,
    val posts: List<FeedPost>,
    val pulses: List<PulseStory>,
    val conversations: List<Conversation>,
    val drafts: List<DraftPost>,
    val notifications: List<NotificationItem>,
    val followingIds: List<String>,
    val likedPostIds: List<String>,
    val savedPostIds: List<String>,
) {
    val totalCommentsCount: Int get() = posts.sumOf { it.comments.size }
    val totalMessagesCount: Int get() = conversations.sumOf { it.messages.size }

    companion object {
        const val CURRENT_SCHEMA_VERSION = "1.0"
    }
}

/**
 * Human-readable summary returned after exporting or importing a Bable data migration snapshot.
 */
data class BableMigrationReport(
    val action: String,
    val schemaVersion: String,
    val usersCount: Int,
    val postsCount: Int,
    val commentsCount: Int,
    val pulsesCount: Int,
    val conversationsCount: Int,
    val draftsCount: Int,
    val skippedCount: Int = 0,
    val details: String,
)

/**
 * Unified backend-agnostic repository contract.
 * UI & ViewModels depend on these service interfaces rather than raw Firestore classes,
 * enabling clean future database swaps without rewriting screens or domain models.
 */
interface BableBackendRepository :
    AuthService,
    ProfileService,
    FeedService,
    PostService,
    InteractionService,
    FollowerService,
    RelationshipService,
    MessagingService,
    NotificationService,
    MediaUploadService {

    val backendProvider: BableBackendProvider

    /** Exports a portable, versioned snapshot of all accessible account & social data. */
    suspend fun exportMigrationSnapshot(): BableMigrationSnapshot

    /**
     * Migrates/restores user-owned records from a portable [BableMigrationSnapshot] into
     * the currently active backend database (idempotent where possible).
     */
    suspend fun importMigrationSnapshot(snapshot: BableMigrationSnapshot): BableMigrationReport
}
