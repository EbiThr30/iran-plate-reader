package com.example.iranplatereader.core.common

sealed interface DomainResult<out V, out E> {
    data class Success<V>(val value: V) : DomainResult<V, Nothing>
    data class Failure<E>(val error: E) : DomainResult<Nothing, E>
}

enum class DomainErrorCode {
    INVALID_INPUT,
    NOT_FOUND,
    CONFLICT,
    SOURCE_UNAVAILABLE,
    STORAGE_FAILURE,
    OPERATION_UNAVAILABLE,
}

sealed interface DomainError {
    val code: DomainErrorCode

    data class InvalidInput(val field: DomainField) : DomainError {
        override val code: DomainErrorCode = DomainErrorCode.INVALID_INPUT
    }

    data class NotFound(val entity: DomainEntity) : DomainError {
        override val code: DomainErrorCode = DomainErrorCode.NOT_FOUND
    }

    data class Conflict(val entity: DomainEntity) : DomainError {
        override val code: DomainErrorCode = DomainErrorCode.CONFLICT
    }

    data class OperationUnavailable(override val code: DomainErrorCode) : DomainError {
        init {
            require(code == DomainErrorCode.SOURCE_UNAVAILABLE ||
                code == DomainErrorCode.STORAGE_FAILURE ||
                code == DomainErrorCode.OPERATION_UNAVAILABLE
            )
        }
    }
}

enum class DomainField {
    IDENTIFIER,
    TIMESTAMP,
    CONFIDENCE,
    COUNT,
    STATUS,
    SOURCE,
    DESTINATION,
}

enum class DomainEntity {
    PROJECT,
    TRACK,
    OBSERVATION,
    RESULT,
    EXPORT_JOB,
}
