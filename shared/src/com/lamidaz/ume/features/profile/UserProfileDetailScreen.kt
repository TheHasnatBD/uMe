package com.lamidaz.ume.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeAvatar
import com.lamidaz.ume.core.components.UMeButton
import com.lamidaz.ume.core.components.UMeButtonVariant
import com.lamidaz.ume.core.components.UMeCard
import com.lamidaz.ume.core.components.UMeIcon
import com.lamidaz.ume.core.components.UMeIconType
import com.lamidaz.ume.core.components.UMeLazyScrollContainer
import com.lamidaz.ume.core.data.CachedProfile
import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.core.media.UMeImageViewerDialog
import com.lamidaz.ume.features.feed.EditPostDialog
import com.lamidaz.ume.features.feed.PostCard
import com.lamidaz.ume.features.feed.domain.model.Comment
import com.lamidaz.ume.features.feed.domain.model.Post
import com.lamidaz.ume.features.feed.domain.repository.FeedRepository
import com.lamidaz.ume.features.feed.presentation.CommentsSheet
import com.lamidaz.ume.features.friends.domain.model.FriendshipStatus
import com.lamidaz.ume.features.friends.domain.repository.FriendsRepository
import com.lamidaz.ume.features.friends.domain.repository.FriendshipRelation
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun UserProfileDetailScreen(
    userId: String,
    currentUserId: String?,
    onEditOwnProfile: () -> Unit,
    onMessageUser: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onRelationshipsChanged: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isOwnProfile = currentUserId != null && userId == currentUserId
    val scope = rememberCoroutineScope()
    val feedRepo: FeedRepository = koinInject()
    val friendsRepo: FriendsRepository = koinInject()

    var profile by remember(userId) { mutableStateOf<CachedProfile?>(UserProfileCache.getCached(userId)) }
    var posts by remember(userId) { mutableStateOf<List<Post>>(emptyList()) }
    var friendsCount by remember(userId) { mutableIntStateOf(0) }
    var relation by remember(userId) { mutableStateOf(FriendshipRelation(FriendshipStatus.NOT_FRIENDS)) }
    var isLoading by remember(userId) { mutableStateOf(true) }
    var isActionLoading by remember(userId) { mutableStateOf(false) }

    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var pendingRelationAction by remember { mutableStateOf<String?>(null) }
    var pendingDeletePostId by remember { mutableStateOf<String?>(null) }
    var pendingEditPost by remember { mutableStateOf<Post?>(null) }

    if (pendingEditPost != null) {
        val targetPost = pendingEditPost!!
        EditPostDialog(
            initialContent = targetPost.content,
            onSave = { updatedText ->
                pendingEditPost = null
                scope.launch {
                    feedRepo.updatePost(targetPost.id, updatedText).onSuccess {
                        posts = posts.map { if (it.id == targetPost.id) it.copy(content = updatedText.trim()) else it }
                    }
                }
            },
            onDismiss = { pendingEditPost = null }
        )
    }
    var activeCommentsPostId by remember { mutableStateOf<String?>(null) }
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var isLoadingComments by remember { mutableStateOf(false) }

    suspend fun refreshAll() {
        isLoading = true
        profile = UserProfileCache.fetchProfile(userId, forceRefresh = true)
        feedRepo.getUserPosts(userId).onSuccess { posts = it }
        friendsCount = friendsRepo.getFriendsCount(userId)
        if (!isOwnProfile) {
            friendsRepo.getFriendshipRelation(userId).onSuccess { relation = it }
        }
        isLoading = false
    }

    LaunchedEffect(userId) {
        refreshAll()
    }

    if (fullScreenImageUrl != null) {
        UMeImageViewerDialog(
            imageUrl = fullScreenImageUrl!!,
            onDismiss = { fullScreenImageUrl = null }
        )
    }

    if (pendingDeletePostId != null) {
        val targetPostId = pendingDeletePostId!!
        com.lamidaz.ume.core.components.UMeConfirmDialog(
            title = "Delete Post?",
            message = "This post will be permanently removed and cannot be undone.",
            confirmText = "Delete",
            cancelText = "Cancel",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    feedRepo.deletePost(targetPostId).onSuccess {
                        posts = posts.filterNot { it.id == targetPostId }
                    }
                }
            },
            onDismiss = { pendingDeletePostId = null }
        )
    }

    if (pendingRelationAction != null) {
        val actionKind = pendingRelationAction!!
        val (title, message, confirmLabel) = when (actionKind) {
            "decline" -> Triple(
                "Decline Request?",
                "Decline the friend request from ${profile?.displayName ?: "this person"}?",
                "Decline"
            )
            "cancel" -> Triple(
                "Cancel Request?",
                "Cancel your friend request to ${profile?.displayName ?: "this person"}?",
                "Cancel Request"
            )
            else -> Triple(
                "Remove Friend?",
                "Are you sure you want to remove ${profile?.displayName ?: "this person"} from your friends?",
                "Remove"
            )
        }
        com.lamidaz.ume.core.components.UMeConfirmDialog(
            title = title,
            message = message,
            confirmText = confirmLabel,
            cancelText = "Keep",
            isDestructive = true,
            icon = UMeIconType.PERSON_REMOVE,
            onConfirm = {
                val fId = relation.friendshipId ?: return@UMeConfirmDialog
                scope.launch {
                    isActionLoading = true
                    friendsRepo.rejectFriendRequest(fId).onSuccess {
                        if (actionKind == "unfriend") {
                            friendsCount = maxOf(0, friendsCount - 1)
                        }
                        relation = FriendshipRelation(FriendshipStatus.NOT_FRIENDS)
                        onRelationshipsChanged()
                    }
                    isActionLoading = false
                }
            },
            onDismiss = { pendingRelationAction = null }
        )
    }

    if (activeCommentsPostId != null) {
        CommentsSheet(
            comments = comments,
            isLoading = isLoadingComments,
            onAddComment = { content ->
                val postId = activeCommentsPostId ?: return@CommentsSheet
                scope.launch {
                    feedRepo.addComment(postId, content).onSuccess { newComment ->
                        comments = comments + newComment
                        posts = posts.map { if (it.id == postId) it.copy(commentsCount = it.commentsCount + 1) else it }
                    }
                }
            },
            onAuthorClick = onOpenProfile,
            onDismiss = {
                activeCommentsPostId = null
                comments = emptyList()
            }
        )
    }

    if (isLoading && profile == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val displayName = profile?.displayName ?: "Member"
    val username = profile?.username ?: "member"
    val bio = profile?.bio

    val listState = rememberLazyListState()

    UMeLazyScrollContainer(
        state = listState,
        modifier = modifier.fillMaxSize()
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Profile Header
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-44).dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UMeAvatar(
                        name = displayName,
                        avatarUrl = profile?.avatarUrl,
                        size = 92.dp,
                        isOnline = profile?.isOnline ?: false,
                        borderColor = MaterialTheme.colorScheme.background,
                        borderWidth = 4.dp,
                        onClick = {
                            if (!profile?.avatarUrl.isNullOrBlank()) {
                                fullScreenImageUrl = profile?.avatarUrl
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!bio.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    UMeCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 14.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ProfileMetric(label = "Posts", value = posts.size.toString())
                            ProfileMetric(label = "Friends", value = friendsCount.toString())
                            ProfileMetric(
                                label = "Status",
                                value = profile?.activeStatusText ?: "Offline"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action Buttons
                    if (isOwnProfile) {
                        UMeButton(
                            text = "Edit Profile",
                            onClick = onEditOwnProfile,
                            leadingIcon = {
                                UMeIcon(
                                    type = UMeIconType.EDIT,
                                    size = 18.dp,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        when (relation.status) {
                            FriendshipStatus.NOT_FRIENDS -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UMeButton(
                                        text = "Add Friend",
                                        onClick = {
                                            scope.launch {
                                                isActionLoading = true
                                                friendsRepo.sendFriendRequest(userId).onSuccess { fId ->
                                                    relation = FriendshipRelation(FriendshipStatus.PENDING_OUTGOING, fId)
                                                    onRelationshipsChanged()
                                                }
                                                isActionLoading = false
                                            }
                                        },
                                        isLoading = isActionLoading,
                                        leadingIcon = {
                                            UMeIcon(
                                                type = UMeIconType.PERSON_ADD,
                                                size = 18.dp,
                                                tint = MaterialTheme.colorScheme.onPrimary
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    UMeButton(
                                        text = "Message",
                                        onClick = { onMessageUser(userId) },
                                        variant = UMeButtonVariant.OUTLINED,
                                        leadingIcon = {
                                            UMeIcon(
                                                type = UMeIconType.MESSAGES,
                                                size = 18.dp,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            FriendshipStatus.PENDING_OUTGOING -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UMeButton(
                                        text = "Cancel Request",
                                        onClick = { pendingRelationAction = "cancel" },
                                        isLoading = isActionLoading,
                                        variant = UMeButtonVariant.OUTLINED,
                                        modifier = Modifier.weight(1f)
                                    )
                                    UMeButton(
                                        text = "Message",
                                        onClick = { onMessageUser(userId) },
                                        variant = UMeButtonVariant.SECONDARY,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            FriendshipStatus.PENDING_INCOMING -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        UMeButton(
                                            text = "Accept",
                                            onClick = {
                                                val fId = relation.friendshipId ?: return@UMeButton
                                                scope.launch {
                                                    isActionLoading = true
                                                    friendsRepo.acceptFriendRequest(fId).onSuccess {
                                                        relation = FriendshipRelation(FriendshipStatus.FRIENDS, fId)
                                                        friendsCount += 1
                                                        onRelationshipsChanged()
                                                    }
                                                    isActionLoading = false
                                                }
                                            },
                                            isLoading = isActionLoading,
                                            modifier = Modifier.weight(1f)
                                        )
                                        UMeButton(
                                            text = "Decline",
                                            onClick = { pendingRelationAction = "decline" },
                                            variant = UMeButtonVariant.OUTLINED,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    UMeButton(
                                        text = "Message",
                                        onClick = { onMessageUser(userId) },
                                        variant = UMeButtonVariant.SECONDARY,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            FriendshipStatus.FRIENDS -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UMeButton(
                                        text = "Friends",
                                        onClick = { pendingRelationAction = "unfriend" },
                                        variant = UMeButtonVariant.SECONDARY,
                                        leadingIcon = {
                                            UMeIcon(
                                                type = UMeIconType.CHECK,
                                                size = 18.dp,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    UMeButton(
                                        text = "Message",
                                        onClick = { onMessageUser(userId) },
                                        leadingIcon = {
                                            UMeIcon(
                                                type = UMeIconType.MESSAGES,
                                                size = 18.dp,
                                                tint = MaterialTheme.colorScheme.onPrimary
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            FriendshipStatus.BLOCKED -> {}
                        }
                    }
                }
            }
        }

        // Section Title
        item {
            Text(
                text = "Posts (${posts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (posts.isEmpty() && !isLoading) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    UMeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No posts yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isOwnProfile) "Share something from your feed!" else "$displayName hasn't posted anything yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(posts, key = { it.id }) { post ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    PostCard(
                        post = post,
                        isOwnPost = isOwnProfile,
                        onAuthorClick = {},
                        onImageClick = { url -> fullScreenImageUrl = url },
                        onLikeClick = {
                            scope.launch {
                                val previous = posts
                                posts = posts.map {
                                    if (it.id == post.id) {
                                        val liked = !post.isLikedByMe
                                        it.copy(
                                            isLikedByMe = liked,
                                            likesCount = if (liked) it.likesCount + 1 else maxOf(0, it.likesCount - 1)
                                        )
                                    } else it
                                }
                                feedRepo.toggleLikePost(post.id, post.isLikedByMe).onSuccess { }
                                    .let { result -> if (result.isError()) posts = previous }
                            }
                        },
                        onCommentClick = {
                            activeCommentsPostId = post.id
                            isLoadingComments = true
                            scope.launch {
                                feedRepo.getComments(post.id).onSuccess { comments = it }
                                isLoadingComments = false
                            }
                        },
                        onEditClick = if (isOwnProfile) {
                            { pendingEditPost = post }
                        } else null,
                        onDeleteClick = if (isOwnProfile) {
                            { pendingDeletePostId = post.id }
                        } else null
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun ProfileMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
