package com.lamidaz.ume.features.friends.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.onError
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.features.friends.domain.model.FriendshipStatus
import com.lamidaz.ume.features.friends.domain.model.FriendshipUser
import com.lamidaz.ume.features.friends.domain.repository.FriendsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class FriendsTab(val label: String) {
    DISCOVER("Discover"),
    REQUESTS("Requests"),
    FRIENDS("Friends"),
    SENT("Sent")
}

class FriendsViewModel(
    private val repository: FriendsRepository,
    private val currentUserId: String? = null,
    private val onRelationshipsChanged: () -> Unit = {}
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(FriendsTab.DISCOVER)
    val selectedTab: StateFlow<FriendsTab> = _selectedTab.asStateFlow()

    private val _allUsers = MutableStateFlow<List<FriendshipUser>>(emptyList())
    val allUsers: StateFlow<List<FriendshipUser>> = _allUsers.asStateFlow()

    private val _incomingRequests = MutableStateFlow<List<FriendshipUser>>(emptyList())
    val incomingRequests: StateFlow<List<FriendshipUser>> = _incomingRequests.asStateFlow()

    private val _friends = MutableStateFlow<List<FriendshipUser>>(emptyList())
    val friends: StateFlow<List<FriendshipUser>> = _friends.asStateFlow()

    private val _sentRequests = MutableStateFlow<List<FriendshipUser>>(emptyList())
    val sentRequests: StateFlow<List<FriendshipUser>> = _sentRequests.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        refreshAll()
    }

    fun selectTab(tab: FriendsTab) {
        _selectedTab.value = tab
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchUsers(query)
    }

    fun refreshAll() {
        viewModelScope.launch {
            _isLoading.value = true
            searchUsersInternal(_searchQuery.value)
            repository.getPendingRequests().onSuccess { _incomingRequests.value = it }
            repository.getFriends().onSuccess { _friends.value = it }
            repository.getSentRequests().onSuccess { _sentRequests.value = it }
            _isLoading.value = false
            onRelationshipsChanged()
        }
    }

    private suspend fun searchUsersInternal(query: String) {
        val result = repository.searchUsers(query)
        result.onSuccess { list ->
            _allUsers.value = list.filter { it.userId != currentUserId }
        }.onError { err ->
            _feedbackMessage.value = err.userMessage("Couldn't search people right now.")
        }
    }

    fun searchUsers(query: String) {
        viewModelScope.launch {
            _isLoading.value = true
            searchUsersInternal(query)
            _isLoading.value = false
        }
    }

    fun sendFriendRequest(targetUserId: String) {
        if (targetUserId.isBlank() || targetUserId == currentUserId) {
            _feedbackMessage.value = "You can't send a friend request to yourself."
            return
        }

        viewModelScope.launch {
            val result = repository.sendFriendRequest(targetUserId)
            result.onSuccess { friendshipId ->
                _allUsers.value = _allUsers.value.map { user ->
                    if (user.userId == targetUserId) {
                        user.copy(status = FriendshipStatus.PENDING_OUTGOING, friendshipId = friendshipId)
                    } else user
                }
                refreshAll()
            }.onError { err ->
                _feedbackMessage.value = err.userMessage("Couldn't send friend request.")
            }
        }
    }

    fun acceptRequest(user: FriendshipUser) {
        val fId = user.friendshipId ?: return
        viewModelScope.launch {
            val result = repository.acceptFriendRequest(fId)
            result.onSuccess {
                refreshAll()
            }.onError { err ->
                _feedbackMessage.value = err.userMessage("Couldn't accept this friend request.")
            }
        }
    }

    fun declineOrRemove(user: FriendshipUser) {
        val fId = user.friendshipId ?: return
        viewModelScope.launch {
            val result = repository.rejectFriendRequest(fId)
            result.onSuccess {
                refreshAll()
            }.onError { err ->
                _feedbackMessage.value = err.userMessage("Couldn't update connection.")
            }
        }
    }

    private fun AppError.userMessage(fallback: String): String {
        return when (this) {
            is AppError.Generic -> message
            is AppError.Auth.Unauthorized -> "Please sign in again."
            else -> fallback
        }
    }
}
