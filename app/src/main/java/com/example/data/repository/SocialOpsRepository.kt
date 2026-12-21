package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.conversationIdFor
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.sanitizeHttpsUrl
import com.example.data.model.AdminLog
import com.example.data.model.AppNotification
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ModerationReport
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class SocialOpsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "conversations"); throw error }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFlowError(error, uid, OperationType.LIST, "conversations/$conversationId/messages")
                    throw error
                }
        )
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("recipientId", uid)
            .limit(50)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, uid, OperationType.LIST, "notifications"); throw error }

    fun observeAdminReports(): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "reports"); throw error }
        )
    }

    fun observeAdminLogs(): Flow<List<AdminLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("adminLogs")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, "adminLogs"); throw error }
        )
    }

    suspend fun sendMessage(
        peerId: String,
        sender: UserProfile,
        textRaw: String,
        imageUrlRaw: String = ""
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(uid != peerId) { "Cannot message yourself." }
            val text = textRaw.trim().take(2000)
            val imageUrl = sanitizeHttpsUrl(imageUrlRaw)
            require(text.isNotEmpty() || imageUrl.isNotEmpty()) { "Enter a message or image URL." }

            val convId = conversationIdFor(uid, peerId)
            val participants = listOf(uid, peerId).sorted()
            val convRef = db.collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document()
            path = convRef.path

            val preview = if (text.isNotEmpty()) text.take(120) else "Shared an image"
            val existingConv = convRef.get().await()
            val batch = db.batch()
            if (existingConv.exists()) {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessage" to preview,
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    convRef,
                    mapOf(
                        "participantIds" to participants,
                        "lastMessage" to preview,
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val msgPayload = mapOf(
                "senderId" to uid,
                "participantIds" to participants,
                "text" to text,
                "imageUrl" to imageUrl,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.set(msgRef, msgPayload)
            batch.set(
                db.collection("notifications").document(),
                mapOf(
                    "recipientId" to peerId,
                    "actorId" to uid,
                    "actorUsername" to sender.username.ifBlank { "creator" },
                    "type" to "message",
                    "targetId" to convId,
                    "message" to "@${sender.username}: ${preview.take(80)}",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessageRead(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reasonRaw: String,
        detailsRaw: String = ""
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val safeType = if (targetType in listOf("post", "reel", "user", "message", "story")) targetType else "post"
            val reason = reasonRaw.trim().take(100).ifBlank { "Community safety" }
            val details = detailsRaw.trim().take(500)
            val ref = db.collection("reports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to safeType,
                    "targetId" to targetId.take(160),
                    "reason" to reason,
                    "details" to details,
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveReport(reportId: String, newStatus: String, note: String): Result<Unit> {
        var path = "reports/$reportId"
        return try {
            val uid = requireUserId()
            val status = if (newStatus in listOf("resolved", "dismissed")) newStatus else "resolved"
            val batch = db.batch()
            batch.update(
                db.collection("reports").document(reportId),
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("adminLogs").document(),
                mapOf(
                    "adminId" to uid,
                    "action" to "report_$status",
                    "targetType" to "report",
                    "targetId" to reportId,
                    "note" to note.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun adminSetUserSuspended(targetUid: String, suspend: Boolean): Result<Unit> {
        var path = "profiles/$targetUid"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("profiles").document(targetUid),
                mapOf(
                    "suspended" to suspend,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(targetUid),
                mapOf(
                    "suspended" to suspend,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("adminLogs").document(),
                mapOf(
                    "adminId" to uid,
                    "action" to if (suspend) "suspend_user" else "restore_user",
                    "targetType" to "user",
                    "targetId" to targetUid,
                    "note" to if (suspend) "Account suspended by admin" else "Account restored by admin",
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun adminModerateContent(targetType: String, targetId: String, remove: Boolean): Result<Unit> {
        val collection = if (targetType == "reel") "reels" else "posts"
        var path = "$collection/$targetId"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection(collection).document(targetId),
                mapOf(
                    "removed" to remove,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("adminLogs").document(),
                mapOf(
                    "adminId" to uid,
                    "action" to if (remove) "remove_$targetType" else "restore_$targetType",
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "note" to if (remove) "Hidden by moderation" else "Restored by moderation",
                    "createdAt" to FieldValue.serverTimestamp()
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

    private fun logFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(fsError ?: error, op, path)
        }
    }
}
