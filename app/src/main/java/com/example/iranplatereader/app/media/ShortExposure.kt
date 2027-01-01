package com.example.iranplatereader.app.media

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.Camera
import java.util.concurrent.Executor

/** Leave CameraX auto exposure intact when manual sensor controls are unavailable. */
@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
internal fun shortExposure(camera: Camera, executor: Executor): () -> Unit {
    val noop = {}
    try {
        val info = Camera2CameraInfo.from(camera.cameraInfo)
        val capabilities = info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?: return noop
        if (CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR !in capabilities) return noop
        val times = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            ?: return noop
        val sensitivity = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            ?: return noop
        val exposure = times.clamp(2_000_000L)
        if (exposure !in 1_000_000L..2_000_000L) return noop
        val control = Camera2CameraControl.from(camera.cameraControl)
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposure)
            .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, sensitivity.clamp(400))
            .build()
        var active = true
        val restore: () -> Unit = {
            if (active) {
                active = false
                try { control.clearCaptureRequestOptions() } catch (_: RuntimeException) { /* already unbound */ }
            }
        }
        val request = control.setCaptureRequestOptions(options)
        request.addListener({
            try { request.get() } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                restore()
            } catch (_: Exception) { restore() }
        }, executor)
        return restore
    } catch (_: RuntimeException) { return noop }
}
