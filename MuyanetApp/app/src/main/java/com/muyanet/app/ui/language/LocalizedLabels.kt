package com.muyanet.app.ui.language

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyanet.app.R
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.AdminActivityType
import com.muyanet.app.data.model.AdminPlatformActivity
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ReviewModerationStatus
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.model.VerificationStatus
import com.muyanet.app.data.model.VerificationType
import com.muyanet.app.data.model.WorkingDay

@Composable
fun AvailabilityStatus.localizedLabel(): String = stringResource(
    when (this) {
        AvailabilityStatus.AVAILABLE -> R.string.available
        AvailabilityStatus.BUSY -> R.string.busy
        AvailabilityStatus.OFF_DUTY -> R.string.off_duty
    }
)

@Composable
fun VerificationType.localizedLabel(): String = stringResource(
    when (this) {
        VerificationType.IDENTITY -> R.string.identity_verification
        VerificationType.PROFESSIONAL -> R.string.professional_qualifications
    }
)

@Composable
fun VerificationStatus.localizedLabel(): String = stringResource(
    when (this) {
        VerificationStatus.PENDING -> R.string.pending_review
        VerificationStatus.APPROVED -> R.string.approved
        VerificationStatus.REJECTED -> R.string.rejected
    }
)

@Composable
fun ReviewModerationStatus.localizedLabel(): String = stringResource(
    when (this) {
        ReviewModerationStatus.PENDING -> R.string.pending
        ReviewModerationStatus.APPROVED -> R.string.approved
        ReviewModerationStatus.REJECTED -> R.string.rejected
    }
)

@Composable
fun UserRole.localizedLabel(): String = stringResource(
    when (this) {
        UserRole.CUSTOMER -> R.string.customer_role
        UserRole.TECHNICIAN -> R.string.technician_role
        UserRole.ADMIN -> R.string.administrator_role
    }
)

@Composable
fun AccountStatus.localizedLabel(): String = stringResource(
    when (this) {
        AccountStatus.PENDING -> R.string.pending
        AccountStatus.ACTIVE -> R.string.active
        AccountStatus.SUSPENDED -> R.string.suspended
        AccountStatus.DEACTIVATED -> R.string.deactivated
    }
)

@Composable
fun WorkingDay.localizedLabel(abbreviated: Boolean = false): String {
    val resourceId = when (this) {
        WorkingDay.MONDAY -> if (abbreviated) R.string.monday_short else R.string.monday
        WorkingDay.TUESDAY -> if (abbreviated) R.string.tuesday_short else R.string.tuesday
        WorkingDay.WEDNESDAY -> if (abbreviated) R.string.wednesday_short else R.string.wednesday
        WorkingDay.THURSDAY -> if (abbreviated) R.string.thursday_short else R.string.thursday
        WorkingDay.FRIDAY -> if (abbreviated) R.string.friday_short else R.string.friday
        WorkingDay.SATURDAY -> if (abbreviated) R.string.saturday_short else R.string.saturday
        WorkingDay.SUNDAY -> if (abbreviated) R.string.sunday_short else R.string.sunday
    }
    return stringResource(resourceId)
}

@Composable
fun AdminPlatformActivity.localizedTitle(): String = when (type) {
    AdminActivityType.ACCOUNT -> stringResource(
        if (title.contains("customer", ignoreCase = true)) {
            R.string.new_customer_account_activity
        } else {
            R.string.new_technician_account_activity
        }
    )
    AdminActivityType.VERIFICATION -> when (title) {
        "Verification submitted" -> stringResource(R.string.verification_submitted_activity)
        "Verification approved" -> stringResource(R.string.verification_approved_activity)
        "Verification rejected" -> stringResource(R.string.verification_rejected_activity)
        else -> title
    }
    AdminActivityType.REVIEW -> when (title) {
        "Review submitted" -> stringResource(R.string.review_submitted_activity)
        "Review approved" -> stringResource(R.string.review_approved_activity)
        "Review rejected" -> stringResource(R.string.review_rejected_activity)
        else -> title
    }
}
