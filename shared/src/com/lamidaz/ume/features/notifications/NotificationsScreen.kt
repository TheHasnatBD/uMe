package com.lamidaz.ume.features.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lamidaz.ume.core.components.UMeButton
import com.lamidaz.ume.core.components.UMeButtonVariant
import com.lamidaz.ume.core.components.UMeCard
import com.lamidaz.ume.core.components.UMeContextMenuAction
import com.lamidaz.ume.core.components.UMeContextMenuBox
import com.lamidaz.ume.core.components.UMeIcon
import com.lamidaz.ume.core.components.UMeIconType
import com.lamidaz.ume.core.components.UMeLazyScrollContainer
import com.lamidaz.ume.features.notifications.domain.model.Notification
import com.lamidaz.ume.features.notifications.domain.model.NotificationPreferences
import com.lamidaz.ume.features.notifications.domain.model.NotificationType
import com.lamidaz.ume.features.notifications.presentation.NotificationsViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun NotificationsScreen(
    onOpenProfile: (String) -> Unit = {},
    onOpenFriendsRequests: () -> Unit = {},
    onUnreadChanged: () -> Unit = {},
    viewModel: NotificationsViewModel = koinViewModel(
        parameters = { parametersOf(onUnreadChanged) }
    ),
    modifier: Modifier = Modifier
) {
    val notifications by viewModel.notifications.collectAsState()
    val preferences by viewModel.preferences.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    var showPrefsDialog by remember { mutableStateOf(false) }
    var pendingDeleteNotification by remember { mutableStateOf<Notification?>(null) }

    if (pendingDeleteNotification != null) {
        val target = pendingDeleteNotification!!
        com.lamidaz.ume.core.components.UMeConfirmDialog(
            title = "Delete Notification?",
            message = "Remove this notification from your list?",
            confirmText = "Delete",
            cancelText = "Cancel",
            isDestructive = true,
            onConfirm = { viewModel.deleteNotification(target.id) },
            onDismiss = { pendingDeleteNotification = null }
        )
    }

    if (showPrefsDialog) {
        NotificationPreferencesDialog(
            preferences = preferences,
            onSavePreferences = { newPrefs -> viewModel.updatePreferences(newPrefs) },
            onDismiss = { showPrefsDialog = false }
        )
    }

    val unreadCount = notifications.count { !it.isRead }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (unreadCount > 0) {
                    Text(
                        text = "$unreadCount unread",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (unreadCount > 0) {
                    UMeButton(
                        text = "Mark all read",
                        onClick = { viewModel.markAllAsRead() },
                        variant = UMeButtonVariant.TEXT,
                        modifier = Modifier.height(36.dp)
                    )
                }
                IconButton(onClick = { showPrefsDialog = true }) {
                    UMeIcon(
                        type = UMeIconType.SETTINGS,
                        size = 20.dp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        contentDescription = "Notification settings"
                    )
                }
                IconButton(onClick = { viewModel.loadNotifications() }, enabled = !isLoading) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        UMeIcon(
                            type = UMeIconType.REFRESH,
                            size = 20.dp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = "Refresh"
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (notifications.isEmpty() && !isLoading) {
            UMeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UMeIcon(
                        type = UMeIconType.NOTIFICATIONS,
                        size = 40.dp,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "You're all caught up!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Likes, comments, and friend requests will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val listState = rememberLazyListState()
            UMeLazyScrollContainer(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications, key = { it.id }) { item ->
                        val openAction = {
                            viewModel.markAsRead(item.id)
                            when (item.type) {
                                NotificationType.FRIEND_REQUEST -> {
                                    if (!item.actorId.isNullOrBlank()) {
                                        onOpenProfile(item.actorId)
                                    } else {
                                        onOpenFriendsRequests()
                                    }
                                }
                                else -> {
                                    if (!item.actorId.isNullOrBlank()) {
                                        onOpenProfile(item.actorId)
                                    }
                                }
                            }
                        }
                        val menuActions = remember(item.id, item.isRead, item.actorId) {
                            buildList {
                                if (!item.isRead) {
                                    add(UMeContextMenuAction("Mark as Read", UMeIconType.CHECK) { viewModel.markAsRead(item.id) })
                                }
                                if (!item.actorId.isNullOrBlank()) {
                                    add(UMeContextMenuAction("View Profile", UMeIconType.PROFILE) { openAction() })
                                }
                                add(UMeContextMenuAction("Delete", UMeIconType.DELETE, isDestructive = true) { pendingDeleteNotification = item })
                            }
                        }
                        UMeContextMenuBox(actions = menuActions) {
                            NotificationCard(
                                item = item,
                                onDelete = { pendingDeleteNotification = item },
                                onClick = openAction
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    item: Notification,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val iconType = when (item.type) {
        NotificationType.FRIEND_REQUEST -> UMeIconType.PERSON_ADD
        NotificationType.LIKE -> UMeIconType.HEART
        NotificationType.COMMENT -> UMeIconType.COMMENT
        NotificationType.MESSAGE -> UMeIconType.MESSAGES
        NotificationType.SYSTEM -> UMeIconType.NOTIFICATIONS
    }

    val iconTint = when (item.type) {
        NotificationType.LIKE -> MaterialTheme.colorScheme.tertiary
        NotificationType.FRIEND_REQUEST -> MaterialTheme.colorScheme.primary
        NotificationType.MESSAGE -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    UMeCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .semantics { contentDescription = "Notification: ${item.title}" },
        containerColor = if (item.isRead) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        },
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                UMeIcon(
                    type = iconType,
                    size = 20.dp,
                    tint = iconTint
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (item.isRead) FontWeight.Medium else FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!item.isRead) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                UMeIcon(
                    type = UMeIconType.DELETE,
                    size = 18.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    contentDescription = "Delete notification"
                )
            }
        }
    }
}

@Composable
private fun NotificationPreferencesDialog(
    preferences: NotificationPreferences,
    onSavePreferences: (NotificationPreferences) -> Unit,
    onDismiss: () -> Unit
) {
    var pushEnabled by remember { mutableStateOf(preferences.pushEnabled) }
    var likesEnabled by remember { mutableStateOf(preferences.likesEnabled) }
    var commentsEnabled by remember { mutableStateOf(preferences.commentsEnabled) }
    var friendRequestsEnabled by remember { mutableStateOf(preferences.friendRequestsEnabled) }
    var messagesEnabled by remember { mutableStateOf(preferences.messagesEnabled) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Notification Preferences",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(14.dp))

                PreferenceToggleRow(label = "Push Notifications", checked = pushEnabled, onCheckedChange = { pushEnabled = it })
                PreferenceToggleRow(label = "Likes", checked = likesEnabled, onCheckedChange = { likesEnabled = it })
                PreferenceToggleRow(label = "Comments", checked = commentsEnabled, onCheckedChange = { commentsEnabled = it })
                PreferenceToggleRow(label = "Friend Requests", checked = friendRequestsEnabled, onCheckedChange = { friendRequestsEnabled = it })
                PreferenceToggleRow(label = "Messages", checked = messagesEnabled, onCheckedChange = { messagesEnabled = it })

                Spacer(modifier = Modifier.height(18.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    UMeButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        variant = UMeButtonVariant.OUTLINED,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    UMeButton(
                        text = "Save",
                        onClick = {
                            onSavePreferences(
                                preferences.copy(
                                    pushEnabled = pushEnabled,
                                    likesEnabled = likesEnabled,
                                    commentsEnabled = commentsEnabled,
                                    friendRequestsEnabled = friendRequestsEnabled,
                                    messagesEnabled = messagesEnabled
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
