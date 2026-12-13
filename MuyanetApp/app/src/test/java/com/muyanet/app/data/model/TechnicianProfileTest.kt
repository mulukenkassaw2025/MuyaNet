package com.muyanet.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TechnicianProfileTest {
    @Test
    fun completionPercentageReflectsRequiredSections() {
        val complete = TechnicianProfile(
            uid = "technician-123",
            displayName = "Technician One",
            biography = "Experienced technician",
            serviceCategoryIds = listOf("plumbing"),
            skills = listOf("Pipe repair"),
            yearsExperience = 5,
            serviceArea = ServiceArea(city = "Addis Ababa", kebele = "Bole"),
            phoneNumber = "+251 911 123 456"
        )

        assertEquals(100, complete.completionPercent)
        assertTrue(complete.isComplete)

        val incomplete = complete.copy(serviceCategoryIds = emptyList())
        assertEquals(87, incomplete.completionPercent)
        assertFalse(incomplete.isComplete)
    }

    @Test
    fun workingHoursAreRequiredForAvailableProfilesButNotOffDutyProfiles() {
        val profile = TechnicianProfile(
            uid = "technician-123",
            displayName = "Technician One",
            biography = "Experienced technician",
            serviceCategoryIds = listOf("plumbing"),
            skills = listOf("Pipe repair"),
            yearsExperience = 5,
            serviceArea = ServiceArea(city = "Addis Ababa", kebele = "Bole"),
            phoneNumber = "+251 911 123 456"
        )

        assertTrue(profile.isComplete)
        assertFalse(profile.copy(availabilityStatus = AvailabilityStatus.AVAILABLE).isComplete)
    }
}
