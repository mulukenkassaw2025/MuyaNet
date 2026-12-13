package com.muyanet.app.data.repository

import android.net.Uri
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.ServiceArea
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.remote.FirebaseService
import com.muyanet.app.data.remote.UserFirestoreMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class TechnicianOperationException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

class TechnicianRepository(
    private val auth: FirebaseAuth = FirebaseService.auth,
    private val firestore: FirebaseFirestore = FirebaseService.firestore,
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    fun authenticatedEmail(user: User): String? =
        auth.currentUser?.takeIf { it.uid == user.uid }?.email

    suspend fun loadServiceCategories(user: User): List<ServiceCategory> {
        requireTechnicianSession(user)
        return try {
            firestore.collection(SERVICE_CATEGORIES_COLLECTION)
                .whereEqualTo("status", ACTIVE_STATUS)
                .get()
                .await()
                .documents
                .mapNotNull { document ->
                    document.data?.let {
                        UserFirestoreMapper.serviceCategoryFromFirestore(document.id, it)
                    }
                }
                .sortedBy { it.name.lowercase() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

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

    suspend fun saveProfile(
        user: User,
        fullName: String,
        biography: String,
        serviceCategoryIds: List<String>,
        skills: List<String>,
        yearsExperience: Int,
        city: String,
        kebele: String,
        phoneNumber: String,
        telegramUsername: String,
        newPhotoUri: Uri?
    ): TechnicianProfile {
        requireTechnicianSession(user)
        val name = fullName.trim()
        val description = biography.trim()
        val categories = serviceCategoryIds.map(String::trim).filter(String::isNotEmpty).distinct()
        val normalizedSkills = skills.map(String::trim)
            .filter(String::isNotEmpty)
            .distinctBy { it.lowercase() }
        val serviceCity = city.trim()
        val serviceKebele = kebele.trim()
        val phoneInput = phoneNumber.trim()
        val telegram = telegramUsername.trim().removePrefix("@")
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
        if (name.isEmpty() || description.isEmpty() || categories.isEmpty() ||
            categories.size > MAX_PROFILE_ITEMS || normalizedSkills.isEmpty() ||
            normalizedSkills.size > MAX_PROFILE_ITEMS ||
            normalizedSkills.any { it.length > MAX_SKILL_LENGTH } ||
            yearsExperience < 0 || serviceCity.isEmpty() || serviceKebele.isEmpty()
        ) {
            throw TechnicianOperationException(
                "Enter your full name, description, services, skills, city, and Kebele before saving."
            )
        }

        try {
            val activeCategoryIds = loadServiceCategories(user).mapTo(mutableSetOf()) { it.id }
            if (categories.any { it !in activeCategoryIds }) {
                throw TechnicianOperationException(
                    "One or more selected services are no longer available. Update your selections."
                )
            }
            val photoUrl = newPhotoUri?.let { uploadProfilePhoto(user.uid, it) } ?: user.photoUrl
            val profile = TechnicianProfile(
                uid = user.uid,
                biography = description,
                serviceCategoryIds = categories,
                skills = normalizedSkills,
                yearsExperience = yearsExperience,
                serviceArea = ServiceArea(city = serviceCity, kebele = serviceKebele),
                phoneNumber = phone,
                telegramUsername = telegram.ifEmpty { null }
            )
            val updatedAt = com.google.firebase.Timestamp.now()
            val batch = firestore.batch()
            batch.set(
                firestore.collection(TECHNICIAN_PROFILES_COLLECTION).document(user.uid),
                UserFirestoreMapper.toFirestoreMap(profile)
            )
            batch.update(
                firestore.collection(USERS_COLLECTION).document(user.uid),
                mapOf(
                    "displayName" to name,
                    "city" to serviceCity,
                    "phoneNumber" to phone,
                    "photoUrl" to photoUrl,
                    "updatedAt" to updatedAt
                )
            )
            batch.commit().await()
            return profile
        } catch (error: CancellationException) {
            throw error
        } catch (error: TechnicianOperationException) {
            throw error
        } catch (error: Exception) {
            throw TechnicianOperationException(error.toTechnicianMessage(), error)
        }
    }

    private suspend fun uploadProfilePhoto(uid: String, uri: Uri): String {
        val photoReference = storage.reference
            .child("$PROFILE_PHOTOS_PATH/$uid/profile.jpg")
        photoReference.putFile(uri).await()
        return photoReference.downloadUrl.await().toString()
    }

    private fun requireTechnicianSession(user: User) {
        if (user.role != UserRole.TECHNICIAN || auth.currentUser?.uid != user.uid) {
            throw TechnicianOperationException("Sign in with the technician account to edit this profile.")
        }
    }

    private fun Throwable.toTechnicianMessage(): String = when (this) {
        is FirebaseNetworkException -> "Network error. Check your connection and try again."
        is FirebaseFirestoreException -> when (code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Firestore denied this profile request. Check the deployed Firestore rules."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session expired. Sign in again to continue."
            else -> "Firestore could not complete this profile request (${code.name}). Please try again."
        }
        is StorageException -> when (errorCode) {
            StorageException.ERROR_NOT_AUTHENTICATED ->
                "Your session expired while uploading the photo. Sign in again."
            StorageException.ERROR_NOT_AUTHORIZED ->
                "Storage denied this photo upload. Check the deployed Storage rules."
            StorageException.ERROR_OBJECT_NOT_FOUND ->
                "The selected photo could not be found. Choose it again."
            else -> "The profile photo could not be uploaded. Please try again."
        }
        else -> "Something went wrong while saving the technician profile. Please try again."
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val TECHNICIAN_PROFILES_COLLECTION = "technicianProfiles"
        const val SERVICE_CATEGORIES_COLLECTION = "serviceCategories"
        const val PROFILE_PHOTOS_PATH = "profilePhotos"
        const val ACTIVE_STATUS = "ACTIVE"
        const val MAX_PROFILE_ITEMS = 20
        const val MAX_SKILL_LENGTH = 60
        val PHONE_REGEX = Regex("""\+?[0-9][0-9\s()-]{6,19}""")
        val TELEGRAM_USERNAME_REGEX = Regex("""[A-Za-z0-9_]{5,32}""")
    }
}
