package com.example.iranplatereader.app.media

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DecodeStatus { IDLE, RUNNING, STOPPING, PAUSED, COMPLETE, ERROR }

data class VideoImportState(
    val metadata: VideoMetadata? = null,
    val reading: Boolean = false,
    val decodeStatus: DecodeStatus = DecodeStatus.IDLE,
    val decodedFrames: Long = 0,
    val checkpoint: DecodeCheckpoint? = null,
    val preview: Bitmap? = null,
    val previewError: String? = null,
    val error: String? = null,
)

class VideoImportViewModel(application: Application) : AndroidViewModel(application) {
    private val reader = VideoMetadataReader(application)
    private val decoder = VideoFrameDecoder(application)
    private val mutableState = MutableStateFlow(VideoImportState())
    val state = mutableState.asStateFlow()
    private var selectedUri: Uri? = null
    private var readJob: Job? = null
    private var decodeJob: Job? = null
    private var requestId = 0L
    private var discardOnStop = false

    fun select(uri: Uri) {
        if (mutableState.value.decodeStatus in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING)) {
            mutableState.value = mutableState.value.copy(error = "ابتدا رمزگشایی جاری را متوقف کنید.")
            return
        }
        requestId += 1
        val currentRequest = requestId
        readJob?.cancel()
        selectedUri = null
        mutableState.value = VideoImportState(reading = true)
        readJob = viewModelScope.launch {
            try {
                val metadata = withContext(Dispatchers.IO) { reader.read(uri) }
                if (currentRequest == requestId) {
                    selectedUri = uri
                    mutableState.value = VideoImportState(metadata = metadata)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                reportReadError(currentRequest, "خواندن ویدئو ممکن نیست؛ فایل دیگری انتخاب کنید.")
            } catch (_: SecurityException) {
                reportReadError(currentRequest, "اجازه دسترسی به ویدئو در دسترس نیست.")
            } catch (_: IllegalArgumentException) {
                reportReadError(currentRequest, "اطلاعات ویدئو معتبر یا پشتیبانی‌شده نیست.")
            } catch (_: IllegalStateException) {
                reportReadError(currentRequest, "خواندن ساختار ویدئو ممکن نیست.")
            }
        }
    }

    fun startOrResume() {
        val current = mutableState.value
        val uri = selectedUri
        if (uri == null || current.metadata == null || current.reading) {
            mutableState.value = current.copy(error = "ابتدا یک فایل ویدئوی معتبر انتخاب کنید.")
            return
        }
        if (current.decodeStatus == DecodeStatus.RUNNING || current.decodeStatus == DecodeStatus.STOPPING) {
            mutableState.value = current.copy(error = "رمزگشایی در حال انجام است.")
            return
        }
        val checkpoint = if (current.decodeStatus == DecodeStatus.PAUSED) current.checkpoint else null
        discardOnStop = false
        mutableState.value = current.copy(
            decodeStatus = DecodeStatus.RUNNING,
            decodedFrames = if (checkpoint == null) 0 else current.decodedFrames,
            checkpoint = checkpoint,
            preview = if (checkpoint == null) null else current.preview,
            previewError = null,
            error = null,
        )
        decodeJob = viewModelScope.launch {
            try {
                var lastPreviewMs: Long? = null
                var previewAvailable = true
                val summary = withContext(Dispatchers.IO) {
                    decoder.decode(uri, checkpoint) { image, frame ->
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
                                decodedFrames = frame.frameIndex + 1,
                                checkpoint = frame,
                                preview = preview ?: mutableState.value.preview,
                                previewError = previewError ?: mutableState.value.previewError,
                            )
                        }
                    }
                }
                mutableState.value = if (summary.frameCount == 0L && checkpoint == null) {
                    mutableState.value.copy(decodeStatus = DecodeStatus.ERROR, error = "هیچ فریمی در ویدئو یافت نشد.")
                } else {
                    mutableState.value.copy(decodeStatus = DecodeStatus.COMPLETE)
                }
            } catch (error: CancellationException) {
                mutableState.value = if (discardOnStop) {
                    mutableState.value.copy(
                        decodeStatus = DecodeStatus.IDLE, decodedFrames = 0, checkpoint = null,
                        preview = null, previewError = null,
                    )
                } else {
                    mutableState.value.copy(decodeStatus = DecodeStatus.PAUSED)
                }
                throw error
            } catch (_: IOException) {
                reportDecodeError("رمزگشایی ممکن نیست؛ فایل یا کدک پشتیبانی نمی‌شود.")
            } catch (_: SecurityException) {
                reportDecodeError("دسترسی به فایل ویدئو از دست رفته است.")
            } catch (_: IllegalArgumentException) {
                reportDecodeError("ساختار یا کدک ویدئو پشتیبانی نمی‌شود.")
            } catch (_: IllegalStateException) {
                reportDecodeError("رمزگشا نتوانست ویدئو را پردازش کند.")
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
        } else if (mutableState.value.decodeStatus != DecodeStatus.STOPPING) {
            mutableState.value = mutableState.value.copy(
                decodeStatus = DecodeStatus.IDLE, decodedFrames = 0, checkpoint = null, error = null,
                preview = null, previewError = null,
            )
        }
    }

    private fun reportReadError(id: Long, message: String) {
        if (id == requestId) mutableState.value = VideoImportState(error = message)
    }

    private fun reportDecodeError(message: String) {
        mutableState.value = mutableState.value.copy(decodeStatus = DecodeStatus.ERROR, error = message)
    }
}
