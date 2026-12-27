package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.buildSearchTokens
import com.example.data.firestore.deterministicDocId
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.isValidUsername
import com.example.data.firestore.normalizeSearchQuery
import com.example.data.firestore.rankAccountMatch
import com.example.data.firestore.sanitizeHttpsUrl
import com.example.data.model.BlockRecord
import com.example.data.model.FollowRecord
import com.example.data.model.UserPrivate
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class AccountSearchResult(
    val accounts: List<UserProfile>,
    val nextUsernameCursor: String? = null,
    val hasMore: Boolean = false
)

fun computeFollowTargetCount(current: Long, delta: Long): Long =
    (current + delta).coerceAtLeast(0L)

fun buildFollowDocId(followerId: String, followingId: String): String =
    "${followerId}_${followingId}"

class ProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeMyPrivateAccount(uid: String): Flow<UserPrivate?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.GET, "users/$uid"); throw error }

    fun observeProfile(uid: String): Flow<UserProfile?> =
        db.collection("profiles").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.GET, "profiles/$uid"); throw error }

    fun observeActiveProfiles(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("profiles")
                .whereEqualTo("suspended", false)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "profiles"); throw error }
        )
    }

    fun observeFollowing(uid: String): Flow<List<FollowRecord>> =
        db.collection("follows")
            .whereEqualTo("followerId", uid)
            .snapshots()
            .map { it.toObjects(FollowRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "follows"); throw error }

    fun observeFollowers(uid: String): Flow<List<FollowRecord>> =
        db.collection("follows")
            .whereEqualTo("followingId", uid)
            .snapshots()
            .map { it.toObjects(FollowRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "followers"); throw error }

    fun observeBlocks(uid: String): Flow<List<BlockRecord>> =
        db.collection("blocks")
            .whereEqualTo("blockerId", uid)
            .snapshots()
            .map { it.toObjects(BlockRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "blocks"); throw error }

    fun observeBlockedBy(uid: String): Flow<List<BlockRecord>> =
        db.collection("blocks")
            .whereEqualTo("blockedId", uid)
            .snapshots()
            .map { it.toObjects(BlockRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "blocks_by"); throw error }

    /**
     * Silently backfills `displayNameLower` + `searchTokens` on older profiles so every
     * registered account across all devices is immediately searchable globally.
     */
    suspend fun syncSearchIndexIfNeeded(profile: UserProfile): Result<Unit> {
        var path = "profiles"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            if (profile.userId != uid || profile.username.isBlank()) return Result.success(Unit)
            val expectedLower = profile.displayName.trim().lowercase()
            val expectedTokens = buildSearchTokens(profile.username, profile.displayName)
            if (profile.displayNameLower == expectedLower && profile.searchTokens == expectedTokens) {
                return Result.success(Unit)
            }
            val docRef = db.collection("profiles").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "displayNameLower" to expectedLower,
                    "searchTokens" to expectedTokens,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Real global Firestore account search:
     * 1. Exact username lookup via `/usernames/{query}` (guaranteed #1 match across all users)
     * 2. Username prefix scan (`orderBy("username").startAt(q).endAt(q + "\uf8ff")`)
     * 3. Display name prefix scan (`orderBy("displayNameLower").startAt(q).endAt(q + "\uf8ff")`)
     * 4. Partial/middle token lookup (`whereArrayContains("searchTokens", q)`) for e.g. `abhay` -> `701abhaychauhan`
     * Gracefully tolerates an index that is still building while returning exact/prefix matches.
     */
    suspend fun searchAccountsPage(
        rawQuery: String,
        pageSize: Int = 20,
        lastUsernameCursor: String? = null
    ): Result<AccountSearchResult> {
        val q = normalizeSearchQuery(rawQuery)
        return try {
            requireUserId()
            val collected = LinkedHashMap<String, UserProfile>()
            val safeLimit = pageSize.coerceIn(5, 40).toLong()

            if (q.isEmpty()) {
                var query = db.collection("profiles")
                    .whereEqualTo("suspended", false)
                    .orderBy("username")
                    .limit(safeLimit)
                if (!lastUsernameCursor.isNullOrBlank()) {
                    query = query.startAfter(lastUsernameCursor)
                }
                val snap = try {
                    query.get().await()
                } catch (_: Exception) {
                    db.collection("profiles")
                        .whereEqualTo("suspended", false)
                        .limit(safeLimit)
                        .get().await()
                }
                val list = snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                list.forEach { if (it.userId.isNotBlank()) collected[it.userId] = it }
                val nextCursor = list.lastOrNull()?.username?.takeIf { list.size.toLong() == safeLimit }
                return Result.success(
                    AccountSearchResult(
                        accounts = collected.values.sortedWith(
                            compareByDescending<UserProfile> { it.verified }
                                .thenByDescending { it.followersCount }
                        ),
                        nextUsernameCursor = nextCursor,
                        hasMore = nextCursor != null
                    )
                )
            }

            // 1. Exact username lookup (first page only)
            if (lastUsernameCursor.isNullOrBlank() && isValidUsername(q)) {
                runCatching {
                    val claim = db.collection("usernames").document(q).get().await()
                    val exactUid = claim.getString("userId")
                    if (!exactUid.isNullOrBlank()) {
                        val doc = db.collection("profiles").document(exactUid).get().await()
                        val profile = doc.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        if (profile != null && !profile.suspended) {
                            collected[profile.userId] = profile
                        }
                    }
                }
            }

            // 2. Username prefix query (works even while secondary composite indexes build)
            var lastPrefixUsername: String? = null
            var prefixCount = 0
            runCatching {
                var prefixQuery = db.collection("profiles")
                    .whereEqualTo("suspended", false)
                    .orderBy("username")
                    .startAt(q)
                    .endAt(q + "\uf8ff")
                    .limit(safeLimit)
                if (!lastUsernameCursor.isNullOrBlank()) {
                    prefixQuery = db.collection("profiles")
                        .whereEqualTo("suspended", false)
                        .orderBy("username")
                        .startAfter(lastUsernameCursor)
                        .endAt(q + "\uf8ff")
                        .limit(safeLimit)
                }
                val snap = prefixQuery.get().await()
                val items = snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                prefixCount = items.size
                lastPrefixUsername = items.lastOrNull()?.username
                items.forEach { if (it.userId.isNotBlank()) collected[it.userId] = it }
            }

            // 3. Display name prefix query (first page)
            if (lastUsernameCursor.isNullOrBlank()) {
                runCatching {
                    val snap = db.collection("profiles")
                        .whereEqualTo("suspended", false)
                        .orderBy("displayNameLower")
                        .startAt(q)
                        .endAt(q + "\uf8ff")
                        .limit(safeLimit)
                        .get().await()
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .forEach { if (it.userId.isNotBlank()) collected[it.userId] = it }
                }
            }

            // 4. Token array-contains query for partial/substring matches (e.g. "abhay" -> "701abhaychauhan")
            if (lastUsernameCursor.isNullOrBlank() && q.length >= 2) {
                runCatching {
                    val snap = db.collection("profiles")
                        .whereEqualTo("suspended", false)
                        .whereArrayContains("searchTokens", q)
                        .limit(safeLimit)
                        .get().await()
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .forEach { if (it.userId.isNotBlank()) collected[it.userId] = it }
                }
            }

            // Sort: exact username first, then prefix, then display name, then partial, tie-break verified + followers
            val ranked = collected.values
                .filter { !it.suspended }
                .sortedWith(
                    compareBy<UserProfile> { rankAccountMatch(it.username, it.displayName, q) }
                        .thenByDescending { it.verified }
                        .thenByDescending { it.followersCount }
                        .thenBy { it.username }
                )

            val hasMore = prefixCount.toLong() == safeLimit && !lastPrefixUsername.isNullOrBlank()
            Result.success(
                AccountSearchResult(
                    accounts = ranked,
                    nextUsernameCursor = if (hasMore) lastPrefixUsername else null,
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "profiles/search:$q")
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(uid: String): Boolean {
        val email = auth.currentUser?.email
        val verified = auth.currentUser?.isEmailVerified == true
        if (verified && email == ADMIN_EMAIL) return true
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun setupProfile(
        usernameRaw: String,
        displayNameRaw: String,
        bioRaw: String,
        avatarUrlRaw: String,
        languageCode: String
    ): Result<Unit> {
        var path = "profiles"
        return try {
            val uid = requireUserId()
            val username = usernameRaw.trim().lowercase()
            require(isValidUsername(username)) {
                "Username must be 3–24 lowercase letters, numbers, or underscores."
            }
            val displayName = displayNameRaw.trim().take(60)
            require(displayName.isNotEmpty()) { "Display name is required." }
            val bio = bioRaw.trim().take(280)
            val avatarUrl = sanitizeHttpsUrl(avatarUrlRaw)
            val lang = if (languageCode == "hi") "hi" else "en"
            val email = auth.currentUser?.email

            val claimRef = db.collection("usernames").document(username)
            path = claimRef.path
            val existingClaim = claimRef.get().await()
            if (existingClaim.exists() && existingClaim.getString("userId") != uid) {
                return Result.failure(IllegalStateException("That username is already taken. Try another handle."))
            }

            val profileRef = db.collection("profiles").document(uid)
            val userRef = db.collection("users").document(uid)
            val batch = db.batch()

            if (!existingClaim.exists()) {
                batch.set(
                    claimRef,
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val profilePayload = mapOf(
                "userId" to uid,
                "username" to username,
                "displayName" to displayName,
                "displayNameLower" to displayName.lowercase(),
                "searchTokens" to buildSearchTokens(username, displayName),
                "bio" to bio,
                "avatarUrl" to avatarUrl,
                "coverUrl" to "",
                "privateAccount" to false,
                "messagePrivacy" to "following",
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "verified" to false,
                "suspended" to false,
                "onlineNow" to true,
                "showActivityStatus" to true,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(profileRef, profilePayload)

            val userPayload = mapOf(
                "userId" to uid,
                "email" to email,
                "privateAccount" to false,
                "messagePrivacy" to "following",
                "language" to lang,
                "notifyLikes" to true,
                "notifyComments" to true,
                "notifyFollows" to true,
                "notifyMessages" to true,
                "suspended" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(userRef, userPayload)

            path = profileRef.path
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        displayNameRaw: String,
        bioRaw: String,
        avatarUrlRaw: String,
        coverUrlRaw: String
    ): Result<Unit> {
        var path = "profiles"
        return try {
            val uid = requireUserId()
            val displayName = displayNameRaw.trim().take(60)
            require(displayName.isNotEmpty()) { "Display name cannot be empty." }
            val bio = bioRaw.trim().take(280)
            val avatarUrl = sanitizeHttpsUrl(avatarUrlRaw)
            val coverUrl = sanitizeHttpsUrl(coverUrlRaw)
            val docRef = db.collection("profiles").document(uid)
            path = docRef.path
            val existingSnap = docRef.get().await()
            val currentUsername = existingSnap.getString("username").orEmpty()
            docRef.update(
                mapOf(
                    "displayName" to displayName,
                    "displayNameLower" to displayName.lowercase(),
                    "searchTokens" to buildSearchTokens(currentUsername, displayName),
                    "bio" to bio,
                    "avatarUrl" to avatarUrl,
                    "coverUrl" to coverUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePresence(online: Boolean, showActivityStatus: Boolean): Result<Unit> {
        var path = "profiles"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val docRef = db.collection("profiles").document(uid)
            path = docRef.path
            val effectiveOnline = if (showActivityStatus) online else false
            docRef.update(
                mapOf(
                    "onlineNow" to effectiveOnline,
                    "showActivityStatus" to showActivityStatus,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setActivityStatusVisible(visible: Boolean): Result<Unit> =
        updatePresence(online = visible, showActivityStatus = visible)

    suspend fun updatePrivacyAndNotifications(
        privateAccount: Boolean,
        messagePrivacy: String,
        language: String,
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollows: Boolean,
        notifyMessages: Boolean
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safePrivacy = if (messagePrivacy == "everyone") "everyone" else "following"
            val safeLang = if (language == "hi") "hi" else "en"
            val userRef = db.collection("users").document(uid)
            val profileRef = db.collection("profiles").document(uid)
            path = userRef.path
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "privateAccount" to privateAccount,
                    "messagePrivacy" to safePrivacy,
                    "language" to safeLang,
                    "notifyLikes" to notifyLikes,
                    "notifyComments" to notifyComments,
                    "notifyFollows" to notifyFollows,
                    "notifyMessages" to notifyMessages,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                profileRef,
                mapOf(
                    "privateAccount" to privateAccount,
                    "messagePrivacy" to safePrivacy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetUserId: String,
        myProfile: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            require(uid != targetUserId) { "You cannot follow yourself." }
            val followId = "${uid}_${targetUserId}"
            val followRef = db.collection("follows").document(followId)
            val myRef = db.collection("profiles").document(uid)
            val targetRef = db.collection("profiles").document(targetUserId)
            val notifRef = db.collection("notifications").document()
            path = followRef.path

            db.runTransaction { tx ->
                val followSnap = tx.get(followRef)
                val mySnap = tx.get(myRef)
                val targetSnap = tx.get(targetRef)

                val myCurrentFollowing = (mySnap.getLong("followingCount") ?: 0L).coerceAtLeast(0L)
                val targetCurrentFollowers = (targetSnap.getLong("followersCount") ?: 0L).coerceAtLeast(0L)
                val existsNow = followSnap.exists()

                if (currentlyFollowing) {
                    if (!existsNow) return@runTransaction null
                    tx.delete(followRef)
                    val newMyFollowing = computeFollowTargetCount(myCurrentFollowing, -1L)
                    if (newMyFollowing != myCurrentFollowing) {
                        tx.update(
                            myRef,
                            mapOf(
                                "followingCount" to newMyFollowing,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    val newTargetFollowers = computeFollowTargetCount(targetCurrentFollowers, -1L)
                    if (newTargetFollowers != targetCurrentFollowers) {
                        tx.update(
                            targetRef,
                            mapOf(
                                "followersCount" to newTargetFollowers,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    if (existsNow) return@runTransaction null
                    tx.set(
                        followRef,
                        mapOf(
                            "followerId" to uid,
                            "followingId" to targetUserId,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        myRef,
                        mapOf(
                            "followingCount" to computeFollowTargetCount(myCurrentFollowing, 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        targetRef,
                        mapOf(
                            "followersCount" to computeFollowTargetCount(targetCurrentFollowers, 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        notifRef,
                        mapOf(
                            "recipientId" to targetUserId,
                            "actorId" to uid,
                            "actorUsername" to myProfile.username.ifBlank { "creator" },
                            "type" to "follow",
                            "targetId" to uid,
                            "message" to "@${myProfile.username} started following you",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlock(targetUserId: String, currentlyBlocked: Boolean): Result<Unit> {
        var path = "blocks"
        return try {
            val uid = requireUserId()
            require(uid != targetUserId) { "You cannot block yourself." }
            val blockRef = db.collection("blocks").document(deterministicDocId(uid, targetUserId))
            path = blockRef.path
            if (currentlyBlocked) {
                blockRef.delete().await()
            } else {
                blockRef.set(
                    mapOf(
                        "blockerId" to uid,
                        "blockedId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMyProfileData(username: String): Result<Unit> {
        var path = "profiles"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            if (username.isNotBlank()) {
                batch.delete(db.collection("usernames").document(username.lowercase()))
            }
            batch.delete(db.collection("profiles").document(uid))
            batch.delete(db.collection("users").document(uid))
            path = "users/$uid"
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(fsError ?: error, op, path)
        }
    }

    companion object {
        const val ADMIN_EMAIL = "rkd144029@gmail.com"
    }
}
