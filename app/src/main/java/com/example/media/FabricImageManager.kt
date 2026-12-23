package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "FabricImageManager"
private const val CAMERA_DIR = "camera_photos"
private const val SAVED_IMAGES_DIR = "tailor_images"
private const val MAX_AI_IMAGE_EDGE = 1024

object FabricImageManager {

    fun createCameraPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
        val photoFile = File(dir, "fabric_${System.currentTimeMillis()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, photoFile)
    }

    suspend fun loadScaledBitmap(
        context: Context,
        uri: Uri,
        rotationDegrees: Float = 0f,
        maxEdgePx: Int = MAX_AI_IMAGE_EDGE
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val largest = max(width, height)
                    if (largest > maxEdgePx) {
                        val scale = maxEdgePx.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (width * scale).roundToInt().coerceAtLeast(1),
                            (height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val decoded = MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                scaleDownIfNeeded(decoded, maxEdgePx)
            }

            val softBitmap = if (rawBitmap.config == Bitmap.Config.HARDWARE) {
                rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                rawBitmap
            }

            val normalizedRotation = ((rotationDegrees % 360f) + 360f) % 360f
            if (normalizedRotation != 0f) {
                val matrix = Matrix().apply { postRotate(normalizedRotation) }
                Bitmap.createBitmap(
                    softBitmap,
                    0,
                    0,
                    softBitmap.width,
                    softBitmap.height,
                    matrix,
                    true
                )
            } else {
                softBitmap
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap from uri: $uri", e)
            null
        }
    }

    suspend fun saveBitmapToInternalStorage(
        context: Context,
        bitmap: Bitmap,
        prefix: String
    ): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, SAVED_IMAGES_DIR).apply { mkdirs() }
            val file = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.flush()
            }
            file.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save image to internal storage", e)
            null
        }
    }

    fun deleteStoredImage(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete stored image: $path", e)
        }
    }

    fun loadBitmapFromFile(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        return try {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load saved image from $path", e)
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdgePx: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxEdgePx) return bitmap
        val scale = maxEdgePx.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    }
}
