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
import androidx.compose.material3.Icon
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
import com.muyanet.app.data.model.TechnicianProfile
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
    var categories by rememberSaveable(user.uid) { mutableStateOf("") }
    var yearsExperience by rememberSaveable(user.uid) { mutableStateOf("") }
    var serviceArea by rememberSaveable(user.uid) { mutableStateOf("") }
    var selectedPhotoUri by rememberSaveable(user.uid) { mutableStateOf<String?>(null) }
    var profile by remember(user.uid) { mutableStateOf<TechnicianProfile?>(null) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    var autoHome by remember(user.uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun reloadProfile() {
        isLoading = true
        loadError = null
        autoHome = false
        try {
            profile = repository.loadProfile(user)
            profile?.let {
                biography = it.biography.orEmpty()
                categories = it.serviceCategoryIds.joinToString(", ")
                yearsExperience = it.yearsExperience?.toString().orEmpty()
                serviceArea = it.serviceArea.orEmpty()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load your technician profile."
        } finally {
            isLoading = false
        }
        autoHome = profile?.isComplete == true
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

    val parsedCategories = categories.split(",")
        .map(String::trim)
        .filter(String::isNotEmpty)
    val currentPhotoUri = selectedPhotoUri?.let(Uri::parse)
    val photoUrl = if (selectedPhotoUri == null) user.photoUrl else null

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
        CustomTextField(
            value = categories,
            onValueChange = { categories = it },
            label = "Services offered",
            placeholder = "e.g. plumbing, electrical",
            supportingText = "Separate each service with a comma.",
            enabled = !isSaving
        )
        CustomTextField(
            value = yearsExperience,
            onValueChange = { yearsExperience = it.filter(Char::isDigit) },
            label = "Years of experience",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            enabled = !isSaving
        )
        CustomTextField(
            value = serviceArea,
            onValueChange = { serviceArea = it },
            label = "Service area",
            placeholder = "City, neighborhood, or region",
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

        Text("Public profile preview", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    parsedCategories.isEmpty() -> "Add at least one service you provide."
                    serviceArea.isBlank() -> "Enter your service area."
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
                                serviceCategoryIds = parsedCategories,
                                yearsExperience = yearsExperience.toInt(),
                                serviceArea = serviceArea,
                                newPhotoUri = currentPhotoUri
                            )
                            profile = savedProfile
                            categories = savedProfile.serviceCategoryIds.joinToString(", ")
                            serviceArea = savedProfile.serviceArea.orEmpty()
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

        if (profile?.isComplete == true || feedback?.second == FeedbackType.SUCCESS) {
            CustomOutlinedButton(
                text = "Back to MuyaNet",
                onClick = onHome,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )
        }
        CustomOutlinedButton(
            text = "Sign out",
            onClick = onSignOut,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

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
