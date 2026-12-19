package com.example.iranplatereader.feature.review

import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewViewModelTest {
    private fun record(): VehicleResult = VehicleResult(
        id = VehicleResultId.newId(),
        trackId = TrackId.newId(),
        selectedObservationId = null,
        originalOcrText = "raw",
        normalizedOcrText = "normalized",
        plateText = "normalized",
        confidence = 0.8,
        status = RecognitionStatus.NEEDS_REVIEW,
    )

    @Test
    fun editApproveAndRejectWorkPerRecord() {
        val first = record()
        val second = record()
        val saved = mutableListOf<VehicleResult>()
        val repository = object : FakeReviewRepository {
            override fun list() = listOf(first, second)
            override fun save(result: VehicleResult) { saved += result }
        }
        val viewModel = ReviewViewModel(repository)
        viewModel.updateViolation(first.id, "توقف دوبله")
        assertTrue(viewModel.isDirty(first.id))
        assertFalse(viewModel.isDirty(second.id))
        assertTrue(viewModel.approve(first.id))
        assertEquals(RecognitionStatus.HUMAN_CONFIRMED, saved.single().status)
        assertFalse(viewModel.isDirty(first.id))

        assertTrue(viewModel.reject(second.id))
        assertEquals(RecognitionStatus.REJECTED, saved.last().status)
    }

    @Test
    fun filterAndCatalogAreAvailable() {
        val record = record()
        val viewModel = ReviewViewModel(object : FakeReviewRepository {
            override fun list() = listOf(record)
            override fun save(result: VehicleResult) = Unit
        })
        assertEquals(1, viewModel.list(status = RecognitionStatus.NEEDS_REVIEW).size)
        assertTrue(viewModel.violationCatalog.contains("توقف دوبله"))
    }
}
