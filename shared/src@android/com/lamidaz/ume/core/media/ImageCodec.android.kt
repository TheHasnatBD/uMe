package com.lamidaz.ume.core.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

actual fun compressImage(
    bytes: ByteArray,
    maxDimension: Int,
    initialQuality: Int,
    maxBytes: Int
): CompressedImage = transformAndCompressImage(
    bytes = bytes,
    rotationDegrees = 0,
    cropLeft = 0f,
    cropTop = 0f,
    cropRight = 1f,
    cropBottom = 1f,
    maxDimension = maxDimension,
    initialQuality = initialQuality,
    maxBytes = maxBytes
)

actual fun transformAndCompressImage(
    bytes: ByteArray,
    rotationDegrees: Int,
    cropLeft: Float,
    cropTop: Float,
    cropRight: Float,
    cropBottom: Float,
    maxDimension: Int,
    initialQuality: Int,
    maxBytes: Int
): CompressedImage {
    val originalSize = bytes.size
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) {
            return CompressedImage(bytes = bytes, originalSizeBytes = originalSize, compressedSizeBytes = originalSize)
        }

        var sampleSize = 1
        while (max(srcW / sampleSize, srcH / sampleSize) > maxDimension * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return CompressedImage(bytes = bytes, originalSizeBytes = originalSize, compressedSizeBytes = originalSize)

        // Apply EXIF rotation + user rotation
        val totalRotation = (readExifRotation(bytes) + ((rotationDegrees % 360) + 360) % 360) % 360f
        if (totalRotation != 0f) {
            val matrix = Matrix().apply { postRotate(totalRotation) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) {
                bitmap.recycle()
                bitmap = rotated
            }
        }

        // Apply normalized crop rect in rotated space
        val cLeft = cropLeft.coerceIn(0f, 0.95f)
        val cTop = cropTop.coerceIn(0f, 0.95f)
        val cRight = cropRight.coerceIn(cLeft + 0.05f, 1f)
        val cBottom = cropBottom.coerceIn(cTop + 0.05f, 1f)

        if (cLeft > 0.001f || cTop > 0.001f || cRight < 0.999f || cBottom < 0.999f) {
            val x = (cLeft * bitmap.width).roundToInt().coerceIn(0, bitmap.width - 1)
            val y = (cTop * bitmap.height).roundToInt().coerceIn(0, bitmap.height - 1)
            val w = ((cRight - cLeft) * bitmap.width).roundToInt().coerceIn(1, bitmap.width - x)
            val h = ((cBottom - cTop) * bitmap.height).roundToInt().coerceIn(1, bitmap.height - y)
            val cropped = Bitmap.createBitmap(bitmap, x, y, w, h)
            if (cropped !== bitmap) {
                bitmap.recycle()
                bitmap = cropped
            }
        }

        // Scale down to fit maxDimension and progressively compress to fit maxBytes
        var currentMaxDim = maxDimension.coerceAtLeast(320)
        var bestBytes = bytes
        var bestW = bitmap.width
        var bestH = bitmap.height

        for (attempt in 0..3) {
            val largestSide = max(bitmap.width, bitmap.height)
            val working = if (largestSide > currentMaxDim) {
                val scale = currentMaxDim.toFloat() / largestSide.toFloat()
                val targetW = max(1, (bitmap.width * scale).roundToInt())
                val targetH = max(1, (bitmap.height * scale).roundToInt())
                Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
            } else {
                bitmap
            }

            var quality = initialQuality.coerceIn(42, 92)
            val output = ByteArrayOutputStream()
            working.compress(Bitmap.CompressFormat.JPEG, quality, output)
            var resultBytes = output.toByteArray()

            while (resultBytes.size > maxBytes && quality > 42) {
                quality = max(40, quality - 10)
                output.reset()
                working.compress(Bitmap.CompressFormat.JPEG, quality, output)
                resultBytes = output.toByteArray()
            }

            if (attempt == 0 || resultBytes.size < bestBytes.size) {
                bestBytes = resultBytes
                bestW = working.width
                bestH = working.height
            }

            if (working !== bitmap) working.recycle()
            if (resultBytes.size <= maxBytes) break
            currentMaxDim = max(320, (currentMaxDim * 0.78f).roundToInt())
        }

        bitmap.recycle()

        CompressedImage(
            bytes = bestBytes,
            mimeType = "image/jpeg",
            width = bestW,
            height = bestH,
            originalSizeBytes = originalSize,
            compressedSizeBytes = bestBytes.size
        )
    } catch (_: Throwable) {
        CompressedImage(bytes = bytes, originalSizeBytes = originalSize, compressedSizeBytes = originalSize)
    }
}

private fun readExifRotation(bytes: ByteArray): Float {
    return try {
        val exif = ExifInterface(ByteArrayInputStream(bytes))
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: Throwable) {
        0f
    }
}

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
    return try {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}
