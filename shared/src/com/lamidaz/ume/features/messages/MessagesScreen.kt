package com.lamidaz.ume.features.messages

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeAvatar
import com.lamidaz.ume.core.components.UMeBadge
import com.lamidaz.ume.core.components.UMeCard
import com.lamidaz.ume.core.components.UMeContextMenuAction
import com.lamidaz.ume.core.components.UMeContextMenuBox
import com.lamidaz.ume.core.components.UMeIcon
import com.lamidaz.ume.core.components.UMeIconType
import com.lamidaz.ume.core.components.UMeKeyboardBridge
import com.lamidaz.ume.core.components.UMeLazyScrollContainer
import com.lamidaz.ume.core.components.UMeNavKey
import com.lamidaz.ume.core.components.UMeTextField
import com.lamidaz.ume.core.storage.UserSettingsStore
import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.media.CompressedImage
import com.lamidaz.ume.core.media.MediaUploadTarget
import com.lamidaz.ume.core.media.UMeImageViewerDialog
import com.lamidaz.ume.core.media.UMePhotoEditorDialog
import com.lamidaz.ume.core.media.UMeRemoteImage
import com.lamidaz.ume.core.media.formatFileSize
import com.lamidaz.ume.core.media.rememberImagePicker
import com.lamidaz.ume.core.util.formatLastActive
import com.lamidaz.ume.core.util.formatMessageTime
import com.lamidaz.ume.features.messages.domain.model.Conversation
import com.lamidaz.ume.features.messages.domain.model.Message
import com.lamidaz.ume.features.messages.domain.model.MessageStatus
import com.lamidaz.ume.features.messages.presentation.MessagesViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MessagesScreen(
    currentUserId: String?,
    pendingDirectChatUserId: String? = null,
    onPendingDirectChatHandled: () -> Unit = {},
    onOpenProfile: (String) -> Unit = {},
    onUnreadChanged: () -> Unit = {},
    viewModel: MessagesViewModel = koinViewModel(
        key = currentUserId,
        parameters = { parametersOf(onUnreadChanged) }
    ),
    modifier: Modifier = Modifier
) {
    val conversations by viewModel.conversations.collectAsState()
    val activeConversation by viewModel.activeConversation.collectAsState()
    val messagesList by viewModel.messagesList.collectAsState()
    val replyingToMessage by viewModel.replyingToMessage.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingDirectChatUserId) {
        if (!pendingDirectChatUserId.isNullOrBlank()) {
            viewModel.startDirectChat(pendingDirectChatUserId)
            onPendingDirectChatHandled()
        }
    }

    // Automatically refresh conversation list so new messages & badges arrive without manual refresh
    LaunchedEffect(activeConversation == null) {
        if (activeConversation == null) {
            while (isActive) {
                delay(AppConstants.Timing.CONVERSATION_LIST_POLL_MS.milliseconds)
                viewModel.loadConversations(silent = true)
            }
        }
    }

    if (fullScreenImageUrl != null) {
        UMeImageViewerDialog(
            imageUrl = fullScreenImageUrl!!,
            onDismiss = { fullScreenImageUrl = null }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (activeConversation == null) {
            ConversationListPane(
                conversations = conversations,
                isLoading = isLoading,
                onRefresh = { viewModel.loadConversations() },
                onSelectConversation = { viewModel.selectConversation(it) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val active = activeConversation!!
            ChatRoomPane(
                conversation = active,
                messages = messagesList,
                currentUserId = currentUserId,
                replyingTo = replyingToMessage,
                isSending = isSending,
                errorMessage = errorMessage,
                onClearError = { viewModel.clearError() },
                onBack = { viewModel.closeChatRoom() },
                onOpenPeerProfile = {
                    active.otherUserId?.let { onOpenProfile(it) }
                },
                onImageClick = { url -> fullScreenImageUrl = url },
                onSendMessage = { content, compressed ->
                    viewModel.sendMessage(content, compressed)
                },
                onSetReplyTo = { viewModel.setReplyTo(it) },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ConversationListPane(
    conversations: List<Conversation>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    modifier: Modifier = Modifier
) {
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
            Text(
                text = "Conversations",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(onClick = onRefresh, enabled = !isLoading) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    UMeIcon(
                        type = UMeIconType.REFRESH,
                        size = 20.dp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        contentDescription = "Refresh chats"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (conversations.isEmpty() && !isLoading) {
            UMeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UMeIcon(
                        type = UMeIconType.MESSAGES,
                        size = 40.dp,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No conversations yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Open a friend's profile and tap Message to start chatting!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val convListState = rememberLazyListState()
            UMeLazyScrollContainer(
                state = convListState,
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                LazyColumn(
                    state = convListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        UMeCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSelectConversation(conv) },
                            contentPadding = 14.dp
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UMeAvatar(
                                    name = conv.title,
                                    avatarUrl = conv.avatarUrl,
                                    size = 50.dp,
                                    isOnline = conv.isOnline
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (conv.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = conv.lastMessageText?.ifBlank { null } ?: "Tap to start chatting",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (conv.unreadCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (conv.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (conv.unreadCount > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    UMeBadge(count = conv.unreadCount)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatRoomPane(
    conversation: Conversation,
    messages: List<Message>,
    currentUserId: String?,
    replyingTo: Message?,
    isSending: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onBack: () -> Unit,
    onOpenPeerProfile: () -> Unit,
    onImageClick: (String) -> Unit,
    onSendMessage: (content: String, compressedImage: CompressedImage?) -> Unit,
    onSetReplyTo: (Message?) -> Unit,
    modifier: Modifier = Modifier
) {
    var messageInput by remember { mutableStateOf("") }
    var rawPickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showPhotoEditor by remember { mutableStateOf(false) }
    var pendingImage by remember { mutableStateOf<CompressedImage?>(null) }
    var pendingBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    val listState = rememberLazyListState()

    // Auto-scroll to newest message whenever a message arrives or is sent
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(Unit) {
        UMeKeyboardBridge.events.collect { navKey ->
            if (navKey == UMeNavKey.ESCAPE && !UMeKeyboardBridge.isTextInputFocused) {
                onBack()
            }
        }
    }

    val pickImage = rememberImagePicker { picked ->
        if (picked == null) return@rememberImagePicker
        rawPickedBytes = picked.bytes
        showPhotoEditor = true
    }

    if (showPhotoEditor && rawPickedBytes != null) {
        UMePhotoEditorDialog(
            rawBytes = rawPickedBytes!!,
            target = MediaUploadTarget.MESSAGE,
            confirmText = "Attach Photo",
            onConfirm = { compressed, bitmap ->
                pendingImage = compressed
                pendingBitmap = bitmap
                showPhotoEditor = false
            },
            onDismiss = { showPhotoEditor = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onBack()
                    true
                } else false
            }
    ) {
        // Chat Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        UMeIcon(
                            type = UMeIconType.BACK,
                            size = 22.dp,
                            tint = MaterialTheme.colorScheme.onSurface,
                            contentDescription = "Back to chats"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenPeerProfile() }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UMeAvatar(
                            name = conversation.title,
                            avatarUrl = conversation.avatarUrl,
                            size = 40.dp,
                            isOnline = conversation.isOnline
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = conversation.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val presenceLabel = remember(conversation.isOnline, conversation.lastSeenIso) {
                                formatLastActive(conversation.isOnline, conversation.lastSeenIso)
                            }
                            Text(
                                text = presenceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (conversation.isOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }

        // Messages List with visible scrollbar, mouse-wheel & keyboard scroll
        UMeLazyScrollContainer(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMe = msg.senderId == currentUserId || msg.senderName == "You"
                    val msgActions = remember(msg.id, msg.imageUrl) {
                        buildList {
                            add(UMeContextMenuAction("Reply", UMeIconType.COMMENT) { onSetReplyTo(msg) })
                            if (!msg.imageUrl.isNullOrBlank()) {
                                add(UMeContextMenuAction("View Full Photo", UMeIconType.PHOTO) { onImageClick(msg.imageUrl) })
                            }
                        }
                    }
                    UMeContextMenuBox(actions = msgActions) {
                        MessageBubble(
                            message = msg,
                            isMe = isMe,
                            onImageClick = onImageClick
                        )
                    }
                }
            }
        }

        // Error Banner
        if (errorMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearError) {
                        UMeIcon(
                            type = UMeIconType.CLOSE,
                            size = 16.dp,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                if (replyingTo != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Replying to ${replyingTo.senderName}: ${replyingTo.content}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onSetReplyTo(null) }, modifier = Modifier.size(28.dp)) {
                            UMeIcon(type = UMeIconType.CLOSE, size = 16.dp)
                        }
                    }
                }

                if (pendingImage != null) {
                    val info = pendingImage!!
                    val previewBmp = pendingBitmap
                    val naturalRatio = remember(previewBmp, info) {
                        val w = previewBmp?.width ?: info.width.takeIf { it > 0 } ?: 1
                        val h = previewBmp?.height ?: info.height.takeIf { it > 0 } ?: 1
                        (w.toFloat() / h.toFloat()).coerceIn(0.6f, 2.0f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp,
                                contentDescription = "Selected photo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .heightIn(min = 48.dp, max = 92.dp)
                                    .aspectRatio(naturalRatio)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { if (rawPickedBytes != null) showPhotoEditor = true }
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val savings = if (info.savingsPercent > 0) " (${info.savingsPercent}% saved)" else ""
                            Text(
                                text = "Ready • ${formatFileSize(info.compressedSizeBytes)}$savings",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (rawPickedBytes != null) {
                                Text(
                                    text = "Tap to crop / rotate",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { showPhotoEditor = true }
                                )
                            }
                        }
                        if (rawPickedBytes != null) {
                            IconButton(onClick = { showPhotoEditor = true }) {
                                UMeIcon(
                                    type = UMeIconType.EDIT,
                                    size = 18.dp,
                                    tint = MaterialTheme.colorScheme.primary,
                                    contentDescription = "Edit photo"
                                )
                            }
                        }
                        IconButton(onClick = {
                            pendingImage = null
                            pendingBitmap = null
                            rawPickedBytes = null
                        }) {
                            UMeIcon(type = UMeIconType.CLOSE, size = 18.dp)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { pickImage() },
                        enabled = !isSending
                    ) {
                        UMeIcon(
                            type = UMeIconType.PHOTO,
                            size = 22.dp,
                            tint = MaterialTheme.colorScheme.primary,
                            contentDescription = "Attach photo"
                        )
                    }

                    val sendCurrentMessage: () -> Unit = {
                        if ((messageInput.isNotBlank() || pendingImage != null) && !isSending) {
                            onSendMessage(messageInput, pendingImage)
                            messageInput = ""
                            pendingImage = null
                            pendingBitmap = null
                            rawPickedBytes = null
                        }
                    }

                    UMeTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        placeholder = "Type a message...",
                        singleLine = true,
                        enabled = !isSending,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendCurrentMessage() }),
                        modifier = Modifier
                            .weight(1f)
                            .onPreviewKeyEvent { event ->
                                val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                                if (UserSettingsStore.current.enterToSend &&
                                    event.type == KeyEventType.KeyDown &&
                                    isEnter &&
                                    !event.isShiftPressed &&
                                    (messageInput.isNotBlank() || pendingImage != null) &&
                                    !isSending
                                ) {
                                    sendCurrentMessage()
                                    true
                                } else false
                            }
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val canSend = (messageInput.isNotBlank() || pendingImage != null) && !isSending
                    IconButton(
                        onClick = sendCurrentMessage,
                        enabled = canSend,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            UMeIcon(
                                type = UMeIconType.SEND,
                                size = 20.dp,
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                contentDescription = "Send"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: Message,
    isMe: Boolean,
    onImageClick: (String) -> Unit
) {
    val timeLabel = remember(message.createdAt) { formatMessageTime(message.createdAt) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMe) 18.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 18.dp
            ),
            color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!isMe) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }

                if (!message.imageUrl.isNullOrBlank()) {
                    UMeRemoteImage(
                        url = message.imageUrl,
                        contentDescription = "Photo message",
                        dynamicAspectRatio = true,
                        minHeight = 100.dp,
                        maxHeight = 280.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onImageClick(message.imageUrl) }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (message.content.isNotBlank() && !(message.content == "Photo" && !message.imageUrl.isNullOrBlank())) {
                    SelectionContainer {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (timeLabel.isNotBlank()) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMe) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                    if (isMe) {
                        Text(
                            text = when (message.status) {
                                MessageStatus.SENT -> "• Sent"
                                MessageStatus.DELIVERED -> "• Delivered"
                                MessageStatus.READ -> "• Seen"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}
