package com.muyanet.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthOperationException
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.theme.AuthTheme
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
    AuthTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                AuthHeader(
                    title = "MuyaNet",
                    subtitle = "Trusted local services, connected to your community."
                )
                CustomButton(
                    text = "Sign in",
                    onClick = onSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = MaterialTheme.shapes.large
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        text = "OR",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CustomOutlinedButton(
                        text = "Register as customer",
                        onClick = onRegisterCustomer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = MaterialTheme.shapes.large
                    )
                    CustomOutlinedButton(
                        text = "Register as technician",
                        onClick = onRegisterTechnician,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = MaterialTheme.shapes.large
                    )
                }
            }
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
        AuthMode.PASSWORD_RESET -> "Reset your password"
    }
    val subtitle = when (mode) {
        AuthMode.SIGN_IN -> "Sign in with your email and password."
        AuthMode.REGISTER -> if (role == UserRole.TECHNICIAN) {
            "Join MuyaNet and connect with customers in your area."
        } else {
            "Set up your customer account to get started."
        }
        AuthMode.PASSWORD_RESET -> "We'll email you a secure link to reset your password."
    }

    AuthTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                AuthHeader(title = title, subtitle = subtitle)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                        Text(
                            "Technician accounts require approval before being fully activated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    feedback?.let { (message, type) ->
                        FeedbackMessage(message = message, type = type)
                    }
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        loading = isLoading
                    )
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
}
