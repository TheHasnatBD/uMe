package com.lamidaz.ume.features.feed.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Comment(
    val id: String,
    val postId: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val authorAvatarUrl: String? = null,
    val content: String,
    val createdAt: Long = 0L,
    val createdAtIso: String? = null
)
