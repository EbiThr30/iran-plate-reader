package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import org.junit.Assert.*
import org.junit.Test

class DuplicateCandidatesTest {
    private fun record(id: String, plate: String?, project: String = "p", ticks: Long = 0) =
        DuplicateRecord(BatchEntity("b-$project", "synthetic", project, 1, 0),
            ReviewRecord(PlateEntryEntity(id, "b-$project", "t-$id", null, manualPlateText = plate),
                null, null, null, "VIDEO_FILE", VehicleTrackEntity("t-$id", project, ticks, ticks + 5, 1, 1, 2)))

    @Test fun exactFullPlateOnlyAcrossGroupsAndScripts() {
        val records = listOf(record("a", "۱۲ ب ۳۴۵-۶۷"), record("b", "12ب34567", "other"),
            record("c", "12ب34568"), record("d", null), record("e", "123"), record("f", "123"))
        assertEquals(setOf(DuplicateKey.of("a", "b")), suggestDuplicateKeys(records))
    }

    @Test fun repeatedPlateSuggestionsRemainBounded() {
        val records = (1..100).map { record("id-$it", "12ب34567") }
        val keys = suggestDuplicateKeys(records)
        assertTrue(keys.size <= records.size * 5)
        assertTrue(keys.all { it.first != it.second })
    }

    @Test fun sourceTimesOnlyCompareWithinSameProject() {
        val a = record("a", "12ب34567")
        val same = record("b", "12ب34567", ticks = 2)
        val later = record("c", "12ب34567", ticks = 9)
        val other = record("d", "12ب34567", project = "q")
        fun pair(b: DuplicateRecord) = DuplicatePair(DuplicateKey.of(a.id, b.id), a, b, true, emptyList())
        assertEquals(true, pair(same).overlap)
        assertEquals(false, pair(later).overlap)
        assertNull(pair(other).overlap)
    }

    @Test fun manualLogicalLinksAndReversalDoNotAlterOriginalIds() {
        val ids = setOf("a", "b", "c", "d")
        val linked = DuplicateComponents(ids, listOf(DuplicateKey.of("a", "b"), DuplicateKey.of("b", "c")))
        assertEquals(3, linked.linkedCount)
        assertEquals(2, linked.logicalCount)
        assertTrue(linked.connected(DuplicateKey.of("a", "c")))
        val undone = DuplicateComponents(ids, listOf(DuplicateKey.of("b", "c"), DuplicateKey.of("a", "deleted")))
        assertEquals(3, undone.logicalCount)
        assertFalse(undone.connected(DuplicateKey.of("a", "c")))
        assertEquals(4, ids.size)
    }
}
