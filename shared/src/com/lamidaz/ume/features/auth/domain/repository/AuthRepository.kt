package com.lamidaz.ume.features.auth.domain.repository

import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.auth.domain.model.AuthState
import com.lamidaz.ume.features.auth.domain.model.AuthUser
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>

    suspend fun signUp(
        email: String,
        password: String,
        username: String,
        displayName: String
    ): AppResult<Unit, AppError>

    suspend fun signIn(
        email: String,
        password: String
    ): AppResult<AuthUser, AppError>

    suspend fun signOut(): AppResult<Unit, AppError>

    suspend fun resetPassword(email: String): AppResult<Unit, AppError>

    suspend fun resendEmailVerification(email: String): AppResult<Unit, AppError>

    suspend fun signInWithGoogle(): AppResult<Unit, AppError>

    suspend fun signInWithApple(): AppResult<Unit, AppError>

    suspend fun getCurrentUser(): AuthUser?

    fun updateCachedUser(displayName: String, username: String, bio: String?, avatarUrl: String?) {}
}
