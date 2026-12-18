package com.muyanet.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomerAccountDetailsTest {
    @Test
    fun trimsFieldsAndAcceptsValidPhoneNumber() {
        val details = CustomerAccountDetails(
            displayName = "  Hana Bekele ",
            phoneNumber = " +251 911 234 567 ",
            city = " Addis Ababa ",
            address = " Bole "
        )

        assertEquals(
            CustomerAccountDetails(
                displayName = "Hana Bekele",
                phoneNumber = "+251 911 234 567",
                city = "Addis Ababa",
                address = "Bole"
            ),
            details.normalized()
        )
        assertNull(details.normalized().validationError())
    }

    @Test
    fun rejectsMissingRequiredFieldsAndMalformedPhoneNumbers() {
        assertEquals(
            "Enter your full name.",
            CustomerAccountDetails("", "09112345678", "Addis Ababa", "Bole").validationError()
        )
        assertEquals(
            "Enter a valid phone number.",
            CustomerAccountDetails("Hana", "phone", "Addis Ababa", "Bole").validationError()
        )
        assertEquals(
            "Enter your home address.",
            CustomerAccountDetails("Hana", "09112345678", "Addis Ababa", " ").validationError()
        )
    }
}
