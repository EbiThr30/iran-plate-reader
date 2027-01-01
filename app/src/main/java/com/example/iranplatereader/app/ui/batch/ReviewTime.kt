package com.example.iranplatereader.app.ui.batch

import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.SourceTimebase
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun registrationDate(batch: BatchEntity, zone: ZoneId): LocalDate =
    Instant.ofEpochSecond(batch.createdAtSeconds, batch.createdAtNanos.toLong()).atZone(zone).toLocalDate()

internal fun registrationLabel(batch: BatchEntity, zone: ZoneId): String =
    DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
        Instant.ofEpochSecond(batch.createdAtSeconds, batch.createdAtNanos.toLong()).atZone(zone))

internal data class ReviewDateRange(val from: LocalDate?, val through: LocalDate?) {
    init { require(from == null || through == null || !through.isBefore(from)) }
    fun contains(date: LocalDate): Boolean =
        (from == null || !date.isBefore(from)) && (through == null || !date.isAfter(through))
}

internal fun parseReviewDateRange(start: String, end: String): ReviewDateRange? = runCatching {
    fun parse(input: String): LocalDate? = input.trim().map { ch ->
        when (ch) {
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
        }
    }.joinToString("")
        .takeIf { it.isNotBlank() }?.let(LocalDate::parse)
    ReviewDateRange(parse(start), parse(end))
}.getOrNull()

// Relative source-clock time only. Never infer capture or calendar date from it.
internal fun sourceClockLabel(ticks: Long, numerator: Long, denominator: Long): String =
    runCatching { SourceTimestamp(ticks, SourceTimebase(numerator, denominator)).toIso8601Duration() }
        .getOrElse { "نامعلوم" }

internal fun batchSourceLabel(source: String?): String = when (source) {
    "VIDEO_FILE" -> "فایل ویدئو"
    "LIVE_CAMERA" -> "دوربین"
    else -> "نامعلوم یا تأییدنشده"
}

/** The name and source filters operate on stored local group metadata only. */
internal fun filterReviewBatches(
    batches: List<BatchEntity>,
    sourcesByProject: Map<String, String>,
    dateRange: ReviewDateRange?,
    zone: ZoneId,
    search: String,
    source: String?,
): List<BatchEntity> {
    if (dateRange == null) return emptyList()
    val query = normalizePersianSearch(search)
    return batches.filter { batch ->
        dateRange.contains(registrationDate(batch, zone)) &&
            normalizePersianSearch(batch.name).contains(query, ignoreCase = true) &&
            when (source) {
                null -> true
                "UNKNOWN" -> sourcesByProject[batch.projectId] !in setOf("VIDEO_FILE", "LIVE_CAMERA")
                else -> sourcesByProject[batch.projectId] == source
            }
    }
}
