package com.example

import com.example.data.firebase.FirestoreSchema
import com.example.data.links.BableDeepLinkTarget
import com.example.data.links.BableDeepLinks
import com.example.data.media.BableMediaPersistence
import com.example.data.migration.BableDataMigrationManager
import com.example.data.migration.BableMigrationSnapshot
import com.example.data.model.CommentItem
import com.example.data.model.DigitalBeingConfig
import com.example.data.model.DiscoverCategory
import com.example.data.model.DraftPost
import com.example.data.model.FeedPost
import com.example.data.model.MediaSource
import com.example.data.model.PostPrivacy
import com.example.data.model.PostType
import com.example.data.model.UserProfile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BableRoadmapUnitTest {

    @Test
    fun deepLinks_profileAndPostUrls_roundTripCorrectly() {
        val profileUrl = BableDeepLinks.profileUrl("@Makson")
        assertEquals("https://bable.app/@makson", profileUrl)
        assertEquals(BableDeepLinkTarget.Profile("makson"), BableDeepLinks.parseUrl(profileUrl))
        assertEquals(BableDeepLinkTarget.Profile("makson"), BableDeepLinks.parseUrl("https://bable.app/#/@Makson"))
        assertEquals(BableDeepLinkTarget.Profile("makson"), BableDeepLinks.parseUrl("bable://u/makson"))

        val postUrl = BableDeepLinks.postUrl("post_98765")
        assertEquals("https://bable.app/p/post_98765", postUrl)
        assertEquals(BableDeepLinkTarget.Post("post_98765"), BableDeepLinks.parseUrl(postUrl))
        assertEquals(BableDeepLinkTarget.Post("post_98765"), BableDeepLinks.parseUrl("https://bable.app/#/p/post_98765"))
        assertEquals(BableDeepLinkTarget.Post("post_98765"), BableDeepLinks.parseUrl("bable://p/post_98765"))
    }

    @Test
    fun migrationSnapshot_jsonRoundTrip_preservesUsersPostsMediaAndDrafts() {
        val sampleUser = UserProfile(
            id = "uid_1",
            displayName = "Makson",
            username = "makson",
            bio = "Building Bable",
            being = DigitalBeingConfig(bodyColorHex = 0xFF9C86FAL, auraColorHex = 0xFFD9CFFFL),
            followersCount = 12,
            followingCount = 8,
            postsCount = 1,
        )
        val samplePost = FeedPost(
            id = "p_1",
            authorId = "uid_1",
            type = PostType.VIDEO,
            mediaItems = listOf(
                MediaSource.ContentUri(
                    uriString = "file:///data/user/0/app/files/bable_videos/vid_demo.mp4",
                    posterUri = "data:image/jpeg;base64,/9j/4AAQ",
                    durationLabel = "0:14",
                ),
            ),
            caption = "Evening walk",
            videoDurationLabel = "0:14",
            timestampLabel = "Just now",
            likesCount = 5,
            comments = listOf(
                CommentItem(
                    id = "c_1",
                    authorId = "uid_2",
                    authorName = "Sora",
                    authorUsername = "sora",
                    authorBeing = DigitalBeingConfig(0xFF9C86FAL, 0xFFD9CFFFL),
                    text = "Love the vibe!",
                    timestampLabel = "1m",
                ),
            ),
            privacy = PostPrivacy.EVERYONE,
            category = DiscoverCategory.TRAVEL,
        )
        val sampleDraft = DraftPost(
            id = "d_1",
            type = PostType.PHOTO,
            caption = "Draft caption",
            mediaItems = listOf(MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927)),
            privacy = PostPrivacy.FOLLOWERS,
            filterTag = "Warm Dusk",
            savedAtLabel = "Just now",
        )

        val snapshot = BableMigrationSnapshot(
            exportedAtIso = "2026-11-29T12:00:00Z",
            sourceBackend = "FIREBASE_FIRESTORE",
            sourceDatabaseId = "ai-studio-android-bable-a0ca50f2-0b7b-4d4b-90aa-de42f90d8317",
            ownerUserId = "uid_1",
            ownerEmail = "makson@example.com",
            users = listOf(sampleUser),
            posts = listOf(samplePost),
            pulses = emptyList(),
            conversations = emptyList(),
            drafts = listOf(sampleDraft),
            notifications = emptyList(),
            followingIds = listOf("uid_2"),
            likedPostIds = listOf("p_1"),
            savedPostIds = listOf("p_1"),
        )

        val json = BableDataMigrationManager.serializeSnapshot(snapshot)
        val parsed = BableDataMigrationManager.parseSnapshot(json).getOrThrow()

        assertEquals(BableMigrationSnapshot.CURRENT_SCHEMA_VERSION, parsed.schemaVersion)
        assertEquals(1, parsed.users.size)
        assertEquals("makson", parsed.users.first().username)
        assertEquals(1, parsed.posts.size)
        val restoredMedia = parsed.posts.first().mediaItems.first() as MediaSource.ContentUri
        assertEquals("data:image/jpeg;base64,/9j/4AAQ", restoredMedia.posterUri)
        assertEquals("0:14", restoredMedia.durationLabel)
        assertEquals(1, parsed.posts.first().comments.size)
        assertEquals(1, parsed.drafts.size)
        assertTrue(parsed.drafts.first().mediaItems.first() is MediaSource.Drawable)
        assertEquals(listOf("uid_2"), parsed.followingIds)
    }

    @Test
    fun mediaPersistence_dataImageCache_decodesAndCachesBytes() {
        val dataUri = "data:image/jpeg;base64,SGVsbG8gQmFibGU="
        val decoded = BableMediaPersistence.decodeDataImageUri(dataUri)
        assertNotNull(decoded)
        assertArrayEquals("Hello Bable".toByteArray(), decoded)

        val cached = BableMediaPersistence.peekCachedDataImageBytes(dataUri)
        assertNotNull(cached)
        assertArrayEquals(decoded, cached)
    }

    @Test
    fun firestoreSchema_matchesCanonicalCollectionPaths() {
        assertEquals("users", FirestoreSchema.Collections.USERS)
        assertEquals("usernames", FirestoreSchema.Collections.USERNAMES)
        assertEquals("posts", FirestoreSchema.Collections.POSTS)
        assertEquals("stories", FirestoreSchema.Collections.STORIES)
        assertEquals("conversations", FirestoreSchema.Collections.CONVERSATIONS)
        assertEquals("ownerId", FirestoreSchema.Fields.OWNER_ID)
        assertEquals("authorId", FirestoreSchema.Fields.AUTHOR_ID)
        assertEquals("memberUids", FirestoreSchema.Fields.MEMBER_UIDS)
    }
}
