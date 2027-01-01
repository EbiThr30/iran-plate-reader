package com.example.iranplatereader.app.media

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun LiveCameraPreview() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var session by remember { mutableStateOf(CameraPreviewStatus()) }
    var requestShort by rememberSaveable { mutableStateOf(true) }
    var samplingName by rememberSaveable { mutableStateOf(CameraSamplingRate.ECONOMY.name) }
    val sampling = CameraSamplingRate.entries.firstOrNull { it.name == samplingName } ?: CameraSamplingRate.ECONOMY
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    var permissionError by remember { mutableStateOf<String?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var zoomState by remember { mutableStateOf<ZoomState?>(null) }
    var requestedZoom by remember { mutableStateOf(1f) }
    var zoomError by remember { mutableStateOf<String?>(null) }
    var zoomRequestId by remember { mutableStateOf(0L) }
    fun resetZoom() {
        camera = null
        zoomState = null
        requestedZoom = 1f
        zoomError = null
        zoomRequestId++
    }
    fun stopPreview() {
        session = session.stop()
        resetZoom()
    }
    fun startPreview() {
        resetZoom()
        // Candidate presence is not proof of model validity. A successful
        // processor result is needed before showing a recognition count.
        session = session.start(LocalModel.installed(context))
    }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        permissionError = if (granted) null else "اجازهٔ دوربین داده نشد؛ در صورت نیاز آن را در تنظیمات برنامه فعال کنید."
        if (granted && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            startPreview()
        } else stopPreview()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (permissionGranted) permissionError = null
                else if (session.active) stopPreview()
            } else if (event == Lifecycle.Event.ON_STOP && session.active) {
                // A backgrounded preview never silently resumes an old session.
                stopPreview()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Text("دوربین موبایل — بدون مدل معتبر فقط پیش‌نمایش ممکن است؛ تشخیص و ثبت پلاک انجام نمی‌شود.")
    Text("با خروج از این صفحه دوربین متوقف می‌شود. زمان فریم، ساعت واقعی نیست.")
    Text("حداکثر نمونه‌های تشخیص دوربین در ثانیه (مستقل از ویدئو)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        CameraSamplingRate.entries.forEach { rate ->
            OutlinedButton(
                onClick = { samplingName = rate.name },
                enabled = !session.active,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics {
                        selected = sampling == rate
                        contentDescription = "حداکثر ${rate.label} نمونهٔ تشخیص در ثانیه"
                    }.testTag("camera_sampling_${rate.name}"),
            ) { Text(if (sampling == rate) "✓ ${rate.label}" else rate.label) }
        }
    }
    Text(if (session.active) "برای تغییر نرخ، ابتدا دوربین را متوقف کنید."
        else "نرخ واقعی به توان دستگاه و زمان پردازش بستگی دارد؛ این اعداد فقط سقف‌اند.")
    if (!session.active) {
        OutlinedButton(
            onClick = { requestShort = !requestShort },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics { selected = requestShort }.testTag("camera_short_exposure"),
        ) {
            Text(if (requestShort) "با مدل: درخواست نوردهی کوتاه (در صورت پشتیبانی)" else "با مدل: نوردهی خودکار")
        }
        Button(onClick = {
            permissionError = null
            permissionGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (permissionGranted) {
                startPreview()
            } else {
                permissionRequested = true
                try {
                    requestPermission.launch(Manifest.permission.CAMERA)
                } catch (_: RuntimeException) {
                    permissionError = "درخواست اجازهٔ دوربین ممکن نشد؛ دوباره تلاش کنید یا تنظیمات برنامه را باز کنید."
                }
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("camera_start")) {
            Text("شروع دوربین موبایل")
        }
        if (permissionRequested && !permissionGranted) {
            Text("برای پیش‌نمایش، اجازهٔ دوربین لازم است.")
            OutlinedButton(
                onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)))
                    } catch (_: RuntimeException) {
                        permissionError = "باز کردن تنظیمات برنامه ممکن نشد."
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("camera_permission_settings"),
            ) { Text("تنظیمات اجازهٔ دوربین") }
        }
    } else {
        val generation = session.generation
        var sensor by remember(generation) { mutableStateOf<SensorExposure?>(null) }
        OutlinedButton(
            onClick = { stopPreview() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("camera_stop"),
        ) { Text("توقف دوربین") }
        CameraRecognitionSummary(session.recognition, session.records)
        Text(sensor?.label() ?: "گزارش نوردهی حسگر در دسترس نیست.",
            modifier = Modifier.testTag("camera_sensor_report"))
        session.processingMetrics?.let { metrics ->
            Text("زمان پردازش آخرین فریم (تبدیل تصویر، مدل و ذخیره‌سازی): ${metrics.lastProcessingNs / 1_000_000} میلی‌ثانیه",
                modifier = Modifier.testTag("camera_processing_time"))
            metrics.samplesPerSecond?.let { measured ->
                val rateText = String.format(LocalLocale.current.platformLocale, "%.1f", measured)
                Text("نرخ نمونه‌های پردازش‌شده: $rateText در ثانیه (نه نرخ تصویر دوربین)",
                    modifier = Modifier.testTag("camera_measured_rate"))
            }
        }
        val view = remember(context) { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
        AndroidView(factory = { view }, modifier = Modifier.fillMaxWidth().height(240.dp))
        CameraBinding(
            view = view,
            sessionGeneration = generation,
            sampling = sampling,
            requestShort = requestShort,
            attemptModel = session.recognition != CameraRecognitionStatus.PREVIEW_ONLY,
            onSample = { update ->
                if (session.accepts(generation)) sensor = update.exposure
                val framed = session.frame(generation, update.timestampNs)
                session = update.count?.let { framed.processed(generation, it, update.metrics) } ?: framed
            },
            onCameraError = { session = session.camera(generation, it) },
            onRecognitionError = { session = session.recognitionFailed(generation, it) },
            onCamera = {
                if (session.accepts(generation)) {
                    if (it == null) resetZoom() else camera = it
                }
            },
            onZoom = { state ->
                if (session.accepts(generation)) {
                    zoomState = state
                    if (state != null) requestedZoom = state.zoomRatio
                }
            },
        )
        val currentZoom = zoomState
        val currentCamera = camera
        if (currentZoom != null && currentCamera != null) {
            Text("بزرگ‌نمایی: ${"%.1f".format(currentZoom.zoomRatio)}×")
            if (currentZoom.maxZoomRatio > currentZoom.minZoomRatio) {
                Slider(
                    value = requestedZoom.coerceIn(currentZoom.minZoomRatio, currentZoom.maxZoomRatio),
                    onValueChange = { requestedZoom = it },
                    onValueChangeFinished = {
                        zoomError = null
                        val requestId = ++zoomRequestId
                        val future = currentCamera.cameraControl.setZoomRatio(
                            requestedZoom.coerceIn(currentZoom.minZoomRatio, currentZoom.maxZoomRatio),
                        )
                        future.addListener({
                            try {
                                future.get()
                            } catch (_: ExecutionException) {
                                if (camera === currentCamera && requestId == zoomRequestId) {
                                    zoomError = "تغییر بزرگ‌نمایی دوربین ممکن نیست."
                                    requestedZoom = zoomState?.zoomRatio ?: currentZoom.zoomRatio
                                }
                            } catch (_: CancellationException) {
                                if (camera === currentCamera && requestId == zoomRequestId) {
                                    zoomError = "تغییر بزرگ‌نمایی دوربین لغو شد."
                                    requestedZoom = zoomState?.zoomRatio ?: currentZoom.zoomRatio
                                }
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                                if (camera === currentCamera && requestId == zoomRequestId) {
                                    zoomError = "تغییر بزرگ‌نمایی دوربین قطع شد."
                                    requestedZoom = zoomState?.zoomRatio ?: currentZoom.zoomRatio
                                }
                            }
                        }, ContextCompat.getMainExecutor(context))
                    },
                    valueRange = currentZoom.minZoomRatio..currentZoom.maxZoomRatio,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "بزرگ‌نمایی دوربین" }
                        .testTag("camera_zoom"),
                )
            }
            Text("انتخاب لنز تله به پشتیبانی دستگاه بستگی دارد.")
        }
        zoomError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        session.timestampNs?.let { Text("زمان فریم دوربین: مهر زمانی داخلی، نه ساعت واقعی.") }
    }
    permissionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    session.cameraError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    session.recognitionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

/** Recognition text is a stable, polite live region for state transitions only.
 * Counts and per-frame cadence are not live regions: screen readers must not
 * announce every captured or processed frame. Keep the existing visual layout. */
@Composable
internal fun CameraRecognitionSummary(recognition: CameraRecognitionStatus, records: Int?) {
    if (recognition == CameraRecognitionStatus.IDLE) return
    CameraRecognitionStatusText(recognition)
    // A real zero is meaningful only after an actual processor result.
    records?.let {
        Text("موارد ثبت‌شده برای بازبینی در این نوبت: $it",
            modifier = Modifier.testTag("camera_review_count"))
    }
}

@Composable
private fun CameraRecognitionStatusText(recognition: CameraRecognitionStatus) {
    // This subcomposition depends only on the enum, not the current frame,
    // metrics, timestamp or recognition count.
    val text = when (recognition) {
        CameraRecognitionStatus.PREVIEW_ONLY -> "مدل محلی در دسترس نیست؛ فقط پیش‌نمایش، بدون تشخیص یا ثبت پلاک."
        CameraRecognitionStatus.CHECKING_MODEL -> "در انتظار بررسی مدل و دریافت فریم؛ تشخیص هنوز تأیید نشده است."
        CameraRecognitionStatus.PROCESSING -> "پردازش مدل محلی؛ موارد ثبت‌شده نیازمند بازبینی هستند."
        CameraRecognitionStatus.FAILED -> "تشخیص متوقف است؛ برای تلاش دوباره دوربین را متوقف و از نو شروع کنید."
        CameraRecognitionStatus.IDLE -> return
    }
    Text(text, modifier = Modifier.testTag("camera_recognition_status")
        .semantics { liveRegion = LiveRegionMode.Polite })
}

private data class CameraSampleUpdate(
    val timestampNs: Long,
    val count: Int? = null,
    val metrics: CameraProcessingMetrics? = null,
    val exposure: SensorExposure? = null,
)

@Composable
private fun CameraBinding(
    view: PreviewView,
    sessionGeneration: Long,
    sampling: CameraSamplingRate,
    requestShort: Boolean,
    attemptModel: Boolean,
    onSample: (CameraSampleUpdate) -> Unit,
    onCameraError: (String?) -> Unit,
    onRecognitionError: (String) -> Unit,
    onCamera: (Camera?) -> Unit,
    onZoom: (ZoomState?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(view, lifecycleOwner, sessionGeneration) {
        val disposed = AtomicBoolean(false)
        val executor = Executors.newSingleThreadExecutor()
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider(view.surfaceProvider) }
        val sensorReports = ExposureReports()
        val analysisBuilder = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        sensorReports.observe(analysisBuilder)
        val analysis = analysisBuilder.build()
        fun updateRotation() {
            val rotation = view.display?.rotation ?: Surface.ROTATION_0
            preview.targetRotation = rotation
            analysis.targetRotation = rotation
        }
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (view.display?.displayId == displayId) updateRotation()
            }
        }
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = updateRotation()
            override fun onViewDetachedFromWindow(view: View) = Unit
        }
        view.addOnAttachStateChangeListener(attachListener)
        updateRotation()
        displayManager.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        // A preview-only session does not increase background analysis callbacks.
        val gate = CameraSamplingGate(if (attemptModel) sampling else CameraSamplingRate.ECONOMY)
        val meter = CameraProcessingMeter()
        val latestUpdate = LatestCameraUpdate<CameraSampleUpdate>(
            post = { action -> mainExecutor.execute { action() } },
            consume = { if (!disposed.get()) onSample(it) },
        )
        var processor: PlateProcessor? = null
        var attempted = false
        var lastSuccessfulSample: CameraSampleUpdate? = null
        analysis.setAnalyzer(executor) { frame ->
            try {
                val now = SystemClock.elapsedRealtimeNanos()
                val timestamp = frame.imageInfo.timestamp
                if (!disposed.get() && gate.tryStart(now, timestamp)) {
                    try {
                        if (!attempted) {
                            attempted = true
                            if (attemptModel && LocalModel.installed(context)) processor = PlateProcessor(context,
                                PlateSession(com.example.iranplatereader.core.model.SourceKind.LIVE_CAMERA),
                                sampleIntervalUs = sampling.intervalNs / 1000)
                            else if (attemptModel) {
                                mainExecutor.execute {
                                    if (!disposed.get()) onRecognitionError("مدل محلی دیگر در دسترس نیست.")
                                }
                            }
                        }
                        // If the user stopped while the model was opening, don't start new analysis.
                        if (disposed.get()) return@setAnalyzer
                        val pipeline = processor
                        val update = if (pipeline != null) {
                            val started = SystemClock.elapsedRealtimeNanos()
                            val count = withCameraBitmap(
                                original = frame.toBitmap(),
                                orient = { bitmap ->
                                    val rotation = frame.imageInfo.rotationDegrees
                                    if (rotation == 0) bitmap else android.graphics.Bitmap.createBitmap(
                                        bitmap, 0, 0, bitmap.width, bitmap.height,
                                        android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
                                },
                                recycle = { it.recycle() },
                            ) { oriented ->
                                if (disposed.get()) return@setAnalyzer
                                kotlinx.coroutines.runBlocking { pipeline.process(oriented, timestamp / 1000) }
                            }
                            CameraSampleUpdate(timestamp, count, meter.completed(now, started, SystemClock.elapsedRealtimeNanos()))
                                .also { lastSuccessfulSample = it }
                        } else lastSuccessfulSample?.copy(timestampNs = timestamp) ?: CameraSampleUpdate(timestamp)
                        latestUpdate.submit(update.copy(exposure = sensorReports.latest()))
                    } finally { gate.finish() }
                }
            } catch (_: Exception) {
                runCatching { processor?.close() }
                processor = null
                mainExecutor.execute {
                    if (!disposed.get()) {
                        if (attemptModel) onRecognitionError("خطای تشخیص؛ مدل و فضای ذخیره‌سازی را بررسی کنید.")
                        else onCameraError("خطای پیش‌نمایش دوربین؛ دوربین را متوقف و دوباره شروع کنید.")
                    }
                }
            } finally {
                frame.close()
            }
        }
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var camera: Camera? = null
        var restoreExposure: () -> Unit = {}
        val cameraObserver = Observer<CameraState> { state ->
            if (!disposed.get()) {
                if (state.error != null) {
                    onCameraError("خطای دوربین؛ دسترسی و وضعیت دستگاه را بررسی کنید.")
                } else if (state.type == CameraState.Type.OPEN) {
                    onCameraError(null)
                }
            }
        }
        val zoomObserver = Observer<ZoomState> { state ->
            if (!disposed.get()) onZoom(state)
        }
        future.addListener({
            if (!disposed.get()) {
                try {
                    provider = future.get()
                    camera = provider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    if (attemptModel && requestShort) camera?.let { restoreExposure = shortExposure(it, mainExecutor) }
                    camera?.cameraInfo?.cameraState?.observe(lifecycleOwner, cameraObserver)
                    camera?.cameraInfo?.zoomState?.observe(lifecycleOwner, zoomObserver)
                    onCamera(camera)
                } catch (_: ExecutionException) {
                    onCameraError("آماده‌سازی دوربین ممکن نیست.")
                } catch (_: CancellationException) {
                    onCameraError("آماده‌سازی دوربین لغو شد؛ دوباره شروع کنید.")
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    onCameraError("آماده‌سازی دوربین قطع شد.")
                } catch (_: IllegalArgumentException) {
                    onCameraError("دوربین پشت یا ترکیب پیش‌نمایش و فریم روی این دستگاه پشتیبانی نمی‌شود.")
                } catch (_: IllegalStateException) {
                    onCameraError("شروع دوربین در وضعیت فعلی دستگاه ممکن نیست.")
                } catch (_: SecurityException) {
                    onCameraError("دسترسی به دوربین در دسترس نیست.")
                }
            }
        }, mainExecutor)
        onDispose {
            disposed.set(true)
            displayManager.unregisterDisplayListener(displayListener)
            view.removeOnAttachStateChangeListener(attachListener)
            camera?.cameraInfo?.cameraState?.removeObserver(cameraObserver)
            camera?.cameraInfo?.zoomState?.removeObserver(zoomObserver)
            onCamera(null)
            onZoom(null)
            analysis.clearAnalyzer()
            restoreExposure()
            provider?.unbind(preview, analysis)
            executor.execute { processor?.close() }
            executor.shutdown()
        }
    }
}
