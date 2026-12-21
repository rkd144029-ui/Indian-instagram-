# Indian Instagram — Architecture & Cross-Platform Firebase Guide

**Tagline:** Connect. Create. Share. Worldwide.

This project is a native Android application built with **Kotlin, Jetpack Compose, Material Design 3, Firebase Auth (Google Sign-In via Jetpack Credential Manager), and Cloud Firestore Enterprise**. Its database schema and security rules are designed to be directly shared with a future React/TypeScript web & PWA client using the exact same Firebase project.

## Shared Firestore Collections (`firebase-blueprint.json`)
- `/users/{userId}` — Private PII, notification toggles, privacy & language settings (owner/admin only).
- `/profiles/{userId}` — Public creator profiles with zero PII (followers/following counts, verified & suspended flags).
- `/usernames/{username}` — Atomic unique lowercase username reservations.
- `/admins/{adminId}` — Server-managed admin role documents.
- `/posts/{postId}` — Home feed posts (image/text, hashtags, visibility, counters).
- `/reels/{reelId}` — Short vertical video reels (MP4 HTTPS URL, thumbnail, counters).
- `/stories/{storyId}` — 24-hour expiring stories (`expiresAtMs`, audience controls, reactions).
- `/comments/{commentId}` — Comments and nested replies for posts/reels.
- `/likes/{likeId}` — Deterministic likes & story reactions (`{uid}_{targetType}_{targetId}`).
- `/follows/{followId}` — Directed follow relationships (`{followerId}_{followingId}`).
- `/savedPosts/{saveId}` — Per-user bookmarked posts (`{uid}_{postId}`).
- `/conversations/{conversationId}` & `/conversations/{conversationId}/messages/{messageId}` — 1:1 private chat threads with denormalized `participantIds` and read receipts.
- `/notifications/{notificationId}` — Per-user activity notifications.
- `/blocks/{blockId}` — User blocks (`{blockerId}_{blockedId}`).
- `/reports/{reportId}` — Safety moderation queue.
- `/hashtags/{tag}` — Discovery hashtag counter index.
- `/adminLogs/{logId}` — Immutable moderation audit log.

## Manual Console Setup (Optional Future Services)
The AI Studio environment automatically provisions **Cloud Firestore Enterprise** and **Google Sign-In**. To enable additional services requested for future expansion, configure them in the Firebase Console:
1. **Firebase Storage**: Enable Storage rules validating MIME type and file size for direct raw gallery image/video uploads.
2. **Firebase Cloud Messaging (FCM)**: Configure push notification topics and Cloud Functions triggers on `/notifications/{id}`.
3. **Email/Password Auth**: Enable the Email/Password provider in Firebase Authentication if desired alongside Google Sign-In.
4. **Web/PWA Client**: Add a Web App in the same Firebase project and connect it to the named Firestore database ID in `app/src/main/res/values/firebase_applet_config.xml`.

## Local Security Rules Testing
```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
