package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.ErrorStateView
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.TechnicianCard
import com.muyanet.app.ui.components.TechnicianDetailBottomSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun TechnicianDirectoryScreen(
    user: User,
    repository: TechnicianRepository,
    initialCategoryId: String? = null,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var profiles by remember(user.uid) { mutableStateOf(emptyList<TechnicianProfile>()) }
    var categories by remember(user.uid) { mutableStateOf(emptyList<ServiceCategory>()) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable(user.uid) { mutableStateOf("") }
    var availabilityFilterName by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    var selectedCategoryId by rememberSaveable(user.uid, initialCategoryId) {
        mutableStateOf(initialCategoryId)
    }
    var selectedProfile by remember(user.uid) { mutableStateOf<TechnicianProfile?>(null) }
    val scope = rememberCoroutineScope()

    val availabilityFilter = availabilityFilterName?.let { name ->
        AvailabilityStatus.values().firstOrNull { it.name == name }
    }

    suspend fun reloadDirectory() {
        isLoading = true
        loadError = null
        try {
            categories = repository.loadServiceCategories(user)
            profiles = repository.loadPublicTechnicianProfiles(user)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load technicians."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        if (profiles.isEmpty() && loadError == null) {
            reloadDirectory()
        } else {
            isLoading = false
        }
    }

    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    val query = searchQuery.trim()
    val visibleProfiles = remember(profiles, categoriesById, availabilityFilter, selectedCategoryId, query) {
        profiles.filter { profile ->
            val matchesAvailability =
                availabilityFilter == null || profile.availabilityStatus == availabilityFilter
            val matchesCategory =
                selectedCategoryId == null || selectedCategoryId in profile.serviceCategoryIds
            val searchableText = buildString {
                append(profile.displayName.orEmpty())
                append(' ')
                append(profile.biography.orEmpty())
                append(' ')
                append(profile.serviceArea?.city.orEmpty())
                append(' ')
                append(profile.serviceArea?.kebele.orEmpty())
                profile.serviceCategoryIds.forEach { categoryId ->
                    append(' ')
                    append(categoriesById[categoryId]?.name ?: categoryId)
                }
                profile.skills.forEach { skill ->
                    append(' ')
                    append(skill)
                }
            }
            matchesAvailability && matchesCategory &&
                (query.isEmpty() || searchableText.contains(query, ignoreCase = true))
        }
    }

    val hasActiveFilters = query.isNotEmpty() || availabilityFilter != null || selectedCategoryId != null

    Column(modifier = modifier.fillMaxSize()) {
        MuyaNetTopBar(
            title = "Find a Technician",
            onNavigateBack = onNavigateBack,
            subtitle = listOfNotNull(
                user.displayName.takeIf(String::isNotBlank),
                user.city?.takeIf(String::isNotBlank)
            ).joinToString(" · ").ifBlank { null },
            actions = {
                IconButton(
                    onClick = { scope.launch { reloadDirectory() } },
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh technicians"
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "search") {
                CustomTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search technicians",
                    placeholder = "Service, skill, name, or city",
                    leadingIcon = Icons.Rounded.Search,
                    trailingContent = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    } else null
                )
            }

            if (categories.isNotEmpty()) {
                item(key = "category_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Services",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategoryId == null,
                                    onClick = { selectedCategoryId = null },
                                    label = { Text("All services") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                            items(categories, key = { it.id }) { category ->
                                val selected = selectedCategoryId == category.id
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedCategoryId = if (selected) null else category.id
                                    },
                                    label = { Text(category.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item(key = "availability_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Availability",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = availabilityFilter == null,
                                onClick = { availabilityFilterName = null },
                                label = { Text("Any") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                        items(AvailabilityStatus.values(), key = { it.name }) { status ->
                            val selected = availabilityFilter == status
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    availabilityFilterName = if (selected) null else status.name
                                },
                                label = { Text(status.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }

            when {
                isLoading -> item(key = "loading") {
                    LoadingIndicator(
                        modifier = Modifier.padding(top = 24.dp),
                        message = "Finding technicians near you…"
                    )
                }
                loadError != null -> item(key = "error") {
                    ErrorStateView(
                        message = loadError!!,
                        onRetry = { scope.launch { reloadDirectory() } }
                    )
                }
                profiles.isEmpty() -> item(key = "empty_all") {
                    EmptyStateView(
                        icon = Icons.Rounded.Engineering,
                        title = "No technicians listed yet",
                        message = "Complete technician profiles will appear here once technicians set up their profiles.",
                        actionLabel = "Refresh",
                        onAction = { scope.launch { reloadDirectory() } }
                    )
                }
                visibleProfiles.isEmpty() -> item(key = "empty_filtered") {
                    EmptyStateView(
                        icon = Icons.Rounded.SearchOff,
                        title = "No matching technicians",
                        message = "Try adjusting your search keywords, service category, or availability filter.",
                        actionLabel = if (hasActiveFilters) "Clear filters" else null,
                        onAction = if (hasActiveFilters) {
                            {
                                searchQuery = ""
                                availabilityFilterName = null
                                selectedCategoryId = null
                            }
                        } else null
                    )
                }
                else -> {
                    item(key = "results_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(
                                title = "Technicians",
                                subtitle = if (hasActiveFilters) {
                                    "Showing ${visibleProfiles.size} of ${profiles.size} technicians"
                                } else {
                                    "${visibleProfiles.size} verified-ready professionals"
                                },
                                actionText = if (hasActiveFilters) "Reset" else null,
                                onActionClick = if (hasActiveFilters) {
                                    {
                                        searchQuery = ""
                                        availabilityFilterName = null
                                        selectedCategoryId = null
                                    }
                                } else null
                            )
                        }
                    }
                    items(visibleProfiles, key = { it.uid }) { profile ->
                        TechnicianCard(
                            profile = profile,
                            categoriesById = categoriesById,
                            onClick = { selectedProfile = profile }
                        )
                    }
                }
            }
        }
    }

    selectedProfile?.let { profile ->
        TechnicianDetailBottomSheet(
            user = user,
            profile = profile,
            categoriesById = categoriesById,
            repository = repository,
            onDismiss = { selectedProfile = null }
        )
    }
}
