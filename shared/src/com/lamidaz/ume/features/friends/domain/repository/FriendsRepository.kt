package com.lamidaz.ume.features.friends.domain.repository

import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.friends.domain.model.FriendshipStatus
import com.lamidaz.ume.features.friends.domain.model.FriendshipUser

data class FriendshipRelation(
    val status: FriendshipStatus,
    val friendshipId: String? = null
)

interface FriendsRepository {
    suspend fun searchUsers(query: String): AppResult<List<FriendshipUser>, AppError>
    suspend fun sendFriendRequest(targetUserId: String): AppResult<String, AppError>
    suspend fun acceptFriendRequest(friendshipId: String): AppResult<Unit, AppError>
    suspend fun rejectFriendRequest(friendshipId: String): AppResult<Unit, AppError>
    suspend fun getFriends(): AppResult<List<FriendshipUser>, AppError>
    suspend fun getPendingRequests(): AppResult<List<FriendshipUser>, AppError>
    suspend fun getSentRequests(): AppResult<List<FriendshipUser>, AppError>
    suspend fun getFriendshipRelation(targetUserId: String): AppResult<FriendshipRelation, AppError>
    suspend fun getFriendsCount(userId: String): Int
}
