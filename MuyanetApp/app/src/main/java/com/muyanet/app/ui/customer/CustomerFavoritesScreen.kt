package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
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
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianFeedback
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.EmptyStateView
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
fun CustomerFavoritesScreen(
    user: User,
    repository: TechnicianRepository,
    favoriteTechnicianUids: Set<String>,
    isFavoritesLoading: Boolean,
    favoriteLoadError: String?,
    favoriteUpdatingUids: Set<String>,
    favoriteActionError: String?,
    onReloadFavorites: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var profiles by remember(user.uid) { mutableStateOf(emptyList<TechnicianProfile>()) }
    var categories by remember(user.uid) { mutableStateOf(emptyList<ServiceCategory>()) }
    var feedbackByTechnician by remember(user.uid) {
        mutableStateOf<Map<String, TechnicianFeedback>>(emptyMap())
    }
    var isProfilesLoading by remember(user.uid) { mutableStateOf(false) }
    var profilesError by remember(user.uid) { mutableStateOf<String?>(null) }
    var selectedProfile by remember(user.uid) { mutableStateOf<TechnicianProfile?>(null) }
    var searchQuery by rememberSaveable(user.uid) { mutableStateOf("") }
    var availabilityFilterName by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    var cityFilter by rememberSaveable(user.uid) { mutableStateOf("") }
    var addressFilter by rememberSaveable(user.uid) { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val availabilityFilter = availabilityFilterName?.let { name ->
        AvailabilityStatus.values().firstOrNull { it.name == name }
    }

    suspend fun loadFavoriteProfiles() {
        if (isFavoritesLoading || favoriteLoadError != null) return
        if (favoriteTechnicianUids.isEmpty()) {
            profiles = emptyList()
            categories = emptyList()
            feedbackByTechnician = emptyMap()
            profilesError = null
            isProfilesLoading = false
            return
        }
        isProfilesLoading = true
        profilesError = null
        try {
            val savedProfiles = repository.loadFavoriteTechnicianProfiles(
                user, favoriteTechnicianUids.toList()
            )
            val savedCategories = repository.loadServiceCategories(user)
            val savedFeedback = repository.loadApprovedTechnicianFeedback(
                user, savedProfiles.map(TechnicianProfile::uid)
            )
            profiles = savedProfiles
            categories = savedCategories
            feedbackByTechnician = savedFeedback
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            profilesError = error.message ?: "Could not load your saved technicians."
        } finally {
            isProfilesLoading = false
        }
    }

    LaunchedEffect(user.uid, favoriteTechnicianUids, isFavoritesLoading, favoriteLoadError) {
        loadFavoriteProfiles()
    }

    val categoriesById = remember(categories) { categories.associateBy(ServiceCategory::id) }
    val hasActiveFilters = searchQuery.isNotEmpty() || cityFilter.isNotBlank() ||
        addressFilter.isNotBlank() || availabilityFilter != null
    val clearFilters: () -> Unit = {
        searchQuery = ""
        cityFilter = ""
        addressFilter = ""
        availabilityFilterName = null
    }

    val visibleProfiles = remember(profiles, categoriesById, searchQuery, cityFilter, addressFilter, availabilityFilter) {
        filterTechnicianProfiles(
            profiles, categoriesById, availabilityFilter, null, searchQuery, cityFilter, addressFilter
        )
    }

    val unavailableUids = favoriteTechnicianUids - profiles.map(TechnicianProfile::uid).toSet()

    Column(modifier = modifier.fillMaxSize().statusBarsPadding().padding(top = 12.dp)) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.favorites),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary
                )
                Text(
                    text = stringResource(R.string.explore_favorite_technicians),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Normal
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = { showFilterSheet = true },
                    shape = RoundedCornerShape(50.dp),
                    color = if (hasActiveFilters) BrandPrimary
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Filter",
                            tint = if (hasActiveFilters) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Filter",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasActiveFilters) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onReloadFavorites) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh favorites"
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search bar
            item(key = "search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            "find technician",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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

            // Location filters
            item(key = "location") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Location",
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
                                Text("city", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Text("Address", color = MaterialTheme.colorScheme.onSurfaceVariant)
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

            // Errors
            favoriteActionError?.let { message ->
                item(key = "favorite_action_error") {
                    FeedbackMessage(message = message, type = FeedbackType.ERROR)
                }
            }
            favoriteLoadError?.let { message ->
                item(key = "favorite_load_error") {
                    FeedbackMessage(message = message, type = FeedbackType.ERROR)
                }
            }
            profilesError?.let { message ->
                item(key = "profiles_error") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FeedbackMessage(message = message, type = FeedbackType.ERROR)
                        CustomOutlinedButton(
                            text = "Retry",
                            onClick = { scope.launch { loadFavoriteProfiles() } }
                        )
                    }
                }
            }

            when {
                isFavoritesLoading || isProfilesLoading -> item(key = "loading") {
                    LoadingIndicator(message = "Loading your saved technicians…")
                }
                favoriteLoadError != null -> Unit
                favoriteTechnicianUids.isEmpty() -> item(key = "empty") {
                    EmptyStateView(
                        icon = Icons.Rounded.Favorite,
                        title = "No favorites yet",
                        message = "Save technicians you're interested in and find them here later."
                    )
                }
                profilesError == null && profiles.isEmpty() -> item(key = "unavailable") {
                    EmptyStateView(
                        icon = Icons.Rounded.Favorite,
                        title = "Saved profiles unavailable",
                        message = "These technicians are no longer listed."
                    )
                }
                visibleProfiles.isEmpty() && hasActiveFilters -> item(key = "filtered_empty") {
                    EmptyStateView(
                        icon = Icons.Rounded.Favorite,
                        title = "No matches",
                        message = "No favorites match your current filters.",
                        actionLabel = "Clear filters",
                        onAction = clearFilters
                    )
                }
            }

            items(visibleProfiles, key = TechnicianProfile::uid) { profile ->
                TechnicianCard(
                    profile = profile,
                    categoriesById = categoriesById,
                    feedback = feedbackByTechnician[profile.uid],
                    isFavorite = true,
                    isFavoriteUpdating = profile.uid in favoriteUpdatingUids,
                    onToggleFavorite = { onToggleFavorite(profile.uid) },
                    onClick = { selectedProfile = profile }
                )
            }

            if (unavailableUids.isNotEmpty() && favoriteLoadError == null &&
                profilesError == null && !isFavoritesLoading && !isProfilesLoading
            ) {
                item(key = "unavailable_saved") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Unavailable saved profiles",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        unavailableUids.forEach { technicianUid ->
                            CustomOutlinedButton(
                                text = "Remove unavailable technician",
                                onClick = { onToggleFavorite(technicianUid) },
                                enabled = technicianUid !in favoriteUpdatingUids,
                                fullWidth = true,
                                isDestructive = true
                            )
                        }
                    }
                }
            }
        }
    }

    // Filter sheet
    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState
        ) {
            TechnicianDirectoryFilterSheet(
                categories = categories,
                selectedCategoryId = null,
                availabilityFilter = availabilityFilter,
                onCategorySelected = {},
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
            isFavoriteUpdating = profile.uid in favoriteUpdatingUids,
            onToggleFavorite = { onToggleFavorite(profile.uid) },
            onDismiss = { selectedProfile = null }
        )
    }
}
