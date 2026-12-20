package com.lamidaz.ume.features.notifications.domain.model

import kotlinx.serialization.Serializable

enum class NotificationType {
    FRIEND_REQUEST, LIKE, COMMENT, MESSAGE, SYSTEM
}

@Serializable
data class Notification(
    val id: String,
    val userId: String,
    val actorId: String? = null,
    val type: NotificationType,
    val title: String,
    val message: String,
    val isRead: Boolean = false,
    val createdAt: Long = 0L
)
