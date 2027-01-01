package com.example.iranplatereader.app.media

import android.app.Application
import android.content.Intent
import android.database.sqlite.SQLiteFullException
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.iranplatereader.core.database.PlateReaderDatabase
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DecodeStatus { IDLE, RUNNING, STOPPING, PAUSED, COMPLETE, ERROR }

/** Indicates the current/last decode run, not model coverage before a saved checkpoint. */
enum class VideoRecognitionMode { NOT_STARTED, DECODE_ONLY, LOCAL_MODEL }

internal fun videoOptionsEditable(state: VideoImportState): Boolean =
    !state.reading && state.decodeStatus in setOf(DecodeStatus.IDLE, DecodeStatus.COMPLETE, DecodeStatus.ERROR)

private class VideoModelOpenException(cause: Exception) : Exception(cause)
private class VideoRecognitionRecoveryException(cause: Exception) : Exception(cause)
private class VideoCheckpointWriteException : IOException("Cannot initialize video checkpoint")

/** Preserve the safe session for explicit disk-full failures, not arbitrary codec IO errors.
 * Android can report ENOSPC as the nested cause of a FileOutputStream/fsync failure,
 * and a full Room/SQLite database need not pass the JPEG space preflight. */
internal fun isVideoStorageFull(failure: Throwable): Boolean {
    var current: Throwable? = failure
    repeat(16) {
        val cause = current ?: return false
        if (cause is EvidenceSpaceException || cause is SQLiteFullException ||
            cause is ErrnoException && cause.errno == OsConstants.ENOSPC) return true
        current = cause.cause
    }
    return false
}

/** Narrow synthetic-test seam around frame processing; production always uses the
 * digest-validated LocalModel and real PlateProcessor. */
internal interface VideoImportFrameProcessor : Closeable {
    fun due(timeUs: Long): Boolean
    suspend fun process(bitmap: Bitmap, timeUs: Long, frameIndex: Long, retryDetailScale: Float,
        detailEvidence: Boolean, renderDetail: (() -> Bitmap)?): Int
}

internal class VideoImportServices(
    val hasModel: (Application) -> Boolean,
    val openDatabase: (Application) -> PlateReaderDatabase,
    val processor: (Application, PlateSession, Long) -> VideoImportFrameProcessor,
) {
    companion object {
        val Production = VideoImportServices(
            hasModel = { LocalModel.installed(it) },
            openDatabase = { PlateReaderDatabase.create(it) },
            processor = { context, session, interval ->
                val delegate = PlateProcessor(context, session, interval)
                object : VideoImportFrameProcessor {
                    override fun due(timeUs: Long) = delegate.due(timeUs)
                    override suspend fun process(bitmap: Bitmap, timeUs: Long, frameIndex: Long,
                        retryDetailScale: Float, detailEvidence: Boolean, renderDetail: (() -> Bitmap)?) =
                        delegate.process(bitmap, timeUs, frameIndex, retryDetailScale, detailEvidence, renderDetail)
                    override fun close() = delegate.close()
                }
            },
        )
    }
}

data class VideoImportState(
    val metadata: VideoMetadata? = null,
    val previousImport: CompletedVideoImport? = null,
    val reading: Boolean = false,
    val decodeStatus: DecodeStatus = DecodeStatus.IDLE,
    val recognized: Int = 0,
    val decodedFrames: Long = 0,
    val checkpoint: DecodeCheckpoint? = null,
    val preview: Bitmap? = null,
    val previewError: String? = null,
    val durableResume: Boolean = false,
    val resumeWarning: String? = null,
    val error: String? = null,
    val recognitionMode: VideoRecognitionMode = VideoRecognitionMode.NOT_STARTED,
    // Set only by a successful recognition run, never by a prior-import hint.
    val completedGroupId: String? = null,
    // Provider metadata only; never derive a filename from the URI/path or persist it.
    val displayName: String? = null,
)

class VideoImportViewModel internal constructor(
    application: Application,
    private val services: VideoImportServices,
) : AndroidViewModel(application) {
    // AndroidViewModelFactory resolves this ordinary public constructor.
    constructor(application: Application) : this(application, VideoImportServices.Production)
    private val reader = VideoMetadataReader(application)
    private var plateSession: PlateSession? = null
    // A partially applied multi-plate frame must resume from the active
    // associations before that frame, not the mutated in-memory session.
    @Volatile private var recognitionRecovery: String? = null
    // Only a validated session snapshot may resume OCR after process death.
    private var inProcessMode = VideoRecognitionMode.NOT_STARTED
    private var inProcessOptions: VideoProcessingOptions? = null
    private val decoder = VideoFrameDecoder(application)
    private val resumeStore = DecodeResumeStore(application)
    private val mutableState = MutableStateFlow(VideoImportState())
    val state = mutableState.asStateFlow()
    private val mutableOptions = MutableStateFlow(VideoProcessingOptions())
    internal val options = mutableOptions.asStateFlow()

    internal fun setProcessingOptions(options: VideoProcessingOptions) {
        if (videoOptionsEditable(mutableState.value)) mutableOptions.value = options
    }
    private val importOwner = Any()
    private var finalizing = false
    private var restoring: SavedDecode? = null
    private var selecting = false
    private var selectedUri: Uri? = null
    private var selectedFingerprint: String? = null
    private var durableResume = false
    private var readJob: Job? = null
    private var pendingReadUri: Uri? = null
    private var decodeJob: Job? = null
    private var requestId = 0L
    @Volatile private var discardOnStop = false

    init {
        if (VideoImportOwnership.tryAcquire(importOwner)) {
            val saved = resumeStore.load()
            if (saved != null) restore(saved)
            else VideoImportOwnership.release(importOwner)
        } else {
            mutableState.value = mutableState.value.copy(error = ANOTHER_IMPORT_NOTICE)
        }
    }

    private fun releaseIdleOwnership() {
        if (!selecting && restoring == null && selectedUri == null) {
            VideoImportOwnership.release(importOwner)
        }
    }

    fun select(uri: Uri) {
        if (mutableState.value.decodeStatus in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING)) {
            mutableState.value = mutableState.value.copy(error = "ابتدا رمزگشایی جاری را متوقف کنید.")
            return
        }
        if (!VideoImportOwnership.tryAcquire(importOwner)) {
            mutableState.value = mutableState.value.copy(error = ANOTHER_IMPORT_NOTICE)
            return
        }
        // An older Activity may have finished clearing after this instance was
        // originally rejected. Treat its now-restorable checkpoint as the
        // incumbent: unsuccessful replacement must not erase it or its grant.
        if (selectedUri == null && restoring == null) restoring = resumeStore.load()
        val previousUri = selectedUri ?: restoring?.uri
        abandonPendingRead(keepUri = uri)
        val currentRequest = requestId
        // The incumbent owns its URI grant, decoder position and recognition session until commit.
        mutableState.value = mutableState.value.copy(reading = true, error = null)
        pendingReadUri = uri
        selecting = true
        readJob = viewModelScope.launch {
            try {
                val persisted = persistReadPermission(uri)
                var historyError: String? = null
                val (source, fingerprint, prior) = withContext(Dispatchers.IO) {
                    val metadata = reader.read(uri)
                    decoder.verifyFirstFrame(uri)
                    val digest = fingerprint(uri)
                    // Damaged history is reported, but must not block importing a readable video.
                    val prior = try {
                        VideoImportLedger(getApplication<Application>()).use { it.previous(digest) }
                    } catch (_: android.database.sqlite.SQLiteDatabaseCorruptException) {
                        historyError = "سابقهٔ ویدئو آسیب دیده است و خوانده نشد؛ فایل اصلی آن حفظ شد."
                        null
                    }
                    Triple(metadata to displayName(uri), digest, prior)
                }
                val (metadata, name) = source
                if (currentRequest == requestId) {
                    if (previousUri != null && !resumeStore.clear()) {
                        reportReadError(currentRequest, uri, "تعویض ویدئو ممکن نشد؛ فضای ذخیره‌سازی را بررسی کنید.")
                        return@launch
                    }
                    pendingReadUri = null
                    selecting = false
                    restoring = null
                    if (previousUri != uri) releasePersistableReadPermission(previousUri)
                    clearInProcessRecognition()
                    selectedUri = uri
                    selectedFingerprint = fingerprint
                    durableResume = persisted
                    mutableState.value = VideoImportState(metadata = metadata, durableResume = persisted,
                        previousImport = prior, displayName = name, error = historyError)
                }
            } catch (error: CancellationException) {
                if (currentRequest == requestId) abandonPendingRead()
                throw error
            } catch (_: IOException) {
                reportReadError(currentRequest, uri, "خواندن ویدئو ممکن نیست؛ فایل دیگری انتخاب کنید.")
            } catch (_: SecurityException) {
                reportReadError(currentRequest, uri, "اجازه دسترسی به ویدئو در دسترس نیست.")
            } catch (_: IllegalArgumentException) {
                reportReadError(currentRequest, uri, "اطلاعات ویدئو معتبر یا پشتیبانی‌شده نیست.")
            } catch (_: IllegalStateException) {
                reportReadError(currentRequest, uri, "خواندن ساختار ویدئو ممکن نیست.")
            } catch (_: RuntimeException) {
                reportReadError(currentRequest, uri, "خواندن ویدئو ممکن نیست؛ فایل دیگری انتخاب کنید.")
            }
        }
    }

    fun startOrResume() {
        val current = mutableState.value
        // Recovery can be blocked by a temporarily full Room database after source
        // validation. Retry the original snapshot, not a new import of the same bytes.
        val pendingRestore = restoring
        if (!current.reading && current.decodeStatus == DecodeStatus.PAUSED && pendingRestore != null) {
            restore(pendingRestore)
            return
        }
        val uri = selectedUri
        val fingerprint = selectedFingerprint
        if (uri == null || fingerprint == null || current.metadata == null || current.reading) {
            mutableState.value = current.copy(error = "ابتدا یک فایل ویدئوی معتبر انتخاب کنید.")
            return
        }
        if (current.decodeStatus == DecodeStatus.RUNNING || current.decodeStatus == DecodeStatus.STOPPING) {
            mutableState.value = current.copy(error = "رمزگشایی در حال انجام است.")
            return
        }
        if (!VideoImportOwnership.owns(importOwner)) {
            mutableState.value = current.copy(error = ANOTHER_IMPORT_NOTICE)
            return
        }
        val processingOptions = mutableOptions.value
        val paused = current.decodeStatus == DecodeStatus.PAUSED
        val checkpoint = if (paused) current.checkpoint else null
        val policy = videoStartPolicy(paused, checkpoint, inProcessMode, plateSession != null,
            inProcessOptions == processingOptions)
        if (policy == VideoStartPolicy.RESELECT_REQUIRED) {
            mutableState.value = current.copy(error = "وضعیت تشخیص قبلی قابل ادامه نیست؛ برای شروع از ابتدا فایل ویدئو را دوباره انتخاب کنید.")
            return
        }
        discardOnStop = false
        when (policy) {
            VideoStartPolicy.FRESH -> {
                clearInProcessRecognition()
                inProcessOptions = processingOptions
                plateSession = PlateSession(com.example.iranplatereader.core.model.SourceKind.VIDEO_FILE, uri.toString())
            }
            VideoStartPolicy.RESUME_DECODE_ONLY -> inProcessMode = VideoRecognitionMode.DECODE_ONLY
            VideoStartPolicy.RESUME_IN_PROCESS_MODEL -> Unit // retain the same in-memory PlateSession
            VideoStartPolicy.RESELECT_REQUIRED -> error("Already rejected")
        }
        mutableState.value = current.copy(
            recognized = plateSession?.count ?: 0,
            decodeStatus = DecodeStatus.RUNNING,
            recognitionMode = if (policy == VideoStartPolicy.RESUME_DECODE_ONLY) VideoRecognitionMode.DECODE_ONLY
                else VideoRecognitionMode.NOT_STARTED,
            resumeWarning = if (policy == VideoStartPolicy.RESUME_DECODE_ONLY) DECODE_ONLY_RESUME_NOTICE
                else current.resumeWarning,
            decodedFrames = if (checkpoint == null) 0 else current.decodedFrames,
            checkpoint = checkpoint,
            preview = if (checkpoint == null) null else current.preview,
            previewError = null,
            error = null,
            completedGroupId = null,
        )
        fun position(frame: DecodeCheckpoint) = SavedDecode(uri, fingerprint, frame,
            if (inProcessMode == VideoRecognitionMode.LOCAL_MODEL)
                recognitionRecovery ?: checkNotNull(plateSession).snapshot(processingOptions) else null)

        fun safePosition(): SavedDecode? = mutableState.value.checkpoint?.let(::position)
            ?: if (inProcessMode == VideoRecognitionMode.LOCAL_MODEL)
                position(DecodeCheckpoint(0, 0)).copy(beforeFirstFrame = true) else null

        suspend fun settleInterruptedRun(message: String? = null) = withContext(NonCancellable) {
            mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.STOPPING)
            val saveSucceeded = withContext(Dispatchers.IO) {
                if (discardOnStop) resumeStore.clear()
                else if (durableResume) {
                    val safe = safePosition()
                    if (safe == null) true else try {
                        resumeStore.save(safe)
                    } catch (_: RuntimeException) { false }
                } else true
            }
            // Recheck because cancel can arrive while a pause is saving on IO.
            if (discardOnStop) {
                withContext(Dispatchers.IO) { resumeStore.clear() }
                releasePersistableReadPermission(selectedUri)
                selectedUri = null
                selectedFingerprint = null
                durableResume = false
                clearInProcessRecognition()
                mutableState.value = VideoImportState()
                VideoImportOwnership.release(importOwner)
            } else {
                mutableState.value = mutableState.value.copy(
                    decodeStatus = DecodeStatus.PAUSED,
                    // Include observations already committed within a partial frame;
                    // uncommitted observations are replayed from the safe checkpoint.
                    recognized = plateSession?.count ?: mutableState.value.recognized,
                    recognitionMode = inProcessMode,
                    error = message ?: mutableState.value.error,
                    resumeWarning = if (saveSucceeded) mutableState.value.resumeWarning
                        else resumeSaveFailureWarning(),
                )
            }
        }
        decodeJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            var finalized = false
            try {
                var lastPreviewMs: Long? = null
                var lastSaveMs: Long? = null
                var previewAvailable = true
                val summary = withContext(Dispatchers.IO) {
                    requireSameSource(fingerprint, fingerprint(uri))
                    val app = getApplication<Application>()
                    if (policy == VideoStartPolicy.RESUME_IN_PROCESS_MODEL) recognitionRecovery?.let { safe ->
                        // The failed frame may already own committed observations. Restore
                        // its pre-frame associations from Room, including actual row counts;
                        // deterministic observation keys make replay of those rows idempotent.
                        try {
                            val recoveryDb = services.openDatabase(app)
                            val recovered = try {
                                PlateSession.restoreVideo(recoveryDb, uri.toString(), safe)
                            } finally { recoveryDb.close() }
                            check(recovered.second == processingOptions)
                            plateSession = recovered.first
                            recognitionRecovery = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            throw VideoRecognitionRecoveryException(failure)
                        }
                    }
                    val processor = try {
                        // A restored/decode-only checkpoint must never enable recognition
                        // midway through the source, even if a model has since appeared.
                        val openModel = shouldOpenVideoModel(policy,
                            policy != VideoStartPolicy.RESUME_DECODE_ONLY && services.hasModel(app))
                        if (openModel) services.processor(app, checkNotNull(plateSession), processingOptions.sampling.intervalUs) else null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        throw VideoModelOpenException(failure)
                    }
                    processor.use {
                        withContext(Dispatchers.Main.immediate) {
                            inProcessMode = if (processor == null) VideoRecognitionMode.DECODE_ONLY
                                else VideoRecognitionMode.LOCAL_MODEL
                            mutableState.value = mutableState.value.copy(recognitionMode = inProcessMode,
                                recognized = plateSession?.count ?: 0)
                        }
                        if (processor != null && durableResume && checkpoint == null) {
                            // Persist the session ID before the first Room commit, even for frame zero.
                            if (!resumeStore.save(position(DecodeCheckpoint(0, 0)).copy(beforeFirstFrame = true)))
                                throw VideoCheckpointWriteException()
                        }
                        decoder.decode(uri, checkpoint) { image, frame ->
                            val time = frame.presentationTimeUs
                            val count = if (processor != null && processor.due(time)) {
                                val bitmap = videoFramePreview(image, current.metadata.rotationDegrees, MODEL_PREVIEW_SIDE)
                                try {
                                    // A pause must never snapshot a half-applied multi-plate frame.
                                    withContext(NonCancellable) {
                                        recognitionRecovery = checkNotNull(plateSession).snapshot(processingOptions)
                                        val crop = image.cropRect
                                        val renderDetail: (() -> Bitmap)? = if (maxOf(crop.width(), crop.height()) > MODEL_PREVIEW_SIDE) {
                                            {
                                                // Decode original YUV into the bounded detail raster, not an upscaled
                                                // 640px preview. The engine requests this at most once per sampled frame.
                                                videoFramePreview(image, current.metadata.rotationDegrees, MAX_EVIDENCE_PREVIEW_SIDE)
                                            }
                                        } else null
                                        val total = processor.process(
                                            bitmap, time, frame.frameIndex,
                                            retryDetailScale = videoRetryDetailScale(crop.width(), crop.height()),
                                            detailEvidence = processingOptions.evidenceResolution == EvidenceResolution.DETAIL,
                                            renderDetail = renderDetail,
                                        )
                                        withContext(Dispatchers.Main.immediate) {
                                            mutableState.value = mutableState.value.copy(checkpoint = frame,
                                                decodedFrames = frame.frameIndex + 1, recognized = total)
                                            // The whole sampled frame is now safe and may be skipped.
                                            recognitionRecovery = null
                                        }
                                        total
                                    }
                                } finally {
                                    bitmap.recycle()
                                }
                            } else null
                            val now = SystemClock.elapsedRealtime()
                            var preview: Bitmap? = null
                            var previewError: String? = null
                            if (previewAvailable && (lastPreviewMs?.let { now - it >= 500 } != false)) {
                                try {
                                    preview = videoFramePreview(image, current.metadata.rotationDegrees)
                                    lastPreviewMs = now
                                } catch (_: IOException) {
                                    previewAvailable = false
                                    previewError = "پیش‌نمایش این ویدئو پشتیبانی نمی‌شود؛ رمزگشایی ادامه دارد."
                                }
                            }
                            withContext(Dispatchers.Main.immediate) {
                                mutableState.value = mutableState.value.copy(
                                    recognized = count ?: mutableState.value.recognized,
                                    decodedFrames = frame.frameIndex + 1,
                                    checkpoint = frame,
                                    preview = if (previewError != null) null else preview ?: mutableState.value.preview,
                                    previewError = previewError ?: mutableState.value.previewError,
                                )
                            }
                            if (durableResume && (lastSaveMs?.let { now - it >= SAVE_INTERVAL_MS } != false)) {
                                val saved = resumeStore.save(position(frame))
                                lastSaveMs = now
                                if (!saved) withContext(Dispatchers.Main.immediate) {
                                    mutableState.value = mutableState.value.copy(
                                        resumeWarning = resumeSaveFailureWarning(),
                                    )
                                }
                            }
                        }
                    }
                }
                // Once the decoder has finished, commit the ledger, clear the resume
                // slot and publish the terminal state as one non-cancellable transition.
                // A late pause/cancel must not recreate a completed checkpoint.
                finalizing = true
                withContext(NonCancellable) {
                    val completed = mutableState.value
                    val completedGroup = plateSession?.groupId?.takeIf {
                        completed.recognitionMode == VideoRecognitionMode.LOCAL_MODEL && completed.recognized > 0
                    }
                    val historySaved = withContext(Dispatchers.IO) {
                        val saved = if (completed.decodedFrames == 0L) true else try {
                            VideoImportLedger(getApplication<Application>()).use {
                                it.record(fingerprint, CompletedVideoImport(
                                    completedGroup,
                                    completed.recognized, completed.decodedFrames))
                            }
                            true
                        } catch (failure: android.database.sqlite.SQLiteException) {
                            // A full ledger is retryable using the final safe frame.
                            // Do not discard the only resume snapshot or its read grant.
                            if (isVideoStorageFull(failure)) throw failure
                            false
                        }
                        resumeStore.clear()
                        saved
                    }
                    releasePersistableReadPermission(selectedUri)
                    selectedUri = null
                    selectedFingerprint = null
                    durableResume = false
                    mutableState.value = if (summary.frameCount == 0L && checkpoint == null) {
                        mutableState.value.copy(decodeStatus = DecodeStatus.ERROR, durableResume = false, error = "هیچ فریمی در ویدئو یافت نشد.")
                    } else {
                        mutableState.value.copy(decodeStatus = DecodeStatus.COMPLETE, durableResume = false, error = null,
                            completedGroupId = completedGroup,
                            resumeWarning = if (historySaved) completed.resumeWarning else "ذخیرهٔ سابقهٔ ویدئو ممکن نشد.")
                    }
                    finalized = true
                    VideoImportOwnership.release(importOwner)
                }
            } catch (error: CancellationException) {
                // Completion already consumed the checkpoint and released the lease.
                if (finalized) throw error
                // Returning from IO to a cancelled context can skip the terminal state update.
                settleInterruptedRun()
                throw error
            } catch (_: SourceChangedException) {
                reportDecodeError("محتوای فایل تغییر کرده است؛ دوباره آن را انتخاب کنید.")
            } catch (_: VideoModelOpenException) {
                if (policy == VideoStartPolicy.RESUME_IN_PROCESS_MODEL) {
                    mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.PAUSED,
                        error = "مدل قبلی در دسترس نیست. پس از نصب همان مدل، دوباره ادامه دهید.")
                } else reportDecodeError("مدل محلی باز نشد یا در دسترس نیست؛ پس از بررسی مدل، برای شروع از ابتدا فایل ویدئو را دوباره انتخاب کنید.")
            } catch (_: VideoRecognitionRecoveryException) {
                settleInterruptedRun("بازیابی وضعیت تشخیص ممکن نشد. فضای دستگاه را بررسی کنید و دوباره ادامه دهید.")
            } catch (_: VideoCheckpointWriteException) {
                settleInterruptedRun("ذخیرهٔ نقطهٔ ادامه ممکن نیست. فضای دستگاه را بررسی کنید و ادامه دهید.")
            } catch (failure: IOException) {
                if (isVideoStorageFull(failure)) settleInterruptedRun(STORAGE_FULL_NOTICE)
                else reportDecodeError("رمزگشایی ممکن نیست؛ فایل یا کدک پشتیبانی نمی‌شود.")
            } catch (_: SecurityException) {
                reportDecodeError("دسترسی به فایل ویدئو از دست رفته است.")
            } catch (_: IllegalArgumentException) {
                reportDecodeError("ساختار یا کدک ویدئو پشتیبانی نمی‌شود.")
            } catch (_: IllegalStateException) {
                reportDecodeError("رمزگشا نتوانست ویدئو را پردازش کند.")
            } catch (failure: RuntimeException) {
                if (isVideoStorageFull(failure)) settleInterruptedRun(STORAGE_FULL_NOTICE)
                else reportDecodeError("رمزگشایی ممکن نیست؛ فایل یا کدک پشتیبانی نمی‌شود.")
            } catch (failure: Exception) {
                if (isVideoStorageFull(failure)) settleInterruptedRun(STORAGE_FULL_NOTICE)
                else reportDecodeError("خطای پردازش مدل یا ذخیره شواهد")
            } finally {
                finalizing = false
            }
        }
    }

    fun pause() {
        if (finalizing) {
            mutableState.value = mutableState.value.copy(error = FINALIZING_NOTICE)
            return
        }
        if (mutableState.value.decodeStatus != DecodeStatus.RUNNING) {
            mutableState.value = mutableState.value.copy(error = "رمزگشایی فعالی برای توقف وجود ندارد.")
            return
        }
        discardOnStop = false
        mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.STOPPING)
        decodeJob?.cancel()
    }

    fun cancel() {
        // Resetting an idle or rejected ViewModel is purely local: never clear
        // a different owner's durable checkpoint or release its URI grant.
        if (!VideoImportOwnership.owns(importOwner)) {
            mutableState.value = VideoImportState()
            return
        }
        if (finalizing) {
            mutableState.value = mutableState.value.copy(error = FINALIZING_NOTICE)
            return
        }
        if (selecting) {
            // Cancel the candidate, not the paused source behind it.
            abandonPendingRead()
            val interrupted = restoring
            if (interrupted != null) restore(interrupted)
            else {
                mutableState.value = mutableState.value.copy(reading = false)
                releaseIdleOwnership()
            }
            return
        }
        if (mutableState.value.decodeStatus == DecodeStatus.RUNNING) {
            discardOnStop = true
            mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.STOPPING)
            decodeJob?.cancel()
        } else if (mutableState.value.decodeStatus == DecodeStatus.STOPPING) {
            discardOnStop = true
        } else {
            abandonPendingRead()
            releasePersistableReadPermission(restoring?.uri)
            restoring = null
            resumeStore.clear()
            releasePersistableReadPermission(selectedUri)
            selectedUri = null
            selectedFingerprint = null
            durableResume = false
            clearInProcessRecognition()
            mutableState.value = VideoImportState()
            VideoImportOwnership.release(importOwner)
        }
    }

    override fun onCleared() {
        // Cancellation may still be saving the last recognition snapshot on IO.
        // Hold ownership until every outstanding job has actually completed.
        val jobs = listOfNotNull(readJob, decodeJob).distinct()
        if (jobs.isEmpty()) {
            VideoImportOwnership.release(importOwner)
        } else {
            val pending = AtomicInteger(jobs.size)
            for (job in jobs) {
                job.invokeOnCompletion {
                    if (pending.decrementAndGet() == 0) VideoImportOwnership.release(importOwner)
                }
                job.cancel()
            }
        }
        super.onCleared()
    }

    private fun resumeSaveFailureWarning(): String {
        val failure = "ذخیرهٔ نقطهٔ ادامه ممکن نیست."
        return if (mutableState.value.resumeWarning.orEmpty().contains(DECODE_ONLY_RESUME_NOTICE))
            "$DECODE_ONLY_RESUME_NOTICE $failure" else failure
    }

    private fun clearInProcessRecognition() {
        plateSession = null
        recognitionRecovery = null
        inProcessMode = VideoRecognitionMode.NOT_STARTED
        inProcessOptions = null
    }

    private fun abandonPendingRead(keepUri: Uri? = null) {
        requestId += 1
        selecting = false
        val abandonedUri = pendingReadUri
        pendingReadUri = null
        readJob?.cancel()
        readJob = null
        if (abandonedUri != keepUri && abandonedUri != selectedUri && abandonedUri != restoring?.uri) {
            releasePersistableReadPermission(abandonedUri)
        }
    }

    private fun reportReadError(id: Long, uri: Uri, message: String) {
        if (id != requestId) return
        selecting = false
        pendingReadUri = null
        if (uri != selectedUri && uri != restoring?.uri) releasePersistableReadPermission(uri)
        val interrupted = restoring
        if (interrupted != null) restore(interrupted, message)
        else {
            mutableState.value = mutableState.value.copy(reading = false, error = message)
            releaseIdleOwnership()
        }
    }

    private fun reportRestoreError(id: Long, uri: Uri, message: String) {
        if (id != requestId) return
        restoring = null
        resumeStore.clear()
        reportReadError(id, uri, message)
    }

    private fun reportDecodeError(message: String) {
        resumeStore.clear()
        releasePersistableReadPermission(selectedUri)
        selectedUri = null
        selectedFingerprint = null
        durableResume = false
        mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.ERROR, durableResume = false, error = message)
        VideoImportOwnership.release(importOwner)
    }

    private suspend fun fingerprint(uri: Uri): String =
        (getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open video")).use { sourceFingerprint(it) }

    private fun displayName(uri: Uri): String? {
        if (uri.scheme != "content") return null
        return try {
            getApplication<Application>().contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null,
            )?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column < 0 || !cursor.moveToFirst()) null
                else cursor.getString(column)?.trim()?.takeIf { name ->
                    name.isNotEmpty() && name.none { it.isISOControl() || it == '/' || it == '\\' }
                }?.let { name -> if (name.length <= 160) name else name.take(159) + "…" }
            }
        } catch (_: RuntimeException) {
            // Some document providers do not supply display metadata.
            null
        }
    }

    private fun persistReadPermission(uri: Uri): Boolean {
        if (uri.scheme != "content") return false
        val resolver = getApplication<Application>().contentResolver
        return try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        } catch (_: SecurityException) {
            false
        }
    }

    private fun releasePersistableReadPermission(uri: Uri?) {
        if (uri?.scheme != "content") return
        val resolver = getApplication<Application>().contentResolver
        try {
            resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // The provider may already have revoked or expired the grant.
        }
    }

    private fun restore(saved: SavedDecode, selectionError: String? = null) {
        restoring = saved
        selecting = false
        val id = ++requestId
        pendingReadUri = saved.uri
        mutableState.value = VideoImportState(reading = true)
        readJob = viewModelScope.launch {
            var validatedSource: Pair<VideoMetadata, String?>? = null
            try {
                val (source, recovered) = withContext(Dispatchers.IO) {
                    val permissions = getApplication<Application>().contentResolver.persistedUriPermissions
                    if (permissions.none { it.uri == saved.uri && it.isReadPermission }) {
                        throw SecurityException("Video permission expired")
                    }
                    requireSameSource(saved.fingerprint, fingerprint(saved.uri))
                    val metadata = reader.read(saved.uri)
                    val source = metadata to displayName(saved.uri)
                    validatedSource = source
                    val recovered = saved.recognition?.let { state ->
                        val database = services.openDatabase(getApplication<Application>())
                        try {
                            PlateSession.restoreVideo(database, saved.uri.toString(), state)
                        } finally {
                            database.close()
                        }
                    }
                    source to recovered
                }
                val (metadata, name) = source
                if (id == requestId) {
                    pendingReadUri = null
                    selecting = false
                    restoring = null
                    selectedUri = saved.uri
                    selectedFingerprint = saved.fingerprint
                    durableResume = true
                    clearInProcessRecognition()
                    plateSession = recovered?.first
                    recovered?.second?.let {
                        mutableOptions.value = it
                        inProcessOptions = it
                    }
                    inProcessMode = if (recovered == null) VideoRecognitionMode.DECODE_ONLY else VideoRecognitionMode.LOCAL_MODEL
                    mutableState.value = VideoImportState(
                        metadata = metadata, displayName = name, decodeStatus = DecodeStatus.PAUSED, error = selectionError,
                        checkpoint = saved.checkpoint.takeUnless { saved.beforeFirstFrame },
                        decodedFrames = if (saved.beforeFirstFrame) 0L else saved.checkpoint.frameIndex + 1,
                        recognized = plateSession?.count ?: 0,
                        durableResume = true,
                        recognitionMode = inProcessMode,
                        resumeWarning = if (recovered == null) DECODE_ONLY_RESUME_NOTICE
                            else "جلسهٔ تشخیص بازیابی شد. ادامه به همان مدل و تنظیمات نیاز دارد.",
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: org.json.JSONException) {
                reportRestoreError(id, saved.uri, "وضعیت ذخیره‌شدهٔ تشخیص معتبر نیست.")
            } catch (failure: IOException) {
                if (!deferFullRestore(id, saved, validatedSource, failure))
                    reportRestoreError(id, saved.uri, "فایل ذخیره‌شده تغییر کرده یا قابل خواندن نیست؛ دوباره انتخاب کنید.")
            } catch (_: SecurityException) {
                reportRestoreError(id, saved.uri, "دسترسی به فایل ذخیره‌شده از دست رفته است؛ دوباره انتخاب کنید.")
            } catch (_: IllegalArgumentException) {
                reportRestoreError(id, saved.uri, "فایل ذخیره‌شده معتبر نیست؛ دوباره انتخاب کنید.")
            } catch (_: IllegalStateException) {
                reportRestoreError(id, saved.uri, "خواندن فایل ذخیره‌شده ممکن نیست؛ دوباره انتخاب کنید.")
            } catch (failure: RuntimeException) {
                if (!deferFullRestore(id, saved, validatedSource, failure))
                    reportRestoreError(id, saved.uri, "خواندن فایل ذخیره‌شده ممکن نیست؛ دوباره انتخاب کنید.")
            }
        }
    }

    private fun deferFullRestore(id: Long, saved: SavedDecode, source: Pair<VideoMetadata, String?>?,
        failure: Throwable): Boolean {
        if (id != requestId || source == null || !isVideoStorageFull(failure)) return false
        pendingReadUri = null
        // Keep restoring, the exclusive lease, saved checkpoint and URI grant.
        // No recognition is claimed until Room successfully restores the session.
        mutableState.value = VideoImportState(
            metadata = source.first, displayName = source.second, decodeStatus = DecodeStatus.PAUSED,
            checkpoint = saved.checkpoint.takeUnless { saved.beforeFirstFrame },
            decodedFrames = if (saved.beforeFirstFrame) 0 else saved.checkpoint.frameIndex + 1,
            durableResume = true, error = STORAGE_FULL_NOTICE,
            resumeWarning = "پس از آزادکردن فضا، برای بازیابی وضعیت ویدئو دکمهٔ ادامه را بزنید.",
        )
        return true
    }

    private companion object {
        const val SAVE_INTERVAL_MS = 2_000L
        const val STORAGE_FULL_NOTICE = "فضای کافی برای ذخیرهٔ تصاویر یا نتایج وجود ندارد. فضای دستگاه را آزاد کنید و ادامه دهید."
        const val ANOTHER_IMPORT_NOTICE = "یک ویدئوی دیگر در حال بررسی یا پردازش است. ابتدا آن را به پایان برسانید یا لغو کنید."
        const val FINALIZING_NOTICE = "رمزگشایی پایان یافته و سابقهٔ ویدئو در حال ذخیره است."
        const val DECODE_ONLY_RESUME_NOTICE =
            "ادامه فقط رمزگشایی فریم‌هاست؛ وضعیت تشخیص قبلی بازیابی نشده است. برای تشخیص از ابتدا فایل را دوباره انتخاب کنید."
    }
}
