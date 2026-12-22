package com.muyanet.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.BadgeTone
import com.muyanet.app.ui.components.ConfirmationDialog
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTonalButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.InfoRow
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.UserAvatar
import com.muyanet.app.ui.components.badgeTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private const val MAX_ADMIN_PROFILE_NAME_LENGTH = 100

@Composable
fun AdminProfileScreen(
    adminUser: User,
    authRepository: AuthRepository,
    technicianRepository: TechnicianRepository,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (adminUser.role != UserRole.ADMIN || adminUser.accountStatus != AccountStatus.ACTIVE) {
        androidx.compose.foundation.layout.Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            FeedbackMessage(
                message = "An active administrator account is required to manage this profile.",
                type = FeedbackType.ERROR
            )
        }
        return
    }

    var displayName by remember(adminUser.uid) { mutableStateOf(adminUser.displayName) }
    var phoneNumber by remember(adminUser.uid) { mutableStateOf(adminUser.phoneNumber.orEmpty()) }
    var photoUrl by remember(adminUser.uid) { mutableStateOf(adminUser.photoUrl) }
    var selectedPhotoUri by remember(adminUser.uid) { mutableStateOf<Uri?>(null) }
    var showEditDialog by remember(adminUser.uid) { mutableStateOf(false) }
    var editDisplayName by remember(adminUser.uid) { mutableStateOf(adminUser.displayName) }
    var editPhoneNumber by remember(adminUser.uid) {
        mutableStateOf(adminUser.phoneNumber.orEmpty())
    }
    var editError by remember(adminUser.uid) { mutableStateOf<String?>(null) }
    var isSavingDetails by remember(adminUser.uid) { mutableStateOf(false) }
    var isUploadingPhoto by remember(adminUser.uid) { mutableStateOf(false) }
    var showPasswordResetDialog by remember(adminUser.uid) { mutableStateOf(false) }
    var isSendingPasswordReset by remember(adminUser.uid) { mutableStateOf(false) }
    var showSignOutDialog by remember(adminUser.uid) { mutableStateOf(false) }
    var feedback by remember(adminUser.uid) { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    val scope = rememberCoroutineScope()
    val authEmail = technicianRepository.authenticatedEmail(adminUser)
        ?.takeIf(String::isNotBlank)
    val displayEmail = authEmail ?: adminUser.email?.takeIf(String::isNotBlank)

    LaunchedEffect(adminUser.uid, adminUser.displayName, adminUser.phoneNumber, adminUser.photoUrl) {
        displayName = adminUser.displayName
        phoneNumber = adminUser.phoneNumber.orEmpty()
        photoUrl = adminUser.photoUrl
        editDisplayName = adminUser.displayName
        editPhoneNumber = adminUser.phoneNumber.orEmpty()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            feedback = null
            scope.launch {
                isUploadingPhoto = true
                try {
                    photoUrl = technicianRepository.updateAdminProfilePhoto(adminUser, uri)
                    selectedPhotoUri = null
                    feedback = "Profile photo updated." to FeedbackType.SUCCESS
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    selectedPhotoUri = null
                    feedback = (
                        error.message ?: "Could not update the profile photo."
                        ) to FeedbackType.ERROR
                } finally {
                    isUploadingPhoto = false
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {}
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Brand header matching customer profile style
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Profile",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = com.muyanet.app.ui.theme.BrandPrimary
                    )
                    Text(
                        text = "Manage your admin profile and account security",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            feedback?.let { (message, type) ->
                FeedbackMessage(message = message, type = type)
            }
            MuyaNetCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        displayName = displayName,
                        photoUrl = photoUrl,
                        uri = selectedPhotoUri,
                        size = 72.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusBadge(
                            text = "Administrator",
                            tone = BadgeTone.INFO,
                            showDot = false
                        )
                    }
                }
                CustomTonalButton(
                    text = if (isUploadingPhoto) {
                        "Uploading photo…"
                    } else if (photoUrl != null) {
                        "Update profile photo"
                    } else {
                        "Add profile photo"
                    },
                    onClick = { photoPicker.launch("image/*") },
                    enabled = !isUploadingPhoto && !isSavingDetails,
                    leadingIcon = Icons.Rounded.CameraAlt,
                    fullWidth = true
                )
                CustomOutlinedButton(
                    text = "Edit profile details",
                    onClick = {
                        editDisplayName = displayName
                        editPhoneNumber = phoneNumber
                        editError = null
                        showEditDialog = true
                    },
                    enabled = !isUploadingPhoto && !isSavingDetails,
                    fullWidth = true
                )
            }

            SectionHeader(
                title = "Account details",
                subtitle = "Protected account authorization fields are read-only."
            )
            MuyaNetCard {
                InfoRow(
                    icon = Icons.Rounded.Email,
                    label = "Email address",
                    value = displayEmail ?: "Not available"
                )
                InfoRow(
                    icon = Icons.Rounded.Phone,
                    label = "Phone number",
                    value = phoneNumber.takeIf(String::isNotBlank) ?: "Not provided"
                )
                InfoRow(
                    icon = Icons.Rounded.Badge,
                    label = "Role",
                    value = "Administrator"
                )
                InfoRow(
                    icon = Icons.Rounded.VerifiedUser,
                    label = "Account status",
                    value = "Active"
                )
                adminUser.createdAtMillis?.let { createdAt ->
                    InfoRow(
                        icon = Icons.Rounded.CalendarMonth,
                        label = "Member since",
                        value = DateFormat.getDateInstance(DateFormat.MEDIUM)
                            .format(Date(createdAt))
                    )
                }
            }

            SectionHeader(
                title = "Account security",
                subtitle = "Password changes are handled by Firebase Authentication."
            )
            MuyaNetCard {
                Text(
                    text = if (authEmail == null) {
                        "A password reset link is unavailable because this account has no email address."
                    } else {
                        "Send a secure password reset link to $authEmail."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CustomOutlinedButton(
                    text = if (isSendingPasswordReset) {
                        "Sending reset link…"
                    } else {
                        "Send password reset link"
                    },
                    onClick = { showPasswordResetDialog = true },
                    enabled = authEmail != null && !isSendingPasswordReset &&
                        !isUploadingPhoto && !isSavingDetails,
                    leadingIcon = Icons.Rounded.LockReset,
                    fullWidth = true
                )
            }

            Spacer(Modifier.height(2.dp))
            CustomOutlinedButton(
                text = "Sign out",
                onClick = { showSignOutDialog = true },
                enabled = !isUploadingPhoto && !isSavingDetails && !isSendingPasswordReset,
                leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                isDestructive = true,
                fullWidth = true
            )
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSavingDetails) showEditDialog = false
            },
            title = { Text("Edit profile details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    editError?.let { message ->
                        FeedbackMessage(message = message, type = FeedbackType.ERROR)
                    }
                    OutlinedTextField(
                        value = editDisplayName,
                        onValueChange = {
                            editDisplayName = it
                            editError = null
                        },
                        label = { Text("Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isSavingDetails,
                        shape = RoundedCornerShape(16.dp),
                        supportingText = {
                            Text("${
                                editDisplayName.length
                            }/$MAX_ADMIN_PROFILE_NAME_LENGTH")
                        }
                    )
                    OutlinedTextField(
                        value = editPhoneNumber,
                        onValueChange = {
                            editPhoneNumber = it
                            editError = null
                        },
                        label = { Text("Phone number (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isSavingDetails,
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingDetails,
                    onClick = {
                        val normalizedName = editDisplayName.trim()
                        if (normalizedName.isBlank() ||
                            normalizedName.length > MAX_ADMIN_PROFILE_NAME_LENGTH
                        ) {
                            editError =
                                "Enter a name of 1 to $MAX_ADMIN_PROFILE_NAME_LENGTH characters."
                            return@TextButton
                        }
                        scope.launch {
                            isSavingDetails = true
                            editError = null
                            feedback = null
                            try {
                                technicianRepository.updateAdminProfileDetails(
                                    adminUser = adminUser,
                                    displayName = normalizedName,
                                    phoneNumber = editPhoneNumber
                                )
                                displayName = normalizedName
                                phoneNumber = editPhoneNumber.trim()
                                    .takeIf(String::isNotEmpty)
                                    ?.let { raw ->
                                        val digits = raw.filter(Char::isDigit)
                                        (if (raw.startsWith("+")) "+" else "") + digits
                                    }
                                    .orEmpty()
                                showEditDialog = false
                                feedback = "Profile details updated." to FeedbackType.SUCCESS
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                editError =
                                    error.message ?: "Could not update your profile details."
                            } finally {
                                isSavingDetails = false
                            }
                        }
                    }
                ) {
                    Text(if (isSavingDetails) "Saving…" else "Save changes")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingDetails,
                    onClick = { showEditDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPasswordResetDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSendingPasswordReset) showPasswordResetDialog = false
            },
            title = { Text("Reset administrator password?") },
            text = {
                Text(
                    "Firebase Authentication will send a password reset link to ${authEmail ?: "your account email"}."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSendingPasswordReset && authEmail != null,
                    onClick = {
                        val resetEmail = authEmail ?: return@TextButton
                        scope.launch {
                            isSendingPasswordReset = true
                            feedback = null
                            try {
                                authRepository.sendPasswordResetEmail(resetEmail)
                                showPasswordResetDialog = false
                                feedback = (
                                    "Password reset email sent to $resetEmail."
                                    ) to FeedbackType.SUCCESS
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                feedback = (
                                    error.message ?: "Could not send the password reset email."
                                    ) to FeedbackType.ERROR
                            } finally {
                                isSendingPasswordReset = false
                            }
                        }
                    }
                ) {
                    Text(if (isSendingPasswordReset) "Sending…" else "Send link")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSendingPasswordReset,
                    onClick = { showPasswordResetDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSignOutDialog) {
        ConfirmationDialog(
            title = "Sign out of MuyaNet?",
            message = "You can sign back in anytime using your administrator account.",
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
}
