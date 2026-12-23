package com.muyanet.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.AdminDashboardStats
import com.muyanet.app.data.model.AdminPlatformActivity
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatTile
import com.muyanet.app.ui.language.localizedTitle
import com.muyanet.app.ui.theme.StatusError
import com.muyanet.app.ui.theme.StatusSuccess
import com.muyanet.app.ui.theme.StatusWarning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private sealed interface AdminDashboardState {
    data object Loading : AdminDashboardState
    data class Content(
        val stats: AdminDashboardStats,
        val refreshError: String? = null
    ) : AdminDashboardState
    data class Error(val message: String) : AdminDashboardState
}

private data class AdminDashboardMetric(
    val key: String,
    val label: String,
    val value: Long,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun AdminDashboardScreen(
    user: User,
    repository: TechnicianRepository,
    onOpenReviews: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenVerification: () -> Unit,
    onOpenServiceCategories: () -> Unit,
    onOpenAccount: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (user.role != UserRole.ADMIN || user.accountStatus != AccountStatus.ACTIVE) {
        EmptyStateView(
            title = stringResource(R.string.administrator_access_required),
            message = stringResource(R.string.admin_access_subtitle),
            icon = Icons.Outlined.Person,
            actionLabel = stringResource(R.string.sign_out),
            onAction = onSignOut,
            modifier = modifier
        )
        return
    }

    var dashboardState by remember(user.uid) {
        mutableStateOf<AdminDashboardState>(AdminDashboardState.Loading)
    }
    var isRefreshing by remember(user.uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun loadDashboard(manualRefresh: Boolean) {
        val previousContent = dashboardState as? AdminDashboardState.Content
        if (manualRefresh) {
            isRefreshing = true
            previousContent?.let {
                dashboardState = it.copy(refreshError = null)
            }
        } else if (previousContent == null) {
            dashboardState = AdminDashboardState.Loading
        }

        try {
            dashboardState = AdminDashboardState.Content(
                stats = repository.loadAdminDashboardStats(user)
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val message = error.message ?: "Could not load the administrator dashboard."
            dashboardState = previousContent?.copy(refreshError = message)
                ?: AdminDashboardState.Error(message)
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(user.uid) {
        loadDashboard(manualRefresh = false)
    }

    val metrics = (dashboardState as? AdminDashboardState.Content)
        ?.stats
        ?.toMetrics()
        .orEmpty()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MuyaNetTopBar(
                title = stringResource(R.string.dashboard),
                subtitle = stringResource(R.string.platform_overview),
                actions = {
                    IconButton(
                        onClick = {
                            scope.launch { loadDashboard(manualRefresh = true) }
                        },
                        enabled = !isRefreshing &&
                            dashboardState !is AdminDashboardState.Loading
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.refresh_dashboard)
                        )
                    }
                    IconButton(onClick = onOpenAccount) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = stringResource(R.string.admin_profile)
                        )
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = stringResource(R.string.sign_out)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val state = dashboardState) {
                AdminDashboardState.Loading -> item(
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    LoadingIndicator(message = stringResource(R.string.loading))
                }
                is AdminDashboardState.Error -> item(
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeedbackMessage(
                            message = state.message,
                            type = FeedbackType.ERROR
                        )
                        CustomButton(
                            text = stringResource(R.string.retry),
                            onClick = {
                                scope.launch { loadDashboard(manualRefresh = false) }
                            },
                            fullWidth = true
                        )
                    }
                }
                is AdminDashboardState.Content -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader(
                            title = stringResource(R.string.platform_overview),
                            subtitle = stringResource(R.string.platform_overview_subtitle)
                        )
                    }
                    items(metrics, key = AdminDashboardMetric::key) { metric ->
                        StatTile(
                            label = metric.label,
                            value = metric.value.toString(),
                            icon = metric.icon,
                            accentColor = metric.accent
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader(
                            title = stringResource(R.string.admin),
                            subtitle = stringResource(R.string.platform_admin_tools)
                        )
                    }
                    item {
                        AdminNavigationCard(
                            title = stringResource(R.string.user_management),
                            description = stringResource(R.string.manage_users_description),
                            icon = Icons.Rounded.People,
                            onClick = onOpenUsers
                        )
                    }
                    item {
                        AdminNavigationCard(
                            title = stringResource(R.string.service_categories),
                            description = stringResource(R.string.manage_categories_description),
                            icon = Icons.Rounded.Build,
                            onClick = onOpenServiceCategories
                        )
                    }
                    item {
                        AdminNavigationCard(
                            title = stringResource(R.string.technician_verification),
                            description = stringResource(R.string.manage_verification_description),
                            icon = Icons.Rounded.VerifiedUser,
                            onClick = onOpenVerification
                        )
                    }
                    item {
                        AdminNavigationCard(
                            title = stringResource(R.string.review_moderation),
                            description = stringResource(R.string.manage_reviews_description),
                            icon = Icons.Rounded.Star,
                            onClick = onOpenReviews
                        )
                    }
                    item {
                        AdminNavigationCard(
                            title = stringResource(R.string.account_settings),
                            description = stringResource(R.string.view_admin_account_details),
                            icon = Icons.Outlined.Person,
                            onClick = onOpenAccount
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            state.refreshError?.let { message ->
                                FeedbackMessage(
                                    message = message,
                                    type = FeedbackType.ERROR
                                )
                            }
                            SectionHeader(
                                title = stringResource(R.string.recent_activity),
                                subtitle = stringResource(R.string.recent_activity_description)
                            )
                        }
                    }
                    if (state.stats.recentActivities.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyStateView(
                                title = stringResource(R.string.no_recent_activity),
                                message = stringResource(R.string.no_recent_activity_message),
                                icon = Icons.Rounded.Schedule
                            )
                        }
                    } else {
                        items(
                            items = state.stats.recentActivities,
                            key = AdminPlatformActivity::id,
                            span = { GridItemSpan(maxLineSpan) }
                        ) { activity ->
                            ActivityCard(activity = activity)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminDashboardStats.toMetrics() = listOf(
    AdminDashboardMetric(
        key = "customers",
        label = stringResource(R.string.registered_customers),
        value = registeredCustomers,
        icon = Icons.Outlined.Person,
        accent = MaterialTheme.colorScheme.primary
    ),
    AdminDashboardMetric(
        key = "technicians",
        label = stringResource(R.string.registered_technicians),
        value = registeredTechnicians,
        icon = Icons.Rounded.Build,
        accent = MaterialTheme.colorScheme.secondary
    ),
    AdminDashboardMetric(
        key = "approved-technicians",
        label = stringResource(R.string.approved_technicians),
        value = approvedTechnicians,
        icon = Icons.Rounded.VerifiedUser,
        accent = StatusSuccess
    ),
    AdminDashboardMetric(
        key = "pending-verification",
        label = stringResource(R.string.pending_verification),
        value = pendingVerificationSubmissions,
        icon = Icons.Rounded.Schedule,
        accent = StatusWarning
    ),
    AdminDashboardMetric(
        key = "restricted-accounts",
        label = stringResource(R.string.suspended_deactivated),
        value = suspendedOrDeactivatedAccounts,
        icon = Icons.Rounded.VerifiedUser,
        accent = StatusError
    )
)

@Composable
private fun AdminNavigationCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    MuyaNetCard(
        contentPadding = 12.dp,
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ActivityCard(activity: AdminPlatformActivity) {
    MuyaNetCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = activity.localizedTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = activity.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(Date(activity.occurredAtMillis)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
