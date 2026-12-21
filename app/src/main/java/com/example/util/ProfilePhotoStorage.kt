package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object ProfilePhotoStorage {
    private const val FILE_NAME = "profile_photo.jpg"
    private const val MAX_DIMENSION = 512

    private fun photoFile(context: Context): File = File(context.filesDir, FILE_NAME)

    suspend fun load(context: Context): ImageBitmap? = withContext(Dispatchers.IO) {
        val file = photoFile(context)
        if (!file.exists()) return@withContext null
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }

    suspend fun saveFromUri(context: Context, uri: Uri): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotationDegrees = context.contentResolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }.getOrDefault(0f)
            } ?: 0f

            val rotated = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val res = Bitmap.createBitmap(
                    rawBitmap,
                    0,
                    0,
                    rawBitmap.width,
                    rawBitmap.height,
                    matrix,
                    true
                )
                if (res != rawBitmap) rawBitmap.recycle()
                res
            } else {
                rawBitmap
            }

            // Center-crop to square and scale down so circular avatars stay crisp and lightweight
            val cropSize = min(rotated.width, rotated.height)
            val cropX = (rotated.width - cropSize) / 2
            val cropY = (rotated.height - cropSize) / 2
            val cropped = Bitmap.createBitmap(rotated, cropX, cropY, cropSize, cropSize)
            if (cropped != rotated) rotated.recycle()

            val finalBitmap = if (cropSize > MAX_DIMENSION) {
                val scaled = Bitmap.createScaledBitmap(cropped, MAX_DIMENSION, MAX_DIMENSION, true)
                if (scaled != cropped) cropped.recycle()
                scaled
            } else {
                cropped
            }

            val file = photoFile(context)
            FileOutputStream(file).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            finalBitmap.asImageBitmap()
        }.getOrNull()
    }

    suspend fun delete(context: Context) = withContext(Dispatchers.IO) {
        val file = photoFile(context)
        if (file.exists()) {
            file.delete()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        val maxSide = max(width, height)
        if (maxSide > reqSize) {
            val half = maxSide / 2
            while (half / inSampleSize >= reqSize) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
