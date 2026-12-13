package com.muyanet.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthOperationException
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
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
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        AuthHeader(
            title = "MuyaNet",
            subtitle = "Trusted local services, connected to your community."
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CustomButton(
                text = "Sign in",
                onClick = onSignIn,
                modifier = Modifier.fillMaxWidth()
            )
            CustomOutlinedButton(
                text = "Create customer account",
                onClick = onRegisterCustomer,
                modifier = Modifier.fillMaxWidth()
            )
            CustomOutlinedButton(
                text = "Register as a technician",
                onClick = onRegisterTechnician,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            "Administrator accounts are provisioned by the MuyaNet team.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        AuthHeader(title = title, subtitle = subtitle)

        if (mode == AuthMode.REGISTER) {
            Text(
                "PERSONAL DETAILS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            CustomTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = "Full name",
                enabled = !isLoading
            )
            CustomTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = "Phone number",
                placeholder = "+251 9XX XXX XXX",
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
            CustomTextField(
                value = city,
                onValueChange = { city = it },
                label = "City",
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
            CustomTextField(
                value = address,
                onValueChange = { address = it },
                label = if (role == UserRole.TECHNICIAN) "Service address" else "Home address",
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
            Text(
                "ACCOUNT DETAILS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        CustomTextField(
            value = email,
            onValueChange = { email = it },
            label = "Email address",
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        if (mode != AuthMode.PASSWORD_RESET) {
            CustomTextField(
                value = password,
                onValueChange = { password = it },
                label = "Password",
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = PasswordVisualTransformation()
            )
            if (mode == AuthMode.REGISTER) {
                CustomTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = "Confirm password",
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation()
                )
            }
        }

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
                                feedback = "If an account exists for this email, a reset link has been sent." to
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
            loading = isLoading
        )

        when (mode) {
            AuthMode.SIGN_IN -> {
                CustomOutlinedButton(
                    text = "Forgot password?",
                    onClick = { onNavigate(AuthMode.PASSWORD_RESET, null) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading
                )
                CustomOutlinedButton(
                    text = "Create customer account",
                    onClick = { onNavigate(AuthMode.REGISTER, UserRole.CUSTOMER) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading
                )
                CustomOutlinedButton(
                    text = "Register as a technician",
                    onClick = { onNavigate(AuthMode.REGISTER, UserRole.TECHNICIAN) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading
                )
            }
            AuthMode.REGISTER -> {
                Text(
                    "Already have an account?",
                    style = MaterialTheme.typography.bodyMedium
                )
                CustomOutlinedButton(
                    text = "Sign in",
                    onClick = { onNavigate(AuthMode.SIGN_IN, null) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading
                )
            }
            AuthMode.PASSWORD_RESET -> {
                CustomOutlinedButton(
                    text = "Back to sign in",
                    onClick = { onNavigate(AuthMode.SIGN_IN, null) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading
                )
            }
        }
        CustomOutlinedButton(
            text = "Back",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        )
    }
}

@Composable
private fun AuthHeader(
    title: String,
    subtitle: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
