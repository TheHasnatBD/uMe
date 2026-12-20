package com.lamidaz.ume.features.auth.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.navigation.BrowserRouter
import com.lamidaz.ume.features.auth.domain.model.AuthState

private fun AuthScreenType.toWebRoute(): Pair<String, String> = when (this) {
    AuthScreenType.LOGIN -> "login" to "Sign In"
    AuthScreenType.SIGN_UP -> "signup" to "Create Account"
    AuthScreenType.FORGOT_PASSWORD -> "forgot-password" to "Reset Password"
    AuthScreenType.EMAIL_VERIFICATION -> "verify-email" to "Verify Email"
}

private fun parseAuthScreen(rawRoute: String): AuthScreenType? {
    val clean = rawRoute.trim().removePrefix("#").removePrefix("/").substringBefore("?")
    return when (clean) {
        "signup" -> AuthScreenType.SIGN_UP
        "forgot-password" -> AuthScreenType.FORGOT_PASSWORD
        "verify-email" -> AuthScreenType.EMAIL_VERIFICATION
        "login", "" -> AuthScreenType.LOGIN
        else -> null
    }
}

@Composable
fun AuthContainer(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier
) {
    val authState by viewModel.authState.collectAsState()
    val currentAuthScreen by viewModel.currentAuthScreen.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    // Restore auth screen from URL on initial load
    LaunchedEffect(Unit) {
        val initial = parseAuthScreen(BrowserRouter.currentRoute())
        if (initial != null && initial != currentAuthScreen) {
            viewModel.navigateTo(initial)
        }
    }

    // Keep browser URL & title synced with current auth screen
    LaunchedEffect(currentAuthScreen) {
        val (route, title) = currentAuthScreen.toWebRoute()
        BrowserRouter.navigate(route = route, title = title, replace = false)
    }

    // Handle browser Back/Forward buttons on auth screens
    DisposableEffect(Unit) {
        val dispose = BrowserRouter.observeRouteChanges { newRoute ->
            val target = parseAuthScreen(newRoute)
            if (target != null) {
                viewModel.navigateTo(target)
            }
        }
        onDispose { dispose() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        when (currentAuthScreen) {
            AuthScreenType.LOGIN -> {
                LoginScreen(
                    onSignIn = { email, pass -> viewModel.signIn(email, pass) },
                    onNavigateToSignUp = { viewModel.navigateTo(AuthScreenType.SIGN_UP) },
                    onNavigateToForgotPassword = { viewModel.navigateTo(AuthScreenType.FORGOT_PASSWORD) },
                    onSignInWithGoogle = { viewModel.signInWithGoogle() },
                    onSignInWithApple = { viewModel.signInWithApple() },
                    isLoading = isLoading,
                    errorMessage = errorMessage
                )
            }
            AuthScreenType.SIGN_UP -> {
                SignUpScreen(
                    onSignUp = { email, pass, confirm, user, display ->
                        viewModel.signUp(email, pass, confirm, user, display)
                    },
                    onNavigateToLogin = { viewModel.navigateTo(AuthScreenType.LOGIN) },
                    isLoading = isLoading,
                    errorMessage = errorMessage
                )
            }
            AuthScreenType.FORGOT_PASSWORD -> {
                ForgotPasswordScreen(
                    onResetPassword = { email -> viewModel.resetPassword(email) },
                    onNavigateToLogin = { viewModel.navigateTo(AuthScreenType.LOGIN) },
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    isSuccess = authState is AuthState.PasswordResetSent
                )
            }
            AuthScreenType.EMAIL_VERIFICATION -> {
                val email = (authState as? AuthState.VerificationSent)?.email ?: ""
                EmailVerificationScreen(
                    email = email,
                    onResendVerification = { viewModel.resendVerification(email) },
                    onNavigateToLogin = { viewModel.navigateTo(AuthScreenType.LOGIN) },
                    isLoading = isLoading
                )
            }
        }
    }
}
