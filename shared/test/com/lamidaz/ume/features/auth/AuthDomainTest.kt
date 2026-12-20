package com.lamidaz.ume.features.auth

import com.lamidaz.ume.features.auth.domain.model.AuthState
import com.lamidaz.ume.features.auth.domain.model.AuthUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthDomainTest {

    @Test
    fun testAuthUserProperties() {
        val user = AuthUser(
            id = "u_100",
            email = "test@example.com",
            username = "testuser",
            displayName = "Test User",
            isEmailVerified = true
        )

        assertEquals("u_100", user.id)
        assertEquals("test@example.com", user.email)
        assertEquals("testuser", user.username)
        assertTrue(user.isEmailVerified)
    }

    @Test
    fun testAuthStateAuthenticated() {
        val user = AuthUser(
            id = "u_200",
            email = "user@ume.com",
            username = "ume_user",
            displayName = "uMe User"
        )
        val state: AuthState = AuthState.Authenticated(user)

        assertTrue(state is AuthState.Authenticated)
        assertEquals("user@ume.com", (state as AuthState.Authenticated).user.email)
    }
}
