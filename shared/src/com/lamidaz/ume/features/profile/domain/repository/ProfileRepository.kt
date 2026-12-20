package com.lamidaz.ume.features.profile.domain.repository

import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.core.domain.model.User

interface ProfileRepository {
    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String?,
        avatarUrl: String?
    ): AppResult<Unit, AppError>

    suspend fun getUserProfile(userId: String): AppResult<User, AppError>
}
