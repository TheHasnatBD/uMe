package com.lamidaz.ume.features.feed.domain.repository

import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.feed.domain.model.Comment
import com.lamidaz.ume.features.feed.domain.model.Post

interface FeedRepository {
    suspend fun getHomeFeed(page: Int, pageSize: Int = 20): AppResult<List<Post>, AppError>
    suspend fun getUserPosts(userId: String): AppResult<List<Post>, AppError>
    suspend fun createPost(content: String, imageUrl: String? = null): AppResult<Post, AppError>
    suspend fun updatePost(postId: String, content: String): AppResult<Post, AppError>
    suspend fun deletePost(postId: String): AppResult<Unit, AppError>
    suspend fun toggleLikePost(postId: String, currentlyLiked: Boolean): AppResult<Boolean, AppError>
    suspend fun getComments(postId: String): AppResult<List<Comment>, AppError>
    suspend fun addComment(postId: String, content: String): AppResult<Comment, AppError>
}
