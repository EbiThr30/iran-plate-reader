package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.database.PlateObservationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackFrameCountsTest {
    private val generated = CharArray(8) { if (it == 2) 'ب' else '0' }.concatToString()
    private fun row(tick: Long) = PlateObservationEntity("item", "track", tick, 1, 1_000_000,
        generated, generated, .35f.toDouble(), "needs_review")

    @Test fun repeatedInstantsCountOnceDespiteDifferentObservationIds() {
        val rows = listOf(row(1).copy(normalizedOcrText = null), row(1).copy(id = "replay"),
            row(2).copy(rawOcrText = "", normalizedOcrText = null),
            row(3).copy(confidence = .349), row(4).copy(confidence = Double.NaN),
            row(5).copy(normalizedOcrText = null), row(6).copy(normalizedOcrText = generated.reversed()))
        assertEquals(TrackFrameCounts(6, 3, 1), trackFrameCounts(rows))
        assertEquals(trackFrameCounts(rows), trackFrameCounts(rows.reversed()))
        assertEquals(TrackFrameCounts(0, 0, 0), trackFrameCounts(emptyList()))
    }

    @Test fun noCrossVehiclePoolingOrInvalidTimeBases() {
        assertNull(trackFrameCounts(listOf(row(1), row(2).copy(trackId = "other"))))
        assertNull(trackFrameCounts(listOf(row(1), row(2).copy(timebaseDenominator = 1000))))
        assertNull(trackFrameCounts(listOf(row(1).copy(timebaseNumerator = 0))))
    }

    @Test fun eightSlotsAloneDoNotProveUsability() {
        val invalid = generated.reversed()
        val rows = (1L..16L).map { row(it).copy(rawOcrText = invalid, normalizedOcrText = invalid) }
        assertEquals(TrackFrameCounts(16, 16, 0), trackFrameCounts(rows))
    }
}
