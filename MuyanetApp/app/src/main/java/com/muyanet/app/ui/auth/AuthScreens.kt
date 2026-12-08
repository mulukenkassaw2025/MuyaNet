package com.muyanet.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthOperationException
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        AuthHeader(
            title = "Welcome to MuyaNet",
            subtitle = "Trusted local services, connected to your community."
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CustomButton(
                text = "Sign in",
                onClick = onSignIn,
                modifier = Modifier.fillMaxWidth(),
                shape = RectangleShape
            )
            CustomOutlinedButton(
                text = "Create customer account",
                onClick = onRegisterCustomer,
                modifier = Modifier.fillMaxWidth(),
                shape = RectangleShape
            )
            CustomOutlinedButton(
                text = "Register as a technician",
                onClick = onRegisterTechnician,
                modifier = Modifier.fillMaxWidth(),
                shape = RectangleShape
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Administrator accounts are provisioned by the MuyaNet team.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        AuthHeader(title = title, subtitle = subtitle)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            feedback = (error.message ?: "Please try again.") to FeedbackType.ERROR
                        } finally {
                            isLoading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                loading = isLoading,
                shape = RectangleShape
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
