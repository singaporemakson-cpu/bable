package com.example

import com.example.data.model.HighlightCoverStyle
import com.example.data.model.ProfileAtmosphere
import com.example.data.model.ProfileAvatarMedia
import com.example.data.model.ProfileBackgroundStyle
import com.example.data.model.ProfileCustomization
import com.example.data.model.ProfileGridColumns
import com.example.data.model.ProfilePrivacySettings
import com.example.data.model.StoryHighlight
import com.example.data.service.MockBableRepository
import com.example.media.ProfileMediaProcessor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileCustomizationTest {

    @Test
    fun usernameValidationEnforcesFormatAndUniqueness() {
        val taken = setOf("milo.wav", "sora.forms")
        assertNull(ProfileMediaProcessor.validateUsername("aria.sync", taken, "aria.sync"))
        assertNull(ProfileMediaProcessor.validateUsername("aria_new2", taken, "aria.sync"))
        assertNotNull(ProfileMediaProcessor.validateUsername("ab", taken, "aria.sync"))
        assertNotNull(ProfileMediaProcessor.validateUsername("aria..sync", taken, "aria.sync"))
        assertNotNull(ProfileMediaProcessor.validateUsername("aria sync", taken, "aria.sync"))
        assertNotNull(ProfileMediaProcessor.validateUsername("milo.wav", taken, "aria.sync"))
    }

    @Test
    fun websiteAndBioValidationBehaveCorrectly() {
        assertNull(ProfileMediaProcessor.validateWebsite(""))
        assertNull(ProfileMediaProcessor.validateWebsite("aria.studio"))
        assertNull(ProfileMediaProcessor.validateWebsite("https://bable.social/aria"))
        assertNotNull(ProfileMediaProcessor.validateWebsite("not a valid url"))
        assertNotNull(ProfileMediaProcessor.validateWebsite("localhost"))

        assertEquals("https://aria.studio", ProfileMediaProcessor.normalizeWebsiteUrl("aria.studio"))
        assertEquals("aria.studio", ProfileMediaProcessor.displayWebsiteLabel("https://www.aria.studio/"))

        assertNull(ProfileMediaProcessor.validateBio("Line 1\nLine 2"))
        assertNotNull(ProfileMediaProcessor.validateBio("a".repeat(ProfileMediaProcessor.MAX_BIO_CHARS + 1)))
    }

    @Test
    fun profileVideoEnforcesStrictTenSecondMaximum() {
        assertNull(ProfileMediaProcessor.validateProfileVideoRange(0L, 10_000L, 25_000L))
        assertNull(ProfileMediaProcessor.validateProfileVideoRange(4_000L, 12_500L, 25_000L))
        assertNotNull(ProfileMediaProcessor.validateProfileVideoRange(0L, 10_500L, 25_000L))
        assertNotNull(ProfileMediaProcessor.validateProfileVideoRange(2_000L, 2_400L, 25_000L))

        val (start, end) = ProfileMediaProcessor.clampTrimWindow(5_000L, 22_000L, 30_000L)
        assertEquals(5_000L, start)
        assertEquals(15_000L, end)
        assertTrue(end - start <= ProfileMediaProcessor.MAX_PROFILE_VIDEO_MS)
    }

    @Test
    fun profileAvatarMediaFallbackRespectsActiveMode() {
        val videoActive = ProfileAvatarMedia(
            photoUri = "file:///photo.jpg",
            videoUri = "file:///clip.mp4",
            videoCoverUri = "file:///cover.jpg",
            videoDurationMs = 8_500L,
            preferVideoAvatar = true,
        )
        assertTrue(videoActive.activeVideoEnabled)
        assertEquals("file:///cover.jpg", videoActive.fallbackImageUri)

        val videoTooLong = videoActive.copy(videoDurationMs = 15_000L)
        assertFalse(videoTooLong.hasProfileVideo)
        assertFalse(videoTooLong.activeVideoEnabled)

        val photoOnly = videoActive.copy(preferVideoAvatar = false)
        assertFalse(photoOnly.activeVideoEnabled)
        assertEquals("file:///photo.jpg", photoOnly.fallbackImageUri)
    }

    @Test
    fun repositoryUpdatesFullProfileAndManagesHighlights() = runTest {
        val repo = MockBableRepository()
        val meId = repo.currentUserId.value

        val updatedCustomization = ProfileCustomization(
            atmosphere = ProfileAtmosphere.MINT,
            backgroundStyle = ProfileBackgroundStyle.COSMIC_MIST,
            accentColorHex = 0xFF52B896L,
            gridColumns = ProfileGridColumns.EDITORIAL_TWO,
            showMoodChip = false,
            showHighlightsRow = true,
        )
        val updatedPrivacy = ProfilePrivacySettings(
            isPrivateAccount = true,
            showPronounsPublicly = false,
            showWebsitePublicly = true,
            allowProfileVideoAutoplay = false,
            showTaggedPostsPublicly = false,
        )
        val updatedAvatar = ProfileAvatarMedia(
            photoUri = "file:///avatar_aria.jpg",
            videoUri = "file:///aria_loop.mp4",
            videoCoverUri = "file:///aria_cover.jpg",
            videoDurationMs = 9_200L,
            preferVideoAvatar = true,
        )

        repo.updateFullProfile(
            displayName = "Aria Lumina",
            username = "aria.cosmos",
            pronouns = "she/they",
            bio = "Light studies\nAmbient sound",
            website = "aria.cosmos",
            avatarMedia = updatedAvatar,
            customization = updatedCustomization,
            privacy = updatedPrivacy,
        )

        val updated = repo.getProfile(meId)!!
        assertEquals("Aria Lumina", updated.displayName)
        assertEquals("aria.cosmos", updated.username)
        assertEquals("she/they", updated.pronouns)
        assertEquals("Light studies\nAmbient sound", updated.bio)
        assertEquals("aria.cosmos", updated.website)
        assertEquals(ProfileAtmosphere.MINT, updated.customization.atmosphere)
        assertEquals(ProfileGridColumns.EDITORIAL_TWO, updated.customization.gridColumns)
        assertTrue(updated.privacy.isPrivateAccount)
        assertTrue(updated.avatarMedia.activeVideoEnabled)

        // Create, reorder, and delete a Story Highlight
        val newHighlight = StoryHighlight(
            id = "hl_test_new",
            title = "Ceramics",
            coverStyle = HighlightCoverStyle.PRISM,
            coverAccentHex = 0xFF79CBB0L,
        )
        repo.saveHighlight(newHighlight)
        val afterAdd = repo.getProfile(meId)!!.highlights
        assertEquals("hl_test_new", afterAdd.first().id)

        val reversedIds = afterAdd.map { it.id }.reversed()
        repo.reorderHighlights(reversedIds)
        val afterReorder = repo.getProfile(meId)!!.highlights
        assertEquals("hl_test_new", afterReorder.last().id)

        repo.deleteHighlight("hl_test_new")
        val afterDelete = repo.getProfile(meId)!!.highlights
        assertFalse(afterDelete.any { it.id == "hl_test_new" })
    }
}
