package com.muyanet.app.ui.technician

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.WorkingDay
import com.muyanet.app.data.model.WorkingDaySchedule
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.ConfirmationDialog
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.CustomTonalButton
import com.muyanet.app.ui.components.ErrorStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.FullScreenLoadingState
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.UserAvatar
import com.muyanet.app.ui.components.badgeTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val MAX_PROFILE_ITEMS = 20
private const val MAX_SKILL_LENGTH = 60
private val PHONE_REGEX = Regex("""\+?[0-9][0-9\s()-]{6,19}""")
private val TELEGRAM_USERNAME_REGEX = Regex("""[A-Za-z0-9_]{5,32}""")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianProfileScreen(
    user: User,
    repository: TechnicianRepository,
    returnHomeWhenComplete: Boolean,
    onHome: () -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by rememberSaveable(user.uid) { mutableStateOf(user.displayName) }
    var biography by rememberSaveable(user.uid) { mutableStateOf("") }
    var selectedCategoryIds by rememberSaveable(user.uid) { mutableStateOf(emptyList<String>()) }
    var serviceCategories by remember(user.uid) { mutableStateOf(emptyList<ServiceCategory>()) }
    var isCategoriesLoading by remember(user.uid) { mutableStateOf(true) }
    var categoryError by remember(user.uid) { mutableStateOf<String?>(null) }
    var skills by rememberSaveable(user.uid) { mutableStateOf(emptyList<String>()) }
    var skillInput by rememberSaveable(user.uid) { mutableStateOf("") }
    var yearsExperience by rememberSaveable(user.uid) { mutableStateOf("") }
    var city by rememberSaveable(user.uid) { mutableStateOf(user.city.orEmpty()) }
    var kebele by rememberSaveable(user.uid) { mutableStateOf("") }
    var phoneNumber by rememberSaveable(user.uid) { mutableStateOf(user.phoneNumber.orEmpty()) }
    var telegramUsername by rememberSaveable(user.uid) { mutableStateOf("") }
    var availabilityStatusName by rememberSaveable(user.uid) {
        mutableStateOf(AvailabilityStatus.OFF_DUTY.name)
    }
    var selectedWorkingDays by rememberSaveable(user.uid) { mutableStateOf(emptyList<String>()) }
    var workingStartTimes by rememberSaveable(user.uid) { mutableStateOf(emptyMap<String, String>()) }
    var workingEndTimes by rememberSaveable(user.uid) { mutableStateOf(emptyMap<String, String>()) }
    var selectedPhotoUri by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    var profile by remember(user.uid) { mutableStateOf<TechnicianProfile?>(null) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    var autoHome by remember(user.uid) { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun loadCategories() {
        isCategoriesLoading = true
        categoryError = null
        serviceCategories = emptyList()
        try {
            serviceCategories = repository.loadServiceCategories(
                user,
                includeInactive = true
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            categoryError = error.message ?: "Could not load service categories."
        } finally {
            isCategoriesLoading = false
        }
        autoHome = loadError == null &&
            categoryError == null &&
            profile?.isComplete == true &&
            profile?.serviceCategoryIds?.all { id -> serviceCategories.any { it.id == id } } == true
    }

    suspend fun reloadProfile() {
        isLoading = true
        loadError = null
        autoHome = false
        try {
            profile = repository.loadProfile(user)
            profile?.let {
                fullName = it.displayName?.takeIf(String::isNotBlank) ?: user.displayName
                biography = it.biography.orEmpty()
                selectedCategoryIds = it.serviceCategoryIds
                skills = it.skills
                yearsExperience = it.yearsExperience?.toString().orEmpty()
                city = it.serviceArea?.city?.takeIf(String::isNotBlank) ?: user.city.orEmpty()
                kebele = it.serviceArea?.kebele.orEmpty()
                phoneNumber = it.phoneNumber?.takeIf(String::isNotBlank)
                    ?: user.phoneNumber.orEmpty()
                telegramUsername = it.telegramUsername.orEmpty()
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
            loadError = error.message ?: "Could not load your technician profile."
        } finally {
            isLoading = false
        }
        loadCategories()
    }

    LaunchedEffect(user.uid) {
        reloadProfile()
    }

    LaunchedEffect(autoHome, returnHomeWhenComplete) {
        if (autoHome && returnHomeWhenComplete) onHome()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        selectedPhotoUri = uri?.toString()
        feedback = null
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

    val addSkill: () -> Unit = {
        val skill = skillInput.trim()
        when {
            skill.isEmpty() -> feedback = "Enter a skill to add." to FeedbackType.ERROR
            skill.length > MAX_SKILL_LENGTH ->
                feedback = "Skills must be $MAX_SKILL_LENGTH characters or fewer." to FeedbackType.ERROR
            skills.size >= MAX_PROFILE_ITEMS ->
                feedback = "You can add up to $MAX_PROFILE_ITEMS skills." to FeedbackType.ERROR
            skills.any { it.equals(skill, ignoreCase = true) } ->
                feedback = "That skill has already been added." to FeedbackType.ERROR
            else -> {
                skills = skills + skill
                skillInput = ""
                feedback = null
            }
        }
    }

    if (isLoading) {
        FullScreenLoadingState(message = "Loading your professional profile…")
        return
    }

    if (loadError != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            MuyaNetTopBar(
                title = "Professional Profile",
                onNavigateBack = if (returnHomeWhenComplete) null else onHome
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ErrorStateView(
                        message = loadError!!,
                        onRetry = { scope.launch { reloadProfile() } }
                    )
                    CustomOutlinedButton(
                        text = "Sign out",
                        leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                        onClick = { showSignOutDialog = true },
                        isDestructive = true,
                        fullWidth = true
                    )
                }
            }
        }
        return
    }

    val currentPhotoUri = selectedPhotoUri?.let(Uri::parse)
    val photoUrl = if (selectedPhotoUri == null) profile?.photoUrl ?: user.photoUrl else null
    val email = remember(user.uid) { repository.authenticatedEmail(user) }

    Column(modifier = Modifier.fillMaxSize()) {
        MuyaNetTopBar(
            title = if (profile?.isComplete == true) "Edit Profile" else "Profile Setup",
            subtitle = email?.let { "Signed in as $it" },
            onNavigateBack = if (!returnHomeWhenComplete) {
                { if (!isSaving) onHome() }
            } else null,
            actions = {
                IconButton(
                    onClick = { showSignOutDialog = true },
                    enabled = !isSaving
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out"
                    )
                }
            }
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Profile Header & Photo Card
                MuyaNetCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = fullName,
                            photoUrl = photoUrl,
                            uri = currentPhotoUri,
                            size = 80.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Profile photo",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Add a clear photo so customers can recognize you.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CustomTonalButton(
                                text = if (selectedPhotoUri == null && photoUrl != null) {
                                    "Update photo"
                                } else {
                                    "Choose photo"
                                },
                                leadingIcon = Icons.Rounded.CameraAlt,
                                onClick = { photoPicker.launch("image/*") },
                                enabled = !isSaving
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    CustomTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = "Full name",
                        leadingIcon = Icons.Rounded.Person,
                        enabled = !isSaving
                    )
                    CustomTextField(
                        value = yearsExperience,
                        onValueChange = { yearsExperience = it.filter(Char::isDigit) },
                        label = "Years of experience",
                        leadingIcon = Icons.Rounded.WorkHistory,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !isSaving
                    )
                    CustomTextField(
                        value = biography,
                        onValueChange = { biography = it },
                        label = "Professional description",
                        placeholder = "Describe your skills, services, and what customers can expect.",
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        enabled = !isSaving
                    )
                }

                // Services Offered
                SectionHeader(
                    title = "Services offered",
                    subtitle = "Select all service categories you provide"
                )
                MuyaNetCard {
                    when {
                        isCategoriesLoading -> LoadingIndicator(message = "Loading service categories…")
                        categoryError != null -> ErrorStateView(
                            message = categoryError!!,
                            onRetry = { scope.launch { loadCategories() } },
                            retryEnabled = !isSaving
                        )
                        serviceCategories.none(ServiceCategory::isActive) ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "There are no active service categories right now. Previously selected inactive categories can be kept or removed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            serviceCategories
                                .filter { !it.isActive && it.id in selectedCategoryIds }
                                .forEach { category ->
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            selectedCategoryIds =
                                                selectedCategoryIds - category.id
                                        },
                                        label = { Text("${category.name} (inactive - remove)") },
                                        enabled = !isSaving
                                    )
                                }
                            selectedCategoryIds.filter { id ->
                                serviceCategories.none { it.id == id }
                            }.forEach { id ->
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedCategoryIds = selectedCategoryIds - id },
                                    label = { Text("Unavailable: $id (remove)") },
                                    enabled = !isSaving
                                )
                            }
                            CustomOutlinedButton(
                                text = "Refresh categories",
                                onClick = { scope.launch { loadCategories() } },
                                enabled = !isSaving,
                                fullWidth = true
                            )
                        }
                        else -> FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            serviceCategories.filter(ServiceCategory::isActive).forEach { category ->
                                val selected = category.id in selectedCategoryIds
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedCategoryIds = if (selected) {
                                            selectedCategoryIds - category.id
                                        } else if (selectedCategoryIds.size < MAX_PROFILE_ITEMS) {
                                            selectedCategoryIds + category.id
                                        } else {
                                            feedback =
                                                "You can select up to $MAX_PROFILE_ITEMS services." to FeedbackType.ERROR
                                            selectedCategoryIds
                                        }
                                        if (category.id in selectedCategoryIds) feedback = null
                                    },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(category.name) },
                                    enabled = !isSaving,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                            serviceCategories
                                .filter { !it.isActive && it.id in selectedCategoryIds }
                                .forEach { category ->
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            selectedCategoryIds =
                                                selectedCategoryIds - category.id
                                        },
                                        label = { Text("${category.name} (inactive - remove)") },
                                        enabled = !isSaving
                                    )
                                }
                            selectedCategoryIds.filter { id ->
                                serviceCategories.none { it.id == id }
                            }.forEach { id ->
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedCategoryIds = selectedCategoryIds - id },
                                    label = { Text("Unavailable: $id (remove)") },
                                    enabled = !isSaving
                                )
                            }
                        }
                    }
                }

                // Professional Skills
                SectionHeader(
                    title = "Professional skills",
                    subtitle = "Add specific skills customers search for"
                )
                MuyaNetCard {
                    CustomTextField(
                        value = skillInput,
                        onValueChange = { skillInput = it },
                        label = "Add a skill",
                        placeholder = "e.g. pipe repair, appliance installation",
                        enabled = !isSaving
                    )
                    CustomTonalButton(
                        text = "Add skill",
                        leadingIcon = Icons.Rounded.Add,
                        onClick = addSkill,
                        enabled = !isSaving,
                        fullWidth = true
                    )
                    if (skills.isEmpty()) {
                        Text(
                            "No skills added yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            skills.forEach { skill ->
                                AssistChip(
                                    onClick = { skills = skills - skill },
                                    label = { Text(skill) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $skill",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    enabled = !isSaving
                                )
                            }
                        }
                    }
                }

                // Location & Contact
                SectionHeader(
                    title = "Location & contact",
                    subtitle = "Where you work and how customers reach you"
                )
                MuyaNetCard {
                    CustomTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = "City",
                        placeholder = "Enter your city",
                        leadingIcon = Icons.Rounded.LocationCity,
                        enabled = !isSaving
                    )
                    user.city?.takeIf(String::isNotBlank)?.let { accountCity ->
                        FilterChip(
                            selected = city.equals(accountCity, ignoreCase = true),
                            onClick = { city = accountCity },
                            label = { Text("Use account city: $accountCity") },
                            enabled = !isSaving
                        )
                    }
                    CustomTextField(
                        value = kebele,
                        onValueChange = { kebele = it },
                        label = "Kebele",
                        placeholder = "Enter your Kebele",
                        leadingIcon = Icons.Rounded.LocationOn,
                        enabled = !isSaving
                    )
                    CustomTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = "Phone number",
                        placeholder = "+251 9XX XXX XXX",
                        supportingText = "Shown on your public technician profile.",
                        leadingIcon = Icons.Rounded.Phone,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        enabled = !isSaving
                    )
                    CustomTextField(
                        value = telegramUsername,
                        onValueChange = { telegramUsername = it },
                        label = "Telegram username (optional)",
                        placeholder = "@yourusername",
                        leadingIcon = Icons.AutoMirrored.Rounded.Send,
                        enabled = !isSaving
                    )
                }

                // Availability & Working Hours
                SectionHeader(
                    title = "Availability & working hours",
                    subtitle = "24-hour HH:mm format for each working day"
                )
                MuyaNetCard {
                    Text("Availability status", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AvailabilityStatus.values().forEach { status ->
                            FilterChip(
                                selected = availabilityStatus == status,
                                onClick = { availabilityStatusName = status.name },
                                label = { Text(status.displayName) },
                                enabled = !isSaving,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Text("Working days", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WorkingDay.values().forEach { day ->
                            val dayName = day.name
                            val isSelected = dayName in selectedWorkingDays
                            FilterChip(
                                selected = isSelected,
                                onClick = { toggleWorkingDay(day) },
                                label = {
                                    Text(
                                        dayName.lowercase()
                                            .replaceFirstChar { it.uppercase() }
                                            .take(3)
                                    )
                                },
                                enabled = !isSaving,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    scheduleForSave.forEach { schedule ->
                        val dayName = schedule.dayOfWeek.name
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = dayName.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CustomTextField(
                                    value = workingStartTimes[dayName].orEmpty(),
                                    onValueChange = {
                                        workingStartTimes = workingStartTimes + (dayName to it)
                                    },
                                    label = "Start",
                                    placeholder = "09:00",
                                    isError = !schedule.isValid,
                                    modifier = Modifier.weight(1f),
                                    enabled = !isSaving
                                )
                                CustomTextField(
                                    value = workingEndTimes[dayName].orEmpty(),
                                    onValueChange = {
                                        workingEndTimes = workingEndTimes + (dayName to it)
                                    },
                                    label = "End",
                                    placeholder = "17:00",
                                    isError = !schedule.isValid,
                                    modifier = Modifier.weight(1f),
                                    enabled = !isSaving
                                )
                            }
                        }
                    }
                }

                // Public Profile Preview
                SectionHeader(
                    title = "Public profile preview",
                    subtitle = "How customers see your listing"
                )
                MuyaNetCard(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = fullName,
                            photoUrl = photoUrl,
                            uri = currentPhotoUri,
                            size = 48.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = fullName.trim().ifEmpty { "Name not set" },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = listOf(city.trim(), kebele.trim())
                                    .filter(String::isNotEmpty)
                                    .joinToString(", ")
                                    .ifEmpty { "City and Kebele not set" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(
                            text = availabilityStatus.displayName,
                            tone = availabilityStatus.badgeTone()
                        )
                    }
                    Text(
                        text = biography.trim().ifEmpty { "Professional description not set" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Phone: ${phoneNumber.ifBlank { "Not set" }}" +
                            (telegramUsername.trim().removePrefix("@").takeIf(String::isNotEmpty)
                                ?.let { " · @$it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                feedback?.let { (message, type) ->
                    FeedbackMessage(message = message, type = type)
                }

                CustomButton(
                    text = if (profile?.isComplete == true) "Save changes" else "Save profile",
                    leadingIcon = Icons.Rounded.Save,
                    onClick = {
                        val experience = yearsExperience.toIntOrNull()
                        val validationError = when {
                            fullName.isBlank() -> "Enter your full name."
                            isCategoriesLoading || categoryError != null ->
                                "Load the service categories before saving."
                            selectedCategoryIds.isEmpty() -> "Select at least one service you provide."
                            selectedCategoryIds.size > MAX_PROFILE_ITEMS ->
                                "Select no more than $MAX_PROFILE_ITEMS services."
                            skills.isEmpty() -> "Add at least one professional skill."
                            skillInput.isNotBlank() -> "Add or clear the skill you have typed."
                            city.isBlank() -> "Enter your city."
                            kebele.isBlank() -> "Enter your Kebele."
                            !isValidPhoneNumber(phoneNumber) ->
                                "Enter a valid phone number."
                            telegramUsername.trim().removePrefix("@").let {
                                it.isNotEmpty() && !it.matches(TELEGRAM_USERNAME_REGEX)
                            } -> "Enter a valid Telegram username or leave it blank."
                            availabilityStatus != AvailabilityStatus.OFF_DUTY &&
                                scheduleForSave.isEmpty() ->
                                "Select at least one working day for an Available or Busy status."
                            scheduleForSave.size != selectedWorkingDays.size ||
                                scheduleForSave.any { !it.isValid } ->
                                "Enter valid working hours in HH:mm format for each selected day."
                            yearsExperience.isBlank() || experience == null ->
                                "Enter your years of experience as a whole number."
                            biography.isBlank() -> "Add a professional description."
                            else -> null
                        }
                        if (validationError != null) {
                            feedback = validationError to FeedbackType.ERROR
                        } else {
                            scope.launch {
                                isSaving = true
                                feedback = null
                                try {
                                    val savedProfile = repository.saveProfile(
                                        user = user,
                                        fullName = fullName,
                                        biography = biography,
                                        serviceCategoryIds = selectedCategoryIds,
                                        skills = skills,
                                        yearsExperience = yearsExperience.toInt(),
                                        city = city,
                                        kebele = kebele,
                                        phoneNumber = phoneNumber,
                                        telegramUsername = telegramUsername,
                                        availabilityStatus = availabilityStatus,
                                        workingHours = scheduleForSave,
                                        newPhotoUri = currentPhotoUri
                                    )
                                    profile = savedProfile
                                    selectedCategoryIds = savedProfile.serviceCategoryIds
                                    skills = savedProfile.skills
                                    city = savedProfile.serviceArea?.city.orEmpty()
                                    kebele = savedProfile.serviceArea?.kebele.orEmpty()
                                    phoneNumber = savedProfile.phoneNumber.orEmpty()
                                    telegramUsername = savedProfile.telegramUsername.orEmpty()
                                    availabilityStatusName = savedProfile.availabilityStatus.name
                                    selectedWorkingDays = savedProfile.workingHours.map {
                                        it.dayOfWeek.name
                                    }
                                    workingStartTimes = savedProfile.workingHours.associate {
                                        it.dayOfWeek.name to it.startLocalTime
                                    }
                                    workingEndTimes = savedProfile.workingHours.associate {
                                        it.dayOfWeek.name to it.endLocalTime
                                    }
                                    selectedPhotoUri = null
                                    feedback =
                                        "Your professional profile was saved." to FeedbackType.SUCCESS
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    feedback = (error.message
                                        ?: "Could not save your profile. Please try again.") to FeedbackType.ERROR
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

                CustomOutlinedButton(
                    text = if (profile?.isComplete == true || feedback?.second == FeedbackType.SUCCESS) {
                        "Back to MuyaNet"
                    } else {
                        "View technician dashboard"
                    },
                    onClick = onHome,
                    enabled = !isSaving,
                    fullWidth = true
                )

                Spacer(Modifier.height(4.dp))
            }
        }
    }

    if (showSignOutDialog) {
        ConfirmationDialog(
            title = "Sign out of MuyaNet?",
            message = "You can sign back in anytime using your email and password.",
            confirmText = "Sign out",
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

private fun isValidPhoneNumber(value: String): Boolean =
    value.matches(PHONE_REGEX) && value.count(Char::isDigit) in 7..20
