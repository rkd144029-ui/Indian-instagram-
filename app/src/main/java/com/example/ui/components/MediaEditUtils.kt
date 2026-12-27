package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

enum class CropAspectPreset(val id: String, val label: String, val ratio: Float?) {
    ORIGINAL("original", "Original", null),
    SQUARE("square", "1:1", 1f),
    PORTRAIT("portrait", "4:5", 4f / 5f),
    LANDSCAPE("landscape", "16:9", 16f / 9f)
}

/**
 * Pure helper computing a centered crop rectangle (x, y, width, height) inside a source bitmap
 * of size [srcWidth] x [srcHeight] for target aspect [targetRatio] (width / height).
 */
fun computeCenterCropRect(srcWidth: Int, srcHeight: Int, targetRatio: Float?): IntArray {
    if (srcWidth <= 0 || srcHeight <= 0 || targetRatio == null || targetRatio <= 0f) {
        return intArrayOf(0, 0, srcWidth.coerceAtLeast(1), srcHeight.coerceAtLeast(1))
    }
    val srcRatio = srcWidth.toFloat() / srcHeight.toFloat()
    return if (srcRatio > targetRatio) {
        val newW = (srcHeight * targetRatio).roundToInt().coerceIn(1, srcWidth)
        val x = ((srcWidth - newW) / 2).coerceAtLeast(0)
        intArrayOf(x, 0, newW, srcHeight)
    } else {
        val newH = (srcWidth / targetRatio).roundToInt().coerceIn(1, srcHeight)
        val y = ((srcHeight - newH) / 2).coerceAtLeast(0)
        intArrayOf(0, y, srcWidth, newH)
    }
}

/**
 * Applies a real center crop and optional color filter preset to a local image URI,
 * writing a compressed JPEG to cacheDir ready for Firebase Storage upload.
 * Returns null if decoding fails (caller falls back safely to original URI).
 */
suspend fun renderEditedPhotoToCache(
    context: Context,
    sourceUri: Uri,
    cropPreset: CropAspectPreset,
    effectId: String,
    maxDimensionPx: Int = 1440
): Uri? = withContext(Dispatchers.IO) {
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return@withContext null

        var sample = 1
        while ((rawW / sample) > maxDimensionPx * 2 || (rawH / sample) > maxDimensionPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, opts)
        } ?: return@withContext null

        val crop = computeCenterCropRect(decoded.width, decoded.height, cropPreset.ratio)
        val cropped = Bitmap.createBitmap(decoded, crop[0], crop[1], crop[2], crop[3])
        if (cropped !== decoded) decoded.recycle()

        // Scale down gently if still larger than maxDimensionPx
        val longest = maxOf(cropped.width, cropped.height)
        val scaled = if (longest > maxDimensionPx) {
            val scale = maxDimensionPx.toFloat() / longest.toFloat()
            val tw = (cropped.width * scale).roundToInt().coerceAtLeast(1)
            val th = (cropped.height * scale).roundToInt().coerceAtLeast(1)
            val s = Bitmap.createScaledBitmap(cropped, tw, th, true)
            if (s !== cropped) cropped.recycle()
            s
        } else {
            cropped
        }

        // Apply real color filter / tint overlay matching StoryEffectPresets
        val output = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val androidMatrix = when (effectId.lowercase()) {
            "mono" -> AndroidColorMatrix().apply { setSaturation(0f) }
            "vivid" -> AndroidColorMatrix().apply { setSaturation(1.45f) }
            "vintage" -> AndroidColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            else -> null
        }
        if (androidMatrix != null) {
            paint.colorFilter = ColorMatrixColorFilter(androidMatrix)
        }
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        scaled.recycle()

        val tintColor = when (effectId.lowercase()) {
            "warm" -> android.graphics.Color.argb(50, 255, 140, 66)
            "cool" -> android.graphics.Color.argb(50, 56, 189, 248)
            else -> null
        }
        if (tintColor != null) {
            canvas.drawColor(tintColor)
        }

        val dir = File(context.cacheDir, "edited_media").apply { mkdirs() }
        val outFile = File(dir, "edit_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            output.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }
        output.recycle()
        Uri.fromFile(outFile)
    } catch (_: Throwable) {
        null
    }
}
