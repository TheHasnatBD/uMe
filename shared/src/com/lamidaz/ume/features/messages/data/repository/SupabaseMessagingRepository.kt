package com.lamidaz.ume.features.messages.data.repository

import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.data.toFriendlyMessage
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.core.util.parseEpochMillis
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import com.lamidaz.ume.features.messages.domain.model.Conversation
import com.lamidaz.ume.features.messages.domain.model.ConversationType
import com.lamidaz.ume.features.messages.domain.model.Message
import com.lamidaz.ume.features.messages.domain.model.MessageStatus
import com.lamidaz.ume.features.messages.domain.repository.MessagingRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.ExperimentalTime

class SupabaseMessagingRepository : MessagingRepository {

    private val liveMessageFlow = MutableSharedFlow<Message>(extraBufferCapacity = 64)
    private val liveTypingFlow = MutableSharedFlow<String?>(extraBufferCapacity = 16)

    override suspend fun getConversations(): AppResult<List<Conversation>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        val currentUserId = client.auth.currentUserOrNull()?.id
            ?: return AppResult.Success(emptyList())

        return try {
            val myParticipantRows = client.postgrest["conversation_participants"]
                .select {
                    filter {
                        eq("user_id", currentUserId)
                    }
                }.decodeList<JsonObject>()

            if (myParticipantRows.isEmpty()) return AppResult.Success(emptyList())

            val lastReadByConv = myParticipantRows.mapNotNull { row ->
                val convId = row["conversation_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val readMs = parseEpochMillis(row["last_read_at"]?.jsonPrimitive?.contentOrNull)
                convId to readMs
            }.toMap()

            val convIds = lastReadByConv.keys.toList()
            if (convIds.isEmpty()) return AppResult.Success(emptyList())

            // Fetch all participants in those conversations so we can show real peer names & avatars
            val allParticipants = try {
                client.postgrest["conversation_participants"].select {
                    filter {
                        isIn("conversation_id", convIds)
                    }
                }.decodeList<JsonObject>()
            } catch (_: Throwable) {
                emptyList()
            }

            val peerIdByConv = mutableMapOf<String, String>()
            allParticipants.forEach { row ->
                val convId = row["conversation_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val uid = row["user_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                if (uid != currentUserId && !peerIdByConv.containsKey(convId)) {
                    peerIdByConv[convId] = uid
                }
            }

            val peerProfiles = UserProfileCache.fetchProfiles(peerIdByConv.values)

            // Fetch unread message counts per conversation
            val unreadCountByConv = try {
                val otherMessages = client.postgrest["messages"].select {
                    filter {
                        isIn("conversation_id", convIds)
                        neq("sender_id", currentUserId)
                    }
                }.decodeList<JsonObject>()

                otherMessages.groupBy { it["conversation_id"]?.jsonPrimitive?.contentOrNull ?: "" }
                    .mapValues { (convId, msgs) ->
                        val lastRead = lastReadByConv[convId] ?: 0L
                        msgs.count { msg ->
                            parseEpochMillis(msg["created_at"]?.jsonPrimitive?.contentOrNull) > lastRead
                        }
                    }
            } catch (_: Throwable) {
                emptyMap()
            }

            val convResponse = client.postgrest["conversations"]
                .select {
                    filter {
                        isIn("id", convIds)
                    }
                    order("last_message_at", Order.DESCENDING)
                }

            val list = convResponse.decodeList<JsonObject>().map { obj ->
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: ""
                val typeStr = obj["type"]?.jsonPrimitive?.contentOrNull ?: "DIRECT"
                val isGroup = typeStr == "GROUP"
                val peerId = peerIdByConv[id]
                val peerProfile = peerId?.let { peerProfiles[it] }

                val rawName = obj["name"]?.jsonPrimitive?.contentOrNull
                val resolvedTitle = if (!isGroup && peerProfile != null) {
                    peerProfile.displayName
                } else {
                    rawName?.takeIf { it.isNotBlank() && it != "Direct Chat" && it != "Direct Message" }
                        ?: peerProfile?.displayName
                        ?: "Chat"
                }

                val avatarUrl = if (!isGroup) peerProfile?.avatarUrl else obj["avatar_url"]?.jsonPrimitive?.contentOrNull
                val lastMsg = obj["last_message_text"]?.jsonPrimitive?.contentOrNull
                val lastMsgAt = parseEpochMillis(obj["last_message_at"]?.jsonPrimitive?.contentOrNull)

                Conversation(
                    id = id,
                    title = resolvedTitle,
                    avatarUrl = avatarUrl,
                    type = if (isGroup) ConversationType.GROUP else ConversationType.DIRECT,
                    lastMessageText = lastMsg,
                    lastMessageAt = lastMsgAt,
                    unreadCount = unreadCountByConv[id] ?: 0,
                    isOnline = peerProfile?.isOnline ?: false,
                    lastSeenIso = peerProfile?.lastSeenIso,
                    otherUserId = if (!isGroup) peerId else null
                )
            }
            AppResult.Success(list)
        } catch (_: Throwable) {
            AppResult.Success(emptyList())
        }
    }

    override suspend fun getMessages(conversationId: String, page: Int): AppResult<List<Message>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        val currentUserId = client.auth.currentUserOrNull()?.id

        return try {
            val response = client.postgrest["messages"]
                .select {
                    filter {
                        eq("conversation_id", conversationId)
                    }
                    order("created_at", Order.ASCENDING)
                }

            val rows = response.decodeList<JsonObject>()
            val senderIds = rows.mapNotNull { it["sender_id"]?.jsonPrimitive?.contentOrNull }.distinct()
            val profiles = UserProfileCache.fetchProfiles(senderIds)

            val remoteList = rows.map { obj ->
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: ""
                val senderId = obj["sender_id"]?.jsonPrimitive?.contentOrNull ?: ""
                val content = obj["content"]?.jsonPrimitive?.contentOrNull ?: ""
                val imageUrl = obj["image_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val replyToId = obj["reply_to_message_id"]?.jsonPrimitive?.contentOrNull
                val createdAt = parseEpochMillis(obj["created_at"]?.jsonPrimitive?.contentOrNull)
                val profile = profiles[senderId]

                val senderName = if (senderId == currentUserId) {
                    "You"
                } else {
                    profile?.displayName ?: "Member"
                }

                Message(
                    id = id,
                    conversationId = conversationId,
                    senderId = senderId,
                    senderName = senderName,
                    senderAvatarUrl = profile?.avatarUrl,
                    content = content,
                    imageUrl = imageUrl,
                    replyToMessageId = replyToId,
                    status = MessageStatus.READ,
                    createdAt = createdAt
                )
            }
            AppResult.Success(remoteList)
        } catch (_: Throwable) {
            AppResult.Success(emptyList())
        }
    }

    override suspend fun sendMessage(
        conversationId: String,
        content: String,
        imageUrl: String?,
        replyToId: String?
    ): AppResult<Message, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        val senderId = currentUser.id
        val profile = UserProfileCache.fetchProfile(senderId)
        val senderName = profile?.displayName ?: "You"
        val finalContent = content.trim().ifBlank { if (!imageUrl.isNullOrBlank()) "Photo" else "" }

        return try {
            val response = client.postgrest["messages"].insert(
                buildJsonObject {
                    put("conversation_id", conversationId)
                    put("sender_id", senderId)
                    put("content", finalContent)
                    if (!imageUrl.isNullOrBlank()) put("image_url", imageUrl)
                    if (!replyToId.isNullOrBlank()) put("reply_to_message_id", replyToId)
                }
            ) {
                select()
            }

            val json = response.decodeSingle<JsonObject>()
            val createdId = json["id"]?.jsonPrimitive?.contentOrNull ?: ""
            val createdAt = parseEpochMillis(json["created_at"]?.jsonPrimitive?.contentOrNull)

            markAsRead(conversationId)

            val newMessage = Message(
                id = createdId,
                conversationId = conversationId,
                senderId = senderId,
                senderName = senderName,
                senderAvatarUrl = profile?.avatarUrl,
                content = finalContent,
                imageUrl = imageUrl?.takeIf { it.isNotBlank() },
                replyToMessageId = replyToId,
                status = MessageStatus.SENT,
                createdAt = createdAt
            )

            liveMessageFlow.tryEmit(newMessage)
            AppResult.Success(newMessage)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't send your message."), e))
        }
    }

    override suspend fun toggleReaction(messageId: String, emoji: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client ?: return AppResult.Success(Unit)
        val currentUser = client.auth.currentUserOrNull() ?: return AppResult.Success(Unit)

        return try {
            client.postgrest["message_reactions"].insert(
                buildJsonObject {
                    put("message_id", messageId)
                    put("user_id", currentUser.id)
                    put("emoji", emoji)
                }
            )
            AppResult.Success(Unit)
        } catch (_: Throwable) {
            AppResult.Success(Unit)
        }
    }

    @OptIn(ExperimentalTime::class)
    override suspend fun markAsRead(conversationId: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client ?: return AppResult.Success(Unit)
        val currentUser = client.auth.currentUserOrNull() ?: return AppResult.Success(Unit)

        return try {
            client.postgrest["conversation_participants"].update(
                buildJsonObject {
                    put("last_read_at", Clock.System.now().toString())
                }
            ) {
                filter {
                    eq("conversation_id", conversationId)
                    eq("user_id", currentUser.id)
                }
            }
            AppResult.Success(Unit)
        } catch (_: Throwable) {
            AppResult.Success(Unit)
        }
    }

    override suspend fun startDirectConversation(targetUserId: String): AppResult<Conversation, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        if (targetUserId == currentUser.id) {
            return AppResult.Error(AppError.Generic("You can't start a chat with yourself."))
        }

        val targetProfile = UserProfileCache.fetchProfile(targetUserId)

        return try {
            // Reuse existing direct conversation if one already exists
            val existingConvs = getConversations().getOrNull().orEmpty()
            val match = existingConvs.firstOrNull {
                it.type == ConversationType.DIRECT && it.otherUserId == targetUserId
            }
            if (match != null) {
                return AppResult.Success(match)
            }

            val response = client.postgrest["conversations"].insert(
                buildJsonObject {
                    put("type", "DIRECT")
                    put("name", targetProfile?.displayName ?: "Chat")
                }
            ) {
                select()
            }

            val json = response.decodeSingle<JsonObject>()
            val convId = json["id"]?.jsonPrimitive?.contentOrNull ?: ""

            client.postgrest["conversation_participants"].insert(
                buildJsonObject {
                    put("conversation_id", convId)
                    put("user_id", currentUser.id)
                }
            )
            client.postgrest["conversation_participants"].insert(
                buildJsonObject {
                    put("conversation_id", convId)
                    put("user_id", targetUserId)
                }
            )

            val newConv = Conversation(
                id = convId,
                title = targetProfile?.displayName ?: "Chat",
                avatarUrl = targetProfile?.avatarUrl,
                type = ConversationType.DIRECT,
                isOnline = targetProfile?.isOnline ?: false,
                lastSeenIso = targetProfile?.lastSeenIso,
                otherUserId = targetUserId
            )
            AppResult.Success(newConv)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't start this conversation."), e))
        }
    }

    override fun observeMessages(conversationId: String): Flow<Message> {
        val localStream = liveMessageFlow.filter { it.conversationId == conversationId }

        val remotePollStream = flow {
            val client = SupabaseClientProvider.client ?: return@flow
            val seenIds = mutableSetOf<String>()

            // Seed known IDs quickly; if a message arrives right during open, the loop emits it immediately
            try {
                val initialRows = client.postgrest["messages"].select {
                    filter {
                        eq("conversation_id", conversationId)
                    }
                    order("created_at", Order.DESCENDING)
                    limit(AppConstants.Limits.CHAT_HISTORY_LIMIT)
                }.decodeList<JsonObject>()

                initialRows.forEach { row ->
                    row["id"]?.jsonPrimitive?.contentOrNull?.let { seenIds.add(it) }
                }
            } catch (_: Throwable) {}

            while (currentCoroutineContext().isActive) {
                delay(AppConstants.Timing.CHAT_MESSAGE_POLL_MS.milliseconds)
                try {
                    val currentUserId = client.auth.currentUserOrNull()?.id
                    // Fetch latest messages ordered DESC with NO fragile timestamp URL filter
                    val latestRows = client.postgrest[AppConstants.DatabaseTables.MESSAGES].select {
                        filter {
                            eq("conversation_id", conversationId)
                        }
                        order("created_at", Order.DESCENDING)
                        limit(AppConstants.Limits.CHAT_HISTORY_LIMIT)
                    }.decodeList<JsonObject>().reversed()

                    val unseenRows = latestRows.filter { obj ->
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@filter false
                        id !in seenIds
                    }

                    if (unseenRows.isNotEmpty()) {
                        val senderIds = unseenRows
                            .mapNotNull { it["sender_id"]?.jsonPrimitive?.contentOrNull }
                            .distinct()
                        val profiles = UserProfileCache.fetchProfiles(senderIds)

                        unseenRows.forEach { obj ->
                            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                            if (!seenIds.add(id)) return@forEach

                            val senderId = obj["sender_id"]?.jsonPrimitive?.contentOrNull ?: ""
                            val content = obj["content"]?.jsonPrimitive?.contentOrNull ?: ""
                            val imageUrl = obj["image_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                            val replyToId = obj["reply_to_message_id"]?.jsonPrimitive?.contentOrNull
                            val createdAtIso = obj["created_at"]?.jsonPrimitive?.contentOrNull
                            val profile = profiles[senderId]
                            val senderName = if (senderId == currentUserId) {
                                "You"
                            } else {
                                profile?.displayName ?: "Member"
                            }

                            emit(
                                Message(
                                    id = id,
                                    conversationId = conversationId,
                                    senderId = senderId,
                                    senderName = senderName,
                                    senderAvatarUrl = profile?.avatarUrl,
                                    content = content,
                                    imageUrl = imageUrl,
                                    replyToMessageId = replyToId,
                                    status = MessageStatus.READ,
                                    createdAt = parseEpochMillis(createdAtIso)
                                )
                            )
                        }
                    }
                } catch (_: Throwable) {
                    // Retry silently on the next tick
                }
            }
        }

        return merge(localStream, remotePollStream)
    }

    override fun observeTyping(conversationId: String): Flow<String?> {
        return liveTypingFlow.asSharedFlow()
    }
}
