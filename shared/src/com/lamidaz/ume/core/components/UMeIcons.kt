package com.lamidaz.ume.core.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class UMeIconType {
    FEED, MESSAGES, FRIENDS, NOTIFICATIONS, PROFILE, SETTINGS,
    GOOGLE, APPLE, LOCK, EMAIL, CHECK, CHECK_CIRCLE, SEARCH,
    HEART, HEART_OUTLINE, COMMENT, SHARE,
    SUN, MOON, SYSTEM_DEVICE,
    PHOTO, CAMERA, EDIT, DELETE, CLOSE, BACK, SEND,
    REFRESH, LOGOUT, SHIELD, PERSON_ADD, PERSON_REMOVE,
    VISIBILITY, VISIBILITY_OFF, VERIFIED
}

fun UMeIconType.toImageVector(): ImageVector {
    return when (this) {
        UMeIconType.FEED -> Icons.Rounded.Home
        UMeIconType.MESSAGES -> Icons.Rounded.ChatBubble
        UMeIconType.FRIENDS -> Icons.Rounded.Group
        UMeIconType.NOTIFICATIONS -> Icons.Rounded.Notifications
        UMeIconType.PROFILE -> Icons.Rounded.Person
        UMeIconType.SETTINGS -> Icons.Rounded.Settings
        UMeIconType.GOOGLE -> Icons.Rounded.AccountCircle
        UMeIconType.APPLE -> Icons.Rounded.AutoAwesome
        UMeIconType.LOCK -> Icons.Rounded.Lock
        UMeIconType.EMAIL -> Icons.Rounded.Email
        UMeIconType.CHECK -> Icons.Rounded.Check
        UMeIconType.CHECK_CIRCLE -> Icons.Rounded.CheckCircle
        UMeIconType.SEARCH -> Icons.Rounded.Search
        UMeIconType.HEART -> Icons.Rounded.Favorite
        UMeIconType.HEART_OUTLINE -> Icons.Outlined.FavoriteBorder
        UMeIconType.COMMENT -> Icons.Outlined.ChatBubbleOutline
        UMeIconType.SHARE -> Icons.Rounded.Share
        UMeIconType.SUN -> Icons.Rounded.LightMode
        UMeIconType.MOON -> Icons.Rounded.DarkMode
        UMeIconType.SYSTEM_DEVICE -> Icons.Rounded.BrightnessAuto
        UMeIconType.PHOTO -> Icons.Rounded.PhotoLibrary
        UMeIconType.CAMERA -> Icons.Rounded.AddAPhoto
        UMeIconType.EDIT -> Icons.Rounded.Edit
        UMeIconType.DELETE -> Icons.Rounded.DeleteOutline
        UMeIconType.CLOSE -> Icons.Rounded.Close
        UMeIconType.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
        UMeIconType.SEND -> Icons.AutoMirrored.Rounded.Send
        UMeIconType.REFRESH -> Icons.Rounded.Refresh
        UMeIconType.LOGOUT -> Icons.AutoMirrored.Rounded.Logout
        UMeIconType.SHIELD -> Icons.Rounded.Shield
        UMeIconType.PERSON_ADD -> Icons.Rounded.PersonAdd
        UMeIconType.PERSON_REMOVE -> Icons.Rounded.PersonRemove
        UMeIconType.VISIBILITY -> Icons.Rounded.Visibility
        UMeIconType.VISIBILITY_OFF -> Icons.Rounded.VisibilityOff
        UMeIconType.VERIFIED -> Icons.Rounded.CheckCircle
    }
}

@Composable
fun UMeIcon(
    type: UMeIconType,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Icon(
        imageVector = type.toImageVector(),
        contentDescription = contentDescription ?: type.name.lowercase().replace('_', ' '),
        modifier = modifier.size(size),
        tint = tint
    )
}
