package com.lamidaz.ume.features.feed.data.repository

import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.data.toFriendlyMessage
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.core.util.parseEpochMillis
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import com.lamidaz.ume.features.feed.domain.model.Comment
import com.lamidaz.ume.features.feed.domain.model.Post
import com.lamidaz.ume.features.feed.domain.repository.FeedRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabaseFeedRepository : FeedRepository {

    override suspend fun getHomeFeed(page: Int, pageSize: Int): AppResult<List<Post>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        return try {
            val response = client.postgrest["posts"]
                .select {
                    order("created_at", Order.DESCENDING)
                    range((page * pageSize).toLong(), ((page + 1) * pageSize - 1).toLong())
                }

            val jsonArray = response.decodeList<JsonObject>()
            val posts = mapPostsWithProfilesAndLikes(client, jsonArray)
            AppResult.Success(posts)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't load the feed right now."), e))
        }
    }

    override suspend fun getUserPosts(userId: String): AppResult<List<Post>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        return try {
            val response = client.postgrest["posts"]
                .select {
                    filter {
                        eq("author_id", userId)
                    }
                    order("created_at", Order.DESCENDING)
                }

            val jsonArray = response.decodeList<JsonObject>()
            val posts = mapPostsWithProfilesAndLikes(client, jsonArray)
            AppResult.Success(posts)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't load posts."), e))
        }
    }

    private suspend fun mapPostsWithProfilesAndLikes(
        client: io.github.jan.supabase.SupabaseClient,
        jsonArray: List<JsonObject>
    ): List<Post> {
        if (jsonArray.isEmpty()) return emptyList()

        val authorIds = jsonArray.mapNotNull { it["author_id"]?.jsonPrimitive?.contentOrNull }.distinct()
        val profilesMap = UserProfileCache.fetchProfiles(authorIds)

        val currentUserId = client.auth.currentUserOrNull()?.id
        val postIds = jsonArray.mapNotNull { it["id"]?.jsonPrimitive?.contentOrNull }
        val likedPostIds = if (currentUserId != null && postIds.isNotEmpty()) {
            try {
                client.postgrest["likes"].select {
                    filter {
                        eq("user_id", currentUserId)
                        isIn("post_id", postIds)
                    }
                }.decodeList<JsonObject>()
                    .mapNotNull { it["post_id"]?.jsonPrimitive?.contentOrNull }
                    .toSet()
            } catch (_: Throwable) {
                emptySet()
            }
        } else {
            emptySet()
        }

        return jsonArray.map { obj ->
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: ""
            val authorId = obj["author_id"]?.jsonPrimitive?.contentOrNull ?: ""
            val profile = profilesMap[authorId]
            val content = obj["content"]?.jsonPrimitive?.contentOrNull ?: ""
            val imageUrl = obj["image_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val likes = obj["likes_count"]?.jsonPrimitive?.intOrNull ?: 0
            val comments = obj["comments_count"]?.jsonPrimitive?.intOrNull ?: 0
            val shares = obj["shares_count"]?.jsonPrimitive?.intOrNull ?: 0
            val createdAtIso = obj["created_at"]?.jsonPrimitive?.contentOrNull

            Post(
                id = id,
                authorId = authorId,
                authorName = profile?.displayName ?: "Member",
                authorUsername = profile?.username ?: "member",
                authorAvatarUrl = profile?.avatarUrl,
                content = content,
                imageUrl = imageUrl,
                likesCount = likes,
                commentsCount = comments,
                sharesCount = shares,
                isLikedByMe = id in likedPostIds,
                createdAt = parseEpochMillis(createdAtIso),
                createdAtIso = createdAtIso
            )
        }
    }

    override suspend fun createPost(content: String, imageUrl: String?): AppResult<Post, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now. Please try again."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        val profile = UserProfileCache.fetchProfile(currentUser.id)
        val authorName = profile?.displayName
            ?: currentUser.userMetadata?.get("display_name")?.toString()?.replace("\"", "")?.takeIf { it.isNotBlank() }
            ?: "Member"
        val authorUsername = profile?.username
            ?: currentUser.userMetadata?.get("username")?.toString()?.replace("\"", "")?.takeIf { it.isNotBlank() }
            ?: "member"
        val authorAvatarUrl = profile?.avatarUrl
            ?: currentUser.userMetadata?.get("avatar_url")?.toString()?.replace("\"", "")?.takeIf { it.isNotBlank() }
        val authorId = currentUser.id

        return try {
            val response = client.postgrest["posts"].insert(
                buildJsonObject {
                    put("author_id", authorId)
                    put("content", content.trim())
                    if (!imageUrl.isNullOrBlank()) put("image_url", imageUrl)
                }
            ) {
                select()
            }

            val json = response.decodeSingle<JsonObject>()
            val createdId = json["id"]?.jsonPrimitive?.contentOrNull ?: ""
            val createdAtIso = json["created_at"]?.jsonPrimitive?.contentOrNull

            val createdPost = Post(
                id = createdId,
                authorId = authorId,
                authorName = authorName,
                authorUsername = authorUsername,
                authorAvatarUrl = authorAvatarUrl,
                content = content.trim(),
                imageUrl = imageUrl?.takeIf { it.isNotBlank() },
                createdAt = parseEpochMillis(createdAtIso),
                createdAtIso = createdAtIso
            )
            AppResult.Success(createdPost)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't publish your post. Please try again."), e))
        }
    }

    override suspend fun updatePost(postId: String, content: String): AppResult<Post, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        val cleanContent = content.trim()
        return try {
            val response = client.postgrest["posts"].update(
                buildJsonObject {
                    put("content", cleanContent)
                }
            ) {
                filter {
                    eq("id", postId)
                    eq("author_id", currentUser.id)
                }
                select()
            }

            val json = response.decodeSingle<JsonObject>()
            val profile = UserProfileCache.fetchProfile(currentUser.id)
            val createdAtIso = json["created_at"]?.jsonPrimitive?.contentOrNull

            AppResult.Success(
                Post(
                    id = postId,
                    authorId = currentUser.id,
                    authorName = profile?.displayName ?: "Member",
                    authorUsername = profile?.username ?: "member",
                    authorAvatarUrl = profile?.avatarUrl,
                    content = cleanContent,
                    imageUrl = json["image_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                    likesCount = json["likes_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    commentsCount = json["comments_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    sharesCount = json["shares_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    createdAt = parseEpochMillis(createdAtIso),
                    createdAtIso = createdAtIso
                )
            )
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't update your post. Please try again."), e))
        }
    }

    override suspend fun deletePost(postId: String): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        return try {
            client.postgrest["posts"].delete {
                filter {
                    eq("id", postId)
                    eq("author_id", currentUser.id)
                }
            }
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't delete this post."), e))
        }
    }

    override suspend fun toggleLikePost(postId: String, currentlyLiked: Boolean): AppResult<Boolean, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        return try {
            if (currentlyLiked) {
                client.postgrest["likes"].delete {
                    filter {
                        eq("post_id", postId)
                        eq("user_id", currentUser.id)
                    }
                }
            } else {
                client.postgrest["likes"].insert(
                    buildJsonObject {
                        put("post_id", postId)
                        put("user_id", currentUser.id)
                    }
                )
            }
            AppResult.Success(!currentlyLiked)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't update like."), e))
        }
    }

    override suspend fun getComments(postId: String): AppResult<List<Comment>, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Success(emptyList())

        return try {
            val response = client.postgrest["comments"]
                .select {
                    filter {
                        eq("post_id", postId)
                    }
                    order("created_at", Order.ASCENDING)
                }

            val rows = response.decodeList<JsonObject>()
            val authorIds = rows.mapNotNull { it["author_id"]?.jsonPrimitive?.contentOrNull }.distinct()
            val profilesMap = UserProfileCache.fetchProfiles(authorIds)

            val list = rows.map { obj ->
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: ""
                val authorId = obj["author_id"]?.jsonPrimitive?.contentOrNull ?: ""
                val profile = profilesMap[authorId]
                val content = obj["content"]?.jsonPrimitive?.contentOrNull ?: ""
                val createdAtIso = obj["created_at"]?.jsonPrimitive?.contentOrNull

                Comment(
                    id = id,
                    postId = postId,
                    authorId = authorId,
                    authorName = profile?.displayName ?: "Member",
                    authorUsername = profile?.username ?: "member",
                    authorAvatarUrl = profile?.avatarUrl,
                    content = content,
                    createdAt = parseEpochMillis(createdAtIso),
                    createdAtIso = createdAtIso
                )
            }
            AppResult.Success(list)
        } catch (_: Throwable) {
            AppResult.Success(emptyList())
        }
    }

    override suspend fun addComment(postId: String, content: String): AppResult<Comment, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Generic("Unable to connect right now."))

        val currentUser = client.auth.currentUserOrNull()
            ?: return AppResult.Error(AppError.Auth.Unauthorized)

        val profile = UserProfileCache.fetchProfile(currentUser.id)
        val authorName = profile?.displayName
            ?: currentUser.userMetadata?.get("display_name")?.toString()?.replace("\"", "")?.takeIf { it.isNotBlank() }
            ?: "Member"
        val authorUsername = profile?.username
            ?: currentUser.userMetadata?.get("username")?.toString()?.replace("\"", "")?.takeIf { it.isNotBlank() }
            ?: "member"
        val authorAvatarUrl = profile?.avatarUrl
            ?: currentUser.userMetadata?.get("avatar_url")?.toString()?.replace("\"", "")?.takeIf { it.isNotBlank() }
        val authorId = currentUser.id

        return try {
            val response = client.postgrest["comments"].insert(
                buildJsonObject {
                    put("post_id", postId)
                    put("author_id", authorId)
                    put("content", content.trim())
                }
            ) {
                select()
            }

            val json = response.decodeSingle<JsonObject>()
            val commentId = json["id"]?.jsonPrimitive?.contentOrNull ?: ""
            val createdAtIso = json["created_at"]?.jsonPrimitive?.contentOrNull

            val newComment = Comment(
                id = commentId,
                postId = postId,
                authorId = authorId,
                authorName = authorName,
                authorUsername = authorUsername,
                authorAvatarUrl = authorAvatarUrl,
                content = content.trim(),
                createdAt = parseEpochMillis(createdAtIso),
                createdAtIso = createdAtIso
            )
            AppResult.Success(newComment)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Generic(e.toFriendlyMessage("Couldn't post comment. Please try again."), e))
        }
    }
}
