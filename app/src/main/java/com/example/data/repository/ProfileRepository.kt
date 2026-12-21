package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.deterministicDocId
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.isValidUsername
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

    fun observeBlocks(uid: String): Flow<List<BlockRecord>> =
        db.collection("blocks")
            .whereEqualTo("blockerId", uid)
            .snapshots()
            .map { it.toObjects(BlockRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "blocks"); throw error }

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
            docRef.update(
                mapOf(
                    "displayName" to displayName,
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
            val followId = deterministicDocId(uid, targetUserId)
            val followRef = db.collection("follows").document(followId)
            val myRef = db.collection("profiles").document(uid)
            val targetRef = db.collection("profiles").document(targetUserId)
            path = followRef.path

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followRef)
                batch.update(
                    myRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    followRef,
                    mapOf(
                        "followerId" to uid,
                        "followingId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifRef = db.collection("notifications").document()
                batch.set(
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
            batch.commit().await()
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
