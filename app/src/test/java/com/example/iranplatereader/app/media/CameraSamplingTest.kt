package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class CameraSamplingTest {
    @Test fun independentRatesAreAdmissionCapsNotCatchUpTargets() {
        assertEquals(2, CameraSamplingRate.ECONOMY.maxSamplesPerSecond)
        for (rate in CameraSamplingRate.entries) {
            val gate = CameraSamplingGate(rate)
            val interval = 1_000_000_000L / rate.maxSamplesPerSecond
            assertEquals(interval, rate.intervalNs)
            assertTrue(gate.tryStart(0L, 10L))
            gate.finish()
            assertFalse(gate.tryStart(interval - 1, 11L))
            assertTrue(gate.tryStart(interval, 12L))
            gate.finish()
            assertFalse(gate.tryStart(interval + 1, 13L))
            assertTrue(gate.tryStart(100 * interval, 14L))
            gate.finish()
            assertFalse(gate.tryStart(100 * interval + 1, 15L))
        }
    }

    @Test fun slowInferenceRejectsEveryArrivalUntilFinishedAndNeverQueues() {
        val gate = CameraSamplingGate(CameraSamplingRate.DETAIL)
        assertTrue(gate.tryStart(0, 100))
        // 30 arrived frames while the model took a second. None can start while busy.
        repeat(30) { i -> assertFalse(gate.tryStart((i + 1) * 33_000_000L, (101 + i).toLong())) }
        gate.finish()
        assertTrue(gate.tryStart(1_000_000_000L, 131))
        gate.finish()
        assertFalse(gate.tryStart(1_000_000_001L, 132))
        assertTrue(gate.tryStart(1_100_000_000L, 133))
    }

    @Test fun reversedMonotonicOrRepeatedSourceClockDoesNotResetTheGate() {
        val gate = CameraSamplingGate(CameraSamplingRate.BALANCED)
        assertFalse(gate.tryStart(-1, 1))
        assertFalse(gate.tryStart(1, -1))
        assertTrue(gate.tryStart(500_000_000L, 123))
        gate.finish()
        assertFalse(gate.tryStart(400_000_000L, 124))
        assertFalse(gate.tryStart(700_000_000L, 123))
        assertFalse(gate.tryStart(700_000_000L, 122))
        assertTrue(gate.tryStart(700_000_000L, 124))
        // A fresh camera binding has its own source timeline, not a restored gate.
        assertTrue(CameraSamplingGate(CameraSamplingRate.BALANCED).tryStart(1L, 1L))
    }

    @Test fun measuredRateNeedsSuccessfulSamplesAndTracksSlowProcessing() {
        val meter = CameraProcessingMeter()
        val first = meter.completed(0, 10_000_000, 800_000_000)!!
        assertEquals(790_000_000L, first.lastProcessingNs)
        assertNull(first.samplesPerSecond)
        val second = meter.completed(1_000_000_000, 1_020_000_000, 1_700_000_000)!!
        assertEquals(680_000_000L, second.lastProcessingNs)
        assertEquals(1.0, second.samplesPerSecond!!, .0001)
        assertNull(meter.completed(999_999_999, 1_100_000_000, 2_000_000_000))
        assertNull(meter.completed(2_000_000_000, 2_100_000_000, 2_000_000_000))
        assertEquals(1.0, meter.completed(2_000_000_000, 2_020_000_000, 2_700_000_000)!!.samplesPerSecond!!, .0001)
        for (i in 3..20) meter.completed(i * 1_000_000_000L, i * 1_000_000_000L, i * 1_000_000_000L + 10)
        // Window advances over time, rather than reporting a permanent average from startup.
        var latest: CameraProcessingMetrics? = null
        for (i in 1..8) {
            val admitted = 20_000_000_000L + i * 100_000_000L
            latest = meter.completed(admitted, admitted, admitted + 10)
        }
        assertEquals(10.0, latest!!.samplesPerSecond!!, .0001)
    }

    @Test fun mainThreadBacklogIsOneLatestUpdateAndRaceSchedulesOnlyOneMore() {
        val queued = ArrayDeque<() -> Unit>()
        val received = mutableListOf<Int>()
        lateinit var dispatcher: LatestCameraUpdate<Int>
        dispatcher = LatestCameraUpdate(post = { queued.add(it) }, consume = { value ->
            received += value
            if (value == 100) {
                // New frames arrive during delivery. They coalesce into one subsequent update.
                dispatcher.submit(101)
                dispatcher.submit(102)
            }
        })
        for (i in 1..100) dispatcher.submit(i)
        assertEquals(1, queued.size)
        assertTrue(received.isEmpty())
        queued.removeFirst().invoke()
        assertEquals(listOf(100), received)
        assertEquals(1, queued.size)
        queued.removeFirst().invoke()
        assertEquals(listOf(100, 102), received)
        assertTrue(queued.isEmpty())
    }
}
