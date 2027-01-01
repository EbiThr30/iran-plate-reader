package com.example.iranplatereader.app.media

import com.example.iranplatereader.core.export.ZipExportLimits

/** Conservative, bounded policy for the app-private evidence volume. The available-space
 * snapshot is advisory (other apps can allocate concurrently); ordinary write/Room failure
 * rollback remains necessary. Never evict existing evidence or user-selected files. */
internal object EvidenceStoragePolicy {
    private const val MIB = 1024L * 1024L
    private const val MIN_RESERVE = 64 * MIB
    private const val MAX_RESERVE = 512 * MIB
    private const val METADATA_HEADROOM = 4 * MIB

    /** Keep 1% of the actual filesystem capacity, bounded to 64–512 MiB. */
    fun reserveBytes(totalBytes: Long): Long {
        require(totalBytes > 0) { "Unknown evidence volume capacity" }
        return (totalBytes / 100).coerceIn(MIN_RESERVE, MAX_RESERVE)
    }

    /** Budget worst-case capped JPEG bytes plus journal/Room headroom for one selected pair. */
    fun requiredBytes(totalBytes: Long, imageCount: Int): Long {
        require(imageCount in 1..2)
        return reserveBytes(totalBytes) + METADATA_HEADROOM + imageCount.toLong() * ZipExportLimits.MAX_IMAGE_BYTES
    }

    fun canWrite(totalBytes: Long, usableBytes: Long, imageCount: Int): Boolean =
        totalBytes > 0 && usableBytes in 0..totalBytes && usableBytes >= requiredBytes(totalBytes, imageCount)
}

internal data class EvidenceStorageSpace(val totalBytes: Long, val usableBytes: Long)
