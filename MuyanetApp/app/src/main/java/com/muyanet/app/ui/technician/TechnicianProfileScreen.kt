package com.muyanet.app.ui.technician

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.WorkingDay
import com.muyanet.app.data.model.WorkingDaySchedule
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.CustomTextField
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URL

private const val MAX_PROFILE_ITEMS = 20
private const val MAX_SKILL_LENGTH = 60
private val PHONE_REGEX = Regex("""\+?[0-9][0-9\s()-]{6,19}""")
private val TELEGRAM_USERNAME_REGEX = Regex("""[A-Za-z0-9_]{5,32}""")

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
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun loadCategories() {
        isCategoriesLoading = true
        categoryError = null
        serviceCategories = emptyList()
        try {
            serviceCategories = repository.loadServiceCategories(user)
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
        LoadingIndicator(
            modifier = Modifier.padding(24.dp),
            message = "Loading your professional profile…"
        )
        return
    }

    if (loadError != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Profile unavailable", style = MaterialTheme.typography.headlineSmall)
            FeedbackMessage(message = loadError!!, type = FeedbackType.ERROR)
            CustomButton(
                text = "Try again",
                onClick = {
                    scope.launch {
                        isLoading = true
                        loadError = null
                        reloadProfile()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            CustomOutlinedButton(
                text = "Sign out",
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    val currentPhotoUri = selectedPhotoUri?.let(Uri::parse)
    val photoUrl = if (selectedPhotoUri == null) profile?.photoUrl ?: user.photoUrl else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp)
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (profile?.isComplete == true) {
                "Your professional profile"
            } else {
                "Set up your professional profile"
            },
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            "Tell customers about your work and the services you provide.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        repository.authenticatedEmail(user)?.let { email ->
            Text(
                text = "Signed in as $email",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfilePhoto(
                uri = currentPhotoUri,
                photoUrl = photoUrl,
                displayName = fullName,
                context = context
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Profile photo", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Add a clear photo so customers can recognize you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CustomOutlinedButton(
                    text = if (selectedPhotoUri == null && user.photoUrl != null) {
                        "Update photo"
                    } else {
                        "Choose photo"
                    },
                    onClick = { photoPicker.launch("image/*") },
                    enabled = !isSaving
                )
            }
        }

        CustomTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = "Full name",
            enabled = !isSaving
        )
        Text("Services offered", style = MaterialTheme.typography.titleMedium)
        when {
            isCategoriesLoading -> LoadingIndicator(message = "Loading service categories…")
            categoryError != null -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeedbackMessage(categoryError!!, FeedbackType.ERROR)
                CustomOutlinedButton(
                    text = "Retry loading services",
                    onClick = {
                        scope.launch { loadCategories() }
                    },
                    enabled = !isSaving
                )
            }
            serviceCategories.isEmpty() -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "No service categories are available right now. Please try again later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CustomOutlinedButton(
                    text = "Refresh services",
                    onClick = { scope.launch { loadCategories() } },
                    enabled = !isSaving
                )
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                serviceCategories.forEach { category ->
                    FilterChip(
                        selected = category.id in selectedCategoryIds,
                        onClick = {
                            selectedCategoryIds = if (category.id in selectedCategoryIds) {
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
                        label = { Text(category.name) },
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

        Text("Professional skills", style = MaterialTheme.typography.titleMedium)
        Text(
            "Add the skills customers should see on your profile.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CustomTextField(
            value = skillInput,
            onValueChange = { skillInput = it },
            label = "Add a skill",
            placeholder = "e.g. pipe repair, appliance installation",
            enabled = !isSaving
        )
        CustomOutlinedButton(
            text = "Add skill",
            onClick = addSkill,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth()
        )
        if (skills.isEmpty()) {
            Text(
                "No skills added yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                skills.forEach { skill ->
                    AssistChip(
                        onClick = { skills = skills - skill },
                        label = { Text(skill) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove $skill"
                            )
                        },
                        enabled = !isSaving
                    )
                }
            }
        }
        CustomTextField(
            value = yearsExperience,
            onValueChange = { yearsExperience = it.filter(Char::isDigit) },
            label = "Years of experience",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            enabled = !isSaving
        )
        CustomTextField(
            value = city,
            onValueChange = { city = it },
            label = "City",
            placeholder = "Enter your city",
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
            enabled = !isSaving
        )
        CustomTextField(
            value = phoneNumber,
            onValueChange = { phoneNumber = it },
            label = "Phone number",
            placeholder = "+251 9XX XXX XXX",
            supportingText = "This number will appear on your public technician profile.",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            enabled = !isSaving
        )
        CustomTextField(
            value = telegramUsername,
            onValueChange = { telegramUsername = it },
            label = "Telegram username (optional)",
            placeholder = "@yourusername",
            enabled = !isSaving
        )
        CustomTextField(
            value = biography,
            onValueChange = { biography = it },
            label = "Professional description",
            placeholder = "Describe your skills, services, and what customers can expect.",
            singleLine = false,
            enabled = !isSaving
        )

        Text("Availability", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AvailabilityStatus.values().forEach { status ->
                FilterChip(
                    selected = availabilityStatus == status,
                    onClick = { availabilityStatusName = status.name },
                    label = { Text(status.displayName) },
                    enabled = !isSaving
                )
            }
        }
        Text("Working days and hours", style = MaterialTheme.typography.titleMedium)
        Text(
            "Choose each working day and enter 24-hour times (HH:mm).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WorkingDay.values().forEach { day ->
                val dayName = day.name
                val isSelected = dayName in selectedWorkingDays
                FilterChip(
                    selected = isSelected,
                    onClick = { toggleWorkingDay(day) },
                    label = { Text(dayName.lowercase().replaceFirstChar { it.uppercase() }) },
                    enabled = !isSaving
                )
                if (isSelected) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CustomTextField(
                            value = workingStartTimes[dayName].orEmpty(),
                            onValueChange = {
                                workingStartTimes = workingStartTimes + (dayName to it)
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
                            },
                            label = "End",
                            placeholder = "17:00",
                            modifier = Modifier.weight(1f),
                            enabled = !isSaving
                        )
                    }
                }
            }
        }

        Text("Public profile preview", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(fullName.trim().ifEmpty { "Name not set" })
            Text(biography.trim().ifEmpty { "Professional description not set" })
            Text(
                listOf(city.trim(), kebele.trim()).filter(String::isNotEmpty).joinToString(", ")
                    .ifEmpty { "City and Kebele not set" }
            )
            Text("Phone: ${phoneNumber.ifBlank { "Not set" }}")
            Text(
                "Telegram: ${
                    telegramUsername.trim().removePrefix("@").takeIf(String::isNotEmpty)
                        ?.let { "@$it" } ?: "Not set"
                }"
            )
            Text("Availability: ${availabilityStatus.displayName}")
            if (scheduleForSave.isEmpty()) {
                Text("Working hours: Not set")
            } else {
                scheduleForSave.forEach { schedule ->
                    Text(
                        "${schedule.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}: " +
                                "${schedule.startLocalTime}-${schedule.endLocalTime}"
                    )
                }
            }
        }

        feedback?.let { (message, type) ->
            FeedbackMessage(message = message, type = type)
        }

        CustomButton(
            text = if (profile?.isComplete == true) "Save changes" else "Save profile",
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
                            feedback = "Your professional profile was saved." to FeedbackType.SUCCESS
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
            modifier = Modifier.fillMaxWidth()
        )

        CustomOutlinedButton(
            text = if (profile?.isComplete == true || feedback?.second == FeedbackType.SUCCESS) {
                "Back to MuyaNet"
            } else {
                "View technician dashboard"
            },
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

private fun isValidPhoneNumber(value: String): Boolean =
    value.matches(PHONE_REGEX) && value.count(Char::isDigit) in 7..20

@Composable
private fun ProfilePhoto(
    uri: Uri?,
    photoUrl: String?,
    displayName: String,
    context: android.content.Context
) {
    val preview by produceState<Pair<Bitmap?, Boolean>>(
        initialValue = null to false,
        key1 = uri,
        key2 = photoUrl
    ) {
        value = if (uri == null && photoUrl.isNullOrBlank()) {
            null to false
        } else {
            withContext(Dispatchers.IO) {
                try {
                    val stream = if (uri != null) {
                        context.contentResolver.openInputStream(uri)
                    } else {
                        URL(photoUrl!!).openStream()
                    }
                    val bitmap = stream?.use { BitmapFactory.decodeStream(it) }
                    bitmap to (bitmap == null)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: IOException) {
                    null to true
                } catch (_: SecurityException) {
                    null to true
                }
            }
        }
    }
    val (bitmap, failed) = preview

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Technician profile photo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (displayName.isNotBlank()) {
                Text(
                    text = displayName.trim().take(1).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "No profile photo",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (failed) {
            Spacer(Modifier.size(4.dp))
            Text(
                "Photo preview unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
