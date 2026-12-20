package com.lamidaz.ume.features.messages.domain.repository

import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.messages.domain.model.Conversation
import com.lamidaz.ume.features.messages.domain.model.Message
import kotlinx.coroutines.flow.Flow

interface MessagingRepository {
    suspend fun getConversations(): AppResult<List<Conversation>, AppError>
    suspend fun getMessages(conversationId: String, page: Int = 0): AppResult<List<Message>, AppError>
    suspend fun sendMessage(
        conversationId: String,
        content: String,
        imageUrl: String? = null,
        replyToId: String? = null
    ): AppResult<Message, AppError>
    suspend fun toggleReaction(messageId: String, emoji: String): AppResult<Unit, AppError>
    suspend fun markAsRead(conversationId: String): AppResult<Unit, AppError>
    suspend fun startDirectConversation(targetUserId: String): AppResult<Conversation, AppError>
    fun observeMessages(conversationId: String): Flow<Message>
    fun observeTyping(conversationId: String): Flow<String?>
}
