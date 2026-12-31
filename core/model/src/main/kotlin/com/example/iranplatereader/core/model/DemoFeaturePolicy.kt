package com.example.iranplatereader.core.model

data class DemoFeaturePolicy(
    val liveCameraEnabled: Boolean = false,
    val modelManagerEnabled: Boolean = false,
    val violationBatchEnabled: Boolean = false,
    val extraZipExportEnabled: Boolean = false,
)
