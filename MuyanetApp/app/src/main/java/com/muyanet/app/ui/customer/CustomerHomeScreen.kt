
package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.ServiceCategoryIcon
import com.muyanet.app.ui.theme.MuyaNetTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

sealed interface CustomerHomeCategoryState {
    data object Loading : CustomerHomeCategoryState
    data object Empty : CustomerHomeCategoryState
    data class Error(val message: String) : CustomerHomeCategoryState

    data class Content(
        val categories: List<ServiceCategory>,
        val refreshError: String? = null
    ) : CustomerHomeCategoryState
}

@Composable
fun CustomerHomeScreen(
    user: User,
    repository: TechnicianRepository,
    onCategorySelected: (ServiceCategory) -> Unit,
    onBrowseAllTechnicians: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var categoryState by remember(user.uid) {
        mutableStateOf<CustomerHomeCategoryState>(
            CustomerHomeCategoryState.Loading
        )
    }

    var isRefreshing by remember(user.uid) {
        mutableStateOf(false)
    }

    var searchQuery by rememberSaveable(user.uid) {
        mutableStateOf("")
    }

    val scope = rememberCoroutineScope()

    suspend fun loadCategories(isManualRefresh: Boolean) {
        val currentContent =
            categoryState as? CustomerHomeCategoryState.Content

        if (isManualRefresh) {
            isRefreshing = true

            if (currentContent != null) {
                categoryState = currentContent.copy(refreshError = null)
            } else {
                categoryState = CustomerHomeCategoryState.Loading
            }
        } else if (currentContent == null) {
            categoryState = CustomerHomeCategoryState.Loading
        }

        try {
            val categories = repository.loadServiceCategories(user)

            categoryState = if (categories.isEmpty()) {
                CustomerHomeCategoryState.Empty
            } else {
                CustomerHomeCategoryState.Content(categories = categories)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val message =
                error.message ?: "Could not load service categories."

            categoryState = if (currentContent != null) {
                currentContent.copy(refreshError = message)
            } else {
                CustomerHomeCategoryState.Error(message)
            }
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(user.uid) {
        loadCategories(isManualRefresh = false)
    }

    CustomerHomeContent(
        displayName = user.displayName,
        categoryState = categoryState,
        isRefreshing = isRefreshing,
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        onRefresh = {
            scope.launch {
                loadCategories(isManualRefresh = true)
            }
        },
        onCategorySelected = onCategorySelected,
        onBrowseAllTechnicians = onBrowseAllTechnicians,
        onSignOut = onSignOut,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHomeContent(
    displayName: String,
    categoryState: CustomerHomeCategoryState,
    isRefreshing: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onCategorySelected: (ServiceCategory) -> Unit,
    onBrowseAllTechnicians: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val trimmedQuery = searchQuery.trim()

    val categories =
        (categoryState as? CustomerHomeCategoryState.Content)
            ?.categories.orEmpty()

    val filteredCategories = remember(categories, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            categories
        } else {
            categories.filter { category ->
                category.name.contains(
                    trimmedQuery,
                    ignoreCase = true
                ) || category.description.orEmpty().contains(
                    trimmedQuery,
                    ignoreCase = true
                )
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "MuyaNet",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing &&
                                categoryState !is CustomerHomeCategoryState.Loading
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh service categories"
                        )
                    }

                    TextButton(onClick = onSignOut) {
                        Text("Sign out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = 20.dp,
                    vertical = 16.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CustomerWelcomeBanner(
                        displayName = displayName,
                        onBrowseAllTechnicians = onBrowseAllTechnicians
                    )
                }

                if (
                    isRefreshing &&
                    categoryState is CustomerHomeCategoryState.Content
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Service categories",
                                style = MaterialTheme.typography.titleLarge
                            )

                            if (categories.isNotEmpty()) {
                                Text(
                                    text = "${filteredCategories.size} available",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (categoryState is CustomerHomeCategoryState.Content) {
                            CustomTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                label = "Search services",
                                placeholder = "Plumbing, Electrical, Cleaning…"
                            )
                        }
                    }
                }

                when (categoryState) {
                    CustomerHomeCategoryState.Loading -> {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LoadingIndicator(
                                modifier = Modifier.padding(vertical = 32.dp),
                                message = "Loading service categories…"
                            )
                        }
                    }

                    CustomerHomeCategoryState.Empty -> {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            CategoryEmptyStateCard(
                                title = "No service categories available",
                                message = "Active service categories will appear here once published. Pull down or tap below to refresh.",
                                actionLabel = "Refresh categories",
                                onAction = onRefresh
                            )
                        }
                    }

                    is CustomerHomeCategoryState.Error -> {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FeedbackMessage(
                                    message = categoryState.message,
                                    type = FeedbackType.ERROR
                                )

                                CustomButton(
                                    text = "Try again",
                                    onClick = onRefresh,
                                    fullWidth = true
                                )
                            }
                        }
                    }

                    is CustomerHomeCategoryState.Content -> {
                        categoryState.refreshError?.let { refreshError ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                FeedbackMessage(
                                    message = refreshError,
                                    type = FeedbackType.ERROR
                                )
                            }
                        }

                        if (filteredCategories.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                CategoryEmptyStateCard(
                                    title = "No matching services",
                                    message = "No service categories match \"$trimmedQuery\". Try another keyword or clear your search.",
                                    actionLabel = "Clear search",
                                    onAction = {
                                        onSearchQueryChange("")
                                    }
                                )
                            }
                        } else {
                            items(
                                items = filteredCategories,
                                key = { it.id }
                            ) { category ->
                                ServiceCategoryCard(
                                    category = category,
                                    onClick = {
                                        onCategorySelected(category)
                                    }
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun CustomerWelcomeBanner(
    displayName: String,
    onBrowseAllTechnicians: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Welcome, $displayName",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Discover trusted local technicians by service category and connect directly with professionals near you.",
                style = MaterialTheme.typography.bodyMedium
            )

            CustomOutlinedButton(
                text = "Browse all technicians",
                onClick = onBrowseAllTechnicians,
                fullWidth = true
            )
        }
    }
}

@Composable
private fun ServiceCategoryCard(
    category: ServiceCategory,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                alpha = 0.45f
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ServiceCategoryIcon(category = category)

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "View ${category.name} technicians",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val description = category.description?.trim().orEmpty()

            Text(
                text = description.ifEmpty {
                    "Find technicians offering ${category.name.lowercase()}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryEmptyStateCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                alpha = 0.35f
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Build,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CustomOutlinedButton(
                text = actionLabel,
                onClick = onAction,
                fullWidth = true
            )
        }
    }
}

// Preview data

private val PreviewCategories = listOf(
    ServiceCategory(
        id = "plumbing",
        name = "Plumbing",
        description = "Pipe repairs, leak fixing, and bathroom installations",
        iconName = "plumbing"
    ),
    ServiceCategory(
        id = "electrical",
        name = "Electrical",
        description = "Wiring, circuit breakers, and lighting setup",
        iconName = "electrical"
    ),
    ServiceCategory(
        id = "cleaning",
        name = "Home Cleaning",
        description = "Deep cleaning and routine home care",
        iconName = "cleaning"
    ),
    ServiceCategory(
        id = "carpentry",
        name = "Carpentry",
        description = "Furniture repair, doors, and custom woodwork",
        iconName = "carpentry"
    ),
    ServiceCategory(
        id = "hvac",
        name = "AC & Cooling",
        description = "Air conditioning servicing and refrigeration",
        iconName = "hvac"
    ),
    ServiceCategory(
        id = "appliance",
        name = "Appliance Repair",
        description = "Washers, refrigerators, and kitchen appliances",
        iconName = "appliance"
    )
)

// Light theme previews only

@Preview(name = "Customer Home")
@Composable
private fun CustomerHomeContentPreview() {
    MuyaNetTheme {
        CustomerHomeContent(
            displayName = "Abebe",
            categoryState = CustomerHomeCategoryState.Content(PreviewCategories),
            isRefreshing = false,
            searchQuery = "",
            onSearchQueryChange = {},
            onRefresh = {},
            onCategorySelected = {},
            onBrowseAllTechnicians = {},
            onSignOut = {}
        )
    }
}

@Preview(name = "Customer Home Loading")
@Composable
private fun CustomerHomeLoadingPreview() {
    MuyaNetTheme {
        CustomerHomeContent(
            displayName = "Abebe",
            categoryState = CustomerHomeCategoryState.Loading,
            isRefreshing = false,
            searchQuery = "",
            onSearchQueryChange = {},
            onRefresh = {},
            onCategorySelected = {},
            onBrowseAllTechnicians = {},
            onSignOut = {}
        )
    }
}

@Preview(name = "Customer Home Empty")
@Composable
private fun CustomerHomeEmptyPreview() {
    MuyaNetTheme {
        CustomerHomeContent(
            displayName = "Abebe",
            categoryState = CustomerHomeCategoryState.Empty,
            isRefreshing = false,
            searchQuery = "",
            onSearchQueryChange = {},
            onRefresh = {},
            onCategorySelected = {},
            onBrowseAllTechnicians = {},
            onSignOut = {}
        )
    }
}

@Preview(name = "Customer Home Error")
@Composable
private fun CustomerHomeErrorPreview() {
    MuyaNetTheme {
        CustomerHomeContent(
            displayName = "Abebe",
            categoryState = CustomerHomeCategoryState.Error(
                "Network error. Check your connection and try again."
            ),
            isRefreshing = false,
            searchQuery = "",
            onSearchQueryChange = {},
            onRefresh = {},
            onCategorySelected = {},
            onBrowseAllTechnicians = {},
            onSignOut = {}
        )
    }
}
