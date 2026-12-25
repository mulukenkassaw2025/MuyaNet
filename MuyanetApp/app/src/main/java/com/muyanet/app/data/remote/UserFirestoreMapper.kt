package com.muyanet.app.data.remote

import com.google.firebase.Timestamp
import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import com.muyanet.app.data.model.MAX_REVIEW_COMMENT_LENGTH
import com.muyanet.app.data.model.SUPPORTED_PORTFOLIO_IMAGE_TYPES
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.AppNotification
import com.muyanet.app.data.model.NotificationType
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.CustomerProfile
import com.muyanet.app.data.model.ReviewModerationStatus
import com.muyanet.app.data.model.ServiceArea
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianReview
import com.muyanet.app.data.model.TechnicianFavorite
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.TechnicianPortfolioImage
import com.muyanet.app.data.model.TechnicianVerificationRequest
import com.muyanet.app.data.model.VerificationDocumentMetadata
import com.muyanet.app.data.model.VerificationStatus
import com.muyanet.app.data.model.VerificationType
import com.muyanet.app.data.model.MAX_VERIFICATION_DOCUMENT_SIZE_BYTES
import com.muyanet.app.data.model.MAX_VERIFICATION_DOCUMENTS
import com.muyanet.app.data.model.SUPPORTED_VERIFICATION_DOCUMENT_TYPES
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.model.WorkingDay
import com.muyanet.app.data.model.WorkingDaySchedule
import java.util.Date

object UserFirestoreMapper {
    fun toFirestoreMap(user: User): Map<String, Any?> = mapOf(
        "uid" to user.uid,
        "displayName" to user.displayName,
        "role" to user.role.name,
        "accountStatus" to user.accountStatus.name,
        "email" to user.email,
        "phoneNumber" to user.phoneNumber,
        "city" to user.city,
        "address" to user.address,
        "photoUrl" to user.photoUrl,
        "createdAt" to user.createdAtMillis?.toTimestamp(),
        "updatedAt" to user.updatedAtMillis?.toTimestamp()
    )

    fun toFirestoreMap(notification: AppNotification): Map<String, Any?> = mapOf(
        "notificationId" to notification.notificationId,
        "recipientUid" to notification.recipientUid,
        "title" to notification.title,
        "message" to notification.message,
        "type" to notification.type.name,
        "createdAt" to notification.createdAtMillis.toTimestamp(),
        "isRead" to notification.isRead
    )

    fun notificationFromFirestore(
        notificationId: String,
        data: Map<String, Any?>,
        currentUid: String? = null
    ): AppNotification? {
        val recipientUid = (data["recipientUid"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val title = (data["title"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val message = (data["message"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val typeName = data["type"] as? String ?: NotificationType.GENERAL.name
        val type = NotificationType.entries.firstOrNull { it.name == typeName } ?: NotificationType.GENERAL
        val createdAtMillis = data["createdAt"].toEpochMillis() ?: System.currentTimeMillis()
        val isRead = if (recipientUid == "ADMIN" && currentUid != null) {
            (data["readBy"] as? Map<*, *>)?.get(currentUid) as? Boolean ?: false
        } else {
            data["isRead"] as? Boolean ?: false
        }

        return AppNotification(
            notificationId = notificationId,
            recipientUid = recipientUid,
            title = title,
            message = message,
            type = type,
            createdAtMillis = createdAtMillis,
            isRead = isRead
        )
    }

    fun userFromFirestore(data: Map<String, Any?>): User? {
        val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val displayName = (data["displayName"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val role = data["role"].enumValue<UserRole>() ?: return null
        val accountStatus = data["accountStatus"].enumValue<AccountStatus>() ?: return null

        return User(
            uid = uid,
            displayName = displayName,
            role = role,
            accountStatus = accountStatus,
            email = data["email"] as? String,
            phoneNumber = data["phoneNumber"] as? String,
            city = data["city"] as? String,
            address = data["address"] as? String,
            photoUrl = data["photoUrl"] as? String,
            createdAtMillis = data["createdAt"].toEpochMillis(),
            updatedAtMillis = data["updatedAt"].toEpochMillis()
        )
    }

    fun toFirestoreMap(profile: CustomerProfile): Map<String, Any?> = mapOf(
        "uid" to profile.uid,
        "defaultAddress" to profile.defaultAddress
    )

    fun customerProfileFromFirestore(data: Map<String, Any?>): CustomerProfile? {
        val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        return CustomerProfile(
            uid = uid,
            defaultAddress = data["defaultAddress"] as? String
        )
    }

    fun toFirestoreMap(profile: TechnicianProfile): Map<String, Any?> = mapOf(
        "uid" to profile.uid,
        "displayName" to profile.displayName,
        "photoUrl" to profile.photoUrl,
        "biography" to profile.biography,
        "serviceCategoryIds" to profile.serviceCategoryIds,
        "skills" to profile.skills,
        "yearsExperience" to profile.yearsExperience,
        "serviceArea" to profile.serviceArea?.let {
            mapOf("city" to it.city, "kebele" to it.address)
        },
        "phoneNumber" to profile.phoneNumber,
        "telegramUsername" to profile.telegramUsername,
        "availabilityStatus" to profile.availabilityStatus.name,
        "workingHours" to profile.workingHours.map { schedule ->
            mapOf(
                "dayOfWeek" to schedule.dayOfWeek.name,
                "startLocalTime" to schedule.startLocalTime,
                "endLocalTime" to schedule.endLocalTime
            )
        }
    )

    fun technicianProfileFromFirestore(data: Map<String, Any?>): TechnicianProfile? {
        val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val serviceCategoryIds = data["serviceCategoryIds"].stringListValue() ?: return null
        val skills = data["skills"].stringListValue() ?: emptyList()
        val serviceArea = when (val value = data["serviceArea"]) {
            null -> null
            is String -> ServiceArea(city = value)
            is Map<*, *> -> {
                val city = value["city"] as? String ?: return null
                val address = (value["address"] as? String) ?: (value["kebele"] as? String) ?: return null
                ServiceArea(city = city, address = address)
            }
            else -> return null
        }
        val availabilityStatus = when (val value = data["availabilityStatus"]) {
            null -> AvailabilityStatus.OFF_DUTY
            is String -> value.enumValue<AvailabilityStatus>() ?: return null
            else -> return null
        }
        val workingHours = data["workingHours"].workingHoursValue() ?: return null
        val yearsExperience = when (val value = data["yearsExperience"]) {
            null -> null
            is Number -> value.toInt().takeIf { it >= 0 } ?: return null
            else -> return null
        }

        return TechnicianProfile(
            uid = uid,
            displayName = data["displayName"] as? String,
            photoUrl = data["photoUrl"] as? String,
            biography = data["biography"] as? String,
            serviceCategoryIds = serviceCategoryIds,
            skills = skills,
            yearsExperience = yearsExperience,
            serviceArea = serviceArea,
            phoneNumber = data["phoneNumber"] as? String,
            telegramUsername = data["telegramUsername"] as? String,
            availabilityStatus = availabilityStatus,
            workingHours = workingHours
        )
    }

    fun toFirestoreMap(image: TechnicianPortfolioImage): Map<String, Any?> = mapOf(
        "imageId" to image.imageId,
        "storagePath" to image.storagePath,
        "downloadUrl" to image.downloadUrl,
        "contentType" to image.contentType,
        "sizeBytes" to image.sizeBytes,
        "createdAt" to image.createdAtMillis.toTimestamp()
    )

    fun portfolioImageFromFirestore(data: Map<String, Any?>): TechnicianPortfolioImage? {
        val imageId = (data["imageId"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val storagePath = (data["storagePath"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val downloadUrl = (data["downloadUrl"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val contentType = (data["contentType"] as? String)
            ?.takeIf { it in SUPPORTED_PORTFOLIO_IMAGE_TYPES } ?: return null
        val sizeBytes = (data["sizeBytes"] as? Number)?.toLong()
            ?.takeIf { it in 1L..MAX_PORTFOLIO_IMAGE_SIZE_BYTES.toLong() } ?: return null
        val createdAtMillis = data["createdAt"].toEpochMillis() ?: return null
        return TechnicianPortfolioImage(
            imageId = imageId,
            storagePath = storagePath,
            downloadUrl = downloadUrl,
            contentType = contentType,
            sizeBytes = sizeBytes,
            createdAtMillis = createdAtMillis
        )
    }

    fun toFirestoreMap(favorite: TechnicianFavorite): Map<String, Any?> = mapOf(
        "customerUid" to favorite.customerUid,
        "technicianUid" to favorite.technicianUid,
        "createdAt" to favorite.createdAtMillis.toTimestamp()
    )

    fun technicianFavoriteFromFirestore(
        favoriteId: String,
        data: Map<String, Any?>
    ): TechnicianFavorite? {
        val customerUid = (data["customerUid"] as? String)?.takeIf(String::isNotBlank)
            ?: return null
        val technicianUid = (data["technicianUid"] as? String)?.takeIf(String::isNotBlank)
            ?: return null
        if (favoriteId != "${customerUid}_$technicianUid" || customerUid == technicianUid) {
            return null
        }
        val createdAtMillis = data["createdAt"].toEpochMillis() ?: return null
        return TechnicianFavorite(
            customerUid = customerUid,
            technicianUid = technicianUid,
            createdAtMillis = createdAtMillis
        )
    }

    fun toFirestoreMap(request: TechnicianVerificationRequest): Map<String, Any?> = mapOf(
        "requestId" to request.requestId,
        "technicianUid" to request.technicianUid,
        "verificationType" to request.verificationType.name,
        "documentPaths" to request.documentPaths,
        "documentMetadata" to request.documents.map { document ->
            mapOf(
                "fileName" to document.fileName,
                "contentType" to document.contentType,
                "sizeBytes" to document.sizeBytes,
                "storagePath" to document.storagePath
            )
        },
        "status" to request.status.name,
        "submittedAt" to request.submittedAtMillis.toTimestamp(),
        "rejectionReason" to request.rejectionReason
    )

    fun verificationRequestFromFirestore(
        data: Map<String, Any?>
    ): TechnicianVerificationRequest? {
        val requestId = (data["requestId"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val technicianUid =
            (data["technicianUid"] as? String)?.takeIf(String::isNotBlank) ?: return null
        val verificationType = data["verificationType"].enumValue<VerificationType>() ?: return null
        val status = data["status"].enumValue<VerificationStatus>() ?: return null
        val documentPaths = data["documentPaths"].stringListValue() ?: return null
        val documentMetadata = data["documentMetadata"].verificationDocumentsValue() ?: return null
        if (documentMetadata.isEmpty() ||
            documentMetadata.size > MAX_VERIFICATION_DOCUMENTS ||
            documentMetadata.map { it.storagePath } != documentPaths
        ) {
            return null
        }
        val submittedAtMillis = data["submittedAt"].toEpochMillis() ?: return null
        val rejectionReason = when (val value = data["rejectionReason"]) {
            null -> null
            is String -> value
            else -> return null
        }
        val reviewedByUid = when (val value = data["reviewedByUid"]) {
            null -> null
            is String -> value
            else -> return null
        }
        return TechnicianVerificationRequest(
            requestId = requestId,
            technicianUid = technicianUid,
            verificationType = verificationType,
            documents = documentMetadata,
            status = status,
            submittedAtMillis = submittedAtMillis,
            rejectionReason = rejectionReason,
            reviewedByUid = reviewedByUid,
            reviewedAtMillis = data["reviewedAt"].toEpochMillis()
        )
    }

    fun customerReviewFromFirestore(
        reviewId: String,
        data: Map<String, Any?>
    ): TechnicianReview? {
        val id = reviewId.takeIf(String::isNotBlank) ?: return null
        val customerUid = (data["customerUid"] as? String)?.takeIf(String::isNotBlank)
            ?: return null
        val technicianUid = (data["technicianUid"] as? String)?.takeIf(String::isNotBlank)
            ?: return null
        val customerAttestedService = data["customerAttestedService"] as? Boolean
            ?: return null
        val ratingNumber = data["rating"] as? Number ?: return null
        val rating = ratingNumber.toInt()
        if (ratingNumber.toDouble() != rating.toDouble() || rating !in 1..5) return null
        val comment = when (val value = data["comment"]) {
            null -> null
            is String -> value.takeIf {
                it.isNotBlank() && it.length <= MAX_REVIEW_COMMENT_LENGTH
            } ?: return null
            else -> return null
        }
        val moderationStatus = data["moderationStatus"]
            .enumValue<ReviewModerationStatus>() ?: return null
        val createdAtMillis = data["createdAt"].toEpochMillis() ?: return null
        val updatedAtMillis = data["updatedAt"].toEpochMillis() ?: return null

        return TechnicianReview(
            reviewId = id,
            customerUid = customerUid,
            technicianUid = technicianUid,
            customerAttestedService = customerAttestedService,
            rating = rating,
            comment = comment,
            moderationStatus = moderationStatus,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis
        )
    }

    fun toFirestoreMap(review: TechnicianReview): Map<String, Any?> = mapOf(
        "customerUid" to review.customerUid,
        "technicianUid" to review.technicianUid,
        "customerAttestedService" to review.customerAttestedService,
        "rating" to review.rating,
        "comment" to review.comment,
        "moderationStatus" to review.moderationStatus.name,
        "createdAt" to review.createdAtMillis.toTimestamp(),
        "updatedAt" to review.updatedAtMillis.toTimestamp()
    )

    fun serviceCategoryFromFirestore(
        id: String,
        data: Map<String, Any?>
    ): ServiceCategory? =
        serviceCategoryWithStatusFromFirestore(id, data)?.takeIf(ServiceCategory::isActive)

    fun serviceCategoryWithStatusFromFirestore(
        id: String,
        data: Map<String, Any?>
    ): ServiceCategory? {
        val name = (data["categoryName"] as? String)?.trim()?.takeIf(String::isNotEmpty)
            ?: return null
        val isActive = when (data["status"]) {
            "ACTIVE" -> true
            "INACTIVE" -> false
            else -> return null
        }
        val description = (data["description"] as? String)?.trim()?.takeIf(String::isNotEmpty)
        val iconName = ((data["iconName"] as? String) ?: (data["icon"] as? String))
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        return ServiceCategory(
            id = id,
            name = name,
            description = description,
            iconName = iconName,
            isActive = isActive
        )
    }

    private inline fun <reified T : Enum<T>> Any?.enumValue(): T? {
        val value = this as? String ?: return null
        return enumValues<T>().firstOrNull { it.name == value }
    }

    private fun Any?.stringListValue(): List<String>? {
        if (this == null) return emptyList()
        val values = this as? List<*> ?: return null
        return values.map { it as? String ?: return null }
    }

    private fun Any?.workingHoursValue(): List<WorkingDaySchedule>? {
        if (this == null) return emptyList()
        val entries = this as? List<*> ?: return null
        return entries.map { entry ->
            val fields = entry as? Map<*, *> ?: return null
            val dayName = fields["dayOfWeek"] as? String ?: return null
            val day = WorkingDay.values().firstOrNull { it.name == dayName } ?: return null
            val start = fields["startLocalTime"] as? String ?: return null
            val end = fields["endLocalTime"] as? String ?: return null
            WorkingDaySchedule(day, start, end)
        }.takeIf { schedules ->
            schedules.distinctBy { it.dayOfWeek }.size == schedules.size &&
                schedules.all(WorkingDaySchedule::isValid)
        }
    }

    private fun Any?.verificationDocumentsValue(): List<VerificationDocumentMetadata>? {
        val values = this as? List<*> ?: return null
        return values.map { entry ->
            val fields = entry as? Map<*, *> ?: return null
            val fileName = (fields["fileName"] as? String)?.takeIf(String::isNotBlank)
                ?: return null
            val contentType = (fields["contentType"] as? String)
                ?.takeIf { it in SUPPORTED_VERIFICATION_DOCUMENT_TYPES } ?: return null
            val sizeBytes = (fields["sizeBytes"] as? Number)?.toLong()
                ?.takeIf { it in 1L..MAX_VERIFICATION_DOCUMENT_SIZE_BYTES.toLong() }
                ?: return null
            val storagePath = (fields["storagePath"] as? String)?.takeIf(String::isNotBlank)
                ?: return null
            VerificationDocumentMetadata(fileName, contentType, sizeBytes, storagePath)
        }
    }

    private fun Long.toTimestamp(): Timestamp = Timestamp(Date(this))

    private fun Any?.toEpochMillis(): Long? = when (this) {
        is Timestamp -> toDate().time
        is Date -> time
        is Number -> toLong()
        else -> null
    }
}