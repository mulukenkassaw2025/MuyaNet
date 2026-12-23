package com.muyanet.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.theme.BrandPrimary

private enum class AdminManageSection {
    NONE, USERS, VERIFICATION, CATEGORIES, REVIEWS
}

@Composable
fun AdminManageTab(
    user: User,
    repository: TechnicianRepository,
    authRepository: AuthRepository,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (user.role != UserRole.ADMIN || user.accountStatus != AccountStatus.ACTIVE) return

    var activeSection by remember { mutableStateOf(AdminManageSection.NONE) }

    when (activeSection) {
        AdminManageSection.USERS -> AdminUserManagementScreen(
            adminUser = user,
            repository = repository,
            onNavigateBack = { activeSection = AdminManageSection.NONE },
            onSignOut = onSignOut,
            modifier = modifier
        )
        AdminManageSection.VERIFICATION -> AdminTechnicianVerificationScreen(
            adminUser = user,
            repository = repository,
            onNavigateBack = { activeSection = AdminManageSection.NONE },
            onSignOut = onSignOut,
            modifier = modifier
        )
        AdminManageSection.CATEGORIES -> AdminServiceCategoryManagementScreen(
            adminUser = user,
            repository = repository,
            onNavigateBack = { activeSection = AdminManageSection.NONE },
            onSignOut = onSignOut,
            modifier = modifier
        )
        AdminManageSection.REVIEWS -> AdminReviewModerationScreen(
            user = user,
            repository = repository,
            onNavigateBack = { activeSection = AdminManageSection.NONE },
            onSignOut = onSignOut,
            modifier = modifier
        )
        AdminManageSection.NONE -> AdminManageMenuScreen(
            onOpenUsers = { activeSection = AdminManageSection.USERS },
            onOpenVerification = { activeSection = AdminManageSection.VERIFICATION },
            onOpenCategories = { activeSection = AdminManageSection.CATEGORIES },
            onOpenReviews = { activeSection = AdminManageSection.REVIEWS },
            modifier = modifier
        )
    }
}

@Composable
private fun AdminManageMenuScreen(
    onOpenUsers: () -> Unit,
    onOpenVerification: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenReviews: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.manage),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary
                )
                Text(
                    text = stringResource(R.string.platform_admin_tools),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section: Users
        ManageSectionLabel(stringResource(R.string.users_accounts_section))
        ManageMenuCard(
            icon = Icons.Rounded.People,
            title = stringResource(R.string.user_management),
            description = stringResource(R.string.manage_users_description),
            onClick = onOpenUsers
        )

        // Section: Technicians
        ManageSectionLabel(stringResource(R.string.technician_quality_section))
        ManageMenuCard(
            icon = Icons.Rounded.VerifiedUser,
            title = stringResource(R.string.technician_verification),
            description = stringResource(R.string.manage_verification_description),
            onClick = onOpenVerification
        )
        ManageMenuCard(
            icon = Icons.Rounded.Star,
            title = stringResource(R.string.review_moderation),
            description = stringResource(R.string.manage_reviews_description),
            onClick = onOpenReviews
        )

        // Section: Content
        ManageSectionLabel(stringResource(R.string.platform_content_section))
        ManageMenuCard(
            icon = Icons.Rounded.Build,
            title = stringResource(R.string.service_categories),
            description = stringResource(R.string.manage_categories_description),
            onClick = onOpenCategories
        )
    }
}

@Composable
private fun ManageSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
    )
}

@Composable
private fun ManageMenuCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(12.dp),
                color = BrandPrimary.copy(alpha = 0.1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = BrandPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
