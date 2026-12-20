package com.lamidaz.ume.core.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lamidaz.ume.core.media.UMeRemoteImage
import com.lamidaz.ume.core.theme.LocalExtendedColors
import kotlin.math.abs

private val AvatarGradients = listOf(
    Color(0xFF8C52FF) to Color(0xFF6B2EE6),
    Color(0xFF0D9488) to Color(0xFF0891B2),
    Color(0xFFE11D48) to Color(0xFFDB2777),
    Color(0xFFEA580C) to Color(0xFFD97706),
    Color(0xFF7C3AED) to Color(0xFF8C52FF),
    Color(0xFF059669) to Color(0xFF0D9488),
    Color(0xFF9333EA) to Color(0xFFC026D3)
)

@Composable
fun UMeAvatar(
    name: String,
    modifier: Modifier = Modifier,
    avatarUrl: String? = null,
    localBitmap: ImageBitmap? = null,
    size: Dp = 48.dp,
    isOnline: Boolean? = null,
    borderColor: Color? = null,
    borderWidth: Dp = 0.dp,
    onClick: (() -> Unit)? = null
) {
    val initials = remember(name) {
        name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { "U" }
    }

    val gradient = remember(name) {
        val idx = abs(name.hashCode()) % AvatarGradients.size
        AvatarGradients[idx]
    }

    val containerModifier = modifier
        .size(size)
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        val ringModifier = if (borderColor != null && borderWidth > 0.dp) {
            Modifier.border(borderWidth, borderColor, CircleShape)
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .then(ringModifier)
                .background(Brush.linearGradient(listOf(gradient.first, gradient.second))),
            contentAlignment = Alignment.Center
        ) {
            val fallbackInitials: @Composable () -> Unit = {
                Text(
                    text = initials,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp
                )
            }

            when {
                localBitmap != null -> {
                    Image(
                        bitmap = localBitmap,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                }
                !avatarUrl.isNullOrBlank() -> {
                    UMeRemoteImage(
                        url = avatarUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        showLoadingIndicator = false,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        fallback = fallbackInitials
                    )
                }
                else -> fallbackInitials()
            }
        }

        if (isOnline != null) {
            val statusColor = if (isOnline) {
                LocalExtendedColors.current.onlineStatus
            } else {
                LocalExtendedColors.current.offlineStatus
            }
            val indicatorSize = (size * 0.27f).coerceIn(10.dp, 20.dp)
            Box(
                modifier = Modifier
                    .size(indicatorSize)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(statusColor)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}
