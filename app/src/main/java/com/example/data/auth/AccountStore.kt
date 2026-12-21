package com.example.data.auth

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.accountVaultDataStore by preferencesDataStore(name = "indian_instagram_accounts")

data class LocalAccount(
    val fullName: String,
    val username: String,
    val passwordHash: String,
    val salt: String,
    val algorithm: String,
    val iterations: Int,
    val createdAtMs: Long,
    val bio: String = "",
    val avatarUri: String = ""
)

data class AccountSession(
    val fullName: String,
    val username: String,
    val createdAtMs: Long,
    val bio: String = "",
    val avatarUri: String = ""
)

sealed interface AuthOpResult {
    data class Success(val session: AccountSession) : AuthOpResult
    data class Error(val code: AuthErrorCode) : AuthOpResult
}

enum class AuthErrorCode {
    EMPTY_FULL_NAME,
    INVALID_USERNAME,
    USERNAME_TAKEN,
    PASSWORD_TOO_SHORT,
    PASSWORD_MISMATCH,
    ACCOUNT_NOT_FOUND,
    WRONG_PASSWORD,
    UNKNOWN
}

/**
 * Private app-scoped account vault storing salted PBKDF2 password hashes (never plaintext).
 * Keeps returning registered users signed in across app restarts without exposing
 * credentials over unauthenticated cloud database rules.
 */
class AccountStore(private val context: Context) {

    private object Keys {
        val ACCOUNTS_JSON = stringPreferencesKey("accounts_json")
        val ACTIVE_USERNAME = stringPreferencesKey("active_username")
    }

    val activeSession: Flow<AccountSession?> = context.accountVaultDataStore.data.map { prefs ->
        val activeUser = prefs[Keys.ACTIVE_USERNAME]?.takeIf { it.isNotBlank() } ?: return@map null
        val accounts = parseAccounts(prefs[Keys.ACCOUNTS_JSON])
        val match = accounts.firstOrNull { it.username == activeUser } ?: return@map null
        AccountSession(
            fullName = match.fullName,
            username = match.username,
            createdAtMs = match.createdAtMs,
            bio = match.bio,
            avatarUri = match.avatarUri
        )
    }

    val hasRegisteredAccounts: Flow<Boolean> = context.accountVaultDataStore.data.map { prefs ->
        parseAccounts(prefs[Keys.ACCOUNTS_JSON]).isNotEmpty()
    }

    suspend fun createAccount(
        fullNameRaw: String,
        usernameRaw: String,
        password: String,
        confirmPassword: String
    ): AuthOpResult = withContext(Dispatchers.Default) {
        val fullName = fullNameRaw.trim().take(60)
        val username = usernameRaw.trim().lowercase()

        if (fullName.isEmpty()) return@withContext AuthOpResult.Error(AuthErrorCode.EMPTY_FULL_NAME)
        if (!USERNAME_REGEX.matches(username)) return@withContext AuthOpResult.Error(AuthErrorCode.INVALID_USERNAME)
        if (password.length < 6) return@withContext AuthOpResult.Error(AuthErrorCode.PASSWORD_TOO_SHORT)
        if (password != confirmPassword) return@withContext AuthOpResult.Error(AuthErrorCode.PASSWORD_MISMATCH)

        try {
            val prefs = context.accountVaultDataStore.data.first()
            val accounts = parseAccounts(prefs[Keys.ACCOUNTS_JSON]).toMutableList()
            if (accounts.any { it.username == username }) {
                return@withContext AuthOpResult.Error(AuthErrorCode.USERNAME_TAKEN)
            }

            val saltBytes = ByteArray(SALT_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
            val algorithm = preferredAlgorithm()
            val hashBytes = deriveKey(password, saltBytes, algorithm, PBKDF2_ITERATIONS)
            val now = System.currentTimeMillis()

            val newAccount = LocalAccount(
                fullName = fullName,
                username = username,
                passwordHash = Base64.encodeToString(hashBytes, Base64.NO_WRAP),
                salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP),
                algorithm = algorithm,
                iterations = PBKDF2_ITERATIONS,
                createdAtMs = now
            )
            accounts.add(newAccount)

            context.accountVaultDataStore.edit { editPrefs ->
                editPrefs[Keys.ACCOUNTS_JSON] = serializeAccounts(accounts)
                editPrefs[Keys.ACTIVE_USERNAME] = username
            }

            AuthOpResult.Success(
                AccountSession(
                    fullName = fullName,
                    username = username,
                    createdAtMs = now
                )
            )
        } catch (_: Exception) {
            AuthOpResult.Error(AuthErrorCode.UNKNOWN)
        }
    }

    suspend fun login(
        usernameRaw: String,
        password: String
    ): AuthOpResult = withContext(Dispatchers.Default) {
        val username = usernameRaw.trim().lowercase()
        if (!USERNAME_REGEX.matches(username)) {
            return@withContext AuthOpResult.Error(AuthErrorCode.INVALID_USERNAME)
        }
        if (password.isEmpty()) {
            return@withContext AuthOpResult.Error(AuthErrorCode.WRONG_PASSWORD)
        }

        try {
            val prefs = context.accountVaultDataStore.data.first()
            val accounts = parseAccounts(prefs[Keys.ACCOUNTS_JSON])
            val account = accounts.firstOrNull { it.username == username }
                ?: return@withContext AuthOpResult.Error(AuthErrorCode.ACCOUNT_NOT_FOUND)

            val saltBytes = Base64.decode(account.salt, Base64.NO_WRAP)
            val expectedHash = Base64.decode(account.passwordHash, Base64.NO_WRAP)
            val actualHash = deriveKey(password, saltBytes, account.algorithm, account.iterations)

            if (!MessageDigest.isEqual(expectedHash, actualHash)) {
                return@withContext AuthOpResult.Error(AuthErrorCode.WRONG_PASSWORD)
            }

            context.accountVaultDataStore.edit { editPrefs ->
                editPrefs[Keys.ACTIVE_USERNAME] = account.username
            }

            AuthOpResult.Success(
                AccountSession(
                    fullName = account.fullName,
                    username = account.username,
                    createdAtMs = account.createdAtMs,
                    bio = account.bio,
                    avatarUri = account.avatarUri
                )
            )
        } catch (_: Exception) {
            AuthOpResult.Error(AuthErrorCode.UNKNOWN)
        }
    }

    suspend fun updateLocalProfile(fullNameRaw: String, bioRaw: String, avatarUriRaw: String) =
        withContext(Dispatchers.Default) {
            val prefs = context.accountVaultDataStore.data.first()
            val activeUser = prefs[Keys.ACTIVE_USERNAME]?.takeIf { it.isNotBlank() } ?: return@withContext
            val accounts = parseAccounts(prefs[Keys.ACCOUNTS_JSON]).map { acc ->
                if (acc.username == activeUser) {
                    acc.copy(
                        fullName = fullNameRaw.trim().take(60).ifBlank { acc.fullName },
                        bio = bioRaw.trim().take(280),
                        avatarUri = avatarUriRaw.trim()
                    )
                } else acc
            }
            context.accountVaultDataStore.edit { editPrefs ->
                editPrefs[Keys.ACCOUNTS_JSON] = serializeAccounts(accounts)
            }
        }

    suspend fun logout() {
        context.accountVaultDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_USERNAME)
        }
    }

    private fun preferredAlgorithm(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) "PBKDF2WithHmacSHA256"
        else "PBKDF2WithHmacSHA1"

    private fun deriveKey(
        password: String,
        salt: ByteArray,
        algorithm: String,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun parseAccounts(rawJson: String?): List<LocalAccount> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val username = obj.optString("username").lowercase()
                    if (username.isBlank()) continue
                    add(
                        LocalAccount(
                            fullName = obj.optString("fullName"),
                            username = username,
                            passwordHash = obj.optString("passwordHash"),
                            salt = obj.optString("salt"),
                            algorithm = obj.optString("algorithm", "PBKDF2WithHmacSHA1"),
                            iterations = obj.optInt("iterations", PBKDF2_ITERATIONS),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            bio = obj.optString("bio", ""),
                            avatarUri = obj.optString("avatarUri", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeAccounts(accounts: List<LocalAccount>): String {
        val array = JSONArray()
        accounts.forEach { acc ->
            array.put(
                JSONObject().apply {
                    put("fullName", acc.fullName)
                    put("username", acc.username)
                    put("passwordHash", acc.passwordHash)
                    put("salt", acc.salt)
                    put("algorithm", acc.algorithm)
                    put("iterations", acc.iterations)
                    put("createdAtMs", acc.createdAtMs)
                    put("bio", acc.bio)
                    put("avatarUri", acc.avatarUri)
                }
            )
        }
        return array.toString()
    }

    private companion object {
        val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
        const val SALT_LENGTH_BYTES = 16
        const val KEY_LENGTH_BITS = 256
        const val PBKDF2_ITERATIONS = 12_000
    }
}
