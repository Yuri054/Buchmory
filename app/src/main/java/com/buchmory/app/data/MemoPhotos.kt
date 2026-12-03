package com.buchmory.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Photos of book pages attached to memos and quotes. */
object MemoPhotos {
    /** Longest side of a stored photo: sharp enough to read a page, small enough to back up. */
    private const val MAX_SIDE = 2400

    fun dir(context: Context) = File(context.filesDir, "memo_photos").apply { mkdirs() }

    /** A file and content URI the camera app can write a new photo to. */
    fun newCaptureTarget(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "page-${System.currentTimeMillis()}.jpg")
        return file to FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
    }

    /**
     * Copies a photo into app storage, upright and scaled down, and returns its path.
     * [source] is a camera capture or a picture chosen from the gallery.
     */
    suspend fun import(context: Context, source: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IOException("Can't open the photo")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("That isn't a photo")

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IOException("Can't read the photo")

        val rotation = runCatching {
            resolver.openInputStream(source)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        val longest = maxOf(decoded.width, decoded.height)
        val scale = if (longest > MAX_SIDE) MAX_SIDE.toFloat() / longest else 1f
        val matrix = Matrix().apply {
            if (scale != 1f) postScale(scale, scale)
            if (rotation != 0f) postRotate(rotation)
        }
        val upright = if (matrix.isIdentity) decoded
        else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        val target = File(dir(context), "page-${UUID.randomUUID()}.jpg")
        target.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        if (upright !== decoded) upright.recycle()
        decoded.recycle()
        target.absolutePath
    }

    suspend fun delete(path: String) = withContext(Dispatchers.IO) { File(path).delete() }

    /** Removes camera captures that have already been imported or abandoned. */
    fun clearCaptures(context: Context) {
        File(context.cacheDir, "camera").deleteRecursively()
    }
}
