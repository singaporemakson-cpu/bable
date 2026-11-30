package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.data.media.BableMediaPersistence
import com.example.data.migration.BableBackendProvider
import com.example.data.migration.BableBackendRepository
import com.example.data.migration.BableMigrationReport
import com.example.data.migration.BableMigrationSnapshot
import com.example.data.model.ChatMessage
import com.example.data.model.CommentItem
import com.example.data.model.Conversation
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.DiscoverCategory
import com.example.data.model.DraftPost
import com.example.data.model.FeedPost
import com.example.data.model.MediaSource
import com.example.data.model.MessageType
import com.example.data.model.NotificationItem
import com.example.data.model.NotificationType
import com.example.data.model.PostPrivacy
import com.example.data.model.PostType
import com.example.data.model.ProfileAvatarMedia
import com.example.data.model.ProfileCustomization
import com.example.data.model.ProfilePrivacySettings
import com.example.data.model.PulseSlide
import com.example.data.model.PulseStory
import com.example.data.model.RelationshipInfo
import com.example.data.model.RelationshipStatusType
import com.example.data.model.StoryHighlight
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
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

sealed interface ProfileBootstrapState {
    data object Loading : ProfileBootstrapState
    data object NeedsOnboarding : ProfileBootstrapState
    data class Ready(val profile: UserProfile) : ProfileBootstrapState
    data class Error(val message: String) : ProfileBootstrapState
}

class UsernameAlreadyTakenException(val normalizedUsername: String) :
    IllegalStateException("@$normalizedUsername is already taken.")

/**
 * Production real-time Cloud Firestore repository powering Bable.
 * Must always be constructed with FirebaseFirestore.getInstance(databaseId)
 * and scoped to a single authenticated Firebase Auth UID.
 */
class FirestoreBableRepository(
    private val db: FirebaseFirestore,
    private val uid: String,
    private val userEmail: String,
    private val userDisplayName: String = "",
    private val userPhotoUrl: String? = null,
    private val appContext: Context? = null,
    private val databaseId: String = "",
) : BableBackendRepository {

    override val backendProvider: BableBackendProvider = BableBackendProvider.FIREBASE_FIRESTORE

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val autoProvisioningStarted = AtomicBoolean(false)
    private val fetchedAuthorIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    // Canonical Firestore collection & owner-document shortcuts backed by FirestoreSchema
    private val usersCol get() = db.collection(FirestoreSchema.Collections.USERS)
    private val usernamesCol get() = db.collection(FirestoreSchema.Collections.USERNAMES)
    private val postsCol get() = db.collection(FirestoreSchema.Collections.POSTS)
    private val storiesCol get() = db.collection(FirestoreSchema.Collections.STORIES)
    private val conversationsCol get() = db.collection(FirestoreSchema.Collections.CONVERSATIONS)
    private val reportsCol get() = db.collection(FirestoreSchema.Collections.REPORTS)
    private val myUserDoc get() = usersCol.document(uid)

    private val _currentUserId = MutableStateFlow(uid)
    override val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(uid.isNotBlank())
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _profileBootstrapState = MutableStateFlow<ProfileBootstrapState>(ProfileBootstrapState.Loading)
    val profileBootstrapState: StateFlow<ProfileBootstrapState> = _profileBootstrapState.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    // Raw real-time stream caches
    private val _myProfileDoc = MutableStateFlow<DocumentSnapshot?>(null)
    private val _discoverUserDocs = MutableStateFlow<List<DocumentSnapshot>>(emptyList())
    private val _followingIds = MutableStateFlow<Set<String>>(emptySet())
    private val _savedPostIds = MutableStateFlow<Set<String>>(emptySet())
    private val _likedPostIds = MutableStateFlow<Set<String>>(emptySet())
    private val _likedCommentIds = MutableStateFlow<Set<String>>(emptySet())
    private val _seenStoryIds = MutableStateFlow<Set<String>>(emptySet())
    private val _hiddenPostIds = MutableStateFlow<Set<String>>(emptySet())

    private val _publicPostDocs = MutableStateFlow<List<DocumentSnapshot>>(emptyList())
    private val _myPostDocs = MutableStateFlow<List<DocumentSnapshot>>(emptyList())
    private val _commentsByPost = MutableStateFlow<Map<String, List<CommentItem>>>(emptyMap())
    private val _publicStoryDocs = MutableStateFlow<List<DocumentSnapshot>>(emptyList())
    private val _myStoryDocs = MutableStateFlow<List<DocumentSnapshot>>(emptyList())
    private val _conversationDocs = MutableStateFlow<List<DocumentSnapshot>>(emptyList())
    private val _messagesByConversation = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())

    // Public UI StateFlows matching BableServices contracts
    private val _users = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    override val users: StateFlow<Map<String, UserProfile>> = _users.asStateFlow()

    private val _posts = MutableStateFlow<List<FeedPost>>(emptyList())
    override val posts: StateFlow<List<FeedPost>> = _posts.asStateFlow()

    private val _pulses = MutableStateFlow<List<PulseStory>>(emptyList())
    override val pulses: StateFlow<List<PulseStory>> = _pulses.asStateFlow()

    private val _hasMoreFeed = MutableStateFlow(false)
    override val hasMoreFeed: StateFlow<Boolean> = _hasMoreFeed.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    override val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    override val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _drafts = MutableStateFlow<List<DraftPost>>(emptyList())
    override val drafts: StateFlow<List<DraftPost>> = _drafts.asStateFlow()

    private val commentListenerJobs = mutableMapOf<String, Job>()
    private val messageListenerJobs = mutableMapOf<String, Job>()

    init {
        startRealtimeListeners()
    }

    fun close() {
        repoScope.cancel()
    }

    private fun handleStreamError(tag: String, e: Throwable) {
        if (e is CancellationException) throw e
        if (e is FirebaseFirestoreException) {
            Log.e("FirestoreStream", "[$tag] Firestore error (${e.code}): ${e.message}", e)
            _lastSyncError.value = when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Sync paused: permission check required."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Offline — showing cached data until connection returns."
                else -> "Sync error (${e.code.name})"
            }
        } else {
            Log.e("FirestoreStream", "[$tag] Unexpected stream failure: ${e.message}", e)
        }
    }

    private fun startRealtimeListeners() {
        // 1. Own user profile document (determines Onboarding vs Main App)
        repoScope.launch {
            myUserDoc
                .snapshots()
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleStreamError("users/$uid", e)
                    _profileBootstrapState.value = ProfileBootstrapState.Error(
                        e.localizedMessage ?: "Could not load your Being profile.",
                    )
                }
                .collect { snap ->
                    _myProfileDoc.value = snap
                    if (!snap.exists()) {
                        _profileBootstrapState.value = ProfileBootstrapState.NeedsOnboarding
                        launchSilentProvisioning()
                    } else {
                        val profile = FirestoreMappers.snapshotToUserProfile(snap, isFollowing = false)
                        if (profile != null) {
                            _profileBootstrapState.value = ProfileBootstrapState.Ready(profile)
                        } else {
                            _profileBootstrapState.value = ProfileBootstrapState.NeedsOnboarding
                            launchSilentProvisioning()
                        }
                    }
                }
        }

        // 2. Owner-only private account document (hiddenPostIds)
        repoScope.launch {
            myUserDoc.collection(FirestoreSchema.Subcollections.PRIVATE)
                .document(FirestoreSchema.Docs.PRIVATE_ACCOUNT)
                .snapshots()
                .catch { e -> handleStreamError("users/$uid/private/account", e) }
                .collect { snap ->
                    if (snap.exists()) {
                        val list = (snap.get(FirestoreSchema.Fields.HIDDEN_POST_IDS) as? List<*>)
                            ?.mapNotNull { it as? String }
                            ?.toSet()
                            ?: emptySet()
                        _hiddenPostIds.value = list
                    }
                }
        }

        // 3. Discoverable user profiles
        repoScope.launch {
            usersCol
                .whereEqualTo(FirestoreSchema.Fields.DISCOVERABLE, true)
                .limit(100)
                .snapshots()
                .catch { e -> handleStreamError("users/discoverable", e) }
                .collect { snap -> _discoverUserDocs.value = snap.documents }
        }

        // 4. Following set
        repoScope.launch {
            myUserDoc.collection(FirestoreSchema.Subcollections.FOLLOWING)
                .snapshots()
                .catch { e -> handleStreamError("users/$uid/following", e) }
                .collect { snap -> _followingIds.value = snap.documents.map { it.id }.toSet() }
        }

        // 5. Saved posts set
        repoScope.launch {
            myUserDoc.collection(FirestoreSchema.Subcollections.SAVED)
                .snapshots()
                .catch { e -> handleStreamError("users/$uid/saved", e) }
                .collect { snap -> _savedPostIds.value = snap.documents.map { it.id }.toSet() }
        }

        // 6. Liked posts set
        repoScope.launch {
            myUserDoc.collection(FirestoreSchema.Subcollections.LIKED_POSTS)
                .snapshots()
                .catch { e -> handleStreamError("users/$uid/likedPosts", e) }
                .collect { snap -> _likedPostIds.value = snap.documents.map { it.id }.toSet() }
        }

        // 7. Seen stories set
        repoScope.launch {
            myUserDoc.collection(FirestoreSchema.Subcollections.SEEN_STORIES)
                .snapshots()
                .catch { e -> handleStreamError("users/$uid/seenStories", e) }
                .collect { snap -> _seenStoryIds.value = snap.documents.map { it.id }.toSet() }
        }

        // 8. Public feed posts + own posts (rules-aligned single-field filters)
        repoScope.launch {
            postsCol
                .whereEqualTo(FirestoreSchema.Fields.VISIBILITY, PostPrivacy.EVERYONE.name)
                .limit(60)
                .snapshots()
                .catch { e -> handleStreamError("posts/public", e) }
                .collect { snap ->
                    _publicPostDocs.value = snap.documents
                    ensureAuthorsLoaded(snap.documents)
                }
        }
        repoScope.launch {
            postsCol
                .whereEqualTo(FirestoreSchema.Fields.AUTHOR_ID, uid)
                .limit(60)
                .snapshots()
                .catch { e -> handleStreamError("posts/mine", e) }
                .collect { snap -> _myPostDocs.value = snap.documents }
        }

        // 9. Active 24h Pulses (public + own)
        repoScope.launch {
            storiesCol
                .whereEqualTo(FirestoreSchema.Fields.VISIBILITY, PostPrivacy.EVERYONE.name)
                .limit(40)
                .snapshots()
                .catch { e -> handleStreamError("stories/public", e) }
                .collect { snap -> _publicStoryDocs.value = snap.documents }
        }
        repoScope.launch {
            storiesCol
                .whereEqualTo(FirestoreSchema.Fields.USER_ID, uid)
                .limit(10)
                .snapshots()
                .catch { e -> handleStreamError("stories/mine", e) }
                .collect { snap -> _myStoryDocs.value = snap.documents }
        }

        // 10. Conversations where current user is a member
        repoScope.launch {
            conversationsCol
                .whereArrayContains(FirestoreSchema.Fields.MEMBER_UIDS, uid)
                .limit(50)
                .snapshots()
                .catch { e -> handleStreamError("conversations", e) }
                .collect { snap ->
                    _conversationDocs.value = snap.documents
                    snap.documents.forEach { doc -> ensureMessagesListener(doc.id) }
                }
        }

        // 11. Notifications inbox (owner-only)
        repoScope.launch {
            myUserDoc.collection(FirestoreSchema.Subcollections.NOTIFICATIONS)
                .limit(60)
                .snapshots()
                .catch { e -> handleStreamError("users/$uid/notifications", e) }
                .collect { snap ->
                    _notifications.value = snap.documents
                        .mapNotNull { FirestoreMappers.snapshotToNotification(it) }
                        .sortedByDescending { it.createdAtMillis }
                        .map { it.item }
                }
        }

        // 12. Drafts (owner-only)
        repoScope.launch {
            myUserDoc.collection(FirestoreSchema.Subcollections.DRAFTS)
                .limit(30)
                .snapshots()
                .catch { e -> handleStreamError("users/$uid/drafts", e) }
                .collect { snap ->
                    _drafts.value = snap.documents.mapNotNull { FirestoreMappers.snapshotToDraft(it) }
                }
        }

        // Combine Users map
        repoScope.launch {
            combine(_myProfileDoc, _discoverUserDocs, _followingIds) { myDoc, others, following ->
                val map = LinkedHashMap<String, UserProfile>()
                if (myDoc != null && myDoc.exists()) {
                    FirestoreMappers.snapshotToUserProfile(myDoc, isFollowing = false)?.let {
                        map[it.id] = it
                    }
                }
                others.forEach { doc ->
                    val profile = FirestoreMappers.snapshotToUserProfile(
                        doc = doc,
                        isFollowing = doc.id in following,
                    )
                    if (profile != null) {
                        map[profile.id] = profile
                    }
                }
                map
            }.collect { _users.value = it }
        }

        // Combine Posts list
        repoScope.launch {
            combine(
                combine(_publicPostDocs, _myPostDocs) { pub, mine ->
                    val merged = LinkedHashMap<String, DocumentSnapshot>()
                    mine.forEach { merged[it.id] = it }
                    pub.forEach { merged.putIfAbsent(it.id, it) }
                    merged.values.toList()
                },
                _likedPostIds,
                _savedPostIds,
                _hiddenPostIds,
                _commentsByPost,
            ) { docs, liked, saved, hidden, commentsMap ->
                docs.asSequence()
                    .filter { it.id !in hidden }
                    .mapNotNull { doc ->
                        FirestoreMappers.snapshotToRawPost(
                            doc = doc,
                            likedPostIds = liked,
                            savedPostIds = saved,
                            comments = commentsMap[doc.id].orEmpty(),
                        )
                    }
                    .sortedByDescending { it.createdAtMillis }
                    .map { it.post }
                    .toList()
            }.collect { _posts.value = it }
        }

        // Combine Active 24h Pulses
        repoScope.launch {
            combine(_publicStoryDocs, _myStoryDocs, _seenStoryIds) { pub, mine, seen ->
                val now = System.currentTimeMillis()
                val merged = LinkedHashMap<String, DocumentSnapshot>()
                mine.forEach { merged[it.id] = it }
                pub.forEach { merged.putIfAbsent(it.id, it) }
                merged.values.asSequence()
                    .mapNotNull { FirestoreMappers.snapshotToRawStory(it, seen) }
                    .filter { it.expiresAtMillis > now }
                    .sortedWith(
                        compareByDescending<FirestoreMappers.RawStoryRecord> { it.story.userId == uid }
                            .thenByDescending { it.createdAtMillis },
                    )
                    .map { it.story }
                    .toList()
            }.collect { _pulses.value = it }
        }

        // Combine Conversations with Messages
        repoScope.launch {
            combine(_conversationDocs, _messagesByConversation) { convDocs, messagesMap ->
                val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                convDocs.mapNotNull { doc ->
                    val data = doc.getData(estimate) ?: return@mapNotNull null
                    val members = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                    val otherUid = members.firstOrNull { it != uid } ?: return@mapNotNull null
                    @Suppress("UNCHECKED_CAST")
                    val unreadMap = data["unreadCounts"] as? Map<String, Any?>
                    val unread = (unreadMap?.get(uid) as? Number)?.toInt() ?: 0
                    val mutedBy = (data["mutedBy"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                    val typingBy = (data["typingBy"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                    val lastAtMillis = doc.getTimestamp("lastMessageAt", estimate)?.toDate()?.time ?: 0L
                    val messages = messagesMap[doc.id].orEmpty()
                    lastAtMillis to Conversation(
                        id = doc.id,
                        participantId = otherUid,
                        messages = messages,
                        unreadCount = unread,
                        isTyping = otherUid in typingBy,
                        isMuted = uid in mutedBy,
                    )
                }.sortedByDescending { it.first }.map { it.second }
            }.collect { _conversations.value = it }
        }
    }

    fun retryBootstrap() {
        autoProvisioningStarted.set(false)
        _profileBootstrapState.value = ProfileBootstrapState.Loading
        repoScope.launch {
            runCatching { myUserDoc.get().await() }
                .onSuccess { snap ->
                    _myProfileDoc.value = snap
                    val profile = if (snap.exists()) {
                        FirestoreMappers.snapshotToUserProfile(snap, isFollowing = false)
                    } else {
                        null
                    }
                    if (profile != null) {
                        _profileBootstrapState.value = ProfileBootstrapState.Ready(profile)
                    } else {
                        _profileBootstrapState.value = ProfileBootstrapState.NeedsOnboarding
                        launchSilentProvisioning()
                    }
                }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    _profileBootstrapState.value = ProfileBootstrapState.Error(
                        err.localizedMessage ?: "Could not connect to Bable. Check your internet and try again.",
                    )
                }
        }
    }

    /**
     * Silently creates a brand-new user's Digital Being & unique @handle in the background
     * immediately after Google Sign-In — zero long sign-up form.
     */
    private fun launchSilentProvisioning() {
        if (uid.isBlank()) return
        if (!autoProvisioningStarted.compareAndSet(false, true)) return

        repoScope.launch {
            val emailPrefix = userEmail.substringBefore("@").trim()
            val derivedDisplayName = userDisplayName.trim()
                .ifBlank { emailPrefix.replace('.', ' ').replace('_', ' ').trim() }
                .ifBlank { "Bable Being" }
                .take(50)

            val rawSeed = (userDisplayName.ifBlank { emailPrefix })
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .take(18)

            val fallbackBase = "being_${uid.take(6).lowercase().replace(Regex("[^a-z0-9]"), "x")}"
            val cleanSeed = if (rawSeed.length >= 3 && UsernameValidator.validateLocally(rawSeed) == null) {
                rawSeed
            } else {
                fallbackBase
            }

            val candidates = buildList {
                add(cleanSeed)
                val uidSuffix = uid.takeLast(4).lowercase().replace(Regex("[^a-z0-9]"), "7")
                add("${cleanSeed.take(16)}_$uidSuffix")
                repeat(4) { idx ->
                    val rand = ((uid.hashCode().toLong() + System.nanoTime() + idx * 97L) and 0x7FFFFFFFL) % 9000 + 1000
                    add("${cleanSeed.take(15)}$rand")
                }
                add(fallbackBase)
            }.distinct()

            val defaultBeing = DigitalBeingConfig(
                bodyColorHex = 0xFF9C86FAL,
                auraColorHex = 0xFFD9CFFFL,
                cheekColorHex = 0xFFFFA8BEL,
                moodLabel = "In sync",
            )

            var lastError: Throwable? = null
            for (candidate in candidates) {
                if (UsernameValidator.validateLocally(candidate) != null) continue
                val res = completeBeingOnboarding(
                    displayName = derivedDisplayName,
                    rawUsername = candidate,
                    bio = "",
                    being = defaultBeing,
                    avatarPhotoUri = userPhotoUrl,
                )
                if (res.isSuccess) {
                    return@launch
                }
                val err = res.exceptionOrNull()
                lastError = err
                if (err !is UsernameAlreadyTakenException) {
                    break
                }
            }

            autoProvisioningStarted.set(false)
            _profileBootstrapState.value = ProfileBootstrapState.Error(
                lastError?.localizedMessage ?: "Could not finish setting up your Bable account. Please try again.",
            )
        }
    }

    private fun ensureAuthorsLoaded(postDocs: List<DocumentSnapshot>) {
        val missingIds = postDocs.mapNotNull { it.getString(FirestoreSchema.Fields.AUTHOR_ID) }
            .distinct()
            .filter { authorId ->
                authorId.isNotBlank() &&
                    authorId != uid &&
                    !_users.value.containsKey(authorId) &&
                    fetchedAuthorIds.add(authorId)
            }
        if (missingIds.isEmpty()) return

        repoScope.launch {
            missingIds.forEach { authorId ->
                runCatching {
                    val doc = usersCol.document(authorId).get().await()
                    if (doc.exists()) {
                        _discoverUserDocs.update { existing ->
                            (existing.filterNot { it.id == doc.id } + doc)
                        }
                    }
                }.onFailure {
                    fetchedAuthorIds.remove(authorId)
                }
            }
        }
    }

    fun observeCommentsForPost(postId: String) {
        if (commentListenerJobs.containsKey(postId)) return
        commentListenerJobs[postId] = repoScope.launch {
            postsCol.document(postId).collection(FirestoreSchema.Subcollections.COMMENTS)
                .whereEqualTo(FirestoreSchema.Fields.POST_ID, postId)
                .limit(100)
                .snapshots()
                .catch { e -> handleStreamError("posts/$postId/comments", e) }
                .collect { snap ->
                    val liked = _likedCommentIds.value
                    val list = snap.documents
                        .mapNotNull { FirestoreMappers.snapshotToRawComment(it, liked) }
                        .sortedBy { it.createdAtMillis }
                        .map { it.comment }
                    _commentsByPost.update { it + (postId to list) }
                }
        }
    }

    fun ensureMessagesListener(conversationId: String) {
        if (messageListenerJobs.containsKey(conversationId)) return
        messageListenerJobs[conversationId] = repoScope.launch {
            conversationsCol.document(conversationId).collection(FirestoreSchema.Subcollections.MESSAGES)
                .whereArrayContains(FirestoreSchema.Fields.MEMBER_UIDS, uid)
                .limit(100)
                .snapshots()
                .catch { e -> handleStreamError("conversations/$conversationId/messages", e) }
                .collect { snap ->
                    val list = snap.documents
                        .mapNotNull { FirestoreMappers.snapshotToRawMessage(it) }
                        .sortedBy { it.createdAtMillis }
                        .map { it.message }
                    _messagesByConversation.update { it + (conversationId to list) }
                }
        }
    }

    // ---- Real-Time Username Availability & Atomic Onboarding ----

    suspend fun checkUsernameAvailability(rawInput: String): UsernameStatus {
        val localError = UsernameValidator.validateLocally(rawInput)
        if (localError != null) return localError
        val normalized = UsernameValidator.normalize(rawInput)
        val path = "usernames/$normalized"
        return try {
            val snap = db.collection("usernames").document(normalized).get().await()
            if (snap.exists()) {
                val owner = snap.getString("ownerId")
                if (owner == uid) UsernameStatus.Available(normalized)
                else UsernameStatus.Taken(normalized)
            } else {
                UsernameStatus.Available(normalized)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FirestoreUsername", "Availability check failed for $path", e)
            UsernameStatus.Invalid("Could not verify availability. Check connection.")
        }
    }

    suspend fun completeBeingOnboarding(
        displayName: String,
        rawUsername: String,
        bio: String,
        being: DigitalBeingConfig,
        avatarPhotoUri: String? = null,
    ): Result<Unit> {
        val localError = UsernameValidator.validateLocally(rawUsername)
        if (localError != null) {
            val msg = when (localError) {
                is UsernameStatus.Reserved -> "@${localError.normalized} is reserved by Bable."
                is UsernameStatus.Invalid -> localError.reason
                else -> "Please choose a valid Bable username."
            }
            return Result.failure(IllegalArgumentException(msg))
        }
        val normalized = UsernameValidator.normalize(rawUsername)
        val cleanName = displayName.trim().take(50)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name is required."))
        }

        val usernameRef = usernamesCol.document(normalized)
        val userRef = myUserDoc
        val privateRef = userRef.collection(FirestoreSchema.Subcollections.PRIVATE)
            .document(FirestoreSchema.Docs.PRIVATE_ACCOUNT)

        return try {
            db.runTransaction { tx ->
                val existingHandle = tx.get(usernameRef)
                if (existingHandle.exists() && existingHandle.getString("ownerId") != uid) {
                    throw UsernameAlreadyTakenException(normalized)
                }
                if (!existingHandle.exists()) {
                    tx.set(
                        usernameRef,
                        mapOf(
                            "ownerId" to uid,
                            "username" to normalized,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    userRef,
                    FirestoreMappers.newUserDocumentMap(
                        uid = uid,
                        displayName = cleanName,
                        usernameNormalized = normalized,
                        bio = bio,
                        being = being,
                        avatarPhotoUri = avatarPhotoUri,
                    ),
                )
                tx.set(
                    privateRef,
                    mapOf(
                        "uid" to uid,
                        "email" to userEmail.take(160),
                        "hiddenPostIds" to emptyList<String>(),
                        "blockedUserIds" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsernameAlreadyTakenException) {
            Result.failure(e)
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.WRITE, "usernames/$normalized") }
            Result.failure(e)
        }
    }

    // ---- ProfileService ----

    override fun getProfile(userId: String): UserProfile? = _users.value[userId]

    override suspend fun updateCurrentUserProfile(displayName: String, bio: String) {
        val path = "users/$uid"
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to displayName.trim().take(50).ifEmpty { "Bable Being" },
                    "bio" to bio.trim().take(180),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    override suspend fun updateCurrentUserBeing(being: DigitalBeingConfig) {
        val path = "users/$uid"
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "beingBodyColorHex" to being.bodyColorHex,
                    "beingAuraColorHex" to being.auraColorHex,
                    "beingCheekColorHex" to being.cheekColorHex,
                    "beingAccessory" to being.accessory.name,
                    "beingExpression" to being.expression.name,
                    "beingMoodLabel" to being.moodLabel.take(40),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    override suspend fun updateFullProfile(
        displayName: String,
        username: String,
        pronouns: String,
        bio: String,
        website: String,
        avatarMedia: ProfileAvatarMedia,
        customization: ProfileCustomization,
        privacy: ProfilePrivacySettings,
    ) {
        val current = _users.value[uid] ?: return
        val requestedNormalized = UsernameValidator.normalize(username)
        val usernameChanged = requestedNormalized != current.username &&
            UsernameValidator.validateLocally(requestedNormalized) == null

        val cleanName = displayName.trim().take(50).ifEmpty { current.displayName }
        val userRef = db.collection("users").document(uid)

        val updates = mutableMapOf<String, Any?>(
            "displayName" to cleanName,
            "username" to if (usernameChanged) requestedNormalized else current.username,
            "pronouns" to pronouns.trim().take(40),
            "bio" to bio.trim().take(180),
            "website" to website.trim().take(120),
            "privateAccount" to privacy.isPrivateAccount,
            "showPronounsPublicly" to privacy.showPronounsPublicly,
            "showWebsitePublicly" to privacy.showWebsitePublicly,
            "allowProfileVideoAutoplay" to privacy.allowProfileVideoAutoplay,
            "showTaggedPostsPublicly" to privacy.showTaggedPostsPublicly,
            "avatarPhotoUri" to avatarMedia.photoUri?.take(480),
            "avatarVideoUri" to avatarMedia.videoUri?.take(480),
            "avatarVideoCoverUri" to avatarMedia.videoCoverUri?.take(480),
            "avatarVideoDurationMs" to avatarMedia.videoDurationMs.coerceIn(0L, 10_000L),
            "avatarVideoTrimStartMs" to avatarMedia.videoTrimStartMs.coerceIn(0L, 10_000L),
            "avatarVideoTrimEndMs" to avatarMedia.videoTrimEndMs.coerceIn(0L, 10_000L),
            "preferVideoAvatar" to avatarMedia.preferVideoAvatar,
            "atmosphere" to customization.atmosphere.name,
            "backgroundStyle" to customization.backgroundStyle.name,
            "accentColorHex" to customization.accentColorHex,
            "gridColumns" to customization.gridColumns.name,
            "showMoodChip" to customization.showMoodChip,
            "showHighlightsRow" to customization.showHighlightsRow,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        try {
            if (usernameChanged) {
                val newRef = db.collection("usernames").document(requestedNormalized)
                val oldRef = db.collection("usernames").document(current.username)
                db.runTransaction { tx ->
                    val existing = tx.get(newRef)
                    if (existing.exists() && existing.getString("ownerId") != uid) {
                        throw UsernameAlreadyTakenException(requestedNormalized)
                    }
                    if (!existing.exists()) {
                        tx.set(
                            newRef,
                            mapOf(
                                "ownerId" to uid,
                                "username" to requestedNormalized,
                                "createdAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    tx.delete(oldRef)
                    tx.update(userRef, updates)
                }.await()
            } else {
                userRef.update(updates).await()
            }
        } catch (e: UsernameAlreadyTakenException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    override suspend fun updateAvatarMedia(avatarMedia: ProfileAvatarMedia) {
        val path = "users/$uid"
        try {
            db.collection("users").document(uid).update(
                mapOf<String, Any?>(
                    "avatarPhotoUri" to avatarMedia.photoUri?.take(480),
                    "avatarVideoUri" to avatarMedia.videoUri?.take(480),
                    "avatarVideoCoverUri" to avatarMedia.videoCoverUri?.take(480),
                    "avatarVideoDurationMs" to avatarMedia.videoDurationMs.coerceIn(0L, 10_000L),
                    "avatarVideoTrimStartMs" to avatarMedia.videoTrimStartMs.coerceIn(0L, 10_000L),
                    "avatarVideoTrimEndMs" to avatarMedia.videoTrimEndMs.coerceIn(0L, 10_000L),
                    "preferVideoAvatar" to avatarMedia.preferVideoAvatar,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    override suspend fun saveHighlight(highlight: StoryHighlight) {
        val current = _users.value[uid] ?: return
        val existingIdx = current.highlights.indexOfFirst { it.id == highlight.id }
        val updated = if (existingIdx >= 0) {
            current.highlights.toMutableList().apply { this[existingIdx] = highlight }
        } else {
            (listOf(highlight) + current.highlights).take(20)
        }
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "highlights" to updated.map { FirestoreMappers.highlightToMap(it) },
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    override suspend fun deleteHighlight(highlightId: String) {
        val current = _users.value[uid] ?: return
        val updated = current.highlights.filterNot { it.id == highlightId }
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "highlights" to updated.map { FirestoreMappers.highlightToMap(it) },
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    override suspend fun reorderHighlights(orderedIds: List<String>) {
        val current = _users.value[uid] ?: return
        val byId = current.highlights.associateBy { it.id }
        val reordered = orderedIds.mapNotNull { byId[it] } +
            current.highlights.filterNot { it.id in orderedIds }
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "highlights" to reordered.map { FirestoreMappers.highlightToMap(it) },
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    // ---- FeedService & Stories ----

    override suspend fun refreshFeed() {
        // Real-time snapshot listeners automatically stay synced; this forces a fresh check of public posts.
        try {
            val snap = postsCol
                .whereEqualTo(FirestoreSchema.Fields.VISIBILITY, PostPrivacy.EVERYONE.name)
                .limit(60)
                .get()
                .await()
            _publicPostDocs.value = snap.documents
            ensureAuthorsLoaded(snap.documents)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, FirestoreSchema.Collections.POSTS)
        }
    }

    override suspend fun loadNextPage() {
        _hasMoreFeed.value = false
    }

    override suspend fun markPulseSeen(pulseId: String) {
        if (pulseId in _seenStoryIds.value) return
        val path = "users/$uid/seenStories/$pulseId"
        try {
            myUserDoc
                .collection(FirestoreSchema.Subcollections.SEEN_STORIES).document(pulseId)
                .set(mapOf(FirestoreSchema.Fields.STORY_ID to pulseId, FirestoreSchema.Fields.SEEN_AT to FieldValue.serverTimestamp()))
                .await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    override suspend fun publishPulse(media: MediaSource, caption: String, moodTag: String?) {
        val slide = PulseSlide(
            id = "sl_${UUID.randomUUID().toString().take(8)}",
            media = media,
            caption = caption.trim().take(280),
            timestampLabel = "Just now",
            moodTag = moodTag?.trim()?.take(40)?.ifBlank { null },
        )
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))
        val existingOwn = _pulses.value.firstOrNull { it.userId == uid }
        try {
            if (existingOwn != null) {
                val mergedSlides = (existingOwn.slides + slide).takeLast(12)
                db.collection("stories").document(existingOwn.id).update(
                    mapOf(
                        "slides" to mergedSlides.map { FirestoreMappers.slideToMap(it) },
                        "expiresAt" to expiresAt,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val docRef = db.collection("stories").document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "visibility" to "EVERYONE",
                        "slides" to listOf(FirestoreMappers.slideToMap(slide)),
                        "expiresAt" to expiresAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "stories")
        }
    }

    // ---- PostService ----

    override suspend fun publishPost(
        type: PostType,
        mediaItems: List<MediaSource>,
        caption: String,
        textCardTitle: String?,
        locationOrVibe: String?,
        privacy: PostPrivacy,
        category: DiscoverCategory,
        filterTag: String,
    ): FeedPost {
        val docRef = postsCol.document()
        val videoDurationLabel = if (type == PostType.VIDEO) {
            (mediaItems.firstOrNull() as? MediaSource.ContentUri)?.durationLabel
        } else {
            null
        }
        val payloadRaw: Map<String, Any?> = mapOf(
            FirestoreSchema.Fields.AUTHOR_ID to uid,
            "type" to type.name,
            "mediaItems" to mediaItems.take(10).map { FirestoreMappers.mediaSourceToMap(it) },
            "caption" to caption.trim().take(2000),
            "textCardTitle" to textCardTitle?.trim()?.take(120)?.ifBlank { null },
            "videoDurationLabel" to videoDurationLabel?.take(24),
            "locationOrVibe" to locationOrVibe?.trim()?.take(80)?.ifBlank { null },
            FirestoreSchema.Fields.LIKES_COUNT to 0,
            FirestoreSchema.Fields.COMMENTS_COUNT to 0,
            FirestoreSchema.Fields.VISIBILITY to privacy.name,
            "category" to category.name,
            "filterTag" to filterTag.take(40),
            "taggedUserIds" to emptyList<String>(),
            FirestoreSchema.Fields.CREATED_AT to FieldValue.serverTimestamp(),
            FirestoreSchema.Fields.UPDATED_AT to FieldValue.serverTimestamp(),
        )
        val payload = payloadRaw.filterValues { it != null }.mapValues { it.value!! }
        try {
            val batch = db.batch()
            batch.set(docRef, payload)
            batch.update(
                myUserDoc,
                mapOf(
                    FirestoreSchema.Fields.POSTS_COUNT to FieldValue.increment(1L),
                    FirestoreSchema.Fields.UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "posts/${docRef.id}")
        }

        return FeedPost(
            id = docRef.id,
            authorId = uid,
            type = type,
            mediaItems = mediaItems,
            caption = caption.trim(),
            textCardTitle = textCardTitle?.ifBlank { null },
            videoDurationLabel = videoDurationLabel,
            locationOrVibe = locationOrVibe?.ifBlank { null },
            timestampLabel = "Just now",
            likesCount = 0,
            privacy = privacy,
            category = category,
            filterTag = filterTag,
        )
    }

    suspend fun deleteOwnPost(postId: String) {
        val post = _posts.value.firstOrNull { it.id == postId } ?: return
        if (post.authorId != uid) return
        val currentPostsCount = _users.value[uid]?.postsCount ?: 0
        try {
            val batch = db.batch()
            batch.delete(postsCol.document(postId))
            if (currentPostsCount > 0) {
                batch.update(
                    myUserDoc,
                    mapOf(
                        FirestoreSchema.Fields.POSTS_COUNT to FieldValue.increment(-1L),
                        FirestoreSchema.Fields.UPDATED_AT to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "posts/$postId")
        }
    }

    suspend fun reportTarget(targetType: String, targetId: String, reason: String) {
        val docRef = reportsCol.document()
        try {
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to reason.trim().take(300).ifEmpty { "Inappropriate content" },
                    FirestoreSchema.Fields.CREATED_AT to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports/${docRef.id}")
        }
    }

    override suspend fun saveDraft(
        type: PostType,
        caption: String,
        mediaItems: List<MediaSource>,
        privacy: PostPrivacy,
        filterTag: String,
    ) {
        val docRef = myUserDoc.collection(FirestoreSchema.Subcollections.DRAFTS).document()
        try {
            docRef.set(
                mapOf(
                    "type" to type.name,
                    "caption" to caption.trim().take(2000),
                    "mediaItems" to mediaItems.take(10).map { FirestoreMappers.mediaSourceToMap(it) },
                    "privacy" to privacy.name,
                    "filterTag" to filterTag.take(40),
                    FirestoreSchema.Fields.UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/drafts/${docRef.id}")
        }
    }

    override suspend fun deleteDraft(draftId: String) {
        try {
            myUserDoc.collection(FirestoreSchema.Subcollections.DRAFTS).document(draftId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/drafts/$draftId")
        }
    }

    override suspend fun hidePost(postId: String) {
        val next = (_hiddenPostIds.value + postId).take(200).toList()
        val ref = myUserDoc.collection(FirestoreSchema.Subcollections.PRIVATE)
            .document(FirestoreSchema.Docs.PRIVATE_ACCOUNT)
        try {
            ref.set(
                mapOf(
                    FirestoreSchema.Fields.UID to uid,
                    FirestoreSchema.Fields.EMAIL to userEmail.take(160),
                    FirestoreSchema.Fields.HIDDEN_POST_IDS to next,
                    FirestoreSchema.Fields.BLOCKED_USER_IDS to emptyList<String>(),
                    FirestoreSchema.Fields.UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/private/account")
        }
    }

    // ---- InteractionService ----

    override suspend fun toggleLike(postId: String) {
        val currentlyLiked = postId in _likedPostIds.value
        setLikeState(postId, shouldLike = !currentlyLiked)
    }

    override suspend fun setLiked(postId: String) {
        if (postId !in _likedPostIds.value) {
            setLikeState(postId, shouldLike = true)
        }
    }

    private suspend fun setLikeState(postId: String, shouldLike: Boolean) {
        val postRef = db.collection("posts").document(postId)
        val postLikeRef = postRef.collection("likes").document(uid)
        val userLikedRef = db.collection("users").document(uid).collection("likedPosts").document(postId)
        val targetPost = _posts.value.firstOrNull { it.id == postId }
        val delta = if (shouldLike) 1L else -1L
        if (!shouldLike && (targetPost?.likesCount ?: 0) <= 0) return

        try {
            val batch = db.batch()
            if (shouldLike) {
                batch.set(postLikeRef, mapOf("uid" to uid, "createdAt" to FieldValue.serverTimestamp()))
                batch.set(userLikedRef, mapOf("postId" to postId, "createdAt" to FieldValue.serverTimestamp()))
            } else {
                batch.delete(postLikeRef)
                batch.delete(userLikedRef)
            }
            batch.update(
                postRef,
                mapOf(
                    "likesCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            if (shouldLike && targetPost != null && targetPost.authorId != uid) {
                sendNotification(
                    recipientId = targetPost.authorId,
                    type = NotificationType.LIKE,
                    message = "liked your moment",
                    targetPostId = postId,
                )
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "posts/$postId/likes/$uid")
        }
    }

    override suspend fun toggleSave(postId: String) {
        val savedRef = db.collection("users").document(uid).collection("saved").document(postId)
        val currentlySaved = postId in _savedPostIds.value
        try {
            if (currentlySaved) {
                savedRef.delete().await()
            } else {
                savedRef.set(mapOf("postId" to postId, "savedAt" to FieldValue.serverTimestamp())).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/saved/$postId")
        }
    }

    override suspend fun addComment(postId: String, text: String) {
        val trimmed = text.trim().take(500)
        if (trimmed.isEmpty()) return
        val me = _users.value[uid] ?: return
        val postRef = db.collection("posts").document(postId)
        val commentRef = postRef.collection("comments").document()
        val targetPost = _posts.value.firstOrNull { it.id == postId }

        try {
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to me.displayName.take(50),
                    "authorUsername" to me.username.take(30),
                    "authorBeingBodyHex" to me.being.bodyColorHex,
                    "authorBeingAuraHex" to me.being.auraColorHex,
                    "authorBeingAccessory" to me.being.accessory.name,
                    "authorBeingExpression" to me.being.expression.name,
                    "text" to trimmed,
                    "likesCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            if (targetPost != null && targetPost.authorId != uid) {
                sendNotification(
                    recipientId = targetPost.authorId,
                    type = NotificationType.COMMENT,
                    message = "commented: \"${trimmed.take(64)}\"",
                    targetPostId = postId,
                )
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "posts/$postId/comments/${commentRef.id}")
        }
    }

    override suspend fun toggleCommentLike(postId: String, commentId: String) {
        val currentlyLiked = commentId in _likedCommentIds.value
        val delta = if (currentlyLiked) -1L else 1L
        val currentLikes = _commentsByPost.value[postId]?.firstOrNull { it.id == commentId }?.likesCount ?: 0
        if (currentlyLiked && currentLikes <= 0) return

        try {
            db.collection("posts").document(postId)
                .collection("comments").document(commentId)
                .update("likesCount", FieldValue.increment(delta))
                .await()
            _likedCommentIds.update { if (currentlyLiked) it - commentId else it + commentId }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "posts/$postId/comments/$commentId")
        }
    }

    // ---- FollowerService ----

    override suspend fun toggleFollow(targetUserId: String) {
        if (targetUserId == uid) return
        val currentlyFollowing = targetUserId in _followingIds.value
        val myFollowingRef = db.collection("users").document(uid).collection("following").document(targetUserId)
        val targetFollowerRef = db.collection("users").document(targetUserId).collection("followers").document(uid)
        val myUserRef = db.collection("users").document(uid)
        val targetUserRef = db.collection("users").document(targetUserId)

        val delta = if (currentlyFollowing) -1L else 1L
        val myFollowingCount = _users.value[uid]?.followingCount ?: 0
        val targetFollowersCount = _users.value[targetUserId]?.followersCount ?: 0
        if (currentlyFollowing && (myFollowingCount <= 0 || targetFollowersCount <= 0)) return

        try {
            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(myFollowingRef)
                batch.delete(targetFollowerRef)
            } else {
                batch.set(myFollowingRef, mapOf("uid" to targetUserId, "createdAt" to FieldValue.serverTimestamp()))
                batch.set(targetFollowerRef, mapOf("uid" to uid, "createdAt" to FieldValue.serverTimestamp()))
            }
            batch.update(
                myUserRef,
                mapOf(
                    "followingCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                targetUserRef,
                mapOf(
                    "followersCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            if (!currentlyFollowing) {
                sendNotification(
                    recipientId = targetUserId,
                    type = NotificationType.FOLLOW,
                    message = "synced with your Being",
                )
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/following/$targetUserId")
        }
    }

    override suspend fun respondToFollowRequest(notificationId: String, accept: Boolean) {
        val notif = _notifications.value.firstOrNull { it.id == notificationId } ?: return
        try {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "read" to true,
                        "actionResolved" to true,
                        "actionOutcomeLabel" to if (accept) "Request accepted" else "Request declined",
                    ),
                ).await()
            if (accept && notif.actorId.isNotBlank() && notif.actorId != uid) {
                sendNotification(
                    recipientId = notif.actorId,
                    type = NotificationType.FOLLOW,
                    message = "accepted your sync request",
                )
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications/$notificationId")
        }
    }

    // ---- RelationshipService ----

    override suspend fun updateRelationship(info: RelationshipInfo) {
        try {
            db.collection("users").document(uid).update(
                mapOf<String, Any?>(
                    "relationshipStatus" to info.statusType.name,
                    "relationshipCustomStatus" to info.customStatus.trim().take(60),
                    "relationshipPublic" to info.isPublic,
                    "relationshipLinkedUserId" to info.linkedUserId,
                    "relationshipLinkedUsername" to info.linkedUsername?.take(30),
                    "relationshipLinkedDisplayName" to info.linkedDisplayName?.take(50),
                    "relationshipMutuallyConfirmed" to info.isMutuallyConfirmed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    override suspend fun requestMutualLink(targetUserId: String, statusType: RelationshipStatusType) {
        if (targetUserId == uid) return
        sendNotification(
            recipientId = targetUserId,
            type = NotificationType.RELATIONSHIP_REQUEST,
            message = "wants to mutually link status (${statusType.label})",
            proposedRelationshipStatus = statusType.name,
        )
    }

    override suspend fun respondToRelationshipRequest(notificationId: String, accept: Boolean) {
        val notif = _notifications.value.firstOrNull { it.id == notificationId } ?: return
        val partner = _users.value[notif.actorId]
        val statusType = notif.proposedRelationshipStatus ?: RelationshipStatusType.IN_A_RELATIONSHIP
        try {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "read" to true,
                        "actionResolved" to true,
                        "actionOutcomeLabel" to if (accept) "Mutually confirmed" else "Declined",
                    ),
                ).await()
            if (accept && partner != null) {
                updateRelationship(
                    RelationshipInfo(
                        statusType = statusType,
                        isPublic = true,
                        linkedUserId = partner.id,
                        linkedUsername = partner.username,
                        linkedDisplayName = partner.displayName,
                        isMutuallyConfirmed = true,
                    ),
                )
                sendNotification(
                    recipientId = partner.id,
                    type = NotificationType.RELATIONSHIP_CONFIRMED,
                    message = "mutually confirmed your relationship link",
                    proposedRelationshipStatus = statusType.name,
                )
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications/$notificationId")
        }
    }

    // ---- MessagingService ----

    override suspend fun getOrCreateConversation(participantId: String): String {
        val members = listOf(uid, participantId).sorted()
        val convId = members.joinToString("_")
        val convRef = db.collection("conversations").document(convId)
        try {
            val snap = convRef.get().await()
            if (!snap.exists()) {
                convRef.set(
                    mapOf(
                        "memberUids" to members,
                        "lastMessageText" to "",
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to mapOf(uid to 0, participantId to 0),
                        "mutedBy" to emptyList<String>(),
                        "typingBy" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            ensureMessagesListener(convId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/$convId")
        }
        return convId
    }

    override suspend fun sendTextMessage(conversationId: String, text: String) {
        val trimmed = text.trim().take(2000)
        if (trimmed.isEmpty()) return
        sendMessageInternal(
            conversationId = conversationId,
            type = MessageType.TEXT,
            text = trimmed,
            media = null,
            voiceDurationSec = 0,
        )
    }

    override suspend fun sendMediaMessage(conversationId: String, media: MediaSource, caption: String) {
        sendMessageInternal(
            conversationId = conversationId,
            type = MessageType.IMAGE,
            text = caption.trim().take(2000),
            media = media,
            voiceDurationSec = 0,
        )
    }

    override suspend fun sendVoiceMessage(conversationId: String, durationSec: Int) {
        sendMessageInternal(
            conversationId = conversationId,
            type = MessageType.VOICE,
            text = "Voice note (${durationSec}s)",
            media = null,
            voiceDurationSec = durationSec.coerceIn(1, 600),
        )
    }

    override suspend fun sendPulseReply(participantId: String, pulseCaption: String, replyText: String) {
        val convId = getOrCreateConversation(participantId)
        val combined = "Replied to Pulse (\"${pulseCaption.take(40)}\"): ${replyText.trim()}"
        sendMessageInternal(
            conversationId = convId,
            type = MessageType.PULSE_REPLY,
            text = combined.take(2000),
            media = null,
            voiceDurationSec = 0,
        )
    }

    private suspend fun sendMessageInternal(
        conversationId: String,
        type: MessageType,
        text: String,
        media: MediaSource?,
        voiceDurationSec: Int,
    ) {
        val convRef = db.collection("conversations").document(conversationId)
        val snap = try {
            convRef.get().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "conversations/$conversationId")
        }
        val members = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String }
            ?.takeIf { it.size == 2 }
            ?: return
        val otherUid = members.firstOrNull { it != uid } ?: return
        @Suppress("UNCHECKED_CAST")
        val prevUnread = (snap.get("unreadCounts") as? Map<String, Any?>)
            ?.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 0 }
            ?.toMutableMap()
            ?: mutableMapOf()
        prevUnread[uid] = 0
        prevUnread[otherUid] = (prevUnread[otherUid] ?: 0) + 1

        val mediaKind = when (media) {
            is MediaSource.ContentUri -> "URI"
            is MediaSource.AmbientCanvas, is MediaSource.Drawable -> "AMBIENT"
            null -> null
        }
        val mediaUri = (media as? MediaSource.ContentUri)?.uriString?.take(480)

        val msgRef = convRef.collection("messages").document()
        val msgRaw: Map<String, Any?> = mapOf(
            "conversationId" to conversationId,
            "memberUids" to members,
            "senderId" to uid,
            "type" to type.name,
            "text" to text,
            "mediaKind" to mediaKind,
            "mediaUri" to mediaUri,
            "voiceDurationSec" to voiceDurationSec,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        val msgPayload = msgRaw.filterValues { it != null }.mapValues { it.value!! }
        val preview = text.ifBlank {
            when (type) {
                MessageType.IMAGE -> "Sent a photo"
                MessageType.VOICE -> "Sent a voice note"
                else -> "New message"
            }
        }.take(120)

        try {
            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to prevUnread,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$conversationId/messages/${msgRef.id}")
        }
    }

    override suspend fun reactToMessage(conversationId: String, messageId: String, reaction: String?) {
        val msgRef = db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
        try {
            msgRef.update("reaction", reaction?.take(16)).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
        }
    }

    override suspend fun markConversationRead(conversationId: String) {
        val convRef = db.collection("conversations").document(conversationId)
        try {
            val snap = convRef.get().await()
            if (!snap.exists()) return
            @Suppress("UNCHECKED_CAST")
            val unreadMap = (snap.get("unreadCounts") as? Map<String, Any?>)
                ?.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 0 }
                ?.toMutableMap()
                ?: mutableMapOf()
            if ((unreadMap[uid] ?: 0) != 0) {
                unreadMap[uid] = 0
                convRef.update(
                    mapOf(
                        "unreadCounts" to unreadMap,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            // Mark unread incoming messages as read
            val unreadMsgs = _messagesByConversation.value[conversationId]
                .orEmpty()
                .filter { it.senderId != uid && !it.isRead }
            if (unreadMsgs.isNotEmpty()) {
                val batch = db.batch()
                unreadMsgs.forEach { msg ->
                    batch.update(convRef.collection("messages").document(msg.id), "read", true)
                }
                batch.commit().await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
        }
    }

    override suspend fun toggleMuteConversation(conversationId: String) {
        val convRef = db.collection("conversations").document(conversationId)
        val currentlyMuted = _conversations.value.firstOrNull { it.id == conversationId }?.isMuted ?: false
        try {
            convRef.update(
                mapOf(
                    "mutedBy" to if (currentlyMuted) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
        }
    }

    override suspend fun clearConversation(conversationId: String) {
        // Delete own messages in this thread (rules strictly restrict delete to senderId == uid)
        val ownMsgs = _messagesByConversation.value[conversationId].orEmpty().filter { it.senderId == uid }
        if (ownMsgs.isEmpty()) return
        val convRef = db.collection("conversations").document(conversationId)
        try {
            val batch = db.batch()
            ownMsgs.forEach { msg ->
                batch.delete(convRef.collection("messages").document(msg.id))
            }
            batch.commit().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "conversations/$conversationId/messages")
        }
    }

    // ---- NotificationService ----

    override suspend fun markAllRead() {
        val unread = _notifications.value.filter { !it.isRead }
        if (unread.isEmpty()) return
        try {
            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("notifications")
            unread.forEach { item ->
                batch.update(col.document(item.id), "read", true)
            }
            batch.commit().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications")
        }
    }

    private suspend fun sendNotification(
        recipientId: String,
        type: NotificationType,
        message: String,
        targetPostId: String? = null,
        proposedRelationshipStatus: String? = null,
    ) {
        if (recipientId.isBlank() || recipientId == uid) return
        val notifRef = db.collection("users").document(recipientId).collection("notifications").document()
        val raw: Map<String, Any?> = mapOf(
            "type" to type.name,
            "actorId" to uid,
            "message" to message.take(200),
            "read" to false,
            "targetPostId" to targetPostId,
            "proposedRelationshipStatus" to proposedRelationshipStatus,
            "actionResolved" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        val payload = raw.filterValues { it != null }.mapValues { it.value!! }
        runCatching {
            notifRef.set(payload).await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w("FirestoreNotify", "Notification send skipped for $recipientId: ${e.message}")
        }
    }

    // ---- MediaUploadService ----

    override suspend fun prepareMedia(localUri: String): MediaSource {
        val ctx = appContext ?: return MediaSource.ContentUri(localUri)
        return BableMediaPersistence.preparePhotoForCloud(
            context = ctx,
            uriString = localUri,
        )
    }

    suspend fun prepareCarouselPhoto(localUri: String): MediaSource {
        val ctx = appContext ?: return MediaSource.ContentUri(localUri)
        return BableMediaPersistence.preparePhotoForCloud(
            context = ctx,
            uriString = localUri,
            maxDimension = 560,
            maxPayloadBytes = 85_000,
        )
    }

    suspend fun prepareVideoMedia(localUri: String): MediaSource {
        val ctx = appContext ?: return MediaSource.ContentUri(localUri)
        val prepared = BableMediaPersistence.prepareVideoForPlayback(ctx, localUri)
        return MediaSource.ContentUri(
            uriString = prepared.playableUri,
            posterUri = prepared.posterDataUri,
            durationLabel = prepared.durationLabel,
        )
    }

    // ---- Shareable Deep-Link Lookup ----

    suspend fun resolveUsernameToUserId(username: String): String? {
        val normalized = UsernameValidator.normalize(username.removePrefix("@"))
        if (normalized.isBlank()) return null

        // 1. Check in-memory users first
        _users.value.values.firstOrNull { it.username.equals(normalized, ignoreCase = true) }?.let {
            return it.id
        }

        // 2. Look up canonical usernames/{normalized} document (supports ownerId with legacy uid fallback)
        val targetUid = runCatching {
            val snap = usernamesCol.document(normalized).get().await()
            snap.getString(FirestoreSchema.Fields.OWNER_ID) ?: snap.getString(FirestoreSchema.Fields.UID)
        }.getOrNull() ?: return null

        runCatching {
            val userDoc = usersCol.document(targetUid).get().await()
            if (userDoc.exists()) {
                _discoverUserDocs.update { existing ->
                    (existing.filterNot { it.id == userDoc.id } + userDoc)
                }
            }
        }
        return targetUid
    }

    suspend fun ensurePostLoaded(postId: String): Boolean {
        if (_posts.value.any { it.id == postId }) return true
        val doc = runCatching {
            postsCol.document(postId).get().await()
        }.getOrNull() ?: return false
        if (!doc.exists()) return false
        _publicPostDocs.update { existing ->
            (existing.filterNot { it.id == doc.id } + doc)
        }
        val authorId = doc.getString(FirestoreSchema.Fields.AUTHOR_ID)
        if (!authorId.isNullOrBlank() && !_users.value.containsKey(authorId)) {
            runCatching {
                val authorDoc = usersCol.document(authorId).get().await()
                if (authorDoc.exists()) {
                    _discoverUserDocs.update { existing ->
                        (existing.filterNot { it.id == authorDoc.id } + authorDoc)
                    }
                }
            }
        }
        return true
    }

    // ---- Data Portability & Database Migration (BableBackendRepository) ----

    override suspend fun exportMigrationSnapshot(): BableMigrationSnapshot =
        FirestoreMigrationHelper.buildSnapshot(
            backendProvider = backendProvider,
            databaseId = databaseId,
            ownerUserId = uid,
            ownerEmail = userEmail,
            users = _users.value.values.toList(),
            posts = _posts.value.toList(),
            pulses = _pulses.value.toList(),
            conversations = _conversations.value.toList(),
            drafts = _drafts.value.toList(),
            notifications = _notifications.value.toList(),
            followingIds = _followingIds.value,
            likedPostIds = _likedPostIds.value,
            savedPostIds = _savedPostIds.value,
        )

    override suspend fun importMigrationSnapshot(snapshot: BableMigrationSnapshot): BableMigrationReport =
        FirestoreMigrationHelper.importSnapshot(
            snapshot = snapshot,
            currentUid = uid,
            backendProvider = backendProvider,
            existingPosts = _posts.value,
            existingDrafts = _drafts.value,
            onRestoreProfile = ::updateCurrentUserProfile,
            onRestoreBeing = ::updateCurrentUserBeing,
            onPublishPost = { type, mediaItems, caption, textCardTitle, locationOrVibe, privacy, category, filterTag ->
                publishPost(
                    type = type,
                    mediaItems = mediaItems,
                    caption = caption,
                    textCardTitle = textCardTitle,
                    locationOrVibe = locationOrVibe,
                    privacy = privacy,
                    category = category,
                    filterTag = filterTag,
                )
            },
            onSaveDraft = ::saveDraft,
        )
}
