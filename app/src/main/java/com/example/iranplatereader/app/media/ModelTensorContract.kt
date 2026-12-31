package com.example.iranplatereader.app.media

/** Static metadata only; independent of ONNX Runtime so tests need no weight file or native session. */
internal data class ModelTensorSpec(val shape: List<Long>, val isFloat32: Boolean)

/** Fail closed against the existing pinned decoder interface, not a generic YOLO model format. */
internal fun validateModelTensorContract(
    inputs: List<ModelTensorSpec?>,
    outputs: List<ModelTensorSpec?>,
) {
    // The pinned decoder expects four box channels and 41 class channels at 8400 anchors.
    val inputShape = listOf(1L, 3L, 640L, 640L)
    val outputShape = listOf(1L, 4L + 41L, 8400L)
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
