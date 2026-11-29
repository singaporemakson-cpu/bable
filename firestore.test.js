const { test, describe, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-no-project';
const DB_ID = 'ai-studio-android-bable-a0ca50f2-0b7b-4d4b-90aa-de42f90d8317';

let testEnv;

function validUserPayload(uid, username = 'nova_being', overrides = {}) {
  const now = new Date();
  return {
    uid,
    displayName: 'Nova',
    username,
    bio: 'Exploring the digital cosmos.',
    pronouns: 'they/them',
    website: 'bable.app',
    discoverable: true,
    privateAccount: false,
    showPronounsPublicly: true,
    showWebsitePublicly: true,
    allowProfileVideoAutoplay: true,
    showTaggedPostsPublicly: true,
    beingBodyColorHex: 0xFF9C86FA,
    beingAuraColorHex: 0xFFD9CFFF,
    beingCheekColorHex: 0xFFFFA8BE,
    beingAccessory: 'HALO',
    beingExpression: 'HAPPY',
    beingMoodLabel: 'In sync',
    avatarVideoDurationMs: 0,
    avatarVideoTrimStartMs: 0,
    avatarVideoTrimEndMs: 0,
    preferVideoAvatar: false,
    atmosphere: 'LAVENDER',
    backgroundStyle: 'SOFT_VEIL',
    gridColumns: 'CLASSIC_THREE',
    showMoodChip: true,
    showHighlightsRow: true,
    relationshipStatus: 'SINGLE',
    relationshipCustomStatus: '',
    relationshipPublic: true,
    relationshipMutuallyConfirmed: false,
    highlights: [],
    interests: ['PHOTOGRAPHY', 'ART'],
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    online: true,
    verifiedBeing: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPostPayload(authorId, overrides = {}) {
  const now = new Date();
  return {
    authorId,
    type: 'PHOTO',
    mediaItems: [
      { kind: 'AMBIENT', startColorHex: 0xFF9C86FA, endColorHex: 0xFFD9CFFF, accentText: 'Golden Hour' },
    ],
    caption: 'Quiet evening light across the clouds.',
    likesCount: 0,
    commentsCount: 0,
    visibility: 'EVERYONE',
    category: 'PHOTOGRAPHY',
    filterTag: 'Natural',
    taggedUserIds: [],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: '127.0.0.1',
      port: 8085,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
    },
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function dbFor(uid) {
  const ctx = uid ? testEnv.authenticatedContext(uid) : testEnv.unauthenticatedContext();
  return ctx.firestore({ databaseId: DB_ID });
}

describe('Bable Firestore Security Rules', () => {
  test('denies all unauthenticated reads and writes', async () => {
    const anonDb = dbFor(null);
    await assertFails(anonDb.collection('users').doc('alice').get());
    await assertFails(anonDb.collection('posts').where('visibility', '==', 'EVERYONE').get());
    await assertFails(anonDb.collection('usernames').doc('nova_being').get());
    await assertFails(anonDb.collection('users').doc('alice').set(validUserPayload('alice')));
    await assertFails(anonDb.collection('reports').doc('r1').set({
      reporterId: 'alice',
      targetType: 'POST',
      targetId: 'p1',
      reason: 'spam',
      createdAt: new Date(),
    }));
  });

  test('enforces user profile creation, owner-only edits, verifiedBeing guard, and PII isolation', async () => {
    const aliceDb = dbFor('alice');
    const bobDb = dbFor('bob');

    // Valid creation by owner
    await assertSucceeds(aliceDb.collection('users').doc('alice').set(validUserPayload('alice', 'alice.moon')));

    // Cannot create profile with forged verifiedBeing = true
    await assertFails(
      bobDb.collection('users').doc('bob').set(validUserPayload('bob', 'bob_sky', { verifiedBeing: true }))
    );

    // Cannot create profile under another UID
    await assertFails(
      bobDb.collection('users').doc('charlie').set(validUserPayload('charlie', 'charlie_star'))
    );

    // Owner can update bio & displayName while keeping uid/createdAt/verifiedBeing immutable
    const aliceSnap = await aliceDb.collection('users').doc('alice').get();
    await assertSucceeds(
      aliceDb.collection('users').doc('alice').update({
        bio: 'Updated cosmic bio',
        updatedAt: new Date(),
      })
    );

    // Owner cannot self-escalate verifiedBeing
    await assertFails(
      aliceDb.collection('users').doc('alice').update({
        verifiedBeing: true,
        updatedAt: new Date(),
      })
    );

    // Bob cannot edit Alice's bio
    await assertFails(
      bobDb.collection('users').doc('alice').update({
        bio: 'Hacked',
        updatedAt: new Date(),
      })
    );

    // Owner CAN increment/decrement own postsCount by ±1, but NOT jump by +5; Bob CANNOT change Alice's postsCount
    await assertSucceeds(
      aliceDb.collection('users').doc('alice').update({
        postsCount: 1,
        updatedAt: new Date(),
      })
    );
    await assertFails(
      aliceDb.collection('users').doc('alice').update({
        postsCount: 6,
        updatedAt: new Date(),
      })
    );
    await assertFails(
      bobDb.collection('users').doc('alice').update({
        postsCount: 2,
        updatedAt: new Date(),
      })
    );

    // Bob CAN increment Alice's followersCount by +1 (for follow action), but NOT by +10
    await assertSucceeds(
      bobDb.collection('users').doc('alice').update({
        followersCount: 1,
        updatedAt: new Date(),
      })
    );
    await assertFails(
      bobDb.collection('users').doc('alice').update({
        followersCount: 11,
        updatedAt: new Date(),
      })
    );

    // Private PII subcollection strictly owner-only
    await assertSucceeds(
      aliceDb.collection('users').doc('alice').collection('private').doc('account').set({
        uid: 'alice',
        email: 'alice@example.com',
        hiddenPostIds: [],
        blockedUserIds: [],
        updatedAt: new Date(),
      })
    );
    await assertSucceeds(
      aliceDb.collection('users').doc('alice').collection('private').doc('account').get()
    );
    await assertFails(
      bobDb.collection('users').doc('alice').collection('private').doc('account').get()
    );

    // Discoverable list query succeeds; unfiltered list fails
    await assertSucceeds(aliceDb.collection('users').where('discoverable', '==', true).get());
    await assertFails(bobDb.collection('users').get());

    // Confirm aliceSnap existed
    if (!aliceSnap.exists) throw new Error('Expected alice doc to exist');
  });

  test('enforces globally unique, case-insensitive, non-reserved username reservations', async () => {
    const aliceDb = dbFor('alice');
    const bobDb = dbFor('bob');
    const now = new Date();

    // Valid reservation succeeds
    await assertSucceeds(
      aliceDb.collection('usernames').doc('nova.light').set({
        ownerId: 'alice',
        username: 'nova.light',
        createdAt: now,
      })
    );

    // Checking availability via get succeeds for signed-in user; listing all usernames is denied
    await assertSucceeds(bobDb.collection('usernames').doc('nova.light').get());
    await assertFails(bobDb.collection('usernames').get());

    // Bob cannot overwrite/claim Alice's reserved username (duplicate prevention)
    await assertFails(
      bobDb.collection('usernames').doc('nova.light').set({
        ownerId: 'bob',
        username: 'nova.light',
        createdAt: now,
      })
    );

    // Reserved handles & invalid formats rejected
    await assertFails(
      bobDb.collection('usernames').doc('admin').set({
        ownerId: 'bob',
        username: 'admin',
        createdAt: now,
      })
    );
    await assertFails(
      bobDb.collection('usernames').doc('UpperCase').set({
        ownerId: 'bob',
        username: 'UpperCase',
        createdAt: now,
      })
    );
    await assertFails(
      bobDb.collection('usernames').doc('bad..name').set({
        ownerId: 'bob',
        username: 'bad..name',
        createdAt: now,
      })
    );

    // Bob cannot delete Alice's username, but Alice can release her own
    await assertFails(bobDb.collection('usernames').doc('nova.light').delete());
    await assertSucceeds(aliceDb.collection('usernames').doc('nova.light').delete());
  });

  test('enforces posts, likes, comments, saves, visibility filtering, and owner deletion', async () => {
    const aliceDb = dbFor('alice');
    const bobDb = dbFor('bob');
    const now = new Date();

    // Alice publishes a public post (bundled media), an inline compressed photo post, and a Close Beings post
    await assertSucceeds(
      aliceDb.collection('posts').doc('post_public').set(
        validPostPayload('alice', {
          mediaItems: [{ kind: 'BUNDLED', drawableKey: 'architecture' }],
        })
      )
    );
    await assertSucceeds(
      aliceDb.collection('posts').doc('post_inline').set(
        validPostPayload('alice', {
          mediaItems: [{ kind: 'INLINE_IMAGE', dataUri: 'data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/' }],
        })
      )
    );
    await assertSucceeds(
      aliceDb.collection('posts').doc('post_private').set(
        validPostPayload('alice', { visibility: 'CLOSE_BEINGS' })
      )
    );

    // Filtered public query succeeds for Bob; unfiltered posts list fails
    await assertSucceeds(bobDb.collection('posts').where('visibility', '==', 'EVERYONE').get());
    await assertFails(bobDb.collection('posts').get());

    // Bob can read Alice's public post, but NOT Alice's CLOSE_BEINGS post
    await assertSucceeds(bobDb.collection('posts').doc('post_public').get());
    await assertFails(bobDb.collection('posts').doc('post_private').get());

    // Alice can read her own CLOSE_BEINGS post
    await assertSucceeds(aliceDb.collection('posts').where('authorId', '==', 'alice').get());

    // Bob can like Alice's post (like doc + likesCount +1), but cannot edit caption or delete post
    await assertSucceeds(
      bobDb.collection('posts').doc('post_public').collection('likes').doc('bob').set({
        uid: 'bob',
        createdAt: now,
      })
    );
    await assertSucceeds(
      bobDb.collection('posts').doc('post_public').update({
        likesCount: 1,
        updatedAt: now,
      })
    );
    await assertFails(
      bobDb.collection('posts').doc('post_public').update({
        caption: 'Hijacked caption',
        updatedAt: now,
      })
    );
    await assertFails(bobDb.collection('posts').doc('post_public').delete());

    // Bob can comment on Alice's post and query comments filtered by postId
    await assertSucceeds(
      bobDb.collection('posts').doc('post_public').collection('comments').doc('c1').set({
        postId: 'post_public',
        authorId: 'bob',
        authorName: 'Bob',
        authorUsername: 'bob_sky',
        authorBeingBodyHex: 0xFF7BC8B2,
        authorBeingAuraHex: 0xFFC5F2E2,
        authorBeingAccessory: 'SPROUT',
        authorBeingExpression: 'HAPPY',
        text: 'Love this vibe!',
        likesCount: 0,
        createdAt: now,
      })
    );
    await assertSucceeds(
      bobDb.collection('posts').doc('post_public').collection('comments')
        .where('postId', '==', 'post_public').get()
    );

    // Alice can delete her own post
    await assertSucceeds(aliceDb.collection('posts').doc('post_public').delete());
  });

  test('enforces strict 2-member privacy on conversations and messages', async () => {
    const aliceDb = dbFor('alice');
    const bobDb = dbFor('bob');
    const eveDb = dbFor('eve');
    const now = new Date();
    const convId = 'alice_bob';

    // Alice creates 1:1 conversation with Bob
    await assertSucceeds(
      aliceDb.collection('conversations').doc(convId).set({
        memberUids: ['alice', 'bob'],
        lastMessageText: 'Hey Bob!',
        lastMessageSenderId: 'alice',
        lastMessageAt: now,
        unreadCounts: { alice: 0, bob: 1 },
        mutedBy: [],
        typingBy: [],
        createdAt: now,
        updatedAt: now,
      })
    );

    // Alice sends a message
    await assertSucceeds(
      aliceDb.collection('conversations').doc(convId).collection('messages').doc('m1').set({
        conversationId: convId,
        memberUids: ['alice', 'bob'],
        senderId: 'alice',
        type: 'TEXT',
        text: 'Hey Bob!',
        voiceDurationSec: 0,
        read: false,
        createdAt: now,
      })
    );

    // Bob can read conversation & messages via memberUids filter
    await assertSucceeds(bobDb.collection('conversations').where('memberUids', 'array-contains', 'bob').get());
    await assertSucceeds(
      bobDb.collection('conversations').doc(convId).collection('messages')
        .where('memberUids', 'array-contains', 'bob').get()
    );

    // Bob can mark Alice's message as read and add a reaction, but cannot alter text
    await assertSucceeds(
      bobDb.collection('conversations').doc(convId).collection('messages').doc('m1').update({
        read: true,
        reaction: '✨',
      })
    );
    await assertFails(
      bobDb.collection('conversations').doc(convId).collection('messages').doc('m1').update({
        text: 'Tampered',
      })
    );

    // Eve (non-member) is strictly denied reading or writing conversation or messages
    await assertFails(eveDb.collection('conversations').doc(convId).get());
    await assertFails(eveDb.collection('conversations').doc(convId).collection('messages').doc('m1').get());
    await assertFails(
      eveDb.collection('conversations').doc(convId).collection('messages').doc('m2').set({
        conversationId: convId,
        memberUids: ['alice', 'bob'],
        senderId: 'eve',
        type: 'TEXT',
        text: 'Intrusion',
        voiceDurationSec: 0,
        read: false,
        createdAt: now,
      })
    );
  });

  test('enforces stories, notifications, follows, drafts, and write-only reports', async () => {
    const aliceDb = dbFor('alice');
    const bobDb = dbFor('bob');
    const now = new Date();
    const tomorrow = new Date(now.getTime() + 24 * 60 * 60 * 1000);

    // Story creation & filtered read
    await assertSucceeds(
      aliceDb.collection('stories').doc('s1').set({
        userId: 'alice',
        visibility: 'EVERYONE',
        slides: [{ id: 'sl1', caption: 'Morning pulse', moodTag: 'Calm' }],
        expiresAt: tomorrow,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertSucceeds(bobDb.collection('stories').where('visibility', '==', 'EVERYONE').get());
    await assertFails(bobDb.collection('stories').doc('s1').delete());

    // Follow edges
    await assertSucceeds(
      bobDb.collection('users').doc('bob').collection('following').doc('alice').set({
        uid: 'alice',
        createdAt: now,
      })
    );
    await assertSucceeds(
      bobDb.collection('users').doc('alice').collection('followers').doc('bob').set({
        uid: 'bob',
        createdAt: now,
      })
    );
    await assertFails(
      bobDb.collection('users').doc('alice').collection('following').doc('charlie').set({
        uid: 'charlie',
        createdAt: now,
      })
    );

    // Notifications: Bob can send Alice a notification with actorId == bob; only Alice can read/mark read
    await assertSucceeds(
      bobDb.collection('users').doc('alice').collection('notifications').doc('n1').set({
        type: 'FOLLOW',
        actorId: 'bob',
        message: 'synced with your Being',
        read: false,
        actionResolved: false,
        createdAt: now,
      })
    );
    await assertFails(bobDb.collection('users').doc('alice').collection('notifications').get());
    await assertSucceeds(aliceDb.collection('users').doc('alice').collection('notifications').get());
    await assertSucceeds(
      aliceDb.collection('users').doc('alice').collection('notifications').doc('n1').update({
        read: true,
      })
    );

    // Reports: write-only
    await assertSucceeds(
      bobDb.collection('reports').doc('rep1').set({
        reporterId: 'bob',
        targetType: 'POST',
        targetId: 'post_public',
        reason: 'Spam or misleading content',
        createdAt: now,
      })
    );
    await assertFails(bobDb.collection('reports').doc('rep1').get());
    await assertFails(aliceDb.collection('reports').get());
  });
});
