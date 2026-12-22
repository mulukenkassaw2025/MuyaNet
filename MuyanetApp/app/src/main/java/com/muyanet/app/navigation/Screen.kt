package com.muyanet.app.navigation

import android.net.Uri

object Screen {
    const val Start = "start"
    const val SignIn = "auth/sign-in"
    const val RegisterCustomer = "auth/register/customer"
    const val RegisterTechnician = "auth/register/technician"
    const val PasswordReset = "auth/password-reset"
    const val TechnicianProfileSetup = "technician/profile/setup"
    const val TechnicianProfileEdit = "technician/profile/edit"
    const val TechnicianAvailability = "technician/availability"
    const val TechnicianPortfolio = "technician/portfolio"
    const val TechnicianVerification = "technician/verification"
    const val TechnicianDirectoryBase = "customer/technicians"
    const val TechnicianDirectoryArgCategoryId = "categoryId"
    const val TechnicianDirectory =
        "$TechnicianDirectoryBase?$TechnicianDirectoryArgCategoryId={$TechnicianDirectoryArgCategoryId}"
    const val Home = "home"
    const val AdminReviews = "admin/reviews"
    const val AdminAccount = "admin/account"
    const val AdminUsers = "admin/users"
    const val AdminTechnicianVerification = "admin/technician-verification"
    const val AdminServiceCategories = "admin/service-categories"

    fun technicianDirectoryRoute(categoryId: String? = null): String =
        if (categoryId.isNullOrBlank()) {
            TechnicianDirectoryBase
        } else {
            "$TechnicianDirectoryBase?$TechnicianDirectoryArgCategoryId=${Uri.encode(categoryId)}"
        }
}
