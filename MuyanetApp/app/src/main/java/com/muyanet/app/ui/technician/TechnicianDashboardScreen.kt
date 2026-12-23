package com.muyanet.app.ui.technician

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianFeedback
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.TechnicianVerificationRequest
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.VerificationStatus
import com.muyanet.app.data.model.VerificationType
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.language.LanguageSelectorButton
import com.muyanet.app.ui.language.AvailabilityStatus.localizedLabel
import com.muyanet.app.ui.language.LocalAppLanguage
import com.muyanet.app.ui.language.VerificationStatus.localizedLabel
import com.muyanet.app.ui.language.VerificationType.localizedLabel
import com.muyanet.app.ui.language.WorkingDay.localizedLabel
import com.muyanet.app.ui.components.BadgeTone
import com.muyanet.app.ui.components.ConfirmationDialog
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTonalButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.ErrorStateView
import com.muyanet.app.ui.components.InfoRow
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatTile
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.UserAvatar
import com.muyanet.app.ui.components.badgeTone
import com.muyanet.app.ui.theme.BrandAccent
import com.muyanet.app.ui.theme.BrandPrimary
import com.muyanet.app.ui.theme.StatusSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private data class TechnicianDashboardData(
    val profile: TechnicianProfile?,
    val categories: List<ServiceCategory>,
    val verificationRequests: List<TechnicianVerificationRequest>,
    val feedback: TechnicianFeedback
)

@Composable
fun TechnicianDashboardScreen(
    user: User,
    repository: TechnicianRepository,
    onEditProfile: () -> Unit,
    onManageAvailability: () -> Unit,
    onManagePortfolio: () -> Unit,
    onManageVerification: () -> Unit,
    onSignOut: () -> Unit,
    embeddedInBottomNav: Boolean = false
) {
    var dashboard by remember(user.uid) {
        mutableStateOf<TechnicianDashboardData?>(null)
    }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun reloadDashboard() {
        isLoading = true
        loadError = null
        try {
            dashboard = TechnicianDashboardData(
                profile = repository.loadProfile(user),
                categories = repository.loadServiceCategories(
                    user,
                    includeInactive = true
                ),
                verificationRequests = repository.loadVerificationRequests(user),
                feedback = repository.loadCustomerFeedback(user)
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load your technician dashboard."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        reloadDashboard()
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Brand header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    displayName = user.displayName,
                    photoUrl = user.photoUrl,
                    size = 44.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    val firstName = user.displayName.trim().split(Regex("\\s+")).firstOrNull()
                        ?.takeIf(String::isNotBlank) ?: user.displayName
                    Text(
                        text = stringResource(R.string.greeting_name, firstName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.technician_role),
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LanguageSelectorButton(
                    currentLanguage = LocalAppLanguage.current
                )
                IconButton(
                    onClick = { scope.launch { reloadDashboard() } },
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.refresh_dashboard)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Hero label
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "MuyaNet",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.technician_dashboard_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            when {
                isLoading -> LoadingIndicator(message = stringResource(R.string.loading))
                loadError != null -> ErrorStateView(
                    message = loadError!!,
                    onRetry = { scope.launch { reloadDashboard() } }
                )
                dashboard != null -> DashboardDetails(
                    user = user,
                    dashboard = dashboard!!,
                    onEditProfile = onEditProfile,
                    onManageAvailability = onManageAvailability,
                    onManagePortfolio = onManagePortfolio,
                    onManageVerification = onManageVerification
                )
            }

            if (!embeddedInBottomNav) {
                CustomOutlinedButton(
                    text = stringResource(R.string.sign_out),
                    onClick = { showSignOutDialog = true },
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    isDestructive = true,
                    fullWidth = true
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }

    if (showSignOutDialog) {
        ConfirmationDialog(
            title = stringResource(R.string.sign_out_confirmation),
            message = stringResource(R.string.sign_out_message),
            confirmText = stringResource(R.string.sign_out),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardDetails(
    user: User,
    dashboard: TechnicianDashboardData,
    onEditProfile: () -> Unit,
    onManageAvailability: () -> Unit,
    onManagePortfolio: () -> Unit,
    onManageVerification: () -> Unit
) {
    val profile = dashboard.profile
    val completion = profile?.completionPercent ?: 0
    val categoriesById = remember(dashboard.categories) {
        dashboard.categories.associateBy(ServiceCategory::id)
    }
    val selectedServices = profile?.serviceCategoryIds.orEmpty().map { id ->
        categoriesById[id]?.name ?: id
    }
    val availability = profile?.availabilityStatus ?: AvailabilityStatus.OFF_DUTY
    val approvedVerifications = VerificationType.values().count { type ->
        dashboard.verificationRequests.firstOrNull { it.verificationType == type }?.status ==
            VerificationStatus.APPROVED
    }

    // Hero Profile & Completion Card
    MuyaNetCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                displayName = profile?.displayName?.takeIf(String::isNotBlank) ?: user.displayName,
                photoUrl = profile?.photoUrl ?: user.photoUrl,
                size = 60.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = profile?.displayName?.takeIf(String::isNotBlank) ?: user.displayName,
                    style = MaterialTheme.typography.titleLarge
                )
                StatusBadge(
                    text = availability.displayName,
                    tone = availability.badgeTone()
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_completion),
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "$completion%",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (completion == 100) StatusSuccess else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { completion / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                strokeCap = StrokeCap.Round,
                color = if (completion == 100) StatusSuccess else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Text(
                text = if (completion == 100) {
                    stringResource(R.string.profile_visible_to_customers)
                } else {
                    stringResource(R.string.complete_profile_to_appear)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        CustomTonalButton(
            text = if (completion == 100) {
                stringResource(R.string.edit_professional_profile)
            } else {
                stringResource(R.string.complete_profile)
            },
            onClick = onEditProfile,
            leadingIcon = Icons.Rounded.Edit,
            fullWidth = true
        )
    }

    // Stat Tiles
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatTile(
            label = if (dashboard.feedback.reviewCount == 1) {
                stringResource(R.string.one_review)
            } else {
                stringResource(R.string.reviews_count, dashboard.feedback.reviewCount)
            },
            value = if (dashboard.feedback.reviewCount == 0) {
                "—"
            } else {
                String.format(Locale.ROOT, "%.1f / 5", dashboard.feedback.averageRating)
            },
            icon = Icons.Rounded.Star,
            accentColor = BrandAccent,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = stringResource(R.string.verified_checks),
            value = "$approvedVerifications / ${VerificationType.values().size}",
            icon = Icons.Rounded.VerifiedUser,
            accentColor = StatusSuccess,
            modifier = Modifier.weight(1f)
        )
    }

    // Quick Actions
    SectionHeader(
        title = stringResource(R.string.quick_actions),
        subtitle = stringResource(R.string.quick_actions_subtitle)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickActionCard(
            icon = Icons.Rounded.Schedule,
            label = stringResource(R.string.availability_title),
            onClick = onManageAvailability,
            modifier = Modifier.weight(1f)
        )
        QuickActionCard(
            icon = Icons.Rounded.PhotoLibrary,
            label = stringResource(R.string.portfolio),
            onClick = onManagePortfolio,
            modifier = Modifier.weight(1f)
        )
        QuickActionCard(
            icon = Icons.Rounded.VerifiedUser,
            label = stringResource(R.string.verification),
            onClick = onManageVerification,
            modifier = Modifier.weight(1f)
        )
    }

    // Professional Profile Summary
    SectionHeader(
        title = stringResource(R.string.professional_summary),
        actionText = stringResource(R.string.edit),
        onActionClick = onEditProfile
    )
    MuyaNetCard {
        InfoRow(
            icon = Icons.Rounded.WorkHistory,
            label = stringResource(R.string.experience_label),
            value = profile?.yearsExperience?.let {
                if (it == 1) stringResource(R.string.one_year)
                else stringResource(R.string.years_count, it)
            } ?: stringResource(R.string.not_provided)
        )
        InfoRow(
            icon = Icons.Rounded.LocationOn,
            label = stringResource(R.string.service_area),
            value = profile?.serviceArea?.let { "${it.city}, ${it.address}" }
                ?: stringResource(R.string.not_provided)
        )
        InfoRow(
            icon = Icons.Rounded.Phone,
            label = stringResource(R.string.public_phone),
            value = profile?.phoneNumber ?: user.phoneNumber
                ?: stringResource(R.string.not_provided)
        )

        if (selectedServices.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                selectedServices.forEach { service ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = service,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        profile?.biography?.takeIf(String::isNotBlank)?.let { biography ->
            Text(
                text = biography,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Working Hours
    SectionHeader(
        title = stringResource(R.string.availability_and_hours),
        actionText = stringResource(R.string.manage),
        onActionClick = onManageAvailability
    )
    MuyaNetCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.current_status),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            StatusBadge(
                text = availability.localizedLabel(),
                tone = availability.badgeTone()
            )
        }
        if (profile?.workingHours.isNullOrEmpty()) {
            Text(
                text = stringResource(R.string.no_working_hours),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            profile.workingHours.forEach { schedule ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = schedule.dayOfWeek.localizedLabel(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${schedule.startLocalTime} – ${schedule.endLocalTime}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Verification Status
    SectionHeader(
        title = stringResource(R.string.verification_status),
        actionText = stringResource(R.string.submitted_documents),
        onActionClick = onManageVerification
    )
    MuyaNetCard {
        VerificationType.values().forEachIndexed { index, type ->
            val latestRequest = dashboard.verificationRequests
                .firstOrNull { it.verificationType == type }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = type.localizedLabel(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    StatusBadge(
                        text = latestRequest?.status?.localizedLabel()
                            ?: stringResource(R.string.not_submitted),
                        tone = latestRequest?.status?.badgeTone() ?: BadgeTone.NEUTRAL
                    )
                }
                latestRequest?.rejectionReason?.takeIf(String::isNotBlank)?.let { reason ->
                    Text(
                        text = stringResource(R.string.feedback_reason, reason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (index < VerificationType.values().lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }

    // Customer Feedback
    SectionHeader(
        title = stringResource(R.string.customer_feedback),
        subtitle = if (dashboard.feedback.reviewCount == 0) {
            stringResource(R.string.approved_reviews_subtitle)
        } else {
            if (dashboard.feedback.reviewCount == 1) {
                stringResource(R.string.one_approved_review)
            } else {
                stringResource(R.string.approved_reviews_count, dashboard.feedback.reviewCount)
            }
        }
    )
    if (dashboard.feedback.approvedReviews.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.RateReview,
            title = stringResource(R.string.no_reviews_yet),
            message = stringResource(R.string.no_customer_feedback_yet)
        )
    } else {
        dashboard.feedback.approvedReviews.forEach { review ->
            MuyaNetCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = "${review.rating} / 5",
                        tone = BadgeTone.WARNING,
                        leadingIcon = Icons.Rounded.Star
                    )
                    Text(
                        text = DateFormat.getDateInstance(DateFormat.MEDIUM)
                            .format(Date(review.createdAtMillis)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = review.comment?.takeIf(String::isNotBlank)
                        ?: stringResource(R.string.review_comment_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MuyaNetCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = 12.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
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
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}
