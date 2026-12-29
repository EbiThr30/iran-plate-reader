package com.example.iranplatereader.app.media

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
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

data class VideoImportState(
    val metadata: VideoMetadata? = null,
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
)

class VideoImportViewModel(application: Application) : AndroidViewModel(application) {
    private val reader = VideoMetadataReader(application)
    private var plateSession: PlateSession? = null
    private val decoder = VideoFrameDecoder(application)
    private val resumeStore = DecodeResumeStore(application)
    private val mutableState = MutableStateFlow(VideoImportState())
    val state = mutableState.asStateFlow()
    private val mutableOptions = MutableStateFlow(VideoProcessingOptions())
    internal val options = mutableOptions.asStateFlow()

    internal fun setProcessingOptions(options: VideoProcessingOptions) {
        if (videoOptionsEditable(mutableState.value)) mutableOptions.value = options
    }
    private var selectedUri: Uri? = null
    private var selectedFingerprint: String? = null
    private var durableResume = false
    private var readJob: Job? = null
    private var decodeJob: Job? = null
    private var requestId = 0L
    @Volatile private var discardOnStop = false

    init {
        val saved = resumeStore.load()
        if (saved != null) restore(saved)
    }

    fun select(uri: Uri) {
        if (mutableState.value.decodeStatus in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING)) {
            mutableState.value = mutableState.value.copy(error = "ابتدا رمزگشایی جاری را متوقف کنید.")
            return
        }
        val previousUri = selectedUri
        requestId += 1
        val currentRequest = requestId
        readJob?.cancel()
        if (previousUri != null && previousUri != uri) releasePersistableReadPermission(previousUri)
        selectedUri = null
        selectedFingerprint = null
        durableResume = false
        resumeStore.clear()
        mutableState.value = VideoImportState(reading = true)
        val persisted = persistReadPermission(uri)
        readJob = viewModelScope.launch {
            try {
                val (metadata, fingerprint) = withContext(Dispatchers.IO) {
                    reader.read(uri) to fingerprint(uri)
                }
                if (currentRequest == requestId) {
                    selectedUri = uri
                    selectedFingerprint = fingerprint
                    durableResume = persisted
                    mutableState.value = VideoImportState(metadata = metadata, durableResume = persisted)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                releasePersistableReadPermission(uri)
                reportReadError(currentRequest, "خواندن ویدئو ممکن نیست؛ فایل دیگری انتخاب کنید.")
            } catch (_: SecurityException) {
                releasePersistableReadPermission(uri)
                reportReadError(currentRequest, "اجازه دسترسی به ویدئو در دسترس نیست.")
            } catch (_: IllegalArgumentException) {
                releasePersistableReadPermission(uri)
                reportReadError(currentRequest, "اطلاعات ویدئو معتبر یا پشتیبانی‌شده نیست.")
            } catch (_: IllegalStateException) {
                releasePersistableReadPermission(uri)
                reportReadError(currentRequest, "خواندن ساختار ویدئو ممکن نیست.")
            } catch (_: RuntimeException) {
                releasePersistableReadPermission(uri)
                reportReadError(currentRequest, "خواندن ویدئو ممکن نیست؛ فایل دیگری انتخاب کنید.")
            }
        }
    }

    fun startOrResume() {
        val current = mutableState.value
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
        val processingOptions = mutableOptions.value
        val checkpoint = if (current.decodeStatus == DecodeStatus.PAUSED) current.checkpoint else null
        discardOnStop = false
        if (checkpoint == null || plateSession == null) {
            plateSession = PlateSession(com.example.iranplatereader.core.model.SourceKind.VIDEO_FILE, uri.toString())
        }
        mutableState.value = current.copy(
            recognized = plateSession?.count ?: 0,
            decodeStatus = DecodeStatus.RUNNING,
            recognitionMode = VideoRecognitionMode.NOT_STARTED,
            decodedFrames = if (checkpoint == null) 0 else current.decodedFrames,
            checkpoint = checkpoint,
            preview = if (checkpoint == null) null else current.preview,
            previewError = null,
            error = null,
        )
        decodeJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                var lastPreviewMs: Long? = null
                var lastSaveMs: Long? = null
                var previewAvailable = true
                val summary = withContext(Dispatchers.IO) {
                    requireSameSource(fingerprint, fingerprint(uri))
                    val app = getApplication<Application>()
                    val processor = try {
                        if (LocalModel.installed(app)) PlateProcessor(app, checkNotNull(plateSession), processingOptions.sampling.intervalUs) else null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        throw VideoModelOpenException(failure)
                    }
                    processor.use {
                        withContext(Dispatchers.Main.immediate) {
                            mutableState.value = mutableState.value.copy(
                                recognitionMode = if (processor == null) VideoRecognitionMode.DECODE_ONLY
                                    else VideoRecognitionMode.LOCAL_MODEL,
                            )
                        }
                        decoder.decode(uri, checkpoint) { image, frame ->
                            val time = frame.presentationTimeUs
                            val count = if (processor != null && processor.due(time)) {
                                val bitmap = videoFramePreview(image, current.metadata.rotationDegrees, 640)
                                try {
                                    processor.process(bitmap, time) {
                                        if (processingOptions.evidenceResolution.maxSide == 640) bitmap
                                        else videoFramePreview(image, current.metadata.rotationDegrees, processingOptions.evidenceResolution.maxSide)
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
                                    preview = preview ?: mutableState.value.preview,
                                    previewError = previewError ?: mutableState.value.previewError,
                                )
                            }
                            if (durableResume && (lastSaveMs?.let { now - it >= SAVE_INTERVAL_MS } != false)) {
                                val saved = resumeStore.save(SavedDecode(uri, fingerprint, frame))
                                lastSaveMs = now
                                if (!saved) withContext(Dispatchers.Main.immediate) {
                                    mutableState.value = mutableState.value.copy(
                                        resumeWarning = "ذخیرهٔ نقطهٔ ادامه ممکن نیست.",
                                    )
                                }
                            }
                        }
                    }
                }
                withContext(Dispatchers.IO) { resumeStore.clear() }
                releasePersistableReadPermission(selectedUri)
                selectedUri = null
                selectedFingerprint = null
                durableResume = false
                mutableState.value = if (summary.frameCount == 0L && checkpoint == null) {
                    mutableState.value.copy(decodeStatus = DecodeStatus.ERROR, error = "هیچ فریمی در ویدئو یافت نشد.")
                } else {
                    mutableState.value.copy(decodeStatus = DecodeStatus.COMPLETE)
                }
            } catch (error: CancellationException) {
                // Returning from IO to a cancelled context can skip the terminal state update.
                withContext(NonCancellable) {
                    val saveSucceeded = withContext(Dispatchers.IO) {
                        val last = mutableState.value.checkpoint
                        if (discardOnStop) resumeStore.clear()
                        else if (durableResume && last != null) resumeStore.save(SavedDecode(uri, fingerprint, last))
                        else true
                    }
                    if (discardOnStop) {
                        withContext(Dispatchers.IO) { resumeStore.clear() }
                        releasePersistableReadPermission(selectedUri)
                        selectedUri = null
                        selectedFingerprint = null
                        durableResume = false
                    }
                    mutableState.value = if (discardOnStop) {
                        plateSession = null
                        VideoImportState()
                    } else {
                        mutableState.value.copy(
                            decodeStatus = DecodeStatus.PAUSED,
                            resumeWarning = if (saveSucceeded) mutableState.value.resumeWarning
                                else "ذخیرهٔ نقطهٔ ادامه ممکن نیست.",
                        )
                    }
                }
                throw error
            } catch (_: SourceChangedException) {
                reportDecodeError("محتوای فایل تغییر کرده است؛ دوباره آن را انتخاب کنید.")
            } catch (_: VideoModelOpenException) {
                reportDecodeError("مدل محلی باز نشد؛ فایل مدل تأییدشده را دوباره انتخاب کنید.")
            } catch (_: IOException) {
                reportDecodeError("رمزگشایی ممکن نیست؛ فایل یا کدک پشتیبانی نمی‌شود.")
            } catch (_: SecurityException) {
                reportDecodeError("دسترسی به فایل ویدئو از دست رفته است.")
            } catch (_: IllegalArgumentException) {
                reportDecodeError("ساختار یا کدک ویدئو پشتیبانی نمی‌شود.")
            } catch (_: IllegalStateException) {
                reportDecodeError("رمزگشا نتوانست ویدئو را پردازش کند.")
            } catch (_: RuntimeException) {
                reportDecodeError("رمزگشایی ممکن نیست؛ فایل یا کدک پشتیبانی نمی‌شود.")
            } catch (_: Exception) {
                reportDecodeError("خطای پردازش مدل یا ذخیره شواهد")
            }
        }
    }

    fun pause() {
        if (mutableState.value.decodeStatus != DecodeStatus.RUNNING) {
            mutableState.value = mutableState.value.copy(error = "رمزگشایی فعالی برای توقف وجود ندارد.")
            return
        }
        discardOnStop = false
        mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.STOPPING)
        decodeJob?.cancel()
    }

    fun cancel() {
        if (mutableState.value.decodeStatus == DecodeStatus.RUNNING) {
            discardOnStop = true
            mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.STOPPING)
            decodeJob?.cancel()
        } else if (mutableState.value.decodeStatus == DecodeStatus.STOPPING) {
            discardOnStop = true
        } else {
            resumeStore.clear()
            releasePersistableReadPermission(selectedUri)
            selectedUri = null
            selectedFingerprint = null
            durableResume = false
            plateSession = null
            mutableState.value = VideoImportState()
        }
    }

    private fun reportReadError(id: Long, message: String) {
        if (id == requestId) mutableState.value = VideoImportState(error = message)
    }

    private fun reportDecodeError(message: String) {
        resumeStore.clear()
        releasePersistableReadPermission(selectedUri)
        selectedUri = null
        selectedFingerprint = null
        durableResume = false
        mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.ERROR, error = message)
    }

    private suspend fun fingerprint(uri: Uri): String =
        (getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open video")).use { sourceFingerprint(it) }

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

    private fun restore(saved: SavedDecode) {
        val id = ++requestId
        mutableState.value = VideoImportState(reading = true)
        readJob = viewModelScope.launch {
            try {
                val metadata = withContext(Dispatchers.IO) {
                    val permissions = getApplication<Application>().contentResolver.persistedUriPermissions
                    if (permissions.none { it.uri == saved.uri && it.isReadPermission }) {
                        throw SecurityException("Video permission expired")
                    }
                    requireSameSource(saved.fingerprint, fingerprint(saved.uri))
                    reader.read(saved.uri)
                }
                if (id == requestId) {
                    selectedUri = saved.uri
                    selectedFingerprint = saved.fingerprint
                    durableResume = true
                    mutableState.value = VideoImportState(
                        metadata = metadata, decodeStatus = DecodeStatus.PAUSED,
                        checkpoint = saved.checkpoint, decodedFrames = saved.checkpoint.frameIndex + 1,
                        durableResume = true,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                if (id == requestId) {
                    resumeStore.clear()
                    reportReadError(id, "فایل ذخیره‌شده تغییر کرده یا قابل خواندن نیست؛ دوباره انتخاب کنید.")
                }
            } catch (_: SecurityException) {
                if (id == requestId) {
                    resumeStore.clear()
                    reportReadError(id, "دسترسی به فایل ذخیره‌شده از دست رفته است؛ دوباره انتخاب کنید.")
                }
            } catch (_: IllegalArgumentException) {
                if (id == requestId) {
                    resumeStore.clear()
                    reportReadError(id, "فایل ذخیره‌شده معتبر نیست؛ دوباره انتخاب کنید.")
                }
            } catch (_: IllegalStateException) {
                if (id == requestId) {
                    resumeStore.clear()
                    reportReadError(id, "خواندن فایل ذخیره‌شده ممکن نیست؛ دوباره انتخاب کنید.")
                }
            } catch (_: RuntimeException) {
                if (id == requestId) {
                    resumeStore.clear()
                    reportReadError(id, "خواندن فایل ذخیره‌شده ممکن نیست؛ دوباره انتخاب کنید.")
                }
            }
        }
    }

    private companion object {
        const val SAVE_INTERVAL_MS = 2_000L
    }
}
