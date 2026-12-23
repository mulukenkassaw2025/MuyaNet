package com.muyanet.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.ui.theme.BrandPrimary
import com.muyanet.app.ui.theme.BrandPrimaryDeep

@Composable
internal fun AuthBrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(BrandPrimary, BrandPrimaryDeep)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Handyman,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
internal fun AuthHeader(
    title: String,
    subtitle: String,
    badgeText: String? = null,
    showBrandMark: Boolean = false
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showBrandMark) {
            AuthBrandMark()
        }
        if (!badgeText.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun AuthModeNavigation(
    mode: AuthMode,
    isLoading: Boolean,
    onNavigate: (AuthMode, UserRole?) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        when (mode) {
            AuthMode.SIGN_IN -> {
                AuthTextAction(stringResource(R.string.forgot_password), isLoading) {
                    onNavigate(AuthMode.PASSWORD_RESET, null)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.new_to_muyanet),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { onNavigate(AuthMode.REGISTER, UserRole.CUSTOMER) },
                        enabled = !isLoading
                    ) {
                        Text(stringResource(R.string.create_customer_account))
                    }
                }
                AuthTextAction(stringResource(R.string.register_as_technician_action), isLoading) {
                    onNavigate(AuthMode.REGISTER, UserRole.TECHNICIAN)
                }
            }
            AuthMode.REGISTER -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.already_have_account),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { onNavigate(AuthMode.SIGN_IN, null) },
                        enabled = !isLoading
                    ) {
                        Text(stringResource(R.string.sign_in))
                    }
                }
            }
            AuthMode.PASSWORD_RESET -> {
                AuthTextAction(stringResource(R.string.back_to_sign_in), isLoading) {
                    onNavigate(AuthMode.SIGN_IN, null)
                }
            }
        }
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
