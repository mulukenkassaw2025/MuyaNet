package com.muyanet.app.data.model

data class TechnicianProfile(
    val uid: String,
    val biography: String? = null,
    val serviceCategoryIds: List<String> = emptyList(),
    val yearsExperience: Int? = null,
    val serviceArea: String? = null
)