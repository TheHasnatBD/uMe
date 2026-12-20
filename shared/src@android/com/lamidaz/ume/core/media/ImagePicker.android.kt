package com.lamidaz.ume.core.media

import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberImagePicker(
    onImagePicked: (PickedImage?) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentCallback by rememberUpdatedState(onImagePicked)

    fun handleUri(uri: Uri?) {
        if (uri == null) {
            currentCallback(null)
            return
        }
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                try {
                    val resolver = context.contentResolver
                    val mimeType = resolver.getType(uri) ?: "image/jpeg"
                    var fileName = "photo.jpg"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
                        }
                    }
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty()) {
                        PickedImage(
                            bytes = bytes,
                            fileName = fileName,
                            mimeType = mimeType,
                            originalSizeBytes = bytes.size
                        )
                    } else null
                } catch (_: Throwable) {
                    null
                }
            }
            currentCallback(picked)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = ::handleUri
    )

    val fallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = ::handleUri
    )

    return {
        try {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: ActivityNotFoundException) {
            try {
                fallbackLauncher.launch("image/*")
            } catch (_: Throwable) {
                currentCallback(null)
            }
        } catch (_: Throwable) {
            try {
                fallbackLauncher.launch("image/*")
            } catch (_: Throwable) {
                currentCallback(null)
            }
        }
    }
}
