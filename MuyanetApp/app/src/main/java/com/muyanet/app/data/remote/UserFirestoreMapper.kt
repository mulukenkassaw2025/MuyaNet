package com.muyanet.app.data.remote

import com.google.firebase.Timestamp
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.CustomerProfile
import com.muyanet.app.data.model.ServiceArea
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.data.model.TechnicianProfile
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import java.util.Date

object UserFirestoreMapper {
    fun toFirestoreMap(user: User): Map<String, Any?> = mapOf(
        "uid" to user.uid,
        "displayName" to user.displayName,
        "role" to user.role.name,
        "accountStatus" to user.accountStatus.name,
        "phoneNumber" to user.phoneNumber,
        "city" to user.city,
        "address" to user.address,
        "photoUrl" to user.photoUrl,
        "createdAt" to user.createdAtMillis?.toTimestamp(),
        "updatedAt" to user.updatedAtMillis?.toTimestamp()
    )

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
        "biography" to profile.biography,
        "serviceCategoryIds" to profile.serviceCategoryIds,
        "skills" to profile.skills,
        "yearsExperience" to profile.yearsExperience,
        "serviceArea" to profile.serviceArea?.let {
            mapOf("city" to it.city, "kebele" to it.kebele)
        },
        "phoneNumber" to profile.phoneNumber,
        "telegramUsername" to profile.telegramUsername
    )

    fun technicianProfileFromFirestore(data: Map<String, Any?>): TechnicianProfile? {
        val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val serviceCategoryIds = data["serviceCategoryIds"].stringListValue() ?: return null
        val skills = data["skills"].stringListValue() ?: return null
        val serviceArea = when (val value = data["serviceArea"]) {
            null -> null
            is String -> ServiceArea(city = value)
            is Map<*, *> -> {
                val city = value["city"] as? String ?: return null
                val kebele = value["kebele"] as? String ?: return null
                ServiceArea(city = city, kebele = kebele)
            }
            else -> return null
        }
        val yearsExperience = when (val value = data["yearsExperience"]) {
            null -> null
            is Number -> value.toInt().takeIf { it >= 0 } ?: return null
            else -> return null
        }

        return TechnicianProfile(
            uid = uid,
            biography = data["biography"] as? String,
            serviceCategoryIds = serviceCategoryIds,
            skills = skills,
            yearsExperience = yearsExperience,
            serviceArea = serviceArea,
            phoneNumber = data["phoneNumber"] as? String,
            telegramUsername = data["telegramUsername"] as? String
        )
    }

    fun serviceCategoryFromFirestore(
        id: String,
        data: Map<String, Any?>
    ): ServiceCategory? {
        val name = (data["categoryName"] as? String)?.trim()?.takeIf(String::isNotEmpty)
            ?: return null
        if (data["status"] != "ACTIVE") return null
        return ServiceCategory(
            id = id,
            name = name,
            description = data["description"] as? String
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

    private fun Long.toTimestamp(): Timestamp = Timestamp(Date(this))

    private fun Any?.toEpochMillis(): Long? = when (this) {
        is Timestamp -> toDate().time
        is Date -> time
        is Number -> toLong()
        else -> null
    }
}