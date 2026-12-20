package com.lamidaz.ume.core.data

import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.util.parseEpochMillis
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class AppBadgeCounts(
    val unreadMessages: Int = 0,
    val pendingFriendRequests: Int = 0,
    val unreadNotifications: Int = 0
)

object BadgeCountsRepository {

    suspend fun fetchBadgeCounts(): AppBadgeCounts {
        val client = SupabaseClientProvider.client ?: return AppBadgeCounts()
        val currentUser = client.auth.currentUserOrNull() ?: return AppBadgeCounts()
        val uid = currentUser.id

        val pendingRequests = fetchPendingFriendRequestCount(client, uid)
        val unreadNotifications = fetchUnreadNotificationCount(client, uid)
        val unreadMessages = fetchUnreadMessageCount(client, uid)

        return AppBadgeCounts(
            unreadMessages = unreadMessages,
            pendingFriendRequests = pendingRequests,
            unreadNotifications = unreadNotifications
        )
    }

    private suspend fun fetchPendingFriendRequestCount(
        client: io.github.jan.supabase.SupabaseClient,
        userId: String
    ): Int {
        return try {
            val rows = client.postgrest[AppConstants.DatabaseTables.FRIENDSHIPS].select {
                filter {
                    eq("addressee_id", userId)
                    eq("status", "PENDING")
                }
            }.decodeList<JsonObject>()
            rows.count { row ->
                val requesterId = row["requester_id"]?.jsonPrimitive?.contentOrNull
                val addresseeId = row["addressee_id"]?.jsonPrimitive?.contentOrNull
                val status = row["status"]?.jsonPrimitive?.contentOrNull
                status == "PENDING" && addresseeId == userId && requesterId != null && requesterId != userId
            }
        } catch (_: Throwable) {
            0
        }
    }

    private suspend fun fetchUnreadNotificationCount(
        client: io.github.jan.supabase.SupabaseClient,
        userId: String
    ): Int {
        return try {
            val rows = client.postgrest[AppConstants.DatabaseTables.NOTIFICATIONS].select {
                filter {
                    eq("user_id", userId)
                    eq("is_read", false)
                }
            }.decodeList<JsonObject>()
            rows.size
        } catch (_: Throwable) {
            0
        }
    }

    private suspend fun fetchUnreadMessageCount(
        client: io.github.jan.supabase.SupabaseClient,
        userId: String
    ): Int {
        return try {
            val participantRows = client.postgrest[AppConstants.DatabaseTables.CONVERSATION_PARTICIPANTS].select {
                filter {
                    eq("user_id", userId)
                }
            }.decodeList<JsonObject>()

            if (participantRows.isEmpty()) return 0

            val lastReadByConv = participantRows.mapNotNull { row ->
                val convId = row["conversation_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val lastReadMs = parseEpochMillis(row["last_read_at"]?.jsonPrimitive?.contentOrNull)
                convId to lastReadMs
            }.toMap()

            if (lastReadByConv.isEmpty()) return 0

            val messages = client.postgrest[AppConstants.DatabaseTables.MESSAGES].select {
                filter {
                    isIn("conversation_id", lastReadByConv.keys.toList())
                    neq("sender_id", userId)
                }
            }.decodeList<JsonObject>()

            messages.count { msg ->
                val convId = msg["conversation_id"]?.jsonPrimitive?.contentOrNull ?: return@count false
                val lastReadMs = lastReadByConv[convId] ?: 0L
                val createdAtMs = parseEpochMillis(msg["created_at"]?.jsonPrimitive?.contentOrNull)
                createdAtMs > lastReadMs
            }
        } catch (_: Throwable) {
            0
        }
    }
}
