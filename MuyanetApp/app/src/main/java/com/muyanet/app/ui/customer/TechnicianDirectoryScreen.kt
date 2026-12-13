package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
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
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun TechnicianDirectoryScreen(
    user: User,
    repository: TechnicianRepository
) {
    var profiles by remember(user.uid) { mutableStateOf(emptyList<TechnicianProfile>()) }
    var categories by remember(user.uid) { mutableStateOf(emptyList<ServiceCategory>()) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var searchQuery by remember(user.uid) { mutableStateOf("") }
    var availabilityFilter by remember(user.uid) { mutableStateOf<AvailabilityStatus?>(null) }
    val scope = rememberCoroutineScope()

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
        reloadDirectory()
    }

    val categoriesById = categories.associateBy { it.id }
    val query = searchQuery.trim()
    val visibleProfiles = profiles.filter { profile ->
        val matchesAvailability =
            availabilityFilter == null || profile.availabilityStatus == availabilityFilter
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
        matchesAvailability && (query.isEmpty() || searchableText.contains(query, ignoreCase = true))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Find a technician", style = MaterialTheme.typography.titleLarge)
        Text(
            "Search by service, skill, technician, or location.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CustomTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Search technicians"
        )
        CustomOutlinedButton(
            text = "Refresh technicians",
            onClick = { scope.launch { reloadDirectory() } },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Availability", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = availabilityFilter == null,
                onClick = { availabilityFilter = null },
                label = { Text("Any availability") }
            )
            AvailabilityStatus.values().forEach { status ->
                FilterChip(
                    selected = availabilityFilter == status,
                    onClick = {
                        availabilityFilter = if (availabilityFilter == status) null else status
                    },
                    label = { Text(status.displayName) }
                )
            }
        }

        when {
            isLoading -> LoadingIndicator(message = "Loading technicians…")
            loadError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackMessage(loadError!!, FeedbackType.ERROR)
            }
            profiles.isEmpty() -> Text(
                "No complete technician profiles are available yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            visibleProfiles.isEmpty() -> Text(
                "No technicians match your search. Try another service, location, or availability.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> visibleProfiles.forEach { profile ->
                TechnicianProfileCard(
                    profile = profile,
                    categoriesById = categoriesById
                )
            }
        }
    }
}

@Composable
private fun TechnicianProfileCard(
    profile: TechnicianProfile,
    categoriesById: Map<String, ServiceCategory>
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                profile.displayName.orEmpty(),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                profile.serviceCategoryIds.joinToString { id ->
                    categoriesById[id]?.name ?: id
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Skills: ${profile.skills.joinToString()}")
            Text(
                "Location: ${profile.serviceArea?.city.orEmpty()}, " +
                        profile.serviceArea?.kebele.orEmpty()
            )
            Text("Availability: ${profile.availabilityStatus.displayName}")
            if (profile.workingHours.isEmpty()) {
                Text("Working hours: Not listed")
            } else {
                profile.workingHours.forEach { schedule ->
                    Text(
                        "${schedule.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}: " +
                                "${schedule.startLocalTime}-${schedule.endLocalTime}"
                    )
                }
            }
            Text("Phone: ${profile.phoneNumber.orEmpty()}")
            profile.telegramUsername?.let { Text("Telegram: @$it") }
            Text(profile.biography.orEmpty())
        }
    }
}
