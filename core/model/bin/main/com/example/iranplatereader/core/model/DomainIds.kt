package com.example.iranplatereader.core.model

import java.util.UUID

private fun parseUuid(value: String): UUID {
    val parsed = UUID.fromString(value)
    require(parsed.toString().equals(value, ignoreCase = true)) { "Identifier must be a UUID" }
    return parsed
}

@JvmInline
value class ProjectId private constructor(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun newId(): ProjectId = ProjectId(UUID.randomUUID())
        fun from(value: UUID): ProjectId = ProjectId(value)
        fun parse(value: String): ProjectId = ProjectId(parseUuid(value))
    }
}

@JvmInline
value class TrackId private constructor(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun newId(): TrackId = TrackId(UUID.randomUUID())
        fun from(value: UUID): TrackId = TrackId(value)
        fun parse(value: String): TrackId = TrackId(parseUuid(value))
    }
}

@JvmInline
value class ObservationId private constructor(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun newId(): ObservationId = ObservationId(UUID.randomUUID())
        fun from(value: UUID): ObservationId = ObservationId(value)
        fun parse(value: String): ObservationId = ObservationId(parseUuid(value))
    }
}

@JvmInline
value class VehicleResultId private constructor(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun newId(): VehicleResultId = VehicleResultId(UUID.randomUUID())
        fun from(value: UUID): VehicleResultId = VehicleResultId(value)
        fun parse(value: String): VehicleResultId = VehicleResultId(parseUuid(value))
    }
}

@JvmInline
value class ExportJobId private constructor(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun newId(): ExportJobId = ExportJobId(UUID.randomUUID())
        fun from(value: UUID): ExportJobId = ExportJobId(value)
        fun parse(value: String): ExportJobId = ExportJobId(parseUuid(value))
    }
}
