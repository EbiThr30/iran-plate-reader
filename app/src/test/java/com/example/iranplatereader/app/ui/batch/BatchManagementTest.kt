package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.model.RecognitionStatus
import com.example.iranplatereader.core.model.TrackId
import com.example.iranplatereader.core.model.VehicleResult
import com.example.iranplatereader.core.model.VehicleResultId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchManagementTest {
    private fun record(id: String, plate: String = "12ی345"): VehicleResult {
        val resultId = VehicleResultId.parse("00000000-0000-0000-0000-${id.padStart(12, '0')}")
        return VehicleResult(
            id = resultId,
            trackId = TrackId.newId(),
            selectedObservationId = null,
            originalOcrText = plate,
            normalizedOcrText = plate,
            plateText = plate,
            confidence = 0.8,
            status = RecognitionStatus.NEEDS_REVIEW,
        )
    }

    @Test
    fun selectAllExcludeAndCount() {
        val controller = BatchSelectionController()
        controller.selectAll(listOf("a", "b", "c"))
        controller.exclude("b")
        assertEquals(2, controller.countSelected())
        assertFalse(controller.isSelected("b"))
    }

    @Test
    fun bulkAssignDoesNotTouchExcluded() {
        val records = listOf(record("000000000001"), record("000000000002"))
        val controller = BatchSelectionController()
        controller.selectOne(records[0].id.toString())
        val changed = controller.assignViolationToSelected(records, "توقف دوبله")
        assertEquals("توقف دوبله", changed[0].violation)
        assertEquals(null, changed[1].violation)
    }

    @Test
    fun filtersAndPersianNormalization() {
        val records = listOf(record("000000000001", "12ي345"), record("000000000002", "99کABC"))
        val filtered = FilterEngine.apply(records, FilterState(plateSearch = "12ی"))
        assertEquals(1, filtered.size)
        val counts = CountsProvider.counts(records)
        assertEquals(2, counts.total)
        assertEquals(2, counts.uniquePlate)
    }
}
