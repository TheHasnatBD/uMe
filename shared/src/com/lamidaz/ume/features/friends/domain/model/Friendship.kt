package com.lamidaz.ume.features.friends.domain.model

import kotlinx.serialization.Serializable

enum class FriendshipStatus {
    NOT_FRIENDS, PENDING_OUTGOING, PENDING_INCOMING, FRIENDS, BLOCKED
}

@Serializable
data class FriendshipUser(
    val id: String,
    val userId: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String? = null,
    val bio: String? = null,
    val isOnline: Boolean = false,
    val lastSeenIso: String? = null,
    val status: FriendshipStatus = FriendshipStatus.NOT_FRIENDS,
    val friendshipId: String? = null
)
