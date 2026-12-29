package com.example.iranplatereader.app.media

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
    var active by remember { mutableStateOf(false) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var timestampNs by remember { mutableStateOf<Long?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var zoomState by remember { mutableStateOf<ZoomState?>(null) }
    var requestedZoom by remember { mutableStateOf(1f) }
    var zoomError by remember { mutableStateOf<String?>(null) }
    var zoomRequestId by remember { mutableStateOf(0L) }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        active = granted
        error = if (granted) null else "اجازهٔ دوربین داده نشد؛ در صورت نیاز آن را در تنظیمات برنامه فعال کنید."
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (!permissionGranted) active = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var records by remember { mutableStateOf<Int?>(null) }
    Text("دوربین موبایل — مدل را پیش از شروع دوربین انتخاب کنید.")
    records?.let { Text("پلاک‌های ثبت‌شده در این نوبت: $it") }
    Text("با خروج از این صفحه دوربین متوقف می‌شود. زمان فریم، ساعت واقعی نیست.")
    if (!active) {
        Button(onClick = {
            error = null
            timestampNs = null
            permissionGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (permissionGranted) {
                active = true
            } else {
                permissionRequested = true
                requestPermission.launch(Manifest.permission.CAMERA)
            }
        }) { Text("شروع دوربین موبایل") }
        if (permissionRequested && !permissionGranted) Text("برای پیش‌نمایش، اجازهٔ دوربین لازم است.")
    } else {
        OutlinedButton(onClick = { active = false; timestampNs = null }) { Text("توقف دوربین") }
        val view = remember(context) { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
        AndroidView(factory = { view }, modifier = Modifier.fillMaxWidth().height(240.dp))
        CameraBinding(
            view = view,
            onCount = { records = it },
            onTimestamp = { timestampNs = it },
            onError = { error = it },
            onCamera = {
                camera = it
                if (it == null) {
                    zoomRequestId++
                    zoomError = null
                }
            },
            onZoom = { state ->
                zoomState = state
                if (state != null) requestedZoom = state.zoomRatio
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
                                }
                            } catch (_: CancellationException) {
                                if (camera === currentCamera && requestId == zoomRequestId) {
                                    zoomError = "تغییر بزرگ‌نمایی دوربین لغو شد."
                                }
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                                if (camera === currentCamera && requestId == zoomRequestId) {
                                    zoomError = "تغییر بزرگ‌نمایی دوربین قطع شد."
                                }
                            }
                        }, ContextCompat.getMainExecutor(context))
                    },
                    valueRange = currentZoom.minZoomRatio..currentZoom.maxZoomRatio,
                )
            }
            Text("انتخاب لنز تله به پشتیبانی دستگاه بستگی دارد.")
        }
        zoomError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        timestampNs?.let { Text("زمان فریم دوربین: $it نانوثانیه") }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun CameraBinding(
    view: PreviewView,
    onCount: (Int?) -> Unit,
    onTimestamp: (Long) -> Unit,
    onError: (String?) -> Unit,
    onCamera: (Camera?) -> Unit,
    onZoom: (ZoomState?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(view, lifecycleOwner) {
        val disposed = AtomicBoolean(false)
        val executor = Executors.newSingleThreadExecutor()
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider(view.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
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
        var lastUpdate: Long? = null
        var processor: PlateProcessor? = null
        var attempted = false
        onCount(null)
        analysis.setAnalyzer(executor) { frame ->
            try {
                val now = SystemClock.elapsedRealtime()
                if (!disposed.get() && (lastUpdate?.let { now - it >= 500 } != false)) {
                    lastUpdate = now
                    val timestamp = frame.imageInfo.timestamp
                    if (!attempted) {
                        attempted = true
                        if (LocalModel.installed(context)) processor = PlateProcessor(context,
                            PlateSession(com.example.iranplatereader.core.model.SourceKind.LIVE_CAMERA))
                    }
                    processor?.let { pipeline ->
                        withCameraBitmap(
                            original = frame.toBitmap(),
                            orient = { bitmap ->
                                val rotation = frame.imageInfo.rotationDegrees
                                if (rotation == 0) bitmap else android.graphics.Bitmap.createBitmap(
                                    bitmap, 0, 0, bitmap.width, bitmap.height,
                                    android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
                            },
                            recycle = { it.recycle() },
                        ) { oriented ->
                            val count = kotlinx.coroutines.runBlocking { pipeline.process(oriented, timestamp / 1000) }
                            mainExecutor.execute { if (!disposed.get()) onCount(count) }
                        }
                    }
                    mainExecutor.execute { if (!disposed.get()) onTimestamp(timestamp) }
                }
            } catch (_: Exception) {
                processor?.close()
                processor = null
                mainExecutor.execute { if (!disposed.get()) onError("تشخیص متوقف شد. مدل و فضای ذخیره‌سازی را بررسی کنید.") }
            } finally {
                frame.close()
            }
        }
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var camera: Camera? = null
        val cameraObserver = Observer<CameraState> { state ->
            if (!disposed.get()) {
                if (state.error != null) {
                    onError("خطای دوربین؛ دسترسی و وضعیت دستگاه را بررسی کنید.")
                } else if (state.type == CameraState.Type.OPEN) {
                    onError(null)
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
                    camera?.cameraInfo?.cameraState?.observe(lifecycleOwner, cameraObserver)
                    camera?.cameraInfo?.zoomState?.observe(lifecycleOwner, zoomObserver)
                    onCamera(camera)
                } catch (_: ExecutionException) {
                    onError("آماده‌سازی دوربین ممکن نیست.")
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    onError("آماده‌سازی دوربین قطع شد.")
                } catch (_: IllegalArgumentException) {
                    onError("دوربین پشت یا ترکیب پیش‌نمایش و فریم روی این دستگاه پشتیبانی نمی‌شود.")
                } catch (_: IllegalStateException) {
                    onError("شروع دوربین در وضعیت فعلی دستگاه ممکن نیست.")
                } catch (_: SecurityException) {
                    onError("دسترسی به دوربین در دسترس نیست.")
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
            provider?.unbind(preview, analysis)
            executor.execute { processor?.close() }
            executor.shutdown()
        }
    }
}
