package com.lamidaz.ume.core.storage

import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PhotoUploadQuality(
    val label: String,
    val description: String,
    val scaleFactor: Float,
    val qualityDelta: Int
) {
    DATA_SAVER(
        label = "Data Saver",
        description = "Smallest file size for faster uploads",
        scaleFactor = 0.7f,
        qualityDelta = -12
    ),
    BALANCED(
        label = "Balanced",
        description = "Best mix of clarity and storage saving",
        scaleFactor = 1.0f,
        qualityDelta = 0
    ),
    HIGH(
        label = "High Quality",
        description = "Sharper photos using slightly more storage",
        scaleFactor = 1.25f,
        qualityDelta = 10
    )
}

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val uploadQuality: PhotoUploadQuality = PhotoUploadQuality.BALANCED,
    val showOnlineStatus: Boolean = true,
    val allowFriendRequests: Boolean = true,
    val enterToSend: Boolean = true
)

object UserSettingsStore {
    private val storage by lazy { getSettingsStorage() }

    private const val KEY_THEME = AppConstants.SettingsKeys.THEME_MODE
    private const val KEY_QUALITY = AppConstants.SettingsKeys.UPLOAD_QUALITY
    private const val KEY_ONLINE = AppConstants.SettingsKeys.SHOW_ONLINE_STATUS
    private const val KEY_FRIEND_REQUESTS = AppConstants.SettingsKeys.ALLOW_FRIEND_REQUESTS
    private const val KEY_ENTER_SEND = AppConstants.SettingsKeys.ENTER_TO_SEND

    private val _preferences = MutableStateFlow(load())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    val current: UserPreferences
        get() = _preferences.value

    private fun load(): UserPreferences {
        val themeStr = storage.getString(KEY_THEME, AppThemeMode.SYSTEM.name)
        val theme = AppThemeMode.entries.firstOrNull { it.name == themeStr } ?: AppThemeMode.SYSTEM

        val qualityStr = storage.getString(KEY_QUALITY, PhotoUploadQuality.BALANCED.name)
        val quality = PhotoUploadQuality.entries.firstOrNull { it.name == qualityStr } ?: PhotoUploadQuality.BALANCED

        return UserPreferences(
            themeMode = theme,
            uploadQuality = quality,
            showOnlineStatus = storage.getBoolean(KEY_ONLINE, true),
            allowFriendRequests = storage.getBoolean(KEY_FRIEND_REQUESTS, true),
            enterToSend = storage.getBoolean(KEY_ENTER_SEND, true)
        )
    }

    fun setThemeMode(mode: AppThemeMode) {
        storage.putString(KEY_THEME, mode.name)
        _preferences.value = _preferences.value.copy(themeMode = mode)
    }

    fun setUploadQuality(quality: PhotoUploadQuality) {
        storage.putString(KEY_QUALITY, quality.name)
        _preferences.value = _preferences.value.copy(uploadQuality = quality)
    }

    fun setShowOnlineStatus(enabled: Boolean) {
        storage.putBoolean(KEY_ONLINE, enabled)
        _preferences.value = _preferences.value.copy(showOnlineStatus = enabled)
    }

    fun setAllowFriendRequests(enabled: Boolean) {
        storage.putBoolean(KEY_FRIEND_REQUESTS, enabled)
        _preferences.value = _preferences.value.copy(allowFriendRequests = enabled)
    }

    fun setEnterToSend(enabled: Boolean) {
        storage.putBoolean(KEY_ENTER_SEND, enabled)
        _preferences.value = _preferences.value.copy(enterToSend = enabled)
    }
}
