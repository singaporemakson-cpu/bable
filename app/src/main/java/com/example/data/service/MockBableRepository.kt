package com.example.data.service

import com.example.R
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.ChatMessage
import com.example.data.model.CommentItem
import com.example.data.model.Conversation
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
import com.example.data.model.ProfilePrivacySettings
import com.example.data.model.PulseSlide
import com.example.data.model.PulseStory
import com.example.data.model.RelationshipInfo
import com.example.data.model.RelationshipStatusType
import com.example.data.model.StoryHighlight
import com.example.data.model.UserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Frontend-first reactive in-memory service implementation with curated realistic Bable data.
 * Can be swapped cleanly for remote API / real-time WebSocket services without touching UI code.
 */
class MockBableRepository :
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

    private val meId = "being_aria"
    private val _currentUserId = MutableStateFlow(meId)
    override val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(true)
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val initialUsers = linkedMapOf(
        meId to UserProfile(
            id = meId,
            displayName = "Aria Lin",
            username = "aria.sync",
            bio = "Spatial designer & quiet-light collector.\nSyncing slow mornings, soft ceramics, and synth sketches.",
            pronouns = "she/her",
            website = "aria.studio",
            being = DigitalBeingConfig(
                bodyColorHex = 0xFF9C86FA,
                auraColorHex = 0xFFD9CFFF,
                cheekColorHex = 0xFFFFA8C2,
                accessory = BeingAccessory.HALO,
                expression = BeingExpression.HAPPY,
                moodLabel = "Creating",
            ),
            customization = ProfileCustomization(
                atmosphere = ProfileAtmosphere.LAVENDER,
                backgroundStyle = ProfileBackgroundStyle.SOFT_VEIL,
            ),
            highlights = listOf(
                StoryHighlight(
                    id = "hl_studio",
                    title = "Studio",
                    coverDrawableRes = R.drawable.img_feed_studio_art_1795922972743,
                    coverStyle = HighlightCoverStyle.CUSTOM_PHOTO,
                    coverAccentHex = 0xFF9C86FA,
                    slides = listOf(
                        PulseSlide(
                            id = "hls_1",
                            media = MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743),
                            caption = "Testing soft optical prisms on matte travertine",
                            timestampLabel = "May 14",
                            moodTag = "Atelier",
                        ),
                        PulseSlide(
                            id = "hls_2",
                            media = MediaSource.AmbientCanvas(
                                startColorHex = 0xFFECE8FF,
                                endColorHex = 0xFFF7EFF6,
                                accentText = "Light should feel like a quiet companion, never noise.",
                            ),
                            caption = "Design principle #03",
                            timestampLabel = "May 16",
                            moodTag = "Notes",
                        ),
                    ),
                ),
                StoryHighlight(
                    id = "hl_light",
                    title = "Quiet Light",
                    coverStyle = HighlightCoverStyle.SPARKLE,
                    coverAccentHex = 0xFF81B4F5,
                    slides = listOf(
                        PulseSlide(
                            id = "hls_3",
                            media = MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927),
                            caption = "Morning reflection across the curved pavilion",
                            timestampLabel = "May 08",
                            moodTag = "Pavilion",
                        ),
                    ),
                ),
                StoryHighlight(
                    id = "hl_sounds",
                    title = "Soundscapes",
                    coverStyle = HighlightCoverStyle.WAVE,
                    coverAccentHex = 0xFF79CBB0,
                    slides = listOf(
                        PulseSlide(
                            id = "hls_4",
                            media = MediaSource.Drawable(R.drawable.img_feed_music_synth_1795922975222),
                            caption = "Late-night tape loops with Milo",
                            timestampLabel = "Apr 29",
                            moodTag = "94 BPM",
                        ),
                    ),
                ),
                StoryHighlight(
                    id = "hl_travels",
                    title = "Fjords",
                    coverStyle = HighlightCoverStyle.ORB,
                    coverAccentHex = 0xFFF29BB3,
                    slides = listOf(
                        PulseSlide(
                            id = "hls_5",
                            media = MediaSource.Drawable(R.drawable.img_feed_travel_coast_1795922973030),
                            caption = "Two hours of blue twilight by the water",
                            timestampLabel = "Apr 12",
                            moodTag = "North",
                        ),
                    ),
                ),
            ),
            followersCount = 1284,
            followingCount = 248,
            postsCount = 5,
            isFollowing = false,
            isOnline = true,
            isVerifiedBeing = true,
            relationship = RelationshipInfo(
                statusType = RelationshipStatusType.IN_A_RELATIONSHIP,
                isPublic = true,
                linkedUserId = "being_milo",
                linkedUsername = "milo.wav",
                linkedDisplayName = "Milo Sato",
                isMutuallyConfirmed = true,
            ),
            interests = listOf(DiscoverCategory.ART, DiscoverCategory.PHOTOGRAPHY, DiscoverCategory.MUSIC),
        ),
        "being_milo" to UserProfile(
            id = "being_milo",
            displayName = "Milo Sato",
            username = "milo.wav",
            bio = "Ambient synth loops & coastal film diaries. Kyoto -> Oslo.",
            being = DigitalBeingConfig(
                bodyColorHex = 0xFF79CBB0,
                auraColorHex = 0xFFC5F2E2,
                cheekColorHex = 0xFFFFB2A8,
                accessory = BeingAccessory.ANTENNA,
                expression = BeingExpression.COZY,
                moodLabel = "Listening",
            ),
            followersCount = 3420,
            followingCount = 192,
            postsCount = 28,
            isFollowing = true,
            isOnline = true,
            isVerifiedBeing = true,
            relationship = RelationshipInfo(
                statusType = RelationshipStatusType.IN_A_RELATIONSHIP,
                isPublic = true,
                linkedUserId = meId,
                linkedUsername = "aria.sync",
                linkedDisplayName = "Aria Lin",
                isMutuallyConfirmed = true,
            ),
            interests = listOf(DiscoverCategory.MUSIC, DiscoverCategory.TRAVEL),
        ),
        "being_sora" to UserProfile(
            id = "being_sora",
            displayName = "Sora Vance",
            username = "sora.forms",
            bio = "Architect exploring serene curved spaces and reflective water courts.",
            being = DigitalBeingConfig(
                bodyColorHex = 0xFF81B4F5,
                auraColorHex = 0xFFD2E6FF,
                cheekColorHex = 0xFFFFB3C6,
                accessory = BeingAccessory.SPROUT,
                expression = BeingExpression.DREAMY,
                moodLabel = "Exploring",
            ),
            followersCount = 5810,
            followingCount = 310,
            postsCount = 42,
            isFollowing = true,
            isOnline = true,
            isVerifiedBeing = true,
            relationship = RelationshipInfo(
                statusType = RelationshipStatusType.SINGLE,
                isPublic = true,
            ),
            interests = listOf(DiscoverCategory.PHOTOGRAPHY, DiscoverCategory.CULTURE),
        ),
        "being_hana" to UserProfile(
            id = "being_hana",
            displayName = "Hana Kurosawa",
            username = "hana.clay",
            bio = "Hand-shaped matte porcelain & glass light prisms. Tea always warm.",
            being = DigitalBeingConfig(
                bodyColorHex = 0xFFF29BB3,
                auraColorHex = 0xFFFFD8E4,
                cheekColorHex = 0xFFFFC599,
                accessory = BeingAccessory.CAT_EARS,
                expression = BeingExpression.WINK,
                moodLabel = "In studio",
            ),
            followersCount = 4190,
            followingCount = 275,
            postsCount = 37,
            isFollowing = true,
            isOnline = false,
            isVerifiedBeing = false,
            relationship = RelationshipInfo(
                statusType = RelationshipStatusType.CUSTOM,
                customStatus = "Synced with ceramics",
                isPublic = true,
            ),
            interests = listOf(DiscoverCategory.ART, DiscoverCategory.CULTURE),
        ),
        "being_kai" to UserProfile(
            id = "being_kai",
            displayName = "Kai Mercer",
            username = "kai.north",
            bio = "Chasing pastel twilight across northern fjords. Quiet cabins & slow travel.",
            being = DigitalBeingConfig(
                bodyColorHex = 0xFFE9B977,
                auraColorHex = 0xFFFFE7C2,
                cheekColorHex = 0xFFFFA5A5,
                accessory = BeingAccessory.CROWN,
                expression = BeingExpression.STARRY,
                moodLabel = "Drifting",
            ),
            followersCount = 2640,
            followingCount = 160,
            postsCount = 19,
            isFollowing = false,
            isOnline = true,
            isVerifiedBeing = false,
            relationship = RelationshipInfo(
                statusType = RelationshipStatusType.ENGAGED,
                isPublic = false, // Private relationship status — never exposed publicly!
            ),
            interests = listOf(DiscoverCategory.TRAVEL, DiscoverCategory.PHOTOGRAPHY),
        ),
        "being_nova" to UserProfile(
            id = "being_nova",
            displayName = "Nova Iris",
            username = "nova.circle",
            bio = "Curating mindful digital communities & nocturnal essay salons.",
            being = DigitalBeingConfig(
                bodyColorHex = 0xFFB895F2,
                auraColorHex = 0xFFE7DAFF,
                cheekColorHex = 0xFFFFA9C9,
                accessory = BeingAccessory.HALO,
                expression = BeingExpression.DREAMY,
                moodLabel = "Reading",
            ),
            followersCount = 1890,
            followingCount = 412,
            postsCount = 24,
            isFollowing = false,
            isOnline = false,
            isVerifiedBeing = true,
            relationship = RelationshipInfo(
                statusType = RelationshipStatusType.SINGLE,
                isPublic = true,
            ),
            interests = listOf(DiscoverCategory.COMMUNITIES, DiscoverCategory.CULTURE),
        ),
    )

    private val _users = MutableStateFlow<Map<String, UserProfile>>(initialUsers)
    override val users: StateFlow<Map<String, UserProfile>> = _users.asStateFlow()

    private val initialPosts = listOf(
        FeedPost(
            id = "post_1",
            authorId = "being_sora",
            type = PostType.CAROUSEL,
            mediaItems = listOf(
                MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927),
                MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743),
                MediaSource.Drawable(R.drawable.img_feed_travel_coast_1795922973030),
            ),
            caption = "Morning reflection across the curved concrete pavilion. When architecture leaves room for quiet air, the whole day softens. Swipe to see the studio light studies we paired with the space.",
            locationOrVibe = "Naoshima Pavilion · Quiet Light",
            timestampLabel = "18m ago",
            likesCount = 412,
            isLiked = false,
            isSaved = true,
            comments = listOf(
                CommentItem(
                    id = "c_1",
                    authorId = "being_hana",
                    authorName = "Hana Kurosawa",
                    authorUsername = "hana.clay",
                    authorBeing = initialUsers.getValue("being_hana").being,
                    text = "The curve where the water meets the olive tree feels unreal.",
                    timestampLabel = "12m",
                    likesCount = 14,
                ),
                CommentItem(
                    id = "c_2",
                    authorId = "being_milo",
                    authorName = "Milo Sato",
                    authorUsername = "milo.wav",
                    authorBeing = initialUsers.getValue("being_milo").being,
                    text = "Need to record an acoustic loop right beside that pool.",
                    timestampLabel = "6m",
                    likesCount = 8,
                ),
            ),
            category = DiscoverCategory.PHOTOGRAPHY,
            filterTag = "Soft Pearl",
            taggedUserIds = listOf(meId, "being_hana"),
        ),
        FeedPost(
            id = "post_2",
            authorId = "being_milo",
            type = PostType.VIDEO,
            mediaItems = listOf(MediaSource.Drawable(R.drawable.img_feed_music_synth_1795922975222)),
            caption = "Late-night pocket synth sketch #14. Warm tape delay + soft lavender chords while rain taps on the studio window.",
            videoDurationLabel = "0:42",
            locationOrVibe = "Studio B · 94 BPM",
            timestampLabel = "1h ago",
            likesCount = 628,
            isLiked = true,
            isSaved = false,
            comments = listOf(
                CommentItem(
                    id = "c_3",
                    authorId = meId,
                    authorName = "Aria Lin",
                    authorUsername = "aria.sync",
                    authorBeing = initialUsers.getValue(meId).being,
                    text = "Replaying this on loop while sketching tonight.",
                    timestampLabel = "44m",
                    likesCount = 21,
                    isLiked = true,
                ),
            ),
            category = DiscoverCategory.MUSIC,
            filterTag = "Warm Dusk",
            taggedUserIds = listOf(meId),
        ),
        FeedPost(
            id = "post_3",
            authorId = "being_nova",
            type = PostType.TEXT,
            mediaItems = listOf(
                MediaSource.AmbientCanvas(
                    startColorHex = 0xFFECE8FF,
                    endColorHex = 0xFFF7EFF6,
                    accentText = "Digital spaces should feel like a calm room you actually want to return to — not a crowded billboard shouting for your attention.",
                ),
            ),
            textCardTitle = "Note on calm digital worlds",
            caption = "Thinking about how our digital beings mirror our pace of life. What makes a social corner feel genuinely restful to you?",
            locationOrVibe = "Thought Sync · Salon",
            timestampLabel = "3h ago",
            likesCount = 289,
            isLiked = false,
            isSaved = true,
            comments = listOf(
                CommentItem(
                    id = "c_4",
                    authorId = "being_sora",
                    authorName = "Sora Vance",
                    authorUsername = "sora.forms",
                    authorBeing = initialUsers.getValue("being_sora").being,
                    text = "Generous whitespace and people sharing what they truly care about.",
                    timestampLabel = "2h",
                    likesCount = 19,
                ),
            ),
            category = DiscoverCategory.COMMUNITIES,
        ),
        FeedPost(
            id = "post_4",
            authorId = "being_hana",
            type = PostType.PHOTO,
            mediaItems = listOf(MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743)),
            caption = "Fresh out of the kiln — matte river-stone forms paired with cast lavender optical glass. Studying how soft surfaces absorb vs refract noon light.",
            locationOrVibe = "Hana Studio · Kyoto",
            timestampLabel = "5h ago",
            likesCount = 534,
            isLiked = false,
            isSaved = false,
            comments = listOf(
                CommentItem(
                    id = "c_5",
                    authorId = "being_kai",
                    authorName = "Kai Mercer",
                    authorUsername = "kai.north",
                    authorBeing = initialUsers.getValue("being_kai").being,
                    text = "That prism glow on travertine is pure magic.",
                    timestampLabel = "3h",
                    likesCount = 11,
                ),
            ),
            category = DiscoverCategory.ART,
        ),
        FeedPost(
            id = "post_5",
            authorId = "being_kai",
            type = PostType.PHOTO,
            mediaItems = listOf(MediaSource.Drawable(R.drawable.img_feed_travel_coast_1795922973030)),
            caption = "Blue hour lasted nearly two hours on the fjord cliff. Zero notifications, warm cedar light, and glassy violet water.",
            locationOrVibe = "Lofoten Ridge · Twilight",
            timestampLabel = "8h ago",
            likesCount = 876,
            isLiked = true,
            isSaved = true,
            comments = emptyList(),
            category = DiscoverCategory.TRAVEL,
        ),
        FeedPost(
            id = "post_6",
            authorId = meId,
            type = PostType.PHOTO,
            mediaItems = listOf(MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927)),
            caption = "Synced my Sunday walk with morning shadows and olive leaves. Quiet rituals keep everything grounded.",
            locationOrVibe = "Sunlit Court · Synced",
            timestampLabel = "1d ago",
            likesCount = 194,
            isLiked = false,
            isSaved = false,
            comments = emptyList(),
            category = DiscoverCategory.CULTURE,
        ),
        FeedPost(
            id = "post_7",
            authorId = meId,
            type = PostType.VIDEO,
            mediaItems = listOf(MediaSource.Drawable(R.drawable.img_feed_music_synth_1795922975222)),
            caption = "Studio reel: blending soft glass reflections with a 9-second twilight synth loop.",
            videoDurationLabel = "0:09",
            locationOrVibe = "Atelier · Dusk",
            timestampLabel = "2d ago",
            likesCount = 312,
            isLiked = true,
            isSaved = false,
            comments = emptyList(),
            category = DiscoverCategory.ART,
            filterTag = "Soft Pearl",
        ),
        FeedPost(
            id = "post_8",
            authorId = meId,
            type = PostType.CAROUSEL,
            mediaItems = listOf(
                MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743),
                MediaSource.Drawable(R.drawable.img_feed_travel_coast_1795922973030),
            ),
            caption = "Two calm studies from this week — optical glass on stone and northern coastal mist.",
            locationOrVibe = "Light Archive",
            timestampLabel = "4d ago",
            likesCount = 278,
            isLiked = false,
            isSaved = true,
            comments = emptyList(),
            category = DiscoverCategory.PHOTOGRAPHY,
        ),
    )

    private val paginatedExtraPosts = listOf(
        FeedPost(
            id = "post_extra_1",
            authorId = "being_hana",
            type = PostType.TEXT,
            mediaItems = listOf(
                MediaSource.AmbientCanvas(
                    startColorHex = 0xFFE6F5EF,
                    endColorHex = 0xFFEDE9FF,
                    accentText = "Tactile objects remind your hands that time does not need to hurry.",
                ),
            ),
            textCardTitle = "Studio journal #09",
            caption = "Glazing three new tea vessels before sunset.",
            locationOrVibe = "Clay & Quiet",
            timestampLabel = "2d ago",
            likesCount = 318,
            category = DiscoverCategory.ART,
        ),
        FeedPost(
            id = "post_extra_2",
            authorId = meId,
            type = PostType.PHOTO,
            mediaItems = listOf(MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743)),
            caption = "Color palette testing for our new spatial interface study.",
            locationOrVibe = "Atelier · Daylight",
            timestampLabel = "3d ago",
            likesCount = 247,
            category = DiscoverCategory.ART,
        ),
    )

    private val _posts = MutableStateFlow(initialPosts)
    override val posts: StateFlow<List<FeedPost>> = _posts.asStateFlow()

    private val _hasMoreFeed = MutableStateFlow(true)
    override val hasMoreFeed: StateFlow<Boolean> = _hasMoreFeed.asStateFlow()

    private val _pulses = MutableStateFlow(
        listOf(
            PulseStory(
                id = "pulse_me",
                userId = meId,
                slides = listOf(
                    PulseSlide(
                        id = "ps_me_1",
                        media = MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743),
                        caption = "Morning light check in the studio",
                        timestampLabel = "2h ago",
                        moodTag = "Soft focus",
                    ),
                ),
                isSeen = true,
            ),
            PulseStory(
                id = "pulse_milo",
                userId = "being_milo",
                slides = listOf(
                    PulseSlide(
                        id = "ps_milo_1",
                        media = MediaSource.Drawable(R.drawable.img_feed_music_synth_1795922975222),
                        caption = "New lavender patch warming up",
                        timestampLabel = "24m ago",
                        moodTag = "Synth jam",
                    ),
                    PulseSlide(
                        id = "ps_milo_2",
                        media = MediaSource.AmbientCanvas(
                            startColorHex = 0xFF28243E,
                            endColorHex = 0xFF4B3D78,
                            accentText = "Dropping the full ambient EP for Bable beings this Friday.",
                        ),
                        caption = "Stay tuned for the listening circle",
                        timestampLabel = "15m ago",
                        moodTag = "Listening",
                    ),
                ),
                isSeen = false,
            ),
            PulseStory(
                id = "pulse_sora",
                userId = "being_sora",
                slides = listOf(
                    PulseSlide(
                        id = "ps_sora_1",
                        media = MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927),
                        caption = "Curved walls catching early sky",
                        timestampLabel = "1h ago",
                        moodTag = "Calm air",
                    ),
                ),
                isSeen = false,
            ),
            PulseStory(
                id = "pulse_hana",
                userId = "being_hana",
                slides = listOf(
                    PulseSlide(
                        id = "ps_hana_1",
                        media = MediaSource.Drawable(R.drawable.img_feed_studio_art_1795922972743),
                        caption = "Prism shadows dancing across stone",
                        timestampLabel = "3h ago",
                        moodTag = "Ceramic day",
                    ),
                ),
                isSeen = false,
            ),
            PulseStory(
                id = "pulse_kai",
                userId = "being_kai",
                slides = listOf(
                    PulseSlide(
                        id = "ps_kai_1",
                        media = MediaSource.Drawable(R.drawable.img_feed_travel_coast_1795922973030),
                        caption = "Twilight stillness by the glass cabin",
                        timestampLabel = "4h ago",
                        moodTag = "Fjord mist",
                    ),
                ),
                isSeen = true,
            ),
        ),
    )
    override val pulses: StateFlow<List<PulseStory>> = _pulses.asStateFlow()

    private val _conversations = MutableStateFlow(
        listOf(
            Conversation(
                id = "conv_milo",
                participantId = "being_milo",
                unreadCount = 1,
                messages = listOf(
                    ChatMessage(
                        id = "m_1",
                        senderId = "being_milo",
                        type = MessageType.TEXT,
                        text = "Just heard the courtyard echo idea — want to sync our afternoon coffee walk?",
                        timestampLabel = "2:14 PM",
                        isRead = true,
                    ),
                    ChatMessage(
                        id = "m_2",
                        senderId = meId,
                        type = MessageType.TEXT,
                        text = "Yes! Bringing my sketchbook and the film roll from Sunday.",
                        timestampLabel = "2:16 PM",
                        isRead = true,
                        reaction = "✨",
                    ),
                    ChatMessage(
                        id = "m_3",
                        senderId = "being_milo",
                        type = MessageType.VOICE,
                        text = "Voice note · synth chord preview",
                        voiceDurationSec = 18,
                        timestampLabel = "2:19 PM",
                        isRead = false,
                    ),
                ),
            ),
            Conversation(
                id = "conv_sora",
                participantId = "being_sora",
                unreadCount = 0,
                messages = listOf(
                    ChatMessage(
                        id = "m_4",
                        senderId = "being_sora",
                        type = MessageType.IMAGE,
                        text = "Morning reflection shot before the mist cleared",
                        media = MediaSource.Drawable(R.drawable.img_feed_architecture_1795922968927),
                        timestampLabel = "11:02 AM",
                        isRead = true,
                        reaction = "🤍",
                    ),
                    ChatMessage(
                        id = "m_5",
                        senderId = meId,
                        type = MessageType.TEXT,
                        text = "The soft lavender reflection on the pool is unreal, Sora.",
                        timestampLabel = "11:10 AM",
                        isRead = true,
                    ),
                ),
            ),
            Conversation(
                id = "conv_hana",
                participantId = "being_hana",
                unreadCount = 0,
                messages = listOf(
                    ChatMessage(
                        id = "m_6",
                        senderId = "being_hana",
                        type = MessageType.TEXT,
                        text = "Saved a small matte pearl vessel for your desk!",
                        timestampLabel = "Yesterday",
                        isRead = true,
                    ),
                ),
            ),
        ),
    )
    override val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _notifications = MutableStateFlow(
        listOf(
            NotificationItem(
                id = "notif_1",
                type = NotificationType.FOLLOW_REQUEST,
                actorId = "being_kai",
                message = "requested to sync with your Digital Being",
                timestampLabel = "14m",
                group = NotificationGroup.TODAY,
                isRead = false,
            ),
            NotificationItem(
                id = "notif_2",
                type = NotificationType.LIKE,
                actorId = "being_milo",
                message = "loved your Sunday pavilion moment",
                timestampLabel = "32m",
                group = NotificationGroup.TODAY,
                isRead = false,
                targetPostId = "post_6",
            ),
            NotificationItem(
                id = "notif_3",
                type = NotificationType.COMMENT,
                actorId = "being_hana",
                message = "commented: \"The soft curve of light here is timeless.\"",
                timestampLabel = "1h",
                group = NotificationGroup.TODAY,
                isRead = false,
                targetPostId = "post_1",
            ),
            NotificationItem(
                id = "notif_4",
                type = NotificationType.MENTION,
                actorId = "being_nova",
                message = "mentioned @aria.sync in Calm Digital Worlds",
                timestampLabel = "4h",
                group = NotificationGroup.TODAY,
                isRead = true,
                targetPostId = "post_3",
            ),
            NotificationItem(
                id = "notif_5",
                type = NotificationType.RELATIONSHIP_CONFIRMED,
                actorId = "being_milo",
                message = "mutually confirmed your relationship link on Bable",
                timestampLabel = "Yesterday",
                group = NotificationGroup.EARLIER,
                isRead = true,
                actionResolved = true,
                actionOutcomeLabel = "Linked",
            ),
            NotificationItem(
                id = "notif_6",
                type = NotificationType.FOLLOW,
                actorId = "being_sora",
                message = "synced with your Digital Being",
                timestampLabel = "2d",
                group = NotificationGroup.EARLIER,
                isRead = true,
            ),
        ),
    )
    override val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _drafts = MutableStateFlow(
        listOf(
            DraftPost(
                id = "draft_1",
                type = PostType.TEXT,
                caption = "Collecting soft lighting textures for autumn studio notes…",
                mediaItems = listOf(
                    MediaSource.AmbientCanvas(
                        startColorHex = 0xFFEDE8FF,
                        endColorHex = 0xFFE9F5F1,
                        accentText = "Collecting soft lighting textures for autumn studio notes…",
                    ),
                ),
                privacy = PostPrivacy.FOLLOWERS,
                filterTag = "Natural",
                savedAtLabel = "Saved yesterday",
            ),
        ),
    )
    override val drafts: StateFlow<List<DraftPost>> = _drafts.asStateFlow()

    override fun getProfile(userId: String): UserProfile? = _users.value[userId]

    override suspend fun updateCurrentUserProfile(displayName: String, bio: String) {
        _users.update { map ->
            val current = map[meId] ?: return@update map
            map + (meId to current.copy(displayName = displayName.trim(), bio = bio.trim()))
        }
    }

    override suspend fun updateCurrentUserBeing(being: DigitalBeingConfig) {
        _users.update { map ->
            val current = map[meId] ?: return@update map
            map + (meId to current.copy(being = being))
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
        _users.update { map ->
            val current = map[meId] ?: return@update map
            map + (
                meId to current.copy(
                    displayName = displayName.trim(),
                    username = username.trim().lowercase(),
                    pronouns = pronouns.trim(),
                    bio = bio.trimEnd(),
                    website = website.trim(),
                    avatarMedia = avatarMedia,
                    customization = customization,
                    privacy = privacy,
                )
                )
        }
    }

    override suspend fun updateAvatarMedia(avatarMedia: ProfileAvatarMedia) {
        _users.update { map ->
            val current = map[meId] ?: return@update map
            map + (meId to current.copy(avatarMedia = avatarMedia))
        }
    }

    override suspend fun saveHighlight(highlight: StoryHighlight) {
        _users.update { map ->
            val current = map[meId] ?: return@update map
            val existingIdx = current.highlights.indexOfFirst { it.id == highlight.id }
            val updatedList = if (existingIdx >= 0) {
                current.highlights.toMutableList().apply { set(existingIdx, highlight) }
            } else {
                listOf(highlight) + current.highlights
            }
            map + (meId to current.copy(highlights = updatedList))
        }
    }

    override suspend fun deleteHighlight(highlightId: String) {
        _users.update { map ->
            val current = map[meId] ?: return@update map
            map + (meId to current.copy(highlights = current.highlights.filterNot { it.id == highlightId }))
        }
    }

    override suspend fun reorderHighlights(orderedIds: List<String>) {
        _users.update { map ->
            val current = map[meId] ?: return@update map
            val byId = current.highlights.associateBy { it.id }
            val reordered = orderedIds.mapNotNull { byId[it] } +
                current.highlights.filterNot { it.id in orderedIds }
            map + (meId to current.copy(highlights = reordered))
        }
    }

    override suspend fun refreshFeed() {
        delay(550)
    }

    override suspend fun loadNextPage() {
        if (!_hasMoreFeed.value) return
        delay(350)
        _posts.update { existing ->
            val existingIds = existing.map { it.id }.toSet()
            existing + paginatedExtraPosts.filterNot { it.id in existingIds }
        }
        _hasMoreFeed.value = false
    }

    override suspend fun markPulseSeen(pulseId: String) {
        _pulses.update { list ->
            list.map { if (it.id == pulseId) it.copy(isSeen = true) else it }
        }
    }

    override suspend fun publishPulse(media: MediaSource, caption: String, moodTag: String?) {
        val newSlide = PulseSlide(
            id = "ps_${System.currentTimeMillis()}",
            media = media,
            caption = caption.ifBlank { "Synced a new moment" },
            timestampLabel = "Just now",
            moodTag = moodTag,
        )
        _pulses.update { list ->
            val existingMe = list.firstOrNull { it.userId == meId }
            if (existingMe != null) {
                list.map {
                    if (it.userId == meId) {
                        it.copy(slides = it.slides + newSlide, isSeen = false)
                    } else {
                        it
                    }
                }
            } else {
                listOf(PulseStory("pulse_me", meId, listOf(newSlide), isSeen = false)) + list
            }
        }
    }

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
        val resolvedMedia = if (mediaItems.isEmpty() && type == PostType.TEXT) {
            listOf(
                MediaSource.AmbientCanvas(
                    startColorHex = 0xFFECE8FF,
                    endColorHex = 0xFFF2F6FF,
                    accentText = caption,
                ),
            )
        } else {
            mediaItems
        }
        val newPost = FeedPost(
            id = "post_${System.currentTimeMillis()}",
            authorId = meId,
            type = type,
            mediaItems = resolvedMedia,
            caption = caption,
            textCardTitle = textCardTitle,
            videoDurationLabel = if (type == PostType.VIDEO) "0:28" else null,
            locationOrVibe = locationOrVibe?.takeIf { it.isNotBlank() } ?: "Synced now",
            timestampLabel = "Just now",
            likesCount = 1,
            isLiked = true,
            privacy = privacy,
            category = category,
            filterTag = filterTag,
        )
        _posts.update { listOf(newPost) + it }
        _users.update { map ->
            val me = map[meId] ?: return@update map
            map + (meId to me.copy(postsCount = me.postsCount + 1))
        }
        return newPost
    }

    override suspend fun saveDraft(
        type: PostType,
        caption: String,
        mediaItems: List<MediaSource>,
        privacy: PostPrivacy,
        filterTag: String,
    ) {
        val draft = DraftPost(
            id = "draft_${System.currentTimeMillis()}",
            type = type,
            caption = caption,
            mediaItems = mediaItems,
            privacy = privacy,
            filterTag = filterTag,
            savedAtLabel = "Saved just now",
        )
        _drafts.update { listOf(draft) + it }
    }

    override suspend fun deleteDraft(draftId: String) {
        _drafts.update { list -> list.filterNot { it.id == draftId } }
    }

    override suspend fun hidePost(postId: String) {
        _posts.update { list -> list.filterNot { it.id == postId } }
    }

    override suspend fun toggleLike(postId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) {
                    val nowLiked = !post.isLiked
                    post.copy(
                        isLiked = nowLiked,
                        likesCount = (post.likesCount + if (nowLiked) 1 else -1).coerceAtLeast(0),
                    )
                } else {
                    post
                }
            }
        }
    }

    override suspend fun setLiked(postId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId && !post.isLiked) {
                    post.copy(isLiked = true, likesCount = post.likesCount + 1)
                } else {
                    post
                }
            }
        }
    }

    override suspend fun toggleSave(postId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) post.copy(isSaved = !post.isSaved) else post
            }
        }
    }

    override suspend fun addComment(postId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val me = _users.value[meId] ?: return
        val comment = CommentItem(
            id = "c_${System.currentTimeMillis()}",
            authorId = me.id,
            authorName = me.displayName,
            authorUsername = me.username,
            authorBeing = me.being,
            text = trimmed,
            timestampLabel = "Just now",
        )
        _posts.update { list ->
            list.map { post ->
                if (post.id == postId) post.copy(comments = post.comments + comment) else post
            }
        }
    }

    override suspend fun toggleCommentLike(postId: String, commentId: String) {
        _posts.update { list ->
            list.map { post ->
                if (post.id != postId) return@map post
                post.copy(
                    comments = post.comments.map { c ->
                        if (c.id == commentId) {
                            val liked = !c.isLiked
                            c.copy(isLiked = liked, likesCount = (c.likesCount + if (liked) 1 else -1).coerceAtLeast(0))
                        } else {
                            c
                        }
                    },
                )
            }
        }
    }

    override suspend fun toggleFollow(targetUserId: String) {
        if (targetUserId == meId) return
        _users.update { map ->
            val target = map[targetUserId] ?: return@update map
            val me = map[meId] ?: return@update map
            val nowFollowing = !target.isFollowing
            map + (
                targetUserId to target.copy(
                    isFollowing = nowFollowing,
                    followersCount = (target.followersCount + if (nowFollowing) 1 else -1).coerceAtLeast(0),
                )
                ) + (
                meId to me.copy(
                    followingCount = (me.followingCount + if (nowFollowing) 1 else -1).coerceAtLeast(0),
                )
                )
        }
    }

    override suspend fun respondToFollowRequest(notificationId: String, accept: Boolean) {
        val targetNotif = _notifications.value.firstOrNull { it.id == notificationId } ?: return
        _notifications.update { list ->
            list.map {
                if (it.id == notificationId) {
                    it.copy(
                        isRead = true,
                        actionResolved = true,
                        actionOutcomeLabel = if (accept) "Synced" else "Declined",
                    )
                } else {
                    it
                }
            }
        }
        if (accept) {
            _users.update { map ->
                val me = map[meId] ?: return@update map
                val actor = map[targetNotif.actorId] ?: return@update map
                map + (meId to me.copy(followersCount = me.followersCount + 1)) +
                    (actor.id to actor.copy(isFollowing = true))
            }
        }
    }

    override suspend fun updateRelationship(info: RelationshipInfo) {
        _users.update { map ->
            val me = map[meId] ?: return@update map
            map + (meId to me.copy(relationship = info))
        }
    }

    override suspend fun requestMutualLink(targetUserId: String, statusType: RelationshipStatusType) {
        val target = _users.value[targetUserId] ?: return
        _users.update { map ->
            val me = map[meId] ?: return@update map
            map + (
                meId to me.copy(
                    relationship = me.relationship.copy(
                        statusType = statusType,
                        linkedUserId = target.id,
                        linkedUsername = target.username,
                        linkedDisplayName = target.displayName,
                        isMutuallyConfirmed = false,
                    ),
                )
                )
        }
        // Create an interactive confirmation notification so the user can experience mutual confirmation
        val requestNotif = NotificationItem(
            id = "notif_rel_${System.currentTimeMillis()}",
            type = NotificationType.RELATIONSHIP_REQUEST,
            actorId = target.id,
            message = "is ready to mutually confirm '${statusType.label}' with you",
            timestampLabel = "Just now",
            group = NotificationGroup.TODAY,
            isRead = false,
            proposedRelationshipStatus = statusType,
        )
        _notifications.update { listOf(requestNotif) + it }
    }

    override suspend fun respondToRelationshipRequest(notificationId: String, accept: Boolean) {
        val notif = _notifications.value.firstOrNull { it.id == notificationId } ?: return
        _notifications.update { list ->
            list.map {
                if (it.id == notificationId) {
                    it.copy(
                        isRead = true,
                        actionResolved = true,
                        actionOutcomeLabel = if (accept) "Mutually Linked" else "Declined",
                    )
                } else {
                    it
                }
            }
        }
        val actor = _users.value[notif.actorId] ?: return
        val status = notif.proposedRelationshipStatus ?: RelationshipStatusType.IN_A_RELATIONSHIP
        if (accept) {
            _users.update { map ->
                val me = map[meId] ?: return@update map
                map + (
                    meId to me.copy(
                        relationship = me.relationship.copy(
                            statusType = status,
                            linkedUserId = actor.id,
                            linkedUsername = actor.username,
                            linkedDisplayName = actor.displayName,
                            isMutuallyConfirmed = true,
                        ),
                    )
                    ) + (
                    actor.id to actor.copy(
                        relationship = actor.relationship.copy(
                            statusType = status,
                            linkedUserId = me.id,
                            linkedUsername = me.username,
                            linkedDisplayName = me.displayName,
                            isMutuallyConfirmed = true,
                        ),
                    )
                    )
            }
        }
    }

    override suspend fun getOrCreateConversation(participantId: String): String {
        val existing = _conversations.value.firstOrNull { it.participantId == participantId }
        if (existing != null) return existing.id
        val newConv = Conversation(
            id = "conv_${participantId}_${System.currentTimeMillis()}",
            participantId = participantId,
            messages = emptyList(),
        )
        _conversations.update { listOf(newConv) + it }
        return newConv.id
    }

    override suspend fun sendTextMessage(conversationId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val msgId = "msg_${System.currentTimeMillis()}"
        appendMessage(
            conversationId,
            ChatMessage(
                id = msgId,
                senderId = meId,
                type = MessageType.TEXT,
                text = trimmed,
                timestampLabel = "Now",
                isRead = false,
                deliveryStatus = MessageDeliveryStatus.SENDING,
            ),
        )
        delay(220)
        updateMessageDelivery(conversationId, msgId, MessageDeliveryStatus.SENT, false)
        delay(260)
        updateMessageDelivery(conversationId, msgId, MessageDeliveryStatus.SEEN, true)
        simulateBeingReply(conversationId)
    }

    override suspend fun sendMediaMessage(conversationId: String, media: MediaSource, caption: String) {
        val msgId = "msg_${System.currentTimeMillis()}"
        appendMessage(
            conversationId,
            ChatMessage(
                id = msgId,
                senderId = meId,
                type = MessageType.IMAGE,
                text = caption.ifBlank { "Shared a photo" },
                media = media,
                timestampLabel = "Now",
                isRead = false,
                deliveryStatus = MessageDeliveryStatus.SENDING,
            ),
        )
        delay(320)
        updateMessageDelivery(conversationId, msgId, MessageDeliveryStatus.SEEN, true)
        simulateBeingReply(conversationId)
    }

    override suspend fun sendVoiceMessage(conversationId: String, durationSec: Int) {
        val msgId = "msg_${System.currentTimeMillis()}"
        appendMessage(
            conversationId,
            ChatMessage(
                id = msgId,
                senderId = meId,
                type = MessageType.VOICE,
                text = "Voice note",
                voiceDurationSec = durationSec.coerceAtLeast(3),
                timestampLabel = "Now",
                isRead = false,
                deliveryStatus = MessageDeliveryStatus.SENDING,
            ),
        )
        delay(260)
        updateMessageDelivery(conversationId, msgId, MessageDeliveryStatus.DELIVERED, false)
    }

    private fun updateMessageDelivery(
        conversationId: String,
        messageId: String,
        status: MessageDeliveryStatus,
        isRead: Boolean,
    ) {
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id != conversationId) return@map conv
                conv.copy(
                    messages = conv.messages.map { m ->
                        if (m.id == messageId) m.copy(deliveryStatus = status, isRead = isRead) else m
                    },
                )
            }
        }
    }

    override suspend fun sendPulseReply(participantId: String, pulseCaption: String, replyText: String) {
        val convId = getOrCreateConversation(participantId)
        appendMessage(
            convId,
            ChatMessage(
                id = "msg_${System.currentTimeMillis()}",
                senderId = meId,
                type = MessageType.PULSE_REPLY,
                text = "Replied to Pulse (\"$pulseCaption\"): $replyText",
                timestampLabel = "Now",
                isRead = true,
            ),
        )
    }

    private fun appendMessage(conversationId: String, message: ChatMessage) {
        _conversations.update { list ->
            val updated = list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(messages = conv.messages + message)
                } else {
                    conv
                }
            }
            val active = updated.firstOrNull { it.id == conversationId }
            if (active != null) listOf(active) + updated.filterNot { it.id == conversationId } else updated
        }
    }

    private suspend fun simulateBeingReply(conversationId: String) {
        val conv = _conversations.value.firstOrNull { it.id == conversationId } ?: return
        val participant = _users.value[conv.participantId] ?: return
        if (!participant.isOnline) return
        delay(450)
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(isTyping = true) else it }
        }
        delay(1100)
        val replies = listOf(
            "Love that energy — syncing up soon!",
            "That looks so serene. Sending you a quiet high-five.",
            "Saved this moment. Tell me everything when we meet!",
        )
        val replyMsg = ChatMessage(
            id = "msg_r_${System.currentTimeMillis()}",
            senderId = participant.id,
            type = MessageType.TEXT,
            text = replies[(conv.messages.size) % replies.size],
            timestampLabel = "Now",
            isRead = true,
        )
        _conversations.update { list ->
            list.map {
                if (it.id == conversationId) {
                    it.copy(isTyping = false, messages = it.messages + replyMsg)
                } else {
                    it
                }
            }
        }
    }

    override suspend fun reactToMessage(conversationId: String, messageId: String, reaction: String?) {
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id != conversationId) return@map conv
                conv.copy(
                    messages = conv.messages.map { m ->
                        if (m.id == messageId) {
                            m.copy(reaction = if (m.reaction == reaction) null else reaction)
                        } else {
                            m
                        }
                    },
                )
            }
        }
    }

    override suspend fun markConversationRead(conversationId: String) {
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        unreadCount = 0,
                        messages = conv.messages.map { it.copy(isRead = true) },
                    )
                } else {
                    conv
                }
            }
        }
    }

    override suspend fun toggleMuteConversation(conversationId: String) {
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(isMuted = !it.isMuted) else it }
        }
    }

    override suspend fun clearConversation(conversationId: String) {
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(messages = emptyList(), unreadCount = 0) else it }
        }
    }

    override suspend fun markAllRead() {
        _notifications.update { list -> list.map { it.copy(isRead = true) } }
    }

    override suspend fun prepareMedia(localUri: String): MediaSource = MediaSource.ContentUri(localUri)
}
