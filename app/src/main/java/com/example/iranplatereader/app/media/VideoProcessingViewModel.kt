package com.example.iranplatereader.app.media

import android.content.Context
import android.net.Uri
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import com.example.iranplatereader.core.model.SourceKind
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext

/**
 * Integrates [VideoFrameSource] with [RecognitionPipeline] via
 * [PipelineFrameProcessor]. One processor per source; the pipeline session is
 * serial and bounded by [com.example.iranplatereader.core.pipeline.PipelineLimits].
 *
 * The processor must only be created when the local model is installed; callers
 * check [LocalModel.installed] first. Video timestamps stay in the
 * VIDEO_PRESENTATION domain end to end.
 */
class VideoProcessingViewModel(
    private val context: Context,
    private val demoFeaturePolicy: DemoFeaturePolicy,
) {
    private val mutableState = MutableStateFlow(VideoProcessingState())
    val state = mutableState.asStateFlow()

    private var processor: PipelineFrameProcessor? = null
    private var session: PlateSession? = null
    private var currentSourceId: String? = null

    data class VideoProcessingState(
        val isProcessing: Boolean = false,
        val framesProcessed: Long = 0,
        val recognized: Int = 0,
        val error: String? = null,
        val completed: Boolean = false,
        val modelAvailable: Boolean = false,
    )

    /**
     * Process [uri] through the staged pipeline. The opaque [sourceId] must be
     * supplied by the caller and must never be reused for a different source.
     */
    suspend fun processVideo(uri: Uri, sourceId: String) {
        val state = mutableState.value
        if (state.isProcessing) return
        if (!LocalModel.installed(context)) {
            mutableState.value = state.copy(
                error = "مدل محلی نصب نیست؛ پردازش در دسترس نیست.",
                modelAvailable = false,
            )
            return
        }

        mutableState.value = state.copy(
            isProcessing = true,
            error = null,
            completed = false,
            modelAvailable = true,
        )

        val app = context.applicationContext
        val plateSession = PlateSession(SourceKind.VIDEO_FILE, uri.toString())
        val frameProcessor = PipelineFrameProcessor(
            app, SourceKind.VIDEO_FILE,
            uri.toString(), plateSession,
        )
        session = plateSession
        processor = frameProcessor
        currentSourceId = sourceId

        try {
            val frameSource = VideoFrameSource(app, uri, sourceId)
            frameSource.use { source ->
                source.collect { packet ->
                    currentCoroutineContext().ensureActive()
                    frameProcessor.process(packet)
                    mutableState.value = mutableState.value.copy(
                        framesProcessed = mutableState.value.framesProcessed + 1,
                        recognized = session?.count ?: 0,
                    )
                }
            }
            mutableState.value = mutableState.value.copy(
                isProcessing = false,
                completed = true,
            )
        } catch (cancelled: CancellationException) {
            mutableState.value = mutableState.value.copy(isProcessing = false)
            throw cancelled
        } catch (error: Exception) {
            mutableState.value = mutableState.value.copy(
                isProcessing = false,
                error = error.message ?: "Processing failed",
            )
        } finally {
            frameProcessor.close()
            processor = null
        }
    }

    fun release() {
        processor = null
        session = null
        currentSourceId = null
    }
}
