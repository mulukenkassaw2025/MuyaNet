package com.muyanet.app.ui.admin

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.AdminVerificationSubmission
import com.muyanet.app.data.model.MAX_VERIFICATION_REJECTION_REASON_LENGTH
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.model.VerificationDocumentMetadata
import com.muyanet.app.data.model.VerificationStatus
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.MuyaNetTopBar
import com.muyanet.app.ui.components.SectionHeader
import com.muyanet.app.ui.components.StatusBadge
import com.muyanet.app.ui.components.badgeTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private sealed interface AdminVerificationQueueState {
    data object Loading : AdminVerificationQueueState
    data class Content(
        val submissions: List<AdminVerificationSubmission>,
        val error: String? = null
    ) : AdminVerificationQueueState
    data class Error(val message: String) : AdminVerificationQueueState
}

@Composable
fun AdminTechnicianVerificationScreen(
    adminUser: User,
    repository: TechnicianRepository,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (adminUser.role != UserRole.ADMIN || adminUser.accountStatus != AccountStatus.ACTIVE) {
        EmptyStateView(
            icon = Icons.Outlined.Person,
            title = "Administrator access required",
            message = "Sign in with an active administrator account to review verifications.",
            actionLabel = "Sign out",
            onAction = onSignOut,
            modifier = modifier
        )
        return
    }

    var queueState by remember(adminUser.uid) {
        mutableStateOf<AdminVerificationQueueState>(AdminVerificationQueueState.Loading)
    }
    var selectedSubmission by remember(adminUser.uid) {
        mutableStateOf<AdminVerificationSubmission?>(null)
    }
    var statusFilter by remember(adminUser.uid) {
        mutableStateOf<VerificationStatus?>(VerificationStatus.PENDING)
    }
    var isRefreshing by remember(adminUser.uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun loadSubmissions() {
        val previousContent = queueState as? AdminVerificationQueueState.Content
        isRefreshing = true
        queueState = previousContent?.copy(error = null) ?: AdminVerificationQueueState.Loading
        try {
            queueState = AdminVerificationQueueState.Content(
                repository.loadAdminVerificationSubmissions(adminUser)
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val message = error.message ?: "Could not load technician verification submissions."
            queueState = previousContent?.copy(error = message)
                ?: AdminVerificationQueueState.Error(message)
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(adminUser.uid) {
        loadSubmissions()
    }

    val content = queueState as? AdminVerificationQueueState.Content
    val visibleSubmissions = content?.submissions.orEmpty().filter { submission ->
        statusFilter == null || submission.request.status == statusFilter
    }

    selectedSubmission?.let { submission ->
        AdminVerificationDetailsScreen(
            adminUser = adminUser,
            submission = submission,
            repository = repository,
            onNavigateBack = { selectedSubmission = null },
            onSignOut = onSignOut,
            onSubmissionUpdated = { updated ->
                selectedSubmission = updated
                val currentContent = queueState as? AdminVerificationQueueState.Content
                if (currentContent != null) {
                    queueState = currentContent.copy(
                        submissions = currentContent.submissions.map { item ->
                            if (item.request.requestId == updated.request.requestId) {
                                updated
                            } else {
                                item
                            }
                        }
                    )
                }
            }
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MuyaNetTopBar(
                title = "Technician verification",
                subtitle = "Review submitted documents",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = { scope.launch { loadSubmissions() } },
                        enabled = !isRefreshing
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh verification submissions"
                        )
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Verification submissions",
                    subtitle = "Review technician identity and professional documents."
                )
            }
            item {
                VerificationStatusFilter(
                    selectedStatus = statusFilter,
                    onStatusSelected = { statusFilter = it }
                )
            }
            when (val state = queueState) {
                AdminVerificationQueueState.Loading -> item {
                    LoadingIndicator(message = "Loading verification submissions…")
                }
                is AdminVerificationQueueState.Error -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeedbackMessage(message = state.message, type = FeedbackType.ERROR)
                        CustomOutlinedButton(
                            text = "Try again",
                            onClick = { scope.launch { loadSubmissions() } },
                            fullWidth = true
                        )
                    }
                }
                is AdminVerificationQueueState.Content -> {
                    state.error?.let { message ->
                        item { FeedbackMessage(message = message, type = FeedbackType.ERROR) }
                    }
                    item {
                        Text(
                            text = "${visibleSubmissions.size} submission${if (visibleSubmissions.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (visibleSubmissions.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.Description,
                                title = if (state.submissions.isEmpty()) {
                                    "No verification submissions"
                                } else {
                                    "No submissions in this status"
                                },
                                message = if (statusFilter == VerificationStatus.PENDING) {
                                    "Technician submissions awaiting review will appear here."
                                } else {
                                    "Choose another status to see more verification submissions."
                                }
                            )
                        }
                    } else {
                        items(
                            items = visibleSubmissions,
                            key = { it.request.requestId }
                        ) { submission ->
                            VerificationSubmissionCard(
                                submission = submission,
                                onClick = { selectedSubmission = submission }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerificationStatusFilter(
    selectedStatus: VerificationStatus?,
    onStatusSelected: (VerificationStatus?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        TextButton(onClick = { expanded = true }) {
            Text("Status: ${selectedStatus?.displayName ?: "All"}")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("All statuses") },
                onClick = {
                    onStatusSelected(null)
                    expanded = false
                }
            )
            VerificationStatus.entries.forEach { status ->
                DropdownMenuItem(
                    text = { Text(status.displayName) },
                    onClick = {
                        onStatusSelected(status)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun VerificationSubmissionCard(
    submission: AdminVerificationSubmission,
    onClick: () -> Unit
) {
    val request = submission.request
    MuyaNetCard(contentPadding = 14.dp, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = submission.technician.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = request.verificationType.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(text = request.status.displayName, tone = request.status.badgeTone())
        }
        Text(
            text = "${request.documents.size} document${if (request.documents.size == 1) "" else "s"} · Submitted ${formatDate(request.submittedAtMillis)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AdminVerificationDetailsScreen(
    adminUser: User,
    submission: AdminVerificationSubmission,
    repository: TechnicianRepository,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    onSubmissionUpdated: (AdminVerificationSubmission) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rejectionReason by remember(submission.request.requestId) { mutableStateOf("") }
    var showRejectDialog by remember(submission.request.requestId) { mutableStateOf(false) }
    var isReviewing by remember(submission.request.requestId) { mutableStateOf(false) }
    var openingStoragePath by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    val request = submission.request
    val profile = submission.profile

    suspend fun review(decision: VerificationStatus, reason: String? = null) {
        isReviewing = true
        feedback = null
        try {
            val updatedRequest = repository.reviewAdminVerificationSubmission(
                adminUser = adminUser,
                requestId = request.requestId,
                decision = decision,
                rejectionReason = reason
            )
            onSubmissionUpdated(submission.copy(request = updatedRequest))
            feedback = (
                if (decision == VerificationStatus.APPROVED) {
                    "Verification approved."
                } else {
                    "Verification rejected and feedback saved."
                }
                ) to FeedbackType.SUCCESS
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            feedback = (
                error.message ?: "Could not update verification status."
                ) to FeedbackType.ERROR
        } finally {
            isReviewing = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            MuyaNetTopBar(
                title = "Verification details",
                subtitle = submission.technician.displayName,
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Technician information",
                    subtitle = "Review the account and professional profile before deciding."
                )
            }
            item {
                MuyaNetCard {
                    VerificationDetailRow("Name", submission.technician.displayName)
                    VerificationDetailRow(
                        "Email",
                        submission.technician.email?.takeIf(String::isNotBlank)
                            ?: "Not available"
                    )
                    VerificationDetailRow(
                        "Phone",
                        submission.technician.phoneNumber?.takeIf(String::isNotBlank)
                            ?: "Not provided"
                    )
                    VerificationDetailRow(
                        "Account status",
                        submission.technician.accountStatus.displayLabel()
                    )
                    VerificationDetailRow(
                        "Service area",
                        listOfNotNull(
                            profile?.serviceArea?.city?.takeIf(String::isNotBlank),
                            profile?.serviceArea?.kebele?.takeIf(String::isNotBlank)
                        ).joinToString(", ").ifBlank { "Not provided" }
                    )
                    VerificationDetailRow(
                        "Services",
                        profile?.serviceCategoryIds?.joinToString().orEmpty()
                            .ifBlank { "Not provided" }
                    )
                    VerificationDetailRow(
                        "Skills",
                        profile?.skills?.joinToString().orEmpty()
                            .ifBlank { "Not provided" }
                    )
                    VerificationDetailRow(
                        "Experience",
                        profile?.yearsExperience?.let { "$it years" } ?: "Not provided"
                    )
                }
            }
            item {
                SectionHeader(
                    title = request.verificationType.displayName,
                    subtitle = "Submitted ${formatDate(request.submittedAtMillis)}"
                )
            }
            item {
                MuyaNetCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Current verification status",
                            style = MaterialTheme.typography.titleSmall
                        )
                        StatusBadge(
                            text = request.status.displayName,
                            tone = request.status.badgeTone()
                        )
                    }
                    request.rejectionReason?.let { reason ->
                        VerificationDetailRow("Previous review reason", reason)
                    }
                    request.reviewedAtMillis?.let { reviewedAt ->
                        VerificationDetailRow("Reviewed", formatDate(reviewedAt))
                    }
                    request.reviewedByUid?.let { reviewer ->
                        VerificationDetailRow("Reviewed by", reviewer)
                    }
                }
            }
            item {
                SectionHeader(
                    title = "Submitted documents",
                    subtitle = "Document links are private and available for a limited time."
                )
            }
            items(request.documents, key = VerificationDocumentMetadata::storagePath) { document ->
                MuyaNetCard(contentPadding = 14.dp) {
                    Text(
                        text = document.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${document.contentType} · ${document.sizeBytes / 1024} KB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CustomOutlinedButton(
                        text = if (openingStoragePath == document.storagePath) {
                            "Opening…"
                        } else {
                            "Open document"
                        },
                        onClick = {
                            scope.launch {
                                openingStoragePath = document.storagePath
                                feedback = null
                                try {
                                    val signedUrl =
                                        repository.loadSignedVerificationDocumentUrl(
                                            adminUser = adminUser,
                                            requestId = request.requestId,
                                            storagePath = document.storagePath
                                        )
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(signedUrl))
                                    )
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: ActivityNotFoundException) {
                                    feedback = (
                                        "No compatible app is available to open this document."
                                        ) to FeedbackType.ERROR
                                } catch (error: Exception) {
                                    feedback = (
                                        error.message ?: "Could not open this verification document."
                                        ) to FeedbackType.ERROR
                                } finally {
                                    openingStoragePath = null
                                }
                            }
                        },
                        enabled = openingStoragePath == null,
                        leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        fullWidth = true
                    )
                }
            }
            feedback?.let { (message, type) ->
                item { FeedbackMessage(message = message, type = type) }
            }
            if (request.status == VerificationStatus.PENDING) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CustomOutlinedButton(
                            text = if (isReviewing) "Working…" else "Reject",
                            onClick = { showRejectDialog = true },
                            enabled = !isReviewing && openingStoragePath == null,
                            isDestructive = true,
                            modifier = Modifier.weight(1f)
                        )
                        CustomButton(
                            text = if (isReviewing) "Working…" else "Approve",
                            onClick = {
                                scope.launch { review(VerificationStatus.APPROVED) }
                            },
                            enabled = !isReviewing && openingStoragePath == null,
                            loading = isReviewing,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isReviewing) showRejectDialog = false
            },
            title = { Text("Reject verification") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide a reason so the technician knows what to correct.")
                    OutlinedTextField(
                        value = rejectionReason,
                        onValueChange = {
                            rejectionReason = it.take(MAX_VERIFICATION_REJECTION_REASON_LENGTH)
                        },
                        label = { Text("Rejection reason") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp)
                    )
                    Text(
                        text = "${rejectionReason.length}/$MAX_VERIFICATION_REJECTION_REASON_LENGTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isReviewing && rejectionReason.isNotBlank(),
                    onClick = {
                        showRejectDialog = false
                        scope.launch {
                            review(
                                decision = VerificationStatus.REJECTED,
                                reason = rejectionReason
                            )
                        }
                    }
                ) {
                    Text(if (isReviewing) "Submitting…" else "Reject submission")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isReviewing,
                    onClick = { showRejectDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun VerificationDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun AccountStatus.displayLabel(): String = when (this) {
    AccountStatus.PENDING -> "Pending"
    AccountStatus.ACTIVE -> "Active"
    AccountStatus.SUSPENDED -> "Suspended"
    AccountStatus.DEACTIVATED -> "Deactivated"
}

private fun formatDate(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(timestamp))
