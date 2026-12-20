package com.muyanet.app.ui.admin

import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole

internal fun filterAdminUsers(
    users: List<User>,
    query: String,
    role: UserRole?,
    status: AccountStatus?
): List<User> {
    val normalizedQuery = query.trim()
    return users.filter { user ->
        (role == null || user.role == role) &&
            (status == null || user.accountStatus == status) &&
            (normalizedQuery.isEmpty() ||
                user.displayName.contains(normalizedQuery, ignoreCase = true) ||
                user.email?.contains(normalizedQuery, ignoreCase = true) == true)
    }
}
