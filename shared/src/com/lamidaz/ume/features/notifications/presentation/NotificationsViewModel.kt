package com.lamidaz.ume.features.notifications.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.features.notifications.domain.model.Notification
import com.lamidaz.ume.features.notifications.domain.model.NotificationPreferences
import com.lamidaz.ume.features.notifications.domain.repository.NotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationsViewModel(
    private val repository: NotificationRepository,
    private val onUnreadChanged: () -> Unit = {}
) : ViewModel() {

    private val _notifications = MutableStateFlow<List<Notification>>(emptyList())
    val notifications: StateFlow<List<Notification>> = _notifications.asStateFlow()

    private val _preferences = MutableStateFlow(NotificationPreferences())
    val preferences: StateFlow<NotificationPreferences> = _preferences.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadNotifications()
        loadPreferences()
    }

    fun loadNotifications() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.getNotifications()
            _isLoading.value = false
            result.onSuccess { list ->
                _notifications.value = list
                onUnreadChanged()
            }
        }
    }

    fun loadPreferences() {
        viewModelScope.launch {
            repository.getPreferences().onSuccess { prefs ->
                _preferences.value = prefs
            }
        }
    }

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            _notifications.value = _notifications.value.map {
                if (it.id == notificationId) it.copy(isRead = true) else it
            }
            repository.markAsRead(notificationId)
            onUnreadChanged()
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            _notifications.value = _notifications.value.map { it.copy(isRead = true) }
            repository.markAllAsRead()
            onUnreadChanged()
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            val previous = _notifications.value
            _notifications.value = previous.filterNot { it.id == notificationId }
            val result = repository.deleteNotification(notificationId)
            if (result.isError()) {
                _notifications.value = previous
            }
            onUnreadChanged()
        }
    }

    fun updatePreferences(newPrefs: NotificationPreferences) {
        viewModelScope.launch {
            _preferences.value = newPrefs
            repository.updatePreferences(newPrefs)
        }
    }
}
