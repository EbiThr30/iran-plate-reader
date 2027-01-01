package com.example.iranplatereader.app.media

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.iranplatereader.core.database.PlateReaderDatabase
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertArrayEquals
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
    fun selectedVideoUsesOnlyProviderDisplayNameAndRejectsPaths() =
        withPersistableVideoGrant("display-name-test.mp4") { named ->
            withPersistableVideoGrant("display-name-invalid.mp4") { invalid ->
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                val app = instrumentation.targetContext.applicationContext as Application
                val model = VideoImportViewModel(app)
                try {
                    instrumentation.runOnMainSync { model.select(named) }
                    val loaded = awaitState(model) { !it.reading }
                    assertNull(loaded.error)
                    assertEquals("synthetic-provider-name.mp4", loaded.displayName)
                    instrumentation.runOnMainSync { model.select(invalid) }
                    val unnamed = awaitState(model) { !it.reading }
                    assertNull(unnamed.error)
                    assertNull(unnamed.displayName)
                } finally {
                    instrumentation.runOnMainSync { model.cancel() }
                }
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
    fun insufficientSpaceBeforeFirstFrameKeepsDurableSessionAndCanRetry() =
        runStorageRecovery(failureFrame = 0, enoughChecks = 0, previousObservations = 0)

    @Test
    fun insufficientSpaceDuringSecondPlateKeepsCommittedPairAndReplaysFrameOnce() =
        runStorageRecovery(failureFrame = 1, enoughChecks = 5, previousObservations = 3)

    @Test
    fun fullDatabaseAfterCommitRestoresSameSessionAndReplaysWithoutDuplicates() =
        runStorageRecovery(failureFrame = 1, enoughChecks = 0, previousObservations = 4,
            sqliteFullAfterCommit = true, recreate = true, failStartupRestore = true)

    @Test
    fun storageClassificationRequiresExplicitDiskFullEvidence() {
        assertTrue(isVideoStorageFull(android.database.sqlite.SQLiteFullException("full")))
        assertTrue(isVideoStorageFull(java.io.IOException("write failed",
            android.system.ErrnoException("write", android.system.OsConstants.ENOSPC))))
        assertTrue(isVideoStorageFull(EvidenceSpaceException()))
        assertFalse(isVideoStorageFull(java.io.IOException("codec failed")))
        assertFalse(isVideoStorageFull(java.io.IOException("access denied",
            android.system.ErrnoException("write", android.system.OsConstants.EACCES))))
    }

    private fun runStorageRecovery(failureFrame: Long, enoughChecks: Int, previousObservations: Int,
        sqliteFullAfterCommit: Boolean = false, recreate: Boolean = false,
        failStartupRestore: Boolean = false) =
        withPersistableVideoGrant("synthetic.mp4") { uri ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val app = context.applicationContext as Application
            val resolver = context.contentResolver
            val resume = DecodeResumeStore(context)
            val fixture = SyntheticImportFixture(app, failureFrame, enoughChecks, sqliteFullAfterCommit)
            var holder = androidx.lifecycle.ViewModelStore()
            fun createModel(): VideoImportViewModel = androidx.lifecycle.ViewModelProvider(
                holder, object : androidx.lifecycle.ViewModelProvider.Factory {
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                        return requireNotNull(modelClass.cast(VideoImportViewModel(app, fixture.services)))
                    }
                },
            )[VideoImportViewModel::class.java]
            lateinit var model: VideoImportViewModel
            instrumentation.runOnMainSync { model = createModel() }
            var competing: VideoImportViewModel? = null
            try {
                instrumentation.runOnMainSync { model.select(uri) }
                assertNull(awaitState(model) { !it.reading }.error)
                instrumentation.runOnMainSync { model.startOrResume() }
                val paused = awaitState(model) { it.decodeStatus in setOf(DecodeStatus.PAUSED, DecodeStatus.ERROR) }
                assertEquals(DecodeStatus.PAUSED, paused.decodeStatus)
                assertEquals(VideoRecognitionMode.LOCAL_MODEL, paused.recognitionMode)
                assertTrue(paused.error.orEmpty().contains("فضای کافی"))
                assertEquals(failureFrame, paused.decodedFrames)
                assertEquals(if (failureFrame == 0L) null else failureFrame - 1, paused.checkpoint?.frameIndex)
                assertNull(paused.completedGroupId)
                assertTrue(paused.durableResume)
                val saved = requireNotNull(resume.load())
                assertEquals(uri, saved.uri)
                assertEquals(failureFrame == 0L, saved.beforeFirstFrame)
                assertNotNull(saved.recognition)
                val group = fixture.groups.single()
                assertEquals(group, org.json.JSONObject(requireNotNull(saved.recognition)).getString("project"))
                assertEquals(previousObservations, fixture.observationCount(group))
                assertTrue(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })

                instrumentation.runOnMainSync {
                    competing = VideoImportViewModel(app, fixture.services)
                    checkNotNull(competing).select(uri)
                    assertNotNull(checkNotNull(competing).state.value.error)
                    checkNotNull(competing).cancel()
                }
                assertEquals(saved, resume.load())
                assertTrue(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })

                if (recreate) {
                    instrumentation.runOnMainSync {
                        holder.clear()
                        holder = androidx.lifecycle.ViewModelStore()
                        fixture.failRestoreOnce = failStartupRestore
                        model = createModel()
                    }
                    if (failStartupRestore) {
                        val blocked = awaitState(model) { !it.reading }
                        assertEquals(DecodeStatus.PAUSED, blocked.decodeStatus)
                        assertTrue(blocked.error.orEmpty().contains("فضای کافی"))
                        assertEquals(saved, resume.load())
                        assertTrue(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
                        instrumentation.runOnMainSync { model.startOrResume() }
                    }
                    val restored = awaitState(model) { !it.reading }
                    assertEquals(DecodeStatus.PAUSED, restored.decodeStatus)
                    assertEquals(paused.checkpoint, restored.checkpoint)
                    assertEquals(saved, resume.load())
                    assertEquals(previousObservations, fixture.observationCount(group))
                }
                instrumentation.runOnMainSync { model.startOrResume() }
                val complete = awaitState(model) { it.decodeStatus in setOf(DecodeStatus.COMPLETE, DecodeStatus.ERROR, DecodeStatus.PAUSED) }
                assertEquals(DecodeStatus.COMPLETE, complete.decodeStatus)
                assertEquals(5L, complete.decodedFrames)
                assertEquals(2, complete.recognized)
                assertEquals(group, complete.completedGroupId)
                assertEquals(setOf(group), fixture.groups)
                assertEquals(10, fixture.observationCount(group))
                val tracks = fixture.tracks(group)
                assertEquals(2, tracks.size)
                assertTrue(tracks.all { it.observationCount == 5 })
                assertNull(resume.load())
                assertFalse(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
            } finally {
                instrumentation.runOnMainSync {
                    model.cancel()
                    competing?.cancel()
                }
                awaitState(model) { it.decodeStatus !in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING) }
                instrumentation.runOnMainSync { holder.clear() }
                resume.clear()
                fixture.close()
            }
        }

    @Test
    fun repeatedLedgerCommitForSameRecognizedGroupIsIdempotentButNewGroupIsNot() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val digest = UUID.randomUUID().toString()
        val a = UUID.randomUUID().toString()
        val b = UUID.randomUUID().toString()
        VideoImportLedger(context).use { ledger ->
            try {
                ledger.record(digest, CompletedVideoImport(a, 2, 5))
                ledger.record(digest, CompletedVideoImport(a, 2, 5))
                ledger.record(digest, CompletedVideoImport(b, 2, 5))
                ledger.record(digest, CompletedVideoImport(null, 0, 5))
                ledger.record(digest, CompletedVideoImport(null, 0, 5))
                ledger.readableDatabase.rawQuery("SELECT COUNT(*) FROM completed WHERE digest = ?",
                    arrayOf(digest)).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(4, cursor.getInt(0))
                }
                assertEquals(b, ledger.previous(digest)?.projectId)
            } finally {
                ledger.writableDatabase.delete("completed", "digest = ?", arrayOf(digest))
            }
        }
    }

    @Test
    fun damagedLedgerIsPreservedAndReportsFailure() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "synthetic-corrupt-ledger-${UUID.randomUUID()}")
        assertTrue(directory.mkdirs())
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String): File = File(directory, name)
            override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?,
                errorHandler: DatabaseErrorHandler?): SQLiteDatabase =
                SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).path, factory, errorHandler)
        }
        val file = File(directory, "video_import_history.db")
        try {
            val damaged = ByteArray(4096) { 0x41 }
            file.writeBytes(damaged)
            VideoImportLedger(isolated).use { ledger ->
                assertTrue(runCatching { ledger.previous("synthetic") }.isFailure)
                assertTrue(runCatching {
                    ledger.record("synthetic", CompletedVideoImport(null, 0, 1))
                }.isFailure)
            }
            assertArrayEquals(damaged, file.readBytes())
        } finally { directory.deleteRecursively() }
    }

    @Test
    fun completedGroupFollowsActualAThenBAndReprocessedAWithoutStaleZeroOrCancelRoute() =
        withSyntheticVideo("synthetic-video.mp4") { context, a ->
            withSyntheticVideo("synthetic-vfr.mp4") { _, b ->
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                val app = context.applicationContext as Application
                val fixture = SyntheticImportFixture(app)
                val model = VideoImportViewModel(app, fixture.services)
                fun complete(uri: Uri): VideoImportState {
                    instrumentation.runOnMainSync { model.select(uri) }
                    val ready = awaitState(model) { !it.reading }
                    assertNull(ready.error)
                    assertNull(ready.completedGroupId)
                    instrumentation.runOnMainSync { model.startOrResume() }
                    return awaitState(model) { it.decodeStatus in setOf(DecodeStatus.COMPLETE, DecodeStatus.ERROR) }.also {
                        assertEquals(DecodeStatus.COMPLETE, it.decodeStatus)
                    }
                }
                try {
                    val first = requireNotNull(complete(a).completedGroupId)
                    val second = requireNotNull(complete(b).completedGroupId)
                    assertFalse(first == second)
                    instrumentation.runOnMainSync { model.select(a) }
                    val readyAgain = awaitState(model) { !it.reading }
                    assertEquals(first, readyAgain.previousImport?.projectId)
                    assertNull(readyAgain.completedGroupId)
                    instrumentation.runOnMainSync { model.startOrResume() }
                    val reprocessed = awaitState(model) { it.decodeStatus in setOf(DecodeStatus.COMPLETE, DecodeStatus.ERROR) }
                    val third = requireNotNull(reprocessed.completedGroupId)
                    assertEquals(DecodeStatus.COMPLETE, reprocessed.decodeStatus)
                    assertEquals(3, setOf(first, second, third).size)
                    for (id in listOf(first, second, third)) assertEquals(10, fixture.observationCount(id))

                    fixture.empty = true
                    val zero = complete(a)
                    assertEquals(0, zero.recognized)
                    assertNull(zero.completedGroupId)
                    instrumentation.runOnMainSync { model.cancel() }
                    assertNull(model.state.value.completedGroupId)
                    assertEquals(DecodeStatus.IDLE, model.state.value.decodeStatus)
                    assertEquals(10, fixture.observationCount(third))
                } finally {
                    instrumentation.runOnMainSync { model.cancel() }
                    awaitState(model) { it.decodeStatus !in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING) }
                    fixture.close()
                }
            }
        }

    /** Uses real synthetic video frames, PlateSession/Room, pair journaling and
     * evidence space checks; only replaces the ONNX predictions with opaque
     * fixed test readings. Named DB keeps user-visible/demo fixture DB untouched. */
    private class SyntheticImportFixture(
        private val app: Application,
        private val failureFrame: Long? = null,
        private val enoughChecks: Int = 0,
        private val sqliteFullAfterCommit: Boolean = false,
    ) : Closeable {
        private val name = "synthetic-import-${UUID.randomUUID()}.db"
        val groups = ConcurrentHashMap.newKeySet<String>()
        private val failOnce = AtomicBoolean(true)
        @Volatile var empty = false
        @Volatile var failRestoreOnce = false
        private fun openDatabase() = PlateReaderDatabase.create(app, name)

        val services = VideoImportServices(
            hasModel = { true },
            openDatabase = {
                if (failRestoreOnce) {
                    failRestoreOnce = false
                    throw android.database.sqlite.SQLiteFullException("synthetic disk full on startup restore")
                }
                openDatabase()
            },
            processor = { context, session, _ ->
                groups += session.groupId
                val db = openDatabase()
                val store = EvidenceStore(context)
                object : VideoImportFrameProcessor {
                    override fun due(timeUs: Long) = true
                    override suspend fun process(bitmap: Bitmap, timeUs: Long, frameIndex: Long,
                        retryDetailScale: Float, detailEvidence: Boolean, renderDetail: (() -> Bitmap)?): Int {
                        val total = 16L * 1024 * 1024 * 1024
                        val enough = EvidenceStorageSpace(total, EvidenceStoragePolicy.requiredBytes(total, 2))
                        val low = EvidenceStorageSpace(total, 0)
                        val failFrame = frameIndex == failureFrame && failOnce.compareAndSet(true, false)
                        if (failFrame && !sqliteFullAfterCommit) {
                            var checks = 0
                            store.storageSpaceForTest = { if (++checks <= enoughChecks) enough else low }
                        } else store.storageSpaceForTest = { enough }
                        val readings = if (empty) emptyList() else listOf(
                            Reading(Hit(0, .9f, bitmap.width * .25f, bitmap.height * .5f,
                                bitmap.width * .30f, bitmap.height * .18f), "SYNTHETIC-A", .8f, false),
                            Reading(Hit(0, .9f, bitmap.width * .75f, bitmap.height * .5f,
                                bitmap.width * .30f, bitmap.height * .18f), "SYNTHETIC-B", .8f, false),
                        )
                        session.recordFrame(db, store, bitmap, timeUs, readings, frameIndex = frameIndex)
                        if (failFrame && sqliteFullAfterCommit) {
                            throw android.database.sqlite.SQLiteFullException("synthetic disk full after committed frame")
                        }
                        return session.count
                    }
                    override fun close() = db.close()
                }
            },
        )

        fun tracks(group: String) = runBlocking {
            val db = openDatabase()
            try { db.vehicleTrackDao().getByProject(group) } finally { db.close() }
        }

        fun observationCount(group: String): Int = runBlocking {
            val db = openDatabase()
            try { db.vehicleTrackDao().getByProject(group).sumOf { db.plateObservationDao().countByTrack(it.id) } }
            finally { db.close() }
        }

        override fun close() {
            runBlocking {
                val db = openDatabase()
                val store = EvidenceStore(app)
                try {
                    store.recoverPendingObservations(db)
                    for (group in groups) {
                        for (track in db.vehicleTrackDao().getByProject(group)) {
                            for (observation in db.plateObservationDao().getByTrack(track.id)) {
                                val pair = store.archivedPair(observation.id, track.id, observation.timestampTicks)
                                if (pair != null) {
                                    store.delete(pair.first)
                                    store.delete(pair.second)
                                    store.forgetPair(observation.id)
                                }
                            }
                        }
                    }
                } finally { db.close() }
                // Synthetic tests must not leave pointers to the isolated test DB
                // in the actual append-only video ledger used by later tests.
                VideoImportLedger(app).use { ledger ->
                    groups.forEach { id ->
                        ledger.writableDatabase.delete("completed", "project = ?", arrayOf(id))
                    }
                }
                app.deleteDatabase(name)
            }
        }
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
