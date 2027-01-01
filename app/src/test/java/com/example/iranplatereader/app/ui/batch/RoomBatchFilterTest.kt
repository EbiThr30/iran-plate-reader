package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.VehicleResultEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomBatchFilterTest {
    @Test
    fun combinesNormalizedPlateStatusAndManualMetadataFilters() {
        val result = VehicleResultEntity("r", "t", null, null, null, "12ي345", 0.8, "needs_review", null, null)
        val records = listOf(
            ReviewRecord(PlateEntryEntity("e", "b", "t", "r"), result, "توقف", "مرکز"),
            ReviewRecord(PlateEntryEntity("e2", "b", "t2", null), null, null, null),
        )
        assertEquals(2, filterRecords(records, "", null).size)
        assertEquals(1, filterRecords(records, "12ی", "needs_review", "توقف", "مركز").size)
        assertEquals(0, filterRecords(records, "12ی", "rejected").size)
        assertEquals(0, filterRecords(records, "12ی", null, address = "other").size)
    }

    @Test
    fun matchesCopyPastedPlateDigitsAndFormattingWithoutModifyingStoredText() {
        val stored = "۱۲ ي ٣٤٥-۶۷"
        val result = VehicleResultEntity("r", "t", null, null, null, stored, 0.8, "needs_review", null, null)
        val record = ReviewRecord(PlateEntryEntity("e", "b", "t", "r"), result, "توقف", "میدان ۴")
        val records = listOf(record)
        assertEquals(listOf(record), filterRecords(records, "12ی34567", null))
        assertEquals(listOf(record), filterRecords(records, "١٢ی ۳۴۵", null, address = "میدان 4"))
        assertEquals(emptyList<ReviewRecord>(), filterRecords(records, "12ی34568", null))
        assertEquals(stored, record.plate)
    }
}
