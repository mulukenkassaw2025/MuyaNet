package com.muyanet.app.ui.technician

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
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
import com.muyanet.app.data.model.TechnicianFeedback
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.TechnicianVerificationRequest
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.VerificationType
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private data class TechnicianDashboardData(
    val profile: TechnicianProfile?,
    val categories: List<ServiceCategory>,
    val verificationRequests: List<TechnicianVerificationRequest>,
    val feedback: TechnicianFeedback
)

@Composable
fun TechnicianDashboardScreen(
    user: User,
    repository: TechnicianRepository,
    onEditProfile: () -> Unit,
    onManageAvailability: () -> Unit,
    onManagePortfolio: () -> Unit,
    onManageVerification: () -> Unit,
    onSignOut: () -> Unit
) {
    var dashboard by remember(user.uid) {
        mutableStateOf<TechnicianDashboardData?>(null)
    }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun reloadDashboard() {
        isLoading = true
        loadError = null
        try {
            dashboard = TechnicianDashboardData(
                profile = repository.loadProfile(user),
                categories = repository.loadServiceCategories(user),
                verificationRequests = repository.loadVerificationRequests(user),
                feedback = repository.loadCustomerFeedback(user)
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load your technician dashboard."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        reloadDashboard()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Technician dashboard", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Welcome, ${user.displayName}",
            style = MaterialTheme.typography.titleLarge
        )

        CustomOutlinedButton(
            text = "Edit professional profile",
            onClick = onEditProfile,
            modifier = Modifier.fillMaxWidth()
        )
        CustomOutlinedButton(
            text = "Availability & working hours",
            onClick = onManageAvailability,
            modifier = Modifier.fillMaxWidth()
        )
        CustomOutlinedButton(
            text = "Manage portfolio",
            onClick = onManagePortfolio,
            modifier = Modifier.fillMaxWidth()
        )
        CustomOutlinedButton(
            text = "Verification documents",
            onClick = onManageVerification,
            modifier = Modifier.fillMaxWidth()
        )

        when {
            isLoading -> LoadingIndicator(message = "Loading your dashboard…")
            loadError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackMessage(loadError!!, FeedbackType.ERROR)
                CustomOutlinedButton(
                    text = "Try again",
                    onClick = { scope.launch { reloadDashboard() } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            dashboard != null -> DashboardDetails(
                user = user,
                dashboard = dashboard!!
            )
        }

        CustomOutlinedButton(
            text = "Sign out",
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DashboardDetails(
    user: User,
    dashboard: TechnicianDashboardData
) {
    val profile = dashboard.profile
    val completion = profile?.completionPercent ?: 0
    val categoriesById = dashboard.categories.associateBy(ServiceCategory::id)
    val selectedServices = profile?.serviceCategoryIds.orEmpty().map { id ->
        categoriesById[id]?.name ?: id
    }
    val availability = profile?.availabilityStatus ?: AvailabilityStatus.OFF_DUTY

    DashboardSection(title = "Professional profile") {
        Text("${profile?.displayName?.takeIf(String::isNotBlank) ?: user.displayName}")
        Text("Profile completion: $completion%")
        LinearProgressIndicator(
            progress = { completion / 100f },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            if (completion == 100) {
                "Your required profile information is complete."
            } else {
                "Complete your profile so customers can learn about your services."
            },
            style = MaterialTheme.typography.bodyMedium
        )
        Text("Experience: ${profile?.yearsExperience?.let { "$it years" } ?: "Not provided"}")
        Text("Services: ${selectedServices.ifEmpty { listOf("None selected") }.joinToString()}")
        Text("Skills: ${profile?.skills?.takeIf(List<String>::isNotEmpty)?.joinToString() ?: "Not added"}")
        Text(
            "Location: ${profile?.serviceArea?.let { "${it.city}, ${it.kebele}" } ?: "Not provided"}"
        )
        Text("Phone: ${profile?.phoneNumber ?: user.phoneNumber ?: "Not provided"}")
        profile?.biography?.takeIf(String::isNotBlank)?.let { biography ->
            Text(biography, style = MaterialTheme.typography.bodyMedium)
        } ?: Text("Professional description not added.")
    }

    DashboardSection(title = "Availability") {
        Text(availability.displayName, style = MaterialTheme.typography.titleMedium)
        if (profile?.workingHours.isNullOrEmpty()) {
            Text("No working hours listed.")
        } else {
            profile.workingHours.forEach { schedule ->
                Text(
                    "${schedule.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}: " +
                            "${schedule.startLocalTime}–${schedule.endLocalTime}"
                )
            }
        }
    }

    DashboardSection(title = "Verification") {
        VerificationType.values().forEach { type ->
            val latestRequest = dashboard.verificationRequests
                .firstOrNull { it.verificationType == type }
            Text(
                "${type.displayName}: " +
                        (latestRequest?.status?.displayName ?: "Not submitted")
            )
            latestRequest?.rejectionReason?.takeIf(String::isNotBlank)?.let { reason ->
                Text("Administrator feedback: $reason")
            }
        }
    }

    DashboardSection(title = "Customer feedback") {
        Text(
            "Average rating: ${String.format(Locale.ROOT, "%.1f", dashboard.feedback.averageRating)} / 5",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            "${dashboard.feedback.reviewCount} " +
                    if (dashboard.feedback.reviewCount == 1) "approved review" else "approved reviews"
        )
        if (dashboard.feedback.approvedReviews.isEmpty()) {
            Text("No approved customer reviews yet.")
        } else {
            dashboard.feedback.approvedReviews.forEach { review ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Customer review · ${review.rating}/5")
                        Text(
                            DateFormat.getDateInstance(DateFormat.MEDIUM)
                                .format(Date(review.createdAtMillis)),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            review.comment?.takeIf(String::isNotBlank)
                                ?: "No written comment was provided."
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardSection(
    title: String,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
