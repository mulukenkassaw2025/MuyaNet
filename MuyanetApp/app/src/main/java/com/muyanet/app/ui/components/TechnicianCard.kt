package com.muyanet.app.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muyanet.app.data.model.MAX_REVIEW_COMMENT_LENGTH
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ReviewModerationStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianFeedback
import com.muyanet.app.data.model.TechnicianPortfolioImage
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.TechnicianReview
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.model.normalizePhoneNumber
import com.muyanet.app.data.model.normalizeTelegramUsername
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.theme.StatusNeutral
import com.muyanet.app.ui.theme.StatusSuccess
import com.muyanet.app.ui.theme.StatusWarning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianCard(
    profile: TechnicianProfile,
    categoriesById: Map<String, ServiceCategory>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    feedback: TechnicianFeedback? = null,
    isFavorite: Boolean = false,
    isFavoriteUpdating: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null
) {
    val categoryNames = profile.serviceCategoryIds.mapNotNull { id ->
        categoriesById[id]?.name
    }
    val statusDotColor = profile.availabilityStatus.dotColor()
    val locationText = listOfNotNull(
        profile.serviceArea?.city?.takeIf(String::isNotBlank),
        profile.serviceArea?.kebele?.takeIf(String::isNotBlank)
    ).joinToString(", ")

    MuyaNetCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                displayName = profile.displayName,
                photoUrl = profile.photoUrl,
                size = 56.dp,
                statusDotColor = statusDotColor
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profile.displayName.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(8.dp))
                    StatusBadge(
                        text = profile.availabilityStatus.displayName,
                        tone = profile.availabilityStatus.badgeTone()
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (locationText.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = locationText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    profile.yearsExperience?.let { years ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkHistory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (years == 1) "1 yr exp" else "$years yrs exp",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = StatusWarning,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = feedback?.takeIf { it.reviewCount > 0 }?.let {
                            "${String.format(Locale.ROOT, "%.1f", it.averageRating)} (${it.reviewCount} reviews)"
                        } ?: "No ratings yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (categoryNames.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categoryNames.take(3).forEach { category ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (categoryNames.size > 3) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "+${categoryNames.size - 3} more",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        profile.biography?.takeIf(String::isNotBlank)?.let { bio ->
            Text(
                text = bio,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = profile.skills.take(3).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            onToggleFavorite?.let {
                FavoriteActionButton(
                    isFavorite = isFavorite,
                    isUpdating = isFavoriteUpdating,
                    onClick = it
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Details",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FavoriteActionButton(
    isFavorite: Boolean,
    isUpdating: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = !isUpdating
    ) {
        if (isUpdating) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = if (isFavorite) {
                    Icons.Rounded.Favorite
                } else {
                    Icons.Outlined.FavoriteBorder
                },
                contentDescription = if (isFavorite) {
                    "Remove from favorites"
                } else {
                    "Add to favorites"
                },
                tint = if (isFavorite) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TechnicianDetailBottomSheet(
    user: User,
    profile: TechnicianProfile,
    categoriesById: Map<String, ServiceCategory>,
    repository: TechnicianRepository,
    onDismiss: () -> Unit,
    feedback: TechnicianFeedback? = null,
    onFeedbackChanged: ((TechnicianFeedback) -> Unit)? = null,
    isFavorite: Boolean = false,
    isFavoriteUpdating: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val technicianName = profile.displayName?.takeIf(String::isNotBlank) ?: "Technician"

    var portfolioImages by remember(profile.uid) {
        mutableStateOf(emptyList<TechnicianPortfolioImage>())
    }
    var isPortfolioLoading by remember(profile.uid) { mutableStateOf(true) }
    var portfolioError by remember(profile.uid) { mutableStateOf<String?>(null) }
    var selectedImageUrl by remember { mutableStateOf<String?>(null) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var approvedReviews by remember(profile.uid) {
        mutableStateOf(feedback?.approvedReviews.orEmpty())
    }
    var ownReview by remember(user.uid, profile.uid) { mutableStateOf<TechnicianReview?>(null) }
    var reviewRating by remember(user.uid, profile.uid) { mutableStateOf(0) }
    var reviewComment by remember(user.uid, profile.uid) { mutableStateOf("") }
    var attestedService by remember(user.uid, profile.uid) { mutableStateOf(false) }
    var isReviewLoading by remember(user.uid, profile.uid) { mutableStateOf(true) }
    var reviewLoadError by remember(user.uid, profile.uid) { mutableStateOf<String?>(null) }
    var isReviewSaving by remember { mutableStateOf(false) }
    var reviewMessage by remember { mutableStateOf<Pair<String, FeedbackType>?>(null) }
    var showDeleteReviewDialog by remember { mutableStateOf(false) }
    val displayedFeedback = remember(approvedReviews) {
        TechnicianFeedback.fromReviews(approvedReviews)
    }

    suspend fun loadPortfolio() {
        isPortfolioLoading = true
        portfolioError = null
        try {
            portfolioImages = repository.loadPortfolioImages(user, profile.uid)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            portfolioError = error.message ?: "Could not load portfolio."
        } finally {
            isPortfolioLoading = false
        }
    }

    suspend fun loadCustomerReview() {
        if (user.role != UserRole.CUSTOMER) {
            isReviewLoading = false
            return
        }
        isReviewLoading = true
        reviewLoadError = null
        try {
            val review = repository.loadCustomerReview(user, profile.uid)
            ownReview = review
            reviewRating = review?.rating ?: 0
            reviewComment = review?.comment.orEmpty()
            attestedService = review?.customerAttestedService ?: false
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            reviewLoadError = error.message ?: "Could not load your review."
        } finally {
            isReviewLoading = false
        }
    }

    LaunchedEffect(profile.uid) {
        loadPortfolio()
    }

    LaunchedEffect(user.uid, profile.uid) {
        loadCustomerReview()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    displayName = technicianName,
                    photoUrl = profile.photoUrl,
                    size = 68.dp,
                    statusDotColor = profile.availabilityStatus.dotColor()
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = technicianName,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            text = profile.availabilityStatus.displayName,
                            tone = profile.availabilityStatus.badgeTone()
                        )
                        profile.yearsExperience?.let { years ->
                            StatusBadge(
                                text = if (years == 1) "1 yr experience" else "$years yrs experience",
                                tone = BadgeTone.INFO,
                                showDot = false
                            )
                        } ?: StatusBadge(
                            text = "Experience not listed",
                            tone = BadgeTone.NEUTRAL,
                            showDot = false
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = displayedFeedback.takeIf { it.reviewCount > 0 }?.let {
                                "${String.format(Locale.ROOT, "%.1f", it.averageRating)} (${it.reviewCount} reviews)"
                            } ?: "No ratings yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                onToggleFavorite?.let {
                    FavoriteActionButton(
                        isFavorite = isFavorite,
                        isUpdating = isFavoriteUpdating,
                        onClick = it
                    )
                }
            }

            // Quick contact actions
            val phone = normalizePhoneNumber(profile.phoneNumber)
            val telegram = normalizeTelegramUsername(profile.telegramUsername)
            val hasRawPhone = !profile.phoneNumber.isNullOrBlank()
            val hasRawTelegram = !profile.telegramUsername.isNullOrBlank()
            if (phone != null || telegram != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    phone?.let {
                        CustomButton(
                            text = "Call",
                            onClick = {
                                try {
                                    val dialDigits = it.filter { character ->
                                        character.isDigit() || character == '+'
                                    }
                                    val intent = Intent(
                                        Intent.ACTION_DIAL,
                                        Uri.parse("tel:$dialDigits")
                                    )
                                    context.startActivity(intent)
                                    actionFeedback = null
                                } catch (_: ActivityNotFoundException) {
                                    actionFeedback =
                                        "No phone dialer app is available on this device."
                                }
                            },
                            leadingIcon = Icons.Rounded.Call,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    telegram?.let {
                        CustomTonalButton(
                            text = "Telegram",
                            onClick = {
                                val telegramIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("tg://resolve?domain=$it")
                                )
                                try {
                                    val telegramAppInstalled =
                                        context.packageManager.getLaunchIntentForPackage(
                                            "org.telegram.messenger"
                                        ) != null
                                    if (telegramAppInstalled) {
                                        telegramIntent.setPackage("org.telegram.messenger")
                                        context.startActivity(telegramIntent)
                                        actionFeedback = null
                                    } else {
                                        val webIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://t.me/$it")
                                        )
                                        context.startActivity(webIntent)
                                        actionFeedback =
                                            "Telegram is not installed. Opened the Telegram profile in a browser."
                                    }
                                } catch (_: ActivityNotFoundException) {
                                    val webIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://t.me/$it")
                                    )
                                    try {
                                        context.startActivity(webIntent)
                                        actionFeedback =
                                            "Telegram is not installed. Opened the Telegram profile in a browser."
                                    } catch (_: ActivityNotFoundException) {
                                        actionFeedback =
                                            "Telegram is unavailable on this device and no browser could open the profile."
                                    }
                                }
                            },
                            leadingIcon = Icons.AutoMirrored.Rounded.Send,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Text(
                    text = if (hasRawPhone || hasRawTelegram) {
                        "The listed contact information is invalid or unavailable."
                    } else {
                        "No contact information is listed yet."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (phone == null && hasRawPhone) {
                FeedbackMessage(
                    message = "The technician's phone number is invalid and cannot be called.",
                    type = FeedbackType.INFO
                )
            }
            if (telegram == null && hasRawTelegram) {
                FeedbackMessage(
                    message = "The technician's Telegram username is invalid.",
                    type = FeedbackType.INFO
                )
            }

            actionFeedback?.let {
                FeedbackMessage(message = it, type = FeedbackType.INFO)
            }

            // Key details
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val area = listOfNotNull(
                        profile.serviceArea?.city?.takeIf(String::isNotBlank),
                        profile.serviceArea?.kebele?.takeIf(String::isNotBlank)
                    ).joinToString(", ")
                    InfoRow(
                        icon = Icons.Rounded.LocationOn,
                        label = "Service area",
                        value = area.ifBlank { "Location not provided" }
                    )
                    phone?.let {
                        InfoRow(
                            icon = Icons.Rounded.Call,
                            label = "Phone number",
                            value = it
                        )
                    }
                    telegram?.let {
                        InfoRow(
                            icon = Icons.AutoMirrored.Rounded.Send,
                            label = "Telegram",
                            value = "@$it"
                        )
                    }
                }
            }

            // About
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = profile.biography?.takeIf(String::isNotBlank)
                        ?: "Professional description not provided yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Services & Skills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Services", style = MaterialTheme.typography.titleMedium)
                val activeCategoryNames = profile.serviceCategoryIds.mapNotNull { id ->
                    categoriesById[id]?.name
                }
                if (activeCategoryNames.isEmpty()) {
                    Text(
                        text = "No active service categories listed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeCategoryNames.forEach { name ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 6.dp
                                    )
                                )
                            }
                        }
                    }
                }

                Text(text = "Skills", style = MaterialTheme.typography.titleMedium)
                if (profile.skills.isEmpty()) {
                    Text(
                        text = "No skills listed yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        profile.skills.forEach { skill ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = skill,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 6.dp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Working Hours
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Working hours",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (profile.workingHours.isEmpty()) {
                    Text(
                        text = "Working hours not listed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            profile.workingHours.forEach { schedule ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = schedule.dayOfWeek.name.lowercase()
                                            .replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${schedule.startLocalTime} – ${schedule.endLocalTime}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Portfolio
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Work portfolio",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                when {
                    isPortfolioLoading -> LoadingIndicator(message = "Loading portfolio…")
                    portfolioError != null -> ErrorStateView(
                        message = portfolioError!!,
                        onRetry = { scope.launch { loadPortfolio() } }
                    )
                    portfolioImages.isEmpty() -> Text(
                        text = "This technician has not added portfolio photos yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        portfolioImages.forEach { image ->
                            PortfolioImagePreview(
                                downloadUrl = image.downloadUrl,
                                contentDescription = "Portfolio image by ${profile.displayName}",
                                modifier = Modifier.size(156.dp),
                                onClick = { selectedImageUrl = image.downloadUrl }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Customer reviews",
                    subtitle = displayedFeedback.takeIf { it.reviewCount > 0 }?.let {
                        "${String.format(Locale.ROOT, "%.1f", it.averageRating)} average from ${it.reviewCount} approved " +
                            if (it.reviewCount == 1) "review" else "reviews"
                    } ?: "No approved reviews yet"
                )
                if (displayedFeedback.approvedReviews.isEmpty()) {
                    Text(
                        text = "Approved ratings and feedback will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    displayedFeedback.approvedReviews.forEach { review ->
                        CustomerReviewCard(review)
                    }
                }

                if (user.role == UserRole.CUSTOMER) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = if (ownReview == null) "Share your experience" else "Edit your review",
                        style = MaterialTheme.typography.titleMedium
                    )
                    when {
                        isReviewLoading -> LoadingIndicator(message = "Loading your review…")
                        reviewLoadError != null -> Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FeedbackMessage(
                                message = reviewLoadError!!,
                                type = FeedbackType.ERROR
                            )
                            TextButton(onClick = { scope.launch { loadCustomerReview() } }) {
                                Text("Retry")
                            }
                        }
                    }
                    if (!isReviewLoading) {
                        ownReview?.let { review ->
                            val statusMessage = when (review.moderationStatus) {
                                ReviewModerationStatus.PENDING ->
                                    "Your review is awaiting moderation."
                                ReviewModerationStatus.REJECTED ->
                                    "Your review was not approved. Update it to resubmit for moderation."
                                ReviewModerationStatus.APPROVED ->
                                    "Editing your approved review sends it for moderation again."
                            }
                            FeedbackMessage(message = statusMessage, type = FeedbackType.INFO)
                        }
                        reviewMessage?.let { (message, type) ->
                            FeedbackMessage(message = message, type = type)
                        }
                        if (reviewLoadError == null) {
                            Text(
                                text = "Your rating",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            RatingStars(
                                rating = reviewRating,
                                onRatingSelected = { reviewRating = it }
                            )
                            OutlinedTextField(
                                value = reviewComment,
                                onValueChange = { value ->
                                    if (value.length <= MAX_REVIEW_COMMENT_LENGTH) {
                                        reviewComment = value
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Written feedback (optional)") },
                                supportingText = {
                                    Text("${reviewComment.length}/$MAX_REVIEW_COMMENT_LENGTH")
                                },
                                minLines = 3,
                                maxLines = 5
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                androidx.compose.material3.Checkbox(
                                    checked = attestedService,
                                    onCheckedChange = { attestedService = it },
                                    enabled = !isReviewSaving
                                )
                                Text(
                                    text = "I confirm I received service from this technician.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (reviewRating == 0) {
                                Text(
                                    text = "Choose a rating from 1 to 5 stars.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            CustomButton(
                                text = if (isReviewSaving) "Saving…" else if (ownReview == null) {
                                    "Submit review"
                                } else {
                                    "Update review"
                                },
                                onClick = {
                                    if (reviewRating !in 1..5) {
                                        reviewMessage = "Choose a rating from 1 to 5 stars." to
                                            FeedbackType.ERROR
                                    } else if (!attestedService) {
                                        reviewMessage =
                                            "Confirm that you received service before submitting." to
                                                FeedbackType.ERROR
                                    } else {
                                        scope.launch {
                                            isReviewSaving = true
                                            reviewMessage = null
                                            try {
                                                val saved = repository.saveCustomerReview(
                                                    user = user,
                                                    technicianUid = profile.uid,
                                                    rating = reviewRating,
                                                    comment = reviewComment,
                                                    customerAttestedService = attestedService
                                                )
                                                approvedReviews = approvedReviews.filterNot {
                                                    it.reviewId == saved.reviewId
                                                }
                                                onFeedbackChanged?.invoke(
                                                    TechnicianFeedback.fromReviews(approvedReviews)
                                                )
                                                ownReview = saved
                                                reviewMessage =
                                                    "Review submitted for admin approval." to
                                                        FeedbackType.SUCCESS
                                            } catch (error: CancellationException) {
                                                throw error
                                            } catch (error: Exception) {
                                                reviewMessage = (error.message
                                                    ?: "Could not save your review.") to
                                                    FeedbackType.ERROR
                                            } finally {
                                                isReviewSaving = false
                                            }
                                        }
                                    }
                                },
                                enabled = !isReviewSaving && !isReviewLoading,
                                loading = isReviewSaving,
                                fullWidth = true
                            )
                            ownReview?.let {
                                TextButton(
                                    onClick = { showDeleteReviewDialog = true },
                                    enabled = !isReviewSaving,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text(
                                        text = "Delete my review",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteReviewDialog) {
        ConfirmationDialog(
            title = "Delete your review?",
            message = "Your rating and feedback will be removed from this technician's profile.",
            confirmText = "Delete review",
            isDestructive = true,
            enabled = !isReviewSaving,
            onConfirm = {
                val review = ownReview
                if (review != null) {
                    scope.launch {
                        isReviewSaving = true
                        reviewMessage = null
                        try {
                            repository.deleteCustomerReview(user, review)
                            approvedReviews = approvedReviews.filterNot {
                                it.reviewId == review.reviewId
                            }
                            onFeedbackChanged?.invoke(
                                TechnicianFeedback.fromReviews(approvedReviews)
                            )
                            ownReview = null
                            reviewRating = 0
                            reviewComment = ""
                            attestedService = false
                            reviewMessage = "Your review was deleted." to FeedbackType.SUCCESS
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            reviewMessage = (error.message
                                ?: "Could not delete your review.") to FeedbackType.ERROR
                        } finally {
                            isReviewSaving = false
                            showDeleteReviewDialog = false
                        }
                    }
                } else {
                    showDeleteReviewDialog = false
                }
            },
            onDismiss = { if (!isReviewSaving) showDeleteReviewDialog = false }
        )
    }

    selectedImageUrl?.let { url ->
        PortfolioImageLightboxDialog(
            downloadUrl = url,
            onDismiss = { selectedImageUrl = null }
        )
    }
}

@Composable
private fun CustomerReviewCard(review: TechnicianReview) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Customer",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = DateFormat.getDateInstance(DateFormat.MEDIUM)
                        .format(Date(review.createdAtMillis)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RatingStars(rating = review.rating)
            review.comment?.let { comment ->
                Text(
                    text = comment,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun RatingStars(
    rating: Int,
    onRatingSelected: ((Int) -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        (1..5).forEach { value ->
            val icon = if (value <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder
            if (onRatingSelected == null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = StatusWarning,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                IconButton(
                    onClick = { onRatingSelected(value) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = "$value star${if (value == 1) "" else "s"}",
                        tint = StatusWarning,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PortfolioImageLightboxDialog(
    downloadUrl: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.92f), RoundedCornerShape(20.dp))
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close preview",
                            tint = Color.White
                        )
                    }
                }
                PortfolioImagePreview(
                    downloadUrl = downloadUrl,
                    contentDescription = "Full portfolio image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

private fun AvailabilityStatus.dotColor(): Color = when (this) {
    AvailabilityStatus.AVAILABLE -> StatusSuccess
    AvailabilityStatus.BUSY -> StatusWarning
    AvailabilityStatus.OFF_DUTY -> StatusNeutral
}
