package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AccountStore
import com.example.data.auth.AuthErrorCode
import com.example.data.auth.AuthOpResult
import com.example.data.firestore.conversationIdFor
import com.example.data.firestore.isValidUsername
import com.example.data.firestore.sanitizeHashtags
import com.example.data.firestore.sanitizeHttpsUrl
import com.example.data.local.HighlightsStore
import com.example.data.repository.MonetizationRepository
import com.example.ui.screens.formatIndianNumber
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionReadinessTest {

    @Test
    fun appBranding_nameAndPermissionsAreCompliant() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Indian Instagram", context.getString(R.string.app_name))

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue("INTERNET permission required", "android.permission.INTERNET" in perms)
        assertTrue("ACCESS_NETWORK_STATE permission required", "android.permission.ACCESS_NETWORK_STATE" in perms)
        // Ensure zero broad storage permissions (Play Policy compliant Photo Picker usage)
        assertFalse("READ_EXTERNAL_STORAGE must not be requested", "android.permission.READ_EXTERNAL_STORAGE" in perms)
        assertFalse("READ_MEDIA_IMAGES must not be requested", "android.permission.READ_MEDIA_IMAGES" in perms)
        assertFalse("READ_MEDIA_VIDEO must not be requested", "android.permission.READ_MEDIA_VIDEO" in perms)
    }

    @Test
    fun accountStore_signupDuplicateLoginBioAndLogoutFlow() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AccountStore(context)
        val uniqueUser = "tester_${System.currentTimeMillis() % 100000}"

        val created = store.createAccount("Test Creator", uniqueUser, "secret123", "secret123")
        assertTrue("Expected signup success, got $created", created is AuthOpResult.Success)

        val duplicate = store.createAccount("Other Name", uniqueUser, "secret123", "secret123")
        assertTrue("Duplicate username must fail", duplicate is AuthOpResult.Error && duplicate.code == AuthErrorCode.USERNAME_TAKEN)

        store.updateLocalProfile("Test Creator Updated", "Hello India!", "content://test/avatar.png")
        store.logout()
        assertNull("Session should clear on logout", store.activeSession.first())

        val wrongPw = store.login(uniqueUser, "wrongpass")
        assertTrue("Wrong password must fail", wrongPw is AuthOpResult.Error && wrongPw.code == AuthErrorCode.WRONG_PASSWORD)

        val loggedIn = store.login(uniqueUser, "secret123")
        assertTrue("Login should succeed", loggedIn is AuthOpResult.Success)
        val session = (loggedIn as AuthOpResult.Success).session
        assertEquals("Test Creator Updated", session.fullName)
        assertEquals("Hello India!", session.bio)
        assertEquals("content://test/avatar.png", session.avatarUri)
    }

    @Test
    fun highlightsStore_persistsCreatesUpdatesAndDeletesCleanly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val owner = "test_hl_${System.currentTimeMillis()}"
        val store = HighlightsStore(context)

        val tempMedia = File(context.cacheDir, "sample_hl_media.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val tempCover = File(context.cacheDir, "sample_hl_cover.jpg").apply { writeBytes(byteArrayOf(5, 6, 7, 8)) }

        val createRes = store.create(
            ownerKey = owner,
            title = "Travel",
            mediaUri = Uri.fromFile(tempMedia),
            isVideo = false,
            coverUri = null
        )
        assertTrue("Create highlight failed: $createRes", createRes.isSuccess)
        val createdItem = createRes.getOrThrow().first()
        assertEquals("Travel", createdItem.title)
        assertNotNull("Copied media file must exist", createdItem.mediaFile)

        // Fresh store instance simulates reopening the app
        val reloaded = HighlightsStore(context).load(owner)
        assertEquals(1, reloaded.size)
        assertEquals("Travel", reloaded.first().title)

        val updateRes = store.update(owner, createdItem.id, "Jaipur", Uri.fromFile(tempCover))
        assertTrue("Update highlight failed", updateRes.isSuccess)
        assertEquals("Jaipur", updateRes.getOrThrow().first().title)
        assertTrue("Cover path should be saved", updateRes.getOrThrow().first().coverPath.isNotBlank())

        val afterDelete = store.delete(owner, createdItem.id)
        assertTrue("Highlight should be deleted", afterDelete.isEmpty())
        assertTrue("Reload after delete must be empty", HighlightsStore(context).load(owner).isEmpty())

        tempMedia.delete()
        tempCover.delete()
    }

    @Test
    fun securityHelpersAndMonetizationTargets_areExact() {
        assertEquals(1_000L, MonetizationRepository.REQUIRED_FOLLOWERS_90D)
        assertEquals(500_000L, MonetizationRepository.REQUIRED_VALID_VIEWS_90D)
        assertEquals("1,000", formatIndianNumber(1_000L))
        assertEquals("5,00,000", formatIndianNumber(500_000L))

        assertEquals("https://example.com/a.jpg", sanitizeHttpsUrl(" https://example.com/a.jpg "))
        assertEquals("", sanitizeHttpsUrl("http://insecure.com/a.jpg"))
        assertEquals("", sanitizeHttpsUrl("javascript:alert(1)"))

        assertTrue(isValidUsername("indian_creator_1"))
        assertFalse(isValidUsername("ab"))
        assertFalse(isValidUsername("Invalid User!"))

        assertEquals(conversationIdFor("alice", "bob"), conversationIdFor("bob", "alice"))
        assertEquals(listOf("india", "reels"), sanitizeHashtags("#India #REELS india"))
    }

    @Test
    fun googleSignIn_webClientIdResolvesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clientId = com.example.data.auth.resolveDefaultWebClientId(context)
        assertNotNull("Web Client ID must resolve", clientId)
        assertTrue(
            "Expected valid Google OAuth Web Client ID, got $clientId",
            clientId!!.endsWith(".apps.googleusercontent.com")
        )
    }

    @Test
    fun reelDraftStore_persistsDraftsAndPublishedReelsAcrossRestarts() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val owner = "reel_owner_${System.currentTimeMillis()}"
        val store = com.example.data.local.ReelDraftStore(context)

        val tempVideo = File(context.cacheDir, "sample_reel.mp4").apply { writeBytes(byteArrayOf(0, 1, 2, 3, 4)) }
        val tempCover = File(context.cacheDir, "sample_cover.jpg").apply { writeBytes(byteArrayOf(5, 6, 7, 8)) }

        // Save Draft
        val draftRes = store.saveEntry(
            entry = com.example.data.local.SavedReelEntry(
                id = "",
                ownerKey = owner,
                isDraft = true,
                videoPath = "",
                caption = "My Draft Reel",
                audioTitle = "Desi Lo-Fi Vibes",
                hideLikeCount = true
            ),
            videoUri = Uri.fromFile(tempVideo),
            coverUri = Uri.fromFile(tempCover),
            voiceoverUri = null
        )
        assertTrue("Draft save failed: $draftRes", draftRes.isSuccess)
        val draft = draftRes.getOrThrow()

        // Publish Reel locally (survives simulated app restart)
        val pubRes = store.saveEntry(
            entry = draft.copy(id = "", isDraft = false, caption = "Published Reel", viewsCount = 0L),
            videoUri = Uri.fromFile(tempVideo),
            coverUri = Uri.fromFile(tempCover),
            voiceoverUri = null
        )
        assertTrue("Local reel save failed: $pubRes", pubRes.isSuccess)
        val published = pubRes.getOrThrow()

        // Fresh store simulates closing & reopening the app
        val reloadedStore = com.example.data.local.ReelDraftStore(context)
        val drafts = reloadedStore.loadAll(owner, isDraft = true)
        val reels = reloadedStore.loadAll(owner, isDraft = false)
        assertEquals(1, drafts.size)
        assertEquals("My Draft Reel", drafts.first().caption)
        assertEquals(1, reels.size)
        assertEquals("Published Reel", reels.first().caption)
        assertNotNull("Copied video must exist permanently", reels.first().videoFile)
        assertNotNull("Copied cover must exist permanently", reels.first().coverFile)

        // Delete removes item permanently
        reloadedStore.deleteEntry(owner, isDraft = false, id = published.id)
        assertTrue(com.example.data.local.ReelDraftStore(context).loadAll(owner, isDraft = false).isEmpty())

        tempVideo.delete()
        tempCover.delete()
    }

    @Test
    fun globalAccountSearch_tokensAndRankingMatchExactAndPartialCaseInsensitive() {
        assertEquals("701abhaychauhan", com.example.data.firestore.normalizeSearchQuery("  @701AbhayChauhan "))
        assertEquals("abhay", com.example.data.firestore.normalizeSearchQuery("ABHAY"))

        val tokens = com.example.data.firestore.buildSearchTokens("701abhaychauhan", "Abhay Chauhan")
        assertTrue("Token list must include partial 'abhay' for 701abhaychauhan", "abhay" in tokens)
        assertTrue("Token list must include 'chauhan'", "chauhan" in tokens)
        assertTrue("Token list must include exact username", "701abhaychauhan" in tokens)
        assertTrue("Token list must remain bounded <= 40", tokens.size <= 40)

        // Ranking: exact username ALWAYS beats prefix, display name, and substring matches
        val exactRank = com.example.data.firestore.rankAccountMatch("701abhaychauhan", "Abhay", "701ABHAYCHAUHAN")
        val prefixRank = com.example.data.firestore.rankAccountMatch("701abhaychauhan_real", "Abhay", "701abhaychauhan")
        val displayRank = com.example.data.firestore.rankAccountMatch("creator_x", "Abhay Chauhan", "abhay")
        val partialRank = com.example.data.firestore.rankAccountMatch("701abhaychauhan", "Creator", "abhay")

        assertEquals(0, exactRank)
        assertTrue("Exact rank must beat prefix rank", exactRank < prefixRank)
        assertTrue("Display name prefix beats username middle substring", displayRank <= partialRank)
        assertTrue("Partial match for 'abhay' must be valid match", partialRank < 99)
    }

    @Test
    fun searchHistoryStore_persistsQueriesAccountsRemoveAndClearAll() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val owner = "search_owner_${System.currentTimeMillis()}"
        val store = com.example.data.local.SearchHistoryStore(context)

        store.addRecentQuery(owner, "abhay")
        store.addRecentQuery(owner, "701abhaychauhan")

        val peer = com.example.data.model.UserProfile(
            userId = "peer_abhay",
            username = "701abhaychauhan",
            displayName = "Abhay Chauhan",
            followersCount = 1250L,
            followingCount = 180L,
            verified = true,
            privateAccount = false
        )
        store.addRecentAccount(owner, peer)

        // Simulate app restart via fresh store instance
        val reloaded = com.example.data.local.SearchHistoryStore(context)
        assertEquals(listOf("701abhaychauhan", "abhay"), reloaded.loadRecentQueries(owner))
        val accounts = reloaded.loadRecentAccounts(owner)
        assertEquals(1, accounts.size)
        assertEquals("701abhaychauhan", accounts.first().username)
        assertEquals(1250L, accounts.first().followersCount)
        assertEquals(180L, accounts.first().followingCount)
        assertTrue(accounts.first().verified)

        reloaded.removeRecentQuery(owner, "abhay")
        assertEquals(listOf("701abhaychauhan"), reloaded.loadRecentQueries(owner))

        reloaded.removeRecentAccount(owner, "peer_abhay")
        assertTrue(reloaded.loadRecentAccounts(owner).isEmpty())

        reloaded.addRecentQuery(owner, "jaipur")
        reloaded.addRecentAccount(owner, peer)
        reloaded.clearAll(owner)
        assertTrue(reloaded.loadRecentQueries(owner).isEmpty())
        assertTrue(reloaded.loadRecentAccounts(owner).isEmpty())
    }

    @Test
    fun seenStoriesStore_persistsSeenIdsAndCapsAtLimit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val owner = "seen_owner_${System.currentTimeMillis()}"
        val store = com.example.data.local.SeenStoriesStore(context)

        assertTrue(store.loadSeenIds(owner).isEmpty())
        store.markSeen(owner, "story_1")
        store.markSeen(owner, "story_2")
        store.markSeen(owner, "story_1") // idempotent dedupe

        // Fresh instance simulates app restart
        val reloaded = com.example.data.local.SeenStoriesStore(context).loadSeenIds(owner)
        assertEquals(setOf("story_1", "story_2"), reloaded)

        // Cap check: adding 520 unique stories keeps total <= 500
        for (i in 1..520) {
            store.markSeen(owner, "bulk_$i")
        }
        val afterCap = com.example.data.local.SeenStoriesStore(context).loadSeenIds(owner)
        assertEquals(500, afterCap.size)
        assertTrue("Latest seen ID must be retained", "bulk_520" in afterCap)
    }

    @Test
    fun storyDrawStrokes_roundTripsAndStaysUnderFirestoreLimit() {
        val stroke = com.example.ui.components.StoryDrawStroke(
            colorHex = "#FDE047",
            points = listOf(0.1f to 0.2f, 0.5f to 0.6f, 1.5f to -0.2f)
        )
        val encoded = com.example.ui.components.serializeDrawStrokes(listOf(stroke))
        assertTrue(encoded.isNotBlank())
        val decoded = com.example.ui.components.deserializeDrawStrokes(encoded)
        assertEquals(1, decoded.size)
        assertEquals("#FDE047", decoded.first().colorHex)
        assertEquals(3, decoded.first().points.size)
        // Out-of-bounds coords clamped into [0, 1]
        assertEquals(1.0f, decoded.first().points.last().first, 0.001f)
        assertEquals(0.0f, decoded.first().points.last().second, 0.001f)

        // Heavy multi-stroke payload stays strictly <= 7200 chars (Firestore limit 8000)
        val heavy = (1..200).map { idx ->
            com.example.ui.components.StoryDrawStroke(
                colorHex = "#FFFFFF",
                points = (0..40).map { p -> (p / 40f) to ((idx % 10) / 10f) }
            )
        }
        val heavyEncoded = com.example.ui.components.serializeDrawStrokes(heavy)
        assertTrue("Encoded strokes must stay <= 7200 chars, was ${heavyEncoded.length}", heavyEncoded.length <= 7200)
    }

    @Test
    fun computeCenterCropRect_handlesOriginalSquarePortraitAndLandscape() {
        // Original keeps full frame
        assertEquals(
            listOf(0, 0, 1200, 800),
            com.example.ui.components.computeCenterCropRect(1200, 800, null).toList()
        )
        // 1:1 on landscape 1200x800 crops horizontally centered to 800x800 at x=200
        assertEquals(
            listOf(200, 0, 800, 800),
            com.example.ui.components.computeCenterCropRect(1200, 800, 1f).toList()
        )
        // 4:5 on landscape 1000x1000 crops to 800x1000 at x=100
        assertEquals(
            listOf(100, 0, 800, 1000),
            com.example.ui.components.computeCenterCropRect(1000, 1000, 4f / 5f).toList()
        )
        // 16:9 on tall 900x1600 crops vertically centered
        val land = com.example.ui.components.computeCenterCropRect(900, 1600, 16f / 9f)
        assertEquals(0, land[0])
        assertEquals(900, land[2])
        assertEquals(506, land[3])
        assertEquals((1600 - 506) / 2, land[1])
    }

    @Test
    fun mergeProfileGrid_combinesPostsAndReelsNewestFirst() {
        val olderPost = com.example.data.model.Post(
            id = "p1",
            caption = "Older photo",
            createdAt = com.google.firebase.Timestamp(1_000L, 0)
        )
        val newestReel = com.example.data.model.Reel(
            id = "r2",
            caption = "Newest reel",
            createdAt = com.google.firebase.Timestamp(3_000L, 0)
        )
        val middlePost = com.example.data.model.Post(
            id = "p2",
            caption = "Middle video",
            mediaType = "video",
            createdAt = com.google.firebase.Timestamp(2_000L, 0)
        )
        val merged = com.example.ui.screens.mergeProfileGrid(
            posts = listOf(olderPost, middlePost),
            reels = listOf(newestReel)
        )
        assertEquals(3, merged.size)
        assertTrue(merged[0] is com.example.ui.screens.ProfileGridEntry.ReelEntry)
        assertEquals("r2", (merged[0] as com.example.ui.screens.ProfileGridEntry.ReelEntry).reel.id)
        assertTrue(merged[1] is com.example.ui.screens.ProfileGridEntry.PostEntry)
        assertEquals("p2", (merged[1] as com.example.ui.screens.ProfileGridEntry.PostEntry).post.id)
        assertTrue(merged[2] is com.example.ui.screens.ProfileGridEntry.PostEntry)
        assertEquals("p1", (merged[2] as com.example.ui.screens.ProfileGridEntry.PostEntry).post.id)
    }

    @Test
    fun groupCommentsWithReplies_nestsRepliesUnderCorrectParent() {
        val c1 = com.example.data.model.Comment(id = "c1", authorUsername = "a", text = "First")
        val c2 = com.example.data.model.Comment(id = "c2", authorUsername = "b", text = "Second")
        val r1 = com.example.data.model.Comment(id = "r1", parentCommentId = "c1", authorUsername = "c", text = "Reply to first")
        val r2 = com.example.data.model.Comment(id = "r2", parentCommentId = "c2", authorUsername = "d", text = "Reply to second")
        val orphan = com.example.data.model.Comment(id = "or1", parentCommentId = "missing", authorUsername = "e", text = "Orphan")

        val grouped = com.example.ui.components.groupCommentsWithReplies(listOf(c1, c2, r1, r2, orphan))
        assertEquals(listOf("c1", "r1", "c2", "r2", "or1"), grouped.map { it.id })
    }

    @Test
    fun storyExpiryAndStackOrder_keepsActiveOldestFirstAndMovesExpiredToArchive() {
        val now = 10_000_000L
        val expired = com.example.data.model.Story(
            id = "s_old",
            authorId = "u1",
            expiresAtMs = now - 1_000L,
            archived = false,
            createdAt = com.google.firebase.Timestamp(100L, 0)
        )
        val archived = com.example.data.model.Story(
            id = "s_arch",
            authorId = "u1",
            expiresAtMs = now + 50_000L,
            archived = true,
            createdAt = com.google.firebase.Timestamp(200L, 0)
        )
        val activeLater = com.example.data.model.Story(
            id = "s_new",
            authorId = "u1",
            expiresAtMs = now + 80_000L,
            archived = false,
            createdAt = com.google.firebase.Timestamp(400L, 0)
        )
        val activeEarlier = com.example.data.model.Story(
            id = "s_mid",
            authorId = "u1",
            expiresAtMs = now + 60_000L,
            archived = false,
            createdAt = com.google.firebase.Timestamp(300L, 0)
        )

        val all = listOf(expired, archived, activeLater, activeEarlier)
        val activeOrdered = all.filter { it.expiresAtMs > now && !it.archived }
            .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
        val archiveList = all.filter { it.expiresAtMs <= now || it.archived }

        assertEquals(listOf("s_mid", "s_new"), activeOrdered.map { it.id })
        assertEquals(setOf("s_old", "s_arch"), archiveList.map { it.id }.toSet())
    }

    @Test
    fun followSystemAndPrivacyFiltering_clampsCountsPreventsDupesAndRespectsPrivateAccounts() {
        // Deterministic follow doc ID blocks duplicate records
        assertEquals(
            "acc_a_acc_b",
            com.example.data.repository.buildFollowDocId("acc_a", "acc_b")
        )
        // Follow/unfollow counts never go negative
        assertEquals(1L, com.example.data.repository.computeFollowTargetCount(0L, 1L))
        assertEquals(0L, com.example.data.repository.computeFollowTargetCount(1L, -1L))
        assertEquals(0L, com.example.data.repository.computeFollowTargetCount(0L, -1L))

        val privateAccounts = setOf("private_bob")
        val following = setOf("public_priya")
        val blocked = setOf("blocked_mallory")

        // Own content is always visible
        assertTrue(
            com.example.ui.screens.isAuthorVisibleToViewer("me", "me", following, privateAccounts, blocked)
        )
        // Public unblocked author is visible
        assertTrue(
            com.example.ui.screens.isAuthorVisibleToViewer("public_stranger", "me", following, privateAccounts, blocked)
        )
        // Private author NOT followed is hidden
        assertFalse(
            com.example.ui.screens.isAuthorVisibleToViewer("private_bob", "me", following, privateAccounts, blocked)
        )
        // Private author IS followed is visible
        assertTrue(
            com.example.ui.screens.isAuthorVisibleToViewer("private_bob", "me", following + "private_bob", privateAccounts, blocked)
        )
        // Blocked author is always hidden
        assertFalse(
            com.example.ui.screens.isAuthorVisibleToViewer("blocked_mallory", "me", following + "blocked_mallory", privateAccounts, blocked)
        )
    }
}




