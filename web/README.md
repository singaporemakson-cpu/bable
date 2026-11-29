# Bable Web Companion (Shared Backend with Bable Android)

This web app connects to the **exact same Firebase Authentication and named Cloud Firestore database** as the Bable Android app:

- **Firebase Project:** `gen-lang-client-0028817926`
- **Firestore Database ID:** `ai-studio-android-bable-a0ca50f2-0b7b-4d4b-90aa-de42f90d8317`
- **Shareable Links:**
  - Profile: `https://bable.app/@username` (or `#/@username`)
  - Post: `https://bable.app/p/{postId}` (or `#/p/{postId}`)

## Setup (3 Steps)

1. In **Firebase Console** (`gen-lang-client-0028817926`) → **Project Settings** → **Your apps** → click **Add app (`</> Web`)** and register `Bable Web`.
2. Copy `web/firebase-config.example.js` to `web/firebase-config.js` and paste your `apiKey` and `appId`.
3. In **Firebase Console → Authentication → Settings → Authorized domains**, make sure your hosting domain (e.g., `bable.app` or `gen-lang-client-0028817926.web.app`) is listed so Chrome Google Sign-In works seamlessly.

## Hosting SPA Rewrites

When deploying `web/` to Firebase Hosting, Vercel, or Netlify, rewrite `/@*` and `/p/*` to `/index.html` so direct clicks on `https://bable.app/@username` and `https://bable.app/p/{postId}` load cleanly in Chrome AND hand off to the Android app when installed.
