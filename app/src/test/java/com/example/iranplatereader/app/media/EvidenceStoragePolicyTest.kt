package com.example.iranplatereader.app.media

import com.example.iranplatereader.core.export.ZipExportLimits
import org.junit.Assert.*
import org.junit.Test

class EvidenceStoragePolicyTest {
    private val mib = 1024L * 1024L
    private val gib = 1024 * mib

    @Test fun reserveAdaptsToVolumeButStaysBounded() {
        assertEquals(64 * mib, EvidenceStoragePolicy.reserveBytes(gib))
        assertEquals(16 * gib / 100, EvidenceStoragePolicy.reserveBytes(16 * gib))
        assertEquals(512 * mib, EvidenceStoragePolicy.reserveBytes(128 * gib))
        assertEquals(512 * mib, EvidenceStoragePolicy.reserveBytes(Long.MAX_VALUE))
    }

    @Test fun pairBudgetAndBoundaryAreExactAndOverflowSafe() {
        val total = 16 * gib
        val one = EvidenceStoragePolicy.requiredBytes(total, 1)
        val two = EvidenceStoragePolicy.requiredBytes(total, 2)
        assertEquals(ZipExportLimits.MAX_IMAGE_BYTES.toLong(), two - one)
        assertTrue(EvidenceStoragePolicy.canWrite(total, one, 1))
        assertFalse(EvidenceStoragePolicy.canWrite(total, one - 1, 1))
        assertTrue(EvidenceStoragePolicy.canWrite(total, two, 2))
        assertFalse(EvidenceStoragePolicy.canWrite(total, two - 1, 2))
        assertTrue(EvidenceStoragePolicy.canWrite(Long.MAX_VALUE, Long.MAX_VALUE, 2))
    }

    @Test fun invalidOrInsufficientStorageFailsClosed() {
        assertFalse(EvidenceStoragePolicy.canWrite(0, 0, 2))
        assertFalse(EvidenceStoragePolicy.canWrite(gib, -1, 1))
        assertFalse(EvidenceStoragePolicy.canWrite(gib, gib + 1, 1))
        assertFalse(EvidenceStoragePolicy.canWrite(gib, 0, 2))
    }
}
