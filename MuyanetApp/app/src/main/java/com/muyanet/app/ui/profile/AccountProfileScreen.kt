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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.admin.ReviewModerationSection
import com.muyanet.app.ui.components.BadgeTone
import com.muyanet.app.ui.components.ConfirmationDialog
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.InfoRow
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.UserAvatar
import com.muyanet.app.ui.components.badgeTone
import java.text.DateFormat
import java.util.Date

@Composable
fun AccountProfileScreen(
    user: User,
    repository: TechnicianRepository,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onEditTechnicianProfile: (() -> Unit)? = null,
    onManageVerification: (() -> Unit)? = null
) {
    var showSignOutDialog by remember { mutableStateOf(false) }
    val email = remember(user.uid) { repository.authenticatedEmail(user) }

    Column(modifier = modifier.fillMaxSize()) {
        MuyaNetTopBar(
            title = "Account",
            subtitle = if (user.role == UserRole.TECHNICIAN) {
                "Technician profile & settings"
            } else {
                "Personal details & settings"
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Identity Summary Card
            MuyaNetCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        displayName = user.displayName,
                        photoUrl = user.photoUrl,
                        size = 64.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(
                                text = user.role.name.lowercase().replaceFirstChar { it.uppercase() },
                                tone = BadgeTone.INFO,
                                showDot = false
                            )
                            StatusBadge(
                                text = user.accountStatus.name.lowercase()
                                    .replaceFirstChar { it.uppercase() },
                                tone = user.accountStatus.badgeTone()
                            )
                        }
                    }
                }
            }

            if (user.role == UserRole.ADMIN) {
                ReviewModerationSection(
                    user = user,
                    repository = repository
                )
            }

            // Technician Tools (only for Technician role)
            if (user.role == UserRole.TECHNICIAN &&
                (onEditTechnicianProfile != null || onManageVerification != null)
            ) {
                SectionHeader(
                    title = "Professional tools",
                    subtitle = "Manage your public profile and verification status"
                )
                MuyaNetCard(contentPadding = 6.dp) {
                    Column {
                        onEditTechnicianProfile?.let { editAction ->
                            AccountActionRow(
                                icon = Icons.Rounded.Edit,
                                title = "Edit professional profile",
                                subtitle = "Services, skills, experience, photo & bio",
                                onClick = editAction
                            )
                        }
                        if (onEditTechnicianProfile != null && onManageVerification != null) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                        }
                        onManageVerification?.let { verifyAction ->
                            AccountActionRow(
                                icon = Icons.Rounded.VerifiedUser,
                                title = "Verification documents",
                                subtitle = "Identity & professional qualification review",
                                onClick = verifyAction
                            )
                        }
                    }
                }
            }

            // Contact & Account Details
            SectionHeader(
                title = "Account details",
                subtitle = "Information registered on your MuyaNet account"
            )
            MuyaNetCard {
                email?.takeIf(String::isNotBlank)?.let {
                    InfoRow(
                        icon = Icons.Rounded.Email,
                        label = "Email address",
                        value = it
                    )
                }
                user.phoneNumber?.takeIf(String::isNotBlank)?.let {
                    InfoRow(
                        icon = Icons.Rounded.Phone,
                        label = "Phone number",
                        value = it
                    )
                }
                user.city?.takeIf(String::isNotBlank)?.let {
                    InfoRow(
                        icon = Icons.Rounded.LocationCity,
                        label = "City",
                        value = it
                    )
                }
                user.address?.takeIf(String::isNotBlank)?.let {
                    InfoRow(
                        icon = Icons.Rounded.Home,
                        label = if (user.role == UserRole.TECHNICIAN) "Service address" else "Home address",
                        value = it
                    )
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

            Spacer(Modifier.height(4.dp))

            CustomOutlinedButton(
                text = "Sign out",
                onClick = { showSignOutDialog = true },
                leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                isDestructive = true,
                fullWidth = true
            )

            Spacer(Modifier.height(8.dp))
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
}

@Composable
private fun AccountActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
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
                    text = subtitle,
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
