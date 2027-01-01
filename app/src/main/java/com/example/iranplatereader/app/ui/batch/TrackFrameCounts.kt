package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.app.media.FrameVote
import com.example.iranplatereader.core.database.PlateObservationEntity
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.ocr.PlateValidation

internal data class TrackFrameCounts(val detected: Int, val eligible: Int, val usable: Int)

/**
 * Count distinct observed source instants, including ones with no readable OCR.
 * Each instant contributes at most once to each counter. Mixed track IDs or
 * time bases cannot safely be combined. This never updates a vote or review.
 */
internal fun trackFrameCounts(rows: List<PlateObservationEntity>): TrackFrameCounts? {
    val first = rows.firstOrNull() ?: return TrackFrameCounts(0, 0, 0)
    if (first.trackId.isBlank() || first.timebaseNumerator <= 0 || first.timebaseDenominator <= 0) return null
    val parser = ConfigurablePlateParser()
    val detected = mutableSetOf<Long>()
    val eligible = mutableSetOf<Long>()
    val usable = mutableSetOf<Long>()
    for (row in rows) {
        if (row.trackId != first.trackId || row.timebaseNumerator != first.timebaseNumerator ||
            row.timebaseDenominator != first.timebaseDenominator) return null
        detected.add(row.timestampTicks)
        if (!FrameVote.accepts(row.rawOcrText, row.confidence.toFloat())) continue
        eligible.add(row.timestampTicks)
        // PlateSession stores the unchanged label only when the original model read was valid.
        // Never substitute a later user correction or assume an eight-character read was valid.
        val normalized = row.normalizedOcrText ?: continue
        if (normalized == row.rawOcrText &&
            parser.parse(OcrResult(normalized, null, confidence = 0f)).validation == PlateValidation.VALID) {
            usable.add(row.timestampTicks)
        }
    }
    return TrackFrameCounts(detected.size, eligible.size, usable.size)
}
