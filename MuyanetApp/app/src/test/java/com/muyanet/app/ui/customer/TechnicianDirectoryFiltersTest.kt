package com.muyanet.app.ui.customer

import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceArea
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class TechnicianDirectoryFiltersTest {
    @Test
    fun technicianFiltersAreCombinedAndSearchAcrossCategoryAndSkills() {
        val plumbing = ServiceCategory(
            id = "plumbing",
            name = "Plumbing",
            description = "Water and pipes"
        )
        val match = TechnicianProfile(
            uid = "match",
            displayName = "Abel",
            serviceCategoryIds = listOf(plumbing.id),
            skills = listOf("Pipe repair"),
            serviceArea = ServiceArea(city = "Addis Ababa", address = "Bole"),
            availabilityStatus = AvailabilityStatus.AVAILABLE
        )
        val wrongLocation = match.copy(
            uid = "wrong-location",
            serviceArea = ServiceArea(city = "Adama", address = "Bole")
        )
        val wrongAvailability = match.copy(
            uid = "busy",
            availabilityStatus = AvailabilityStatus.BUSY
        )

        val result = filterTechnicianProfiles(
            profiles = listOf(match, wrongLocation, wrongAvailability),
            categoriesById = mapOf(plumbing.id to plumbing),
            availability = AvailabilityStatus.AVAILABLE,
            categoryId = plumbing.id,
            searchQuery = "  pipe  ",
            cityFilter = "addis",
            addressFilter = "bole"
        )

        assertEquals(listOf("match"), result.map(TechnicianProfile::uid))
    }

    @Test
    fun serviceCategorySearchIncludesNameAndDescription() {
        val categories = listOf(
            ServiceCategory(id = "plumbing", name = "Plumbing"),
            ServiceCategory(
                id = "water",
                name = "Water systems",
                description = "Pipe and tank installation"
            ),
            ServiceCategory(id = "electrical", name = "Electrical")
        )

        assertEquals(
            listOf("water"),
            filterServiceCategories(categories, "  tank  ").map(ServiceCategory::id)
        )
    }
}
