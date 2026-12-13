package com.muyanet.app.data.model

const val MAX_PORTFOLIO_IMAGE_SIZE_BYTES = 5 * 1024 * 1024

val SUPPORTED_PORTFOLIO_IMAGE_TYPES = setOf(
    "image/jpeg",
    "image/png",
    "image/webp"
)

fun detectPortfolioImageContentType(header: ByteArray): String? {
    if (header.size >= 3 &&
        header[0] == 0xFF.toByte() &&
        header[1] == 0xD8.toByte() &&
        header[2] == 0xFF.toByte()
    ) {
        return "image/jpeg"
    }
    if (header.size >= 8 &&
        header[0] == 0x89.toByte() &&
        header[1] == 'P'.code.toByte() &&
        header[2] == 'N'.code.toByte() &&
        header[3] == 'G'.code.toByte() &&
        header[4] == 0x0D.toByte() &&
        header[5] == 0x0A.toByte() &&
        header[6] == 0x1A.toByte() &&
        header[7] == 0x0A.toByte()
    ) {
        return "image/png"
    }
    if (header.size >= 12 &&
        header.copyOfRange(0, 4).decodeToString() == "RIFF" &&
        header.copyOfRange(8, 12).decodeToString() == "WEBP"
    ) {
        return "image/webp"
    }
    return null
}

data class TechnicianPortfolioImage(
    val imageId: String,
    val storagePath: String,
    val downloadUrl: String,
    val contentType: String,
    val sizeBytes: Long,
    val createdAtMillis: Long
)
