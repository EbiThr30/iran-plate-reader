package com.example.iranplatereader.app.media

import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Independent of video sampling. These are admission caps, never camera FPS promises. */
internal enum class CameraSamplingRate(val maxSamplesPerSecond: Int, val label: String) {
    ECONOMY(2, "۲"), BALANCED(5, "۵"), DETAIL(10, "۱۰");

    val intervalNs: Long get() = 1_000_000_000L / maxSamplesPerSecond
}

/** A serial analyzer consumes only the newest frame admitted by the monotonic wall clock.
 * No waiting, queued jobs, or catch-up bursts after a slow model. Source timestamps must
 * increase within the binding, but rate limiting never depends on their clock domain. */
internal class CameraSamplingGate(private val rate: CameraSamplingRate) {
    private var lastAdmissionNs: Long? = null
    private var lastSourceTimestampNs: Long? = null
    private var processing = false

    @Synchronized
    fun tryStart(nowNs: Long, sourceTimestampNs: Long): Boolean {
        if (processing || nowNs < 0 || sourceTimestampNs < 0) return false
        val last = lastAdmissionNs
        if (last != null && (nowNs < last || nowNs - last < rate.intervalNs)) return false
        if (lastSourceTimestampNs?.let { sourceTimestampNs <= it } == true) return false
        lastAdmissionNs = nowNs
        lastSourceTimestampNs = sourceTimestampNs
        processing = true
        return true
    }

    @Synchronized
    fun finish() { processing = false }
}

internal data class CameraProcessingMetrics(
    /** Bitmap/orientation + model + evidence pipeline, not an isolated inference benchmark. */
    val lastProcessingNs: Long,
    /** Observed cadence of successfully completed samples at their admission times. */
    val samplesPerSecond: Double?,
)

internal class CameraProcessingMeter {
    private val admissions = ArrayDeque<Long>(8)
    fun completed(admittedNs: Long, processingStartedNs: Long, completedNs: Long): CameraProcessingMetrics? {
        if (admittedNs < 0 || processingStartedNs < admittedNs || completedNs < processingStartedNs ||
            (admissions.peekLast()?.let { admittedNs <= it } == true)) return null
        if (admissions.size == 8) admissions.removeFirst()
        admissions.addLast(admittedNs)
        val rate = if (admissions.size >= 2) (admissions.size - 1) * 1_000_000_000.0 /
            (admittedNs - admissions.first) else null
        return CameraProcessingMetrics(completedNs - processingStartedNs, rate)
    }
}

/** Latest-only UI delivery: even a blocked main thread cannot build up one message per frame.
 * CameraX separately keeps only its latest analyzer frame. */
internal class LatestCameraUpdate<T : Any>(private val post: (() -> Unit) -> Unit, private val consume: (T) -> Unit) {
    private val pending = AtomicReference<T?>(null)
    private val scheduled = AtomicBoolean(false)

    fun submit(value: T) {
        pending.set(value)
        schedule()
    }

    private fun schedule() {
        if (!scheduled.compareAndSet(false, true)) return
        post {
            try {
                pending.getAndSet(null)?.let(consume)
            } finally {
                scheduled.set(false)
                if (pending.get() != null) schedule()
            }
        }
    }
}
