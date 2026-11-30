/**
 * Bable Web Companion App — Shared Firebase Backend with Bable for Android
 *
 * Connects to the EXACT SAME Firebase project & named Cloud Firestore database as the Android app:
 *   projectId:  gen-lang-client-0028817926
 *   databaseId: ai-studio-android-bable-a0ca50f2-0b7b-4d4b-90aa-de42f90d8317
 *
 * Supported shareable links (same structure as Instagram & Android deep links):
 *   - Profile: /@username   or #/@username
 *   - Post:    /p/{postId}  or #/p/{postId}
 *   - Feed:    /            or #/
 */

import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  collection,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  increment,
  limit,
  onSnapshot,
  query,
  serverTimestamp,
  where,
  writeBatch,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";

const SHARED_DATABASE_ID = "ai-studio-android-bable-a0ca50f2-0b7b-4d4b-90aa-de42f90d8317";

const RESERVED_USERNAMES = new Set([
  "admin", "administrator", "bable", "support", "help", "system",
  "official", "staff", "moderator", "root", "security", "privacy",
  "terms", "about", "api", "app", "auth", "login", "signup",
  "settings", "discover", "messages", "notifications", "profile",
]);

const mainEl = document.getElementById("mainContent");
const authActionsEl = document.getElementById("authActions");
const connectingBar = document.getElementById("connectingBar");
const connectingText = document.getElementById("connectingText");
const configWarning = document.getElementById("configWarning");

let auth = null;
let db = null;
let currentUser = null;
let usersCache = new Map();
let likedPostIds = new Set();
let unsubscribeFeed = null;

function setConnecting(visible, label = "Connecting to Bable…") {
  connectingText.textContent = label;
  connectingBar.classList.toggle("hidden", !visible);
}

function parseRoute() {
  const hash = window.location.hash.replace(/^#/, "").trim();
  const path = (hash || window.location.pathname).replace(/^\/+|\/+$/g, "");
  if (!path) return { kind: "feed" };
  const parts = path.split("/");
  if (parts[0].startsWith("@") && parts[0].length > 1) {
    return { kind: "profile", username: parts[0].slice(1).toLowerCase() };
  }
  if (parts[0] === "u" && parts[1]) {
    return { kind: "profile", username: parts[1].replace(/^@/, "").toLowerCase() };
  }
  if (parts[0] === "p" && parts[1]) {
    return { kind: "post", postId: parts[1] };
  }
  return { kind: "feed" };
}

function escapeHtml(text = "") {
  return String(text)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function formatCompact(count) {
  const n = Number(count || 0);
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(1)}M`;
  if (n >= 1_000) return `${(n / 1_000).toFixed(1)}K`;
  return String(n);
}

function createdAtMillis(item) {
  const ts = item?.createdAt;
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  return 0;
}

function shareableProfileUrl(username) {
  return `${window.location.origin}/@${encodeURIComponent(username.toLowerCase())}`;
}

function shareablePostUrl(postId) {
  return `${window.location.origin}/p/${encodeURIComponent(postId)}`;
}

async function copyLink(url) {
  try {
    await navigator.clipboard.writeText(url);
    setConnecting(true, `Copied link: ${url}`);
    setTimeout(() => setConnecting(false), 1800);
  } catch {
    window.prompt("Copy link:", url);
  }
}

async function fetchUserById(uid) {
  if (!uid) return null;
  if (usersCache.has(uid)) return usersCache.get(uid);
  const snap = await getDoc(doc(db, "users", uid));
  if (!snap.exists()) return null;
  const user = { id: snap.id, ...snap.data() };
  usersCache.set(uid, user);
  return user;
}

function deriveWebUsernameBase(user) {
  const seed = (user.displayName || user.email?.split("@")[0] || "being")
    .toLowerCase()
    .replace(/[^a-z0-9._]/g, "")
    .replace(/\.{2,}/g, ".")
    .replace(/^[._]+|[._]+$/g, "");
  let clean = seed.length >= 3 ? seed.slice(0, 22) : `being_${user.uid.slice(0, 6).toLowerCase()}`;
  clean = clean.replace(/^[._]+|[._]+$/g, "");
  if (clean.length < 3 || RESERVED_USERNAMES.has(clean)) {
    clean = `being_${user.uid.slice(0, 6).toLowerCase()}`;
  }
  return clean;
}

/**
 * Silent profile provisioning for brand-new Google users signing in from Chrome first.
 * Matches Android's Firestore schema and zero-trust firestore.rules exactly.
 */
async function ensureWebUserProfile(user) {
  const existingSnap = await getDoc(doc(db, "users", user.uid));
  if (existingSnap.exists()) {
    const profile = { id: existingSnap.id, ...existingSnap.data() };
    usersCache.set(user.uid, profile);
    return profile;
  }

  const base = deriveWebUsernameBase(user);
  const displayName = (user.displayName || user.email?.split("@")[0] || "Bable Being").trim().slice(0, 50) || "Bable Being";
  const avatarPhotoUri = user.photoURL && user.photoURL.length <= 500 ? user.photoURL : null;

  for (let attempt = 0; attempt < 6; attempt++) {
    const suffix = attempt === 0 ? "" : String(100 + Math.floor(Math.random() * 899));
    const candidate = `${base.slice(0, 26)}${suffix}`.replace(/^[._]+|[._]+$/g, "");
    const unameRef = doc(db, "usernames", candidate);
    const unameSnap = await getDoc(unameRef);
    if (unameSnap.exists()) continue;

    try {
      const batch = writeBatch(db);
      const now = serverTimestamp();
      batch.set(unameRef, {
        ownerId: user.uid,
        username: candidate,
        createdAt: now,
      });
      batch.set(doc(db, "users", user.uid), {
        uid: user.uid,
        displayName,
        username: candidate,
        bio: "",
        pronouns: "",
        website: "",
        discoverable: true,
        privateAccount: false,
        showPronounsPublicly: true,
        showWebsitePublicly: true,
        allowProfileVideoAutoplay: true,
        showTaggedPostsPublicly: true,
        beingBodyColorHex: 0xff9c86fa,
        beingAuraColorHex: 0xffd9cfff,
        beingCheekColorHex: 0xffffa8be,
        beingAccessory: "HALO",
        beingExpression: "HAPPY",
        beingMoodLabel: "In sync",
        avatarPhotoUri,
        avatarVideoUri: null,
        avatarVideoCoverUri: null,
        avatarVideoDurationMs: 0,
        avatarVideoTrimStartMs: 0,
        avatarVideoTrimEndMs: 0,
        preferVideoAvatar: false,
        atmosphere: "LAVENDER",
        backgroundStyle: "SOFT_VEIL",
        accentColorHex: null,
        gridColumns: "CLASSIC_THREE",
        showMoodChip: true,
        showHighlightsRow: true,
        relationshipStatus: "SINGLE",
        relationshipCustomStatus: "",
        relationshipPublic: true,
        relationshipLinkedUserId: null,
        relationshipLinkedUsername: null,
        relationshipLinkedDisplayName: null,
        relationshipMutuallyConfirmed: false,
        highlights: [],
        interests: [],
        followersCount: 0,
        followingCount: 0,
        postsCount: 0,
        online: true,
        verifiedBeing: false,
        createdAt: now,
        updatedAt: now,
      });
      batch.set(doc(db, "users", user.uid, "private", "account"), {
        uid: user.uid,
        email: (user.email || "").slice(0, 160),
        hiddenPostIds: [],
        blockedUserIds: [],
        updatedAt: now,
      });
      await batch.commit();
      usersCache.delete(user.uid);
      return await fetchUserById(user.uid);
    } catch {
      // Retry with a different handle suffix on race collision
    }
  }
  return null;
}

async function renderAuthHeader() {
  if (!currentUser) {
    authActionsEl.innerHTML = `<button id="googleSignInBtn" class="pill-btn primary">Continue with Google</button>`;
    document.getElementById("googleSignInBtn")?.addEventListener("click", handleGoogleSignIn);
    return;
  }
  const profile = await fetchUserById(currentUser.uid);
  const handle = profile?.username ? `@${profile.username}` : currentUser.email || "Signed in";
  authActionsEl.innerHTML = `
    <a class="pill-btn" href="${profile?.username ? `#/@${encodeURIComponent(profile.username)}` : "#/"}">${escapeHtml(handle)}</a>
    <button id="signOutBtn" class="pill-btn">Sign Out</button>
  `;
  document.getElementById("signOutBtn")?.addEventListener("click", () => signOut(auth));
}

async function handleGoogleSignIn() {
  if (!auth) return;
  setConnecting(true, "Connecting with Google…");
  try {
    const provider = new GoogleAuthProvider();
    await signInWithPopup(auth, provider);
  } catch (err) {
    alert(err?.message || "Google Sign-In failed in browser.");
  } finally {
    setConnecting(false);
  }
}

function renderMediaHtml(post) {
  const first = Array.isArray(post.mediaItems) ? post.mediaItems[0] : null;
  if (!first) {
    if (post.type === "TEXT") {
      return `<div class="post-ambient">${escapeHtml(post.textCardTitle || post.caption || "Bable Moment")}</div>`;
    }
    return "";
  }

  if (post.type === "VIDEO") {
    const src = first.uri || "";
    const poster = first.posterUri || "";
    if (src.startsWith("https://") || src.startsWith("http://")) {
      return `<video class="post-media" controls playsinline ${poster ? `poster="${escapeHtml(poster)}"` : ""} src="${escapeHtml(src)}"></video>`;
    }
    if (poster) {
      return `<img class="post-media" src="${escapeHtml(poster)}" alt="Video preview" />`;
    }
    return `<div class="post-ambient">Video moment (recorded on mobile)</div>`;
  }

  if (first.kind === "URI" && first.uri && (first.uri.startsWith("data:image/") || first.uri.startsWith("http"))) {
    return `<img class="post-media" src="${escapeHtml(first.uri)}" alt="${escapeHtml(post.caption || "Bable moment")}" loading="lazy" />`;
  }

  return `<div class="post-ambient">${escapeHtml(first.accentText || post.textCardTitle || post.caption || "Bable Moment")}</div>`;
}

function renderPostCardHtml(post, author) {
  const username = author?.username || "being";
  const displayName = author?.displayName || "Bable Being";
  const initial = displayName.slice(0, 1).toUpperCase();
  const liked = likedPostIds.has(post.id);
  const likesCount = Number(post.likesCount || 0);
  const postUrl = shareablePostUrl(post.id);

  return `
    <article class="post-card" data-post-id="${escapeHtml(post.id)}">
      <div class="post-header">
        <a class="author-link" href="#/@${encodeURIComponent(username)}">
          <span class="avatar-dot" style="background:#9c86fa;">${escapeHtml(initial)}</span>
          <div>
            <strong>${escapeHtml(displayName)}</strong>
            <div class="muted">@${escapeHtml(username)}</div>
          </div>
        </a>
        <a class="pill-btn" href="#/p/${encodeURIComponent(post.id)}">Open</a>
      </div>
      ${renderMediaHtml(post)}
      <div class="action-row">
        <div class="action-left">
          <button class="icon-btn ${liked ? "liked" : ""}" data-like-post="${escapeHtml(post.id)}" title="Like">
            ${liked ? "♥" : "♡"}
          </button>
          <span class="like-count-slot ${liked ? "liked" : ""}">${likesCount > 0 ? escapeHtml(formatCompact(likesCount)) : ""}</span>
          <a class="icon-btn" href="#/p/${encodeURIComponent(post.id)}" title="Comments" style="text-decoration:none;">💬</a>
          <button class="icon-btn" data-copy-link="${escapeHtml(postUrl)}" title="Copy post link">↗</button>
        </div>
        <a class="muted" href="bable://p/${encodeURIComponent(post.id)}" style="text-decoration:none;">Open in App</a>
      </div>
      ${post.caption ? `<div class="caption-line"><strong>${escapeHtml(username)}</strong>${escapeHtml(post.caption)}</div>` : ""}
    </article>
  `;
}

async function toggleLikeWeb(postId) {
  if (!currentUser) {
    await handleGoogleSignIn();
    return;
  }
  const isLiked = likedPostIds.has(postId);
  const delta = isLiked ? -1 : 1;
  const batch = writeBatch(db);
  const postRef = doc(db, "posts", postId);
  const postLikeRef = doc(db, "posts", postId, "likes", currentUser.uid);
  const userLikedRef = doc(db, "users", currentUser.uid, "likedPosts", postId);
  if (isLiked) {
    batch.delete(postLikeRef);
    batch.delete(userLikedRef);
    likedPostIds.delete(postId);
  } else {
    batch.set(postLikeRef, { uid: currentUser.uid, createdAt: serverTimestamp() });
    batch.set(userLikedRef, { postId, createdAt: serverTimestamp() });
    likedPostIds.add(postId);
  }
  batch.update(postRef, { likesCount: increment(delta), updatedAt: serverTimestamp() });
  await batch.commit();
  await renderCurrentRoute();
}

function wirePostActions() {
  mainEl.querySelectorAll("[data-copy-link]").forEach((btn) => {
    btn.addEventListener("click", () => copyLink(btn.getAttribute("data-copy-link")));
  });
  mainEl.querySelectorAll("[data-like-post]").forEach((btn) => {
    btn.addEventListener("click", () => toggleLikeWeb(btn.getAttribute("data-like-post")));
  });
}

async function renderFeedView() {
  if (!currentUser) {
    mainEl.innerHTML = `
      <section class="profile-card" style="text-align:center;">
        <h2>Welcome to Bable Web</h2>
        <p class="muted">
          Sign in with Google in Chrome to view your synced feed, shareable profiles, and live moments —
          using the exact same database as your Bable Android app.
        </p>
        <button id="heroSignInBtn" class="pill-btn primary">Continue with Google</button>
      </section>
    `;
    document.getElementById("heroSignInBtn")?.addEventListener("click", handleGoogleSignIn);
    return;
  }

  setConnecting(true, "Syncing live feed…");
  if (unsubscribeFeed) {
    unsubscribeFeed();
    unsubscribeFeed = null;
  }

  // No composite index needed: filter visibility == EVERYONE and sort client-side by createdAt desc
  const q = query(
    collection(db, "posts"),
    where("visibility", "==", "EVERYONE"),
    limit(40),
  );

  unsubscribeFeed = onSnapshot(q, async (snap) => {
    const posts = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => createdAtMillis(b) - createdAtMillis(a));
    const authors = await Promise.all(posts.map((p) => fetchUserById(p.authorId)));

    const composerHtml = `
      <section class="composer-card">
        <textarea id="webCaptionInput" placeholder="Share a quick synced thought from Chrome…"></textarea>
        <div class="row-between">
          <span class="muted">Syncs instantly to your Android app</span>
          <button id="webPublishBtn" class="pill-btn primary">Post Moment</button>
        </div>
      </section>
    `;
    const cardsHtml = posts.length
      ? posts.map((post, i) => renderPostCardHtml(post, authors[i])).join("")
      : `<section class="profile-card"><p class="muted">No moments yet. Share the first one above!</p></section>`;

    mainEl.innerHTML = composerHtml + cardsHtml;
    setConnecting(false);
    wirePostActions();

    document.getElementById("webPublishBtn")?.addEventListener("click", async () => {
      const input = document.getElementById("webCaptionInput");
      const caption = (input?.value || "").trim();
      if (!caption) return;
      setConnecting(true, "Saving moment online…");
      try {
        const batch = writeBatch(db);
        const postRef = doc(collection(db, "posts"));
        const now = serverTimestamp();
        batch.set(postRef, {
          authorId: currentUser.uid,
          type: "TEXT",
          mediaItems: [
            {
              kind: "AMBIENT",
              startColorHex: 0xffede8ff,
              endColorHex: 0xfff9eff6,
              accentText: caption.slice(0, 120),
            },
          ],
          caption,
          textCardTitle: null,
          videoDurationLabel: null,
          locationOrVibe: null,
          likesCount: 0,
          commentsCount: 0,
          visibility: "EVERYONE",
          category: "CULTURE",
          filterTag: "Natural",
          taggedUserIds: [],
          createdAt: now,
          updatedAt: now,
        });
        batch.update(doc(db, "users", currentUser.uid), {
          postsCount: increment(1),
          updatedAt: now,
        });
        await batch.commit();
        input.value = "";
      } catch (err) {
        alert(err?.message || "Could not publish moment.");
      } finally {
        setConnecting(false);
      }
    });
  });
}

async function renderProfileView(username) {
  if (!currentUser) {
    mainEl.innerHTML = `
      <section class="profile-card" style="text-align:center;">
        <h2>@${escapeHtml(username)} on Bable</h2>
        <p class="muted">Sign in with Google to view @${escapeHtml(username)}'s profile and moments.</p>
        <div class="row-between" style="justify-content:center;">
          <button id="heroSignInBtn" class="pill-btn primary">Sign in with Google</button>
          <a class="pill-btn" href="bable://u/${encodeURIComponent(username)}">Open in Android App</a>
        </div>
      </section>
    `;
    document.getElementById("heroSignInBtn")?.addEventListener("click", handleGoogleSignIn);
    return;
  }

  if (unsubscribeFeed) {
    unsubscribeFeed();
    unsubscribeFeed = null;
  }

  setConnecting(true, `Loading @${username}…`);
  const unameSnap = await getDoc(doc(db, "usernames", username));
  if (!unameSnap.exists()) {
    setConnecting(false);
    mainEl.innerHTML = `<section class="profile-card"><h2>Profile not found</h2><p class="muted">@${escapeHtml(username)} does not exist yet.</p></section>`;
    return;
  }

  const targetUid = unameSnap.data().ownerId || unameSnap.data().uid;
  const user = await fetchUserById(targetUid);
  if (!user) {
    setConnecting(false);
    mainEl.innerHTML = `<section class="profile-card"><h2>Profile unavailable</h2><p class="muted">Could not load @${escapeHtml(username)} right now.</p></section>`;
    return;
  }

  // Own profile can list all own posts; other profiles list visibility == EVERYONE and filter client-side
  // (satisfies firestore.rules without requiring a composite index)
  const postsQuery = targetUid === currentUser.uid
    ? query(collection(db, "posts"), where("authorId", "==", targetUid), limit(40))
    : query(collection(db, "posts"), where("visibility", "==", "EVERYONE"), limit(80));

  const postsSnap = await getDocs(postsQuery);
  const posts = postsSnap.docs
    .map((d) => ({ id: d.id, ...d.data() }))
    .filter((p) => p.authorId === targetUid)
    .sort((a, b) => createdAtMillis(b) - createdAtMillis(a));
  const profileUrl = shareableProfileUrl(user.username);

  setConnecting(false);
  mainEl.innerHTML = `
    <div style="margin-top:14px;"><a class="pill-btn" href="#/" style="text-decoration:none;">← Back to Feed</a></div>
    <section class="profile-card">
      <div class="profile-top">
        <div>
          <h2 style="margin:0;">${escapeHtml(user.displayName)}</h2>
          <div class="muted">@${escapeHtml(user.username)}</div>
        </div>
        <div style="display:flex;gap:8px;">
          <button class="pill-btn" id="copyProfileLinkBtn">Copy Profile Link</button>
          <a class="pill-btn primary" href="bable://u/${encodeURIComponent(user.username)}" style="text-decoration:none;">Open in App</a>
        </div>
      </div>
      ${user.bio ? `<p>${escapeHtml(user.bio)}</p>` : ""}
      <div class="profile-stats">
        <span><strong>${Number(user.postsCount || posts.length)}</strong> Posts</span>
        <span><strong>${Number(user.followersCount || 0)}</strong> Followers</span>
        <span><strong>${Number(user.followingCount || 0)}</strong> Following</span>
      </div>
    </section>
    ${posts.map((p) => renderPostCardHtml(p, user)).join("")}
  `;

  document.getElementById("copyProfileLinkBtn")?.addEventListener("click", () => copyLink(profileUrl));
  wirePostActions();
}

async function renderPostDetailView(postId) {
  if (!currentUser) {
    mainEl.innerHTML = `
      <section class="profile-card" style="text-align:center;">
        <h2>Bable Moment</h2>
        <p class="muted">Sign in with Google in Chrome or open directly in the Bable Android app.</p>
        <div class="row-between" style="justify-content:center;">
          <button id="heroSignInBtn" class="pill-btn primary">Sign in with Google</button>
          <a class="pill-btn" href="bable://p/${encodeURIComponent(postId)}">Open in Android App</a>
        </div>
      </section>
    `;
    document.getElementById("heroSignInBtn")?.addEventListener("click", handleGoogleSignIn);
    return;
  }

  if (unsubscribeFeed) {
    unsubscribeFeed();
    unsubscribeFeed = null;
  }

  setConnecting(true, "Loading moment…");
  const snap = await getDoc(doc(db, "posts", postId));
  if (!snap.exists()) {
    setConnecting(false);
    mainEl.innerHTML = `<section class="profile-card"><h2>Moment not found</h2><p class="muted">This link may be private or deleted.</p></section>`;
    return;
  }
  const post = { id: snap.id, ...snap.data() };
  const author = await fetchUserById(post.authorId);
  setConnecting(false);
  mainEl.innerHTML = `
    <div style="margin-top:14px;"><a class="pill-btn" href="#/" style="text-decoration:none;">← Back to Feed</a></div>
    ${renderPostCardHtml(post, author)}
  `;
  wirePostActions();
}

async function renderCurrentRoute() {
  if (!db) return;
  const route = parseRoute();
  if (route.kind === "profile") {
    await renderProfileView(route.username);
  } else if (route.kind === "post") {
    await renderPostDetailView(route.postId);
  } else {
    await renderFeedView();
  }
}

async function bootstrap() {
  setConnecting(true, "Connecting to Bable…");
  let firebaseConfig = null;
  try {
    const mod = await import("/firebase-config.js");
    firebaseConfig = mod.firebaseConfig;
  } catch {
    setConnecting(false);
    configWarning.classList.remove("hidden");
    return;
  }

  const app = initializeApp(firebaseConfig);
  auth = getAuth(app);
  // Shared named Firestore database — exact same backend as Bable Android!
  db = getFirestore(app, SHARED_DATABASE_ID);

  window.addEventListener("hashchange", renderCurrentRoute);
  window.addEventListener("popstate", renderCurrentRoute);

  onAuthStateChanged(auth, async (user) => {
    currentUser = user;
    likedPostIds.clear();
    if (user) {
      setConnecting(true, "Syncing your Bable profile…");
      await ensureWebUserProfile(user);
      const likedSnap = await getDocs(collection(db, "users", user.uid, "likedPosts"));
      likedSnap.forEach((d) => likedPostIds.add(d.id));
    }
    await renderAuthHeader();
    await renderCurrentRoute();
    setConnecting(false);
  });
}

bootstrap();
