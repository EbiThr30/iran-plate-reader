package com.example.iranplatereader.app.media

/** Static metadata only; independent of ONNX Runtime so tests need no weight file or native session. */
internal data class ModelTensorSpec(val shape: List<Long>, val isFloat32: Boolean)

internal const val MODEL_COORDINATE_CHANNELS = 4
internal const val MODEL_CLASS_COUNT = 41
internal const val MODEL_OUTPUT_ROWS = MODEL_COORDINATE_CHANNELS + MODEL_CLASS_COUNT
internal const val MODEL_OUTPUT_ANCHORS = 8400
internal const val MODEL_DETECTION_THRESHOLD = .45f

/** Fail closed against the existing pinned decoder interface, not a generic YOLO model format. */
internal fun validateModelTensorContract(
    inputs: List<ModelTensorSpec?>,
    outputs: List<ModelTensorSpec?>,
) {
    // The pinned decoder expects four box channels and 41 class channels at 8400 anchors.
    val inputShape = listOf(1L, 3L, 640L, 640L)
    val outputShape = listOf(1L, MODEL_OUTPUT_ROWS.toLong(), MODEL_OUTPUT_ANCHORS.toLong())
    require(inputs.size == 1 && outputs.size == 1) {
        "Invalid model input/output count"
    }
    require(inputs.single()?.let { it.isFloat32 && it.shape == inputShape } == true) {
        "Invalid model input tensor metadata"
    }
    require(outputs.single()?.let { it.isFloat32 && it.shape == outputShape } == true) {
        "Invalid model output tensor metadata"
    }
}

/** Validate every returned value before the decoder can discard an anchor.
 * Static session metadata does not guarantee a well-formed runtime tensor.
 * Keep malformed output distinct from a genuinely empty detection frame. */
internal fun validateRawModelOutput(rows: Array<FloatArray>) {
    check(rows.size == MODEL_OUTPUT_ROWS && rows.all { it.size == MODEL_OUTPUT_ANCHORS }) {
        "Invalid runtime model output shape"
    }
    check(rows.all { row -> row.all { it.isFinite() } }) {
        "Non-finite runtime model output"
    }
}

/** Extract the one batch of the returned float32 Java array without trusting an unchecked cast. */
internal fun modelOutputRows(value: Any?): Array<FloatArray> {
    check(value is Array<*> && value.size == 1) { "Invalid runtime model output batch" }
    val rows = value.single()
    check(rows is Array<*> && rows.size == MODEL_OUTPUT_ROWS) { "Invalid runtime model output rows" }
    return Array(MODEL_OUTPUT_ROWS) { index ->
        rows[index] as? FloatArray ?: error("Invalid runtime model output dtype")
    }
}

/** An all-finite tensor on the blank probe must not contain a threshold-level
 * plate or glyph score, even if geometry/NMS/grammar would discard it later. */
internal fun verifyBlankModelOutput(rows: Array<FloatArray>) {
    validateRawModelOutput(rows)
    check((MODEL_COORDINATE_CHANNELS until MODEL_OUTPUT_ROWS).none { row ->
        rows[row].any { it >= MODEL_DETECTION_THRESHOLD }
    }) { "Blank frame produced model detections" }
}
