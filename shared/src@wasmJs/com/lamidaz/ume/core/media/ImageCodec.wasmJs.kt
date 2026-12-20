package com.lamidaz.ume.core.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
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
        val source = SkiaImage.makeFromEncoded(bytes)
        val normRot = ((rotationDegrees % 360) + 360) % 360

        // 1. Rotate into an intermediate image if needed
        val rotated = if (normRot != 0) {
            val swap = normRot == 90 || normRot == 270
            val rotW = if (swap) source.height else source.width
            val rotH = if (swap) source.width else source.height
            val rotSurface = Surface.makeRasterN32Premul(max(1, rotW), max(1, rotH))
            val c = rotSurface.canvas
            c.clear(0xFFFFFFFF.toInt())
            c.save()
            when (normRot) {
                90 -> {
                    c.translate(rotW.toFloat(), 0f)
                    c.rotate(90f)
                }
                180 -> {
                    c.translate(rotW.toFloat(), rotH.toFloat())
                    c.rotate(180f)
                }
                270 -> {
                    c.translate(0f, rotH.toFloat())
                    c.rotate(270f)
                }
            }
            c.drawImage(source, 0f, 0f)
            c.restore()
            rotSurface.makeImageSnapshot()
        } else {
            source
        }

        // 2. Compute crop rect in rotated pixel coordinates
        val cLeft = cropLeft.coerceIn(0f, 0.95f)
        val cTop = cropTop.coerceIn(0f, 0.95f)
        val cRight = cropRight.coerceIn(cLeft + 0.05f, 1f)
        val cBottom = cropBottom.coerceIn(cTop + 0.05f, 1f)

        val srcX = cLeft * rotated.width
        val srcY = cTop * rotated.height
        val cropW = max(1f, (cRight - cLeft) * rotated.width)
        val cropH = max(1f, (cBottom - cTop) * rotated.height)

        // 3. Scale down to fit maxDimension, stepping smaller if needed to hit maxBytes
        var currentMaxDim = maxDimension.coerceAtLeast(320)
        var bestBytes = bytes
        var bestW = cropW.roundToInt()
        var bestH = cropH.roundToInt()

        for (attempt in 0..3) {
            val largest = max(cropW, cropH)
            val scale = if (largest > currentMaxDim) currentMaxDim / largest else 1f
            val targetW = max(1, (cropW * scale).roundToInt())
            val targetH = max(1, (cropH * scale).roundToInt())

            val outSurface = Surface.makeRasterN32Premul(targetW, targetH)
            val canvas = outSurface.canvas
            canvas.clear(0xFFFFFFFF.toInt())
            val srcRect = Rect.makeXYWH(srcX, srcY, cropW, cropH)
            val dstRect = Rect.makeWH(targetW.toFloat(), targetH.toFloat())
            val paint = Paint().apply { isAntiAlias = true }
            canvas.drawImageRect(rotated, srcRect, dstRect, SamplingMode.LINEAR, paint, true)
            val snapshot = outSurface.makeImageSnapshot()

            var quality = initialQuality.coerceIn(40, 92)
            var encoded = snapshot.encodeToData(EncodedImageFormat.JPEG, quality)?.bytes

            while (encoded != null && encoded.size > maxBytes && quality > 42) {
                quality = max(40, quality - 10)
                encoded = snapshot.encodeToData(EncodedImageFormat.JPEG, quality)?.bytes
            }

            if (encoded != null && (attempt == 0 || encoded.size < bestBytes.size)) {
                bestBytes = encoded
                bestW = targetW
                bestH = targetH
            }

            if (encoded != null && encoded.size <= maxBytes) break
            currentMaxDim = max(320, (currentMaxDim * 0.78f).roundToInt())
        }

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

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
    return try {
        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
    } catch (_: Throwable) {
        null
    }
}
