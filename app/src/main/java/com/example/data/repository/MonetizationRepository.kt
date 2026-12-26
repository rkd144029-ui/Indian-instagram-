package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.sanitizeHttpsUrl
import com.example.data.model.ContentViewRecord
import com.example.data.model.MonetizationApplication
import com.example.data.model.ProductItem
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
 * Real-time Firestore repository for the Earn Dashboard:
 * - Anti-fake, deduplicated, immutable valid views (`/contentViews/{viewerId}_{type}_{contentId}`)
 * - 90-day eligibility & Admin-gated Monetization Applications (`/monetizationApplications/{userId}`)
 * - Monetized Creator Shopping & Sell products (`/products/{productId}`)
 */
class MonetizationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use Earn Dashboard.")

    /**
     * Records a genuine unique valid view per viewer per content item.
     * - Self-views are strictly ignored on both client and Firestore rules.
     * - Deterministic doc ID (`uid_type_contentId`) prevents duplicate/bot farming.
     */
    suspend fun recordValidView(
        contentType: String,
        contentId: String,
        creatorId: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (uid == creatorId || contentId.isBlank() || creatorId.isBlank()) return
        if (contentType != "post" && contentType != "reel") return

        val viewId = "${uid}_${contentType}_${contentId}"
        val ref = db.collection("contentViews").document(viewId)
        try {
            // Firestore rules enforce create-only (immutable, update/delete denied) so
            // duplicate views from the same viewer fail cleanly without inflating counts.
            val payload = mapOf(
                "viewerId" to uid,
                "creatorId" to creatorId,
                "contentType" to contentType,
                "contentId" to contentId,
                "valid" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (contentType == "reel") {
                val batch = db.batch()
                batch.set(ref, payload)
                batch.update(
                    db.collection("reels").document(contentId),
                    mapOf(
                        "viewsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                ref.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseFirestoreException) {
            // Expected PERMISSION_DENIED when this viewer already recorded a valid view
        } catch (_: Exception) {
            // Non-blocking telemetry failure must never break feed or reels browsing
        }
    }

    /**
     * Live list of unique valid view records earned by [creatorUid] inside the rolling 90-day window.
     */
    fun observeMyValidViewRecords90d(creatorUid: String): Flow<List<ContentViewRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("contentViews")
                .whereEqualTo("creatorId", creatorUid)
                .snapshots()
                .map { snap ->
                    val cutoffMs = System.currentTimeMillis() - NINETY_DAYS_MS
                    snap.toObjects(ContentViewRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { rec ->
                            rec.valid && rec.viewerId != rec.creatorId &&
                                (rec.createdAt?.toDate()?.time ?: System.currentTimeMillis()) >= cutoffMs
                        }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "contentViews")
                    }
                    throw error
                }
        )
    }

    /**
     * Live count of unique valid views earned by [creatorUid] inside the rolling 90-day window.
     */
    fun observeMyValidViews90d(creatorUid: String): Flow<Long> =
        observeMyValidViewRecords90d(creatorUid).map { it.size.toLong() }

    fun observeMyApplication(userId: String): Flow<MonetizationApplication?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("monetizationApplications")
                .document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MonetizationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "monetizationApplications/$userId")
                    }
                    throw error
                }
        )
    }

    fun observeAllApplications(): Flow<List<MonetizationApplication>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("monetizationApplications")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MonetizationApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { (it.createdAt ?: it.appliedAt)?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "monetizationApplications")
                    }
                    throw error
                }
        )
    }

    suspend fun applyForMonetization(
        profile: UserProfile,
        followersCount: Long,
        validViews90d: Long
    ): Result<Unit> {
        var path = "monetizationApplications"
        return try {
            val uid = requireUserId()
            require(followersCount >= REQUIRED_FOLLOWERS_90D) {
                "Monetization apply karne ke liye kam se kam 1,000 Followers zaroori hain."
            }
            require(validViews90d >= REQUIRED_VALID_VIEWS_90D) {
                "Monetization apply karne ke liye 90 dinon mein kam se kam 5,00,000 Valid Views zaroori hain."
            }

            val ref = db.collection("monetizationApplications").document(uid)
            path = ref.path
            val existingSnap = ref.get().await()
            if (existingSnap.exists() && existingSnap.getString("status") == "rejected") {
                ref.update(
                    mapOf(
                        "username" to profile.username.ifBlank { "creator" }.take(30),
                        "displayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                        "followersAtApply" to followersCount,
                        "validViews90dAtApply" to validViews90d,
                        "status" to "pending",
                        "adminNote" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "username" to profile.username.ifBlank { "creator" }.take(30),
                    "displayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                    "followersAtApply" to followersCount,
                    "validViews90dAtApply" to validViews90d,
                    "status" to "pending",
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReviewApplication(
        targetUid: String,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> {
        val path = "monetizationApplications/$targetUid"
        return try {
            val adminId = requireUserId()
            val newStatus = if (approve) "approved" else "rejected"
            val note = adminNote.trim().take(240).ifBlank {
                if (approve) "Approved by Admin. Monetization is now active!" else "Application did not meet valid view guidelines."
            }

            val batch = db.batch()
            val appRef = db.collection("monetizationApplications").document(targetUid)
            batch.update(
                appRef,
                mapOf(
                    "status" to newStatus,
                    "adminNote" to note,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val profileRef = db.collection("profiles").document(targetUid)
            batch.update(
                profileRef,
                mapOf(
                    "monetizationActive" to approve,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logRef = db.collection("adminLogs").document()
            batch.set(
                logRef,
                mapOf(
                    "adminId" to adminId,
                    "action" to if (approve) "monetization_approved" else "monetization_rejected",
                    "targetType" to "user",
                    "targetId" to targetUid,
                    "note" to note,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "recipientId" to targetUid,
                    "actorId" to adminId,
                    "actorUsername" to "admin",
                    "type" to "system",
                    "targetId" to targetUid,
                    "message" to if (approve) {
                        "Badhai ho! Aapka Monetization Active ho gaya hai. Add, Shopping & Sell unlock!"
                    } else {
                        "Monetization application rejected: $note"
                    },
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeActiveProducts(): Flow<List<ProductItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("products")
                .whereEqualTo("active", true)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProductItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "products")
                    }
                    throw error
                }
        )
    }

    suspend fun createProduct(
        profile: UserProfile,
        titleRaw: String,
        descriptionRaw: String,
        priceInr: Long,
        categoryRaw: String,
        imageUrlRaw: String
    ): Result<Unit> {
        var path = "products"
        return try {
            val uid = requireUserId()
            require(profile.monetizationActive) {
                "Product list karne ke liye pehle Admin Approval ke baad Monetization Active hona zaroori hai."
            }
            val title = titleRaw.trim().take(80)
            val description = descriptionRaw.trim().take(400)
            val category = categoryRaw.trim().take(40).ifBlank { "General" }
            val imageUrl = sanitizeHttpsUrl(imageUrlRaw)

            require(title.length >= 2) { "Product ka naam kam se kam 2 akshar ka hona chahiye." }
            require(priceInr in 1L..10_000_000L) { "Sahi keemat (₹1 - ₹1,00,00,000) daalein." }

            val ref = db.collection("products").document()
            path = ref.path
            val payload = mapOf(
                "sellerId" to uid,
                "sellerUsername" to profile.username.ifBlank { "creator" }.take(30),
                "title" to title,
                "description" to description,
                "priceInr" to priceInr,
                "category" to category,
                "imageUrl" to imageUrl,
                "sharesCount" to 0L,
                "active" to true,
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

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementProductShare(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId)
                .update(
                    mapOf(
                        "sharesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val REQUIRED_FOLLOWERS_90D = 1_000L
        const val REQUIRED_VALID_VIEWS_90D = 500_000L
        const val NINETY_DAYS_MS = 90L * 24L * 60L * 60L * 1000L
    }
}
