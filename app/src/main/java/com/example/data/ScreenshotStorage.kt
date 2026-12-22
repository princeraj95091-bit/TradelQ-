package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ProcessedScreenshot(
    val localPath: String,
    val base64Thumbnail: String?
)

object ScreenshotStorage {
    private const val MAX_DIM = 540
    private const val MAX_BASE64_CHARS = 120_000

    suspend fun saveFromUri(context: Context, uri: Uri): Result<ProcessedScreenshot> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val dir = File(appContext.filesDir, "trade_screenshots").apply {
                    if (!exists()) mkdirs()
                }
                val fileName = "trade_${UUID.randomUUID()}.jpg"
                val destFile = File(dir, fileName)

                val originalBytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to read selected image"))

                val decoded = BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size)
                    ?: return@withContext Result.failure(IllegalStateException("Unsupported image format"))

                // Save high-quality local file (capped at 1440px max dimension to save disk space)
                val localBitmap = scaleDown(decoded, 1440)
                FileOutputStream(destFile).use { out ->
                    localBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }

                // Generate compact thumbnail for Firestore sync (strictly under 120K chars)
                val thumbBitmap = scaleDown(decoded, MAX_DIM)
                val thumbBase64 = compressToBase64(thumbBitmap)

                if (localBitmap !== decoded) localBitmap.recycle()
                if (thumbBitmap !== decoded && thumbBitmap !== localBitmap) thumbBitmap.recycle()
                decoded.recycle()

                Result.success(
                    ProcessedScreenshot(
                        localPath = destFile.absolutePath,
                        base64Thumbnail = thumbBase64
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadAnalysisBitmap(localPath: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(localPath)
            if (!file.exists()) return@withContext null
            val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return@withContext null
            val scaled = scaleDown(decoded, 1280)
            if (scaled !== decoded) decoded.recycle()
            scaled
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val (newW, newH) = if (width >= height) {
            maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
        }
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun compressToBase64(bitmap: Bitmap): String? {
        var quality = 70
        while (quality >= 25) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= MAX_BASE64_CHARS) {
                return encoded
            }
            quality -= 15
        }
        return null
    }
}
