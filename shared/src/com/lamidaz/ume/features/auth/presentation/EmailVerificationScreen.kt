package com.lamidaz.ume.features.auth.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeButton
import com.lamidaz.ume.core.components.UMeButtonVariant
import com.lamidaz.ume.core.components.UMeCard
import com.lamidaz.ume.core.components.UMeIcon
import com.lamidaz.ume.core.components.UMeIconType

@Composable
fun EmailVerificationScreen(
    email: String,
    onResendVerification: () -> Unit,
    onNavigateToLogin: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    UMeCard(
        modifier = modifier
            .fillMaxWidth(0.92f)
            .verticalScroll(rememberScrollState()),
        elevation = 3.dp,
        contentPadding = 24.dp
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UMeIcon(
                    type = UMeIconType.EMAIL,
                    size = 28.dp,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Verify Your Email",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "We sent a verification link to:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = email.ifEmpty { "your email" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Please check your inbox and click the verification link to activate your uMe account.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            UMeButton(
                text = "Resend Verification Email",
                onClick = onResendVerification,
                isLoading = isLoading,
                variant = UMeButtonVariant.OUTLINED,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            UMeButton(
                text = "Proceed to Sign In",
                onClick = onNavigateToLogin,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
