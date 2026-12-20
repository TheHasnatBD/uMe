package com.lamidaz.ume.features.notifications.domain.repository

import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.notifications.domain.model.Notification
import com.lamidaz.ume.features.notifications.domain.model.NotificationPreferences

interface NotificationRepository {
    suspend fun getNotifications(): AppResult<List<Notification>, AppError>
    suspend fun markAsRead(notificationId: String): AppResult<Unit, AppError>
    suspend fun markAllAsRead(): AppResult<Unit, AppError>
    suspend fun deleteNotification(notificationId: String): AppResult<Unit, AppError>
    suspend fun getPreferences(): AppResult<NotificationPreferences, AppError>
    suspend fun updatePreferences(preferences: NotificationPreferences): AppResult<Unit, AppError>
    suspend fun registerPushToken(token: String, platform: String): AppResult<Unit, AppError>
}
