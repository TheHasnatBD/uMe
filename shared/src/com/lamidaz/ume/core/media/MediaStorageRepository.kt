package com.lamidaz.ume.core.media

import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

object MediaStorageRepository {
    private const val BUCKET_NAME = AppConstants.Storage.MEDIA_BUCKET

    @OptIn(ExperimentalTime::class)
    suspend fun uploadImage(
        compressed: CompressedImage,
        target: MediaUploadTarget
    ): AppResult<String, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Network.NoConnection)

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        val timestamp = Clock.System.now().toEpochMilliseconds()
        val ext = when (compressed.mimeType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val contentType = when (ext) {
            "png" -> ContentType.Image.PNG
            "webp" -> ContentType("image", "webp")
            else -> ContentType.Image.JPEG
        }
        val objectPath = "${target.folder}/${currentUser.id}/${target.filePrefix}_${timestamp}.$ext"

        return try {
            val bucket = client.storage.from(BUCKET_NAME)
            bucket.upload(path = objectPath, data = compressed.bytes) {
                upsert = true
                this.contentType = contentType
            }
            val publicUrl = bucket.publicUrl(objectPath)
            AppResult.Success(publicUrl)
        } catch (e: Throwable) {
            val raw = e.message.orEmpty()
            val friendly = when {
                raw.contains("Bucket not found", ignoreCase = true) ->
                    "Photo storage is being set up. Please try again shortly."
                raw.contains("row-level security", ignoreCase = true) || raw.contains("Unauthorized", ignoreCase = true) ->
                    "You don't have permission to upload right now. Please sign in again."
                raw.contains("Payload too large", ignoreCase = true) ->
                    "This photo is too large. Please try a smaller photo."
                else -> "Couldn't upload photo. Please check your connection and try again."
            }
            AppResult.Error(AppError.Generic(friendly, e))
        }
    }
}
