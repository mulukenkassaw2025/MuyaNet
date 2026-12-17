package com.muyanet.app.ui.customer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianPortfolioImage
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.PortfolioImagePreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechnicianDirectoryScreen(
    user: User,
    repository: TechnicianRepository,
    initialCategoryId: String? = null,
    onBack: (() -> Unit)? = null
) {
    var profiles by remember(user.uid) { mutableStateOf(emptyList<TechnicianProfile>()) }
    var categories by remember(user.uid) { mutableStateOf(emptyList<ServiceCategory>()) }
    var selectedCategoryId by rememberSaveable(user.uid, initialCategoryId) {
        mutableStateOf(initialCategoryId?.takeIf(String::isNotBlank))
    }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var searchQuery by remember(user.uid) { mutableStateOf("") }
    var availabilityFilter by remember(user.uid) { mutableStateOf<AvailabilityStatus?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun reloadDirectory(categoryId: String? = selectedCategoryId) {
        isLoading = true
        loadError = null
        try {
            categories = repository.loadServiceCategories(user)
            profiles = repository.loadPublicTechnicianProfiles(user, categoryId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load technicians."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid, selectedCategoryId) {
        reloadDirectory(selectedCategoryId)
    }

    val categoriesById = categories.associateBy { it.id }
    val selectedCategoryName = selectedCategoryId?.let { categoriesById[it]?.name ?: it }
    val query = searchQuery.trim()
    val visibleProfiles = profiles.filter { profile ->
        val matchesCategory = selectedCategoryId == null ||
            selectedCategoryId in profile.serviceCategoryIds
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
        matchesCategory &&
            matchesAvailability &&
            (query.isEmpty() || searchableText.contains(query, ignoreCase = true))
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = selectedCategoryName ?: "Find a technician",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to service categories"
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { scope.launch { reloadDirectory() } },
                        enabled = !isLoading
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh technicians"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (selectedCategoryName != null) {
                    "Technicians offering $selectedCategoryName services."
                } else {
                    "Search by service, skill, technician, or location."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CustomTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search technicians"
            )

            if (categories.isNotEmpty()) {
                Text("Service category", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text("All services") }
                    )
                    categories.forEach { category ->
                        FilterChip(
                            selected = selectedCategoryId == category.id,
                            onClick = {
                                selectedCategoryId =
                                    if (selectedCategoryId == category.id) null else category.id
                            },
                            label = { Text(category.name) }
                        )
                    }
                }
            }

            Text("Availability", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                isLoading -> LoadingIndicator(
                    modifier = Modifier.padding(vertical = 24.dp),
                    message = "Loading technicians…"
                )
                loadError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackMessage(loadError!!, FeedbackType.ERROR)
                    CustomOutlinedButton(
                        text = "Try again",
                        onClick = { scope.launch { reloadDirectory() } },
                        fullWidth = true
                    )
                }
                profiles.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (selectedCategoryName != null) {
                            "No technicians are currently listed for $selectedCategoryName."
                        } else {
                            "No complete technician profiles are available yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selectedCategoryId != null) {
                        CustomOutlinedButton(
                            text = "Browse all services",
                            onClick = { selectedCategoryId = null },
                            fullWidth = true
                        )
                    }
                }
                visibleProfiles.isEmpty() -> Text(
                    "No technicians match your search. Try another service, location, or availability.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> visibleProfiles.forEach { profile ->
                    TechnicianProfileCard(
                        user = user,
                        profile = profile,
                        categoriesById = categoriesById,
                        repository = repository
                    )
                }
            }
        }
    }
}

@Composable
private fun TechnicianProfileCard(
    user: User,
    profile: TechnicianProfile,
    categoriesById: Map<String, ServiceCategory>,
    repository: TechnicianRepository
) {
    var portfolioImages by remember(profile.uid) {
        mutableStateOf(emptyList<TechnicianPortfolioImage>())
    }
    var isPortfolioVisible by remember(profile.uid) { mutableStateOf(false) }
    var isPortfolioLoading by remember(profile.uid) { mutableStateOf(false) }
    var portfolioError by remember(profile.uid) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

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
            CustomOutlinedButton(
                text = if (isPortfolioVisible) "Hide portfolio" else "View portfolio",
                onClick = {
                    if (isPortfolioVisible) {
                        isPortfolioVisible = false
                    } else {
                        isPortfolioVisible = true
                        isPortfolioLoading = true
                        portfolioError = null
                        scope.launch {
                            try {
                                portfolioImages =
                                    repository.loadPortfolioImages(user, profile.uid)
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                portfolioError =
                                    error.message ?: "Could not load this portfolio."
                            } finally {
                                isPortfolioLoading = false
                            }
                        }
                    }
                },
                enabled = !isPortfolioLoading,
                modifier = Modifier.fillMaxWidth()
            )
            if (isPortfolioVisible) {
                when {
                    isPortfolioLoading -> LoadingIndicator(message = "Loading portfolio…")
                    portfolioError != null ->
                        FeedbackMessage(portfolioError!!, FeedbackType.ERROR)
                    portfolioImages.isEmpty() -> Text(
                        "This technician has not added portfolio images yet.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    else -> Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        portfolioImages.forEach { image ->
                            PortfolioImagePreview(
                                downloadUrl = image.downloadUrl,
                                contentDescription = "Portfolio image by ${profile.displayName}",
                                modifier = Modifier.size(160.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
