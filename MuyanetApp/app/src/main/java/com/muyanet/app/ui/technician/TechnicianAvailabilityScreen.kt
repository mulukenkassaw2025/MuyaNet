package com.muyanet.app.ui.technician

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.WorkingDay
import com.muyanet.app.data.model.WorkingDaySchedule
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun TechnicianAvailabilityScreen(
    user: User,
    repository: TechnicianRepository,
    onEditProfile: () -> Unit,
    onHome: () -> Unit,
    onSignOut: () -> Unit
) {
    var profile by remember(user.uid) { mutableStateOf<TechnicianProfile?>(null) }
    var availabilityStatusName by rememberSaveable(user.uid) {
        mutableStateOf(AvailabilityStatus.OFF_DUTY.name)
    }
    var selectedWorkingDays by rememberSaveable(user.uid) { mutableStateOf(emptyList<String>()) }
    var workingStartTimes by rememberSaveable(user.uid) { mutableStateOf(emptyMap<String, String>()) }
    var workingEndTimes by rememberSaveable(user.uid) { mutableStateOf(emptyMap<String, String>()) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun reloadProfile() {
        isLoading = true
        loadError = null
        try {
            profile = repository.loadProfile(user)
            profile?.let {
                availabilityStatusName = it.availabilityStatus.name
                selectedWorkingDays = it.workingHours.map { schedule ->
                    schedule.dayOfWeek.name
                }
                workingStartTimes = it.workingHours.associate { schedule ->
                    schedule.dayOfWeek.name to schedule.startLocalTime
                }
                workingEndTimes = it.workingHours.associate { schedule ->
                    schedule.dayOfWeek.name to schedule.endLocalTime
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load your availability."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        reloadProfile()
    }

    val availabilityStatus = AvailabilityStatus.values()
        .first { it.name == availabilityStatusName }
    val scheduleForSave = selectedWorkingDays.mapNotNull { dayName ->
        val day = WorkingDay.values().firstOrNull { it.name == dayName }
            ?: return@mapNotNull null
        WorkingDaySchedule(
            dayOfWeek = day,
            startLocalTime = workingStartTimes[dayName].orEmpty(),
            endLocalTime = workingEndTimes[dayName].orEmpty()
        )
    }.sortedBy { it.dayOfWeek.ordinal }
    val toggleWorkingDay: (WorkingDay) -> Unit = { day ->
        val dayName = day.name
        if (dayName in selectedWorkingDays) {
            selectedWorkingDays = selectedWorkingDays - dayName
            workingStartTimes = workingStartTimes - dayName
            workingEndTimes = workingEndTimes - dayName
        } else {
            selectedWorkingDays = selectedWorkingDays + dayName
            workingStartTimes = workingStartTimes + (dayName to "09:00")
            workingEndTimes = workingEndTimes + (dayName to "17:00")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Availability & working hours", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Set when customers can expect you to take work. Times use the 24-hour HH:mm format.",
            style = MaterialTheme.typography.bodyMedium
        )

        when {
            isLoading -> LoadingIndicator(message = "Loading your availability…")
            loadError != null -> {
                FeedbackMessage(loadError!!, FeedbackType.ERROR)
                CustomOutlinedButton(
                    text = "Try again",
                    onClick = { scope.launch { reloadProfile() } },
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            profile == null -> {
                Text(
                    "Set up your professional profile before managing availability.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            else -> {
                Text("Availability status", style = MaterialTheme.typography.titleMedium)
                AvailabilityStatus.values().forEach { status ->
                    FilterChip(
                        selected = availabilityStatus == status,
                        onClick = {
                            availabilityStatusName = status.name
                            feedback = null
                        },
                        label = { Text(status.displayName) },
                        enabled = !isSaving
                    )
                }

                Text("Working days", style = MaterialTheme.typography.titleMedium)
                WorkingDay.values().forEach { day ->
                    val dayName = day.name
                    val isSelected = dayName in selectedWorkingDays
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            toggleWorkingDay(day)
                            feedback = null
                        },
                        label = {
                            Text(dayName.lowercase().replaceFirstChar { it.uppercase() })
                        },
                        enabled = !isSaving
                    )
                    if (isSelected) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CustomTextField(
                                value = workingStartTimes[dayName].orEmpty(),
                                onValueChange = {
                                    workingStartTimes = workingStartTimes + (dayName to it)
                                    feedback = null
                                },
                                label = "Start",
                                placeholder = "09:00",
                                modifier = Modifier.weight(1f),
                                enabled = !isSaving
                            )
                            CustomTextField(
                                value = workingEndTimes[dayName].orEmpty(),
                                onValueChange = {
                                    workingEndTimes = workingEndTimes + (dayName to it)
                                    feedback = null
                                },
                                label = "End",
                                placeholder = "17:00",
                                modifier = Modifier.weight(1f),
                                enabled = !isSaving
                            )
                        }
                    }
                }

                feedback?.let { (message, type) ->
                    FeedbackMessage(message, type)
                }
                CustomButton(
                    text = "Save availability",
                    onClick = {
                        val validationError = when {
                            scheduleForSave.map { it.dayOfWeek }.distinct().size !=
                                    scheduleForSave.size ->
                                "Select each working day only once."
                            scheduleForSave.any { !it.isValid } ->
                                "Enter valid working hours for every selected day."
                            availabilityStatus != AvailabilityStatus.OFF_DUTY &&
                                    scheduleForSave.isEmpty() ->
                                "Available or Busy status requires at least one working day."
                            else -> null
                        }
                        if (validationError != null) {
                            feedback = validationError to FeedbackType.ERROR
                        } else {
                            scope.launch {
                                isSaving = true
                                feedback = null
                                try {
                                    profile = repository.saveAvailability(
                                        user = user,
                                        availabilityStatus = availabilityStatus,
                                        workingHours = scheduleForSave
                                    )
                                    feedback =
                                        "Your availability was saved." to FeedbackType.SUCCESS
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    feedback = (error.message
                                        ?: "Could not save your availability.") to FeedbackType.ERROR
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    },
                    enabled = !isSaving,
                    loading = isSaving,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        CustomOutlinedButton(
            text = "Edit professional profile",
            onClick = onEditProfile,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth()
        )
        CustomOutlinedButton(
            text = "Back to dashboard",
            onClick = onHome,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth()
        )
        CustomOutlinedButton(
            text = "Sign out",
            onClick = onSignOut,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
