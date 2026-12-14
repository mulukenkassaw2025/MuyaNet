package com.muyanet.app.data.model

import com.google.firebase.Timestamp
import com.muyanet.app.data.remote.UserFirestoreMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class TechnicianFeedbackTest {
    @Test
    fun summaryIncludesOnlyApprovedReviewsAndCalculatesAverage() {
        val feedback = TechnicianFeedback.fromReviews(
            listOf(
                review("approved-later", 5, ReviewModerationStatus.APPROVED, 2_000),
                review("pending", 1, ReviewModerationStatus.PENDING, 3_000),
                review("approved-earlier", 4, ReviewModerationStatus.APPROVED, 1_000)
            )
        )

        assertEquals(2, feedback.reviewCount)
        assertEquals(4.5, feedback.averageRating, 0.0)
        assertEquals(
            listOf("approved-later", "approved-earlier"),
            feedback.approvedReviews.map(TechnicianReview::reviewId)
        )
    }

    @Test
    fun reviewMapperValidatesRequiredRatingAndReadsTimestamp() {
        val data = mapOf(
            "customerUid" to "customer-1",
            "technicianUid" to "technician-1",
            "customerAttestedService" to true,
            "rating" to 4L,
            "comment" to "Careful work",
            "moderationStatus" to "APPROVED",
            "createdAt" to Timestamp(Date(2_000)),
            "updatedAt" to Timestamp(Date(2_500))
        )

        val review = UserFirestoreMapper.customerReviewFromFirestore("review-1", data)

        assertNotNull(review)
        assertEquals(4, review?.rating)
        assertEquals(2_000L, review?.createdAtMillis)
        assertNull(
            UserFirestoreMapper.customerReviewFromFirestore(
                "review-1",
                data + ("rating" to 4.5)
            )
        )
    }

    private fun review(
        id: String,
        rating: Int,
        status: ReviewModerationStatus,
        createdAt: Long
    ) = TechnicianReview(
        reviewId = id,
        customerUid = "customer-1",
        technicianUid = "technician-1",
        customerAttestedService = true,
        rating = rating,
        comment = null,
        moderationStatus = status,
        createdAtMillis = createdAt
    )
}
