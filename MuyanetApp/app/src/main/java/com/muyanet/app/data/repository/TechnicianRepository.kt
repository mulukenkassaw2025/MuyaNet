package com.muyanet.app.data.repository

import android.net.Uri
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.AdminActivityType
import com.muyanet.app.data.model.AdminDashboardStats
import com.muyanet.app.data.model.AdminPlatformActivity
import com.muyanet.app.data.model.AdminVerificationSubmission
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.CustomerAccountDetails
import com.muyanet.app.data.model.MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH
import com.muyanet.app.data.model.MAX_SERVICE_CATEGORY_NAME_LENGTH
import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import com.muyanet.app.data.model.MAX_REVIEW_COMMENT_LENGTH
import com.muyanet.app.data.model.MAX_VERIFICATION_DOCUMENTS
import com.muyanet.app.data.model.MAX_VERIFICATION_DOCUMENT_SIZE_BYTES
import com.muyanet.app.data.model.MAX_VERIFICATION_REJECTION_REASON_LENGTH
import com.muyanet.app.data.model.AppNotification
import com.muyanet.app.data.model.ReviewModerationStatus
import com.muyanet.app.data.model.SUPPORTED_PORTFOLIO_IMAGE_TYPES
import com.muyanet.app.data.model.SUPPORTED_VERIFICATION_DOCUMENT_TYPES
import com.muyanet.app.data.model.ServiceArea
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianFavorite
import com.muyanet.app.data.model.TechnicianFeedback
import com.muyanet.app.data.model.TechnicianPortfolioImage
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.TechnicianReview
import com.muyanet.app.data.model.TechnicianVerificationRequest
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.model.VerificationDocumentMetadata
import com.muyanet.app.data.model.VerificationStatus
import com.muyanet.app.data.model.VerificationType
import com.muyanet.app.data.model.WorkingDaySchedule
import com.muyanet.app.data.remote.CloudinaryStorageException
import com.muyanet.app.data.remote.CloudinaryStorageService
import com.muyanet.app.data.remote.CloudinaryUploadResult
import com.muyanet.app.data.remote.FirebaseService
import com.muyanet.app.data.remote.UserFirestoreMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

class TechnicianOperationException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

data class TechnicianProfilePage(
    val profiles: List<TechnicianProfile>,
    val lastDocument: DocumentSnapshot?,
    val hasMore: Boolean
)

data class VerificationDocumentUpload(
    val uri: Uri,
    val fileName: String,
    val contentType: String,
    val sizeBytes: Long
)

class TechnicianRepository(
    private val auth: FirebaseAuth = FirebaseService.auth,
    private val firestore: FirebaseFirestore = FirebaseService.firestore,
    private val storageService: CloudinaryStorageService = CloudinaryStorageService(auth),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1")
) {
    fun authenticatedEmail(user: User): String? =
        auth.currentUser?.takeIf { it.uid == user.uid }?.email

    suspend fun updateAdminProfileDetails(
        adminUser: User,
        displayName: String,
        phoneNumber: String
    ) {
        requireAdminSession(adminUser)
        val normalizedName = displayName.trim().replace(Regex("\\s+"), " ")
        val phoneInput = phoneNumber.trim()
        if (normalizedName.isBlank() ||
            normalizedName.length > MAX_ADMIN_PROFILE_NAME_LENGTH
        ) {
            throw TechnicianOperationException(
                "Enter a name of 1 to $MAX_ADMIN_PROFILE_NAME_LENGTH characters."
            )
        }
        val normalizedPhone = if (phoneInput.isEmpty()) {
            null
        } else {
            val digits = phoneInput.filter(Char::isDigit)
            if (!phoneInput.matches(PHONE_REGEX) || digits.length !in 7..20) {
                throw TechnicianOperationException("Enter a valid phone number.")
            }
            (if (phoneInput.startsWith("+")) "+" else "") + digits
        }

        try {
            firestore.collection(USERS_COLLECTION)
                .document(adminUser.uid)
                .update(
                    mapOf(
                        "displayName" to normalizedName,
                        "phoneNumber" to normalizedPhone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun updateAdminProfilePhoto(adminUser: User, imageUri: Uri): String {
        requireAdminSession(adminUser)
        var uploadedAsset: CloudinaryUploadResult? = null
        try {
            uploadedAsset = storageService.uploadProfilePhoto(
                uri = imageUri,
                ownerUid = adminUser.uid
            )
            val expectedPrefix = "profilePhotos/${adminUser.uid}/profile-"
            val uploadedUri = Uri.parse(uploadedAsset.secureUrl)
            if (!uploadedAsset.publicId.startsWith(expectedPrefix) ||
                uploadedUri.scheme != "https" ||
                uploadedUri.host != "res.cloudinary.com"
            ) {
                throw TechnicianOperationException(
                    "The image service returned an invalid profile photo."
                )
            }
            firestore.collection(USERS_COLLECTION)
                .document(adminUser.uid)
                .update(
                    mapOf(
                        "photoUrl" to uploadedAsset.secureUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            return uploadedAsset.secureUrl
        } catch (error: CancellationException) {
            uploadedAsset?.deleteToken?.let { token ->
                withContext(NonCancellable) {
                    try {
                        storageService.deleteByToken(token)
                    } catch (cleanupError: Exception) {
                        error.addSuppressed(cleanupError)
                    }
                }
            }
            throw error
        } catch (error: TechnicianOperationException) {
            cleanupAdminProfilePhoto(uploadedAsset, error)
            throw error
        } catch (error: Exception) {
            cleanupAdminProfilePhoto(uploadedAsset, error)
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private suspend fun cleanupAdminProfilePhoto(
        uploadedAsset: CloudinaryUploadResult?,
        originalError: Exception
    ) {
        val token = uploadedAsset?.deleteToken ?: return
        try {
            storageService.deleteByToken(token)
        } catch (cleanupError: Exception) {
            originalError.addSuppressed(cleanupError)
        }
    }

    suspend fun updateCustomerAccountDetails(
        user: User,
        details: CustomerAccountDetails
    ) {
        requireCustomerSession(user)
        val normalizedDetails = details.normalized()
        normalizedDetails.validationError()?.let { message ->
            throw TechnicianOperationException(message)
        }

        try {
            firestore.collection(USERS_COLLECTION)
                .document(user.uid)
                .update(
                    mapOf(
                        "displayName" to normalizedDetails.displayName,
                        "phoneNumber" to normalizedDetails.phoneNumber,
                        "city" to normalizedDetails.city,
                        "address" to normalizedDetails.address,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadServiceCategories(
        user: User,
        includeInactive: Boolean = false
    ): List<ServiceCategory> {
        requireAuthenticatedSession(user)
        return try {
            val collection = firestore.collection(SERVICE_CATEGORIES_COLLECTION)
            val query = if (includeInactive) {
                collection
            } else {
                collection.whereEqualTo("status", ACTIVE_STATUS)
            }
            query
                .get()
                .await()
                .documents
                .mapNotNull { document ->
                    document.data?.let {
                        if (includeInactive) {
                            UserFirestoreMapper.serviceCategoryWithStatusFromFirestore(
                                document.id,
                                it
                            )
                        } else {
                            UserFirestoreMapper.serviceCategoryFromFirestore(document.id, it)
                        }
                    }
                }
                .sortedBy { it.name.lowercase() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadAdminServiceCategories(adminUser: User): List<ServiceCategory> {
        requireAdminSession(adminUser)
        return try {
            firestore.collection(SERVICE_CATEGORIES_COLLECTION)
                .get()
                .await()
                .documents
                .map { document ->
                    document.data?.let {
                        UserFirestoreMapper.serviceCategoryWithStatusFromFirestore(
                            document.id,
                            it
                        )
                    } ?: throw TechnicianOperationException(
                        "A saved service category is invalid."
                    )
                }
                .sortedBy { it.name.lowercase() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun createAdminServiceCategory(
        adminUser: User,
        name: String,
        description: String?
    ): ServiceCategory {
        requireAdminSession(adminUser)
        val normalizedName = validateServiceCategoryName(name)
        val category = ServiceCategory(
            id = serviceCategoryIdFromName(normalizedName),
            name = normalizedName,
            description = description?.trim()?.takeIf(String::isNotEmpty),
            isActive = true
        )
        return persistAdminServiceCategory(adminUser, category, createOnly = true)
    }

    suspend fun updateAdminServiceCategory(
        adminUser: User,
        category: ServiceCategory
    ): ServiceCategory {
        requireAdminSession(adminUser)
        if (category.id.isBlank() || category.id.length > MAX_SERVICE_CATEGORY_ID_LENGTH) {
            throw TechnicianOperationException("The selected service category is invalid.")
        }
        val normalizedName = validateServiceCategoryName(category.name)
        val description = category.description?.trim()?.takeIf(String::isNotEmpty)
        if (description != null && description.length > MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH) {
            throw TechnicianOperationException(
                "Descriptions must be $MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH characters or fewer."
            )
        }
        if (category.iconName != null &&
            category.iconName.length > MAX_SERVICE_CATEGORY_ICON_NAME_LENGTH
        ) {
            throw TechnicianOperationException(
                "Icon names must be $MAX_SERVICE_CATEGORY_ICON_NAME_LENGTH characters or fewer."
            )
        }
        return persistAdminServiceCategory(
            adminUser,
            category.copy(name = normalizedName, description = description),
            createOnly = false
        )
    }

    suspend fun setAdminServiceCategoryActive(
        adminUser: User,
        categoryId: String,
        isActive: Boolean
    ): ServiceCategory {
        requireAdminSession(adminUser)
        if (categoryId.isBlank() || categoryId.length > MAX_SERVICE_CATEGORY_ID_LENGTH) {
            throw TechnicianOperationException("The selected service category is invalid.")
        }
        val reference = firestore.collection(SERVICE_CATEGORIES_COLLECTION).document(categoryId)
        return try {
            firestore.runTransaction { transaction ->
                val document = transaction.get(reference)
                val category = document.data?.let {
                    UserFirestoreMapper.serviceCategoryWithStatusFromFirestore(document.id, it)
                } ?: throw TechnicianOperationException(
                    "This service category no longer exists or is invalid."
                )
                transaction.update(
                    reference,
                    mapOf(
                        "status" to if (isActive) ACTIVE_STATUS else INACTIVE_STATUS,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                category.copy(isActive = isActive)
            }.await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private suspend fun persistAdminServiceCategory(
        adminUser: User,
        category: ServiceCategory,
        createOnly: Boolean
    ): ServiceCategory {
        requireAdminSession(adminUser)
        if (category.description != null &&
            category.description.length > MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH
        ) {
            throw TechnicianOperationException(
                "Descriptions must be $MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH characters or fewer."
            )
        }
        if (category.iconName != null &&
            category.iconName.length > MAX_SERVICE_CATEGORY_ICON_NAME_LENGTH
        ) {
            throw TechnicianOperationException(
                "Icon names must be $MAX_SERVICE_CATEGORY_ICON_NAME_LENGTH characters or fewer."
            )
        }
        val normalizedName = normalizeServiceCategoryName(category.name)
        try {
            val nameKey = serviceCategoryNameKey(normalizedName)
            val collection = firestore.collection(SERVICE_CATEGORIES_COLLECTION)
            val reference = collection.document(category.id)
            val currentForName = if (createOnly) null else reference.get().await()
            if (!createOnly && currentForName?.exists() != true) {
                throw TechnicianOperationException(
                    "This service category no longer exists. Refresh and try again."
                )
            }
            val nameChanged = currentForName == null ||
                serviceCategoryNameKey(currentForName.getString("categoryName").orEmpty()) !=
                nameKey
            val duplicate = nameChanged && collection.get()
                .await()
                .documents
                .any { document ->
                    document.id != category.id &&
                        document.getString("categoryName")
                            ?.let(::serviceCategoryNameKey) == nameKey
                }
            if (duplicate) {
                throw TechnicianOperationException(
                    "A service category with this name already exists."
                )
            }

            val isActive = firestore.runTransaction { transaction ->
                val current = transaction.get(reference)
                if (createOnly && current.exists()) {
                    throw TechnicianOperationException(
                        "A service category with this name or ID already exists."
                    )
                }
                if (!createOnly && !current.exists()) {
                    throw TechnicianOperationException(
                        "This service category no longer exists. Refresh and try again."
                    )
                }
                val createdAt = if (current.exists()) {
                    current.get("createdAt") ?: FieldValue.serverTimestamp()
                } else {
                    FieldValue.serverTimestamp()
                }
                val isActive = if (createOnly) {
                    category.isActive
                } else {
                    when (current.getString("status")) {
                        ACTIVE_STATUS -> true
                        INACTIVE_STATUS -> false
                        else -> throw TechnicianOperationException(
                            "This service category has an invalid availability status."
                        )
                    }
                }
                transaction.set(
                    reference,
                    mapOf(
                        "categoryName" to normalizedName,
                        "description" to category.description,
                        "iconName" to category.iconName,
                        "status" to if (isActive) ACTIVE_STATUS else INACTIVE_STATUS,
                        "createdAt" to createdAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                isActive
            }.await()
            return category.copy(name = normalizedName, isActive = isActive)
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private fun validateServiceCategoryName(value: String): String {
        val name = normalizeServiceCategoryName(value)
        if (name.isBlank()) {
            throw TechnicianOperationException("Enter a service category name.")
        }
        if (name.length > MAX_SERVICE_CATEGORY_NAME_LENGTH) {
            throw TechnicianOperationException(
                "Category names must be $MAX_SERVICE_CATEGORY_NAME_LENGTH characters or fewer."
            )
        }
        return name
    }

    private fun normalizeServiceCategoryName(value: String): String =
        value.trim().replace(Regex("\\s+"), " ")

    private fun serviceCategoryNameKey(value: String): String =
        normalizeServiceCategoryName(value).lowercase(Locale.ROOT)

    private fun serviceCategoryIdFromName(name: String): String {
        val id = name.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), "-")
            .trim('-')
            .take(MAX_SERVICE_CATEGORY_ID_LENGTH)
            .trimEnd('-')
        if (id.isBlank()) {
            throw TechnicianOperationException(
                "Choose a name containing letters or numbers so it can be used as a category ID."
            )
        }
        return id
    }

    suspend fun loadPublicTechnicianProfiles(user: User): List<TechnicianProfile> {
        requireAuthenticatedSession(user)
        return try {
            firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                .whereEqualTo(DIRECTORY_ELIGIBLE_FIELD, true)
                .get()
                .await()
                .documents
                .mapNotNull { document ->
                    document.data?.let(UserFirestoreMapper::technicianProfileFromFirestore)
                }
                .filter(TechnicianProfile::isComplete)
                .sortedWith(
                    compareBy<TechnicianProfile>(
                        { it.availabilityStatus.discoveryOrder },
                        { it.displayName.orEmpty().lowercase() }
                    )
                )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadPublicTechnicianProfilePage(
        user: User,
        pageSize: Int = DIRECTORY_PAGE_SIZE,
        lastDocument: DocumentSnapshot? = null
    ): TechnicianProfilePage {
        requireAuthenticatedSession(user)
        if (pageSize !in 1..MAX_DIRECTORY_PAGE_SIZE) {
            throw TechnicianOperationException(
                "Technician page size must be between 1 and $MAX_DIRECTORY_PAGE_SIZE."
            )
        }

        return try {
            var query = firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                .whereEqualTo(DIRECTORY_ELIGIBLE_FIELD, true)
                .orderBy(FieldPath.documentId())
                .limit((pageSize + 1).toLong())
            if (lastDocument != null) {
                query = query.startAfter(lastDocument)
            }

            val documents = query.get().await().documents
            val pageDocuments = documents.take(pageSize)
            val profiles = pageDocuments.mapNotNull { document ->
                document.data
                    ?.let(UserFirestoreMapper::technicianProfileFromFirestore)
                    ?.takeIf(TechnicianProfile::isComplete)
            }.sortedWith(
                compareBy<TechnicianProfile>(
                    { it.availabilityStatus.discoveryOrder },
                    { it.displayName.orEmpty().lowercase() }
                )
            )

            TechnicianProfilePage(
                profiles = profiles,
                lastDocument = pageDocuments.lastOrNull(),
                hasMore = documents.size > pageSize
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadApprovedTechnicianFeedback(
        user: User,
        technicianUids: List<String>
    ): Map<String, TechnicianFeedback> {
        requireAuthenticatedSession(user)
        val uniqueUids = technicianUids.filter(String::isNotBlank).distinct()
        if (uniqueUids.isEmpty()) return emptyMap()

        return try {
            val reviews = uniqueUids.chunked(MAX_TECHNICIAN_UIDS_PER_REVIEW_QUERY)
                .flatMap { uidBatch ->
                    firestore.collection(REVIEWS_COLLECTION)
                        .whereEqualTo(
                            "moderationStatus",
                            ReviewModerationStatus.APPROVED.name
                        )
                        .whereIn("technicianUid", uidBatch)
                        .get()
                        .await()
                        .documents
                        .map { document ->
                            val review = document.data?.let {
                                UserFirestoreMapper.customerReviewFromFirestore(
                                    document.id,
                                    it
                                )
                            } ?: throw TechnicianOperationException(
                                "An approved technician review is invalid."
                            )
                            if (review.moderationStatus != ReviewModerationStatus.APPROVED ||
                                review.technicianUid !in uidBatch
                            ) {
                                throw TechnicianOperationException(
                                    "An approved technician review does not match the query."
                                )
                            }
                            review
                        }
                }

            reviews.groupBy { it.technicianUid }
                .mapValues { (_, technicianReviews) ->
                    TechnicianFeedback.fromReviews(technicianReviews)
                }
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadCustomerFavoriteTechnicianUids(user: User): List<String> {
        requireCustomerSession(user)
        return try {
            firestore.collection(FAVORITES_COLLECTION)
                .whereEqualTo("customerUid", user.uid)
                .get()
                .await()
                .documents
                .map { document ->
                    val favorite = document.data?.let {
                        UserFirestoreMapper.technicianFavoriteFromFirestore(document.id, it)
                    } ?: throw TechnicianOperationException(
                        "A saved technician favorite is invalid."
                    )
                    if (favorite.customerUid != user.uid || favorite.favoriteId != document.id) {
                        throw TechnicianOperationException(
                            "A saved technician favorite does not match your account."
                        )
                    }
                    favorite
                }
                .sortedByDescending(TechnicianFavorite::createdAtMillis)
                .map(TechnicianFavorite::technicianUid)
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadFavoriteTechnicianProfiles(
        user: User,
        technicianUids: List<String>
    ): List<TechnicianProfile> {
        requireCustomerSession(user)
        val uniqueUids = technicianUids.filter(String::isNotBlank).distinct()
        if (uniqueUids.isEmpty()) return emptyList()

        return try {
            val profilesByUid = uniqueUids.chunked(MAX_TECHNICIAN_UIDS_PER_REVIEW_QUERY)
                .flatMap { uidBatch ->
                    firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                        .whereEqualTo(DIRECTORY_ELIGIBLE_FIELD, true)
                        .whereIn("uid", uidBatch)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { document ->
                            val profile = document.data
                                ?.let(UserFirestoreMapper::technicianProfileFromFirestore)
                                ?: return@mapNotNull null
                            if (profile.uid != document.id ||
                                profile.uid !in uidBatch ||
                                !profile.isComplete
                            ) {
                                throw TechnicianOperationException(
                                    "A saved technician profile is invalid."
                                )
                            }
                            profile
                        }
                }
                .associateBy(TechnicianProfile::uid)
            uniqueUids.mapNotNull(profilesByUid::get)
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun addTechnicianFavorite(user: User, technicianUid: String) {
        requireCustomerSession(user)
        if (technicianUid.isBlank() || technicianUid == user.uid) {
            throw TechnicianOperationException("Choose a valid technician profile to save.")
        }

        val favorite = TechnicianFavorite(
            customerUid = user.uid,
            technicianUid = technicianUid,
            createdAtMillis = System.currentTimeMillis()
        )
        val reference = firestore.collection(FAVORITES_COLLECTION).document(favorite.favoriteId)
        try {
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(reference)
                if (snapshot.exists()) {
                    val savedFavorite = snapshot.data?.let {
                        UserFirestoreMapper.technicianFavoriteFromFirestore(snapshot.id, it)
                    } ?: throw TechnicianOperationException(
                        "The saved technician favorite is invalid."
                    )
                    if (savedFavorite.customerUid != user.uid ||
                        savedFavorite.technicianUid != technicianUid
                    ) {
                        throw TechnicianOperationException(
                            "The saved technician favorite does not match your account."
                        )
                    }
                } else {
                    val data = UserFirestoreMapper.toFirestoreMap(favorite).toMutableMap().apply {
                        put("createdAt", FieldValue.serverTimestamp())
                    }
                    transaction.set(reference, data)
                }
            }.await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun removeTechnicianFavorite(user: User, technicianUid: String) {
        requireCustomerSession(user)
        if (technicianUid.isBlank() || technicianUid == user.uid) {
            throw TechnicianOperationException("Choose a valid technician favorite to remove.")
        }
        try {
            firestore.collection(FAVORITES_COLLECTION)
                .document(technicianFavoriteDocumentId(user.uid, technicianUid))
                .delete()
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadCustomerReview(user: User, technicianUid: String): TechnicianReview? {
        requireCustomerSession(user)
        val reference = customerReviewReference(user.uid, technicianUid)
        return try {
            val snapshot = reference.get().await()
            if (!snapshot.exists()) return null
            val review = snapshot.data?.let {
                UserFirestoreMapper.customerReviewFromFirestore(snapshot.id, it)
            } ?: throw TechnicianOperationException("Your saved review is invalid.")
            if (review.reviewId != snapshot.id ||
                review.customerUid != user.uid ||
                review.technicianUid != technicianUid
            ) {
                throw TechnicianOperationException("Your saved review does not match this profile.")
            }
            review
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun saveCustomerReview(
        user: User,
        technicianUid: String,
        rating: Int,
        comment: String?,
        customerAttestedService: Boolean
    ): TechnicianReview {
        requireCustomerSession(user)
        if (technicianUid.isBlank() || technicianUid == user.uid) {
            throw TechnicianOperationException("Choose a valid technician profile to review.")
        }
        if (rating !in 1..5) {
            throw TechnicianOperationException("Choose a rating from 1 to 5 stars.")
        }
        if (!customerAttestedService) {
            throw TechnicianOperationException("Confirm that you received service before submitting.")
        }
        val cleanedComment = comment?.trim()?.takeIf(String::isNotEmpty)
        if (cleanedComment != null && cleanedComment.length > MAX_REVIEW_COMMENT_LENGTH) {
            throw TechnicianOperationException(
                "Feedback must be $MAX_REVIEW_COMMENT_LENGTH characters or fewer."
            )
        }

        val reference = customerReviewReference(user.uid, technicianUid)
        val adminNotificationReference = notificationReference("admin_review_${reference.id}")
        return try {
            val reviewResult = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(reference)
                val adminNotification = transaction.get(adminNotificationReference)
                val now = System.currentTimeMillis()
                val result = if (snapshot.exists()) {
                    val existing = snapshot.data?.let {
                        UserFirestoreMapper.customerReviewFromFirestore(snapshot.id, it)
                    } ?: throw TechnicianOperationException("Your saved review is invalid.")
                    if (existing.customerUid != user.uid ||
                        existing.technicianUid != technicianUid ||
                        existing.reviewId != snapshot.id
                    ) {
                        throw TechnicianOperationException(
                            "Your saved review does not match this profile."
                        )
                    }
                    transaction.update(
                        reference,
                        mapOf(
                            "customerAttestedService" to true,
                            "rating" to rating,
                            "comment" to cleanedComment,
                            "moderationStatus" to ReviewModerationStatus.PENDING.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    existing.copy(
                        customerAttestedService = true,
                        rating = rating,
                        comment = cleanedComment,
                        moderationStatus = ReviewModerationStatus.PENDING,
                        updatedAtMillis = now
                    )
                } else {
                    val review = TechnicianReview(
                        reviewId = reference.id,
                        customerUid = user.uid,
                        technicianUid = technicianUid,
                        customerAttestedService = true,
                        rating = rating,
                        comment = cleanedComment,
                        moderationStatus = ReviewModerationStatus.PENDING,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                    val data = UserFirestoreMapper.toFirestoreMap(review).toMutableMap().apply {
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    transaction.set(reference, data)
                    review
                }
                if (!adminNotification.exists()) {
                    transaction.set(
                        adminNotificationReference,
                        notificationData(
                            notificationId = adminNotificationReference.id,
                            recipientUid = ADMIN_NOTIFICATION_RECIPIENT,
                            title = "New Customer Review",
                            message = "A customer submitted a review for a technician.",
                            type = "ADMIN_ALERT",
                            sourceType = "REVIEW_SUBMITTED",
                            sourceId = reference.id,
                            sourceUid = user.uid,
                            adminBroadcast = true
                        )
                    )
                }
                result
            }.await()
            return reviewResult
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun deleteCustomerReview(user: User, review: TechnicianReview) {
        requireCustomerSession(user)
        if (review.customerUid != user.uid ||
            review.reviewId != customerReviewDocumentId(user.uid, review.technicianUid)
        ) {
            throw TechnicianOperationException("You can only delete your own review.")
        }
        try {
            customerReviewReference(user.uid, review.technicianUid).delete().await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadPendingReviews(user: User): List<TechnicianReview> {
        requireAdminSession(user)
        return try {
            firestore.collection(REVIEWS_COLLECTION)
                .whereEqualTo("moderationStatus", ReviewModerationStatus.PENDING.name)
                .limit(MAX_PENDING_REVIEWS.toLong())
                .get()
                .await()
                .documents
                .map { document ->
                    val review = document.data?.let {
                        UserFirestoreMapper.customerReviewFromFirestore(document.id, it)
                    } ?: throw TechnicianOperationException(
                        "A pending customer review is invalid."
                    )
                    if (review.reviewId != document.id ||
                        review.moderationStatus != ReviewModerationStatus.PENDING
                    ) {
                        throw TechnicianOperationException(
                            "A pending customer review does not match the moderation queue."
                        )
                    }
                    review
                }
                .sortedBy(TechnicianReview::createdAtMillis)
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun moderateCustomerReview(
        user: User,
        review: TechnicianReview,
        decision: ReviewModerationStatus
    ) {
        requireAdminSession(user)
        if (decision !in setOf(ReviewModerationStatus.APPROVED, ReviewModerationStatus.REJECTED)) {
            throw TechnicianOperationException("Choose approve or reject for this review.")
        }
        if (review.reviewId != customerReviewDocumentId(
                review.customerUid,
                review.technicianUid
            )
        ) {
            throw TechnicianOperationException("The selected review is invalid.")
        }
        try {
            val reviewReference = firestore.collection(REVIEWS_COLLECTION)
                .document(review.reviewId)
            val notificationId = "technician_review_${review.reviewId}_${decision.name}"
            val notificationType = if (decision == ReviewModerationStatus.APPROVED) {
                "CUSTOMER_REVIEW"
            } else {
                "REVIEW_MODERATION"
            }
            val notificationTitle = if (decision == ReviewModerationStatus.APPROVED) {
                "New Customer Review"
            } else {
                "Review Rejected"
            }
            val notificationMessage = if (decision == ReviewModerationStatus.APPROVED) {
                "A customer review has been approved and published to your profile."
            } else {
                "A customer review on your profile was rejected by an administrator."
            }
            firestore.batch()
                .update(
                    reviewReference,
                    mapOf(
                        "moderationStatus" to decision.name,
                        "reviewedByUid" to user.uid,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .set(
                    notificationReference(notificationId),
                    notificationData(
                        notificationId = notificationId,
                        recipientUid = review.technicianUid,
                        title = notificationTitle,
                        message = notificationMessage,
                        type = notificationType,
                        sourceType = "REVIEW_DECISION",
                        sourceId = review.reviewId,
                        sourceUid = user.uid,
                        eventStatus = decision.name
                    )
                )
                .commit()
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadAdminVerificationSubmissions(
        adminUser: User
    ): List<AdminVerificationSubmission> {
        requireAdminSession(adminUser)
        return try {
            val requests = firestore.collection(VERIFICATION_REQUESTS_COLLECTION)
                .orderBy("submittedAt", Query.Direction.DESCENDING)
                .get()
                .await()
                .documents
                .map { document ->
                    val request = document.data?.let(
                        UserFirestoreMapper::verificationRequestFromFirestore
                    ) ?: throw TechnicianOperationException(
                        "A saved technician verification submission is invalid."
                    )
                    if (request.requestId != document.id) {
                        throw TechnicianOperationException(
                            "A verification submission does not match its Firestore record."
                        )
                    }
                    request
                }

            val technicianUids = requests
                .map(TechnicianVerificationRequest::technicianUid)
                .distinct()
            val userDocuments = loadAdminDocuments(USERS_COLLECTION, technicianUids)
            val profileDocuments = loadAdminDocuments(
                TECHNICIAN_PROFILES_COLLECTION,
                technicianUids
            )
            requests.map { request ->
                val userDocument = userDocuments[request.technicianUid]
                    ?: throw TechnicianOperationException(
                        "A verification submission references a missing technician account."
                    )
                val technician = userDocument.data?.let(UserFirestoreMapper::userFromFirestore)
                    ?: throw TechnicianOperationException(
                        "A technician account referenced by a verification submission is invalid."
                    )
                if (technician.uid != request.technicianUid ||
                    technician.role != UserRole.TECHNICIAN
                ) {
                    throw TechnicianOperationException(
                        "A verification submission does not match its technician account."
                    )
                }
                val profileDocument = profileDocuments[request.technicianUid]
                val profile = profileDocument?.data?.let(
                    UserFirestoreMapper::technicianProfileFromFirestore
                )
                if (profileDocument != null &&
                    (profile == null || profile.uid != request.technicianUid)
                ) {
                    throw TechnicianOperationException(
                        "A technician profile referenced by a verification submission is invalid."
                    )
                }
                AdminVerificationSubmission(
                    request = request,
                    technician = technician,
                    profile = profile
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun reviewAdminVerificationSubmission(
        adminUser: User,
        requestId: String,
        decision: VerificationStatus,
        rejectionReason: String? = null
    ): TechnicianVerificationRequest {
        requireAdminSession(adminUser)
        if (requestId.isBlank() || requestId.length > MAX_FILE_NAME_LENGTH) {
            throw TechnicianOperationException("The selected verification submission is invalid.")
        }
        if (decision !in setOf(VerificationStatus.APPROVED, VerificationStatus.REJECTED)) {
            throw TechnicianOperationException("Choose approve or reject for this submission.")
        }
        val normalizedReason = rejectionReason?.trim()
        if (decision == VerificationStatus.REJECTED &&
            (normalizedReason.isNullOrBlank() ||
                normalizedReason.length > MAX_VERIFICATION_REJECTION_REASON_LENGTH)
        ) {
            throw TechnicianOperationException(
                "Enter a rejection reason of no more than $MAX_VERIFICATION_REJECTION_REASON_LENGTH characters."
            )
        }

        val requestReference = firestore.collection(VERIFICATION_REQUESTS_COLLECTION)
            .document(requestId)
        val reviewedAtMillis = System.currentTimeMillis()
        val reviewReason = if (decision == VerificationStatus.REJECTED) {
            normalizedReason
        } else {
            null
        }
        return try {
            val reviewResult = firestore.runTransaction { transaction ->
                val document = transaction.get(requestReference)
                val request = document.data?.let(
                    UserFirestoreMapper::verificationRequestFromFirestore
                ) ?: throw TechnicianOperationException(
                    "The selected verification submission no longer exists or is invalid."
                )
                if (request.requestId != document.id ||
                    request.status != VerificationStatus.PENDING
                ) {
                    throw TechnicianOperationException(
                        "This verification submission has already been reviewed."
                    )
                }

                val profileRef = firestore.collection(TECHNICIAN_PROFILES_COLLECTION).document(request.technicianUid)
                val profileDoc = transaction.get(profileRef)
                val profile = profileDoc.data?.let(UserFirestoreMapper::technicianProfileFromFirestore)
                val userDoc = transaction.get(firestore.collection(USERS_COLLECTION).document(request.technicianUid))
                val isAccountActive = userDoc.getString("accountStatus") == AccountStatus.ACTIVE.name
                val isDiscoverable = decision == VerificationStatus.APPROVED && isAccountActive && (profile?.isComplete == true)

                val updatedRequest = request.copy(
                    status = decision,
                    rejectionReason = reviewReason,
                    reviewedByUid = adminUser.uid,
                    reviewedAtMillis = reviewedAtMillis
                )
                transaction.update(
                    requestReference,
                    mapOf(
                        "status" to decision.name,
                        "rejectionReason" to reviewReason,
                        "reviewedByUid" to adminUser.uid,
                        "reviewedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (profileDoc.exists()) {
                    transaction.update(profileRef, "isDiscoverable", isDiscoverable)
                }
                val notificationId =
                    "technician_verification_${request.requestId}_${decision.name}"
                transaction.set(
                    notificationReference(notificationId),
                    notificationData(
                        notificationId = notificationId,
                        recipientUid = request.technicianUid,
                        title = if (decision == VerificationStatus.APPROVED) {
                            "Verification Approved"
                        } else {
                            "Verification Rejected"
                        },
                        message = if (decision == VerificationStatus.APPROVED) {
                            "Your verification submission has been approved."
                        } else {
                            "Your verification submission was rejected. Reason: ${reviewReason ?: "None provided"}"
                        },
                        type = "VERIFICATION_UPDATE",
                        sourceType = "VERIFICATION_DECISION",
                        sourceId = request.requestId,
                        sourceUid = adminUser.uid,
                        eventStatus = decision.name
                    )
                )

                updatedRequest
            }.await()
            return reviewResult
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadSignedVerificationDocumentUrl(
        adminUser: User,
        requestId: String,
        storagePath: String
    ): String {
        requireAdminSession(adminUser)
        if (requestId.isBlank() || storagePath.isBlank()) {
            throw TechnicianOperationException("The verification document reference is invalid.")
        }
        return try {
            val response = functions.getHttpsCallable(SIGNED_VERIFICATION_URL_CALLABLE)
                .call(mapOf("requestId" to requestId, "storagePath" to storagePath))
                .await()
                .data as? Map<*, *>
                ?: throw TechnicianOperationException(
                    "The verification document service returned an invalid response."
                )
            val url = response["signedUrl"] as? String
                ?: throw TechnicianOperationException(
                    "The verification document service returned an invalid URL."
                )
            val parsedUrl = Uri.parse(url)
            if (parsedUrl.scheme != "https" ||
                parsedUrl.host != "api.cloudinary.com"
            ) {
                throw TechnicianOperationException(
                    "The verification document service returned an unsafe URL."
                )
            }
            url
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private suspend fun loadAdminDocuments(
        collectionName: String,
        documentIds: List<String>
    ): Map<String, DocumentSnapshot> =
        documentIds.distinct()
            .chunked(ADMIN_DOCUMENT_LOOKUP_BATCH_SIZE)
            .flatMap { batch ->
                firestore.collection(collectionName)
                    .whereIn(FieldPath.documentId(), batch)
                    .get()
                    .await()
                    .documents
            }
            .associateBy { it.id }

    suspend fun loadAdminUsers(adminUser: User): List<User> {
        requireAdminSession(adminUser)
        return try {
            val users = firestore.collection(USERS_COLLECTION)
                .whereIn(
                    "role",
                    listOf(UserRole.CUSTOMER.name, UserRole.TECHNICIAN.name)
                )
                .get()
                .await()
                .documents
                .map { document ->
                    val account = document.data?.let(UserFirestoreMapper::userFromFirestore)
                        ?: throw TechnicianOperationException(
                            "A saved customer or technician account is invalid."
                        )
                    if (account.uid != document.id ||
                        account.role !in setOf(UserRole.CUSTOMER, UserRole.TECHNICIAN)
                    ) {
                        throw TechnicianOperationException(
                            "A saved account does not match its Firestore record."
                        )
                    }
                    account
                }

            val missingEmailUids = users
                .filter { it.email.isNullOrBlank() }
                .map(User::uid)
            val resolvedEmails = mutableMapOf<String, String>()
            if (missingEmailUids.isNotEmpty()) {
                try {
                    missingEmailUids.chunked(ADMIN_EMAIL_SYNC_BATCH_SIZE).forEach { batch ->
                        resolvedEmails.putAll(syncAdminAccountEmails(batch))
                    }
                } catch (_: Exception) {
                    // Cloud Function not deployed — skip email enrichment gracefully.
                    // Emails stored in Firestore at registration are still shown.
                }
            }

            users.map { account ->
                account.copy(email = account.email?.takeIf(String::isNotBlank)
                    ?: resolvedEmails[account.uid])
            }.sortedBy { it.displayName.lowercase() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun updateAdminManagedAccountStatus(
        adminUser: User,
        targetUid: String,
        newStatus: AccountStatus
    ) {
        requireAdminSession(adminUser)
        if (targetUid.isBlank() || targetUid == adminUser.uid) {
            throw TechnicianOperationException("Choose a valid customer or technician account.")
        }
        if (newStatus !in setOf(AccountStatus.ACTIVE, AccountStatus.DEACTIVATED)) {
            throw TechnicianOperationException("Only account deactivation or reactivation is supported.")
        }

        val accountReference = firestore.collection(USERS_COLLECTION).document(targetUid)
        try {
            val accountDoc = accountReference.get().await()
            val role = accountDoc.getString("role")
            if (role == UserRole.TECHNICIAN.name && newStatus == AccountStatus.ACTIVE) {
                val verificationDocs = firestore.collection(VERIFICATION_REQUESTS_COLLECTION)
                    .whereEqualTo("technicianUid", targetUid)
                    .get()
                    .await()
                if (verificationDocs.isEmpty) {
                    throw TechnicianOperationException("A technician must submit at least one verification document before the administrator can approve them.")
                }
            }

            val accountStatusEventId = System.currentTimeMillis()
            val notificationId =
                "account_status_${targetUid}_${newStatus.name}_$accountStatusEventId"
            firestore.runTransaction { transaction ->
                val account = transaction.get(accountReference)
                if (!account.exists()) {
                    throw TechnicianOperationException("The selected account no longer exists.")
                }
                val currentRole = account.getString("role")
                if (currentRole != UserRole.CUSTOMER.name && currentRole != UserRole.TECHNICIAN.name) {
                    throw TechnicianOperationException(
                        "Only customer and technician accounts can be managed here."
                    )
                }
                val currentStatus = account.getString("accountStatus")
                    ?.let { status -> AccountStatus.entries.firstOrNull { it.name == status } }
                    ?: throw TechnicianOperationException(
                        "The selected account has an invalid status."
                    )
                val isAllowedTransition = when (newStatus) {
                    AccountStatus.DEACTIVATED ->
                        currentStatus in setOf(
                            AccountStatus.ACTIVE,
                            AccountStatus.PENDING,
                            AccountStatus.SUSPENDED
                        )
                    AccountStatus.ACTIVE ->
                        currentStatus in setOf(
                            AccountStatus.PENDING,
                            AccountStatus.SUSPENDED,
                            AccountStatus.DEACTIVATED
                        )
                    else -> false
                }
                if (!isAllowedTransition) {
                    throw TechnicianOperationException(
                        "The account status has changed. Refresh the account and try again."
                    )
                }

                val profileRef = if (currentRole == UserRole.TECHNICIAN.name) {
                    firestore.collection(TECHNICIAN_PROFILES_COLLECTION).document(targetUid)
                } else {
                    null
                }
                val profileDoc = profileRef?.let { transaction.get(it) }
                val profile = profileDoc?.data?.let(UserFirestoreMapper::technicianProfileFromFirestore)
                val isDiscoverable = newStatus == AccountStatus.ACTIVE &&
                    profile?.isComplete == true

                transaction.update(
                    accountReference,
                    mapOf(
                        "accountStatus" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (profileRef != null && profileDoc?.exists() == true) {
                    transaction.update(profileRef, "isDiscoverable", isDiscoverable)
                }
                transaction.set(
                    notificationReference(notificationId),
                    notificationData(
                        notificationId = notificationId,
                        recipientUid = targetUid,
                        title = if (newStatus == AccountStatus.ACTIVE) {
                            "Account Approved"
                        } else {
                            "Account Status Updated"
                        },
                        message = if (newStatus == AccountStatus.ACTIVE) {
                            "Your account has been approved and is now active."
                        } else {
                            "An administrator changed your account status to ${newStatus.name.lowercase()}."
                        },
                        type = "ACCOUNT_APPROVAL",
                        sourceType = "ACCOUNT_STATUS",
                        sourceId = targetUid,
                        sourceUid = adminUser.uid,
                        eventStatus = newStatus.name
                    )
                )
                true
            }.await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private suspend fun syncAdminAccountEmails(uids: List<String>): Map<String, String> {
        val result = functions.getHttpsCallable(ADMIN_ACCOUNT_EMAILS_CALLABLE)
            .call(mapOf("uids" to uids))
            .await()
            .data as? Map<*, *>
            ?: throw TechnicianOperationException(
                "The account email service returned an invalid response."
            )
        val accounts = result["accounts"] as? List<*>
            ?: throw TechnicianOperationException(
                "The account email service returned an invalid response."
            )
        val expectedUids = uids.toSet()
        val resolvedEmails = mutableMapOf<String, String>()
        val returnedUids = mutableSetOf<String>()
        accounts.forEach { item ->
            val account = item as? Map<*, *>
                ?: throw TechnicianOperationException(
                    "The account email service returned an invalid account."
                )
            val uid = account["uid"] as? String
                ?: throw TechnicianOperationException(
                    "The account email service returned an invalid account ID."
                )
            if (uid !in expectedUids || !returnedUids.add(uid)) {
                throw TechnicianOperationException(
                    "The account email service returned mismatched account details."
                )
            }
            when (val email = account["email"]) {
                null -> Unit
                is String -> resolvedEmails[uid] = email
                else -> throw TechnicianOperationException(
                    "The account email service returned an invalid email address."
                )
            }
        }
        if (returnedUids != expectedUids) {
            throw TechnicianOperationException(
                "The account email service returned incomplete account details."
            )
        }
        return resolvedEmails
    }

    suspend fun loadAdminDashboardStats(user: User): AdminDashboardStats {
        requireAdminSession(user)
        return try {
            coroutineScope {
                val customerCount = async {
                    firestore.collection(USERS_COLLECTION)
                        .whereEqualTo("role", UserRole.CUSTOMER.name)
                        .serverCount()
                }
                val technicianCount = async {
                    firestore.collection(USERS_COLLECTION)
                        .whereEqualTo("role", UserRole.TECHNICIAN.name)
                        .serverCount()
                }
                val approvedTechnicianCount = async {
                    firestore.collection(USERS_COLLECTION)
                        .whereEqualTo("role", UserRole.TECHNICIAN.name)
                        .whereEqualTo("accountStatus", AccountStatus.ACTIVE.name)
                        .serverCount()
                }
                val pendingVerificationCount = async {
                    firestore.collection(VERIFICATION_REQUESTS_COLLECTION)
                        .whereEqualTo("status", VerificationStatus.PENDING.name)
                        .serverCount()
                }
                val suspendedAccountCount = async {
                    firestore.collection(USERS_COLLECTION)
                        .whereIn(
                            "accountStatus",
                            listOf(
                                AccountStatus.SUSPENDED.name,
                                AccountStatus.DEACTIVATED.name
                            )
                        )
                        .serverCount()
                }
                val accountActivities = async { loadRecentAccountActivities() }
                val verificationActivities = async { loadRecentVerificationActivities() }
                val reviewActivities = async { loadRecentReviewActivities() }

                val rawActivities = (
                    accountActivities.await() +
                        verificationActivities.await() +
                        reviewActivities.await()
                    )
                    .sortedByDescending(AdminPlatformActivity::occurredAtMillis)
                    .take(ADMIN_DASHBOARD_ACTIVITY_LIMIT)

                AdminDashboardStats(
                    registeredCustomers = customerCount.await(),
                    registeredTechnicians = technicianCount.await(),
                    approvedTechnicians = approvedTechnicianCount.await(),
                    pendingVerificationSubmissions = pendingVerificationCount.await(),
                    suspendedOrDeactivatedAccounts = suspendedAccountCount.await(),
                    recentActivities = rawActivities
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadAdminUserDisplayNames(
        adminUser: User,
        uids: Collection<String>
    ): Map<String, String> {
        requireAdminSession(adminUser)
        return resolveUserDisplayNames(uids)
    }

    private suspend fun resolveUserDisplayNames(uids: Collection<String>): Map<String, String> {
        val uniqueUids = uids.filter(String::isNotBlank).distinct()
        if (uniqueUids.isEmpty()) return emptyMap()
        return runCatching {
            loadAdminDocuments(USERS_COLLECTION, uniqueUids)
                .mapValues { (_, doc) -> doc.getString("displayName")?.trim().orEmpty() }
                .filterValues(String::isNotEmpty)
        }.getOrDefault(emptyMap())
    }

    private suspend fun loadRecentAccountActivities(): List<AdminPlatformActivity> =
        firestore.collection(USERS_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(ADMIN_DASHBOARD_ACTIVITY_LIMIT.toLong())
            .get()
            .await()
            .documents
            .mapNotNull { document ->
                val role = document.getString("role")
                    ?.takeIf { it == UserRole.CUSTOMER.name || it == UserRole.TECHNICIAN.name }
                    ?: return@mapNotNull null
                val timestamp = document.getTimestamp("createdAt")?.toDate()?.time
                    ?: return@mapNotNull null
                val displayName = document.getString("displayName")
                    ?.takeIf(String::isNotBlank)
                    ?: return@mapNotNull null
                AdminPlatformActivity(
                    id = "account:${document.id}",
                    type = AdminActivityType.ACCOUNT,
                    title = "New ${role.lowercase()} account",
                    description = displayName,
                    occurredAtMillis = timestamp
                )
            }

    private suspend fun loadRecentVerificationActivities(): List<AdminPlatformActivity> {
        val documents = firestore.collection(VERIFICATION_REQUESTS_COLLECTION)
            .orderBy("submittedAt", Query.Direction.DESCENDING)
            .limit(ADMIN_DASHBOARD_ACTIVITY_LIMIT.toLong())
            .get()
            .await()
            .documents
        val namesByUid = resolveUserDisplayNames(
            documents.mapNotNull { it.getString("technicianUid") }
        )
        return documents.mapNotNull { document ->
            val status = document.getString("status") ?: return@mapNotNull null
            val verificationType = document.getString("verificationType")
                ?.lowercase()
                ?.replace('_', ' ')
                ?: return@mapNotNull null
            val technicianUid = document.getString("technicianUid")
                ?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val technicianName = namesByUid[technicianUid] ?: "Technician"
            val submittedAt = document.getTimestamp("submittedAt")?.toDate()?.time
                ?: return@mapNotNull null
            val occurredAt = document.getTimestamp("reviewedAt")?.toDate()?.time
                ?: submittedAt
            val title = when (status) {
                VerificationStatus.PENDING.name -> "Verification submitted"
                VerificationStatus.APPROVED.name -> "Verification approved"
                VerificationStatus.REJECTED.name -> "Verification rejected"
                else -> return@mapNotNull null
            }
            AdminPlatformActivity(
                id = "verification:${document.id}",
                type = AdminActivityType.VERIFICATION,
                title = title,
                description = "${verificationType.replaceFirstChar(Char::uppercase)} · $technicianName",
                occurredAtMillis = occurredAt
            )
        }
    }

    private suspend fun loadRecentReviewActivities(): List<AdminPlatformActivity> {
        val documents = firestore.collection(REVIEWS_COLLECTION)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(ADMIN_DASHBOARD_ACTIVITY_LIMIT.toLong())
            .get()
            .await()
            .documents
        val namesByUid = resolveUserDisplayNames(
            documents.mapNotNull { it.getString("technicianUid") }
        )
        return documents.mapNotNull { document ->
            val status = document.getString("moderationStatus")
                ?: return@mapNotNull null
            val technicianUid = document.getString("technicianUid")
                ?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val technicianName = namesByUid[technicianUid] ?: "Technician"
            val timestamp = document.getTimestamp("updatedAt")?.toDate()?.time
                ?: return@mapNotNull null
            val title = when (status) {
                ReviewModerationStatus.PENDING.name -> "Review submitted"
                ReviewModerationStatus.APPROVED.name -> "Review approved"
                ReviewModerationStatus.REJECTED.name -> "Review rejected"
                else -> return@mapNotNull null
            }
            val rating = document.getLong("rating")?.let { " · $it/5" }.orEmpty()
            AdminPlatformActivity(
                id = "review:${document.id}",
                type = AdminActivityType.REVIEW,
                title = title,
                description = "$technicianName$rating",
                occurredAtMillis = timestamp
            )
        }
    }

    private suspend fun Query.serverCount(): Long =
        count().get(AggregateSource.SERVER).await().count

    suspend fun loadProfile(user: User): TechnicianProfile? {
        requireTechnicianSession(user)
        return try {
            val snapshot = firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                .document(user.uid)
                .get()
                .await()
            snapshot.data?.let(UserFirestoreMapper::technicianProfileFromFirestore)
                ?: if (snapshot.exists()) {
                    throw TechnicianOperationException("The saved technician profile is invalid.")
                } else {
                    null
                }
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadCustomerFeedback(user: User): TechnicianFeedback {
        requireTechnicianSession(user)
        return try {
            val reviews = firestore.collection(REVIEWS_COLLECTION)
                .whereEqualTo("technicianUid", user.uid)
                .get()
                .await()
                .documents
                .map { document ->
                    val review = document.data?.let {
                        UserFirestoreMapper.customerReviewFromFirestore(document.id, it)
                    } ?: throw TechnicianOperationException(
                        "A saved customer review is invalid. Contact support."
                    )
                    if (review.reviewId != document.id || review.technicianUid != user.uid) {
                        throw TechnicianOperationException(
                            "A customer review does not match your account."
                        )
                    }
                    review
                }
            TechnicianFeedback.fromReviews(reviews)
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadPortfolioImages(
        user: User,
        technicianUid: String = user.uid
    ): List<TechnicianPortfolioImage> {
        requireAuthenticatedSession(user)
        if (technicianUid.isBlank()) {
            throw TechnicianOperationException("The technician profile could not be found.")
        }
        return try {
            firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                .document(technicianUid)
                .collection(PORTFOLIO_IMAGES_COLLECTION)
                .get()
                .await()
                .documents
                .mapNotNull { document ->
                    document.data?.let(UserFirestoreMapper::portfolioImageFromFirestore)
                        ?.takeIf { image ->
                            image.imageId == document.id &&
                                image.storagePath == portfolioStoragePath(technicianUid, document.id)
                        }
                }
                .sortedByDescending { it.createdAtMillis }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun uploadPortfolioImage(
        user: User,
        uri: Uri,
        contentType: String,
        sizeBytes: Long,
        onProgress: (Int) -> Unit
    ): TechnicianPortfolioImage {
        requireTechnicianSession(user)
        if (contentType !in SUPPORTED_PORTFOLIO_IMAGE_TYPES ||
            sizeBytes !in 1L..MAX_PORTFOLIO_IMAGE_SIZE_BYTES.toLong()
        ) {
            throw TechnicianOperationException(
                "Choose a JPEG, PNG, or WebP image no larger than 5 MB."
            )
        }

        val imageDocument = firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
            .document(user.uid)
            .collection(PORTFOLIO_IMAGES_COLLECTION)
            .document()
        var uploadedAsset: CloudinaryUploadResult? = null
        var metadataSaved = false

        suspend fun rollbackUploadedImage(asset: CloudinaryUploadResult) {
            var cleanupFailure: Exception? = null
            try {
                if (imageDocument.get().await().exists()) {
                    imageDocument.delete().await()
                }
            } catch (error: Exception) {
                cleanupFailure = error
            }
            asset.deleteToken?.let { token ->
                try {
                    storageService.deleteByToken(token)
                } catch (error: Exception) {
                    if (cleanupFailure == null) cleanupFailure = error
                    else cleanupFailure.addSuppressed(error)
                }
            }
            cleanupFailure?.let { throw it }
        }

        try {
            val uploadResult = storageService.uploadPortfolioImage(
                uri = uri,
                imageId = imageDocument.id,
                contentType = contentType,
                sizeBytes = sizeBytes,
                ownerUid = user.uid,
                onProgress = onProgress
            )
            uploadedAsset = uploadResult

            val image = TechnicianPortfolioImage(
                imageId = imageDocument.id,
                storagePath = uploadResult.publicId,
                downloadUrl = uploadResult.secureUrl,
                contentType = contentType,
                sizeBytes = sizeBytes,
                createdAtMillis = System.currentTimeMillis()
            )
            imageDocument.set(UserFirestoreMapper.toFirestoreMap(image)).await()
            metadataSaved = true
            return image
        } catch (error: CancellationException) {
            uploadedAsset?.let { asset ->
                if (!metadataSaved) {
                    withContext(NonCancellable) {
                        try {
                            rollbackUploadedImage(asset)
                        } catch (cleanupError: Exception) {
                            error.addSuppressed(cleanupError)
                        }
                    }
                }
            }
            throw error
        } catch (error: Exception) {
            uploadedAsset?.let { asset ->
                if (!metadataSaved) {
                    try {
                        rollbackUploadedImage(asset)
                    } catch (cleanupError: Exception) {
                        throw TechnicianOperationException(
                            "The image uploaded, but saving its details failed and the uploaded file could not be cleaned up.",
                            cleanupError
                        )
                    }
                }
            }
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun deletePortfolioImage(
        user: User,
        image: TechnicianPortfolioImage
    ) {
        requireTechnicianSession(user)
        if (image.imageId.isBlank() ||
            image.storagePath != portfolioStoragePath(user.uid, image.imageId)
        ) {
            throw TechnicianOperationException("The portfolio image reference is invalid.")
        }
        try {
            firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                .document(user.uid)
                .collection(PORTFOLIO_IMAGES_COLLECTION)
                .document(image.imageId)
                .delete()
                .await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun loadVerificationRequests(
        user: User
    ): List<TechnicianVerificationRequest> {
        requireTechnicianSession(user)
        return try {
            firestore.collection(VERIFICATION_REQUESTS_COLLECTION)
                .whereEqualTo("technicianUid", user.uid)
                .get()
                .await()
                .documents
                .map { document ->
                    val request = document.data?.let(
                        UserFirestoreMapper::verificationRequestFromFirestore
                    ) ?: throw TechnicianOperationException(
                        "A saved verification request is invalid. Contact support."
                    )
                    if (request.requestId != document.id || request.technicianUid != user.uid) {
                        throw TechnicianOperationException(
                            "A saved verification request does not match your account."
                        )
                    }
                    request
                }
                .sortedByDescending { it.submittedAtMillis }
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun submitVerificationRequest(
        user: User,
        type: VerificationType,
        documents: List<VerificationDocumentUpload>,
        onProgress: (Int) -> Unit
    ): TechnicianVerificationRequest {
        requireTechnicianSession(user)
        if (documents.isEmpty() || documents.size > MAX_VERIFICATION_DOCUMENTS ||
            documents.any {
                it.fileName.isBlank() || it.fileName.length > MAX_FILE_NAME_LENGTH ||
                    it.fileName.any(Char::isISOControl) ||
                    it.contentType !in SUPPORTED_VERIFICATION_DOCUMENT_TYPES ||
                    it.sizeBytes !in 1L..MAX_VERIFICATION_DOCUMENT_SIZE_BYTES.toLong()
            }
        ) {
            throw TechnicianOperationException(
                "Choose 1 to $MAX_VERIFICATION_DOCUMENTS PDF, JPEG, PNG, or WebP documents, each no larger than 10 MB."
            )
        }
        val latestRequest = loadVerificationRequests(user)
            .firstOrNull { it.verificationType == type }
        when (latestRequest?.status) {
            VerificationStatus.PENDING ->
                throw TechnicianOperationException("Your ${type.displayName.lowercase()} verification is already pending review.")
            VerificationStatus.APPROVED ->
                throw TechnicianOperationException("Your ${type.displayName.lowercase()} verification is already approved.")
            VerificationStatus.REJECTED, null -> Unit
        }

        val requestDocument = firestore.collection(VERIFICATION_REQUESTS_COLLECTION).document()
        val uploadedAssets = mutableListOf<CloudinaryUploadResult>()
        var completedBytes = 0L
        val totalBytes = documents.sumOf { it.sizeBytes }
        try {
            val metadataDocuments = documents.map { document ->
                val fileId = UUID.randomUUID().toString()
                val completedBeforeThisFile = completedBytes
                val uploadResult = storageService.uploadVerificationDocument(
                    uri = document.uri,
                    requestId = requestDocument.id,
                    fileId = fileId,
                    fileName = document.fileName,
                    contentType = document.contentType,
                    sizeBytes = document.sizeBytes,
                    ownerUid = user.uid,
                    onProgress = { filePercent ->
                        if (totalBytes > 0) {
                            val currentFileBytes = document.sizeBytes * filePercent / 100L
                            val transferred = completedBeforeThisFile + currentFileBytes
                            onProgress((transferred * 100 / totalBytes).toInt().coerceIn(0, 100))
                        }
                    }
                )
                uploadedAssets += uploadResult
                completedBytes += document.sizeBytes
                VerificationDocumentMetadata(
                    fileName = document.fileName,
                    contentType = document.contentType,
                    sizeBytes = document.sizeBytes,
                    storagePath = uploadResult.publicId
                )
            }
            val request = TechnicianVerificationRequest(
                requestId = requestDocument.id,
                technicianUid = user.uid,
                verificationType = type,
                documents = metadataDocuments,
                status = VerificationStatus.PENDING,
                submittedAtMillis = System.currentTimeMillis()
            )
            val notificationId = "admin_verification_${user.uid}_${request.requestId}"
            firestore.batch()
                .set(requestDocument, UserFirestoreMapper.toFirestoreMap(request))
                .set(
                    notificationReference(notificationId),
                    notificationData(
                        notificationId = notificationId,
                        recipientUid = ADMIN_NOTIFICATION_RECIPIENT,
                        title = "New Verification Request",
                        message = "A technician submitted a ${type.displayName.lowercase()} verification request.",
                        type = "ADMIN_ALERT",
                        sourceType = "VERIFICATION_SUBMITTED",
                        sourceId = request.requestId,
                        sourceUid = user.uid,
                        adminBroadcast = true
                    )
                )
                .commit()
                .await()
            return request
        } catch (error: CancellationException) {
            withContext(NonCancellable) {
                try {
                    cleanupVerificationUploads(uploadedAssets)
                } catch (cleanupError: Exception) {
                    error.addSuppressed(cleanupError)
                }
            }
            throw error
        } catch (error: TechnicianOperationException) {
            cleanupVerificationUploadsAfterFailure(uploadedAssets, error)
            throw error
        } catch (error: Exception) {
            cleanupVerificationUploadsAfterFailure(uploadedAssets, error)
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun saveAvailability(
        user: User,
        availabilityStatus: AvailabilityStatus,
        workingHours: List<WorkingDaySchedule>
    ): TechnicianProfile {
        requireTechnicianSession(user)
        val schedule = workingHours.sortedBy { it.dayOfWeek.ordinal }
        if (schedule.map { it.dayOfWeek }.distinct().size != schedule.size ||
            schedule.size > MAX_WORKING_DAYS ||
            schedule.any { !it.isValid } ||
            (availabilityStatus != AvailabilityStatus.OFF_DUTY && schedule.isEmpty())
        ) {
            throw TechnicianOperationException(
                "Choose valid working hours for each selected day. Available or Busy technicians need at least one working day."
            )
        }

        try {
            val currentProfile = loadProfile(user)
                ?: throw TechnicianOperationException(
                    "Complete your professional profile before setting availability."
                )
            if (!currentProfile.isComplete) {
                throw TechnicianOperationException(
                    "Complete your professional profile before setting availability."
                )
            }
            val updatedProfile = currentProfile.copy(
                availabilityStatus = availabilityStatus,
                workingHours = schedule
            )
            firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                .document(user.uid)
                .update(
                    mapOf(
                        "availabilityStatus" to availabilityStatus.name,
                        "workingHours" to schedule.map { entry ->
                            mapOf(
                                "dayOfWeek" to entry.dayOfWeek.name,
                                "startLocalTime" to entry.startLocalTime,
                                "endLocalTime" to entry.endLocalTime
                            )
                        }
                    )
                )
                .await()
            return updatedProfile
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun saveProfile(
        user: User,
        fullName: String,
        biography: String?,
        serviceCategoryIds: List<String>,
        yearsExperience: Int,
        city: String,
        address: String,
        phoneNumber: String,
        telegramUsername: String,
        availabilityStatus: AvailabilityStatus,
        workingHours: List<WorkingDaySchedule>,
        newPhotoUri: Uri?
    ): TechnicianProfile {
        requireTechnicianSession(user)
        val name = fullName.trim()
        val description = biography?.trim()?.takeIf { it.isNotEmpty() }
        val categories = serviceCategoryIds.map(String::trim).filter(String::isNotEmpty).distinct()
        val serviceCity = city.trim()
        val serviceAddress = address.trim()
        val phoneInput = phoneNumber.trim()
        val telegram = telegramUsername.trim().removePrefix("@")
        val schedule = workingHours.sortedBy { it.dayOfWeek.ordinal }
        val phoneDigits = phoneInput.filter(Char::isDigit)
        if (!phoneInput.matches(PHONE_REGEX) || phoneDigits.length !in 7..20) {
            throw TechnicianOperationException("Enter a valid phone number.")
        }
        val phone = (if (phoneInput.startsWith("+")) "+" else "") + phoneDigits
        if (telegram.isNotEmpty() && !telegram.matches(TELEGRAM_USERNAME_REGEX)) {
            throw TechnicianOperationException(
                "Enter a valid Telegram username (5-32 letters, numbers, or underscores)."
            )
        }
        if (schedule.map { it.dayOfWeek }.distinct().size != schedule.size ||
            schedule.size > MAX_WORKING_DAYS ||
            schedule.any { !it.isValid } ||
            (availabilityStatus != AvailabilityStatus.OFF_DUTY && schedule.isEmpty())
        ) {
            throw TechnicianOperationException(
                "Choose valid working hours for each selected day. Available or Busy technicians need at least one working day."
            )
        }
        if (name.isEmpty() || categories.isEmpty() ||
            categories.size > MAX_PROFILE_ITEMS ||
            yearsExperience < 0 || serviceCity.isEmpty() || serviceAddress.isEmpty()
        ) {
            throw TechnicianOperationException(
                "Enter your full name, services, city, and address before saving."
            )
        }

        var uploadedPhotoAsset: CloudinaryUploadResult? = null
        try {
            uploadedPhotoAsset = newPhotoUri?.let {
                storageService.uploadProfilePhoto(it, ownerUid = user.uid)
            }
            val photoUrl = uploadedPhotoAsset?.secureUrl ?: user.photoUrl
            val profile = TechnicianProfile(
                uid = user.uid,
                displayName = name,
                photoUrl = photoUrl,
                biography = description,
                serviceCategoryIds = categories,
                skills = emptyList(),
                yearsExperience = yearsExperience,
                serviceArea = ServiceArea(city = serviceCity, address = serviceAddress),
                phoneNumber = phone,
                telegramUsername = telegram.ifEmpty { null },
                availabilityStatus = availabilityStatus,
                workingHours = schedule
            )
            val updatedAt = com.google.firebase.Timestamp.now()
            val profileReference = firestore.collection(TECHNICIAN_PROFILES_COLLECTION)
                .document(user.uid)

            firestore.runTransaction { transaction ->
                val existingProfile = transaction.get(profileReference)
                val existingCategoryIds = (
                    existingProfile.get("serviceCategoryIds") as? List<*>
                    )
                    .orEmpty()
                    .filterIsInstance<String>()
                    .toSet()
                val categorySnapshots = categories.map { categoryId ->
                    transaction.get(
                        firestore.collection(SERVICE_CATEGORIES_COLLECTION)
                            .document(categoryId)
                    )
                }
                categories.forEachIndexed { index, categoryId ->
                    val categoryIsActive =
                        categorySnapshots[index].getString("status") == ACTIVE_STATUS
                    if (!categoryIsActive && categoryId !in existingCategoryIds) {
                        throw TechnicianOperationException(
                            "One or more selected services are no longer available. Choose active services."
                        )
                    }
                }
                val profileData = UserFirestoreMapper.toFirestoreMap(profile).toMutableMap()
                existingProfile.get("createdAt")?.let { profileData["createdAt"] = it }
                existingProfile.get("isDiscoverable")?.let {
                    profileData["isDiscoverable"] = it
                }
                profileData["updatedAt"] = updatedAt
                transaction.set(profileReference, profileData)
                transaction.update(
                    firestore.collection(USERS_COLLECTION).document(user.uid),
                    mapOf(
                        "displayName" to name,
                        "city" to serviceCity,
                        "phoneNumber" to phone,
                        "photoUrl" to photoUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                true
            }.await()
            return profile
        } catch (error: CancellationException) {
            uploadedPhotoAsset?.deleteToken?.let { token ->
                withContext(NonCancellable) {
                    runCatching { storageService.deleteByToken(token) }
                        .onFailure { error.addSuppressed(it) }
                }
            }
            throw error
        } catch (error: TechnicianOperationException) {
            uploadedPhotoAsset?.deleteToken?.let { token ->
                runCatching { storageService.deleteByToken(token) }
                    .onFailure { error.addSuppressed(it) }
            }
            throw error
        } catch (error: Exception) {
            uploadedPhotoAsset?.deleteToken?.let { token ->
                runCatching { storageService.deleteByToken(token) }
                    .onFailure { error.addSuppressed(it) }
            }
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private fun portfolioStoragePath(uid: String, imageId: String): String =
        "$PORTFOLIO_STORAGE_PATH/$uid/$imageId"

    private suspend fun cleanupVerificationUploadsAfterFailure(
        uploadedAssets: List<CloudinaryUploadResult>,
        originalError: Exception
    ) {
        try {
            cleanupVerificationUploads(uploadedAssets)
        } catch (cleanupError: Exception) {
            cleanupError.addSuppressed(originalError)
            throw TechnicianOperationException(
                "The submission failed and one or more uploaded files could not be removed. Refresh your verification status before retrying.",
                cleanupError
            )
        }
    }

    private suspend fun cleanupVerificationUploads(
        uploadedAssets: List<CloudinaryUploadResult>
    ) {
        var cleanupFailure: Exception? = null
        uploadedAssets.forEach { asset ->
            val token = asset.deleteToken ?: return@forEach
            try {
                storageService.deleteByToken(token)
            } catch (error: Exception) {
                if (cleanupFailure == null) cleanupFailure = error
                else cleanupFailure.addSuppressed(error)
            }
        }
        cleanupFailure?.let {
            throw TechnicianOperationException(
                "Could not clean up every uploaded verification file.",
                it
            )
        }
    }

    private fun requireTechnicianSession(user: User) {
        requireAuthenticatedSession(user)
        if (user.role != UserRole.TECHNICIAN) {
            throw TechnicianOperationException("Sign in with the technician account to edit this profile.")
        }
    }

    private fun requireCustomerSession(user: User) {
        requireAuthenticatedSession(user)
        if (user.role != UserRole.CUSTOMER || user.accountStatus != AccountStatus.ACTIVE) {
            throw TechnicianOperationException(
                "Sign in with an active customer account to continue."
            )
        }
    }

    private fun requireAdminSession(user: User) {
        requireAuthenticatedSession(user)
        if (user.role != UserRole.ADMIN || user.accountStatus != AccountStatus.ACTIVE) {
            throw TechnicianOperationException("An active administrator account is required.")
        }
    }

    private fun customerReviewReference(customerUid: String, technicianUid: String) =
        firestore.collection(REVIEWS_COLLECTION)
            .document(customerReviewDocumentId(customerUid, technicianUid))

    private fun notificationReference(notificationId: String) =
        firestore.collection(NOTIFICATIONS_COLLECTION).document(notificationId)

    private fun notificationData(
        notificationId: String,
        recipientUid: String,
        title: String,
        message: String,
        type: String,
        sourceType: String,
        sourceId: String,
        sourceUid: String,
        adminBroadcast: Boolean = false,
        eventStatus: String? = null
    ): Map<String, Any?> = buildMap {
        put("notificationId", notificationId)
        put("recipientUid", recipientUid)
        put("title", title)
        put("message", message)
        put("type", type)
        put("createdAt", FieldValue.serverTimestamp())
        put("isRead", false)
        put("sourceType", sourceType)
        put("sourceId", sourceId)
        put("sourceUid", sourceUid)
        if (adminBroadcast) put("readBy", emptyMap<String, Boolean>())
        if (eventStatus != null) put("eventStatus", eventStatus)
    }

    private fun technicianFavoriteDocumentId(customerUid: String, technicianUid: String): String {
        if (customerUid.isBlank() || technicianUid.isBlank() || customerUid == technicianUid) {
            throw TechnicianOperationException("The customer or technician account is invalid.")
        }
        return "${customerUid}_$technicianUid"
    }

    private fun customerReviewDocumentId(customerUid: String, technicianUid: String): String {
        if (customerUid.isBlank() || technicianUid.isBlank()) {
            throw TechnicianOperationException("The customer or technician account is invalid.")
        }
        return "${customerUid}_$technicianUid"
    }

    private fun requireAuthenticatedSession(user: User) {
        if (auth.currentUser?.uid != user.uid) {
            throw TechnicianOperationException("Sign in with this account to continue.")
        }
    }

    private fun Throwable.toTechnicianMessage(): String = when (this) {
        is FirebaseNetworkException -> "Network error. Check your connection and try again."
        is CloudinaryStorageException -> message ?: "Could not complete this file request. Please try again."
        is FirebaseFirestoreException -> when (code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Firestore denied this request. Check the deployed Firestore rules."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session expired. Sign in again to continue."
            FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                "Firestore rejected this request (INVALID_ARGUMENT). Check account details and try again."
            else -> "Firestore could not complete this request (${code.name}). Please try again."
        }
        is FirebaseFunctionsException -> when (code) {
            FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                "Your session expired. Sign in again to continue."
            FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                "This administrator request was denied."
            FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
                "The verification document request is invalid."
            FirebaseFunctionsException.Code.NOT_FOUND ->
                "The verification submission or document no longer exists."
            else -> "The administrator service could not complete this request."
        }
        else -> "Something went wrong while completing the technician operation. Please try again."
    }

    suspend fun loadNotifications(user: User): List<AppNotification> {
        requireAuthenticatedSession(user)
        return try {
            val collection = firestore.collection(NOTIFICATIONS_COLLECTION)
            val userNotifications = collection
                .whereEqualTo("recipientUid", user.uid)
                .get()
                .await()
            val notificationDataById = linkedMapOf<String, Map<String, Any?>>()
            userNotifications.documents.forEach { document ->
                document.data?.let { notificationDataById[document.id] = it }
            }
            if (user.role == UserRole.ADMIN) {
                collection.whereEqualTo("recipientUid", ADMIN_NOTIFICATION_RECIPIENT)
                    .get()
                    .await()
                    .documents
                    .forEach { document ->
                        document.data?.let { notificationDataById[document.id] = it }
                    }
            }
            notificationDataById.mapNotNull { (notificationId, data) ->
                UserFirestoreMapper.notificationFromFirestore(
                    notificationId = notificationId,
                    data = data,
                    currentUid = user.uid
                )
            }.sortedByDescending(AppNotification::createdAtMillis)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    suspend fun markNotificationAsRead(user: User, notificationId: String) {
        requireAuthenticatedSession(user)
        if (notificationId.isBlank()) {
            throw TechnicianOperationException("The selected notification is invalid.")
        }
        try {
            val reference = notificationReference(notificationId)
            val snapshot = reference.get().await()
            if (!snapshot.exists()) {
                throw TechnicianOperationException("The selected notification no longer exists.")
            }
            if (snapshot.getString("recipientUid") == ADMIN_NOTIFICATION_RECIPIENT) {
                if (user.role != UserRole.ADMIN) {
                    throw TechnicianOperationException("You cannot update this notification.")
                }
                val readBy = (snapshot.get("readBy") as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (key, value) ->
                        if (key is String && value is Boolean) key to value else null
                    }
                    ?.toMap()
                    ?.toMutableMap()
                    ?: mutableMapOf()
                readBy[user.uid] = true
                reference.update("readBy", readBy).await()
            } else {
                if (snapshot.getString("recipientUid") != user.uid) {
                    throw TechnicianOperationException("You cannot update this notification.")
                }
                reference.update("isRead", true).await()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val NOTIFICATIONS_COLLECTION = "notifications"
        const val ADMIN_NOTIFICATION_RECIPIENT = "ADMIN"
        const val TECHNICIAN_PROFILES_COLLECTION = "technicianProfiles"
        const val SERVICE_CATEGORIES_COLLECTION = "serviceCategories"
        const val REVIEWS_COLLECTION = "reviews"
        const val FAVORITES_COLLECTION = "favorites"
        const val PORTFOLIO_STORAGE_PATH = "technicianPortfolios"
        const val PORTFOLIO_IMAGES_COLLECTION = "portfolioImages"
        const val VERIFICATION_REQUESTS_COLLECTION = "verificationRequests"
        const val DIRECTORY_ELIGIBLE_FIELD = "isDiscoverable"
        const val DIRECTORY_PAGE_SIZE = 24
        const val MAX_DIRECTORY_PAGE_SIZE = 50
        const val MAX_TECHNICIAN_UIDS_PER_REVIEW_QUERY = 30
        const val MAX_PENDING_REVIEWS = 50
        const val ADMIN_DASHBOARD_ACTIVITY_LIMIT = 5
        const val ADMIN_EMAIL_SYNC_BATCH_SIZE = 100
        const val ADMIN_DOCUMENT_LOOKUP_BATCH_SIZE = 30
        const val MAX_ADMIN_PROFILE_NAME_LENGTH = 100
        const val MAX_SERVICE_CATEGORY_ID_LENGTH = 100
        const val MAX_SERVICE_CATEGORY_ICON_NAME_LENGTH = 40
        const val ADMIN_ACCOUNT_EMAILS_CALLABLE = "syncAdminAccountEmails"
        const val SIGNED_VERIFICATION_URL_CALLABLE = "getSignedVerificationDocumentUrl"
        const val MAX_FILE_NAME_LENGTH = 255
        const val ACTIVE_STATUS = "ACTIVE"
        const val INACTIVE_STATUS = "INACTIVE"
        const val MAX_PROFILE_ITEMS = 20
        const val MAX_SKILL_LENGTH = 60
        const val MAX_WORKING_DAYS = 7
        val PHONE_REGEX = Regex("""\+?[0-9][0-9\s()-]{6,19}""")
        val TELEGRAM_USERNAME_REGEX = Regex("""[A-Za-z0-9_]{5,32}""")
    }
}

private val AvailabilityStatus.discoveryOrder: Int
    get() = when (this) {
        AvailabilityStatus.AVAILABLE -> 0
        AvailabilityStatus.BUSY -> 1
        AvailabilityStatus.OFF_DUTY -> 2
    }
