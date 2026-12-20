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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.core.media.UMeImageViewerDialog
import com.lamidaz.ume.features.auth.domain.model.AuthUser
import com.lamidaz.ume.features.feed.EditPostDialog
import com.lamidaz.ume.features.feed.PostCard
import com.lamidaz.ume.features.feed.domain.model.Comment
import com.lamidaz.ume.features.feed.domain.model.Post
import com.lamidaz.ume.features.feed.domain.repository.FeedRepository
import com.lamidaz.ume.features.feed.presentation.CommentsSheet
import com.lamidaz.ume.features.friends.domain.repository.FriendsRepository
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun ProfileScreen(
    user: AuthUser?,
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val feedRepo: FeedRepository = koinInject()
    val friendsRepo: FriendsRepository = koinInject()

    val userId = user?.id
    var posts by remember(userId) { mutableStateOf<List<Post>>(emptyList()) }
    var friendsCount by remember(userId) { mutableIntStateOf(0) }
    var bioText by remember(userId, user?.bio) { mutableStateOf(user?.bio) }
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }

    var activeCommentsPostId by remember { mutableStateOf<String?>(null) }
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var isLoadingComments by remember { mutableStateOf(false) }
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

    LaunchedEffect(userId, user?.displayName, user?.avatarUrl, user?.bio) {
        if (userId != null) {
            val fresh = UserProfileCache.fetchProfile(userId, forceRefresh = true)
            if (fresh != null) {
                bioText = fresh.bio
            }
            feedRepo.getUserPosts(userId).onSuccess { posts = it }
            friendsCount = friendsRepo.getFriendsCount(userId)
        }
    }

    if (fullScreenImageUrl != null) {
        UMeImageViewerDialog(
            imageUrl = fullScreenImageUrl!!,
            onDismiss = { fullScreenImageUrl = null }
        )
    }

    if (pendingDeletePostId != null) {
        val id = pendingDeletePostId!!
        com.lamidaz.ume.core.components.UMeConfirmDialog(
            title = "Delete Post?",
            message = "This post will be permanently removed and cannot be undone.",
            confirmText = "Delete",
            cancelText = "Cancel",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    feedRepo.deletePost(id).onSuccess {
                        posts = posts.filterNot { it.id == id }
                    }
                }
            },
            onDismiss = { pendingDeletePostId = null }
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
            onDismiss = {
                activeCommentsPostId = null
                comments = emptyList()
            }
        )
    }

    val name = user?.displayName?.ifBlank { null } ?: "Member"
    val username = user?.username?.ifBlank { null } ?: "member"
    val email = user?.email.orEmpty()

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
                        name = name,
                        avatarUrl = user?.avatarUrl,
                        size = 94.dp,
                        isOnline = true,
                        borderColor = MaterialTheme.colorScheme.background,
                        borderWidth = 4.dp,
                        onClick = {
                            if (!user?.avatarUrl.isNullOrBlank()) {
                                fullScreenImageUrl = user.avatarUrl
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Text(
                        text = if (email.isNotBlank()) "@$username • $email" else "@$username",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (!bioText.isNullOrBlank()) {
                        Text(
                            text = bioText!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else {
                        Text(
                            text = "Add a bio to tell friends about yourself",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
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
                            StatItem(label = "Posts", value = posts.size.toString())
                            StatItem(label = "Friends", value = friendsCount.toString())
                            StatItem(label = "Account", value = "Active")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UMeButton(
                            text = "Edit Profile",
                            onClick = onEditProfile,
                            leadingIcon = {
                                UMeIcon(
                                    type = UMeIconType.EDIT,
                                    size = 18.dp,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            },
                            modifier = Modifier.weight(1.3f)
                        )
                        UMeButton(
                            text = "Settings",
                            onClick = onOpenSettings,
                            variant = UMeButtonVariant.OUTLINED,
                            leadingIcon = {
                                UMeIcon(
                                    type = UMeIconType.SETTINGS,
                                    size = 18.dp,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "My Posts (${posts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (posts.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    UMeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            UMeIcon(
                                type = UMeIconType.FEED,
                                size = 34.dp,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "You haven't posted yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Share your first update or photo from Home!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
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
                        isOwnPost = true,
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
                                if (feedRepo.toggleLikePost(post.id, post.isLikedByMe).isError()) {
                                    posts = previous
                                }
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
                        onEditClick = { pendingEditPost = post },
                        onDeleteClick = { pendingDeletePostId = post.id }
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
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
