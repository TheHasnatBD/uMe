package com.lamidaz.ume.features.feed

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeAvatar
import com.lamidaz.ume.core.components.UMeButton
import com.lamidaz.ume.core.components.UMeButtonVariant
import com.lamidaz.ume.core.components.UMeCard
import com.lamidaz.ume.core.components.UMeContextMenuAction
import com.lamidaz.ume.core.components.UMeContextMenuBox
import com.lamidaz.ume.core.components.UMeIcon
import com.lamidaz.ume.core.components.UMeIconType
import com.lamidaz.ume.core.components.UMeLazyScrollContainer
import com.lamidaz.ume.core.components.UMeTextField
import com.lamidaz.ume.core.media.CompressedImage
import com.lamidaz.ume.core.media.MediaUploadTarget
import com.lamidaz.ume.core.media.UMeImageViewerDialog
import com.lamidaz.ume.core.media.UMePhotoEditorDialog
import com.lamidaz.ume.core.media.UMeRemoteImage
import com.lamidaz.ume.core.media.compressImage
import com.lamidaz.ume.core.media.decodeImageBitmap
import com.lamidaz.ume.core.media.formatFileSize
import com.lamidaz.ume.core.media.rememberImagePicker
import com.lamidaz.ume.core.storage.UserSettingsStore
import com.lamidaz.ume.core.util.formatRelativeTime
import com.lamidaz.ume.features.auth.domain.model.AuthUser
import com.lamidaz.ume.features.feed.domain.model.Post
import com.lamidaz.ume.features.feed.presentation.CommentsSheet
import com.lamidaz.ume.features.feed.presentation.FeedViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

@Composable
fun FeedScreen(
    currentUser: AuthUser?,
    onAuthorClick: (String) -> Unit,
    viewModel: FeedViewModel = koinViewModel(),
    modifier: Modifier = Modifier
) {
    val posts by viewModel.posts.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isPosting by viewModel.isPosting.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val activeCommentsPostId by viewModel.activeCommentsPostId.collectAsState()
    val comments by viewModel.comments.collectAsState()
    val isLoadingComments by viewModel.isLoadingComments.collectAsState()

    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var pendingDeletePostId by remember { mutableStateOf<String?>(null) }
    var pendingEditPost by remember { mutableStateOf<Post?>(null) }

    if (pendingEditPost != null) {
        val targetPost = pendingEditPost!!
        EditPostDialog(
            initialContent = targetPost.content,
            onSave = { updatedText ->
                viewModel.updatePost(targetPost.id, updatedText) {
                    pendingEditPost = null
                }
            },
            onDismiss = { pendingEditPost = null }
        )
    }

    // Refresh when user updates their profile so names/avatars stay fresh
    LaunchedEffect(currentUser?.displayName, currentUser?.avatarUrl) {
        if (posts.isNotEmpty()) {
            viewModel.loadHomeFeed()
        }
    }

    if (fullScreenImageUrl != null) {
        UMeImageViewerDialog(
            imageUrl = fullScreenImageUrl!!,
            onDismiss = { fullScreenImageUrl = null }
        )
    }

    if (pendingDeletePostId != null) {
        val targetId = pendingDeletePostId!!
        com.lamidaz.ume.core.components.UMeConfirmDialog(
            title = "Delete Post?",
            message = "This post will be permanently removed and cannot be undone.",
            confirmText = "Delete",
            cancelText = "Cancel",
            isDestructive = true,
            onConfirm = { viewModel.deletePost(targetId) },
            onDismiss = { pendingDeletePostId = null }
        )
    }

    if (activeCommentsPostId != null) {
        CommentsSheet(
            comments = comments,
            isLoading = isLoadingComments,
            onAddComment = { content ->
                viewModel.addComment(activeCommentsPostId!!, content)
            },
            onAuthorClick = onAuthorClick,
            onDismiss = { viewModel.closeComments() }
        )
    }

    val feedListState = rememberLazyListState()

    UMeLazyScrollContainer(
        state = feedListState,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = feedListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item {
            CreatePostCard(
                currentUser = currentUser,
                isPosting = isPosting,
                onCreatePost = { content, compressed, onSuccess ->
                    viewModel.createPost(content, compressed, onSuccess)
                }
            )
        }

        if (errorMessage != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearError() }) {
                            UMeIcon(
                                type = UMeIconType.CLOSE,
                                size = 18.dp,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Updates",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = { viewModel.loadHomeFeed() },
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
                            contentDescription = "Refresh feed"
                        )
                    }
                }
            }
        }

        if (posts.isEmpty() && !isLoading) {
            item {
                UMeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UMeIcon(
                            type = UMeIconType.FEED,
                            size = 40.dp,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No posts yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Share your first thought or photo with friends!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(posts, key = { it.id }) { post ->
                val isOwn = currentUser?.id == post.authorId
                val postMenuActions = remember(post.id, post.isLikedByMe, isOwn) {
                    buildList {
                        add(UMeContextMenuAction("View Profile", UMeIconType.PROFILE) { onAuthorClick(post.authorId) })
                        add(
                            UMeContextMenuAction(
                                label = if (post.isLikedByMe) "Unlike" else "Like",
                                icon = if (post.isLikedByMe) UMeIconType.HEART_OUTLINE else UMeIconType.HEART
                            ) { viewModel.toggleLike(post.id, post.isLikedByMe) }
                        )
                        add(UMeContextMenuAction("Comments", UMeIconType.COMMENT) { viewModel.openComments(post.id) })
                        if (isOwn) {
                            add(
                                UMeContextMenuAction(
                                    label = "Edit Post",
                                    icon = UMeIconType.EDIT
                                ) { pendingEditPost = post }
                            )
                            add(
                                UMeContextMenuAction(
                                    label = "Delete Post",
                                    icon = UMeIconType.DELETE,
                                    isDestructive = true
                                ) { pendingDeletePostId = post.id }
                            )
                        }
                    }
                }
                UMeContextMenuBox(actions = postMenuActions) {
                    PostCard(
                        post = post,
                        isOwnPost = isOwn,
                        onAuthorClick = { onAuthorClick(post.authorId) },
                        onImageClick = { url -> fullScreenImageUrl = url },
                        onLikeClick = { viewModel.toggleLike(post.id, post.isLikedByMe) },
                        onCommentClick = { viewModel.openComments(post.id) },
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
private fun CreatePostCard(
    currentUser: AuthUser?,
    isPosting: Boolean,
    onCreatePost: (content: String, compressedImage: CompressedImage?, onSuccess: () -> Unit) -> Unit
) {
    var postContent by remember { mutableStateOf("") }
    var rawPickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showPhotoEditor by remember { mutableStateOf(false) }
    var compressedImage by remember { mutableStateOf<CompressedImage?>(null) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val pickPhoto = rememberImagePicker { picked ->
        if (picked == null) return@rememberImagePicker
        rawPickedBytes = picked.bytes
        scope.launch {
            isProcessingImage = true
            val qualityPref = UserSettingsStore.current.uploadQuality
            val compressed = withContext(Dispatchers.Default) {
                compressImage(
                    bytes = picked.bytes,
                    maxDimension = (MediaUploadTarget.POST.maxDimension * qualityPref.scaleFactor).roundToInt().coerceIn(640, 1920),
                    initialQuality = (MediaUploadTarget.POST.initialQuality + qualityPref.qualityDelta).coerceIn(50, 92),
                    maxBytes = (MediaUploadTarget.POST.maxBytes * qualityPref.scaleFactor).roundToInt().coerceIn(150 * 1024, 900 * 1024)
                )
            }
            val bitmap = withContext(Dispatchers.Default) {
                decodeImageBitmap(compressed.bytes)
            }
            compressedImage = compressed
            previewBitmap = bitmap
            isProcessingImage = false
        }
    }

    if (showPhotoEditor && rawPickedBytes != null) {
        UMePhotoEditorDialog(
            rawBytes = rawPickedBytes!!,
            target = MediaUploadTarget.POST,
            confirmText = "Apply",
            onConfirm = { edited, bmp ->
                compressedImage = edited
                previewBitmap = bmp
                showPhotoEditor = false
            },
            onDismiss = { showPhotoEditor = false }
        )
    }

    val authorName = currentUser?.displayName?.ifBlank { null } ?: "You"

    UMeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UMeAvatar(
                    name = authorName,
                    avatarUrl = currentUser?.avatarUrl,
                    size = 42.dp,
                    isOnline = true
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Share something with your friends",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            UMeTextField(
                value = postContent,
                onValueChange = { postContent = it },
                placeholder = "What's on your mind?",
                singleLine = false,
                minLines = 2,
                maxLines = 5,
                enabled = !isPosting,
                modifier = Modifier.fillMaxWidth()
            )

            if (isProcessingImage) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Optimizing photo...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (compressedImage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val info = compressedImage!!
                val bmp = previewBitmap
                val naturalRatio = remember(bmp, info) {
                    val w = bmp?.width ?: info.width.takeIf { it > 0 } ?: 4
                    val h = bmp?.height ?: info.height.takeIf { it > 0 } ?: 3
                    (w.toFloat() / h.toFloat()).coerceIn(0.6f, 2.2f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Selected photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 380.dp)
                                .aspectRatio(naturalRatio)
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            UMeIcon(type = UMeIconType.PHOTO, size = 32.dp)
                        }
                    }

                    // Top-right Edit + Remove controls
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (rawPickedBytes != null) {
                            IconButton(
                                onClick = { showPhotoEditor = true },
                                enabled = !isPosting,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                            ) {
                                UMeIcon(
                                    type = UMeIconType.EDIT,
                                    size = 16.dp,
                                    tint = Color.White,
                                    contentDescription = "Crop or rotate photo"
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                compressedImage = null
                                previewBitmap = null
                                rawPickedBytes = null
                            },
                            enabled = !isPosting,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                        ) {
                            UMeIcon(
                                type = UMeIconType.CLOSE,
                                size = 16.dp,
                                tint = Color.White,
                                contentDescription = "Remove photo"
                            )
                        }
                    }

                    // Friendly size badge
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        val sizeText = if (info.savingsPercent > 5) {
                            "Ready • ${formatFileSize(info.compressedSizeBytes)} (${info.savingsPercent}% saved)"
                        } else {
                            "Ready • ${formatFileSize(info.compressedSizeBytes)}"
                        }
                        Text(
                            text = sizeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UMeButton(
                    text = if (compressedImage != null) "Change Photo" else "Add Photo",
                    onClick = { pickPhoto() },
                    variant = UMeButtonVariant.TEXT,
                    enabled = !isPosting && !isProcessingImage,
                    leadingIcon = {
                        UMeIcon(
                            type = UMeIconType.PHOTO,
                            size = 18.dp,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.height(40.dp)
                )

                UMeButton(
                    text = if (isPosting) "Posting..." else "Post",
                    onClick = {
                        onCreatePost(postContent, compressedImage) {
                            postContent = ""
                            compressedImage = null
                            previewBitmap = null
                            rawPickedBytes = null
                        }
                    },
                    isLoading = isPosting,
                    enabled = (postContent.isNotBlank() || compressedImage != null) && !isProcessingImage,
                    modifier = Modifier.height(40.dp)
                )
            }
        }
    }
}

@Composable
fun PostCard(
    post: Post,
    isOwnPost: Boolean = false,
    onAuthorClick: () -> Unit = {},
    onImageClick: (String) -> Unit = {},
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val timeLabel = remember(post.createdAtIso) { formatRelativeTime(post.createdAtIso) }
    var menuExpanded by remember { mutableStateOf(false) }

    UMeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Author Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onAuthorClick() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UMeAvatar(
                        name = post.authorName,
                        avatarUrl = post.authorAvatarUrl,
                        size = 42.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = post.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = buildString {
                                append("@${post.authorUsername}")
                                if (timeLabel.isNotBlank()) {
                                    append(" • $timeLabel")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isOwnPost && (onEditClick != null || onDeleteClick != null)) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Post options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (onEditClick != null) {
                                DropdownMenuItem(
                                    text = { Text("Edit Post") },
                                    leadingIcon = {
                                        UMeIcon(
                                            type = UMeIconType.EDIT,
                                            size = 18.dp,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onEditClick()
                                    }
                                )
                            }
                            if (onDeleteClick != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Delete Post",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        UMeIcon(
                                            type = UMeIconType.DELETE,
                                            size = 18.dp,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteClick()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (post.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                SelectionContainer {
                    Text(
                        text = post.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!post.imageUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                UMeRemoteImage(
                    url = post.imageUrl,
                    contentDescription = "Post photo",
                    dynamicAspectRatio = true,
                    minHeight = 140.dp,
                    maxHeight = 420.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onImageClick(post.imageUrl) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(6.dp))

            // Actions Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PostActionChip(
                    icon = if (post.isLikedByMe) UMeIconType.HEART else UMeIconType.HEART_OUTLINE,
                    label = if (post.likesCount > 0) "${post.likesCount}" else "Like",
                    tint = if (post.isLikedByMe) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    highlighted = post.isLikedByMe,
                    onClick = onLikeClick
                )

                PostActionChip(
                    icon = UMeIconType.COMMENT,
                    label = if (post.commentsCount > 0) "${post.commentsCount}" else "Comment",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    highlighted = false,
                    onClick = onCommentClick
                )

                PostActionChip(
                    icon = UMeIconType.SHARE,
                    label = "Share",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    highlighted = false,
                    onClick = {}
                )
            }
        }
    }
}

@Composable
private fun PostActionChip(
    icon: UMeIconType,
    label: String,
    tint: Color,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UMeIcon(type = icon, size = 19.dp, tint = tint)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            color = tint
        )
    }
}

@Composable
fun EditPostDialog(
    initialContent: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var content by remember(initialContent) { mutableStateOf(initialContent) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                Text(
                    text = "Edit Post",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(14.dp))

                UMeTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = "Update your post...",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UMeButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        variant = UMeButtonVariant.OUTLINED,
                        modifier = Modifier.weight(1f).height(46.dp)
                    )
                    UMeButton(
                        text = "Save",
                        onClick = { onSave(content.trim()) },
                        enabled = content.isNotBlank() && content.trim() != initialContent.trim(),
                        modifier = Modifier.weight(1.2f).height(46.dp)
                    )
                }
            }
        }
    }
}
