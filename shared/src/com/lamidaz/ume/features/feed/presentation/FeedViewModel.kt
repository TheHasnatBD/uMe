package com.lamidaz.ume.features.feed.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.onError
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.core.media.CompressedImage
import com.lamidaz.ume.core.media.MediaStorageRepository
import com.lamidaz.ume.core.media.MediaUploadTarget
import com.lamidaz.ume.features.feed.domain.model.Comment
import com.lamidaz.ume.features.feed.domain.model.Post
import com.lamidaz.ume.features.feed.domain.repository.FeedRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FeedViewModel(
    private val repository: FeedRepository
) : ViewModel() {

    private val _posts = MutableStateFlow<List<Post>>(emptyList())
    val posts: StateFlow<List<Post>> = _posts.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isPosting = MutableStateFlow(false)
    val isPosting: StateFlow<Boolean> = _isPosting.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _activeCommentsPostId = MutableStateFlow<String?>(null)
    val activeCommentsPostId: StateFlow<String?> = _activeCommentsPostId.asStateFlow()

    private val _comments = MutableStateFlow<List<Comment>>(emptyList())
    val comments: StateFlow<List<Comment>> = _comments.asStateFlow()

    private val _isLoadingComments = MutableStateFlow(false)
    val isLoadingComments: StateFlow<Boolean> = _isLoadingComments.asStateFlow()

    init {
        loadHomeFeed()
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun loadHomeFeed() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.getHomeFeed(page = 0)
            _isLoading.value = false
            result.onSuccess { list ->
                _posts.value = list
            }.onError { err ->
                _errorMessage.value = err.userMessage("Couldn't load your feed.")
            }
        }
    }

    fun createPost(
        content: String,
        compressedImage: CompressedImage? = null,
        onPosted: () -> Unit = {}
    ) {
        if (content.isBlank() && compressedImage == null) return

        viewModelScope.launch {
            _isPosting.value = true
            _errorMessage.value = null

            var uploadedUrl: String? = null
            if (compressedImage != null) {
                val uploadResult = MediaStorageRepository.uploadImage(
                    compressed = compressedImage,
                    target = MediaUploadTarget.POST
                )
                var uploadFailed = false
                uploadResult.onSuccess { url ->
                    uploadedUrl = url
                }.onError { err ->
                    _errorMessage.value = err.userMessage("Couldn't upload your photo.")
                    uploadFailed = true
                }
                if (uploadFailed) {
                    _isPosting.value = false
                    return@launch
                }
            }

            val result = repository.createPost(content.trim(), uploadedUrl)
            _isPosting.value = false
            result.onSuccess { newPost ->
                _posts.value = listOf(newPost) + _posts.value
                onPosted()
            }.onError { err ->
                _errorMessage.value = err.userMessage("Couldn't share your post.")
            }
        }
    }

    fun updatePost(postId: String, newContent: String, onUpdated: () -> Unit = {}) {
        val clean = newContent.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val previous = _posts.value
            _posts.value = previous.map { post ->
                if (post.id == postId) post.copy(content = clean) else post
            }
            val result = repository.updatePost(postId, clean)
            result.onSuccess {
                onUpdated()
            }.onError { err ->
                _posts.value = previous
                _errorMessage.value = err.userMessage("Couldn't update this post.")
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val previous = _posts.value
            _posts.value = previous.filterNot { it.id == postId }
            val result = repository.deletePost(postId)
            result.onError { err ->
                _posts.value = previous
                _errorMessage.value = err.userMessage("Couldn't delete this post.")
            }
        }
    }

    fun toggleLike(postId: String, currentlyLiked: Boolean) {
        viewModelScope.launch {
            val previous = _posts.value
            _posts.value = previous.map { post ->
                if (post.id == postId) {
                    val newLikedState = !currentlyLiked
                    val newCount = if (newLikedState) post.likesCount + 1 else maxOf(0, post.likesCount - 1)
                    post.copy(likesCount = newCount, isLikedByMe = newLikedState)
                } else post
            }
            val result = repository.toggleLikePost(postId, currentlyLiked)
            result.onError {
                _posts.value = previous
            }
        }
    }

    fun openComments(postId: String) {
        _activeCommentsPostId.value = postId
        _comments.value = emptyList()
        viewModelScope.launch {
            _isLoadingComments.value = true
            val result = repository.getComments(postId)
            _isLoadingComments.value = false
            result.onSuccess { list ->
                _comments.value = list
            }
        }
    }

    fun closeComments() {
        _activeCommentsPostId.value = null
        _comments.value = emptyList()
    }

    fun addComment(postId: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val result = repository.addComment(postId, content)
            result.onSuccess { newComment ->
                _comments.value = _comments.value + newComment
                _posts.value = _posts.value.map { post ->
                    if (post.id == postId) post.copy(commentsCount = post.commentsCount + 1) else post
                }
            }.onError { err ->
                _errorMessage.value = err.userMessage("Couldn't post your comment.")
            }
        }
    }

    private fun AppError.userMessage(fallback: String): String {
        return when (this) {
            is AppError.Generic -> message
            is AppError.Auth.Unauthorized -> "Please sign in again to continue."
            is AppError.Network.NoConnection -> "Please check your internet connection."
            else -> fallback
        }
    }
}
