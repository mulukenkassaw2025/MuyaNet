package com.muyanet.app.data.model

enum class ReviewModerationStatus {
    PENDING,
    APPROVED,
    REJECTED
}

const val MAX_REVIEW_COMMENT_LENGTH = 1000

data class TechnicianReview(
    val reviewId: String,
    val customerUid: String,
    val technicianUid: String,
    val customerAttestedService: Boolean,
    val rating: Int,
    val comment: String?,
    val moderationStatus: ReviewModerationStatus,
    val createdAtMillis: Long,
    val updatedAtMillis: Long = createdAtMillis
)

class TechnicianFeedback private constructor(
    val approvedReviews: List<TechnicianReview>
) {
    val reviewCount: Int
        get() = approvedReviews.size

    val averageRating: Double
        get() = if (approvedReviews.isEmpty()) 0.0
        else approvedReviews.map(TechnicianReview::rating).average()

    companion object {
        fun fromReviews(reviews: List<TechnicianReview>): TechnicianFeedback =
            TechnicianFeedback(
                approvedReviews = reviews
                    .filter { it.moderationStatus == ReviewModerationStatus.APPROVED }
                    .sortedByDescending(TechnicianReview::createdAtMillis)
            )
    }
}
