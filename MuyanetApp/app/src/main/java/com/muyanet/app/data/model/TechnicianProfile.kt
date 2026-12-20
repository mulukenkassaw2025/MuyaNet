package com.muyanet.app.data.model

enum class AvailabilityStatus(val displayName: String) {
    AVAILABLE("Available"),
    BUSY("Busy"),
    OFF_DUTY("Off Duty")
}

enum class WorkingDay {
    MONDAY,
    TUESDAY,
    WEDNESDAY,
    THURSDAY,
    FRIDAY,
    SATURDAY,
    SUNDAY
}

private val WORKING_TIME_REGEX = Regex("""(?:[01]\d|2[0-3]):[0-5]\d""")

data class WorkingDaySchedule(
    val dayOfWeek: WorkingDay,
    val startLocalTime: String,
    val endLocalTime: String
) {
    val isValid: Boolean
        get() = startLocalTime.matches(WORKING_TIME_REGEX) &&
            endLocalTime.matches(WORKING_TIME_REGEX) &&
            startLocalTime < endLocalTime
}

private val PHONE_REGEX = Regex("""\+?[0-9][0-9\s()-]{6,19}""")
private val TELEGRAM_USERNAME_REGEX = Regex("""[A-Za-z0-9_]{5,32}""")

fun normalizePhoneNumber(value: String?): String? {
    val normalized = value?.trim().orEmpty()
    return normalized.takeIf {
        it.matches(PHONE_REGEX) && it.count(Char::isDigit) in 7..20
    }
}

fun normalizeTelegramUsername(value: String?): String? {
    val normalized = value?.trim()?.removePrefix("@").orEmpty()
    return normalized.takeIf { it.matches(TELEGRAM_USERNAME_REGEX) }
}

data class ServiceArea(
    val city: String = "",
    val kebele: String = ""
)

data class TechnicianProfile(
    val uid: String,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val biography: String? = null,
    val serviceCategoryIds: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val yearsExperience: Int? = null,
    val serviceArea: ServiceArea? = null,
    val phoneNumber: String? = null,
    val telegramUsername: String? = null,
    val availabilityStatus: AvailabilityStatus = AvailabilityStatus.OFF_DUTY,
    val workingHours: List<WorkingDaySchedule> = emptyList()
) {
    val completionPercent: Int
        get() {
            val sections = listOf(
                displayName?.isNotBlank() == true,
                biography?.isNotBlank() == true,
                serviceCategoryIds.isNotEmpty() && serviceCategoryIds.all(String::isNotBlank),
                skills.isNotEmpty() && skills.all(String::isNotBlank),
                yearsExperience != null && yearsExperience >= 0,
                serviceArea?.let { it.city.isNotBlank() && it.kebele.isNotBlank() } == true,
                phoneNumber?.let {
                    it.matches(PHONE_REGEX) && it.count(Char::isDigit) in 7..20
                } == true &&
                    (telegramUsername?.let {
                        it.isBlank() || it.matches(TELEGRAM_USERNAME_REGEX)
                    } ?: true),
                workingHours.distinctBy { it.dayOfWeek }.size == workingHours.size &&
                    workingHours.all(WorkingDaySchedule::isValid) &&
                    (availabilityStatus == AvailabilityStatus.OFF_DUTY || workingHours.isNotEmpty())
            )
            return sections.count { it } * 100 / sections.size
        }

    val isComplete: Boolean
        get() = completionPercent == 100
}