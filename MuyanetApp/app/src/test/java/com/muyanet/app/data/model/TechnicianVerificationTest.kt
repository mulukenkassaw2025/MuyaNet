package com.muyanet.app.ui.technician

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.MAX_VERIFICATION_DOCUMENTS
import com.muyanet.app.data.model.MAX_VERIFICATION_DOCUMENT_SIZE_BYTES
import com.muyanet.app.data.model.TechnicianVerificationRequest
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.VerificationStatus
import com.muyanet.app.data.model.VerificationType
import com.muyanet.app.data.model.detectVerificationDocumentContentType
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.data.repository.VerificationDocumentUpload
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private val VERIFICATION_MIME_TYPES = arrayOf(
    "application/pdf",
    "image/jpeg",
    "image/png",
    "image/webp"
)

@Composable
fun TechnicianVerificationScreen(
    user: User,
    repository: TechnicianRepository,
    onHome: () -> Unit,
    onSignOut: () -> Unit
) {
    var requests by remember(user.uid) {
        mutableStateOf(emptyList<TechnicianVerificationRequest>())
    }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var identityUris by remember(user.uid) { mutableStateOf(emptyList<Uri>()) }
    var professionalUris by remember(user.uid) { mutableStateOf(emptyList<Uri>()) }
    var identitySelectionError by remember { mutableStateOf<String?>(null) }
    var professionalSelectionError by remember { mutableStateOf<String?>(null) }
    var submittingType by remember { mutableStateOf<VerificationType?>(null) }
    var uploadProgress by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    suspend fun reloadRequests() {
        isLoading = true
        loadError = null
        try {
            requests = repository.loadVerificationRequests(user)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load verification status."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        reloadRequests()
    }

    fun acceptSelection(
        uris: List<Uri>,
        type: VerificationType
    ) {
        if (uris.isEmpty()) return
        val error = when {
            uris.size > MAX_VERIFICATION_DOCUMENTS ->
                "Select no more than $MAX_VERIFICATION_DOCUMENTS documents per submission."
            else -> null
        }
        when (type) {
            VerificationType.IDENTITY -> {
                identitySelectionError = error
                if (error == null) identityUris = uris
            }
            VerificationType.PROFESSIONAL -> {
                professionalSelectionError = error
                if (error == null) professionalUris = uris
            }
        }
        if (error != null) {
            feedback = error to FeedbackType.ERROR
        } else {
            feedback = null
        }
    }

    val identityPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> acceptSelection(uris, VerificationType.IDENTITY) }
    val professionalPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> acceptSelection(uris, VerificationType.PROFESSIONAL) }

    fun submitDocuments(type: VerificationType, selectedUris: List<Uri>) {
        scope.launch {
            submittingType = type
            uploadProgress = 0
            feedback = null
            try {
                val documents = withContext(Dispatchers.IO) {
                    selectedUris.map { uri -> inspectVerificationDocument(context, uri) }
                }
                repository.submitVerificationRequest(
                    user = user,
                    type = type,
                    documents = documents,
                    onProgress = { uploadProgress = it }
                )
                when (type) {
                    VerificationType.IDENTITY -> identityUris = emptyList()
                    VerificationType.PROFESSIONAL -> professionalUris = emptyList()
                }
                feedback = "${type.displayName} documents submitted for review." to
                        FeedbackType.SUCCESS
                reloadRequests()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                feedback = (error.message
                    ?: "Could not submit these documents. Please try again.") to FeedbackType.ERROR
                reloadRequests()
            } finally {
                submittingType = null
            }
        }
    }

    val identityRequests = requests.filter { it.verificationType == VerificationType.IDENTITY }
    val professionalRequests =
        requests.filter { it.verificationType == VerificationType.PROFESSIONAL }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Technician verification", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Submit identity and professional documents for administrative review. " +
                    "Submitted files are private and visible only to you and authorized administrators.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (submittingType != null) {
            Text("Uploading documents: $uploadProgress%")
            LinearProgressIndicator(
                progress = { uploadProgress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }
        feedback?.let { (message, type) ->
            FeedbackMessage(message = message, type = type)
        }
        when {
            isLoading -> LoadingIndicator(message = "Loading verification requests…")
            loadError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackMessage(loadError!!, FeedbackType.ERROR)
                CustomOutlinedButton(
                    text = "Try again",
                    onClick = { scope.launch { reloadRequests() } },
                    enabled = submittingType == null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> {
                VerificationSubmissionSection(
                    type = VerificationType.IDENTITY,
                    requests = identityRequests,
                    selectedCount = identityUris.size,
                    selectionError = identitySelectionError,
                    isSubmitting = submittingType == VerificationType.IDENTITY,
                    enabled = submittingType == null,
                    onChoose = { identityPicker.launch(VERIFICATION_MIME_TYPES) },
                    onSubmit = { submitDocuments(VerificationType.IDENTITY, identityUris) }
                )
                VerificationSubmissionSection(
                    type = VerificationType.PROFESSIONAL,
                    requests = professionalRequests,
                    selectedCount = professionalUris.size,
                    selectionError = professionalSelectionError,
                    isSubmitting = submittingType == VerificationType.PROFESSIONAL,
                    enabled = submittingType == null,
                    onChoose = { professionalPicker.launch(VERIFICATION_MIME_TYPES) },
                    onSubmit = {
                        submitDocuments(VerificationType.PROFESSIONAL, professionalUris)
                    }
                )
            }
        }
        CustomOutlinedButton(
            text = "Back to MuyaNet",
            onClick = onHome,
            enabled = submittingType == null,
            modifier = Modifier.fillMaxWidth()
        )
        CustomOutlinedButton(
            text = "Sign out",
            onClick = onSignOut,
            enabled = submittingType == null,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun VerificationSubmissionSection(
    type: VerificationType,
    requests: List<TechnicianVerificationRequest>,
    selectedCount: Int,
    selectionError: String?,
    isSubmitting: Boolean,
    enabled: Boolean,
    onChoose: () -> Unit,
    onSubmit: () -> Unit
) {
    val latest = requests.firstOrNull()
    val canSubmit = latest?.status != VerificationStatus.PENDING &&
            latest?.status != VerificationStatus.APPROVED

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(type.displayName, style = MaterialTheme.typography.titleLarge)
            Text(
                if (type == VerificationType.IDENTITY) {
                    "Upload a clear government-issued identity document."
                } else {
                    "Upload certificates, licenses, or other relevant qualification documents."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Status: ${latest?.status?.displayName ?: "Not submitted"}")
            if (latest?.status == VerificationStatus.PENDING) {
                Text("Your latest submission is awaiting administrative review.")
            }
            if (latest?.status == VerificationStatus.APPROVED) {
                Text("Your verification has been approved.")
            }
            requests.filter { it.status == VerificationStatus.REJECTED }.forEach { rejected ->
                Text(
                    "Administrator feedback: ${
                        rejected.rejectionReason?.takeIf(String::isNotBlank)
                            ?: "Please submit corrected documents."
                    }",
                    color = MaterialTheme.colorScheme.error
                )
            }
            latest?.let { request ->
                Text(
                    "Latest submission: ${
                        request.documents.joinToString { it.fileName }
                    }",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (canSubmit) {
                CustomOutlinedButton(
                    text = "Choose documents",
                    onClick = onChoose,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (selectedCount == 0) {
                        "No documents selected."
                    } else {
                        "$selectedCount document(s) selected."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                selectionError?.let { FeedbackMessage(it, FeedbackType.ERROR) }
                CustomOutlinedButton(
                    text = if (latest?.status == VerificationStatus.REJECTED) {
                        "Resubmit for review"
                    } else {
                        "Submit for review"
                    },
                    onClick = onSubmit,
                    enabled = enabled && !isSubmitting && selectedCount > 0,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun inspectVerificationDocument(
    context: Context,
    uri: Uri
): VerificationDocumentUpload {
    val declaredContentType = context.contentResolver.getType(uri)?.lowercase()
    val header = ByteArray(12)
    var headerBytes = 0
    var sizeBytes = 0L
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IOException("The selected document could not be opened.")
    input.use { stream ->
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val bytesRead = stream.read(buffer)
            if (bytesRead < 0) break
            if (bytesRead == 0) continue
            sizeBytes += bytesRead
            if (sizeBytes > MAX_VERIFICATION_DOCUMENT_SIZE_BYTES) {
                throw IllegalArgumentException("Each document must be no larger than 10 MB.")
            }
            val bytesToCopy = minOf(bytesRead, header.size - headerBytes)
            if (bytesToCopy > 0) {
                System.arraycopy(buffer, 0, header, headerBytes, bytesToCopy)
                headerBytes += bytesToCopy
            }
        }
    }
    if (sizeBytes == 0L) {
        throw IllegalArgumentException("The selected document is empty.")
    }
    val detectedContentType = detectVerificationDocumentContentType(header)
        ?: throw IllegalArgumentException("Choose a PDF, JPEG, PNG, or WebP document.")
    if (declaredContentType != null &&
        declaredContentType != "application/octet-stream" &&
        declaredContentType != detectedContentType
    ) {
        throw IllegalArgumentException("The selected file type does not match its document data.")
    }
    return VerificationDocumentUpload(
        uri = uri,
        fileName = displayName(context, uri),
        contentType = detectedContentType,
        sizeBytes = sizeBytes
    )
}

private fun displayName(context: Context, uri: Uri): String {
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getString(0)?.takeIf(String::isNotBlank)?.let { return it }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        ?: "verification-document"
}
