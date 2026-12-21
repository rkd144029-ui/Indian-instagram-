package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.sanitizeHttpsUrl
import com.example.data.model.UserNote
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

/**
 * Real-time repository for Instagram-style 24-hour expiring Notes.
 * Each user holds at most one active note at `/notes/{userId}`.
 */
class NotesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to use live Notes.")

    fun observeActiveNotes(): Flow<List<UserNote>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("notes")
                .whereGreaterThan("expiresAtMs", 0L)
                .limit(60)
                .snapshots()
                .map { snap ->
                    val nowMs = System.currentTimeMillis()
                    snap.toObjects(UserNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMs > nowMs }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "notes")
                    }
                    throw error
                }
        )
    }

    suspend fun publishNote(
        profile: UserProfile,
        textRaw: String,
        emojiRaw: String,
        songTitleRaw: String,
        songArtistRaw: String,
        songAudioUrlRaw: String
    ): Result<Unit> {
        var path = "notes"
        return try {
            val uid = requireUserId()
            val text = textRaw.trim().take(120)
            val emoji = emojiRaw.trim().take(16)
            val songTitle = songTitleRaw.trim().take(80)
            val songArtist = songArtistRaw.trim().take(80)
            val songAudioUrl = sanitizeHttpsUrl(songAudioUrlRaw)

            require(text.isNotEmpty() || emoji.isNotEmpty() || songTitle.isNotEmpty()) {
                "Note में टेक्स्ट, इमोजी या गाना जोड़ें।"
            }

            val ref = db.collection("notes").document(uid)
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "username" to profile.username.ifBlank { "creator" }.take(30),
                "displayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                "avatarUrl" to sanitizeHttpsUrl(profile.avatarUrl),
                "text" to text,
                "emoji" to emoji,
                "songTitle" to songTitle,
                "songArtist" to songArtist,
                "songAudioUrl" to songAudioUrl,
                "expiresAtMs" to (System.currentTimeMillis() + NOTE_TTL_MS),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMyNote(): Result<Unit> {
        var path = "notes"
        return try {
            val uid = requireUserId()
            val ref = db.collection("notes").document(uid)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val NOTE_TTL_MS = 24L * 60L * 60L * 1000L
    }
}
