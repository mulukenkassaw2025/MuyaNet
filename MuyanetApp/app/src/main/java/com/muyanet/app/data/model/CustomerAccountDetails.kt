package com.muyanet.app.data.model

private val CUSTOMER_PHONE_REGEX = Regex("""\+?[0-9][0-9\s()-]{6,19}""")

data class CustomerAccountDetails(
    val displayName: String,
    val phoneNumber: String,
    val city: String,
    val address: String
) {
    fun normalized(): CustomerAccountDetails = copy(
        displayName = displayName.trim(),
        phoneNumber = phoneNumber.trim(),
        city = city.trim(),
        address = address.trim()
    )

    fun validationError(): String? = when {
        displayName.isBlank() -> "Enter your full name."
        phoneNumber.isBlank() -> "Enter a phone number."
        !phoneNumber.matches(CUSTOMER_PHONE_REGEX) ||
            phoneNumber.count(Char::isDigit) !in 7..20 ->
            "Enter a valid phone number."
        city.isBlank() -> "Enter your city."
        address.isBlank() -> "Enter your home address."
        else -> null
    }
}
