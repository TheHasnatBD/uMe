package com.lamidaz.ume.features.friends.data.repository

import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.data.toFriendlyMessage
import com.lamidaz.ume.core.util.isUserCurrentlyOnline
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import com.lamidaz.ume.features.friends.domain.model.FriendshipStatus
import com.lamidaz.ume.features.friends.domain.model.FriendshipUser
import com.lamidaz.ume.features.friends.domain.repository.FriendsRepository
import com.lamidaz.ume.features.friends.domain.repository.FriendshipRelation
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabaseFriendsRepository : FriendsRepository {

    private suspend fun fetchMyRelationships(
        client: io.github.jan.supabase.SupabaseClient,
        myUserId: String
    ): Map<String, FriendshipRelation> {
        return try {
            val rows = client.postgrest["friendships"].select {
                filter {
                    or {
                        eq("requester_id", myUserId)
                        eq("addressee_id", myUserId)
                    }
                }
            }.decodeList<JsonObject>()

            val map = mutableMapOf<String, FriendshipRelation>()
            rows.forEach { row ->
                val rowId = row["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val requesterId = row["requester_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val addresseeId = row["addressee_id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val dbStatus = row["status"]?.jsonPrimitive?.contentOrNull ?: "PENDING"

                // Skip any invalid self-relationship rows
                if (requesterId == addresseeId) return@forEach

                val otherUserId = if (requesterId == myUserId) addresseeId else requesterId
                val status = when (dbStatus) {
                    "ACCEPTED" -> FriendshipStatus.FRIENDS
                    "PENDING" -> if (requesterId == myUserId) {
                        FriendshipStatus.PENDING_OUTGOING
                    } else {
                        FriendshipStatus.PENDING_INCOMING
                    }
                    "BLOCKED" -> FriendshipStatus.BLOCKED
                    else -> FriendshipStatus.NOT_FRIENDS
                }
                map[otherUserId] = FriendshipRelation(status = status, friendshipId = rowId)
            }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    override suspend fun searchUsers(query: String): AppResult<List<FriendshipUser>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        val currentUserId = client.auth.currentUserOrNull()?.id

        return try {
            val trimmed = query.trim()
            val response = client.postgrest["profiles"]
                .select {
                    filter {
                        if (currentUserId != null) {
                            neq("id", currentUserId)
                        }
                        if (trimmed.isNotBlank()) {
                            or {
                                ilike("username", "%$trimmed%")
                                ilike("display_name", "%$trimmed%")
                            }
                        }
                    }
                    limit(AppConstants.Limits.SEARCH_USERS_LIMIT)
                }

            val relations = if (currentUserId != null) {
                fetchMyRelationships(client, currentUserId)
            } else {
                emptyMap()
            }

            val list = response.decodeList<JsonObject>().mapNotNull { obj ->
                val userId = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                // Hard safety guard: never return self
                if (userId == currentUserId) return@mapNotNull null

                val username = obj["username"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "user"
                val displayName = obj["display_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: username
                val bio = obj["bio"]?.jsonPrimitive?.contentOrNull
                val avatarUrl = obj["avatar_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val rawOnline = obj["is_online"]?.jsonPrimitive?.booleanOrNull ?: false
                val lastSeenIso = obj["last_seen"]?.jsonPrimitive?.contentOrNull
                val isOnline = isUserCurrentlyOnline(rawOnline, lastSeenIso)
                val relation = relations[userId]

                FriendshipUser(
                    id = userId,
                    userId = userId,
                    displayName = displayName,
                    username = username,
                    avatarUrl = avatarUrl,
                    bio = bio,
                    isOnline = isOnline,
                    lastSeenIso = lastSeenIso,
                    status = relation?.status ?: FriendshipStatus.NOT_FRIENDS,
                    friendshipId = relation?.friendshipId
                )
            }
            AppResult.Success(list)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't load people right now."), e))
        }
    }

    override suspend fun sendFriendRequest(targetUserId: String): AppResult<String, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        if (targetUserId.isBlank() || targetUserId == currentUser.id) {
            return AppResult.Error(AppError.Generic("You can't send a friend request to yourself."))
        }

        return try {
            // Check if a relationship already exists in either direction
            val existing = fetchMyRelationships(client, currentUser.id)[targetUserId]
            if (existing != null && existing.friendshipId != null) {
                return when (existing.status) {
                    FriendshipStatus.FRIENDS -> AppResult.Success(existing.friendshipId)
                    FriendshipStatus.PENDING_OUTGOING -> AppResult.Success(existing.friendshipId)
                    FriendshipStatus.PENDING_INCOMING -> {
                        // They already sent us a request — accept it cleanly
                        acceptFriendRequest(existing.friendshipId)
                        AppResult.Success(existing.friendshipId)
                    }
                    else -> AppResult.Error(AppError.Generic("Unable to send friend request right now."))
                }
            }

            val inserted = client.postgrest["friendships"].insert(
                buildJsonObject {
                    put("requester_id", currentUser.id)
                    put("addressee_id", targetUserId)
                    put("status", "PENDING")
                }
            ) {
                select()
            }.decodeSingle<JsonObject>()

            val friendshipId = inserted["id"]?.jsonPrimitive?.contentOrNull ?: ""
            AppResult.Success(friendshipId)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't send friend request."), e))
        }
    }

    override suspend fun acceptFriendRequest(friendshipId: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        if (friendshipId.isBlank()) {
            return AppResult.Error(AppError.Generic("Couldn't find this friend request."))
        }

        return try {
            client.postgrest["friendships"].update(
                buildJsonObject {
                    put("status", "ACCEPTED")
                }
            ) {
                filter {
                    eq("id", friendshipId)
                }
            }
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't accept this friend request."), e))
        }
    }

    override suspend fun rejectFriendRequest(friendshipId: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        if (friendshipId.isBlank()) {
            return AppResult.Error(AppError.Generic("Couldn't find this friend request."))
        }

        return try {
            client.postgrest["friendships"].delete {
                filter {
                    eq("id", friendshipId)
                }
            }
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't update friendship."), e))
        }
    }

    override suspend fun getFriends(): AppResult<List<FriendshipUser>, AppError> {
        return fetchUsersByStatus(FriendshipStatus.FRIENDS)
    }

    override suspend fun getPendingRequests(): AppResult<List<FriendshipUser>, AppError> {
        return fetchUsersByStatus(FriendshipStatus.PENDING_INCOMING)
    }

    override suspend fun getSentRequests(): AppResult<List<FriendshipUser>, AppError> {
        return fetchUsersByStatus(FriendshipStatus.PENDING_OUTGOING)
    }

    private suspend fun fetchUsersByStatus(targetStatus: FriendshipStatus): AppResult<List<FriendshipUser>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        val currentUserId = client.auth.currentUserOrNull()?.id
            ?: return AppResult.Success(emptyList())

        return try {
            val relations = fetchMyRelationships(client, currentUserId)
                .filter { it.key != currentUserId && it.value.status == targetStatus }

            if (relations.isEmpty()) return AppResult.Success(emptyList())

            val profiles = UserProfileCache.fetchProfiles(relations.keys, forceRefresh = true)
            val result = relations.entries.mapNotNull { (userId, relation) ->
                val profile = profiles[userId] ?: return@mapNotNull null
                FriendshipUser(
                    id = userId,
                    userId = userId,
                    displayName = profile.displayName,
                    username = profile.username,
                    avatarUrl = profile.avatarUrl,
                    bio = profile.bio,
                    isOnline = profile.isOnline,
                    lastSeenIso = profile.lastSeenIso,
                    status = relation.status,
                    friendshipId = relation.friendshipId
                )
            }
            AppResult.Success(result)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't load connections."), e))
        }
    }

    override suspend fun getFriendshipRelation(targetUserId: String): AppResult<FriendshipRelation, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(FriendshipRelation(FriendshipStatus.NOT_FRIENDS))

        val currentUserId = client.auth.currentUserOrNull()?.id
            ?: return AppResult.Success(FriendshipRelation(FriendshipStatus.NOT_FRIENDS))

        if (targetUserId == currentUserId) {
            return AppResult.Success(FriendshipRelation(FriendshipStatus.NOT_FRIENDS))
        }

        val relations = fetchMyRelationships(client, currentUserId)
        return AppResult.Success(relations[targetUserId] ?: FriendshipRelation(FriendshipStatus.NOT_FRIENDS))
    }

    override suspend fun getFriendsCount(userId: String): Int {
        val client = SupabaseClientProvider.client ?: return 0
        return try {
            val rows = client.postgrest["friendships"].select {
                filter {
                    eq("status", "ACCEPTED")
                    or {
                        eq("requester_id", userId)
                        eq("addressee_id", userId)
                    }
                }
            }.decodeList<JsonObject>()
            rows.count { row ->
                val r = row["requester_id"]?.jsonPrimitive?.contentOrNull
                val a = row["addressee_id"]?.jsonPrimitive?.contentOrNull
                r != null && a != null && r != a
            }
        } catch (_: Throwable) {
            0
        }
    }
}
