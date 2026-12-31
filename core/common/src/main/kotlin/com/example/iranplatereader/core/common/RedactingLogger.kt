package com.example.iranplatereader.core.common

import java.util.UUID

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

enum class SafeLogEvent {
    PROJECT_CREATED,
    TRACK_UPDATED,
    OBSERVATION_RECORDED,
    EXPORT_STARTED,
    EXPORT_COMPLETED,
    OPERATION_FAILED,
}

data class SafeLogContext(
    val projectId: UUID? = null,
    val trackId: UUID? = null,
    val itemCount: Int? = null,
    val errorCode: DomainErrorCode? = null,
) {
    init {
        require(itemCount == null || itemCount >= 0) { "Log item count must not be negative" }
    }
}

data class SafeLogRecord(
    val level: LogLevel,
    val event: SafeLogEvent,
    val context: SafeLogContext,
)

fun interface SafeLogSink {
    fun write(record: SafeLogRecord)
}

/**
 * Accepts only fixed event codes and non-sensitive typed metadata. No message, OCR text,
 * image, source URI, or arbitrary object can be supplied through this API.
 */
class RedactingLogger(private val sink: SafeLogSink) {
    fun log(
        level: LogLevel,
        event: SafeLogEvent,
        context: SafeLogContext = SafeLogContext(),
    ) {
        sink.write(SafeLogRecord(level, event, context))
    }
}
