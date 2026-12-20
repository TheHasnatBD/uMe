package com.lamidaz.ume.core.media

import com.lamidaz.ume.core.config.AppConstants
import kotlin.math.roundToInt

data class PickedImage(
    val bytes: ByteArray,
    val fileName: String = "photo.jpg",
    val mimeType: String = "image/jpeg",
    val originalSizeBytes: Int = bytes.size
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PickedImage) return false
        return fileName == other.fileName &&
            mimeType == other.mimeType &&
            originalSizeBytes == other.originalSizeBytes &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + originalSizeBytes
        return result
    }
}

data class CompressedImage(
    val bytes: ByteArray,
    val mimeType: String = "image/jpeg",
    val width: Int = 0,
    val height: Int = 0,
    val originalSizeBytes: Int = bytes.size,
    val compressedSizeBytes: Int = bytes.size
) {
    val savingsPercent: Int
        get() {
            if (originalSizeBytes <= 0 || compressedSizeBytes >= originalSizeBytes) return 0
            return (((originalSizeBytes - compressedSizeBytes).toDouble() / originalSizeBytes) * 100.0)
                .roundToInt()
                .coerceIn(0, 99)
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CompressedImage) return false
        return mimeType == other.mimeType &&
            width == other.width &&
            height == other.height &&
            originalSizeBytes == other.originalSizeBytes &&
            compressedSizeBytes == other.compressedSizeBytes &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + originalSizeBytes
        result = 31 * result + compressedSizeBytes
        return result
    }
}

enum class MediaUploadTarget(
    val folder: String,
    val filePrefix: String,
    val maxDimension: Int,
    val initialQuality: Int,
    val maxBytes: Int
) {
    AVATAR(
        folder = AppConstants.Storage.FOLDER_AVATARS,
        filePrefix = "avatar",
        maxDimension = AppConstants.MediaDefaults.AVATAR_MAX_DIMENSION,
        initialQuality = AppConstants.MediaDefaults.AVATAR_INITIAL_QUALITY,
        maxBytes = AppConstants.MediaDefaults.AVATAR_MAX_BYTES
    ),
    POST(
        folder = AppConstants.Storage.FOLDER_POSTS,
        filePrefix = "post",
        maxDimension = AppConstants.MediaDefaults.POST_MAX_DIMENSION,
        initialQuality = AppConstants.MediaDefaults.POST_INITIAL_QUALITY,
        maxBytes = AppConstants.MediaDefaults.POST_MAX_BYTES
    ),
    MESSAGE(
        folder = AppConstants.Storage.FOLDER_MESSAGES,
        filePrefix = "msg",
        maxDimension = AppConstants.MediaDefaults.MESSAGE_MAX_DIMENSION,
        initialQuality = AppConstants.MediaDefaults.MESSAGE_INITIAL_QUALITY,
        maxBytes = AppConstants.MediaDefaults.MESSAGE_MAX_BYTES
    )
}

fun formatFileSize(bytes: Int): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.roundToInt()} KB"
    val mb = kb / 1024.0
    val tenths = (mb * 10.0).roundToInt() / 10.0
    return "$tenths MB"
}
