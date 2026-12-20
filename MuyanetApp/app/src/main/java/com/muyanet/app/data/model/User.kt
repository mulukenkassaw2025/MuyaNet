package com.muyanet.app.data.model

data class User(
	val uid: String,
	val displayName: String,
	val role: UserRole,
	val accountStatus: AccountStatus = AccountStatus.PENDING,
	val phoneNumber: String? = null,
	val city: String? = null,
	val address: String? = null,
	val photoUrl: String? = null,
	val createdAtMillis: Long? = null,
	val updatedAtMillis: Long? = null,
	val email: String? = null
)

