package com.muyanet.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.muyanet.app.data.model.MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH
import com.muyanet.app.data.model.MAX_SERVICE_CATEGORY_NAME_LENGTH
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface AdminServiceCategoryState {
    data object Loading : AdminServiceCategoryState
    data class Content(
        val categories: List<ServiceCategory>,
        val error: String? = null
    ) : AdminServiceCategoryState
    data class Error(val message: String) : AdminServiceCategoryState
}

private data class ServiceCategoryEditor(
    val category: ServiceCategory?,
    val name: String,
    val description: String
)

@Composable
fun AdminServiceCategoryManagementScreen(
    adminUser: User,
    repository: TechnicianRepository,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (adminUser.role != UserRole.ADMIN || adminUser.accountStatus != AccountStatus.ACTIVE) {
        EmptyStateView(
            icon = Icons.Outlined.Build,
            title = "Administrator access required",
            message = "Sign in with an active administrator account to manage service categories.",
            actionLabel = "Sign out",
            onAction = onSignOut,
            modifier = modifier
        )
        return
    }

    var categoriesState by remember(adminUser.uid) {
        mutableStateOf<AdminServiceCategoryState>(AdminServiceCategoryState.Loading)
    }
    var isRefreshing by remember(adminUser.uid) { mutableStateOf(false) }
    var editor by remember(adminUser.uid) { mutableStateOf<ServiceCategoryEditor?>(null) }
    var editorError by remember(adminUser.uid) { mutableStateOf<String?>(null) }
    var isSavingEditor by remember(adminUser.uid) { mutableStateOf(false) }
    var updatingCategoryId by remember(adminUser.uid) { mutableStateOf<String?>(null) }
    var feedback by remember(adminUser.uid) { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun loadCategories() {
        val previousContent = categoriesState as? AdminServiceCategoryState.Content
        isRefreshing = true
        categoriesState = previousContent?.copy(error = null)
            ?: AdminServiceCategoryState.Loading
        try {
            categoriesState = AdminServiceCategoryState.Content(
                repository.loadAdminServiceCategories(adminUser)
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val message = error.message ?: "Could not load service categories."
            categoriesState = previousContent?.copy(error = message)
                ?: AdminServiceCategoryState.Error(message)
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(adminUser.uid) {
        loadCategories()
    }

    suspend fun saveCategory(currentEditor: ServiceCategoryEditor) {
        val name = currentEditor.name.trim()
        val description = currentEditor.description.trim().takeIf(String::isNotEmpty)
        if (name.isBlank()) {
            editorError = "Enter a service category name."
            return
        }
        if (name.length > MAX_SERVICE_CATEGORY_NAME_LENGTH) {
            editorError =
                "Category names must be $MAX_SERVICE_CATEGORY_NAME_LENGTH characters or fewer."
            return
        }
        if (description != null &&
            description.length > MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH
        ) {
            editorError =
                "Descriptions must be $MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH characters or fewer."
            return
        }

        isSavingEditor = true
        editorError = null
        feedback = null
        try {
            val saved = currentEditor.category?.let { existing ->
                repository.updateAdminServiceCategory(
                    adminUser,
                    existing.copy(name = name, description = description)
                )
            } ?: repository.createAdminServiceCategory(
                adminUser = adminUser,
                name = name,
                description = description
            )
            val currentContent = categoriesState as? AdminServiceCategoryState.Content
            if (currentContent != null) {
                categoriesState = currentContent.copy(
                    categories = (
                        currentContent.categories.filterNot { it.id == saved.id } + saved
                        ).sortedBy { it.name.lowercase() }
                )
            } else {
                categoriesState = AdminServiceCategoryState.Content(
                    repository.loadAdminServiceCategories(adminUser)
                )
            }
            editor = null
            feedback = (
                if (currentEditor.category == null) {
                    "Service category created."
                } else {
                    "Service category updated."
                }
                ) to FeedbackType.SUCCESS
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            editorError = error.message ?: "Could not save this service category."
        } finally {
            isSavingEditor = false
        }
    }

    suspend fun updateCategoryStatus(category: ServiceCategory) {
        updatingCategoryId = category.id
        feedback = null
        try {
            val updated = repository.setAdminServiceCategoryActive(
                adminUser = adminUser,
                categoryId = category.id,
                isActive = !category.isActive
            )
            val content = categoriesState as? AdminServiceCategoryState.Content
            if (content != null) {
                categoriesState = content.copy(
                    categories = content.categories.map {
                        if (it.id == updated.id) updated else it
                    }
                )
            }
            feedback = (
                if (updated.isActive) {
                    "${updated.name} is active and available for new selections."
                } else {
                    "${updated.name} was deactivated. Existing technician selections are preserved."
                }
                ) to FeedbackType.SUCCESS
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            feedback = (
                error.message ?: "Could not update the category status."
                ) to FeedbackType.ERROR
        } finally {
            updatingCategoryId = null
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MuyaNetTopBar(
                title = "Service categories",
                subtitle = "Manage customer and technician services",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = { scope.launch { loadCategories() } },
                        enabled = !isRefreshing
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh service categories"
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
                    title = "Available services",
                    subtitle = "Active categories appear in customer browsing and new technician selections."
                )
            }
            item {
                CustomButton(
                    text = "Create service category",
                    onClick = {
                        editorError = null
                        editor = ServiceCategoryEditor(
                            category = null,
                            name = "",
                            description = ""
                        )
                    },
                    enabled = updatingCategoryId == null && !isSavingEditor,
                    leadingIcon = Icons.Rounded.Add,
                    fullWidth = true
                )
            }
            feedback?.let { (message, type) ->
                item { FeedbackMessage(message = message, type = type) }
            }
            when (val state = categoriesState) {
                AdminServiceCategoryState.Loading -> item {
                    LoadingIndicator(message = "Loading service categories…")
                }
                is AdminServiceCategoryState.Error -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeedbackMessage(message = state.message, type = FeedbackType.ERROR)
                        CustomOutlinedButton(
                            text = "Try again",
                            onClick = { scope.launch { loadCategories() } },
                            fullWidth = true
                        )
                    }
                }
                is AdminServiceCategoryState.Content -> {
                    state.error?.let { message ->
                        item { FeedbackMessage(message = message, type = FeedbackType.ERROR) }
                    }
                    if (state.categories.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Outlined.Build,
                                title = "No service categories",
                                message = "Create a category to make it available in customer browsing and technician profiles."
                            )
                        }
                    } else {
                        item {
                            Text(
                                text = "${state.categories.size} categor${if (state.categories.size == 1) "y" else "ies"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(state.categories, key = ServiceCategory::id) { category ->
                            ServiceCategoryCard(
                                category = category,
                                isUpdating = updatingCategoryId == category.id,
                                actionsEnabled = updatingCategoryId == null && !isSavingEditor,
                                onEdit = {
                                    editorError = null
                                    editor = ServiceCategoryEditor(
                                        category = category,
                                        name = category.name,
                                        description = category.description.orEmpty()
                                    )
                                },
                                onToggleActive = {
                                    scope.launch { updateCategoryStatus(category) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    editor?.let { currentEditor ->
        AlertDialog(
            onDismissRequest = {
                if (!isSavingEditor) {
                    editor = null
                    editorError = null
                }
            },
            title = {
                Text(
                    if (currentEditor.category == null) {
                        "Create service category"
                    } else {
                        "Edit service category"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentEditor.name,
                        onValueChange = {
                            editor = currentEditor.copy(name = it)
                            editorError = null
                        },
                        label = { Text("Category name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = editorError != null,
                        shape = RoundedCornerShape(16.dp),
                        supportingText = {
                            Text("${currentEditor.name.length}/$MAX_SERVICE_CATEGORY_NAME_LENGTH")
                        }
                    )
                    OutlinedTextField(
                        value = currentEditor.description,
                        onValueChange = {
                            editor = currentEditor.copy(description = it)
                            editorError = null
                        },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        supportingText = {
                            Text(
                                "${currentEditor.description.length}/$MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH"
                            )
                        }
                    )
                    editorError?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingEditor,
                    onClick = { scope.launch { saveCategory(currentEditor) } }
                ) {
                    Text(if (isSavingEditor) "Saving…" else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingEditor,
                    onClick = {
                        editor = null
                        editorError = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ServiceCategoryCard(
    category: ServiceCategory,
    isUpdating: Boolean,
    actionsEnabled: Boolean,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    MuyaNetCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = category.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            StatusBadge(
                text = if (category.isActive) "Active" else "Inactive",
                tone = category.badgeTone()
            )
        }
        Text(
            text = category.description ?: "No description provided.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CustomOutlinedButton(
                text = "Edit",
                onClick = onEdit,
                enabled = actionsEnabled,
                leadingIcon = Icons.Rounded.Edit,
                modifier = Modifier.weight(1f)
            )
            if (category.isActive) {
                CustomOutlinedButton(
                    text = if (isUpdating) "Updating…" else "Deactivate",
                    onClick = onToggleActive,
                    enabled = actionsEnabled,
                    isDestructive = true,
                    modifier = Modifier.weight(1f)
                )
            } else {
                CustomButton(
                    text = if (isUpdating) "Updating…" else "Activate",
                    onClick = onToggleActive,
                    enabled = actionsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun ServiceCategory.badgeTone() =
    if (isActive) {
        com.muyanet.app.ui.components.BadgeTone.SUCCESS
    } else {
        com.muyanet.app.ui.components.BadgeTone.NEUTRAL
    }
