package com.example.iranplatereader.app.media

/** Only durations of successful operations. No image, plate, file path or event timestamp. */
internal class TimingWindow(capacity: Int = 1024) {
    private val nanos = LongArray(capacity.also { require(it > 0) })
    private var next = 0
    private var count = 0

    @Synchronized fun add(duration: Long) {
        nanos[next] = duration
        next = (next + 1) % nanos.size
        count = minOf(count + 1, nanos.size)
    }

    @Synchronized fun summary(): Summary? {
        if (count == 0) return null
        val sorted = nanos.copyOf(count).apply { sort() }
        fun ms(percent: Int) = sorted[(count * percent - 1) / 100] / 1_000_000.0
        return Summary(count, ms(50), ms(95))
    }

    data class Summary(val samples: Int, val medianMs: Double, val p95Ms: Double)
}

internal class PlatrixTimings {
    val detector = TimingWindow()
    val reader = TimingWindow()
    val prediction = TimingWindow()

    companion object {
        // Blank model checks must not replace the last prediction session.
        @Volatile var latest: PlatrixTimings? = null
            private set
    }

    fun <T> measure(window: TimingWindow, run: () -> T): T {
        val start = System.nanoTime()
        val result = run()
        window.add(System.nanoTime() - start)
        latest = this
        return result
    }
}
