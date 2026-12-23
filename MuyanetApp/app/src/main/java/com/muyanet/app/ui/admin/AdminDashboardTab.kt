package com.muyanet.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.AdminDashboardStats
import com.muyanet.app.data.model.AdminPlatformActivity
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.language.LanguageSelectorButton
import com.muyanet.app.ui.language.LocalAppLanguage
import com.muyanet.app.ui.language.localizedTitle
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.StatTile
import com.muyanet.app.ui.components.UserAvatar
import com.muyanet.app.ui.theme.BrandPrimary
import com.muyanet.app.ui.theme.StatusError
import com.muyanet.app.ui.theme.StatusSuccess
import com.muyanet.app.ui.theme.StatusWarning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private sealed interface AdminDashboardTabState {
    data object Loading : AdminDashboardTabState
    data class Content(
        val stats: AdminDashboardStats,
        val refreshError: String? = null
    ) : AdminDashboardTabState
    data class Error(val message: String) : AdminDashboardTabState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardTab(
    user: User,
    repository: TechnicianRepository,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (user.role != UserRole.ADMIN || user.accountStatus != AccountStatus.ACTIVE) return

    var state by remember(user.uid) {
        mutableStateOf<AdminDashboardTabState>(AdminDashboardTabState.Loading)
    }
    var isRefreshing by remember(user.uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun load(manual: Boolean) {
        val prev = state as? AdminDashboardTabState.Content
        if (manual) {
            isRefreshing = true
            prev?.let { state = it.copy(refreshError = null) }
        } else if (prev == null) {
            state = AdminDashboardTabState.Loading
        }
        try {
            state = AdminDashboardTabState.Content(repository.loadAdminDashboardStats(user))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message ?: "Could not load dashboard."
            state = prev?.copy(refreshError = msg) ?: AdminDashboardTabState.Error(msg)
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(user.uid) { load(false) }

    val firstName = user.displayName.trim().split(" ").firstOrNull() ?: user.displayName

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { scope.launch { load(true) } },
        modifier = modifier.fillMaxSize()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar row
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(vertical = 8.dp),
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
                            Text(
                                text = stringResource(R.string.greeting_name, firstName),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.administrator_role),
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
                        onClick = { scope.launch { load(true) } },
                        enabled = !isRefreshing && state !is AdminDashboardTabState.Loading
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.refresh)
                        )
                    }
                }
                }
            }

            // Hero text
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "MuyaNet ${stringResource(R.string.admin_role)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.platform_overview),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            when (val s = state) {
                AdminDashboardTabState.Loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                    LoadingIndicator(
                        message = stringResource(R.string.loading),
                        modifier = Modifier.padding(vertical = 32.dp)
                    )
                }
                is AdminDashboardTabState.Error -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeedbackMessage(message = s.message, type = FeedbackType.ERROR)
                        CustomButton(
                            text = stringResource(R.string.retry),
                            onClick = { scope.launch { load(false) } },
                            fullWidth = true
                        )
                    }
                }
                is AdminDashboardTabState.Content -> {
                    s.refreshError?.let { err ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            FeedbackMessage(message = err, type = FeedbackType.ERROR)
                        }
                    }

                    // Stats label
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = stringResource(R.string.statistics),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Stat tiles
                    item {
                        StatTile(
                            label = stringResource(R.string.registered_customers),
                            value = s.stats.registeredCustomers.toString(),
                            icon = Icons.Rounded.People,
                            accentColor = StatusSuccess
                        )
                    }
                    item {
                        StatTile(
                            label = stringResource(R.string.registered_technicians),
                            value = s.stats.registeredTechnicians.toString(),
                            icon = Icons.Rounded.Build,
                            accentColor = BrandPrimary
                        )
                    }
                    item {
                        StatTile(
                            label = stringResource(R.string.verified),
                            value = s.stats.approvedTechnicians.toString(),
                            icon = Icons.Rounded.VerifiedUser,
                            accentColor = StatusSuccess
                        )
                    }
                    item {
                        StatTile(
                            label = stringResource(R.string.pending_verif),
                            value = s.stats.pendingVerificationSubmissions.toString(),
                            icon = Icons.Rounded.Schedule,
                            accentColor = StatusWarning
                        )
                    }
                    item {
                        StatTile(
                            label = stringResource(R.string.suspended),
                            value = s.stats.suspendedOrDeactivatedAccounts.toString(),
                            icon = Icons.Rounded.People,
                            accentColor = StatusError
                        )
                    }

                    // Recent activity
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = stringResource(R.string.recent_activity),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (s.stats.recentActivities.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyStateView(
                                title = stringResource(R.string.no_recent_activity),
                                message = stringResource(R.string.no_recent_activity_message),
                                icon = Icons.Rounded.Schedule
                            )
                        }
                    } else {
                        items(
                            items = s.stats.recentActivities,
                            key = AdminPlatformActivity::id,
                            span = { GridItemSpan(maxLineSpan) }
                        ) { activity ->
                            AdminActivityCard(activity)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminActivityCard(activity: AdminPlatformActivity) {
    MuyaNetCard {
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
                text = DateFormat.getTimeInstance(DateFormat.SHORT)
                    .format(Date(activity.occurredAtMillis)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp)
            )
        }
    }
}
