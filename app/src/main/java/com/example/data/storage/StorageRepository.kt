package com.example.data.storage

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import java.util.UUID

sealed interface UploadProgressState {
    data object Idle : UploadProgressState
    data class Uploading(
        val bytesTransferred: Long,
        val totalBytes: Long,
        val percent: Int,
        val paused: Boolean = false
    ) : UploadProgressState
    data class Success(val downloadUrl: String) : UploadProgressState
    data class Error(
        val message: String,
        val isStorageNotConfigured: Boolean = false,
        val isOffline: Boolean = false
    ) : UploadProgressState
}

/**
 * Handles real resumable/chunked uploads to Firebase Storage with progress tracking,
 * pause/resume/cancel control, offline detection, and honest error reporting.
 * Never returns fake URLs or fake success states.
 */
class StorageRepository(
    private val context: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }
    private var activeTask: UploadTask? = null

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun getFileSizeBytes(uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && c.moveToFirst()) c.getLong(idx) else -1L
            } ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }

    fun resolveMimeType(uri: Uri, fallbackIsVideo: Boolean): String {
        val detected = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        if (!detected.isNullOrBlank()) return detected
        return if (fallbackIsVideo) "video/mp4" else "image/jpeg"
    }

    /**
     * Uploads [fileUri] via Firebase Storage's resumable chunked putFile() UploadTask.
     * [folder] must be one of: "posts", "reels", "stories", "profile", "chat".
     */
    fun uploadMediaResumable(
        fileUri: Uri,
        folder: String,
        isVideo: Boolean
    ): Flow<UploadProgressState> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            trySend(
                UploadProgressState.Error(
                    message = "Cloud upload के लिए पहले Google Sign-In से कनेक्ट करें।"
                )
            )
            close()
            return@callbackFlow
        }

        if (!isNetworkAvailable()) {
            trySend(
                UploadProgressState.Error(
                    message = "इंटरनेट कनेक्शन बंद है। कृपया नेटवर्क चालू करके Retry करें।",
                    isOffline = true
                )
            )
            close()
            return@callbackFlow
        }

        val mimeType = resolveMimeType(fileUri, isVideo)
        val sizeBytes = getFileSizeBytes(fileUri)
        val maxBytes = if (isVideo) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES
        if (sizeBytes > maxBytes) {
            val limitMb = maxBytes / (1024L * 1024L)
            trySend(
                UploadProgressState.Error(
                    message = "फाइल बहुत बड़ी है। अधिकतम सीमा ${limitMb}MB है।"
                )
            )
            close()
            return@callbackFlow
        }

        val extension = when {
            mimeType.contains("png") -> "png"
            mimeType.contains("webp") -> "webp"
            mimeType.contains("webm") -> "webm"
            mimeType.contains("quicktime") -> "mov"
            isVideo -> "mp4"
            else -> "jpg"
        }

        val safeFolder = if (folder in VALID_FOLDERS) folder else "posts"
        val fileName = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$extension"
        val ref = storage.reference.child("users/$uid/$safeFolder/$fileName")
        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType)
            .build()

        trySend(UploadProgressState.Uploading(0L, sizeBytes.coerceAtLeast(1L), 0))

        val task = ref.putFile(fileUri, metadata)
        activeTask = task

        task.addOnProgressListener { snap ->
            val total = snap.totalByteCount.coerceAtLeast(1L)
            val pct = ((snap.bytesTransferred * 100L) / total).toInt().coerceIn(0, 99)
            trySend(
                UploadProgressState.Uploading(
                    bytesTransferred = snap.bytesTransferred,
                    totalBytes = total,
                    percent = pct,
                    paused = false
                )
            )
        }.addOnPausedListener { snap ->
            val total = snap.totalByteCount.coerceAtLeast(1L)
            val pct = ((snap.bytesTransferred * 100L) / total).toInt().coerceIn(0, 99)
            trySend(
                UploadProgressState.Uploading(
                    bytesTransferred = snap.bytesTransferred,
                    totalBytes = total,
                    percent = pct,
                    paused = true
                )
            )
        }.addOnSuccessListener {
            ref.downloadUrl
                .addOnSuccessListener { downloadUri ->
                    activeTask = null
                    trySend(UploadProgressState.Success(downloadUri.toString()))
                    close()
                }
                .addOnFailureListener { urlErr ->
                    activeTask = null
                    Log.e(TAG, "Failed to get download URL", urlErr)
                    trySend(
                        UploadProgressState.Error(
                            message = mapStorageError(urlErr).first,
                            isStorageNotConfigured = mapStorageError(urlErr).second
                        )
                    )
                    close()
                }
        }.addOnFailureListener { err ->
            activeTask = null
            Log.e(TAG, "Storage upload failed", err)
            val (msg, notConfigured) = mapStorageError(err)
            trySend(
                UploadProgressState.Error(
                    message = msg,
                    isStorageNotConfigured = notConfigured,
                    isOffline = !isNetworkAvailable()
                )
            )
            close()
        }

        awaitClose {
            // Keep resumable task alive only if actively paused or let caller explicitly cancel
        }
    }

    /**
     * Uploads a user-selected legal audio file (MP3/M4A/WAV/OGG) for Instagram Notes music previews.
     */
    fun uploadAudioResumable(fileUri: Uri): Flow<UploadProgressState> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            trySend(UploadProgressState.Error("ऑडियो अपलोड के लिए पहले Google Sign-In से कनेक्ट करें।"))
            close()
            return@callbackFlow
        }
        if (!isNetworkAvailable()) {
            trySend(UploadProgressState.Error("इंटरनेट कनेक्शन बंद है। नेटवर्क चालू करके Retry करें।", isOffline = true))
            close()
            return@callbackFlow
        }

        val mimeType = try {
            context.contentResolver.getType(fileUri)
        } catch (_: Exception) {
            null
        }?.takeIf { it.startsWith("audio/") } ?: "audio/mpeg"

        val sizeBytes = getFileSizeBytes(fileUri)
        if (sizeBytes > MAX_AUDIO_BYTES) {
            trySend(UploadProgressState.Error("ऑडियो फाइल बहुत बड़ी है। अधिकतम सीमा 20MB है।"))
            close()
            return@callbackFlow
        }

        val ext = when {
            mimeType.contains("mp4") || mimeType.contains("m4a") -> "m4a"
            mimeType.contains("wav") -> "wav"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("aac") -> "aac"
            else -> "mp3"
        }

        val fileName = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext"
        val ref = storage.reference.child("users/$uid/notes/$fileName")
        val metadata = StorageMetadata.Builder().setContentType(mimeType).build()

        trySend(UploadProgressState.Uploading(0L, sizeBytes.coerceAtLeast(1L), 0))
        val task = ref.putFile(fileUri, metadata)
        activeTask = task

        task.addOnProgressListener { snap ->
            val total = snap.totalByteCount.coerceAtLeast(1L)
            val pct = ((snap.bytesTransferred * 100L) / total).toInt().coerceIn(0, 99)
            trySend(UploadProgressState.Uploading(snap.bytesTransferred, total, pct))
        }.addOnSuccessListener {
            ref.downloadUrl
                .addOnSuccessListener { url ->
                    activeTask = null
                    trySend(UploadProgressState.Success(url.toString()))
                    close()
                }
                .addOnFailureListener { err ->
                    activeTask = null
                    val (msg, notCfg) = mapStorageError(err)
                    trySend(UploadProgressState.Error(msg, isStorageNotConfigured = notCfg))
                    close()
                }
        }.addOnFailureListener { err ->
            activeTask = null
            val (msg, notCfg) = mapStorageError(err)
            trySend(UploadProgressState.Error(msg, isStorageNotConfigured = notCfg, isOffline = !isNetworkAvailable()))
            close()
        }

        awaitClose { }
    }

    fun pauseActiveUpload() {
        runCatching { activeTask?.pause() }
    }

    fun resumeActiveUpload() {
        runCatching { activeTask?.resume() }
    }

    fun cancelActiveUpload() {
        runCatching { activeTask?.cancel() }
        activeTask = null
    }

    private fun mapStorageError(err: Throwable): Pair<String, Boolean> {
        val se = err as? StorageException
        return when (se?.errorCode) {
            StorageException.ERROR_BUCKET_NOT_FOUND,
            StorageException.ERROR_PROJECT_NOT_FOUND -> Pair(
                "Firebase Storage अभी चालू नहीं है। Firebase Console (gen-lang-client-0461265648) → Storage → Get started करें और project की storage.rules लागू करें।",
                true
            )
            StorageException.ERROR_NOT_AUTHORIZED -> Pair(
                "Firebase Storage Security Rules ने upload रोका है। कृपया storage.rules deploy करें और Google Sign-In से लॉगिन रखें।",
                true
            )
            StorageException.ERROR_OBJECT_NOT_FOUND -> Pair(
                "Storage bucket या path नहीं मिला। Firebase Console में Storage enable करें और पुनः प्रयास करें।",
                true
            )
            StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> Pair(
                "नेटवर्क धीमा या बंद होने के कारण Upload विफल हुआ। कृपया Retry दबाएँ।",
                false
            )
            StorageException.ERROR_CANCELED -> Pair(
                "Upload रद्द किया गया।",
                false
            )
            else -> {
                val raw = err.localizedMessage.orEmpty()
                if (raw.contains("404") || raw.contains("not found", ignoreCase = true) || raw.contains("bucket", ignoreCase = true)) {
                    Pair(
                        "Firebase Storage bucket (gen-lang-client-0461265648.firebasestorage.app) कॉन्फ़िगर नहीं है। Console में Storage चालू करें और storage.rules deploy करें।",
                        true
                    )
                } else {
                    Pair(raw.ifBlank { "Upload विफल हुआ। इंटरनेट जाँचकर Retry करें।" }, false)
                }
            }
        }
    }

    companion object {
        private const val TAG = "StorageRepo"
        private const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
        private const val MAX_VIDEO_BYTES = 250L * 1024L * 1024L
        private const val MAX_AUDIO_BYTES = 20L * 1024L * 1024L
        private val VALID_FOLDERS = setOf("posts", "reels", "stories", "profile", "chat", "notes", "products")

        fun createCameraPhotoUri(context: Context): Uri {
            val dir = File(context.cacheDir, "camera_media").apply { mkdirs() }
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }

        fun createCameraVideoUri(context: Context): Uri {
            val dir = File(context.cacheDir, "camera_media").apply { mkdirs() }
            val file = File(dir, "video_${System.currentTimeMillis()}.mp4")
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }
}
