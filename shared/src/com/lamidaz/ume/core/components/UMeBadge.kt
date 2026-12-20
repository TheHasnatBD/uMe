package com.lamidaz.ume.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lamidaz.ume.core.theme.LocalExtendedColors

@Composable
fun UMeBadge(
    count: Int,
    modifier: Modifier = Modifier,
    badgeColor: Color = LocalExtendedColors.current.unreadBadge,
    contentColor: Color = Color.White,
    showBorder: Boolean = false
) {
    if (count <= 0) return

    val maxDisplay = com.lamidaz.ume.core.config.AppConstants.Limits.MAX_BADGE_DISPLAY
    val displayCount = if (count > maxDisplay) "${maxDisplay}+" else count.toString()

    Box(
        modifier = modifier
            .sizeIn(minWidth = 18.dp, minHeight = 18.dp)
            .clip(CircleShape)
            .then(
                if (showBorder) Modifier.border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                else Modifier
            )
            .background(badgeColor)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayCount,
            color = contentColor,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun UMeBadgedIcon(
    type: UMeIconType,
    count: Int,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        UMeIcon(
            type = type,
            tint = tint,
            size = 23.dp
        )
        if (count > 0) {
            UMeBadge(
                count = count,
                showBorder = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 9.dp, y = (-6).dp)
            )
        }
    }
}
