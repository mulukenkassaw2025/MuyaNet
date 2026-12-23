package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.google.firebase.firestore.DocumentSnapshot
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianFeedback
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.ErrorStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.TechnicianCard
import com.muyanet.app.ui.components.TechnicianDetailBottomSheet
import com.muyanet.app.ui.theme.BrandPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechnicianDirectoryScreen(
    user: User,
    repository: TechnicianRepository,
    initialCategoryId: String? = null,
    onNavigateBack: (() -> Unit)? = null,
    favoriteTechnicianUids: Set<String> = emptySet(),
    isFavoritesLoading: Boolean = false,
    favoriteUpdatingUids: Set<String> = emptySet(),
    favoriteError: String? = null,
    onToggleFavorite: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var profiles by remember(user.uid) { mutableStateOf(emptyList<TechnicianProfile>()) }
    var categories by remember(user.uid) { mutableStateOf(emptyList<ServiceCategory>()) }
    var feedbackByTechnician by remember(user.uid) {
        mutableStateOf<Map<String, TechnicianFeedback>>(emptyMap())
    }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var isLoadingMore by remember(user.uid) { mutableStateOf(false) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var loadMoreError by remember(user.uid) { mutableStateOf<String?>(null) }
    var lastDocument by remember(user.uid) { mutableStateOf<DocumentSnapshot?>(null) }
    var hasMore by remember(user.uid) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(user.uid) { mutableStateOf("") }
    var cityFilter by rememberSaveable(user.uid) { mutableStateOf("") }
    var addressFilter by rememberSaveable(user.uid) { mutableStateOf("") }
    var availabilityFilterName by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    var selectedCategoryId by rememberSaveable(user.uid, initialCategoryId) {
        mutableStateOf(initialCategoryId)
    }
    var selectedProfile by remember(user.uid) { mutableStateOf<TechnicianProfile?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val availabilityFilter = availabilityFilterName?.let { name ->
        AvailabilityStatus.values().firstOrNull { it.name == name }
    }

    suspend fun reloadDirectory() {
        isLoading = true
        loadError = null
        loadMoreError = null
        profiles = emptyList()
        categories = emptyList()
        feedbackByTechnician = emptyMap()
        lastDocument = null
        hasMore = false
        try {
            categories = repository.loadServiceCategories(user)
            val page = repository.loadPublicTechnicianProfilePage(user)
            val feedback = repository.loadApprovedTechnicianFeedback(
                user, page.profiles.map(TechnicianProfile::uid)
            )
            profiles = page.profiles
            feedbackByTechnician = feedback
            lastDocument = page.lastDocument
            hasMore = page.hasMore
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load technicians."
        } finally {
            isLoading = false
        }
    }

    suspend fun loadMoreDirectory() {
        if (!hasMore || isLoading || isLoadingMore) return
        isLoadingMore = true
        loadMoreError = null
        try {
            val page = repository.loadPublicTechnicianProfilePage(user, lastDocument = lastDocument)
            val feedback = repository.loadApprovedTechnicianFeedback(
                user, page.profiles.map(TechnicianProfile::uid)
            )
            profiles = (profiles + page.profiles).distinctBy(TechnicianProfile::uid)
            feedbackByTechnician = feedbackByTechnician + feedback
            lastDocument = page.lastDocument
            hasMore = page.hasMore
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadMoreError = error.message ?: "Could not load more technicians."
        } finally {
            isLoadingMore = false
        }
    }

    LaunchedEffect(user.uid) {
        if (profiles.isEmpty() && loadError == null) reloadDirectory()
        else isLoading = false
    }

    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    val visibleProfiles = remember(
        profiles, categoriesById, availabilityFilter,
        selectedCategoryId, searchQuery, cityFilter, addressFilter
    ) {
        filterTechnicianProfiles(
            profiles, categoriesById, availabilityFilter,
            selectedCategoryId, searchQuery, cityFilter, addressFilter
        )
    }

    val hasActiveFilters = searchQuery.isNotEmpty() || cityFilter.isNotBlank() ||
        addressFilter.isNotBlank() || availabilityFilter != null || selectedCategoryId != null

    val clearFilters: () -> Unit = {
        searchQuery = ""
        cityFilter = ""
        addressFilter = ""
        availabilityFilterName = null
        selectedCategoryId = null
    }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding().padding(top = 12.dp)) {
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
                    text = "Technicians",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.explore_trusted_technicians),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = { scope.launch { reloadDirectory() } },
                enabled = !isLoading && !isLoadingMore
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh technicians"
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search bar & Filter row
            item(key = "search_filter") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                stringResource(R.string.find_technician),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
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

                    Surface(
                        onClick = { showFilterSheet = true },
                        shape = RoundedCornerShape(50.dp),
                        color = if (hasActiveFilters) BrandPrimary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.height(56.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.filter),
                                    tint = if (hasActiveFilters) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.filter),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasActiveFilters) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Location filters
            item(key = "location") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.location),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = cityFilter,
                            onValueChange = { cityFilter = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    "city",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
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
                        OutlinedTextField(
                            value = addressFilter,
                            onValueChange = { addressFilter = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    "Address",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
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
            }

            favoriteError?.let { message ->
                item(key = "favorite_error") {
                    FeedbackMessage(message = message, type = FeedbackType.ERROR)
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
                        title = "No approved technicians available",
                        message = "Technicians appear here after their account is active and verification is approved.",
                        actionLabel = if (hasActiveFilters) "Clear filters" else "Refresh",
                        onAction = if (hasActiveFilters) clearFilters
                        else ({ scope.launch { reloadDirectory() }; Unit })
                    )
                }
                visibleProfiles.isEmpty() -> item(key = "empty_filtered") {
                    EmptyStateView(
                        icon = Icons.Rounded.SearchOff,
                        title = "No matching technicians",
                        message = "Try adjusting your search or filters.",
                        actionLabel = if (hasActiveFilters) "Clear filters" else null,
                        onAction = if (hasActiveFilters) clearFilters else null
                    )
                }
                else -> {
                    items(visibleProfiles, key = { it.uid }) { profile ->
                        TechnicianCard(
                            profile = profile,
                            categoriesById = categoriesById,
                            feedback = feedbackByTechnician[profile.uid],
                            isFavorite = profile.uid in favoriteTechnicianUids,
                            isFavoriteUpdating = isFavoritesLoading || profile.uid in favoriteUpdatingUids,
                            onToggleFavorite = { onToggleFavorite(profile.uid) },
                            onClick = { selectedProfile = profile }
                        )
                    }
                }
            }

            if (loadMoreError != null) {
                item(key = "load_more_error") {
                    FeedbackMessage(message = loadMoreError!!, type = FeedbackType.ERROR)
                }
            }
            if (hasMore) {
                item(key = "load_more") {
                    CustomButton(
                        text = if (loadMoreError == null) "Load more technicians" else "Retry loading technicians",
                        onClick = { scope.launch { loadMoreDirectory() } },
                        loading = isLoadingMore,
                        fullWidth = true
                    )
                }
            }
        }
    }

    // Filter bottom sheet
    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState
        ) {
            TechnicianDirectoryFilterSheet(
                categories = categories,
                selectedCategoryId = selectedCategoryId,
                availabilityFilter = availabilityFilter,
                onCategorySelected = { selectedCategoryId = if (it == selectedCategoryId) null else it },
                onAvailabilitySelected = { status ->
                    availabilityFilterName = if (status?.name == availabilityFilterName) null else status?.name
                },
                onClearAll = clearFilters,
                onDone = { showFilterSheet = false }
            )
        }
    }

    selectedProfile?.let { profile ->
        TechnicianDetailBottomSheet(
            user = user,
            profile = profile,
            categoriesById = categoriesById,
            repository = repository,
            feedback = feedbackByTechnician[profile.uid],
            onFeedbackChanged = { updated ->
                feedbackByTechnician = feedbackByTechnician + (profile.uid to updated)
            },
            isFavorite = profile.uid in favoriteTechnicianUids,
            isFavoriteUpdating = isFavoritesLoading || profile.uid in favoriteUpdatingUids,
            onToggleFavorite = { onToggleFavorite(profile.uid) },
            onDismiss = { selectedProfile = null }
        )
    }
}
