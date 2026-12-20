package com.lamidaz.ume.features.messages.domain.model

import kotlinx.serialization.Serializable

enum class MessageStatus {
    SENT, DELIVERED, READ
}

@Serializable
data class MessageReaction(
    val id: String,
    val messageId: String,
    val userId: String,
    val userName: String,
    val emoji: String
)

@Serializable
data class Message(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String? = null,
    val content: String,
    val imageUrl: String? = null,
    val replyToMessageId: String? = null,
    val replyToContent: String? = null,
    val status: MessageStatus = MessageStatus.SENT,
    val reactions: List<MessageReaction> = emptyList(),
    val createdAt: Long = 0L
)
