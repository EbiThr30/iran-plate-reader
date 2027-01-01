package com.example.iranplatereader.app.media

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.ImageAnalysis

/** Report actual Camera2 metadata. Do not assign requested values when the HAL omits a field. */
internal data class SensorExposure(val nanoseconds: Long?, val iso: Int?, val aeMode: Int?) {
    fun label(): String {
        val duration = nanoseconds?.let { java.lang.String.format(java.util.Locale.ROOT, "%.3f", it / 1e6) }
        return "آخرین گزارش حسگر • ${duration ?: "؟"} میلی‌ثانیه • ISO ${iso ?: "؟"} • AE ${aeMode ?: "؟"}"
    }
}

/** One bounded snapshot per binding, independent of which frames the analyzer admits. */
internal class ExposureReports {
    @Volatile private var last: SensorExposure? = null

    fun latest(): SensorExposure? = last

    @androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
    fun observe(builder: ImageAnalysis.Builder) {
        Camera2Interop.Extender(builder).setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
            override fun onCaptureCompleted(
                session: CameraCaptureSession,
                request: CaptureRequest,
                result: TotalCaptureResult,
            ) {
                last = SensorExposure(
                    result.get(CaptureResult.SENSOR_EXPOSURE_TIME),
                    result.get(CaptureResult.SENSOR_SENSITIVITY),
                    result.get(CaptureResult.CONTROL_AE_MODE),
                )
            }
        })
    }
}
