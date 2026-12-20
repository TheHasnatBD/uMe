package com.lamidaz.ume.core.data

import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.util.formatLastActive
import com.lamidaz.ume.core.util.isUserCurrentlyOnline
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class CachedProfile(
    val id: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String? = null,
    val bio: String? = null,
    val isOnline: Boolean = false,
    val lastSeenIso: String? = null
) {
    val activeStatusText: String
        get() = formatLastActive(isOnline, lastSeenIso)
}

/**
 * Shared in-memory profile directory cache so posts, comments, messages,
 * and notifications always display the user's real name, avatar, and active time.
 */
object UserProfileCache {
    private val cache = mutableMapOf<String, CachedProfile>()

    fun getCached(userId: String): CachedProfile? = cache[userId]

    fun put(profile: CachedProfile) {
        cache[profile.id] = profile
    }

    fun invalidate(userId: String) {
        cache.remove(userId)
    }

    fun clear() {
        cache.clear()
    }

    suspend fun fetchProfiles(userIds: Collection<String>, forceRefresh: Boolean = false): Map<String, CachedProfile> {
        val cleanIds = userIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()

        val missingIds = if (forceRefresh) {
            cleanIds
        } else {
            cleanIds.filter { !cache.containsKey(it) }
        }

        val client = SupabaseClientProvider.client
        if (client != null && missingIds.isNotEmpty()) {
            try {
                val response = client.postgrest[AppConstants.DatabaseTables.PROFILES].select {
                    filter {
                        isIn("id", missingIds)
                    }
                }
                response.decodeList<JsonObject>().forEach { obj ->
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                    val username = obj["username"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: AppConstants.Labels.DEFAULT_USERNAME
                    val displayName = obj["display_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: username
                    val avatarUrl = obj["avatar_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    val bio = obj["bio"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    val rawOnline = obj["is_online"]?.jsonPrimitive?.booleanOrNull ?: false
                    val lastSeenIso = obj["last_seen"]?.jsonPrimitive?.contentOrNull
                    val effectiveOnline = isUserCurrentlyOnline(rawOnline, lastSeenIso)

                    cache[id] = CachedProfile(
                        id = id,
                        displayName = displayName,
                        username = username,
                        avatarUrl = avatarUrl,
                        bio = bio,
                        isOnline = effectiveOnline,
                        lastSeenIso = lastSeenIso
                    )
                }
            } catch (_: Throwable) {
                // Keep whatever is cached gracefully
            }
        }

        return cleanIds.mapNotNull { id -> cache[id]?.let { id to it } }.toMap()
    }

    suspend fun fetchProfile(userId: String, forceRefresh: Boolean = false): CachedProfile? {
        if (userId.isBlank()) return null
        return fetchProfiles(listOf(userId), forceRefresh = forceRefresh)[userId]
    }
}

/**
 * Converts low-level network/database exceptions into friendly user-facing messages
 * without exposing backend or technical details.
 */
fun Throwable?.toFriendlyMessage(fallback: String = "Something went wrong. Please try again."): String {
    val raw = this?.message.orEmpty()
    return when {
        raw.isBlank() -> fallback
        raw.contains("network", ignoreCase = true) ||
            raw.contains("timeout", ignoreCase = true) ||
            raw.contains("Unable to resolve host", ignoreCase = true) ||
            raw.contains("Connection refused", ignoreCase = true) ->
            "Please check your internet connection and try again."
        raw.contains("duplicate key", ignoreCase = true) ||
            raw.contains("unique constraint", ignoreCase = true) ||
            raw.contains("profiles_username_key", ignoreCase = true) ->
            "That username is already taken. Please try another one."
        raw.contains("no_self_friendship", ignoreCase = true) ->
            "You can't send a friend request to yourself."
        raw.contains("row-level security", ignoreCase = true) ||
            raw.contains("permission denied", ignoreCase = true) ->
            "You don't have permission to perform this action."
        raw.contains("jwt", ignoreCase = true) ||
            raw.contains("unauthorized", ignoreCase = true) ->
            "Your session has expired. Please sign in again."
        raw.contains("supabase", ignoreCase = true) ||
            raw.contains("postgres", ignoreCase = true) ||
            raw.contains("pgrst", ignoreCase = true) ||
            raw.contains("http", ignoreCase = true) -> fallback
        else -> fallback
    }
}
