package com.lamidaz.ume.features.notifications.data.repository

import com.lamidaz.ume.core.data.toFriendlyMessage
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.core.util.parseEpochMillis
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import com.lamidaz.ume.features.notifications.domain.model.Notification
import com.lamidaz.ume.features.notifications.domain.model.NotificationPreferences
import com.lamidaz.ume.features.notifications.domain.model.NotificationType
import com.lamidaz.ume.features.notifications.domain.repository.NotificationRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabaseNotificationRepository : NotificationRepository {

    override suspend fun getNotifications(): AppResult<List<Notification>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Success(emptyList())

        return try {
            val response = client.postgrest["notifications"]
                .select {
                    filter {
                        eq("user_id", currentUser.id)
                    }
                    order("created_at", Order.DESCENDING)
                    limit(40)
                }

            val list = response.decodeList<JsonObject>().map { obj ->
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: ""
                val actorId = obj["actor_id"]?.jsonPrimitive?.contentOrNull
                val typeStr = obj["type"]?.jsonPrimitive?.contentOrNull ?: "SYSTEM"
                val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "Update"
                val msg = obj["message"]?.jsonPrimitive?.contentOrNull ?: ""
                val isRead = obj["is_read"]?.jsonPrimitive?.booleanOrNull ?: false
                val createdAt = parseEpochMillis(obj["created_at"]?.jsonPrimitive?.contentOrNull)

                val type = when (typeStr) {
                    "FRIEND_REQUEST" -> NotificationType.FRIEND_REQUEST
                    "LIKE" -> NotificationType.LIKE
                    "COMMENT" -> NotificationType.COMMENT
                    "MESSAGE" -> NotificationType.MESSAGE
                    else -> NotificationType.SYSTEM
                }

                Notification(
                    id = id,
                    userId = currentUser.id,
                    actorId = actorId,
                    type = type,
                    title = title,
                    message = msg,
                    isRead = isRead,
                    createdAt = createdAt
                )
            }
            AppResult.Success(list)
        } catch (_: Throwable) {
            AppResult.Success(emptyList())
        }
    }

    override suspend fun markAsRead(notificationId: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client ?: return AppResult.Success(Unit)

        return try {
            client.postgrest["notifications"].update(
                buildJsonObject {
                    put("is_read", true)
                }
            ) {
                filter {
                    eq("id", notificationId)
                }
            }
            AppResult.Success(Unit)
        } catch (_: Throwable) {
            AppResult.Success(Unit)
        }
    }

    override suspend fun markAllAsRead(): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client ?: return AppResult.Success(Unit)
        val currentUser = client.auth.currentUserOrNull() ?: return AppResult.Success(Unit)

        return try {
            client.postgrest["notifications"].update(
                buildJsonObject {
                    put("is_read", true)
                }
            ) {
                filter {
                    eq("user_id", currentUser.id)
                    eq("is_read", false)
                }
            }
            AppResult.Success(Unit)
        } catch (_: Throwable) {
            AppResult.Success(Unit)
        }
    }

    override suspend fun deleteNotification(notificationId: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client ?: return AppResult.Success(Unit)
        val currentUser = client.auth.currentUserOrNull() ?: return AppResult.Success(Unit)

        return try {
            client.postgrest["notifications"].delete {
                filter {
                    eq("id", notificationId)
                    eq("user_id", currentUser.id)
                }
            }
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't delete notification."), e))
        }
    }

    override suspend fun getPreferences(): AppResult<NotificationPreferences, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(NotificationPreferences())

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Success(NotificationPreferences())

        return try {
            val response = client.postgrest["notification_preferences"]
                .select {
                    filter {
                        eq("user_id", currentUser.id)
                    }
                }

            val list = response.decodeList<JsonObject>()
            if (list.isNotEmpty()) {
                val obj = list.first()
                AppResult.Success(
                    NotificationPreferences(
                        pushEnabled = obj["push_enabled"]?.jsonPrimitive?.booleanOrNull ?: true,
                        emailEnabled = obj["email_enabled"]?.jsonPrimitive?.booleanOrNull ?: true,
                        likesEnabled = obj["likes_enabled"]?.jsonPrimitive?.booleanOrNull ?: true,
                        commentsEnabled = obj["comments_enabled"]?.jsonPrimitive?.booleanOrNull ?: true,
                        friendRequestsEnabled = obj["friend_requests_enabled"]?.jsonPrimitive?.booleanOrNull ?: true,
                        messagesEnabled = obj["messages_enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    )
                )
            } else {
                AppResult.Success(NotificationPreferences())
            }
        } catch (_: Throwable) {
            AppResult.Success(NotificationPreferences())
        }
    }

    override suspend fun updatePreferences(preferences: NotificationPreferences): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        return try {
            client.postgrest["notification_preferences"].upsert(
                buildJsonObject {
                    put("user_id", currentUser.id)
                    put("push_enabled", preferences.pushEnabled)
                    put("email_enabled", preferences.emailEnabled)
                    put("likes_enabled", preferences.likesEnabled)
                    put("comments_enabled", preferences.commentsEnabled)
                    put("friend_requests_enabled", preferences.friendRequestsEnabled)
                    put("messages_enabled", preferences.messagesEnabled)
                }
            )
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't save notification settings."), e))
        }
    }

    override suspend fun registerPushToken(token: String, platform: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client ?: return AppResult.Success(Unit)
        val currentUser = client.auth.currentUserOrNull() ?: return AppResult.Success(Unit)

        return try {
            client.postgrest["user_push_tokens"].upsert(
                buildJsonObject {
                    put("user_id", currentUser.id)
                    put("token", token)
                    put("platform", platform)
                }
            )
            AppResult.Success(Unit)
        } catch (_: Throwable) {
            AppResult.Success(Unit)
        }
    }
}
