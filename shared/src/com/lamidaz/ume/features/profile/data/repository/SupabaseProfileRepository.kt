package com.lamidaz.ume.features.profile.data.repository

import com.lamidaz.ume.core.data.CachedProfile
import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.data.toFriendlyMessage
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.core.domain.model.User
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import com.lamidaz.ume.features.profile.domain.repository.ProfileRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabaseProfileRepository : ProfileRepository {

    override suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String?,
        avatarUrl: String?
    ): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now. Please try again."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        val cleanDisplayName = displayName.trim()
        val cleanUsername = username.trim().lowercase().removePrefix("@")
        val cleanBio = bio?.trim()?.ifBlank { null }
        val cleanAvatar = avatarUrl?.trim()?.ifBlank { null }

        return try {
            client.postgrest["profiles"].upsert(
                buildJsonObject {
                    put("id", currentUser.id)
                    put("username", cleanUsername)
                    put("display_name", cleanDisplayName)
                    if (cleanBio != null) put("bio", cleanBio) else put("bio", "")
                    if (cleanAvatar != null) put("avatar_url", cleanAvatar)
                }
            )

            // Keep auth user metadata in sync as well
            try {
                client.auth.updateUser {
                    data = buildJsonObject {
                        put("username", cleanUsername)
                        put("display_name", cleanDisplayName)
                        if (cleanAvatar != null) put("avatar_url", cleanAvatar)
                    }
                }
            } catch (_: Throwable) {}

            // Immediately update shared cache so feed/comments/messages reflect changes
            UserProfileCache.put(
                CachedProfile(
                    id = currentUser.id,
                    displayName = cleanDisplayName,
                    username = cleanUsername,
                    avatarUrl = cleanAvatar,
                    bio = cleanBio,
                    isOnline = true
                )
            )
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't save your profile changes. Please try again."), e))
        }
    }

    override suspend fun getUserProfile(userId: String): AppResult<User, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Network.NoConnection)

        return try {
            val response = client.postgrest["profiles"].select {
                filter {
                    eq("id", userId)
                }
            }
            val list = response.decodeList<JsonObject>()
            if (list.isNotEmpty()) {
                val obj = list.first()
                val username = obj["username"]?.jsonPrimitive?.contentOrNull ?: "member"
                val displayName = obj["display_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: username
                val bio = obj["bio"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val avatarUrl = obj["avatar_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val isOnline = obj["is_online"]?.jsonPrimitive?.booleanOrNull ?: false

                UserProfileCache.put(
                    CachedProfile(
                        id = userId,
                        displayName = displayName,
                        username = username,
                        avatarUrl = avatarUrl,
                        bio = bio,
                        isOnline = isOnline
                    )
                )

                AppResult.Success(
                    User(
                        id = userId,
                        username = username,
                        displayName = displayName,
                        avatarUrl = avatarUrl,
                        bio = bio,
                        isOnline = isOnline
                    )
                )
            } else {
                AppResult.Success(User(userId, "member", "Member"))
            }
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't load profile."), e))
        }
    }
}
