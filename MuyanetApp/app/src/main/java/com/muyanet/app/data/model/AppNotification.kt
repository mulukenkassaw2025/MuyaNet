package com.muyanet.app.data.model

enum class NotificationType {
    ACCOUNT_APPROVAL,
    VERIFICATION_UPDATE,
    REVIEW_MODERATION,
    CUSTOMER_REVIEW,
    ADMIN_ALERT,
    GENERAL
}

data class AppNotification(
    val notificationId: String,
    val recipientUid: String,
    val title: String,
    val message: String,
    val type: NotificationType,
    val createdAtMillis: Long,
    val isRead: Boolean = false
) {
    val id: String get() = notificationId
}
