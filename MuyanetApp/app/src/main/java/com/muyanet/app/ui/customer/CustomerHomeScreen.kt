package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.ServiceCategoryIcon
import com.muyanet.app.ui.components.UserAvatar
import com.muyanet.app.ui.theme.MuyaNetTheme
import com.muyanet.app.ui.theme.BrandPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Calendar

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
        mutableStateOf<CustomerHomeCategoryState>(CustomerHomeCategoryState.Loading)
    }
    var isRefreshing by remember(user.uid) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(user.uid) { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    suspend fun loadCategories(isManualRefresh: Boolean) {
        val currentContent = categoryState as? CustomerHomeCategoryState.Content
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
            val message = error.message ?: "Could not load service categories."
            categoryState = if (currentContent != null) {
                currentContent.copy(refreshError = message)
            } else {
                CustomerHomeCategoryState.Error(message)
            }
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(user.uid) { loadCategories(isManualRefresh = false) }

    CustomerHomeContent(
        displayName = user.displayName,
        photoUrl = user.photoUrl,
        categoryState = categoryState,
        isRefreshing = isRefreshing,
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        onRefresh = { scope.launch { loadCategories(isManualRefresh = true) } },
        onCategorySelected = onCategorySelected,
        onBrowseAllTechnicians = onBrowseAllTechnicians,
        onSignOut = onSignOut,
        modifier = modifier
    )
}

private fun greetingForHour(): Int {
    return when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> R.string.good_morning
        in 12..17 -> R.string.good_afternoon
        in 18..21 -> R.string.good_evening
        else -> R.string.good_night
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHomeContent(
    displayName: String,
    photoUrl: String?,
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
    val categories = (categoryState as? CustomerHomeCategoryState.Content)?.categories.orEmpty()
    val filteredCategories = remember(categories, trimmedQuery) {
        filterServiceCategories(categories, trimmedQuery)
    }
    val firstName = displayName.trim().split(" ").firstOrNull()?.takeIf(String::isNotBlank)
        ?: displayName

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        displayName = displayName,
                        photoUrl = photoUrl,
                        size = 44.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Hi, $firstName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(greetingForHour()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.muyanet.app.ui.language.LanguageSelectorButton(
                        currentLanguage = com.muyanet.app.ui.language.LocalAppLanguage.current
                    )
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing && categoryState !is CustomerHomeCategoryState.Loading
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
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
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero text
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier.padding(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.muyanet_tagline),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            lineHeight = MaterialTheme.typography.headlineMedium.fontSize * 1.2
                        )
                        Spacer(Modifier.height(6.dp))
                        CustomButton(
                            text = stringResource(R.string.find_technician),
                            onClick = onBrowseAllTechnicians,
                            fullWidth = true
                        )
                    }
                }

                // Services label + search
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.services),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    stringResource(R.string.find_services),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            shape = RoundedCornerShape(50.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedBorderColor = BrandPrimary,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            singleLine = true
                        )
                    }
                }

                // Category grid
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
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "No service categories yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                CustomOutlinedButton(
                                    text = "Refresh",
                                    onClick = onRefresh
                                )
                            }
                        }
                    }
                    is CustomerHomeCategoryState.Error -> {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FeedbackMessage(message = categoryState.message, type = FeedbackType.ERROR)
                                CustomButton(text = "Try again", onClick = onRefresh, fullWidth = true)
                            }
                        }
                    }
                    is CustomerHomeCategoryState.Content -> {
                        categoryState.refreshError?.let { err ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                FeedbackMessage(message = err, type = FeedbackType.ERROR)
                            }
                        }
                        if (filteredCategories.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = "No services match \"$trimmedQuery\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            }
                        } else {
                            items(filteredCategories, key = { it.id }) { category ->
                                ServiceCategoryTile(
                                    category = category,
                                    onClick = { onCategorySelected(category) }
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ServiceCategoryTile(
    category: ServiceCategory,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ServiceCategoryIcon(
                category = category,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// Previews
private val PreviewCategories = listOf(
    ServiceCategory(id = "plumbing", name = "Plumbing", iconName = "plumbing"),
    ServiceCategory(id = "electrical", name = "Electrical", iconName = "electrical"),
    ServiceCategory(id = "cleaning", name = "Cleaning", iconName = "cleaning"),
    ServiceCategory(id = "carpentry", name = "Carpentry", iconName = "carpentry"),
    ServiceCategory(id = "hvac", name = "HVAC", iconName = "hvac"),
    ServiceCategory(id = "appliance", name = "Appliance", iconName = "appliance")
)

@Preview(name = "Customer Home")
@Composable
private fun CustomerHomeContentPreview() {
    MuyaNetTheme {
        CustomerHomeContent(
            displayName = "Abebe Kebede",
            photoUrl = null,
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
