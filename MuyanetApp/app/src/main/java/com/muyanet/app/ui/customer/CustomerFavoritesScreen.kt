package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.TechnicianCard
import com.muyanet.app.ui.components.TechnicianDetailBottomSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()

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
                user,
                favoriteTechnicianUids.toList()
            )
            val savedCategories = repository.loadServiceCategories(user)
            val savedFeedback = repository.loadApprovedTechnicianFeedback(
                user,
                savedProfiles.map(TechnicianProfile::uid)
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

    LaunchedEffect(
        user.uid,
        favoriteTechnicianUids,
        isFavoritesLoading,
        favoriteLoadError
    ) {
        loadFavoriteProfiles()
    }

    val categoriesById = remember(categories) { categories.associateBy(ServiceCategory::id) }
    val unavailableUids = favoriteTechnicianUids - profiles.map(TechnicianProfile::uid).toSet()

    Column(modifier = modifier.fillMaxSize()) {
        MuyaNetTopBar(
            title = "Favorites",
            subtitle = "Technicians you've saved"
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "favorites_header") {
                SectionHeader(
                    title = "Saved technicians",
                    subtitle = if (favoriteTechnicianUids.size == 1) {
                        "1 technician saved"
                    } else {
                        "${favoriteTechnicianUids.size} technicians saved"
                    },
                    actionText = if (favoriteLoadError != null) "Retry" else null,
                    onActionClick = if (favoriteLoadError != null) onReloadFavorites else null
                )
            }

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
                isFavoritesLoading || isProfilesLoading -> item(key = "loading_favorites") {
                    LoadingIndicator(message = "Loading your saved technicians…")
                }
                favoriteLoadError != null -> Unit
                favoriteTechnicianUids.isEmpty() -> item(key = "empty_favorites") {
                    EmptyStateView(
                        icon = Icons.Rounded.Favorite,
                        title = "No favorites yet",
                        message = "Save technicians you're interested in and find them here later."
                    )
                }
                profilesError == null && profiles.isEmpty() -> item(key = "unavailable_favorites") {
                    EmptyStateView(
                        icon = Icons.Rounded.Favorite,
                        title = "Saved profiles unavailable",
                        message = "These technicians are no longer listed. You can remove the saved entries below."
                    )
                }
            }

            items(profiles, key = TechnicianProfile::uid) { profile ->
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

            if (unavailableUids.isNotEmpty() &&
                favoriteLoadError == null &&
                profilesError == null &&
                !isFavoritesLoading &&
                !isProfilesLoading
            ) {
                item(key = "unavailable_saved_profiles") {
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
