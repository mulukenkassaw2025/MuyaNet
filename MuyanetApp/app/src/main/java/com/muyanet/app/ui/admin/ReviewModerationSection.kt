package com.muyanet.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.ReviewModerationStatus
import com.muyanet.app.data.model.TechnicianReview
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.FeedbackMessage
import com.muyanet.app.ui.components.FeedbackType
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.components.MuyaNetCard
import com.muyanet.app.ui.components.SectionHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun ReviewModerationSection(
    user: User,
    repository: TechnicianRepository,
    modifier: Modifier = Modifier
) {
    var pendingReviews by remember(user.uid) { mutableStateOf(emptyList<TechnicianReview>()) }
    var isLoading by remember(user.uid) { mutableStateOf(true) }
    var loadingError by remember(user.uid) { mutableStateOf<String?>(null) }
    var actionMessage by remember(user.uid) { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    var processingReviewId by remember(user.uid) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val approvedMessage = stringResource(R.string.review_approved_published)
    val rejectedMessage = stringResource(R.string.review_rejected)

    suspend fun loadQueue() {
        isLoading = true
        loadingError = null
        try {
            pendingReviews = repository.loadPendingReviews(user)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadingError = error.message ?: "Could not load pending reviews."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        loadQueue()
    }

    suspend fun moderate(review: TechnicianReview, decision: ReviewModerationStatus) {
        processingReviewId = review.reviewId
        actionMessage = null
        try {
            repository.moderateCustomerReview(user, review, decision)
            pendingReviews = pendingReviews.filterNot { it.reviewId == review.reviewId }
            actionMessage = (
                if (decision == ReviewModerationStatus.APPROVED) {
                    approvedMessage
                } else {
                    rejectedMessage
                }
                ) to FeedbackType.SUCCESS
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            actionMessage = (error.message ?: "Could not update this review.") to
                FeedbackType.ERROR
        } finally {
            processingReviewId = null
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = stringResource(R.string.review_moderation),
            subtitle = stringResource(R.string.review_moderation_subtitle),
            actionText = if (isLoading) null else stringResource(R.string.refresh),
            onActionClick = { scope.launch { loadQueue() } }
        )
        actionMessage?.let { (message, type) ->
            FeedbackMessage(message = message, type = type)
        }
        when {
            isLoading -> LoadingIndicator(
                message = stringResource(R.string.loading_reviews_for_moderation)
            )
            loadingError != null -> FeedbackMessage(
                message = loadingError!!,
                type = FeedbackType.ERROR
            )
            pendingReviews.isEmpty() -> EmptyStateView(
                title = stringResource(R.string.no_reviews_to_moderate),
                message = stringResource(R.string.new_reviews_appear_here),
                icon = Icons.Rounded.Star
            )
            else -> pendingReviews.forEach { review ->
                PendingReviewCard(
                    review = review,
                    isProcessing = processingReviewId == review.reviewId,
                    actionsEnabled = processingReviewId == null,
                    onApprove = {
                        scope.launch { moderate(review, ReviewModerationStatus.APPROVED) }
                    },
                    onReject = {
                        scope.launch { moderate(review, ReviewModerationStatus.REJECTED) }
                    }
                )
            }
        }
    }
}

@Composable
private fun PendingReviewCard(
    review: TechnicianReview,
    isProcessing: Boolean,
    actionsEnabled: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    MuyaNetCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.customer_uid_format, review.customerUid),
                style = MaterialTheme.typography.titleSmall
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = "${review.rating} / 5",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Text(
            text = stringResource(R.string.technician_uid_format, review.technicianUid),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(review.createdAtMillis)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = review.comment ?: stringResource(R.string.no_written_feedback),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CustomOutlinedButton(
                text = if (isProcessing) {
                    stringResource(R.string.working)
                } else {
                    stringResource(R.string.reject)
                },
                onClick = onReject,
                enabled = actionsEnabled,
                isDestructive = true,
                modifier = Modifier.weight(1f)
            )
            CustomButton(
                text = if (isProcessing) {
                    stringResource(R.string.working)
                } else {
                    stringResource(R.string.approve)
                },
                onClick = onApprove,
                enabled = actionsEnabled,
                loading = isProcessing,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
