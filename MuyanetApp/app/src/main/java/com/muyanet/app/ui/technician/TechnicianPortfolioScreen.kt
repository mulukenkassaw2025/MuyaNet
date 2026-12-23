package com.muyanet.app.ui.technician

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import com.muyanet.app.data.model.TechnicianPortfolioImage
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.detectPortfolioImageContentType
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.BadgeTone
import com.muyanet.app.ui.components.ConfirmationDialog
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.ErrorStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.PortfolioImageLightboxDialog
import com.muyanet.app.ui.components.PortfolioImagePreview
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.theme.BrandPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun TechnicianPortfolioScreen(
    user: User,
    repository: TechnicianRepository,
    onHome: () -> Unit,
    onSignOut: () -> Unit,
    embeddedInBottomNav: Boolean = false
) {
    var images by remember(user.uid) { mutableStateOf(emptyList<TechnicianPortfolioImage>()) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    var imagePendingDeletion by remember { mutableStateOf<TechnicianPortfolioImage?>(null) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    suspend fun reloadPortfolio() {
        isLoading = true
        loadError = null
        try {
            images = repository.loadPortfolioImages(user)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load your portfolio."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        reloadPortfolio()
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isUploading = true
                uploadProgress = 0
                feedback = null
                try {
                    val details = withContext(Dispatchers.IO) {
                        inspectPortfolioImage(context, uri)
                    }
                    repository.uploadPortfolioImage(
                        user = user,
                        uri = uri,
                        contentType = details.contentType,
                        sizeBytes = details.sizeBytes,
                        onProgress = { uploadProgress = it }
                    )
                    feedback = "Portfolio image uploaded." to FeedbackType.SUCCESS
                    reloadPortfolio()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    feedback = (error.message
                        ?: "Could not upload this image. Please try again.") to FeedbackType.ERROR
                } finally {
                    isUploading = false
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Brand header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Portfolio",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary
                )
                Text(
                    text = "Showcase your work to customers",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { scope.launch { reloadPortfolio() } },
                enabled = !isLoading && !isUploading
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh portfolio"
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MuyaNetCard {
                Text(
                    text = "Showcase your craftsmanship",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Upload clear photos of completed projects so customers can see the quality of your work.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CustomButton(
                    text = "Add portfolio photo",
                    leadingIcon = Icons.Rounded.AddPhotoAlternate,
                    onClick = { imagePicker.launch("image/*") },
                    enabled = !isUploading,
                    fullWidth = true
                )
                if (isUploading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Uploading photo…",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "$uploadProgress%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { uploadProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }

            feedback?.let { (message, type) ->
                FeedbackMessage(message = message, type = type)
            }

            when {
                isLoading -> LoadingIndicator(message = "Loading portfolio…")
                loadError != null -> ErrorStateView(
                    message = loadError!!,
                    onRetry = { scope.launch { reloadPortfolio() } },
                    retryEnabled = !isUploading
                )
                images.isEmpty() -> EmptyStateView(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "Your portfolio is empty",
                    message = "Add photos of past installations, repairs, or finished jobs to build trust with customers.",
                    actionLabel = "Upload first photo",
                    onAction = { if (!isUploading) imagePicker.launch("image/*") }
                )
                else -> {
                    SectionHeader(
                        title = "Uploaded photos",
                        subtitle = "${images.size} ${if (images.size == 1) "photo" else "photos"} visible to customers"
                    )
                    images.forEach { image ->
                        PortfolioImageCard(
                            image = image,
                            enabled = !isUploading,
                            onPreview = { previewImageUrl = image.downloadUrl },
                            onDelete = { imagePendingDeletion = image }
                        )
                    }
                }
            }

            if (!embeddedInBottomNav) {
                CustomOutlinedButton(
                    text = "Sign out",
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = { showSignOutDialog = true },
                    enabled = !isUploading,
                    isDestructive = true,
                    fullWidth = true
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }

    previewImageUrl?.let { url ->
        PortfolioImageLightboxDialog(
            downloadUrl = url,
            onDismiss = { previewImageUrl = null }
        )
    }

    imagePendingDeletion?.let { image ->
        ConfirmationDialog(
            title = "Delete portfolio photo?",
            message = "This photo will be permanently removed from your public portfolio.",
            confirmText = "Delete",
            isDestructive = true,
            enabled = !isUploading,
            icon = Icons.Rounded.DeleteOutline,
            onConfirm = {
                scope.launch {
                    isUploading = true
                    feedback = null
                    try {
                        repository.deletePortfolioImage(user, image)
                        imagePendingDeletion = null
                        feedback = "Portfolio image deleted." to FeedbackType.SUCCESS
                        reloadPortfolio()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        imagePendingDeletion = null
                        feedback = (error.message
                            ?: "Could not delete this image. Please try again.") to FeedbackType.ERROR
                    } finally {
                        isUploading = false
                    }
                }
            },
            onDismiss = { imagePendingDeletion = null }
        )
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

@Composable
private fun PortfolioImageCard(
    image: TechnicianPortfolioImage,
    enabled: Boolean,
    onPreview: () -> Unit,
    onDelete: () -> Unit
) {
    MuyaNetCard(contentPadding = 12.dp) {
        PortfolioImagePreview(
            downloadUrl = image.downloadUrl,
            contentDescription = "Portfolio image",
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            onClick = onPreview
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(
                    text = image.contentType.removePrefix("image/").uppercase(),
                    tone = BadgeTone.INFO,
                    showDot = false
                )
                StatusBadge(
                    text = "${(image.sizeBytes + 1023) / 1024} KB",
                    tone = BadgeTone.NEUTRAL,
                    showDot = false
                )
            }
            CustomOutlinedButton(
                text = "Delete",
                leadingIcon = Icons.Rounded.DeleteOutline,
                onClick = onDelete,
                enabled = enabled,
                isDestructive = true
            )
        }
    }
}

private data class PortfolioUploadDetails(
    val contentType: String,
    val sizeBytes: Long
)

private fun inspectPortfolioImage(
    context: Context,
    uri: Uri
): PortfolioUploadDetails {
    val declaredContentType = context.contentResolver.getType(uri)?.lowercase()
    val header = ByteArray(12)
    var headerBytes = 0
    var sizeBytes = 0L
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IOException("The selected image could not be opened.")
    input.use { stream ->
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val bytesRead = stream.read(buffer)
            if (bytesRead < 0) break
            if (bytesRead == 0) continue
            sizeBytes += bytesRead
            if (sizeBytes > MAX_PORTFOLIO_IMAGE_SIZE_BYTES) {
                throw IllegalArgumentException("Images must be 5 MB or smaller.")
            }
            val bytesToCopy = minOf(bytesRead, header.size - headerBytes)
            if (bytesToCopy > 0) {
                System.arraycopy(buffer, 0, header, headerBytes, bytesToCopy)
                headerBytes += bytesToCopy
            }
        }
    }
    if (sizeBytes == 0L) {
        throw IllegalArgumentException("The selected image is empty.")
    }
    val detectedContentType = detectPortfolioImageContentType(header)
        ?: throw IllegalArgumentException("Choose a JPEG, PNG, or WebP image.")
    val normalizedDeclaredType = when (declaredContentType) {
        "image/jpg" -> "image/jpeg"
        else -> declaredContentType
    }
    if (normalizedDeclaredType != null &&
        normalizedDeclaredType != "application/octet-stream" &&
        normalizedDeclaredType != detectedContentType
    ) {
        throw IllegalArgumentException("The selected file type does not match its image data.")
    }
    return PortfolioUploadDetails(detectedContentType, sizeBytes)
}
