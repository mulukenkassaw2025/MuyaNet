package com.muyanet.app.ui.technician

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.WorkingDay
import com.muyanet.app.data.model.WorkingDaySchedule
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.language.localizedLabel
import com.muyanet.app.ui.components.ConfirmationDialog
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.ErrorStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.badgeTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianAvailabilityScreen(
    user: User,
    repository: TechnicianRepository,
    onEditProfile: () -> Unit,
    onHome: () -> Unit,
    onSignOut: () -> Unit,
    embeddedInBottomNav: Boolean = false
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
    var showSignOutDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val couldNotLoadAvailability = stringResource(R.string.could_not_load_availability)
    val couldNotSaveAvailability = stringResource(R.string.could_not_save_availability)
    val duplicateWorkingDay = stringResource(R.string.duplicate_working_day)
    val validWorkingHours = stringResource(R.string.valid_working_hours)
    val availabilityRequiresWorkingDay =
        stringResource(R.string.availability_requires_working_day)
    val availabilitySaved = stringResource(R.string.availability_saved)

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
            loadError = error.message ?: couldNotLoadAvailability
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        reloadProfile()
    }

    val availabilityStatus = AvailabilityStatus.entries
        .firstOrNull { it.name == availabilityStatusName } ?: AvailabilityStatus.OFF_DUTY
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

    Column(modifier = Modifier.fillMaxSize()) {
        // Brand header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = if (embeddedInBottomNav) 20.dp else 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!embeddedInBottomNav) {
                    IconButton(
                        onClick = onHome,
                        enabled = !isSaving
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.availability_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.manage_schedule_hours),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = { scope.launch { reloadProfile() } },
                enabled = !isLoading && !isSaving
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.refresh_availability)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .then(
                    if (embeddedInBottomNav) Modifier
                    else Modifier.navigationBarsPadding()
                )
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            when {
                isLoading -> LoadingIndicator(
                    message = stringResource(R.string.loading_availability)
                )
                loadError != null -> ErrorStateView(
                    message = loadError!!,
                    onRetry = { scope.launch { reloadProfile() } },
                    retryEnabled = !isSaving
                )
                profile == null -> EmptyStateView(
                    icon = Icons.Rounded.PersonOff,
                    title = stringResource(R.string.professional_profile_required),
                    message = stringResource(R.string.profile_before_availability),
                    actionLabel = stringResource(R.string.set_up_profile),
                    onAction = onEditProfile
                )
                else -> {
                    SectionHeader(
                        title = stringResource(R.string.availability_status),
                        subtitle = stringResource(R.string.customers_see_availability)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvailabilityStatus.values().forEach { status ->
                            val selected = availabilityStatus == status
                            AvailabilityStatusOptionCard(
                                status = status,
                                selected = selected,
                                enabled = !isSaving,
                                onClick = {
                                    availabilityStatusName = status.name
                                    feedback = null
                                }
                            )
                        }
                    }

                    SectionHeader(
                        title = stringResource(R.string.working_days),
                        subtitle = stringResource(R.string.working_days_times_hint)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WorkingDay.values().forEach { day ->
                            val dayName = day.name
                            val isSelected = dayName in selectedWorkingDays
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    toggleWorkingDay(day)
                                    feedback = null
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(day.localizedLabel(abbreviated = true))
                                },
                                enabled = !isSaving,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    if (scheduleForSave.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.Schedule,
                            title = stringResource(R.string.no_working_days_selected),
                            message = stringResource(R.string.tap_day_to_schedule)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            scheduleForSave.forEach { entry ->
                                val dayName = entry.dayOfWeek.name
                                val start = workingStartTimes[dayName].orEmpty()
                                val end = workingEndTimes[dayName].orEmpty()
                                val invalid = !entry.isValid

                                MuyaNetCard(contentPadding = 14.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = entry.dayOfWeek.localizedLabel(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (invalid) {
                                            Text(
                                                text = stringResource(R.string.time_format_hint),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CustomTextField(
                                            value = start,
                                            onValueChange = {
                                                workingStartTimes =
                                                    workingStartTimes + (dayName to it)
                                                feedback = null
                                            },
                                            label = stringResource(R.string.start),
                                            placeholder = "09:00",
                                            isError = invalid,
                                            modifier = Modifier.weight(1f),
                                            enabled = !isSaving
                                        )
                                        CustomTextField(
                                            value = end,
                                            onValueChange = {
                                                workingEndTimes = workingEndTimes + (dayName to it)
                                                feedback = null
                                            },
                                            label = stringResource(R.string.end),
                                            placeholder = "17:00",
                                            isError = invalid,
                                            modifier = Modifier.weight(1f),
                                            enabled = !isSaving
                                        )
                                    }
                                }
                            }
                        }
                    }

                    feedback?.let { (message, type) ->
                        FeedbackMessage(message, type)
                    }

                    CustomButton(
                        text = stringResource(R.string.save_availability),
                        leadingIcon = Icons.Rounded.Save,
                        onClick = {
                            val validationError = when {
                                scheduleForSave.map { it.dayOfWeek }.distinct().size !=
                                    scheduleForSave.size ->
                                    duplicateWorkingDay
                                scheduleForSave.any { !it.isValid } ->
                                    validWorkingHours
                                availabilityStatus != AvailabilityStatus.OFF_DUTY &&
                                    scheduleForSave.isEmpty() ->
                                    availabilityRequiresWorkingDay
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
                                        feedback = availabilitySaved to FeedbackType.SUCCESS
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (error: Exception) {
                                        feedback = (error.message
                                            ?: couldNotSaveAvailability) to FeedbackType.ERROR
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            }
                        },
                        enabled = !isSaving,
                        loading = isSaving,
                        fullWidth = true
                    )
                }
            }

            if (!embeddedInBottomNav) {
                CustomOutlinedButton(
                    text = stringResource(R.string.edit_professional_profile),
                    leadingIcon = Icons.Rounded.Edit,
                    onClick = onEditProfile,
                    enabled = !isSaving,
                    fullWidth = true
                )
                CustomOutlinedButton(
                    text = stringResource(R.string.sign_out),
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = { showSignOutDialog = true },
                    enabled = !isSaving,
                    isDestructive = true,
                    fullWidth = true
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }

    if (showSignOutDialog) {
        ConfirmationDialog(
            title = stringResource(R.string.sign_out_confirmation),
            message = stringResource(R.string.sign_out_message),
            confirmText = stringResource(R.string.sign_out),
            isDestructive = true,
            icon = Icons.AutoMirrored.Rounded.Logout,
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }
}

@Composable
private fun AvailabilityStatusOptionCard(
    status: AvailabilityStatus,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val description = when (status) {
        AvailabilityStatus.AVAILABLE -> stringResource(R.string.ready_status_description)
        AvailabilityStatus.BUSY -> stringResource(R.string.busy_status_description)
        AvailabilityStatus.OFF_DUTY -> stringResource(R.string.off_duty_status_description)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                enabled = enabled
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = status.localizedLabel(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                text = status.localizedLabel(),
                tone = status.badgeTone()
            )
        }
    }
}
