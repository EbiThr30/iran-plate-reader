package com.example.iranplatereader.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.UUID

class RedactingLoggerTest {
    @Test
    fun `logger emits only typed safe event fields`() {
        var written: SafeLogRecord? = null
        val logger = RedactingLogger(SafeLogSink { written = it })
        val projectId = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val context = SafeLogContext(projectId = projectId, itemCount = 3)

        logger.log(LogLevel.INFO, SafeLogEvent.OBSERVATION_RECORDED, context)

        assertEquals(
            SafeLogRecord(LogLevel.INFO, SafeLogEvent.OBSERVATION_RECORDED, context),
            written,
        )
        assertFalse(written.toString().contains("PLATE"))
        assertFalse(written.toString().contains("content://"))
    }

    @Test
    fun `safe logging context rejects negative counts`() {
        assertThrows(IllegalArgumentException::class.java) {
            SafeLogContext(itemCount = -1)
        }
    }

    @Test
    fun `domain result carries a typed failure`() {
        val result: DomainResult<String, DomainError> =
            DomainResult.Failure(DomainError.InvalidInput(DomainField.CONFIDENCE))

        assertEquals(
            DomainErrorCode.INVALID_INPUT,
            (result as DomainResult.Failure<DomainError>).error.code,
        )
    }
}
