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
}
