package com.muyanet.app.data.model

enum class VerificationType(val displayName: String) {
    IDENTITY("Identity"),
    PROFESSIONAL("Professional qualifications")
}

enum class VerificationStatus(val displayName: String) {
    PENDING("Pending review"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

const val MAX_VERIFICATION_DOCUMENT_SIZE_BYTES = 10 * 1024 * 1024
const val MAX_VERIFICATION_DOCUMENTS = 5
const val MAX_VERIFICATION_REJECTION_REASON_LENGTH = 1000

val SUPPORTED_VERIFICATION_DOCUMENT_TYPES = setOf(
    "application/pdf",
    "image/jpeg",
    "image/png",
    "image/webp"
)

data class VerificationDocumentMetadata(
    val fileName: String,
    val contentType: String,
    val sizeBytes: Long,
    val storagePath: String
)

data class TechnicianVerificationRequest(
    val requestId: String,
    val technicianUid: String,
    val verificationType: VerificationType,
    val documents: List<VerificationDocumentMetadata>,
    val status: VerificationStatus,
    val submittedAtMillis: Long,
    val rejectionReason: String? = null,
    val reviewedByUid: String? = null,
    val reviewedAtMillis: Long? = null
) {
    val documentPaths: List<String>
        get() = documents.map(VerificationDocumentMetadata::storagePath)
}

data class AdminVerificationSubmission(
    val request: TechnicianVerificationRequest,
    val technician: User,
    val profile: TechnicianProfile?
)

fun detectVerificationDocumentContentType(header: ByteArray): String? {
    if (header.size >= 5 &&
        header[0] == '%'.code.toByte() &&
        header[1] == 'P'.code.toByte() &&
        header[2] == 'D'.code.toByte() &&
        header[3] == 'F'.code.toByte() &&
        header[4] == '-'.code.toByte()
    ) {
        return "application/pdf"
    }
    return detectPortfolioImageContentType(header)
}
