package com.muyanet.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TechnicianPortfolioImageTest {
    @Test
    fun detectsSupportedImageFormatsFromFileSignatures() {
        assertEquals(
            "image/jpeg",
            detectPortfolioImageContentType(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))
        )
        assertEquals(
            "image/png",
            detectPortfolioImageContentType(
                byteArrayOf(
                    0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
                    0x0D.toByte(), 0x0A.toByte(), 0x1A.toByte(), 0x0A.toByte()
                )
            )
        )
        assertEquals(
            "image/webp",
            detectPortfolioImageContentType(
                byteArrayOf(
                    'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
                    0, 0, 0, 0,
                    'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte()
                )
            )
        )
        assertNull(detectPortfolioImageContentType(byteArrayOf(1, 2, 3)))
    }
}
