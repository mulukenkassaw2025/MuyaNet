package com.muyanet.app.data.model

data class TechnicianFavorite(
    val customerUid: String,
    val technicianUid: String,
    val createdAtMillis: Long
) {
    val favoriteId: String
        get() = "${customerUid}_$technicianUid"
}
