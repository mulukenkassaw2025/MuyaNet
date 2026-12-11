package com.muyanet.app.data.model

data class TechnicianProfile(
    val uid: String,
    val biography: String? = null,
    val serviceCategoryIds: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val yearsExperience: Int? = null,
    val serviceArea: String? = null
) {
    val isComplete: Boolean
        get() = biography?.isNotBlank() == true &&
                serviceCategoryIds.isNotEmpty() &&
                serviceCategoryIds.all(String::isNotBlank) &&
                skills.isNotEmpty() &&
                skills.all(String::isNotBlank) &&
                yearsExperience != null &&
                yearsExperience >= 0 &&
                serviceArea?.isNotBlank() == true
}