package com.lamidaz.ume.core.media

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Resizes and compresses image bytes (JPEG) to stay within storage budgets
 * while preserving good visual clarity.
 */
expect fun compressImage(
    bytes: ByteArray,
    maxDimension: Int = 1280,
    initialQuality: Int = 78,
    maxBytes: Int = 420 * 1024
): CompressedImage

/**
 * Applies clockwise rotation (0/90/180/270), normalized crop rectangle (in rotated space, 0f..1f),
 * downscales to fit [maxDimension], and progressively JPEG-compresses to stay under [maxBytes].
 */
expect fun transformAndCompressImage(
    bytes: ByteArray,
    rotationDegrees: Int = 0,
    cropLeft: Float = 0f,
    cropTop: Float = 0f,
    cropRight: Float = 1f,
    cropBottom: Float = 1f,
    maxDimension: Int = 1280,
    initialQuality: Int = 78,
    maxBytes: Int = 420 * 1024
): CompressedImage

/**
 * Decodes raw encoded image bytes (JPEG/PNG/WebP) into a Compose [ImageBitmap].
 */
expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?
