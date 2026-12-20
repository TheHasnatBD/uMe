package com.lamidaz.ume.features.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeAvatar
import com.lamidaz.ume.core.components.UMeBadge
import com.lamidaz.ume.core.components.UMeButton
import com.lamidaz.ume.core.components.UMeButtonVariant
import com.lamidaz.ume.core.components.UMeCard
import com.lamidaz.ume.core.components.UMeContextMenuAction
import com.lamidaz.ume.core.components.UMeContextMenuBox
import com.lamidaz.ume.core.components.UMeIcon
import com.lamidaz.ume.core.components.UMeIconType
import com.lamidaz.ume.core.components.UMeLazyScrollContainer
import com.lamidaz.ume.core.components.UMeTextField
import com.lamidaz.ume.features.friends.domain.model.FriendshipStatus
import com.lamidaz.ume.features.friends.domain.model.FriendshipUser
import com.lamidaz.ume.features.friends.presentation.FriendsTab
import com.lamidaz.ume.features.friends.presentation.FriendsViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun FriendsScreen(
    currentUserId: String?,
    onOpenProfile: (String) -> Unit,
    onRelationshipsChanged: () -> Unit = {},
    viewModel: FriendsViewModel = koinViewModel(
        key = currentUserId,
        parameters = { parametersOf(currentUserId, onRelationshipsChanged) }
    ),
    modifier: Modifier = Modifier
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val allUsers by viewModel.allUsers.collectAsState()
    val incomingRequests by viewModel.incomingRequests.collectAsState()
    val friends by viewModel.friends.collectAsState()
    val sentRequests by viewModel.sentRequests.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val feedbackMessage by viewModel.feedbackMessage.collectAsState()

    var pendingActionUser by remember { mutableStateOf<Pair<FriendshipUser, String>?>(null) }

    if (pendingActionUser != null) {
        val (target, actionKind) = pendingActionUser!!
        val (dialogTitle, dialogMessage, confirmLabel) = when (actionKind) {
            "decline" -> Triple(
                "Decline Request?",
                "Decline the friend request from ${target.displayName}?",
                "Decline"
            )
            "cancel" -> Triple(
                "Cancel Request?",
                "Cancel your pending friend request to ${target.displayName}?",
                "Cancel Request"
            )
            else -> Triple(
                "Remove Friend?",
                "Are you sure you want to remove ${target.displayName} from your friends?",
                "Remove"
            )
        }
        com.lamidaz.ume.core.components.UMeConfirmDialog(
            title = dialogTitle,
            message = dialogMessage,
            confirmText = confirmLabel,
            cancelText = "Keep",
            isDestructive = true,
            icon = UMeIconType.PERSON_REMOVE,
            onConfirm = { viewModel.declineOrRemove(target) },
            onDismiss = { pendingActionUser = null }
        )
    }

    val displayedUsers = when (selectedTab) {
        FriendsTab.DISCOVER -> allUsers
        FriendsTab.REQUESTS -> incomingRequests
        FriendsTab.FRIENDS -> friends
        FriendsTab.SENT -> sentRequests
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Search Bar with Refresh
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UMeTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChanged(it) },
                placeholder = "Search people by name or @username...",
                leadingIcon = {
                    UMeIcon(
                        type = UMeIconType.SEARCH,
                        size = 20.dp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                            UMeIcon(
                                type = UMeIconType.CLOSE,
                                size = 18.dp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                } else null,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = { viewModel.refreshAll() },
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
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

        Spacer(modifier = Modifier.height(14.dp))

        // Tab Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FriendsTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val count = when (tab) {
                    FriendsTab.REQUESTS -> incomingRequests.size
                    FriendsTab.FRIENDS -> 0
                    FriendsTab.SENT -> sentRequests.size
                    FriendsTab.DISCOVER -> 0
                }
                TabChip(
                    label = tab.label,
                    count = count,
                    highlightCount = tab == FriendsTab.REQUESTS && count > 0,
                    selected = selected,
                    onClick = { viewModel.selectTab(tab) }
                )
            }
        }

        if (feedbackMessage != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedbackMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.clearFeedback() }) {
                        UMeIcon(
                            type = UMeIconType.CLOSE,
                            size = 16.dp,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (displayedUsers.isEmpty() && !isLoading) {
            val (emptyTitle, emptySubtitle) = when (selectedTab) {
                FriendsTab.DISCOVER -> "No people found" to "Try searching with a different name or username."
                FriendsTab.REQUESTS -> "No pending requests" to "When someone sends you a friend request, it'll show up here."
                FriendsTab.FRIENDS -> "No friends yet" to "Explore Discover to connect with people you know!"
                FriendsTab.SENT -> "No sent requests" to "Friend requests you send will appear here until accepted."
            }
            UMeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UMeIcon(
                        type = UMeIconType.FRIENDS,
                        size = 40.dp,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = emptyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = emptySubtitle,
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
                    if (selectedTab == FriendsTab.FRIENDS) {
                        item(key = "friends_summary") {
                            Text(
                                text = "Your Friends (${friends.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    } else if (selectedTab == FriendsTab.REQUESTS) {
                        item(key = "requests_summary") {
                            Text(
                                text = "Incoming Requests (${incomingRequests.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    items(displayedUsers, key = { "${selectedTab.name}_${it.userId}" }) { user ->
                        val menuActions = remember(user.userId, user.status) {
                            buildList {
                                add(UMeContextMenuAction("View Profile", UMeIconType.PROFILE) { onOpenProfile(user.userId) })
                                when (user.status) {
                                    FriendshipStatus.NOT_FRIENDS ->
                                        add(UMeContextMenuAction("Add Friend", UMeIconType.PERSON_ADD) { viewModel.sendFriendRequest(user.userId) })
                                    FriendshipStatus.PENDING_INCOMING -> {
                                        add(UMeContextMenuAction("Accept Request", UMeIconType.CHECK) { viewModel.acceptRequest(user) })
                                        add(UMeContextMenuAction("Decline Request", UMeIconType.CLOSE, isDestructive = true) { pendingActionUser = user to "decline" })
                                    }
                                    FriendshipStatus.PENDING_OUTGOING ->
                                        add(UMeContextMenuAction("Cancel Request", UMeIconType.CLOSE, isDestructive = true) { pendingActionUser = user to "cancel" })
                                    FriendshipStatus.FRIENDS ->
                                        add(UMeContextMenuAction("Remove Friend", UMeIconType.PERSON_REMOVE, isDestructive = true) { pendingActionUser = user to "unfriend" })
                                    FriendshipStatus.BLOCKED -> {}
                                }
                            }
                        }
                        UMeContextMenuBox(actions = menuActions) {
                            UserItemCard(
                                user = user,
                                onOpenProfile = { onOpenProfile(user.userId) },
                                onSendRequest = { viewModel.sendFriendRequest(user.userId) },
                                onAcceptRequest = { viewModel.acceptRequest(user) },
                                onDeclineRequest = {
                                    val kind = if (user.status == FriendshipStatus.PENDING_OUTGOING) "cancel" else "decline"
                                    pendingActionUser = user to kind
                                },
                                onUnfriendClick = { pendingActionUser = user to "unfriend" }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(
    label: String,
    count: Int,
    highlightCount: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
        if (count > 0) {
            if (highlightCount && !selected) {
                UMeBadge(count = count)
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }
        }
    }
}

@Composable
private fun UserItemCard(
    user: FriendshipUser,
    onOpenProfile: () -> Unit,
    onSendRequest: () -> Unit,
    onAcceptRequest: () -> Unit,
    onDeclineRequest: () -> Unit,
    onUnfriendClick: () -> Unit
) {
    UMeCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenProfile,
        contentPadding = 14.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UMeAvatar(
                    name = user.displayName,
                    avatarUrl = user.avatarUrl,
                    size = 48.dp,
                    isOnline = user.isOnline
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val presenceLabel = remember(user.isOnline, user.lastSeenIso) {
                        com.lamidaz.ume.core.util.formatLastActive(user.isOnline, user.lastSeenIso)
                    }
                    Text(
                        text = "@${user.username} • $presenceLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (user.isOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!user.bio.isNullOrBlank()) {
                        Text(
                            text = user.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                when (user.status) {
                    FriendshipStatus.NOT_FRIENDS -> {
                        Spacer(modifier = Modifier.width(8.dp))
                        UMeButton(
                            text = "Add",
                            onClick = onSendRequest,
                            leadingIcon = {
                                UMeIcon(
                                    type = UMeIconType.PERSON_ADD,
                                    size = 16.dp,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            },
                            modifier = Modifier.height(38.dp)
                        )
                    }
                    FriendshipStatus.PENDING_OUTGOING -> {
                        Spacer(modifier = Modifier.width(8.dp))
                        UMeButton(
                            text = "Cancel",
                            onClick = onDeclineRequest,
                            variant = UMeButtonVariant.OUTLINED,
                            modifier = Modifier.height(38.dp)
                        )
                    }
                    FriendshipStatus.FRIENDS -> {
                        Spacer(modifier = Modifier.width(8.dp))
                        UMeButton(
                            text = "Friends",
                            onClick = onUnfriendClick,
                            variant = UMeButtonVariant.SECONDARY,
                            modifier = Modifier.height(38.dp)
                        )
                    }
                    else -> {}
                }
            }

            if (user.status == FriendshipStatus.PENDING_INCOMING) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UMeButton(
                        text = "Accept",
                        onClick = onAcceptRequest,
                        modifier = Modifier.weight(1f).height(40.dp)
                    )
                    UMeButton(
                        text = "Decline",
                        onClick = onDeclineRequest,
                        variant = UMeButtonVariant.OUTLINED,
                        modifier = Modifier.weight(1f).height(40.dp)
                    )
                }
            }
        }
    }
}
