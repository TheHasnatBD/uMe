package com.lamidaz.ume.features.auth.data.repository

import com.lamidaz.ume.core.data.CachedProfile
import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import com.lamidaz.ume.features.auth.domain.model.AuthState
import com.lamidaz.ume.features.auth.domain.model.AuthUser
import com.lamidaz.ume.features.auth.domain.repository.AuthRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Apple
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseAuthRepository(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default)
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Initializing)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        checkSession()
    }

    private suspend fun buildHydratedAuthUser(
        id: String,
        email: String,
        metaUsername: String?,
        metaDisplayName: String?,
        metaAvatarUrl: String?,
        isEmailVerified: Boolean
    ): AuthUser {
        val profile = UserProfileCache.fetchProfile(id, forceRefresh = true)
        val finalUsername = profile?.username?.takeIf { it.isNotBlank() }
            ?: metaUsername?.replace("\"", "")?.takeIf { it.isNotBlank() }
            ?: "user"
        val finalDisplayName = profile?.displayName?.takeIf { it.isNotBlank() }
            ?: metaDisplayName?.replace("\"", "")?.takeIf { it.isNotBlank() }
            ?: finalUsername
        val finalAvatarUrl = profile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: metaAvatarUrl?.replace("\"", "")?.takeIf { it.isNotBlank() }

        UserProfileCache.put(
            CachedProfile(
                id = id,
                displayName = finalDisplayName,
                username = finalUsername,
                avatarUrl = finalAvatarUrl,
                bio = profile?.bio,
                isOnline = true
            )
        )

        return AuthUser(
            id = id,
            email = email,
            username = finalUsername,
            displayName = finalDisplayName,
            avatarUrl = finalAvatarUrl,
            bio = profile?.bio,
            isEmailVerified = isEmailVerified
        )
    }

    private fun checkSession() {
        scope.launch {
            try {
                val client = SupabaseClientProvider.client
                if (client != null) {
                    client.auth.awaitInitialization()
                    val session = client.auth.currentSessionOrNull()
                    val current = client.auth.currentUserOrNull()
                    if (session != null && current != null) {
                        val user = buildHydratedAuthUser(
                            id = current.id,
                            email = current.email ?: "",
                            metaUsername = current.userMetadata?.get("username")?.toString(),
                            metaDisplayName = current.userMetadata?.get("display_name")?.toString(),
                            metaAvatarUrl = current.userMetadata?.get("avatar_url")?.toString(),
                            isEmailVerified = current.emailConfirmedAt != null
                        )
                        _authState.value = AuthState.Authenticated(user)
                    } else {
                        _authState.value = AuthState.Unauthenticated
                    }
                } else {
                    _authState.value = AuthState.Unauthenticated
                }
            } catch (_: Throwable) {
                _authState.value = AuthState.Unauthenticated
            }
        }
    }

    override suspend fun signUp(
        email: String,
        password: String,
        username: String,
        displayName: String
    ): AppResult<Unit, AppError> {
        val cleanEmail = email.trim().lowercase()
        val cleanPassword = password.trim()
        val cleanUsername = username.trim().lowercase().removePrefix("@")
        val cleanDisplayName = displayName.trim()

        val client = SupabaseClientProvider.client
        if (client == null) {
            val errorMsg = "Service is temporarily unavailable. Please try again later."
            _authState.value = AuthState.Error(errorMsg)
            return AppResult.Error(AppError.Auth.GenericAuth(errorMsg))
        }

        return try {
            client.auth.signUpWith(Email) {
                this.email = cleanEmail
                this.password = cleanPassword
                this.data = buildJsonObject {
                    put("username", cleanUsername)
                    put("display_name", cleanDisplayName)
                }
            }

            val currentUser = client.auth.currentUserOrNull()
            if (currentUser != null) {
                try {
                    client.postgrest["profiles"].upsert(
                        buildJsonObject {
                            put("id", currentUser.id)
                            put("username", cleanUsername)
                            put("display_name", cleanDisplayName)
                        }
                    )
                } catch (_: Throwable) {}

                val user = buildHydratedAuthUser(
                    id = currentUser.id,
                    email = currentUser.email ?: cleanEmail,
                    metaUsername = cleanUsername,
                    metaDisplayName = cleanDisplayName,
                    metaAvatarUrl = null,
                    isEmailVerified = currentUser.emailConfirmedAt != null
                )
                if (user.isEmailVerified) {
                    _authState.value = AuthState.Authenticated(user)
                } else {
                    _authState.value = AuthState.VerificationSent(cleanEmail)
                }
            } else {
                _authState.value = AuthState.VerificationSent(cleanEmail)
            }
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            val errorMsg = parseAuthError(e)
            _authState.value = AuthState.Error(errorMsg, e)
            AppResult.Error(AppError.Auth.GenericAuth(errorMsg, e))
        }
    }

    override suspend fun signIn(
        email: String,
        password: String
    ): AppResult<AuthUser, AppError> {
        val cleanEmail = email.trim().lowercase()
        val cleanPassword = password.trim()

        val client = SupabaseClientProvider.client
        if (client == null) {
            val errorMsg = "Service is temporarily unavailable. Please try again later."
            _authState.value = AuthState.Error(errorMsg)
            return AppResult.Error(AppError.Auth.GenericAuth(errorMsg))
        }

        return try {
            client.auth.signInWith(Email) {
                this.email = cleanEmail
                this.password = cleanPassword
            }

            val current = client.auth.currentUserOrNull()
            if (current != null) {
                val user = buildHydratedAuthUser(
                    id = current.id,
                    email = current.email ?: cleanEmail,
                    metaUsername = current.userMetadata?.get("username")?.toString(),
                    metaDisplayName = current.userMetadata?.get("display_name")?.toString(),
                    metaAvatarUrl = current.userMetadata?.get("avatar_url")?.toString(),
                    isEmailVerified = current.emailConfirmedAt != null
                )
                _authState.value = AuthState.Authenticated(user)
                AppResult.Success(user)
            } else {
                val error = AppError.Auth.GenericAuth("Couldn't sign you in. Please try again.")
                AppResult.Error(error)
            }
        } catch (e: Throwable) {
            val errorMsg = parseAuthError(e)
            _authState.value = AuthState.Error(errorMsg, e)
            AppResult.Error(AppError.Auth.GenericAuth(errorMsg, e))
        }
    }

    override suspend fun signOut(): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
        if (client != null) {
            try {
                client.auth.signOut()
            } catch (_: Throwable) {}
        }
        UserProfileCache.clear()
        _authState.value = AuthState.Unauthenticated
        return AppResult.Success(Unit)
    }

    override suspend fun resetPassword(email: String): AppResult<Unit, AppError> {
        val cleanEmail = email.trim().lowercase()
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Auth.GenericAuth("Service is temporarily unavailable."))

        return try {
            client.auth.resetPasswordForEmail(cleanEmail)
            _authState.value = AuthState.PasswordResetSent(cleanEmail)
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            val errorMsg = parseAuthError(e)
            _authState.value = AuthState.Error(errorMsg, e)
            AppResult.Error(AppError.Auth.GenericAuth(errorMsg, e))
        }
    }

    override suspend fun resendEmailVerification(email: String): AppResult<Unit, AppError> {
        val cleanEmail = email.trim().lowercase()
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Auth.GenericAuth("Service is temporarily unavailable."))

        return try {
            client.auth.resendEmail(
                type = io.github.jan.supabase.auth.OtpType.Email.SIGNUP,
                email = cleanEmail
            )
            _authState.value = AuthState.VerificationSent(cleanEmail)
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            val errorMsg = parseAuthError(e)
            AppResult.Error(AppError.Auth.GenericAuth(errorMsg, e))
        }
    }

    override suspend fun signInWithGoogle(): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Auth.GenericAuth("Service is temporarily unavailable."))

        return try {
            client.auth.signInWith(Google)
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Auth.GenericAuth(parseAuthError(e), e))
        }
    }

    override suspend fun signInWithApple(): AppResult<Unit, AppError> {
        val client = SupabaseClientProvider.client
            ?: return AppResult.Error(AppError.Auth.GenericAuth("Service is temporarily unavailable."))

        return try {
            client.auth.signInWith(Apple)
            AppResult.Success(Unit)
        } catch (e: Throwable) {
            AppResult.Error(AppError.Auth.GenericAuth(parseAuthError(e), e))
        }
    }

    override suspend fun getCurrentUser(): AuthUser? {
        return when (val state = _authState.value) {
            is AuthState.Authenticated -> state.user
            else -> null
        }
    }

    override fun updateCachedUser(
        displayName: String,
        username: String,
        bio: String?,
        avatarUrl: String?
    ) {
        val currentState = _authState.value
        if (currentState is AuthState.Authenticated) {
            val updated = currentState.user.copy(
                displayName = displayName,
                username = username,
                bio = bio,
                avatarUrl = avatarUrl
            )
            _authState.value = AuthState.Authenticated(updated)
            UserProfileCache.put(
                CachedProfile(
                    id = updated.id,
                    displayName = updated.displayName,
                    username = updated.username,
                    avatarUrl = updated.avatarUrl,
                    bio = updated.bio,
                    isOnline = true
                )
            )
        }
    }

    private fun parseAuthError(e: Throwable): String {
        val msg = e.message ?: ""
        return when {
            msg.contains("validation_failed", ignoreCase = true) || msg.contains("invalid format", ignoreCase = true) ->
                "Please enter a valid email address."
            msg.contains("already registered", ignoreCase = true) || msg.contains("User already exists", ignoreCase = true) ->
                "An account with this email already exists. Please sign in instead."
            msg.contains("Invalid login credentials", ignoreCase = true) || msg.contains("invalid_credentials", ignoreCase = true) ->
                "Incorrect email or password. Please try again."
            msg.contains("Password should be at least", ignoreCase = true) ->
                "Password must be at least 6 characters long."
            msg.contains("Email not confirmed", ignoreCase = true) ->
                "Please verify your email address before signing in."
            msg.contains("network", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) ->
                "Please check your internet connection and try again."
            msg.contains("supabase", ignoreCase = true) || msg.contains("http", ignoreCase = true) ->
                "Couldn't complete sign in right now. Please try again."
            else -> "Something went wrong. Please try again."
        }
    }
}
