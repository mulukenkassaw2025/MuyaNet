package com.muyanet.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.UserRole

@Composable
internal fun AuthHeader(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun AuthModeNavigation(
    mode: AuthMode,
    isLoading: Boolean,
    onNavigate: (AuthMode, UserRole?) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (mode) {
            AuthMode.SIGN_IN -> {
                AuthTextAction("Forgot password?", isLoading) {
                    onNavigate(AuthMode.PASSWORD_RESET, null)
                }
                AuthTextAction("Create customer account", isLoading) {
                    onNavigate(AuthMode.REGISTER, UserRole.CUSTOMER)
                }
                AuthTextAction("Register as a technician", isLoading) {
                    onNavigate(AuthMode.REGISTER, UserRole.TECHNICIAN)
                }
            }
            AuthMode.REGISTER -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Already have an account?",
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(
                        onClick = { onNavigate(AuthMode.SIGN_IN, null) },
                        enabled = !isLoading
                    ) {
                        Text("Sign in")
                    }
                }
            }
            AuthMode.PASSWORD_RESET -> {
                AuthTextAction("Back to sign in", isLoading) {
                    onNavigate(AuthMode.SIGN_IN, null)
                }
            }
        }
        AuthTextAction("Back", isLoading, onBack)
    }
}

@Composable
private fun AuthTextAction(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = !isLoading
    ) {
        Text(text)
    }
}
