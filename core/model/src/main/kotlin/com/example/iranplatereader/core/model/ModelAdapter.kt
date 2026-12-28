package com.example.iranplatereader.core.model

/**
 * ONNX Runtime adapter layer contracts.
 *
 * Model adapters must:
 * - Validate input/output metadata (dimensions, format, types)
 * - Return UnavailableModel when weights are missing or invalid
 * - Never fabricate predictions in release sessions
 */
sealed class ModelState {
    object Available : ModelState()
    data class Unavailable(val reason: String) : ModelState()
    data class Error(val message: String) : ModelState()
}

interface ModelLoader {
    fun load(modelPath: String): ModelState
    fun unload()
    fun getState(): ModelState
}

data class ModelInputSpec(
    val width: Int,
    val height: Int,
    val format: String, // "RGB", "BGR", "GRAY", etc.
    val dataType: String = "float32", // "float32", "uint8", etc.
)

data class ModelOutputSpec(
    val boxesFormat: String, // "xyxy", "xywh", "cxcywh"
    val numClasses: Int,
    val hasConfidence: Boolean = true,
)

interface DetectorAdapter {
    val modelState: ModelState
    val inputSpec: ModelInputSpec?
    val outputSpec: ModelOutputSpec?

    fun detect(frame: ByteArray): List<Detection>?
}

interface RecognizerAdapter {
    val modelState: ModelState
    val inputSpec: ModelInputSpec?
    val outputSpec: ModelOutputSpec?

    fun recognize(plateCrop: ByteArray): OcrResult?
}

/**
 * Stub adapter for demo/testing only.
 * Must be gated behind DemoFeaturePolicy and never used in release builds.
 */
object StubModelFactory {
    fun createStubDetector(): DetectorAdapter = object : DetectorAdapter {
        override val modelState: ModelState = ModelState.Unavailable("Test stub")
        override val inputSpec: ModelInputSpec = ModelInputSpec(640, 480, "RGB")
        override val outputSpec: ModelOutputSpec = ModelOutputSpec("xyxy", 4)

        override fun detect(frame: ByteArray): List<Detection> {
            // Demo stub: return no detections (pipeline will handle empty results)
            return emptyList()
        }
    }

    fun createStubRecognizer(): RecognizerAdapter = object : RecognizerAdapter {
        override val modelState: ModelState = ModelState.Unavailable("Test stub")
        override val inputSpec: ModelInputSpec = ModelInputSpec(128, 64, "GRAY")
        override val outputSpec: ModelOutputSpec = ModelOutputSpec("text", 1)

        override fun recognize(plateCrop: ByteArray): OcrResult? {
            // Demo stub: return null (no recognition)
            return null
        }
    }
}

/**
 * Unavailable model adapter for when weights are missing or invalid.
 */
class UnavailableDetectorAdapter(
    private val reason: String,
) : DetectorAdapter {
    override val modelState: ModelState = ModelState.Unavailable(reason)
    override val inputSpec: ModelInputSpec? = null
    override val outputSpec: ModelOutputSpec? = null

    override fun detect(frame: ByteArray): List<Detection>? = null
}

class UnavailableRecognizerAdapter(
    private val reason: String,
) : RecognizerAdapter {
    override val modelState: ModelState = ModelState.Unavailable(reason)
    override val inputSpec: ModelInputSpec? = null
    override val outputSpec: ModelOutputSpec? = null

    override fun recognize(plateCrop: ByteArray): OcrResult? = null
}
