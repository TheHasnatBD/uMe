package com.lamidaz.ume.core.media

import androidx.compose.runtime.Composable

/**
 * Returns a launcher lambda that opens the platform's native photo picker
 * and delivers the selected image (or null if canceled).
 */
@Composable
expect fun rememberImagePicker(
    onImagePicked: (PickedImage?) -> Unit
): () -> Unit
