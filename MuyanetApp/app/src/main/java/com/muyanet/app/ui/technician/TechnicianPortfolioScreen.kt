package com.muyanet.app.ui.technician

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import com.muyanet.app.data.model.TechnicianPortfolioImage
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.detectPortfolioImageContentType
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.PortfolioImagePreview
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
    onSignOut: () -> Unit
) {
    var images by remember(user.uid) { mutableStateOf(emptyList<TechnicianPortfolioImage>()) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    var imagePendingDeletion by remember { mutableStateOf<TechnicianPortfolioImage?>(null) }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Your portfolio", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Show customers examples of your previous work. JPEG, PNG, and WebP images up to 5 MB are supported.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CustomOutlinedButton(
            text = "Add portfolio image",
            onClick = { imagePicker.launch("image/*") },
            enabled = !isUploading,
            modifier = Modifier.fillMaxWidth()
        )
        if (isUploading) {
            Text("Uploading image: $uploadProgress%")
            LinearProgressIndicator(
                progress = { uploadProgress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }
        feedback?.let { (message, type) ->
            FeedbackMessage(message = message, type = type)
        }
        when {
            isLoading -> LoadingIndicator(message = "Loading portfolio…")
            loadError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackMessage(loadError!!, FeedbackType.ERROR)
                CustomOutlinedButton(
                    text = "Try again",
                    onClick = { scope.launch { reloadPortfolio() } },
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            images.isEmpty() -> Text(
                "Your portfolio is empty. Add an image to get started.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> images.forEach { image ->
                PortfolioImageCard(
                    image = image,
                    enabled = !isUploading,
                    onDelete = { imagePendingDeletion = image }
                )
            }
        }
        CustomOutlinedButton(
            text = "Back to MuyaNet",
            onClick = onHome,
            enabled = !isUploading,
            modifier = Modifier.fillMaxWidth()
        )
        CustomOutlinedButton(
            text = "Sign out",
            onClick = onSignOut,
            enabled = !isUploading,
            modifier = Modifier.fillMaxWidth()
        )
    }

    imagePendingDeletion?.let { image ->
        AlertDialog(
            onDismissRequest = { imagePendingDeletion = null },
            title = { Text("Delete portfolio image?") },
            text = { Text("This image will be removed from your public portfolio.") },
            confirmButton = {
                TextButton(
                    enabled = !isUploading,
                    onClick = {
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
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUploading,
                    onClick = { imagePendingDeletion = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PortfolioImageCard(
    image: TechnicianPortfolioImage,
    enabled: Boolean,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PortfolioImagePreview(
                downloadUrl = image.downloadUrl,
                contentDescription = "Portfolio image",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(vertical = 4.dp)
            )
            Text(
                "${image.contentType.removePrefix("image/").uppercase()} · " +
                    "${(image.sizeBytes + 1023) / 1024} KB"
            )
            CustomOutlinedButton(
                text = "Delete image",
                onClick = onDelete,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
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
