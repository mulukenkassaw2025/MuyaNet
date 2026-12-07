package com.muyanet.app.navigation

object Screen {
    const val Start = "start"
    const val SignIn = "auth/sign-in"
    const val RegisterCustomer = "auth/register/customer"
    const val RegisterTechnician = "auth/register/technician"
    const val PasswordReset = "auth/password-reset"

    object Customer {
        const val Graph = "customer"
        const val Dashboard = "customer/dashboard"
        const val Profile = "customer/profile"
        const val Favorites = "customer/favorites"
    }

    object Technician {
        const val Graph = "technician"
        const val Dashboard = "technician/dashboard"
        const val Profile = "technician/profile"
        const val Verification = "technician/verification"
    }

    object Admin {
        const val Graph = "admin"
        const val Dashboard = "admin/dashboard"
        const val Users = "admin/users"
        const val VerificationRequests = "admin/verification-requests"
    }
}

