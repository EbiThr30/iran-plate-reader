package com.example.iranplatereader.app.media

import android.content.Context
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import com.example.iranplatereader.core.model.SourceKind
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext

/**
 * Integrates [CameraFrameSource] with [RecognitionPipeline] via
 * [PipelineFrameProcessor]. Camera frames keep the CAMERA_SENSOR timestamp
 * domain and CameraX KEEP_ONLY_LATEST backpressure is preserved: the analyzer
 * drops frames while the pipeline is busy rather than queueing them.
 *
 * The processor must only be created when the local model is installed; callers
 * check [LocalModel.installed] first.
 */
class CameraProcessingViewModel(
    private val context: Context,
    private val demoFeaturePolicy: DemoFeaturePolicy,
) {
    private val mutableState = MutableStateFlow(CameraProcessingState())
    val state = mutableState.asStateFlow()

    private var processor: PipelineFrameProcessor? = null
    private var session: PlateSession? = null
    private var currentSourceId: String? = null
    private var frameSource: CameraFrameSource? = null
    private val scope = CoroutineScope(SupervisorJob())

    data class CameraProcessingState(
        val isProcessing: Boolean = false,
        val framesProcessed: Long = 0,
        val recognized: Int = 0,
        val error: String? = null,
        val cameraActive: Boolean = false,
        val modelAvailable: Boolean = false,
    )

    fun initialize(sourceId: String) {
        currentSourceId = sourceId
        mutableState.value = mutableState.value.copy(
            modelAvailable = LocalModel.installed(context),
        )
    }

    fun startCamera(sourceId: String? = null) {
        val state = mutableState.value
        if (state.isProcessing || state.cameraActive) return
        val id = sourceId ?: currentSourceId ?: UUID.randomUUID().toString()
        currentSourceId = id
        if (!LocalModel.installed(context)) {
            mutableState.value = state.copy(
                error = "مدل محلی نصب نیست؛ پردازش در دسترس نیست.",
                modelAvailable = false,
            )
            return
        }

        mutableState.value = state.copy(
            isProcessing = true,
            cameraActive = true,
            error = null,
            modelAvailable = true,
        )

        val app = context.applicationContext
        val plateSession = PlateSession(SourceKind.LIVE_CAMERA, "camera://$id")
        val frameProcessor = PipelineFrameProcessor(
            app, SourceKind.LIVE_CAMERA, "camera://$id", plateSession,
        )
        session = plateSession
        processor = frameProcessor

        val source = CameraFrameSource(id)
        frameSource = source

        scope.launch {
            try {
                source.collect { packet ->
                    currentCoroutineContext().ensureActive()
                    frameProcessor.process(packet)
                    mutableState.value = mutableState.value.copy(
                        framesProcessed = mutableState.value.framesProcessed + 1,
                        recognized = session?.count ?: 0,
                    )
                }
            } catch (cancelled: CancellationException) {
                // stopCamera/close cancels collection; state is updated there.
            } catch (error: Exception) {
                mutableState.value = mutableState.value.copy(
                    isProcessing = false,
                    cameraActive = false,
                    error = error.message ?: "Camera processing failed",
                )
            }
        }
    }

    fun stopCamera() {
        frameSource?.close()
        frameSource = null
        processor?.close()
        processor = null
        session = null
        mutableState.value = mutableState.value.copy(
            isProcessing = false,
            cameraActive = false,
        )
    }

    fun release() {
        stopCamera()
        scope.cancel()
        currentSourceId = null
    }
}
