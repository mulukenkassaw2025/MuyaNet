package com.muyanet.app.data.model

data class AdminDashboardStats(
    val registeredCustomers: Long,
    val registeredTechnicians: Long,
    val approvedTechnicians: Long,
    val pendingVerificationSubmissions: Long,
    val suspendedOrDeactivatedAccounts: Long,
    val recentActivities: List<AdminPlatformActivity>
)

enum class AdminActivityType {
    ACCOUNT,
    VERIFICATION,
    REVIEW
}

data class AdminPlatformActivity(
    val id: String,
    val type: AdminActivityType,
    val title: String,
    val description: String,
    val occurredAtMillis: Long
)
