package com.muyanet.app.data.model

const val MAX_SERVICE_CATEGORY_NAME_LENGTH = 80
const val MAX_SERVICE_CATEGORY_DESCRIPTION_LENGTH = 500

data class ServiceCategory(
    val id: String,
    val name: String,
    val description: String? = null,
    val iconName: String? = null,
    val isActive: Boolean = true
)

