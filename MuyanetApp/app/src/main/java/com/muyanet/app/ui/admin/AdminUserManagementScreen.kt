package com.muyanet.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.badgeTone
import com.muyanet.app.ui.language.AccountStatus.localizedLabel
import com.muyanet.app.ui.language.UserRole.localizedLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private sealed interface AdminUsersState {
    data object Loading : AdminUsersState
    data class Content(
        val users: List<User>,
        val error: String? = null
    ) : AdminUsersState
    data class Error(val message: String) : AdminUsersState
}

@Composable
fun AdminUserManagementScreen(
    adminUser: User,
    repository: TechnicianRepository,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (adminUser.role != UserRole.ADMIN || adminUser.accountStatus != AccountStatus.ACTIVE) {
        EmptyStateView(
            icon = Icons.Outlined.Person,
            title = "Administrator access required",
            message = "Sign in with an active administrator account to manage users.",
            actionLabel = "Sign out",
            onAction = onSignOut,
            modifier = modifier
        )
        return
    }

    var usersState by remember(adminUser.uid) {
        mutableStateOf<AdminUsersState>(AdminUsersState.Loading)
    }
    var selectedUser by remember(adminUser.uid) { mutableStateOf<User?>(null) }
    var searchQuery by rememberSaveable(adminUser.uid) { mutableStateOf("") }
    var roleFilter by remember(adminUser.uid) { mutableStateOf<UserRole?>(null) }
    var statusFilter by remember(adminUser.uid) { mutableStateOf<AccountStatus?>(null) }
    var isRefreshing by remember(adminUser.uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun loadUsers() {
        val previousContent = usersState as? AdminUsersState.Content
        isRefreshing = true
        if (previousContent == null) {
            usersState = AdminUsersState.Loading
        } else {
            usersState = previousContent.copy(error = null)
        }

        try {
            usersState = AdminUsersState.Content(repository.loadAdminUsers(adminUser))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val message = error.message ?: "Could not load customer and technician accounts."
            usersState = previousContent?.copy(error = message)
                ?: AdminUsersState.Error(message)
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(adminUser.uid) {
        loadUsers()
    }

    val content = usersState as? AdminUsersState.Content
    val filteredUsers = remember(content?.users, searchQuery, roleFilter, statusFilter) {
        filterAdminUsers(
            users = content?.users.orEmpty(),
            query = searchQuery,
            role = roleFilter,
            status = statusFilter
        )
    }

    selectedUser?.let { account ->
        AdminUserDetailsScreen(
            adminUser = adminUser,
            account = account,
            repository = repository,
            onNavigateBack = { selectedUser = null },
            onSignOut = onSignOut,
            onAccountUpdated = { updatedAccount ->
                selectedUser = updatedAccount
                val currentContent = usersState as? AdminUsersState.Content
                if (currentContent != null) {
                    usersState = currentContent.copy(
                        users = currentContent.users.map { user ->
                            if (user.uid == updatedAccount.uid) updatedAccount else user
                        }
                    )
                }
            }
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MuyaNetTopBar(
                title = "User management",
                subtitle = "Customers and technicians",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = { scope.launch { loadUsers() } },
                        enabled = !isRefreshing
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh accounts"
                        )
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Registered accounts",
                    subtitle = "Search by name or email, then filter by account role and status."
                )
            }
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search name or email") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoleFilterMenu(
                        selectedRole = roleFilter,
                        onRoleSelected = { roleFilter = it },
                        modifier = Modifier.weight(1f)
                    )
                    AccountStatusFilterMenu(
                        selectedStatus = statusFilter,
                        onStatusSelected = { statusFilter = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            when (val state = usersState) {
                AdminUsersState.Loading -> item {
                    LoadingIndicator(message = "Loading registered accounts…")
                }
                is AdminUsersState.Error -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeedbackMessage(message = state.message, type = FeedbackType.ERROR)
                        CustomOutlinedButton(
                            text = "Try again",
                            onClick = { scope.launch { loadUsers() } },
                            fullWidth = true
                        )
                    }
                }
                is AdminUsersState.Content -> {
                    state.error?.let { message ->
                        item {
                            FeedbackMessage(message = message, type = FeedbackType.ERROR)
                        }
                    }
                    item {
                        Text(
                            text = "${filteredUsers.size} account${if (filteredUsers.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (filteredUsers.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Outlined.Person,
                                title = if (state.users.isEmpty()) {
                                    "No customer or technician accounts"
                                } else {
                                    "No matching accounts"
                                },
                                message = if (state.users.isEmpty()) {
                                    "Registered customer and technician accounts will appear here."
                                } else {
                                    "Try changing the search text or account filters."
                                }
                            )
                        }
                    } else {
                        items(filteredUsers, key = User::uid) { account ->
                            AdminUserCard(
                                user = account,
                                onClick = { selectedUser = account }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleFilterMenu(
    selectedRole: UserRole?,
    onRoleSelected: (UserRole?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick = { expanded = true }) {
            Text(
                text = "Role: ${selectedRole?.displayName() ?: "All"}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("All roles") },
                onClick = {
                    onRoleSelected(null)
                    expanded = false
                }
            )
            listOf(UserRole.CUSTOMER, UserRole.TECHNICIAN).forEach { role ->
                DropdownMenuItem(
                    text = { Text(role.displayName()) },
                    onClick = {
                        onRoleSelected(role)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun AccountStatusFilterMenu(
    selectedStatus: AccountStatus?,
    onStatusSelected: (AccountStatus?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick = { expanded = true }) {
            Text(
                text = "Status: ${selectedStatus?.displayName() ?: "All"}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("All statuses") },
                onClick = {
                    onStatusSelected(null)
                    expanded = false
                }
            )
            AccountStatus.entries.forEach { status ->
                DropdownMenuItem(
                    text = { Text(status.displayName()) },
                    onClick = {
                        onStatusSelected(status)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun AdminUserCard(user: User, onClick: () -> Unit) {
    MuyaNetCard(
        contentPadding = 14.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = user.email?.takeIf(String::isNotBlank) ?: "Email unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusBadge(
                text = user.accountStatus.displayName(),
                tone = user.accountStatus.badgeTone()
            )
        }
        Text(
            text = user.role.displayName(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun AdminUserDetailsScreen(
    adminUser: User,
    account: User,
    repository: TechnicianRepository,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    onAccountUpdated: (User) -> Unit,
    modifier: Modifier = Modifier
) {
    var showStatusConfirmation by remember(account.uid) { mutableStateOf(false) }
    var isUpdating by remember(account.uid) { mutableStateOf(false) }
    var actionMessage by remember(account.uid) {
        mutableStateOf<Pair<String, FeedbackType>?>(null)
    }
    val scope = rememberCoroutineScope()
    val isRestricted = account.accountStatus in setOf(
        AccountStatus.SUSPENDED,
        AccountStatus.DEACTIVATED
    )
    val isPending = account.accountStatus == AccountStatus.PENDING
    val nextStatus = if (isRestricted || isPending) AccountStatus.ACTIVE else AccountStatus.DEACTIVATED
    val actionLabel = when {
        isPending -> "Approve account"
        isRestricted -> "Reactivate account"
        else -> "Deactivate account"
    }

    suspend fun updateStatus() {
        isUpdating = true
        actionMessage = null
        try {
            repository.updateAdminManagedAccountStatus(
                adminUser = adminUser,
                targetUid = account.uid,
                newStatus = nextStatus
            )
            val updatedAccount = account.copy(
                accountStatus = nextStatus,
                updatedAtMillis = System.currentTimeMillis()
            )
            onAccountUpdated(updatedAccount)
            actionMessage = when (nextStatus) {
                AccountStatus.ACTIVE -> if (isPending) "Account approved." else "Account reactivated."
                else -> "Account deactivated."
            } to FeedbackType.SUCCESS
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            actionMessage = (
                error.message ?: "Could not update this account."
                ) to FeedbackType.ERROR
        } finally {
            isUpdating = false
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MuyaNetTopBar(
                title = account.displayName,
                subtitle = "Account details",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Account information",
                    subtitle = "Review this user's account details and access status."
                )
            }
            item {
                MuyaNetCard {
                    AccountDetailRow("Name", account.displayName)
                    AccountDetailRow(
                        "Email",
                        account.email?.takeIf(String::isNotBlank) ?: "Not available"
                    )
                    AccountDetailRow("Role", account.role.displayName())
                    AccountDetailRow("Status", account.accountStatus.displayName())
                    AccountDetailRow(
                        "Phone",
                        account.phoneNumber?.takeIf(String::isNotBlank) ?: "Not provided"
                    )
                    AccountDetailRow(
                        "City",
                        account.city?.takeIf(String::isNotBlank) ?: "Not provided"
                    )
                    AccountDetailRow(
                        "Address",
                        account.address?.takeIf(String::isNotBlank) ?: "Not provided"
                    )
                    AccountDetailRow("Account ID", account.uid)
                    AccountDetailRow(
                        "Registered",
                        account.createdAtMillis?.let(::formatDate) ?: "Not available"
                    )
                    AccountDetailRow(
                        "Last updated",
                        account.updatedAtMillis?.let(::formatDate) ?: "Not available"
                    )
                }
            }
            actionMessage?.let { (message, type) ->
                item { FeedbackMessage(message = message, type = type) }
            }
            item {
                CustomOutlinedButton(
                    text = if (isUpdating) "Updating…" else actionLabel,
                    onClick = { showStatusConfirmation = true },
                    enabled = !isUpdating,
                    isDestructive = !isRestricted && !isPending,
                    fullWidth = true
                )
            }
        }
    }

    if (showStatusConfirmation) {
        AlertDialog(
            onDismissRequest = {
                if (!isUpdating) showStatusConfirmation = false
            },
            title = { Text(actionLabel) },
            text = {
                Text(
                    when {
                        isPending -> "Approve ${account.displayName}'s account? They will be able to use MuyaNet as an active technician."
                        isRestricted -> "Restore ${account.displayName}'s account access?"
                        else -> "Deactivate ${account.displayName}'s account? They will no longer be able to use MuyaNet until reactivated."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isUpdating,
                    onClick = {
                        showStatusConfirmation = false
                        scope.launch { updateStatus() }
                    }
                ) {
                    Text(if (isUpdating) "Updating…" else actionLabel)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUpdating,
                    onClick = { showStatusConfirmation = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AccountDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun UserRole.displayName(): String = when (this) {
    UserRole.CUSTOMER -> "Customer"
    UserRole.TECHNICIAN -> "Technician"
    UserRole.ADMIN -> "Administrator"
}

private fun AccountStatus.displayName(): String = when (this) {
    AccountStatus.PENDING -> "Pending"
    AccountStatus.ACTIVE -> "Active"
    AccountStatus.SUSPENDED -> "Suspended"
    AccountStatus.DEACTIVATED -> "Deactivated"
}

private fun formatDate(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(timestamp))
