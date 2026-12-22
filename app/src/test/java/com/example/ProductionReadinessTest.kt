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
}
