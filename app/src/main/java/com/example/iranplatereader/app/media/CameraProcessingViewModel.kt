package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import com.example.iranplatereader.core.model.ModelState
import com.example.iranplatereader.core.model.StubModelFactory
import com.example.iranplatereader.core.model.UnavailableDetectorAdapter
import com.example.iranplatereader.core.model.UnavailableRecognizerAdapter
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.DetectorAdapter
import com.example.iranplatereader.core.model.RecognizerAdapter
import com.example.iranplatereader.core.pipeline.ImageData
import com.example.iranplatereader.core.pipeline.InputFrame
import com.example.iranplatereader.core.pipeline.PlateCrop
import com.example.iranplatereader.core.pipeline.RecognitionPipeline
import com.example.iranplatereader.core.pipeline.PipelineLimits
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.MainScope
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Integrates CameraFrameSource with RecognitionPipeline.
 * Provides live camera processing with bounded backpressure.
 */
class CameraProcessingViewModel(
    private val context: Context,
    private val demoFeaturePolicy: DemoFeaturePolicy,
) {
    private val mutableState = MutableStateFlow(CameraProcessingState())
    val state = mutableState.asStateFlow()

    private var pipeline: RecognitionPipeline? = null
    private var evidenceStore: EvidenceStore? = null
    private var detectorAdapter: DetectorAdapter? = null
    private var recognizerAdapter: RecognizerAdapter? = null
    private var currentSourceId: String? = null
    private var frameSource: CameraFrameSource? = null

    data class CameraProcessingState(
        val isProcessing: Boolean = false,
        val framesProcessed: Int = 0,
        val modelState: ModelState = ModelState.Unavailable("No model loaded"),
        val error: String? = null,
        val cameraActive: Boolean = false,
    )

    fun initialize(sourceId: String) {
        currentSourceId = sourceId
        evidenceStore = EvidenceStore(context)

        // Initialize model adapters based on feature policy
        if (demoFeaturePolicy.modelManagerEnabled) {
            detectorAdapter = StubModelFactory.createStubDetector()
            recognizerAdapter = StubModelFactory.createStubRecognizer()
        } else {
            detectorAdapter = UnavailableDetectorAdapter("No detector model available")
            recognizerAdapter = UnavailableRecognizerAdapter("No OCR model available")
        }

        mutableState.value = mutableState.value.copy(
            modelState = detectorAdapter?.modelState ?: ModelState.Unavailable("Unknown"),
        )
    }

    fun startCamera() {
        val state = mutableState.value
        if (state.isProcessing || state.cameraActive) return

        mutableState.value = state.copy(
            isProcessing = true,
            cameraActive = true,
            error = null,
        )

        frameSource = CameraFrameSource(currentSourceId ?: UUID.randomUUID().toString())

        // Start collecting frames
        kotlinx.coroutines.MainScope().launch {
            try {
                frameSource?.collect { packet ->
                    processFrame(packet)
                    mutableState.value = mutableState.value.copy(
                        framesProcessed = mutableState.value.framesProcessed + 1,
                    )
                }
            } catch (e: Exception) {
                mutableState.value = mutableState.value.copy(
                    isProcessing = false,
                    cameraActive = false,
                    error = e.message ?: "Camera processing failed",
                )
            }
        }
    }

    fun stopCamera() {
        frameSource?.close()
        frameSource = null
        mutableState.value = mutableState.value.copy(
            isProcessing = false,
            cameraActive = false,
        )
    }

    private suspend fun processFrame(packet: FramePacket) {
        // Convert bitmap to ImageData
        val imageData = bitmapToImageData(packet.bitmap)

        // Create InputFrame for camera source
        val inputFrame = InputFrame(
            id = UUID.randomUUID(),
            projectId = ProjectId.newId(),
            source = ProjectSource(
                kind = SourceKind.LIVE_CAMERA,
                locator = currentSourceId?.let { "camera://$it" },
                timebase = SourceTimebase(1, 30), // Camera typically 30fps
            ),
            timestamp = SourceTimestamp(
                ticks = packet.index,
                timebase = SourceTimebase(1, 30),
            ),
            image = imageData,
        )

        // Process through pipeline if available
        pipeline?.process(inputFrame)

        // Save evidence if we have detections
        // This is a placeholder - actual implementation would save plate crops
    }

    private fun bitmapToImageData(bitmap: Bitmap): ImageData {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
        val bytes = stream.toByteArray()

        return ImageData(
            bytes = bytes,
            width = bitmap.width,
            height = bitmap.height,
            format = "JPEG",
        )
    }

    fun release() {
        frameSource?.close()
        frameSource = null
        pipeline = null
        evidenceStore = null
        detectorAdapter = null
        recognizerAdapter = null
        currentSourceId = null
    }
}
