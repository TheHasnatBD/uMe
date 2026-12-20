package com.lamidaz.ume.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.onError
import com.lamidaz.ume.core.domain.onSuccess
import com.lamidaz.ume.features.auth.domain.model.AuthState
import com.lamidaz.ume.features.auth.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AuthScreenType {
    LOGIN, SIGN_UP, FORGOT_PASSWORD, EMAIL_VERIFICATION
}

class AuthViewModel(
    private val repository: AuthRepository
) : ViewModel() {

    val authState: StateFlow<AuthState> = repository.authState

    private val _currentAuthScreen = MutableStateFlow(AuthScreenType.LOGIN)
    val currentAuthScreen: StateFlow<AuthScreenType> = _currentAuthScreen.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun navigateTo(screenType: AuthScreenType) {
        _errorMessage.value = null
        _currentAuthScreen.value = screenType
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun extractErrorMessage(err: AppError): String {
        return when (err) {
            is AppError.Auth.GenericAuth -> err.message
            is AppError.Auth.InvalidCredentials -> "Invalid email address or password"
            is AppError.Auth.UserNotFound -> "User account not found"
            is AppError.Auth.Unauthorized -> "Unauthorized access"
            is AppError.Auth.SessionExpired -> "Session expired. Please sign in again"
            else -> err.toString()
        }
    }

    fun signIn(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) {
            _errorMessage.value = "Please fill in all required fields."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.signIn(email, pass)
            _isLoading.value = false
            result.onError { err ->
                _errorMessage.value = extractErrorMessage(err)
            }
        }
    }

    fun signUp(email: String, pass: String, confirmPass: String, username: String, displayName: String) {
        if (email.isBlank() || pass.isBlank() || username.isBlank() || displayName.isBlank()) {
            _errorMessage.value = "Please fill in all fields."
            return
        }
        if (pass != confirmPass) {
            _errorMessage.value = "Passwords do not match."
            return
        }
        val minPass = com.lamidaz.ume.core.config.AppConstants.Limits.PASSWORD_MIN_LENGTH
        if (pass.length < minPass) {
            _errorMessage.value = "Password must be at least $minPass characters long."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.signUp(email, pass, username, displayName)
            _isLoading.value = false
            result.onSuccess {
                val currentAuth = repository.authState.value
                if (currentAuth is AuthState.VerificationSent) {
                    _currentAuthScreen.value = AuthScreenType.EMAIL_VERIFICATION
                }
            }.onError { err ->
                _errorMessage.value = extractErrorMessage(err)
            }
        }
    }

    fun resetPassword(email: String) {
        if (email.isBlank()) {
            _errorMessage.value = "Please enter your email address."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.resetPassword(email)
            _isLoading.value = false
            result.onError { err ->
                _errorMessage.value = extractErrorMessage(err)
            }
        }
    }

    fun resendVerification(email: String) {
        viewModelScope.launch {
            _isLoading.value = true
            repository.resendEmailVerification(email)
            _isLoading.value = false
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.signInWithGoogle()
            _isLoading.value = false
            result.onError { err ->
                _errorMessage.value = extractErrorMessage(err)
            }
        }
    }

    fun signInWithApple() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = repository.signInWithApple()
            _isLoading.value = false
            result.onError { err ->
                _errorMessage.value = extractErrorMessage(err)
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
        }
    }

    fun applyProfileUpdate(
        displayName: String,
        username: String,
        bio: String?,
        avatarUrl: String?
    ) {
        repository.updateCachedUser(
            displayName = displayName,
            username = username,
            bio = bio,
            avatarUrl = avatarUrl
        )
    }
}
