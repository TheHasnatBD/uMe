package com.lamidaz.ume.features.notifications.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class NotificationPreferences(
    val pushEnabled: Boolean = true,
    val emailEnabled: Boolean = true,
    val likesEnabled: Boolean = true,
    val commentsEnabled: Boolean = true,
    val friendRequestsEnabled: Boolean = true,
    val messagesEnabled: Boolean = true
)
