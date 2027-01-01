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
        val index = DuplicateSnapshot(records.associateBy { it.id }, emptyMap())
        assertEquals(DuplicateKey.of("a", "b"), index.page(0).records.single().key)
    }

    @Test fun incompleteOrUnsupportedLayoutsAreNeverCandidates() {
        listOf(null, "", "1234567", "12ب3456", "12ب345678", "123ب4567", "ب1234567").forEach {
            assertNull(candidatePlate(it))
        }
        assertEquals("12ب34567", candidatePlate("۱۲ ب ۳۴۵-۶۷"))
    }

    @Test fun allPairsAccessibleEvenBeyondIntRangeWithoutPairExpansion() {
        val plates = (1..70000).associate { it.toString().padStart(5, '0') to "12ب34567" }
        val index = DuplicateIndex(plates, emptyMap())
        assertEquals(2449965000L, index.counts.pendingCount)
        assertEquals(DuplicateKey("00001", "70000"), index.keyAt(index.size - 69999))
        assertEquals(DuplicateKey("69999", "70000"), index.keyAt(index.size - 1))
    }

    @Test fun pagesPreserveDecisionsAfterEditAndUndo() {
        val records = (1..10).map { record("id-$it", "12ب34567") } + record("old", "12ب34568")
        val past = DuplicateKey.of("old", "id-1")
        val link = DuplicateKey.of("id-1", "id-9")
        val snapshot = DuplicateSnapshot(records.associateBy { it.id }, mapOf(
            past to listOf(DuplicateAudit(1, DuplicateDecision.KEEP_SEPARATE, 0)),
            link to listOf(DuplicateAudit(2, DuplicateDecision.MERGE, 1), DuplicateAudit(3, DuplicateDecision.UNDO, 2))))
        assertEquals(45L, snapshot.pendingCount)
        assertEquals(6L, snapshot.page(0).count)
        assertEquals(46, (0L..5L).flatMap { snapshot.page(it).records }.map { it.key }.toSet().size)
        assertFalse(requireNotNull(snapshot.pair(past)).currentMatch)
        assertNull(requireNotNull(snapshot.pair(link)).decision)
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
