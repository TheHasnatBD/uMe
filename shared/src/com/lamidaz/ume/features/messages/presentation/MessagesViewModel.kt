package com.lamidaz.ume.features.messages.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamidaz.ume.core.domain.onError
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.core.media.CompressedImage
import com.lamidaz.ume.core.media.MediaStorageRepository
import com.lamidaz.ume.core.media.MediaUploadTarget
import com.lamidaz.ume.features.messages.domain.model.Conversation
import com.lamidaz.ume.features.messages.domain.model.Message
import com.lamidaz.ume.features.messages.domain.repository.MessagingRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MessagesViewModel(
    private val repository: MessagingRepository,
    private val onUnreadChanged: () -> Unit = {}
) : ViewModel() {

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _activeConversation = MutableStateFlow<Conversation?>(null)
    val activeConversation: StateFlow<Conversation?> = _activeConversation.asStateFlow()

    private val _messagesList = MutableStateFlow<List<Message>>(emptyList())
    val messagesList: StateFlow<List<Message>> = _messagesList.asStateFlow()

    private val _replyingToMessage = MutableStateFlow<Message?>(null)
    val replyingToMessage: StateFlow<Message?> = _replyingToMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var observeMessagesJob: Job? = null

    init {
        loadConversations()
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun loadConversations(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _isLoading.value = true
            val result = repository.getConversations()
            if (!silent) _isLoading.value = false
            result.onSuccess { list ->
                _conversations.value = list
                onUnreadChanged()
            }
        }
    }

    fun selectConversation(conversation: Conversation) {
        observeMessagesJob?.cancel()
        _activeConversation.value = conversation
        _replyingToMessage.value = null
        _conversations.value = _conversations.value.map {
            if (it.id == conversation.id) it.copy(unreadCount = 0) else it
        }

        observeMessagesJob = viewModelScope.launch {
            repository.markAsRead(conversation.id)
            onUnreadChanged()
            repository.getMessages(conversation.id).onSuccess { list ->
                _messagesList.value = list
            }
            repository.observeMessages(conversation.id).collect { newMsg ->
                if (newMsg.conversationId == conversation.id && _messagesList.value.none { it.id == newMsg.id }) {
                    _messagesList.value = _messagesList.value + newMsg
                    _conversations.value = _conversations.value.map { conv ->
                        if (conv.id == conversation.id) {
                            conv.copy(lastMessageText = newMsg.content, unreadCount = 0)
                        } else conv
                    }
                    repository.markAsRead(conversation.id)
                    onUnreadChanged()
                }
            }
        }
    }

    fun closeChatRoom() {
        observeMessagesJob?.cancel()
        observeMessagesJob = null
        _activeConversation.value = null
        _messagesList.value = emptyList()
        _replyingToMessage.value = null
        loadConversations()
    }

    override fun onCleared() {
        observeMessagesJob?.cancel()
        super.onCleared()
    }

    fun setReplyTo(message: Message?) {
        _replyingToMessage.value = message
    }

    fun sendMessage(content: String, compressedImage: CompressedImage? = null) {
        val activeConv = _activeConversation.value ?: return
        if (content.isBlank() && compressedImage == null) return

        val replyId = _replyingToMessage.value?.id
        viewModelScope.launch {
            _isSending.value = true
            _errorMessage.value = null

            var uploadedUrl: String? = null
            if (compressedImage != null) {
                var failed = false
                MediaStorageRepository.uploadImage(
                    compressed = compressedImage,
                    target = MediaUploadTarget.MESSAGE
                ).onSuccess { url ->
                    uploadedUrl = url
                }.onError {
                    _errorMessage.value = "Couldn't send photo. Please try again."
                    failed = true
                }
                if (failed) {
                    _isSending.value = false
                    return@launch
                }
            }

            val result = repository.sendMessage(
                conversationId = activeConv.id,
                content = content,
                imageUrl = uploadedUrl,
                replyToId = replyId
            )
            _isSending.value = false
            _replyingToMessage.value = null
            result.onSuccess { newMsg ->
                if (_messagesList.value.none { it.id == newMsg.id }) {
                    _messagesList.value = _messagesList.value + newMsg
                }
                loadConversations(silent = true)
            }.onError {
                _errorMessage.value = "Couldn't send your message. Please try again."
            }
        }
    }

    fun startDirectChat(targetUserId: String) {
        viewModelScope.launch {
            val result = repository.startDirectConversation(targetUserId)
            result.onSuccess { conv ->
                selectConversation(conv)
            }.onError {
                _errorMessage.value = "Couldn't open this conversation."
            }
        }
    }
}
