package com.muyanet.app.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.AppNotification
import com.muyanet.app.data.model.NotificationType
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.ErrorStateView
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.theme.BrandPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun NotificationScreen(
    user: User,
    repository: TechnicianRepository,
    onUnreadCountChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var notifications by remember(user.uid) { mutableStateOf<List<AppNotification>>(emptyList()) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var actionError by remember(user.uid) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val couldNotLoadNotifications = stringResource(R.string.could_not_load_notifications)

    suspend fun loadNotifications() {
        isLoading = true
        loadError = null
        actionError = null
        try {
            val loadedNotifications = repository.loadNotifications(user)
            notifications = loadedNotifications
            onUnreadCountChanged(loadedNotifications.count { !it.isRead })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: couldNotLoadNotifications
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        loadNotifications()
    }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp)) {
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
                    text = stringResource(R.string.notifications_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary
                )
                Text(
                    text = stringResource(R.string.notifications_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { scope.launch { loadNotifications() } }) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.refresh_notifications)
                )
            }
        }

        actionError?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator(message = stringResource(R.string.loading))
                }
            }
            loadError != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorStateView(
                        message = loadError!!,
                        onRetry = { scope.launch { loadNotifications() } }
                    )
                }
            }
            notifications.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        icon = Icons.Rounded.Notifications,
                        title = stringResource(R.string.no_notifications),
                        message = stringResource(R.string.notifications_empty_message)
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications, key = AppNotification::notificationId) { notification ->
                        NotificationCard(
                            notification = notification,
                            onClick = {
                                if (!notification.isRead) {
                                    scope.launch {
                                        try {
                                            repository.markNotificationAsRead(user, notification.notificationId)
                                            val updatedNotifications = notifications.map {
                                                if (it.notificationId == notification.notificationId) {
                                                    it.copy(isRead = true)
                                                } else {
                                                    it
                                                }
                                            }
                                            notifications = updatedNotifications
                                            onUnreadCountChanged(
                                                updatedNotifications.count { !it.isRead }
                                            )
                                            actionError = null
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (error: Exception) {
                                            actionError = error.message ?: couldNotLoadNotifications
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    notification: AppNotification,
    onClick: () -> Unit
) {
    val dateFormatted = remember(notification.createdAtMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(notification.createdAtMillis))
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (notification.isRead) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = if (notification.isRead) null else androidx.compose.foundation.BorderStroke(1.dp, BrandPrimary.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = when (notification.type) {
                    NotificationType.ACCOUNT_APPROVAL -> MaterialTheme.colorScheme.primaryContainer
                    NotificationType.VERIFICATION_UPDATE -> MaterialTheme.colorScheme.secondaryContainer
                    NotificationType.REVIEW_MODERATION,
                    NotificationType.CUSTOMER_REVIEW -> MaterialTheme.colorScheme.tertiaryContainer
                    NotificationType.ADMIN_ALERT -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (notification.isRead) Icons.Rounded.Notifications else Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(BrandPrimary)
                        )
                    }
                }
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateFormatted,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
