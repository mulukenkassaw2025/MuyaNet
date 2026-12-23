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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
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
    val couldNotLoadPortfolio = stringResource(R.string.could_not_load_portfolio)
    val couldNotDeleteImage = stringResource(R.string.could_not_delete_image)
    val imageDeletedMessage = stringResource(R.string.portfolio_image_deleted)

    suspend fun reloadPortfolio() {
        isLoading = true
        loadError = null
        try {
            images = repository.loadPortfolioImages(user)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: couldNotLoadPortfolio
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
                    feedback = context.getString(R.string.portfolio_image_uploaded) to
                        FeedbackType.SUCCESS
                    reloadPortfolio()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    feedback = (error.message
                        ?: context.getString(R.string.could_not_upload_image)) to
                        FeedbackType.ERROR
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
                    text = stringResource(R.string.portfolio),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary
                )
                Text(
                    text = stringResource(R.string.portfolio_subtitle),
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
                    contentDescription = stringResource(R.string.refresh_portfolio)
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
                    text = stringResource(R.string.showcase_craftsmanship),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.upload_project_photos),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CustomButton(
                    text = stringResource(R.string.add_portfolio_photo),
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
                                text = stringResource(R.string.uploading_photo),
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
                isLoading -> LoadingIndicator(
                    message = stringResource(R.string.loading_portfolio)
                )
                loadError != null -> ErrorStateView(
                    message = loadError!!,
                    onRetry = { scope.launch { reloadPortfolio() } },
                    retryEnabled = !isUploading
                )
                images.isEmpty() -> EmptyStateView(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = stringResource(R.string.portfolio_empty),
                    message = stringResource(R.string.add_photos_to_build_trust),
                    actionLabel = stringResource(R.string.upload_first_photo),
                    onAction = { if (!isUploading) imagePicker.launch("image/*") }
                )
                else -> {
                    SectionHeader(
                        title = stringResource(R.string.uploaded_photos),
                        subtitle = if (images.size == 1) {
                            stringResource(R.string.photos_visible_one)
                        } else {
                            stringResource(R.string.photos_visible_count, images.size)
                        }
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
                    text = stringResource(R.string.sign_out),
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
            title = stringResource(R.string.delete_portfolio_photo),
            message = stringResource(R.string.delete_portfolio_photo_message),
            confirmText = stringResource(R.string.delete),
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
                        feedback = imageDeletedMessage to FeedbackType.SUCCESS
                        reloadPortfolio()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        imagePendingDeletion = null
                        feedback = (error.message ?: couldNotDeleteImage) to FeedbackType.ERROR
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
private fun PortfolioImageCard(
    image: TechnicianPortfolioImage,
    enabled: Boolean,
    onPreview: () -> Unit,
    onDelete: () -> Unit
) {
    MuyaNetCard(contentPadding = 12.dp) {
        PortfolioImagePreview(
            downloadUrl = image.downloadUrl,
            contentDescription = stringResource(R.string.portfolio_image_content_description),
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
                text = stringResource(R.string.delete),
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
