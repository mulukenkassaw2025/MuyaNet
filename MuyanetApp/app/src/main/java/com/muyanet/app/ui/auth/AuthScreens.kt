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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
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
    val currentLanguage = com.muyanet.app.ui.language.LocalAppLanguage.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    )
    {
        com.muyanet.app.ui.language.LanguageSelectorButton(
            currentLanguage = currentLanguage,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp)
        )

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
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.auth_welcome_subtitle),
                showBrandMark = true
            )

            MuyaNetCard(contentPadding = 20.dp) {
                CustomButton(
                    text = stringResource(R.string.sign_in_to_account),
                    onClick = onSignIn,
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
                        text = stringResource(R.string.create_account),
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
                    title = stringResource(R.string.register_as_customer),
                    description = stringResource(R.string.browse_technicians),
                    onClick = onRegisterCustomer
                )
                RoleOptionCard(
                    icon = Icons.Rounded.Build,
                    title = stringResource(R.string.register_as_technician),
                    description = stringResource(R.string.showcase_services),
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
    var displayName by rememberSaveable(mode, role) { mutableStateOf("") }
    var phoneNumber by rememberSaveable(mode, role) { mutableStateOf("") }
    var city by rememberSaveable(mode, role) { mutableStateOf("") }
    var address by rememberSaveable(mode, role) { mutableStateOf("") }
    var email by rememberSaveable(mode, role) { mutableStateOf("") }
    var password by remember(mode, role) { mutableStateOf("") }
    var confirmPassword by remember(mode, role) { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var feedback by remember(mode, role) { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    val scope = rememberCoroutineScope()

    val title = when (mode) {
        AuthMode.SIGN_IN -> stringResource(R.string.welcome_back)
        AuthMode.REGISTER -> stringResource(R.string.create_account)
        AuthMode.PASSWORD_RESET -> stringResource(R.string.reset_password)
    }
    val subtitle = when (mode) {
        AuthMode.SIGN_IN -> stringResource(R.string.sign_in_email_password_subtitle)
        AuthMode.REGISTER -> if (role == UserRole.TECHNICIAN) {
            stringResource(R.string.tech_registration_subtitle)
        } else {
            stringResource(R.string.customer_registration_subtitle)
        }
        AuthMode.PASSWORD_RESET -> stringResource(R.string.password_reset_subtitle)
    }
    val badgeText = when {
        mode == AuthMode.REGISTER && role == UserRole.TECHNICIAN -> stringResource(R.string.technician_account_badge)
        mode == AuthMode.REGISTER && role == UserRole.CUSTOMER -> stringResource(R.string.customer_account_badge)
        else -> null
    }

    val pwMismatchMsg = stringResource(R.string.passwords_do_not_match)
    val chooseRoleMsg = stringResource(R.string.choose_account_type)
    val resetSentMsg = stringResource(R.string.password_reset_sent)
    val genericErrorMsg = stringResource(R.string.error_generic)
    val backDesc = stringResource(R.string.back)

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
                        contentDescription = backDesc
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
                            message = stringResource(R.string.technician_pending_review_notice),
                            type = FeedbackType.INFO
                        )
                    }
                    feedback?.let { (message, type) ->
                        FeedbackMessage(message = message, type = type)
                    }
                    Spacer(Modifier.height(2.dp))
                    CustomButton(
                        text = when (mode) {
                            AuthMode.SIGN_IN -> stringResource(R.string.sign_in)
                            AuthMode.REGISTER -> stringResource(R.string.create_account)
                            AuthMode.PASSWORD_RESET -> stringResource(R.string.send_reset_link)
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
                                                throw AuthOperationException(pwMismatchMsg)
                                            }
                                            val registrationRole = role
                                                ?: throw AuthOperationException(chooseRoleMsg)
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
                                            feedback = resetSentMsg to FeedbackType.SUCCESS
                                        }
                                    }
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    feedback = (error.message ?: genericErrorMsg) to FeedbackType.ERROR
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
                    onNavigate = onNavigate
                )
            }
        }
    }
}
