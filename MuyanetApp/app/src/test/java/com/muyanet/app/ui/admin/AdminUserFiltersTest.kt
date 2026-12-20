package com.muyanet.app.ui.admin

import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Test

class AdminUserFiltersTest {
    private val customer = User(
        uid = "customer-1",
        displayName = "Ada Customer",
        email = "ada@example.com",
        role = UserRole.CUSTOMER,
        accountStatus = AccountStatus.ACTIVE
    )
    private val technician = User(
        uid = "technician-1",
        displayName = "Bini Technician",
        email = "bini@example.com",
        role = UserRole.TECHNICIAN,
        accountStatus = AccountStatus.DEACTIVATED
    )

    @Test
    fun searchesByNameOrEmailWithoutCaseSensitivity() {
        assertEquals(
            listOf(customer),
            filterAdminUsers(listOf(customer, technician), "ADA", null, null)
        )
        assertEquals(
            listOf(technician),
            filterAdminUsers(listOf(customer, technician), "BINI@EXAMPLE", null, null)
        )
    }

    @Test
    fun combinesRoleAndStatusFiltersWithSearch() {
        assertEquals(
            listOf(technician),
            filterAdminUsers(
                users = listOf(customer, technician),
                query = "example.com",
                role = UserRole.TECHNICIAN,
                status = AccountStatus.DEACTIVATED
            )
        )
        assertEquals(
            emptyList<User>(),
            filterAdminUsers(
                users = listOf(customer, technician),
                query = "",
                role = UserRole.CUSTOMER,
                status = AccountStatus.DEACTIVATED
            )
        )
    }
}
