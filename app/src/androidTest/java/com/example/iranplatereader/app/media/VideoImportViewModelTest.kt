package com.example.iranplatereader.app.media

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.RandomAccessFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertEquals(VideoImportState(), model.state.value)
    }

    @Test
    fun corruptReplacementKeepsPausedVideoResumable() = withSyntheticVideo { context, uri ->
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val model = VideoImportViewModel(context.applicationContext as Application)
        val invalid = File.createTempFile("bad-replacement-", ".mp4", context.cacheDir)
        try {
            invalid.writeBytes(byteArrayOf(1, 2, 3))
            instrumentation.runOnMainSync { model.select(uri) }
            val loaded = awaitState(model) { !it.reading }
            assertNotNull(loaded.metadata)
            assertNull(loaded.error)
            instrumentation.runOnMainSync {
                model.startOrResume()
                model.pause()
            }
            val paused = awaitState(model) {
                it.decodeStatus == DecodeStatus.PAUSED || it.decodeStatus == DecodeStatus.ERROR
            }
            assertEquals(DecodeStatus.PAUSED, paused.decodeStatus)
            instrumentation.runOnMainSync { model.select(Uri.fromFile(invalid)) }
            val rejected = awaitState(model) { !it.reading }
            assertNotNull(rejected.error)
            assertEquals(paused, rejected.copy(error = paused.error))
            instrumentation.runOnMainSync { model.startOrResume() }
            val done = awaitState(model) {
                it.decodeStatus == DecodeStatus.COMPLETE || it.decodeStatus == DecodeStatus.ERROR
            }
            assertNull(done.error)
            assertEquals(DecodeStatus.COMPLETE, done.decodeStatus)
            assertEquals(5L, done.decodedFrames)
            assertEquals(4L, done.checkpoint?.frameIndex)
        } finally {
            instrumentation.runOnMainSync { model.cancel() }
            invalid.delete()
            Unit
        }
    }

    @Test
    fun corruptVideoReportsAnError() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = File.createTempFile("invalid-video-test-", ".mp4", context.cacheDir)
        try {
            file.writeBytes(byteArrayOf(0, 1, 2, 3))
            val model = VideoImportViewModel(context.applicationContext as Application)
            instrumentation.runOnMainSync { model.select(Uri.fromFile(file)) }
            val result = awaitState(model) { !it.reading }
            assertNull(result.metadata)
            assertNotNull(result.error)
        } finally {
            assertTrue("Could not remove temporary test video", file.delete())
        }

    }

    @Test
    fun changedSourceIsRejectedBeforeDecoding() = withSyntheticVideo { context, uri ->
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val model = VideoImportViewModel(context.applicationContext as Application)
        instrumentation.runOnMainSync { model.select(uri) }
        assertNotNull(awaitState(model) { !it.reading }.metadata)
        RandomAccessFile(requireNotNull(uri.path), "rw").use { file ->
            file.seek(file.length() - 1)
            val original = file.read()
            file.seek(file.length() - 1)
            file.write(original xor 1)
        }
        instrumentation.runOnMainSync { model.startOrResume() }
        val result = awaitState(model) { it.decodeStatus == DecodeStatus.ERROR }
        assertEquals(0L, result.decodedFrames)
        assertNotNull(result.error)
    }

    @Test
    fun refusesToRestoreWithoutPersistedReadPermission() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val store = DecodeResumeStore(context)
        assertTrue(store.save(SavedDecode(Uri.parse("content://missing/video"), "a".repeat(64), DecodeCheckpoint(3, 42))))
        try {
            val model = VideoImportViewModel(context.applicationContext as Application)
            val result = awaitState(model) { !it.reading }
            assertNull(result.checkpoint)
            assertNotNull(result.error)
            assertNull(store.load())
        } finally {
            store.clear()
        }
    }

    @Test
    fun cancelDuringImmediatePauseDiscardsProgress() = withSyntheticVideo { context, uri ->
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val model = VideoImportViewModel(context.applicationContext as Application)
        instrumentation.runOnMainSync { model.select(uri) }
        assertNotNull(awaitState(model) { !it.reading }.metadata)
        instrumentation.runOnMainSync {
            model.startOrResume()
            model.pause()
            model.cancel()
        }
        val result = awaitState(model) { it.decodeStatus != DecodeStatus.STOPPING }
        assertEquals(VideoImportState(), result)
        assertEquals(DecodeStatus.IDLE, result.decodeStatus)
        assertNull(result.checkpoint)
    }

    @Test
    fun resumeStoreRoundTripsAndRejectsMalformedValues() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = DecodeResumeStore(context)
        val saved = SavedDecode(Uri.parse("content://example/video"), "b".repeat(64), DecodeCheckpoint(3, 42))
        try {
            val seed = saved.copy(recognition = "synthetic-state", beforeFirstFrame = true)
            assertTrue(store.save(seed))
            assertEquals(seed, store.load())
            assertTrue(store.save(saved))
            assertEquals(saved, store.load())
            context.getSharedPreferences("video_decode_resume", 0).edit().putString("index", "bad").commit()
            assertNull(store.load())
        } finally {
            store.clear()
        }
    }

    @Test
    fun restoredSyntheticPositionContinuesDecoderOnlyAndShowsRestartNotice() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertFalse("This synthetic test requires a weight-free disposable emulator", LocalModel.installed(context))
        val contentUri = Uri.parse("content://com.example.iranplatereader.test.video/synthetic.mp4")
        val resolver = context.contentResolver
        val store = DecodeResumeStore(context)
        context.grantUriPermission(
            context.packageName, contentUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )
        try {
            resolver.takePersistableUriPermission(contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val (fingerprint, checkpoint) = runBlocking {
                val sha = requireNotNull(resolver.openInputStream(contentUri)).use { sourceFingerprint(it) }
                var saved: DecodeCheckpoint? = null
                VideoFrameDecoder(context).decode(contentUri) { _, frame ->
                    if (frame.frameIndex == 1L) saved = frame
                }
                sha to checkNotNull(saved)
            }
            assertTrue(store.save(SavedDecode(contentUri, fingerprint, checkpoint)))
            // A fresh ViewModel has only the durable decoder position, not a PlateSession.
            val model = VideoImportViewModel(context.applicationContext as Application)
            val restored = awaitState(model) { !it.reading }
            assertEquals(DecodeStatus.PAUSED, restored.decodeStatus)
            assertEquals(checkpoint, restored.checkpoint)
            assertEquals(VideoRecognitionMode.DECODE_ONLY, restored.recognitionMode)
            assertTrue(restored.resumeWarning.orEmpty().contains("فایل را دوباره انتخاب کنید"))
            instrumentation.runOnMainSync { model.startOrResume() }
            val terminal = awaitState(model) {
                it.decodeStatus == DecodeStatus.COMPLETE || it.decodeStatus == DecodeStatus.ERROR
            }
            assertEquals(DecodeStatus.COMPLETE, terminal.decodeStatus)
            assertEquals(VideoRecognitionMode.DECODE_ONLY, terminal.recognitionMode)
            assertEquals(5L, terminal.decodedFrames)
            assertEquals(0, terminal.recognized)
            assertNull(store.load())
        } finally {
            store.clear()
            if (resolver.persistedUriPermissions.any { it.uri == contentUri && it.isReadPermission }) {
                resolver.releasePersistableUriPermission(contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.revokeUriPermission(
                contentUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        }
    }

    @Test
    fun terminalDecodeStatesReleasePersistableContentUriPermission() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val contentUri = Uri.parse("content://com.example.iranplatereader.test.video/synthetic.mp4")
        val resolver = context.contentResolver
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        context.grantUriPermission(
            context.packageName,
            contentUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )
        try {
            resolver.takePersistableUriPermission(contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val model = VideoImportViewModel(context.applicationContext as Application)
            instrumentation.runOnMainSync { model.select(contentUri) }
            val loaded = awaitState(model) { !it.reading }
            assertNotNull(loaded.metadata)
            assertTrue(resolver.persistedUriPermissions.any {
                it.uri == contentUri && it.isReadPermission
            })

            instrumentation.runOnMainSync { model.startOrResume() }
            val terminal = awaitState(model) {
                it.decodeStatus == DecodeStatus.COMPLETE || it.decodeStatus == DecodeStatus.ERROR
            }
            assertEquals(DecodeStatus.COMPLETE, terminal.decodeStatus)
            assertFalse(resolver.persistedUriPermissions.any {
                it.uri == contentUri && it.isReadPermission
            })
        } finally {
            if (resolver.persistedUriPermissions.any { it.uri == contentUri && it.isReadPermission }) {
                resolver.releasePersistableUriPermission(contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.revokeUriPermission(
                contentUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        }
    }

    @Test
    fun immediateCancelOfPendingReadClearsStateAndGrant() = withPersistableVideoGrant("cancel-pending.mp4") { uri ->
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val resolver = context.contentResolver
        val model = VideoImportViewModel(context.applicationContext as Application)
        instrumentation.runOnMainSync {
            model.select(uri)
            assertTrue(model.state.value.reading)
            model.cancel()
            assertEquals(VideoImportState(), model.state.value)
            assertFalse(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
        }
        instrumentation.waitForIdleSync()
        assertEquals(VideoImportState(), model.state.value)
    }

    @Test
    fun supersededPendingReadReleasesOnlyObsoleteGrant() = withPersistableVideoGrant("superseded.mp4") { old ->
        withPersistableVideoGrant("current.mp4") { current ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val resolver = context.contentResolver
            val model = VideoImportViewModel(context.applicationContext as Application)
            instrumentation.runOnMainSync {
                model.select(old)
                model.select(current)
                model.select(current) // same URI must not revoke the current request
            }
            val loaded = awaitState(model) { !it.reading }
            assertNotNull(loaded.metadata)
            assertNull(loaded.error)
            assertFalse(resolver.persistedUriPermissions.any { it.uri == old && it.isReadPermission })
            assertTrue(resolver.persistedUriPermissions.any { it.uri == current && it.isReadPermission })
            instrumentation.runOnMainSync { model.cancel() }
            assertFalse(resolver.persistedUriPermissions.any { it.uri == current && it.isReadPermission })
        }
    }

    @Test
    fun failedRestoredSourceReleasesItsGrantAndClearsCheckpoint() = withPersistableVideoGrant("changed-restore.mp4") { uri ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val store = DecodeResumeStore(context)
        val sha = runBlocking {
            requireNotNull(resolver.openInputStream(uri)).use { sourceFingerprint(it) }
        }
        val different = (if (sha[0] == '0') "1" else "0") + sha.drop(1)
        assertTrue(store.save(SavedDecode(uri, different, DecodeCheckpoint(1, 42))))
        try {
            val model = VideoImportViewModel(context.applicationContext as Application)
            val failed = awaitState(model) { !it.reading }
            assertNotNull(failed.error)
            assertNull(failed.checkpoint)
            assertNull(store.load())
            assertFalse(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
        } finally { store.clear() }
    }

    @Test
    fun failedReplacementPreservesRestoredCheckpointAndGrantEvenWhenRestoreIsPending() =
        withPersistableVideoGrant("synthetic.mp4") { uri ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val resolver = context.contentResolver
            val store = DecodeResumeStore(context)
            val digest = runBlocking {
                requireNotNull(resolver.openInputStream(uri)).use { sourceFingerprint(it) }
            }
            val saved = SavedDecode(uri, digest, DecodeCheckpoint(1, 42))
            val bad = File.createTempFile("bad-replacement-", ".mp4", context.cacheDir)
            try {
                assertTrue(store.save(saved))
                lateinit var model: VideoImportViewModel
                instrumentation.runOnMainSync {
                    model = VideoImportViewModel(context.applicationContext as Application)
                    model.select(Uri.fromFile(bad))
                }
                repeat(2) { pass ->
                    if (pass == 1) instrumentation.runOnMainSync { model.select(Uri.fromFile(bad)) }
                    val state = awaitState(model) { !it.reading }
                    assertNotNull(state.error)
                    assertEquals(DecodeStatus.PAUSED, state.decodeStatus)
                    assertEquals(saved.checkpoint, state.checkpoint)
                    assertEquals(saved, store.load())
                    assertTrue(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
                }
                instrumentation.runOnMainSync { model.cancel() }
                assertNull(store.load())
            } finally {
                store.clear()
                bad.delete()
            }
        }

    @Test
    fun cancellingReplacementLeavesIncumbentAndItsPermissionIntact() =
        withPersistableVideoGrant("synthetic.mp4") { uri ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val resolver = context.contentResolver
            val store = DecodeResumeStore(context)
            val digest = runBlocking {
                requireNotNull(resolver.openInputStream(uri)).use { sourceFingerprint(it) }
            }
            val saved = SavedDecode(uri, digest, DecodeCheckpoint(1, 42))
            try {
                assertTrue(store.save(saved))
                lateinit var model: VideoImportViewModel
                instrumentation.runOnMainSync {
                    model = VideoImportViewModel(context.applicationContext as Application)
                    model.select(uri)
                    model.cancel()
                }
                val restored = awaitState(model) { !it.reading }
                assertEquals(saved.checkpoint, restored.checkpoint)
                instrumentation.runOnMainSync {
                    model.select(uri)
                    model.cancel()
                }
                assertEquals(restored, model.state.value)
                assertEquals(saved, store.load())
                assertTrue(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
                instrumentation.runOnMainSync { model.cancel() }
            } finally { store.clear() }
        }

    @Test
    fun concurrentViewModelsCannotReplaceOrClearIncumbentCheckpoint() =
        withPersistableVideoGrant("synthetic.mp4") { uri ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val app = context.applicationContext as Application
            val resolver = context.contentResolver
            val store = DecodeResumeStore(context)
            val (digest, checkpoint) = runBlocking {
                val sha = requireNotNull(resolver.openInputStream(uri)).use { sourceFingerprint(it) }
                var position: DecodeCheckpoint? = null
                VideoFrameDecoder(context).decode(uri) { _, frame ->
                    if (frame.frameIndex == 1L) position = frame
                }
                sha to checkNotNull(position)
            }
            val saved = SavedDecode(uri, digest, checkpoint)
            var owner: VideoImportViewModel? = null
            var competitor: VideoImportViewModel? = null
            try {
                assertTrue(store.save(saved))
                instrumentation.runOnMainSync { owner = VideoImportViewModel(app) }
                val incumbent = checkNotNull(owner)
                val restored = awaitState(incumbent) { !it.reading }
                assertEquals(DecodeStatus.PAUSED, restored.decodeStatus)
                assertEquals(saved.checkpoint, restored.checkpoint)

                instrumentation.runOnMainSync {
                    competitor = VideoImportViewModel(app)
                    val other = checkNotNull(competitor)
                    assertNotNull(other.state.value.error)
                    assertFalse(other.state.value.reading)
                    other.select(uri)
                    assertNotNull(other.state.value.error)
                    assertFalse(other.state.value.reading)
                    assertNull(other.state.value.metadata)
                    other.cancel()
                }
                assertEquals(saved, store.load())
                assertEquals(restored, incumbent.state.value)
                assertTrue(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })

                val other = checkNotNull(competitor)
                instrumentation.runOnMainSync {
                    incumbent.startOrResume()
                    assertEquals(DecodeStatus.RUNNING, incumbent.state.value.decodeStatus)
                    other.select(uri)
                    assertNotNull(other.state.value.error)
                    assertFalse(other.state.value.reading)
                }
                val end = awaitState(incumbent) { it.decodeStatus in setOf(DecodeStatus.COMPLETE, DecodeStatus.ERROR) }
                assertEquals(DecodeStatus.COMPLETE, end.decodeStatus)
                assertEquals(5L, end.decodedFrames)
                assertNull(store.load())
                instrumentation.runOnMainSync { other.select(uri) }
                val loaded = awaitState(other) { !it.reading }
                assertNull(loaded.error)
                assertNotNull(loaded.metadata)
                assertEquals(5L, loaded.previousImport?.decodedFrames)
            } finally {
                instrumentation.runOnMainSync {
                    owner?.cancel()
                    competitor?.cancel()
                }
                store.clear()
            }
        }

    @Test
    fun previouslyBlockedViewModelPreservesRestorableSourceOnFailedReplacementAfterOwnerClears() =
        withPersistableVideoGrant("synthetic.mp4") { uri ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val app = context.applicationContext as Application
            val resolver = context.contentResolver
            val store = DecodeResumeStore(context)
            val holder = androidx.lifecycle.ViewModelStore()
            val digest = runBlocking {
                requireNotNull(resolver.openInputStream(uri)).use { sourceFingerprint(it) }
            }
            val saved = SavedDecode(uri, digest, DecodeCheckpoint(1, 42))
            val invalid = File.createTempFile("competing-bad-", ".mp4", context.cacheDir)
            var competitor: VideoImportViewModel? = null
            try {
                assertTrue(store.save(saved))
                lateinit var owner: VideoImportViewModel
                instrumentation.runOnMainSync {
                    owner = androidx.lifecycle.ViewModelProvider(
                        holder, androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.getInstance(app),
                    )[VideoImportViewModel::class.java]
                }
                assertEquals(saved.checkpoint, awaitState(owner) { !it.reading }.checkpoint)
                instrumentation.runOnMainSync {
                    competitor = VideoImportViewModel(app)
                    assertNotNull(checkNotNull(competitor).state.value.error)
                    holder.clear()
                }
                val other = checkNotNull(competitor)
                instrumentation.runOnMainSync { other.select(Uri.fromFile(invalid)) }
                val state = awaitState(other) { !it.reading }
                assertNotNull(state.error)
                assertEquals(DecodeStatus.PAUSED, state.decodeStatus)
                assertEquals(saved.checkpoint, state.checkpoint)
                assertEquals(saved, store.load())
                assertTrue(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
            } finally {
                instrumentation.runOnMainSync {
                    holder.clear()
                    competitor?.cancel()
                }
                store.clear()
                invalid.delete()
            }
        }

    @Test
    fun renamedCopyFindsCompletedImportAndCanBeReprocessed() = withSyntheticVideo { context, uri ->
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = context.applicationContext as Application
        val copy = File.createTempFile("renamed-", ".mp4", context.cacheDir)
        try {
            File(requireNotNull(uri.path)).copyTo(copy, overwrite = true)
            for (file in listOf(uri, Uri.fromFile(copy))) {
                val model = VideoImportViewModel(app)
                instrumentation.runOnMainSync { model.select(file) }
                val ready = awaitState(model) { !it.reading }
                if (file != uri) assertEquals(5L, ready.previousImport?.decodedFrames)
                instrumentation.runOnMainSync { model.startOrResume() }
                val end = awaitState(model) { it.decodeStatus in setOf(DecodeStatus.COMPLETE, DecodeStatus.ERROR) }
                assertEquals(DecodeStatus.COMPLETE, end.decodeStatus)
                assertEquals(5L, end.decodedFrames)
            }
        } finally {
            copy.delete()
        }
    }

    private fun withPersistableVideoGrant(name: String, action: (Uri) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val uri = Uri.parse("content://com.example.iranplatereader.test.video/$name")
        val resolver = context.contentResolver
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        context.grantUriPermission(context.packageName, uri, flags)
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            action(uri)
        } finally {
            if (resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }) {
                resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.revokeUriPermission(uri, flags)
        }
    }

    private fun awaitState(
        model: VideoImportViewModel,
        predicate: (VideoImportState) -> Boolean,
    ): VideoImportState = runBlocking {
        withTimeoutOrNull(15_000) { model.state.first(predicate) }
            ?: throw AssertionError("Timed out waiting for state; last state: ${model.state.value}")
    }
}
