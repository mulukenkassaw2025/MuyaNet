package com.muyanet.app.data.model

private val PHONE_REGEX = Regex("""\+?[0-9][0-9\s()-]{6,19}""")
private val TELEGRAM_USERNAME_REGEX = Regex("""[A-Za-z0-9_]{5,32}""")

data class ServiceArea(
    val city: String = "",
    val kebele: String = ""
)

data class TechnicianProfile(
    val uid: String,
    val biography: String? = null,
    val serviceCategoryIds: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val yearsExperience: Int? = null,
    val serviceArea: ServiceArea? = null,
    val phoneNumber: String? = null,
    val telegramUsername: String? = null
) {
    val isComplete: Boolean
        get() = biography?.isNotBlank() == true &&
                serviceCategoryIds.isNotEmpty() &&
                serviceCategoryIds.all(String::isNotBlank) &&
                skills.isNotEmpty() &&
                skills.all(String::isNotBlank) &&
                yearsExperience != null &&
                yearsExperience >= 0 &&
                serviceArea?.let { it.city.isNotBlank() && it.kebele.isNotBlank() } == true &&
                phoneNumber?.let {
                    it.matches(PHONE_REGEX) && it.count(Char::isDigit) in 7..20
                } == true &&
                (telegramUsername?.let {
                    it.isBlank() || it.matches(TELEGRAM_USERNAME_REGEX)
                } ?: true)
}