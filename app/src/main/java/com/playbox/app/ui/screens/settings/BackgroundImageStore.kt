package com.playbox.app.ui.screens.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Stores the cropped background inside the app's private files directory.
 * A unique filename per save means the Compose backdrop reloads automatically.
 */
internal object BackgroundImageStore {
    const val OUTPUT_WIDTH = 1080
    const val OUTPUT_HEIGHT = 1920
    private const val DIR_NAME = "backgrounds"
    private const val MAX_DECODE_DIMENSION = 2048

    fun decodeFile(path: String): Bitmap? = runCatching {
        if (path.isBlank()) return@runCatching null
        val file = File(path)
        if (!file.isFile) return@runCatching null
        BitmapFactory.decodeFile(path)
    }.getOrNull()

    fun decodeUri(context: Context, uri: Uri): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_DIMENSION)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return@runCatching null

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        rotateForOrientation(decoded, orientation)
    }.getOrNull()

    suspend fun save(context: Context, bitmap: Bitmap, previousPath: String?): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
                val target = File(dir, "background_${System.currentTimeMillis()}.jpg")
                val temp = File(dir, "background_${System.currentTimeMillis()}.tmp")
                FileOutputStream(temp).use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                        "Unable to encode background"
                    }
                    output.flush()
                }
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                if (!previousPath.isNullOrBlank() && previousPath != target.absolutePath) {
                    File(previousPath).takeIf { it.isFile }?.delete()
                }
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.startsWith("background_") && file.absolutePath != target.absolutePath) {
                        file.delete()
                    }
                }
                target.absolutePath
            }.getOrNull()
        }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).takeIf { it.isFile }?.delete() }
    }

    fun cropAndScale(bitmap: Bitmap, frameWidth: Float, frameHeight: Float, zoom: Float, offsetX: Float, offsetY: Float): Bitmap? {
        return runCatching {
            val rect = BackgroundCropMath.sourceRect(
                frameWidth = frameWidth,
                frameHeight = frameHeight,
                imageWidth = bitmap.width,
                imageHeight = bitmap.height,
                zoom = zoom,
                offsetX = offsetX,
                offsetY = offsetY,
            )
            val cropped = Bitmap.createBitmap(bitmap, rect.left, rect.top, rect.width, rect.height)
            val scaled = Bitmap.createScaledBitmap(cropped, OUTPUT_WIDTH, OUTPUT_HEIGHT, true)
            // Android may return the source bitmap when size/config already match; always
            // hand the dialog an independent result so recycling the source is safe.
            val result = if (scaled === bitmap || scaled === cropped) {
                scaled.copy(Bitmap.Config.ARGB_8888, false) ?: scaled
            } else {
                scaled
            }
            if (cropped !== bitmap && cropped !== result) cropped.recycle()
            if (scaled !== cropped && scaled !== bitmap && scaled !== result) scaled.recycle()
            result
        }.getOrNull()
    }

    private fun sampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sample = 1
        while (width / sample > maxDimension || height / sample > maxDimension) {
            sample *= 2
        }
        return sample
    }

    private fun rotateForOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }
}
