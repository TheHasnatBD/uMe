package com.lamidaz.ume.features.messages.domain.model

import kotlinx.serialization.Serializable

enum class ConversationType {
    DIRECT, GROUP
}

@Serializable
data class Conversation(
    val id: String,
    val title: String,
    val avatarUrl: String? = null,
    val type: ConversationType = ConversationType.DIRECT,
    val lastMessageText: String? = null,
    val lastMessageAt: Long = 0L,
    val unreadCount: Int = 0,
    val isOnline: Boolean = false,
    val lastSeenIso: String? = null,
    val typingUserName: String? = null,
    val otherUserId: String? = null
)
