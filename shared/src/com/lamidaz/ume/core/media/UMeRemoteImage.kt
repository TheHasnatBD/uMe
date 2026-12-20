package com.lamidaz.ume.core.media

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object UMeImageCache {
    private const val MAX_ENTRIES = com.lamidaz.ume.core.config.AppConstants.Limits.IMAGE_CACHE_MAX_ENTRIES
    private val cache = LinkedHashMap<String, ImageBitmap>()
    private val httpClient by lazy { HttpClient() }

    fun get(url: String): ImageBitmap? = cache[url]

    fun clear() {
        cache.clear()
    }

    val cachedCount: Int
        get() = cache.size

    private fun put(url: String, bitmap: ImageBitmap) {
        if (cache.size >= MAX_ENTRIES) {
            val firstKey = cache.keys.firstOrNull()
            if (firstKey != null) cache.remove(firstKey)
        }
        cache[url] = bitmap
    }

    suspend fun load(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        get(url)?.let { return it }

        return try {
            val bytes: ByteArray = withContext(Dispatchers.Default) {
                httpClient.get(url).body()
            }
            val bitmap = withContext(Dispatchers.Default) {
                decodeImageBitmap(bytes)
            }
            if (bitmap != null) {
                put(url, bitmap)
            }
            bitmap
        } catch (_: Throwable) {
            null
        }
    }
}

@Composable
fun UMeRemoteImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    showLoadingIndicator: Boolean = true,
    dynamicAspectRatio: Boolean = false,
    minHeight: Dp = 140.dp,
    maxHeight: Dp = 460.dp,
    fallback: @Composable (() -> Unit)? = null
) {
    if (url.isNullOrBlank()) {
        fallback?.invoke()
        return
    }

    var bitmap by remember(url) { mutableStateOf(UMeImageCache.get(url)) }
    var isLoading by remember(url) { mutableStateOf(bitmap == null) }

    LaunchedEffect(url) {
        if (bitmap == null) {
            isLoading = true
            bitmap = UMeImageCache.load(url)
            isLoading = false
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        if (dynamicAspectRatio) {
            val ratio = if (currentBitmap.height > 0) {
                (currentBitmap.width.toFloat() / currentBitmap.height.toFloat()).coerceIn(0.45f, 2.5f)
            } else {
                4f / 3f
            }

            BoxWithConstraints(
                modifier = modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                val desiredHeight = maxWidth / ratio
                val imageModifier = when {
                    desiredHeight > maxHeight -> Modifier.height(maxHeight).aspectRatio(ratio)
                    desiredHeight < minHeight -> Modifier.fillMaxWidth().height(minHeight)
                    else -> Modifier.width(maxWidth).aspectRatio(ratio)
                }

                Image(
                    bitmap = currentBitmap,
                    contentDescription = contentDescription,
                    modifier = imageModifier,
                    contentScale = if (desiredHeight < minHeight) ContentScale.Crop else ContentScale.Fit
                )
            }
        } else {
            Image(
                bitmap = currentBitmap,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        }
    } else if (isLoading && showLoadingIndicator) {
        val loadingModifier = if (dynamicAspectRatio) {
            modifier.fillMaxWidth().heightIn(min = 180.dp)
        } else modifier
        Box(
            modifier = loadingModifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    } else {
        fallback?.invoke()
    }
}

@Composable
fun UMeImageViewerDialog(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            UMeRemoteImage(
                url = imageUrl,
                contentDescription = "Full photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 40.dp, end = 20.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White
                )
            }
        }
    }
}
