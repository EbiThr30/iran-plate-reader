package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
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
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Integrates VideoFrameSource with RecognitionPipeline.
 * Supports both stub (demo) and unavailable model states.
 */
class VideoProcessingViewModel(
    private val context: Context,
    private val demoFeaturePolicy: DemoFeaturePolicy,
) {
    private val mutableState = MutableStateFlow(VideoProcessingState())
    val state = mutableState.asStateFlow()

    private var pipeline: RecognitionPipeline? = null
    private var evidenceStore: EvidenceStore? = null
    private var detectorAdapter: DetectorAdapter? = null
    private var recognizerAdapter: RecognizerAdapter? = null
    private var currentSourceId: String? = null

    data class VideoProcessingState(
        val isProcessing: Boolean = false,
        val framesProcessed: Int = 0,
        val modelState: ModelState = ModelState.Unavailable("No model loaded"),
        val error: String? = null,
        val completed: Boolean = false,
    )

    fun initialize(uri: Uri, sourceId: String) {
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

    suspend fun processVideo(uri: Uri) {
        val state = mutableState.value
        if (state.isProcessing) return

        mutableState.value = state.copy(isProcessing = true, error = null)

        try {
            val sourceId = UUID.randomUUID().toString()
            initialize(uri, sourceId)

            val frameSource = VideoFrameSource(context, uri, sourceId)

            frameSource.collect { packet ->
                processFrame(packet)
                mutableState.value = mutableState.value.copy(
                    framesProcessed = mutableState.value.framesProcessed + 1,
                )
            }

            mutableState.value = mutableState.value.copy(
                isProcessing = false,
                completed = true,
            )
        } catch (e: Exception) {
            mutableState.value = mutableState.value.copy(
                isProcessing = false,
                error = e.message ?: "Processing failed",
            )
        }
    }

    private suspend fun processFrame(packet: FramePacket) {
        // Convert bitmap to ImageData
        val imageData = bitmapToImageData(packet.bitmap)

        // Create InputFrame
        val inputFrame = InputFrame(
            id = UUID.randomUUID(),
            projectId = ProjectId.newId(),
            source = ProjectSource(
                kind = SourceKind.VIDEO_FILE,
                locator = currentSourceId?.let { "video://$it" },
                timebase = SourceTimebase(1, 30),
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
        pipeline = null
        evidenceStore = null
        detectorAdapter = null
        recognizerAdapter = null
    }
}
