package com.lamidaz.ume.features.auth.domain.model

sealed interface AuthState {
    data object Initializing : AuthState
    data object Unauthenticated : AuthState
    data class Loading(val message: String? = null) : AuthState
    data class Authenticated(val user: AuthUser) : AuthState
    data class VerificationSent(val email: String) : AuthState
    data class PasswordResetSent(val email: String) : AuthState
    data class Error(val message: String, val cause: Throwable? = null) : AuthState
}
