package com.lamidaz.ume.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeBadge
import com.lamidaz.ume.core.components.UMeBadgedIcon
import com.lamidaz.ume.core.components.UMeIconType
import com.lamidaz.ume.core.data.AppBadgeCounts

private fun badgeCountFor(screen: Screen, counts: AppBadgeCounts): Int {
    return when (screen) {
        is Screen.Messages -> counts.unreadMessages
        is Screen.Friends -> counts.pendingFriendRequests
        is Screen.Notifications -> counts.unreadNotifications
        else -> 0
    }
}

private fun iconTypeFor(screen: Screen): UMeIconType {
    return when (screen) {
        is Screen.Feed -> UMeIconType.FEED
        is Screen.Messages -> UMeIconType.MESSAGES
        is Screen.Friends -> UMeIconType.FRIENDS
        is Screen.Notifications -> UMeIconType.NOTIFICATIONS
        is Screen.Profile, is Screen.EditProfile, is Screen.UserProfile -> UMeIconType.PROFILE
        is Screen.Settings -> UMeIconType.SETTINGS
    }
}

@Composable
fun UMeBottomNavigationBar(
    currentScreen: Screen,
    badgeCounts: AppBadgeCounts,
    onScreenSelected: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            thickness = 1.dp
        )
        NavigationBar(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Screen.compactNavigationItems.forEach { screen ->
                val selected = currentScreen == screen ||
                    (screen is Screen.Profile && currentScreen is Screen.EditProfile)
                val badge = badgeCountFor(screen, badgeCounts)

                NavigationBarItem(
                    selected = selected,
                    onClick = { onScreenSelected(screen) },
                    icon = {
                        UMeBadgedIcon(
                            type = iconTypeFor(screen),
                            count = badge,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    label = {
                        Text(
                            text = screen.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }
    }
}

@Composable
fun UMeNavigationRail(
    currentScreen: Screen,
    badgeCounts: AppBadgeCounts,
    onScreenSelected: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Screen.navigationItems.forEach { screen ->
                val selected = currentScreen == screen ||
                    (screen is Screen.Profile && currentScreen is Screen.EditProfile)
                val badge = badgeCountFor(screen, badgeCounts)

                NavigationRailItem(
                    selected = selected,
                    onClick = { onScreenSelected(screen) },
                    icon = {
                        UMeBadgedIcon(
                            type = iconTypeFor(screen),
                            count = badge,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    label = {
                        Text(
                            text = screen.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }
        VerticalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            thickness = 1.dp
        )
    }
}

@Composable
fun UMeNavigationDrawer(
    currentScreen: Screen,
    badgeCounts: AppBadgeCounts,
    onScreenSelected: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxHeight()) {
        Surface(
            modifier = Modifier
                .width(252.dp)
                .fillMaxHeight(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Screen.navigationItems.forEach { screen ->
                    val selected = currentScreen == screen ||
                        (screen is Screen.Profile && currentScreen is Screen.EditProfile)
                    val badge = badgeCountFor(screen, badgeCounts)

                    val backgroundColor = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    }
                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(backgroundColor)
                            .clickable { onScreenSelected(screen) }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UMeBadgedIcon(
                                type = iconTypeFor(screen),
                                count = 0,
                                tint = contentColor
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = screen.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (badge > 0) {
                            UMeBadge(count = badge)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
        VerticalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            thickness = 1.dp
        )
    }
}
