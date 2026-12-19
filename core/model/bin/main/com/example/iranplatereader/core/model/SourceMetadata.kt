package com.example.iranplatereader.core.model

import java.time.Instant
import java.util.Collections

class SourceMetadata(
    fields: Map<String, String> = emptyMap(),
    val wallClockStart: Instant? = null,
) {
    val fields: Map<String, String> = Collections.unmodifiableMap(LinkedHashMap(fields))

    init {
        require(this.fields.keys.all { it.isNotBlank() }) { "Metadata keys must not be blank" }
    }

    operator fun get(key: String): String? = fields[key]

    override fun equals(other: Any?): Boolean =
        other is SourceMetadata && fields == other.fields && wallClockStart == other.wallClockStart

    override fun hashCode(): Int = 31 * fields.hashCode() + (wallClockStart?.hashCode() ?: 0)

    override fun toString(): String =
        "SourceMetadata(fieldCount=${fields.size}, hasWallClockStart=${wallClockStart != null})"
}
