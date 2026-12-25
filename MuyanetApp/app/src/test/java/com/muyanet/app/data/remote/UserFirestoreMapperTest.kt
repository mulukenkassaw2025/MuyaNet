package com.muyanet.app.data.remote

import com.google.firebase.Timestamp
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.CustomerProfile
import com.muyanet.app.data.model.NotificationType
import com.muyanet.app.data.model.ServiceArea
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianFavorite
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.TechnicianPortfolioImage
import com.muyanet.app.data.model.TechnicianVerificationRequest
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.model.WorkingDay
import com.muyanet.app.data.model.WorkingDaySchedule
import com.muyanet.app.data.model.VerificationDocumentMetadata
import com.muyanet.app.data.model.VerificationStatus
import com.muyanet.app.data.model.VerificationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class UserFirestoreMapperTest {
    @Test
    fun adminBroadcastNotificationReadStateIsSpecificToCurrentAdmin() {
        val data = mapOf<String, Any?>(
            "recipientUid" to "ADMIN",
            "title" to "New verification request",
            "message" to "A technician submitted verification.",
            "type" to NotificationType.ADMIN_ALERT.name,
            "createdAt" to Timestamp(Date(1_700_000_000_123)),
            "isRead" to false,
            "readBy" to mapOf("admin-1" to true)
        )

        val firstAdmin = UserFirestoreMapper.notificationFromFirestore(
            notificationId = "admin_event",
            data = data,
            currentUid = "admin-1"
        )
        val secondAdmin = UserFirestoreMapper.notificationFromFirestore(
            notificationId = "admin_event",
            data = data,
            currentUid = "admin-2"
        )

        assertEquals(true, firstAdmin?.isRead)
        assertEquals(false, secondAdmin?.isRead)
    }

    @Test
    fun userMapRoundTripsAndConvertsTimestamps() {
        val user = User(
            uid = "user-123",
            displayName = "Customer One",
            role = UserRole.CUSTOMER,
            accountStatus = AccountStatus.ACTIVE,
            email = "customer@example.com",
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
            displayName = "Technician One",
            photoUrl = "https://example.test/technician.jpg",
            biography = "Experienced technician",
            serviceCategoryIds = listOf("plumbing", "electrical"),
            skills = listOf("Pipe repair", "Wiring"),
            yearsExperience = 8,
            serviceArea = ServiceArea(city = "Addis Ababa", address = "Bole"),
            phoneNumber = "+251 911 123 456",
            telegramUsername = "technician_name",
            availabilityStatus = AvailabilityStatus.BUSY,
            workingHours = listOf(
                WorkingDaySchedule(WorkingDay.MONDAY, "09:00", "17:00"),
                WorkingDaySchedule(WorkingDay.THURSDAY, "10:00", "16:00")
            )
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
    fun technicianProfileMapMatchesFirestoreServiceAreaShapeWithOptionalFields() {
        val technician = TechnicianProfile(
            uid = "technician-123",
            displayName = "Technician One",
            serviceCategoryIds = listOf("plumbing"),
            skills = emptyList(),
            yearsExperience = 3,
            serviceArea = ServiceArea(city = "Addis Ababa", address = "Bole"),
            phoneNumber = "+251 911 123 456"
        )

        val firestoreMap = UserFirestoreMapper.toFirestoreMap(technician)
        val serviceArea = firestoreMap["serviceArea"] as Map<*, *>

        assertEquals(setOf("city", "kebele"), serviceArea.keys)
        assertEquals("Bole", serviceArea["kebele"])
        assertEquals(emptyList<String>(), firestoreMap["skills"])
        assertNull(firestoreMap["biography"])
    }

    @Test
    fun portfolioImageMetadataMapsRoundTrip() {
        val image = TechnicianPortfolioImage(
            imageId = "image-123",
            storagePath = "technicianPortfolios/technician-123/image-123",
            downloadUrl = "https://res.cloudinary.com/demo/image/upload/v1/technicianPortfolios/technician-123/image-123",
            contentType = "image/png",
            sizeBytes = 2048,
            createdAtMillis = 1_700_000_000_123
        )

        val firestoreMap = UserFirestoreMapper.toFirestoreMap(image)

        assertTrue(firestoreMap["createdAt"] is Timestamp)
        assertEquals(
            image,
            UserFirestoreMapper.portfolioImageFromFirestore(firestoreMap)
        )
    }

    @Test
    fun technicianFavoriteUsesDeterministicCustomerTechnicianId() {
        val favorite = TechnicianFavorite(
            customerUid = "customer-123",
            technicianUid = "technician-456",
            createdAtMillis = 1_700_000_000_123
        )

        val firestoreMap = UserFirestoreMapper.toFirestoreMap(favorite)

        assertTrue(firestoreMap["createdAt"] is Timestamp)
        assertEquals(
            favorite,
            UserFirestoreMapper.technicianFavoriteFromFirestore(
                favorite.favoriteId,
                firestoreMap
            )
        )
        assertNull(
            UserFirestoreMapper.technicianFavoriteFromFirestore(
                "another-customer_technician-456",
                firestoreMap
            )
        )
    }

    @Test
    fun portfolioImageMapperRejectsUnsupportedTypesAndOversizedFiles() {
        val validMap = UserFirestoreMapper.toFirestoreMap(
            TechnicianPortfolioImage(
                imageId = "image-123",
                storagePath = "technicianPortfolios/technician-123/image-123",
                downloadUrl = "https://res.cloudinary.com/demo/image/upload/v1/technicianPortfolios/technician-123/image-123",
                contentType = "image/png",
                sizeBytes = 2048,
                createdAtMillis = 1_700_000_000_123
            )
        )

        assertNull(
            UserFirestoreMapper.portfolioImageFromFirestore(
                validMap + ("contentType" to "image/gif")
            )
        )
        assertNull(
            UserFirestoreMapper.portfolioImageFromFirestore(
                validMap + ("sizeBytes" to (5L * 1024 * 1024 + 1))
            )
        )
    }

    @Test
    fun verificationRequestMapsRoundTripWithPrivateDocumentReferences() {
        val request = TechnicianVerificationRequest(
            requestId = "request-123",
            technicianUid = "technician-123",
            verificationType = VerificationType.IDENTITY,
            documents = listOf(
                VerificationDocumentMetadata(
                    fileName = "identity-card.pdf",
                    contentType = "application/pdf",
                    sizeBytes = 8192,
                    storagePath = "verificationDocuments/technician-123/request-123/file.pdf"
                )
            ),
            status = VerificationStatus.REJECTED,
            submittedAtMillis = 1_700_000_000_123,
            rejectionReason = "The image is unclear."
        )

        val firestoreMap = UserFirestoreMapper.toFirestoreMap(request)

        assertTrue(firestoreMap["submittedAt"] is Timestamp)
        assertEquals(
            request,
            UserFirestoreMapper.verificationRequestFromFirestore(firestoreMap)
        )
    }

    @Test
    fun verificationRequestMapperRejectsMismatchedDocumentPaths() {
        val request = TechnicianVerificationRequest(
            requestId = "request-123",
            technicianUid = "technician-123",
            verificationType = VerificationType.PROFESSIONAL,
            documents = listOf(
                VerificationDocumentMetadata(
                    fileName = "certificate.png",
                    contentType = "image/png",
                    sizeBytes = 4096,
                    storagePath = "verificationDocuments/technician-123/request-123/certificate.png"
                )
            ),
            status = VerificationStatus.PENDING,
            submittedAtMillis = 1_700_000_000_123
        )

        val firestoreMap = UserFirestoreMapper.toFirestoreMap(request)

        assertNull(
            UserFirestoreMapper.verificationRequestFromFirestore(
                firestoreMap + ("documentPaths" to listOf("verificationDocuments/other/file"))
            )
        )
    }

    @Test
    fun verificationRequestMapperReadsAdministratorReviewMetadata() {
        val request = TechnicianVerificationRequest(
            requestId = "request-456",
            technicianUid = "technician-456",
            verificationType = VerificationType.PROFESSIONAL,
            documents = listOf(
                VerificationDocumentMetadata(
                    fileName = "certificate.pdf",
                    contentType = "application/pdf",
                    sizeBytes = 8192,
                    storagePath = "verificationDocuments/technician-456/request-456/certificate.pdf"
                )
            ),
            status = VerificationStatus.REJECTED,
            submittedAtMillis = 1_700_000_000_123,
            rejectionReason = "Provide a clearer copy.",
            reviewedByUid = "admin-123",
            reviewedAtMillis = 1_700_000_100_456
        )
        val firestoreMap = UserFirestoreMapper.toFirestoreMap(request) + mapOf(
            "reviewedByUid" to request.reviewedByUid,
            "reviewedAt" to Timestamp(Date(request.reviewedAtMillis!!))
        )

        assertEquals(
            request,
            UserFirestoreMapper.verificationRequestFromFirestore(firestoreMap)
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
    fun serviceCategoryStatusMapperPreservesInactiveCategories() {
        val inactive = UserFirestoreMapper.serviceCategoryWithStatusFromFirestore(
            id = "electrical",
            data = mapOf(
                "categoryName" to "Electrical",
                "description" to "Wiring and lighting repairs.",
                "status" to "INACTIVE"
            )
        )

        assertEquals(
            ServiceCategory(
                id = "electrical",
                name = "Electrical",
                description = "Wiring and lighting repairs.",
                isActive = false
            ),
            inactive
        )
        assertNull(
            UserFirestoreMapper.serviceCategoryWithStatusFromFirestore(
                id = "broken",
                data = mapOf("categoryName" to "Broken", "status" to "UNKNOWN")
            )
        )
    }

    @Test
    fun serviceCategoryMapperReadsOptionalDescriptionAndIconName() {
        val withIconName = UserFirestoreMapper.serviceCategoryFromFirestore(
            id = "electrical",
            data = mapOf(
                "categoryName" to "Electrical",
                "description" to "  Wiring and lighting repairs  ",
                "iconName" to "electrical",
                "status" to "ACTIVE"
            )
        )
        val withLegacyIconField = UserFirestoreMapper.serviceCategoryFromFirestore(
            id = "cleaning",
            data = mapOf(
                "categoryName" to "Cleaning",
                "icon" to "cleaning",
                "status" to "ACTIVE"
            )
        )

        assertEquals(
            ServiceCategory(
                id = "electrical",
                name = "Electrical",
                description = "Wiring and lighting repairs",
                iconName = "electrical"
            ),
            withIconName
        )
        assertEquals(
            ServiceCategory(
                id = "cleaning",
                name = "Cleaning",
                iconName = "cleaning"
            ),
            withLegacyIconField
        )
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
        assertEquals(AvailabilityStatus.OFF_DUTY, profile?.availabilityStatus)
        assertTrue(profile?.workingHours?.isEmpty() == true)
    }

    @Test
    fun technicianProfileMapperRejectsInvalidWorkingHours() {
        val profile = UserFirestoreMapper.technicianProfileFromFirestore(
            mapOf(
                "uid" to "technician-123",
                "serviceCategoryIds" to listOf("plumbing"),
                "skills" to listOf("Pipe repair"),
                "workingHours" to listOf(
                    mapOf(
                        "dayOfWeek" to "MONDAY",
                        "startLocalTime" to "9:00",
                        "endLocalTime" to "17:00"
                    )
                )
            )
        )

        assertNull(profile)
    }

    @Test
    fun technicianProfileIsCompleteOnlyWhenAllProfessionalDetailsArePresent() {
        val complete = TechnicianProfile(
            uid = "technician-123",
            displayName = "Technician One",
            biography = "Experienced technician",
            serviceCategoryIds = listOf("plumbing"),
            skills = listOf("Pipe repair"),
            yearsExperience = 0,
            serviceArea = ServiceArea(city = "Addis Ababa", address = "Bole"),
            phoneNumber = "+251 911 123 456"
        )
        assertTrue(complete.isComplete)
        assertTrue(!complete.copy(displayName = null).isComplete)
        assertTrue(
            !complete.copy(serviceCategoryIds = emptyList()).isComplete
        )
        assertTrue(complete.copy(skills = emptyList()).isComplete)
        assertTrue(!complete.copy(yearsExperience = null).isComplete)
        assertTrue(complete.copy(biography = " ").isComplete)
        assertTrue(!complete.copy(phoneNumber = null).isComplete)
        assertTrue(!complete.copy(phoneNumber = "not a phone").isComplete)
        assertTrue(!complete.copy(telegramUsername = "@bad").isComplete)
        assertTrue(
            !complete.copy(
                availabilityStatus = AvailabilityStatus.AVAILABLE,
                workingHours = emptyList()
            ).isComplete
        )
        assertTrue(
            !complete.copy(serviceArea = ServiceArea(city = "Addis Ababa")).isComplete
        )
        assertTrue(
            !complete.copy(
                workingHours = listOf(
                    WorkingDaySchedule(WorkingDay.MONDAY, "09:00", "09:00")
                )
            ).isComplete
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