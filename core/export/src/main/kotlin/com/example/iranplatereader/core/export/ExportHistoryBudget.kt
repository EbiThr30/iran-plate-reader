package com.example.iranplatereader.core.export

/** An oversized snapshot is rejected while all history is still complete, before opening
 * either a stage or the selected URI. The caller must not truncate history to fit. */
class ExportHistoryTooLargeException : IllegalStateException("Selected history is too large for one local export")

/** A deterministic snapshot-work budget, not a measured JVM heap bound. Our legacy
 * tables retain both typed history rows and their JSON/text projection before writing
 * CSV/XLSX/ZIP. Budget half the existing 64 MiB staging limit for history alone, using
 * a conservative fixed row cost plus a textual expansion allowance. The stage still
 * independently enforces the actual final file size. Never use compressed size to
 * decide whether it is safe to materialize an arbitrarily large history. */
class ExportHistoryBudget(maxCost: Long = MAX_HISTORY_COST) {
    private var remaining = maxCost

    init { require(maxCost > 0) }

    /** Read actual row counts and text byte lengths from the same database snapshot. */
    fun reserveObservations(rows: Long, textBytes: Long) = reserve(rows, OBSERVATION_ROW_COST, textBytes)

    /** Charge once for every selected endpoint of an audit event, not just each pair. */
    fun reserveDecisionRows(rows: Long) = reserve(rows, DECISION_ROW_COST, 0)

    /** Compatibility callers may supply a compact string directly, in UTF-16 units. */
    fun reserveLegacyText(characters: Long) = reserve(0, 1, characters)

    private fun reserve(rows: Long, rowCost: Long, textUnits: Long) {
        require(rows >= 0 && textUnits >= 0)
        // Compare by division before multiplying; corrupted/extreme counts cannot wrap.
        if (rows > remaining / rowCost) throw ExportHistoryTooLargeException()
        val fixed = rows * rowCost
        if (textUnits > (remaining - fixed) / TEXT_EXPANSION_COST) throw ExportHistoryTooLargeException()
        remaining -= fixed + textUnits * TEXT_EXPANSION_COST
    }

    companion object {
        const val MAX_HISTORY_COST = StagedFileExport.MAX_STAGE_BYTES / 2
        // Fixed JSON/metadata fields, scalar timestamps, row objects and table projection.
        const val OBSERVATION_ROW_COST = 512L
        const val DECISION_ROW_COST = 256L
        // JSON control escapes (up to six chars), UTF-16 representation and repeated projections.
        const val TEXT_EXPANSION_COST = 12L
    }
}
