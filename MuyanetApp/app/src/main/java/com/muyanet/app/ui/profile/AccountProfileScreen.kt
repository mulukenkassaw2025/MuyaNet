package com.muyanet.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.CustomerAccountDetails
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.admin.ReviewModerationSection
import com.muyanet.app.ui.components.BadgeTone
import com.muyanet.app.ui.components.ConfirmationDialog
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.InfoRow
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.UserAvatar
import com.muyanet.app.ui.components.badgeTone
import com.muyanet.app.ui.theme.BrandPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun AccountProfileScreen(
    user: User,
    repository: TechnicianRepository,
    authRepository: AuthRepository,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onEditTechnicianProfile: (() -> Unit)? = null,
    onManageVerification: (() -> Unit)? = null
) {
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showCustomerEditDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var customerEditFeedback by remember(user.uid) { mutableStateOf<String?>(null) }
    val email = remember(user.uid) { repository.authenticatedEmail(user) }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding().padding(top = 12.dp)) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.profile),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary
                )
                Text(
                    text = stringResource(R.string.manage_profile_settings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Identity card with Edit button
            MuyaNetCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = user.displayName,
                            photoUrl = user.photoUrl,
                            size = 56.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = user.role.name.lowercase()
                                        .replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "·",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatusBadge(
                                    text = user.accountStatus.name.lowercase()
                                        .replaceFirstChar { it.uppercase() },
                                    tone = user.accountStatus.badgeTone(),
                                    showDot = false
                                )
                            }
                        }
                    }
                    if (user.role == UserRole.CUSTOMER) {
                        TextButton(
                            onClick = {
                                customerEditFeedback = null
                                showCustomerEditDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(16.dp)
                                    .padding(end = 2.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            customerEditFeedback?.let { message ->
                Spacer(Modifier.height(8.dp))
                FeedbackMessage(message = message, type = FeedbackType.SUCCESS)
            }

            // Admin section
            if (user.role == UserRole.ADMIN) {
                Spacer(Modifier.height(16.dp))
                ReviewModerationSection(user = user, repository = repository)
            }

            // Technician tools
            if (user.role == UserRole.TECHNICIAN &&
                (onEditTechnicianProfile != null || onManageVerification != null)
            ) {
                Spacer(Modifier.height(16.dp))
                ProfileSectionLabel(text = "Professional Tools")
                MuyaNetCard(contentPadding = 0.dp) {
                    Column {
                        onEditTechnicianProfile?.let { action ->
                            ProfileActionRow(
                                icon = Icons.Rounded.Edit,
                                title = "Edit professional profile",
                                onClick = action
                            )
                        }
                        if (onEditTechnicianProfile != null && onManageVerification != null) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        onManageVerification?.let { action ->
                            ProfileActionRow(
                                icon = Icons.Rounded.VerifiedUser,
                                title = "Verification documents",
                                onClick = action
                            )
                        }
                    }
                }
            }

            // Account Info section
            Spacer(Modifier.height(16.dp))
            ProfileSectionLabel(text = stringResource(R.string.account_info))
            MuyaNetCard {
                if (user.role == UserRole.CUSTOMER) {
                    InfoRow(
                        icon = Icons.Rounded.Email,
                        label = "Email",
                        value = email?.takeIf(String::isNotBlank) ?: "Not available"
                    )
                    InfoRow(
                        icon = Icons.Rounded.Phone,
                        label = "Phone",
                        value = user.phoneNumber?.takeIf(String::isNotBlank) ?: "Not provided"
                    )
                    InfoRow(
                        icon = Icons.Rounded.LocationCity,
                        label = "City",
                        value = user.city?.takeIf(String::isNotBlank) ?: "Not provided"
                    )
                    InfoRow(
                        icon = Icons.Rounded.Home,
                        label = "Address",
                        value = user.address?.takeIf(String::isNotBlank) ?: "Not provided"
                    )
                } else {
                    email?.takeIf(String::isNotBlank)?.let {
                        InfoRow(icon = Icons.Rounded.Email, label = "Email", value = it)
                    }
                    user.phoneNumber?.takeIf(String::isNotBlank)?.let {
                        InfoRow(icon = Icons.Rounded.Phone, label = "Phone", value = it)
                    }
                    user.city?.takeIf(String::isNotBlank)?.let {
                        InfoRow(icon = Icons.Rounded.LocationCity, label = "City", value = it)
                    }
                    user.address?.takeIf(String::isNotBlank)?.let {
                        InfoRow(icon = Icons.Rounded.Home, label = "Address", value = it)
                    }
                }
                InfoRow(
                    icon = Icons.Rounded.Badge,
                    label = "Account status",
                    value = user.accountStatus.name.lowercase().replaceFirstChar { it.uppercase() }
                )
                user.createdAtMillis?.let { created ->
                    InfoRow(
                        icon = Icons.Rounded.CalendarMonth,
                        label = "Member since",
                        value = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(created))
                    )
                }
            }

            // Change Password section (customers & technicians only)
            if (user.role != UserRole.ADMIN) {
                Spacer(Modifier.height(16.dp))
                ProfileSectionLabel(text = stringResource(R.string.change_password))
                MuyaNetCard(contentPadding = 0.dp) {
                    ProfileActionRow(
                        icon = Icons.Rounded.Lock,
                        title = stringResource(R.string.change_password),
                        onClick = { showChangePasswordDialog = true }
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            // Sign out pill button at bottom — matches wireframe
            OutlinedButton(
                onClick = { showSignOutDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = BrandPrimary
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.5.dp, BrandPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.sign_out),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showSignOutDialog) {
        ConfirmationDialog(
            title = "Sign out of MuyaNet?",
            message = "You can sign back in anytime using your email and password.",
            confirmText = "Sign out",
            isDestructive = true,
            icon = Icons.AutoMirrored.Rounded.Logout,
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }

    if (showCustomerEditDialog && user.role == UserRole.CUSTOMER) {
        CustomerAccountEditDialog(
            user = user,
            repository = repository,
            onDismiss = { showCustomerEditDialog = false },
            onSaved = { message ->
                customerEditFeedback = message
                showCustomerEditDialog = false
            }
        )
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            authRepository = authRepository,
            onDismiss = { showChangePasswordDialog = false },
            onChanged = { showChangePasswordDialog = false }
        )
    }
}

@Composable
private fun ProfileSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CustomerAccountEditDialog(
    user: User,
    repository: TechnicianRepository,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    var displayName by remember(user.uid) { mutableStateOf(user.displayName) }
    var phoneNumber by remember(user.uid) { mutableStateOf(user.phoneNumber.orEmpty()) }
    var city by remember(user.uid) { mutableStateOf(user.city.orEmpty()) }
    var address by remember(user.uid) { mutableStateOf(user.address.orEmpty()) }
    var errorMessage by remember(user.uid) { mutableStateOf<String?>(null) }
    var isSaving by remember(user.uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Edit personal details") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                errorMessage?.let { FeedbackMessage(message = it, type = FeedbackType.ERROR) }
                CustomTextField(value = displayName, onValueChange = { displayName = it }, label = "Full name", enabled = !isSaving)
                CustomTextField(value = phoneNumber, onValueChange = { phoneNumber = it }, label = "Phone number", enabled = !isSaving)
                CustomTextField(value = city, onValueChange = { city = it }, label = "City", enabled = !isSaving)
                CustomTextField(value = address, onValueChange = { address = it }, label = "Home address", enabled = !isSaving)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val details = CustomerAccountDetails(
                        displayName = displayName,
                        phoneNumber = phoneNumber,
                        city = city,
                        address = address
                    )
                    details.normalized().validationError()?.let { msg ->
                        errorMessage = msg
                        return@TextButton
                    }
                    isSaving = true
                    errorMessage = null
                    scope.launch {
                        try {
                            repository.updateCustomerAccountDetails(user, details)
                            onSaved("Your profile details were updated.")
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            errorMessage = error.message ?: "Your profile could not be updated."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            ) {
                Text(if (isSaving) "Saving…" else "Save changes")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ChangePasswordDialog(
    authRepository: AuthRepository,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Change Password") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                errorMessage?.let {
                    FeedbackMessage(message = it, type = FeedbackType.ERROR)
                }
                successMessage?.let {
                    FeedbackMessage(message = it, type = FeedbackType.SUCCESS)
                }
                CustomTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = "Current password",
                    enabled = !isSaving && successMessage == null,
                    isPasswordField = true
                )
                CustomTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = "New password",
                    enabled = !isSaving && successMessage == null,
                    isPasswordField = true
                )
                CustomTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = "Confirm new password",
                    enabled = !isSaving && successMessage == null,
                    isPasswordField = true
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving && successMessage == null,
                onClick = {
                    errorMessage = null
                    if (newPassword != confirmPassword) {
                        errorMessage = "New passwords do not match."
                        return@TextButton
                    }
                    isSaving = true
                    scope.launch {
                        try {
                            authRepository.changePassword(currentPassword, newPassword)
                            successMessage = "Password changed successfully."
                            kotlinx.coroutines.delay(1200)
                            onChanged()
                        } catch (error: kotlinx.coroutines.CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            errorMessage = error.message ?: "Could not change password."
                        } finally {
                            isSaving = false
                        }
                    }
                }
            ) {
                Text(if (isSaving) "Changing…" else "Change Password")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
