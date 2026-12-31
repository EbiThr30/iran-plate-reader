package com.example.iranplatereader.core.model

import java.math.BigInteger

data class SourceTimebase(
    val secondsPerTickNumerator: Long,
    val secondsPerTickDenominator: Long,
) {
    init {
        require(secondsPerTickNumerator > 0) { "Timebase numerator must be positive" }
        require(secondsPerTickDenominator > 0) { "Timebase denominator must be positive" }
    }

    companion object {
        val NANOSECONDS: SourceTimebase = SourceTimebase(1, 1_000_000_000)
    }
}

data class SourceTimestamp(
    val ticks: Long,
    val timebase: SourceTimebase,
) {
    /**
     * Formats elapsed source time at millisecond precision. The original ticks and timebase
     * remain available for exact round-tripping; this conversion never creates wall-clock time.
     */
    fun toIso8601Duration(): String {
        val numerator = BigInteger.valueOf(ticks)
            .multiply(BigInteger.valueOf(timebase.secondsPerTickNumerator))
            .multiply(MILLIS_PER_SECOND)
        val denominator = BigInteger.valueOf(timebase.secondsPerTickDenominator)
        val parts = numerator.abs().divideAndRemainder(denominator)
        val roundedMillis = if (parts[1].shiftLeft(1) >= denominator) {
            parts[0].add(BigInteger.ONE)
        } else {
            parts[0]
        }
        val secondsAndMillis = roundedMillis.divideAndRemainder(MILLIS_PER_SECOND)
        val sign = if (numerator.signum() < 0 && roundedMillis != BigInteger.ZERO) "-" else ""
        val millis = secondsAndMillis[1].toString().padStart(3, '0')
        return "$sign" + "PT${secondsAndMillis[0]}.$millis" + "S"
    }

    companion object {
        private val MILLIS_PER_SECOND = BigInteger.valueOf(1_000)
    }
}
