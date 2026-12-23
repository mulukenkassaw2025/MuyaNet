package com.muyanet.app.ui.customer

import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianProfile

internal fun filterTechnicianProfiles(
    profiles: List<TechnicianProfile>,
    categoriesById: Map<String, ServiceCategory>,
    availability: AvailabilityStatus?,
    categoryId: String?,
    searchQuery: String,
    cityFilter: String,
    addressFilter: String
): List<TechnicianProfile> {
    val query = searchQuery.trim()
    val city = cityFilter.trim()
    val address = addressFilter.trim()

    return profiles.filter { profile ->
        val matchesAvailability =
            availability == null || profile.availabilityStatus == availability
        val matchesCategory = categoryId == null || categoryId in profile.serviceCategoryIds
        val matchesCity = city.isEmpty() ||
            profile.serviceArea?.city.orEmpty().contains(city, ignoreCase = true)
        val matchesAddress = address.isEmpty() ||
            profile.serviceArea?.address.orEmpty().contains(address, ignoreCase = true)
        val searchableText = buildString {
            append(profile.displayName.orEmpty())
            append(' ')
            append(profile.biography.orEmpty())
            append(' ')
            append(profile.serviceArea?.city.orEmpty())
            append(' ')
            append(profile.serviceArea?.address.orEmpty())
            profile.serviceCategoryIds.forEach { id ->
                categoriesById[id]?.name?.let { name ->
                    append(' ')
                    append(name)
                }
            }
        }

        matchesAvailability && matchesCategory && matchesCity && matchesAddress &&
            (query.isEmpty() || searchableText.contains(query, ignoreCase = true))
    }
}

internal fun filterServiceCategories(
    categories: List<ServiceCategory>,
    searchQuery: String
): List<ServiceCategory> {
    val query = searchQuery.trim()
    return if (query.isEmpty()) {
        categories
    } else {
        categories.filter { category ->
            category.name.contains(query, ignoreCase = true) ||
                category.description.orEmpty().contains(query, ignoreCase = true)
        }
    }
}
