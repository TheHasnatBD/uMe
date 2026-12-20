package com.lamidaz.ume.features.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.onError
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.core.media.CompressedImage
import com.lamidaz.ume.core.media.MediaStorageRepository
import com.lamidaz.ume.core.media.MediaUploadTarget
import com.lamidaz.ume.features.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: ProfileRepository
) : ViewModel() {

    private val _isUpdating = MutableStateFlow(false)
    val isUpdating: StateFlow<Boolean> = _isUpdating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearMessages() {
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String?,
        existingAvatarUrl: String?,
        newAvatarImage: CompressedImage? = null,
        onSuccessCallback: (displayName: String, username: String, bio: String?, avatarUrl: String?) -> Unit
    ) {
        val cleanName = displayName.trim()
        val cleanUsername = username.trim().removePrefix("@").lowercase()

        when {
            cleanName.isBlank() -> {
                _errorMessage.value = "Please enter your display name."
                return
            }
            cleanUsername.length < com.lamidaz.ume.core.config.AppConstants.Limits.USERNAME_MIN_LENGTH -> {
                _errorMessage.value = "Username must be at least ${com.lamidaz.ume.core.config.AppConstants.Limits.USERNAME_MIN_LENGTH} characters."
                return
            }
            !cleanUsername.matches(Regex("^[a-z0-9._]+$")) -> {
                _errorMessage.value = "Username can only contain letters, numbers, dots, and underscores."
                return
            }
        }

        viewModelScope.launch {
            _isUpdating.value = true
            _errorMessage.value = null
            _statusMessage.value = null

            var finalAvatarUrl = existingAvatarUrl?.trim()?.ifBlank { null }
            if (newAvatarImage != null) {
                _statusMessage.value = "Uploading photo..."
                var uploadFailed = false
                MediaStorageRepository.uploadImage(
                    compressed = newAvatarImage,
                    target = MediaUploadTarget.AVATAR
                ).onSuccess { uploadedUrl ->
                    finalAvatarUrl = uploadedUrl
                }.onError { err ->
                    _errorMessage.value = err.userMessage("Couldn't upload profile photo.")
                    uploadFailed = true
                }
                if (uploadFailed) {
                    _isUpdating.value = false
                    _statusMessage.value = null
                    return@launch
                }
            }

            _statusMessage.value = "Saving profile..."
            val cleanBio = bio?.trim()?.ifBlank { null }
            val result = repository.updateProfile(
                displayName = cleanName,
                username = cleanUsername,
                bio = cleanBio,
                avatarUrl = finalAvatarUrl
            )
            _isUpdating.value = false
            _statusMessage.value = null

            result.onSuccess {
                onSuccessCallback(cleanName, cleanUsername, cleanBio, finalAvatarUrl)
            }.onError { err ->
                _errorMessage.value = err.userMessage("Couldn't save your profile. Please try again.")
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
