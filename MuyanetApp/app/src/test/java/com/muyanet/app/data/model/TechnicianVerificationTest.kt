package com.muyanet.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TechnicianVerificationTest {
    @Test
    fun detectsSupportedVerificationDocumentFormats() {
        assertEquals(
            "application/pdf",
            detectVerificationDocumentContentType(
                byteArrayOf('%'.code.toByte(), 'P'.code.toByte(), 'D'.code.toByte(), 'F'.code.toByte(), '-'.code.toByte())
            )
        )
        assertEquals(
            "image/jpeg",
            detectVerificationDocumentContentType(
                byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
            )
        )
        assertNull(detectVerificationDocumentContentType(byteArrayOf(1, 2, 3)))
    }
}
