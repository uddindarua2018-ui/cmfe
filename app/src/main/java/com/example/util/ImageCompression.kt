package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

object ImageCompression {

    fun compressSelfieFile(file: File, maxBytes: Int = 150 * 1024): ByteArray {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)

        val targetWidth = 480
        var sampleSize = 1
        while (boundsOpts.outWidth / (sampleSize * 2) >= targetWidth) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: throw IllegalStateException("Could not decode captured selfie.")

        val rotated = applyExifRotation(file, decoded)
        if (rotated !== decoded) decoded.recycle()

        val scaled = if (rotated.width > targetWidth) {
            val aspect = rotated.height.toFloat() / rotated.width.toFloat()
            val targetHeight = (targetWidth * aspect).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rotated, targetWidth, targetHeight, true).also {
                if (it !== rotated) rotated.recycle()
            }
        } else {
            rotated
        }

        return try {
            var quality = 80
            var bytes = compressToJpeg(scaled, quality)
            while (bytes.size > maxBytes && quality > 25) {
                quality -= 10
                bytes = compressToJpeg(scaled, quality)
            }
            bytes
        } finally {
            scaled.recycle()
        }
    }

    private fun compressToJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private fun applyExifRotation(file: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
