package com.example.iranplatereader.app.media

import ai.onnxruntime.*
import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.FloatBuffer
import java.security.MessageDigest
import kotlin.math.*

private const val MAX_MODEL_STREAM_BYTES = 16_000_000L

internal object LocalModel {
    const val DIGEST = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd"
    private const val BUNDLED_ROOT = "lpi-model"
    private const val BUNDLED_FILE = "iran-640.onnx"
    private const val OWNER_FILE = "iran_lpr_yolov8_640.onnx"
    private val installLock = Any()

    // Owner risk acceptance recorded 2026-12-31. MODEL_RIGHTS_REVIEWED=true opens Debug and Release
    // activation for a user-provided model; upstream publisher license is not asserted by this record.
    private const val MODEL_RIGHTS_REVIEWED = true
    val activationAllowed: Boolean
        get() = MODEL_RIGHTS_REVIEWED

    fun requireActivationAllowed() {
        check(activationAllowed) { "Model activation disabled by policy" }
    }
    private fun file(context: Context) = File(context.noBackupFilesDir, BUNDLED_FILE)

    // Support both owner asset layouts. AssetManager paths are relative, never "/file".
    private fun bundledPaths(context: Context): List<String> {
        if (!activationAllowed) return emptyList()
        // An unavailable listing for one supported root must not hide another root.
        return ownerAssetPaths { root ->
            try { context.assets.list(root).orEmpty().toList() } catch (_: java.io.IOException) { emptyList() }
        }
    }

    internal fun ownerAssetPaths(list: (String) -> List<String>): List<String> = buildList {
        if (BUNDLED_FILE in list(BUNDLED_ROOT)) add("$BUNDLED_ROOT/$BUNDLED_FILE")
        if (OWNER_FILE in list("")) add(OWNER_FILE)
    }

    internal fun ownerAssetPath(list: (String) -> List<String>): String? = ownerAssetPaths(list).firstOrNull()

    fun bundled(context: Context): Boolean = BundledModels.present(context) || bundledPaths(context).isNotEmpty()

    /** Inspects presence and SHA pin; never opens ORT while activation is not allowed. */
    fun inspectLocalArtifact(context: Context): LocalModelStatus =
        if (activationAllowed && BundledModels.present(context)) LocalModelStatus.BUNDLED_UNVERIFIED
        else legacyStatus(context)

    private fun legacyStatus(context: Context): LocalModelStatus {
        val artifact = file(context)
        if (!activationAllowed) {
            // The owner is the only authority for activation; without it no model is exposed.
            return LocalModelStatus.ABSENT
        }
        val localPresent = artifact.isFile
        val localMatches = localPresent && runCatching { verifyModelDigest(artifact, DIGEST) }.getOrDefault(false)
        // A corrupt installed file must not mask a separate bundled candidate.
        return modelArtifactStatus(localPresent, localMatches, !localMatches && bundledPaths(context).isNotEmpty())
    }

    fun installed(context: Context) = activationAllowed &&
        (file(context).isFile || bundled(context))

    /** Called on Dispatchers.IO. A matching digest alone is never a successful probe. */
    fun checkRuntime(context: Context): LocalModelStatus = synchronized(installLock) {
        checkSource(context).first
    }

    fun checkSource(context: Context): Pair<LocalModelStatus, Boolean> = synchronized(installLock) {
        val pair = if (activationAllowed && BundledModels.present(context)) {
            probeStatus(LocalModelStatus.BUNDLED_UNVERIFIED) { BundledModels.verified(context).close() }
        } else null
        if (pair == LocalModelStatus.RUNTIME_VERIFIED) return@synchronized pair to true
        val status = legacyStatus(context)
        if (status == LocalModelStatus.ABSENT && pair != null) return@synchronized pair to false
        probeStatus(status) {
            if (status == LocalModelStatus.BUNDLED_UNVERIFIED) {
                installBundled(context)
            } else {
                blankFrameProbe(file(context))
            }
        } to false
    }

    internal fun probeStatus(status: LocalModelStatus, run: () -> Unit): LocalModelStatus {
        if (status != LocalModelStatus.LOCAL_HASH_MATCH && status != LocalModelStatus.BUNDLED_UNVERIFIED) return status
        return try {
            run()
            LocalModelStatus.RUNTIME_VERIFIED
        } catch (cancelled: java.util.concurrent.CancellationException) {
            throw cancelled
        } catch (_: RejectedModelArtifactException) {
            LocalModelStatus.LOCAL_INVALID
        } catch (_: Exception) {
            LocalModelStatus.RUNTIME_FAILED
        } catch (_: LinkageError) {
            LocalModelStatus.RUNTIME_FAILED
        }
    }

    private fun installBundled(context: Context) {
        installBundledModelCandidates(bundledPaths(context)) { path ->
            materialize(context, { context.assets.open(path) }, ::blankFrameProbe, DIGEST)
        }
    }

    /** Internal test seam: same install logic with a caller-supplied digest and probe. */
    internal fun installStream(
        context: Context,
        open: () -> InputStream,
        probe: (File) -> Unit = { blankFrameProbe(it) },
        expectedDigest: String = DIGEST,
    ) = synchronized(installLock) {
        requireActivationAllowed()
        materialize(context, open, probe, expectedDigest)
    }

    fun install(context: Context, uri: Uri) = installStream(
        context,
        open = { requireNotNull(context.contentResolver.openInputStream(uri)) },
    )

    private fun blankFrameProbe(file: File) {
        val blank = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
        try {
            Engine(file).use { it.probeBlank(blank) }
        } finally {
            blank.recycle()
        }
    }

    private fun materialize(
        context: Context,
        open: () -> InputStream,
        probe: (File) -> Unit,
        expectedDigest: String,
    ) {
        requireActivationAllowed()
        val target = file(context)
        val temp = File.createTempFile("onnx", ".tmp", context.noBackupFilesDir)
        try {
            try {
                open().use { writePinnedModel(it, temp, expectedDigest) }
            } catch (failure: java.io.IOException) {
                // Only a copy failure is eligible for trying a second bundled asset.
                throw ModelArtifactCopyException(failure)
            }
            probe(temp)
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    fun open(context: Context): PlateEngine = synchronized(installLock) {
        requireActivationAllowed()
        val artifact = file(context)
        try {
            if (BundledModels.present(context)) {
                try {
                    return@synchronized BundledModels.verified(context)
                } catch (cancelled: java.util.concurrent.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    if (legacyStatus(context) == LocalModelStatus.ABSENT) throw failure
                }
            }
            if (legacyStatus(context) != LocalModelStatus.LOCAL_HASH_MATCH) installBundled(context)
            Engine(artifact)
        } catch (error: LinkageError) {
            // Camera and video sessions both handle failed model initialization as an exception.
            throw IllegalStateException("ONNX Runtime unavailable on this device", error)
        }
    }

}

/** Writes only to a caller-owned temporary file; the active model is replaced after this passes. */
internal fun writePinnedModel(input: InputStream, temp: File, expected: String) {
    val digest = MessageDigest.getInstance("SHA-256")
    var total = 0L
    temp.outputStream().use { output ->
        val buffer = ByteArray(64_000)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_MODEL_STREAM_BYTES) throw RejectedModelArtifactException("Model exceeds the size limit")
            digest.update(buffer, 0, count)
            output.write(buffer, 0, count)
        }
    }
    if (total <= 0 || digest.digest().joinToString("") { "%02x".format(it) } != expected) {
        throw RejectedModelArtifactException("Invalid local model digest")
    }
}

internal fun verifyModelDigest(file: File, expected: String): Boolean {
    if (!file.isFile || file.length() !in 1..MAX_MODEL_STREAM_BYTES) return false
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64_000)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_MODEL_STREAM_BYTES) return false
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) } == expected
}

internal data class Letterbox(val scale: Float, val dx: Float, val dy: Float) {
    /** Draw a raster of the same original frame into these bounds. Keep first-pass
     * reference dimensions even if a higher-resolution render rounds its aspect slightly
     * differently; Canvas maps it independently along each axis into the same view. */
    fun rasterBounds(referenceWidth: Int, referenceHeight: Int) = ModelRasterBounds(
        dx, dy, dx + referenceWidth * scale, dy + referenceHeight * scale,
    )
}

internal data class ModelRasterBounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

internal fun letterboxFor(imageWidth: Int, imageHeight: Int): Letterbox {
    val scale = 640f / max(imageWidth, imageHeight)
    return Letterbox(scale, (640f - imageWidth * scale) / 2f, (640f - imageHeight * scale) / 2f)
}

internal fun modelToImage(modelX: Float, modelY: Float, lb: Letterbox): Pair<Float, Float> =
    Pair((modelX - lb.dx) / lb.scale, (modelY - lb.dy) / lb.scale)

internal class Engine(file: File) : PlateEngine {
    init { LocalModel.requireActivationAllowed() }
    private val env = OrtEnvironment.getEnvironment()
    private val session = OrtSession.SessionOptions().use {
        it.setIntraOpNumThreads(2)
        env.createSession(modelSnapshot(file, LocalModel.DIGEST), it).also { created ->
            try {
                validateModelTensorContract(
                    created.inputInfo.values.map(::tensorSpec),
                    created.outputInfo.values.map(::tensorSpec),
                )
            } catch (failure: Throwable) {
                try { created.close() } catch (closing: Throwable) { failure.addSuppressed(closing) }
                throw failure
            }
        }
    }

    private fun tensorSpec(node: NodeInfo): ModelTensorSpec? {
        val tensor = node.info as? TensorInfo ?: return null
        return ModelTensorSpec(tensor.shape.toList(), tensor.type == OnnxJavaType.FLOAT)
    }
    private val size = 640 * 640
    private val pixels = IntArray(size)
    private val channels = FloatArray(size * 3)
    private val canvasImage = Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    override fun predict(image: Bitmap, keepUnreadable: Boolean, detail: FrameDetail<Bitmap>?): List<Reading> {
        val lb = letterboxFor(image.width, image.height)
        val first = detections(image, lb)
        return IranianYolo.readWithRetry(first, keepUnreadable, detail?.scale ?: 1f) { view ->
            // Retry transforms remain in the first-pass 640x640 coordinate system;
            // the detail render replaces only the pixels, not the geometry.
            detections(detail?.forRetry(view) ?: image, view.fromOriginal(lb), view, image.width, image.height)
        }.mapNotNull { r ->
            val b = r.box
            if (b.x !in lb.dx..(640 - lb.dx) || b.y !in lb.dy..(640 - lb.dy)) return@mapNotNull null
            val (x, y) = modelToImage(b.x, b.y, lb)
            Reading(b.copy(x = x, y = y, w = b.w / lb.scale, h = b.h / lb.scale), r.text, r.confidence, r.valid)
        }
    }

    /** The installation/runtime probe inspects raw scores, not filtered OCR readings. */
    fun probeBlank(image: Bitmap) = runInference(image, letterboxFor(image.width, image.height)) { rows, _ ->
        verifyBlankModelOutput(rows)
    }

    private fun detections(
        image: Bitmap, lb: Letterbox, view: RetryView? = null,
        referenceWidth: Int = image.width, referenceHeight: Int = image.height,
    ): List<Hit> = runInference(image, lb, view, referenceWidth, referenceHeight) { rows, bounds ->
        IranianYolo.detections(rows).filter {
            it.x in bounds.left..bounds.right && it.y in bounds.top..bounds.bottom
        }
    }

    private fun <T> runInference(
        image: Bitmap, lb: Letterbox, view: RetryView? = null,
        referenceWidth: Int = image.width, referenceHeight: Int = image.height,
        consume: (Array<FloatArray>, RectF) -> T,
    ): T {
        val canvas = Canvas(canvasImage)
        canvas.drawColor(Color.rgb(114,114,114))
        val raster = lb.rasterBounds(referenceWidth, referenceHeight)
        val bounds = RectF(raster.left, raster.top, raster.right, raster.bottom)
        // Preserve the first-pass transform. Keep the rest of the retry canvas
        // at the model padding value, including any overlapping plate region.
        if (view != null && view.target != null) {
            fun region(b: Hit) = RectF(
                320f + (b.x - view.cx - b.w / 2) * view.scale,
                320f + (b.y - view.cy - b.h / 2) * view.scale,
                320f + (b.x - view.cx + b.w / 2) * view.scale,
                320f + (b.y - view.cy + b.h / 2) * view.scale,
            )
            canvas.clipRect(region(view.target))
            view.exclusions.forEach { canvas.clipOutRect(region(it)) }
        }
        canvas.drawBitmap(image, null, bounds, paint)
        canvasImage.getPixels(pixels, 0, 640, 0, 0, 640, 640)
        if (view != null && view.target != null) {
            enhanceDarkRetry(pixels, 640, (view.target.w * view.scale).toInt().coerceIn(4, 640),
                (view.target.h * view.scale).toInt().coerceIn(1, 640))
        }
        for (i in pixels.indices) {
            val p = pixels[i]
            channels[i] = ((p shr 16) and 255) / 255f
            channels[i + size] = ((p shr 8) and 255) / 255f
            channels[i + 2*size] = (p and 255) / 255f
        }
        OnnxTensor.createTensor(env, FloatBuffer.wrap(channels), longArrayOf(1,3,640,640)).use { input ->
            session.run(mapOf(session.inputNames.single() to input)).use { outputs ->
                check(outputs.size() == 1) { "Invalid runtime model output count" }
                return consume(modelOutputRows(outputs[0].value), bounds)
            }
        }
    }

    override fun close() {
        try {
            session.close()
        } finally {
            canvasImage.recycle()
        }
    }
}
