package com.example.iranplatereader.app.media

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoImportViewModelTest {
    @Test
    fun selectedVideoCanPauseResumeAndClearItsProgress() = withSyntheticVideo { context, uri ->
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val model = VideoImportViewModel(context.applicationContext as Application)
        instrumentation.runOnMainSync { model.select(uri) }
        val loaded = awaitState(model) { !it.reading }
        assertNull(loaded.error)
        assertNotNull(loaded.metadata)

        instrumentation.runOnMainSync {
            model.startOrResume()
            model.pause()
        }
        val paused = awaitState(model) { it.decodeStatus == DecodeStatus.PAUSED || it.decodeStatus == DecodeStatus.ERROR }
        assertEquals(DecodeStatus.PAUSED, paused.decodeStatus)

        instrumentation.runOnMainSync { model.startOrResume() }
        val completed = awaitState(model) {
            it.decodeStatus == DecodeStatus.COMPLETE || it.decodeStatus == DecodeStatus.ERROR
        }
        assertNull(completed.error)
        assertEquals(DecodeStatus.COMPLETE, completed.decodeStatus)
        assertEquals(5L, completed.decodedFrames)
        assertEquals(4L, completed.checkpoint?.frameIndex)

        instrumentation.runOnMainSync { model.cancel() }
        assertEquals(DecodeStatus.IDLE, model.state.value.decodeStatus)
        assertEquals(0L, model.state.value.decodedFrames)
        assertNull(model.state.value.checkpoint)
    }

    private fun awaitState(
        model: VideoImportViewModel,
        predicate: (VideoImportState) -> Boolean,
    ): VideoImportState = runBlocking {
        withTimeout(15_000) { model.state.first(predicate) }
    }
}
