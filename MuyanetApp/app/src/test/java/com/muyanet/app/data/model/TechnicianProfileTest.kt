package com.muyanet.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TechnicianProfileTest {
    @Test
    fun normalizesAndValidatesContactInformation() {
        assertEquals("+251 911 123 456", normalizePhoneNumber(" +251 911 123 456 ")!!)
        assertNull(normalizePhoneNumber("123"))
        assertNull(normalizePhoneNumber("call me at 251911123456"))

        assertEquals("technician_123", normalizeTelegramUsername("@technician_123"))
        assertEquals("technician_123", normalizeTelegramUsername(" technician_123 "))
        assertNull(normalizeTelegramUsername("@abc"))
        assertNull(normalizeTelegramUsername("invalid-user"))
    }

    @Test
    fun completionPercentageReflectsRequiredSections() {
        val complete = TechnicianProfile(
            uid = "technician-123",
            displayName = "Technician One",
            biography = "Experienced technician",
            serviceCategoryIds = listOf("plumbing"),
            skills = listOf("Pipe repair"),
            yearsExperience = 5,
            serviceArea = ServiceArea(city = "Addis Ababa", address = "Bole"),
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
            serviceArea = ServiceArea(city = "Addis Ababa", address = "Bole"),
            phoneNumber = "+251 911 123 456"
        )

        assertTrue(profile.isComplete)
        assertFalse(profile.copy(availabilityStatus = AvailabilityStatus.AVAILABLE).isComplete)
    }
}
