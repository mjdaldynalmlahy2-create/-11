package com.example.core.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.core.database.AttachmentEntity
import com.example.core.database.AttachmentUploadState
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object AttachmentManager {

    /**
     * Compresses an image from URI into app internal storage:
     * - Applies EXIF orientation, strips location/EXIF metadata (via re-encoding fresh Bitmap)
     * - Caps longest side to 1600px
     * - Compresses JPEG at 85% (stepping down if needed to target <= 400KB)
     * - Creates a 256px thumbnail for lists
     */
    fun saveCompressedImageFromUri(
        context: Context,
        uri: Uri,
        expenseId: String,
        ownerType: String = "EXPENSE",
        ownerId: String = expenseId
    ): AttachmentEntity? {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val attId = UuidGenerator.nextId("ATT")
        val tempFile = File(context.cacheDir, "raw_$attId.tmp")

        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return null

            val exifRotation = readExifRotation(tempFile)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, options)

            val maxRaw = max(options.outWidth, options.outHeight).coerceAtLeast(1)
            val sampleSize = if (maxRaw > 1600) {
                var s = 1
                while (maxRaw / s > 3200) s *= 2
                s
            } else 1

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts) ?: return null
            val oriented = rotateIfNeeded(decoded, exifRotation)
            val scaled = scaleToMaxDimension(oriented, 1600)

            var quality = 85
            var jpegBytes: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                jpegBytes = baos.toByteArray()
                quality -= 10
            } while (jpegBytes.size > 400 * 1024 && quality >= 45)

            val mainFile = File(dir, "$attId.jpg")
            FileOutputStream(mainFile).use { it.write(jpegBytes) }

            val thumbBitmap = scaleToMaxDimension(scaled, 256)
            val thumbFile = File(dir, "${attId}_thumb.jpg")
            FileOutputStream(thumbFile).use { thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }

            val finalW = scaled.width
            val finalH = scaled.height
            if (thumbBitmap !== scaled) thumbBitmap.recycle()
            if (scaled !== oriented) scaled.recycle()
            if (oriented !== decoded) oriented.recycle()
            decoded.recycle()

            AttachmentEntity(
                id = attId,
                expenseId = expenseId,
                ownerType = ownerType,
                ownerId = ownerId,
                localPath = mainFile.absolutePath,
                thumbPath = thumbFile.absolutePath,
                sizeBytes = jpegBytes.size.toLong(),
                width = finalW,
                height = finalH,
                uploadState = AttachmentUploadState.PENDING,
                createdAt = System.currentTimeMillis()
            )
        } catch (_: Exception) {
            null
        } finally {
            tempFile.delete()
        }
    }

    fun cropAndOverwrite(attachment: AttachmentEntity, leftFrac: Float, topFrac: Float, rightFrac: Float, bottomFrac: Float): AttachmentEntity? {
        return try {
            val file = File(attachment.localPath)
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val x = (leftFrac.coerceIn(0f, 0.9f) * bmp.width).roundToInt()
            val y = (topFrac.coerceIn(0f, 0.9f) * bmp.height).roundToInt()
            val w = ((rightFrac.coerceIn(leftFrac + 0.1f, 1f) - leftFrac) * bmp.width).roundToInt().coerceAtLeast(32).coerceAtMost(bmp.width - x)
            val h = ((bottomFrac.coerceIn(topFrac + 0.1f, 1f) - topFrac) * bmp.height).roundToInt().coerceAtLeast(32).coerceAtMost(bmp.height - y)
            val cropped = Bitmap.createBitmap(bmp, x, y, w, h)
            val scaled = scaleToMaxDimension(cropped, 1600)
            FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            val thumb = scaleToMaxDimension(scaled, 256)
            FileOutputStream(File(attachment.thumbPath)).use { thumb.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            val out = attachment.copy(sizeBytes = file.length(), width = scaled.width, height = scaled.height)
            thumb.recycle()
            if (scaled !== cropped) scaled.recycle()
            cropped.recycle()
            bmp.recycle()
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotation(file: File): Int {
        return try {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun rotateIfNeeded(bmp: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bmp
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    private fun scaleToMaxDimension(bmp: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bmp.width, bmp.height)
        if (longest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (bmp.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true)
    }
}
