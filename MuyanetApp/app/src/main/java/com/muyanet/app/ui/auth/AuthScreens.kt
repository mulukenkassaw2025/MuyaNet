package com.muyanet.app.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthOperationException
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.MuyaNetCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class AuthMode {
    SIGN_IN,
    REGISTER,
    PASSWORD_RESET
}

@Composable
fun AuthEntryScreen(
    onSignIn: () -> Unit,
    onRegisterCustomer: () -> Unit,
    onRegisterTechnician: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            AuthHeader(
                title = "MuyaNet",
                subtitle = "Find verified local technicians or grow your service business in your community.",
                showBrandMark = true
            )

            MuyaNetCard(contentPadding = 20.dp) {
                CustomButton(
                    text = "Sign in to your account",
                    onClick = onSignIn,
                    leadingIcon = Icons.AutoMirrored.Rounded.Login,
                    fullWidth = true
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        text = "CREATE ACCOUNT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                RoleOptionCard(
                    icon = Icons.Rounded.PersonSearch,
                    title = "Register as a Customer",
                    description = "Browse technicians, compare skills, and connect directly.",
                    onClick = onRegisterCustomer
                )
                RoleOptionCard(
                    icon = Icons.Rounded.Build,
                    title = "Register as a Technician",
                    description = "Showcase your services, availability, and work portfolio.",
                    onClick = onRegisterTechnician
                )
            }
        }
    }
}

@Composable
private fun RoleOptionCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AuthFormScreen(
    mode: AuthMode,
    role: UserRole?,
    authRepository: AuthRepository,
    onNavigate: (AuthMode, UserRole?) -> Unit,
    onBack: () -> Unit
) {
    var displayName by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    val scope = rememberCoroutineScope()

    val title = when (mode) {
        AuthMode.SIGN_IN -> "Welcome back"
        AuthMode.REGISTER -> "Create your account"
        AuthMode.PASSWORD_RESET -> "Reset password"
    }
    val subtitle = when (mode) {
        AuthMode.SIGN_IN -> "Sign in with your MuyaNet email and password."
        AuthMode.REGISTER -> if (role == UserRole.TECHNICIAN) {
            "Join MuyaNet and connect with customers in your area."
        } else {
            "Set up your customer account to discover trusted technicians."
        }
        AuthMode.PASSWORD_RESET -> "We'll email you a secure link to reset your password."
    }
    val badgeText = when {
        mode == AuthMode.REGISTER && role == UserRole.TECHNICIAN -> "TECHNICIAN ACCOUNT"
        mode == AuthMode.REGISTER && role == UserRole.CUSTOMER -> "CUSTOMER ACCOUNT"
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                AuthHeader(
                    title = title,
                    subtitle = subtitle,
                    badgeText = badgeText
                )

                MuyaNetCard(contentPadding = 20.dp) {
                    if (mode == AuthMode.REGISTER) {
                        AuthPersonalDetailsFields(
                            role = role,
                            displayName = displayName,
                            onDisplayNameChange = { displayName = it },
                            phoneNumber = phoneNumber,
                            onPhoneNumberChange = { phoneNumber = it },
                            city = city,
                            onCityChange = { city = it },
                            address = address,
                            onAddressChange = { address = it },
                            enabled = !isLoading
                        )
                    }
                    AuthAccountDetailsFields(
                        mode = mode,
                        email = email,
                        onEmailChange = { email = it },
                        password = password,
                        onPasswordChange = { password = it },
                        confirmPassword = confirmPassword,
                        onConfirmPasswordChange = { confirmPassword = it },
                        enabled = !isLoading
                    )
                    if (mode == AuthMode.REGISTER && role == UserRole.TECHNICIAN) {
                        FeedbackMessage(
                            message = "Technician accounts start in pending review until verification and profile setup are completed.",
                            type = FeedbackType.INFO
                        )
                    }
                    feedback?.let { (message, type) ->
                        FeedbackMessage(message = message, type = type)
                    }
                    Spacer(Modifier.height(2.dp))
                    CustomButton(
                        text = when (mode) {
                            AuthMode.SIGN_IN -> "Sign in"
                            AuthMode.REGISTER -> "Create account"
                            AuthMode.PASSWORD_RESET -> "Send reset link"
                        },
                        onClick = {
                            scope.launch {
                                isLoading = true
                                feedback = null
                                try {
                                    when (mode) {
                                        AuthMode.SIGN_IN -> authRepository.signIn(email, password)
                                        AuthMode.REGISTER -> {
                                            if (password != confirmPassword) {
                                                throw AuthOperationException("Passwords do not match.")
                                            }
                                            val registrationRole = role
                                                ?: throw AuthOperationException("Choose an account type.")
                                            authRepository.register(
                                                displayName = displayName,
                                                email = email,
                                                password = password,
                                                phoneNumber = phoneNumber,
                                                city = city,
                                                address = address,
                                                role = registrationRole
                                            )
                                        }
                                        AuthMode.PASSWORD_RESET -> {
                                            authRepository.sendPasswordResetEmail(email)
                                            feedback =
                                                "If an account exists for this email, a reset link has been sent." to
                                                    FeedbackType.SUCCESS
                                        }
                                    }
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    feedback =
                                        (error.message ?: "Please try again.") to FeedbackType.ERROR
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        fullWidth = true,
                        loading = isLoading
                    )
                }

                AuthModeNavigation(
                    mode = mode,
                    isLoading = isLoading,
                    onNavigate = onNavigate,
                    onBack = onBack
                )
            }
        }
    }
}
