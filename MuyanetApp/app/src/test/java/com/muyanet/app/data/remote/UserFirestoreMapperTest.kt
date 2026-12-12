package com.muyanet.app.data.remote

import com.google.firebase.Timestamp
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.CustomerProfile
import com.muyanet.app.data.model.ServiceArea
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserFirestoreMapperTest {
    @Test
    fun userMapRoundTripsAndConvertsTimestamps() {
        val user = User(
            uid = "user-123",
            displayName = "Customer One",
            role = UserRole.CUSTOMER,
            accountStatus = AccountStatus.ACTIVE,
            phoneNumber = "555-0100",
            city = "Addis Ababa",
            address = "Bole",
            createdAtMillis = 1_700_000_000_123,
            updatedAtMillis = 1_700_000_100_456
        )

        val firestoreMap = UserFirestoreMapper.toFirestoreMap(user)

        assertTrue(firestoreMap["createdAt"] is Timestamp)
        assertEquals(user, UserFirestoreMapper.userFromFirestore(firestoreMap))
    }

    @Test
    fun profileMapsRoundTrip() {
        val customer = CustomerProfile(uid = "customer-123", defaultAddress = "1 Main St")
        val technician = TechnicianProfile(
            uid = "technician-123",
            biography = "Experienced technician",
            serviceCategoryIds = listOf("plumbing", "electrical"),
            skills = listOf("Pipe repair", "Wiring"),
            yearsExperience = 8,
            serviceArea = ServiceArea(city = "Addis Ababa", kebele = "Bole"),
            phoneNumber = "+251 911 123 456",
            telegramUsername = "technician_name"
        )

        assertEquals(
            customer,
            UserFirestoreMapper.customerProfileFromFirestore(
                UserFirestoreMapper.toFirestoreMap(customer)
            )
        )
        assertEquals(
            technician,
            UserFirestoreMapper.technicianProfileFromFirestore(
                UserFirestoreMapper.toFirestoreMap(technician)
            )
        )
    }

    @Test
    fun serviceCategoryMapperIncludesOnlyActiveCategories() {
        val active = UserFirestoreMapper.serviceCategoryFromFirestore(
            id = "plumbing",
            data = mapOf("categoryName" to "Plumbing", "status" to "ACTIVE")
        )
        val inactive = UserFirestoreMapper.serviceCategoryFromFirestore(
            id = "electrical",
            data = mapOf("categoryName" to "Electrical", "status" to "INACTIVE")
        )

        assertEquals(ServiceCategory(id = "plumbing", name = "Plumbing"), active)
        assertNull(inactive)
    }

    @Test
    fun technicianProfileMapperTreatsLegacyServiceAreaStringAsCity() {
        val profile = UserFirestoreMapper.technicianProfileFromFirestore(
            mapOf(
                "uid" to "technician-123",
                "serviceCategoryIds" to listOf("plumbing"),
                "serviceArea" to "Addis Ababa"
            )
        )

        assertEquals(ServiceArea(city = "Addis Ababa"), profile?.serviceArea)
        assertTrue(profile?.isComplete == false)
    }

    @Test
    fun technicianProfileIsCompleteOnlyWhenAllProfessionalDetailsArePresent() {
        val complete = TechnicianProfile(
            uid = "technician-123",
            biography = "Experienced technician",
            serviceCategoryIds = listOf("plumbing"),
            skills = listOf("Pipe repair"),
            yearsExperience = 0,
            serviceArea = ServiceArea(city = "Addis Ababa", kebele = "Bole"),
            phoneNumber = "+251 911 123 456"
        )
        assertTrue(complete.isComplete)
        assertTrue(
            !complete.copy(serviceCategoryIds = emptyList()).isComplete
        )
        assertTrue(!complete.copy(skills = emptyList()).isComplete)
        assertTrue(!complete.copy(skills = listOf(" ")).isComplete)
        assertTrue(!complete.copy(yearsExperience = null).isComplete)
        assertTrue(!complete.copy(biography = " ").isComplete)
        assertTrue(!complete.copy(phoneNumber = null).isComplete)
        assertTrue(!complete.copy(phoneNumber = "not a phone").isComplete)
        assertTrue(!complete.copy(telegramUsername = "@bad").isComplete)
        assertTrue(
            !complete.copy(serviceArea = ServiceArea(city = "Addis Ababa")).isComplete
        )
    }

    @Test
    fun userDeserializationRejectsBlankRequiredFieldsAndUnknownEnums() {
        val validMap = mapOf(
            "uid" to "user-123",
            "displayName" to "Customer One",
            "role" to "CUSTOMER",
            "accountStatus" to "ACTIVE"
        )

        assertNull(UserFirestoreMapper.userFromFirestore(validMap + ("uid" to " ")))
        assertNull(UserFirestoreMapper.userFromFirestore(validMap + ("displayName" to "")))
        assertNull(UserFirestoreMapper.userFromFirestore(validMap + ("role" to "OWNER")))
        assertNull(UserFirestoreMapper.userFromFirestore(validMap + ("accountStatus" to "UNKNOWN")))
    }
}