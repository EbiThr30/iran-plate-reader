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

    private fun hasBundledFile(context: Context): Boolean =
        runCatching { context.assets.list(BUNDLED_ROOT)?.contains(BUNDLED_FILE) == true }.getOrDefault(false)

    fun bundled(context: Context): Boolean = activationAllowed && hasBundledFile(context)

    /** Inspects presence and SHA pin; never opens ORT while activation is not allowed. */
    fun inspectLocalArtifact(context: Context): LocalModelStatus {
        val artifact = file(context)
        if (!activationAllowed) {
            // File presence is not approval; do not read/hash/open any model bytes while PENDING.
            return if (artifact.isFile || hasBundledFile(context)) LocalModelStatus.LICENSE_PENDING_FILE_PRESENT
            else LocalModelStatus.LICENSE_PENDING_ABSENT
        }
        if (artifact.isFile) {
            return if (runCatching { verifyModelDigest(artifact, DIGEST) }.getOrDefault(false))
                LocalModelStatus.LOCAL_HASH_MATCH
            else LocalModelStatus.LOCAL_INVALID
        }
        return if (bundled(context)) LocalModelStatus.BUNDLED_UNVERIFIED else LocalModelStatus.ABSENT
    }

    fun installed(context: Context) = activationAllowed &&
        (file(context).isFile || bundled(context))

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

    fun install(context: Context, uri: Uri) = installStream(context) {
        requireNotNull(context.contentResolver.openInputStream(uri))
    }

    private fun blankFrameProbe(file: File) {
        val blank = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
        try {
            Engine(file).use { it.predict(blank) }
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
            open().use { writePinnedModel(it, temp, expectedDigest) }
            probe(temp)
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    fun open(context: Context): Engine = synchronized(installLock) {
        requireActivationAllowed()
        val artifact = file(context)
        if (!verifyModelDigest(artifact, DIGEST)) {
            require(bundled(context)) { "Invalid or missing local model" }
            materialize(context, { context.assets.open("$BUNDLED_ROOT/$BUNDLED_FILE") }, { }, DIGEST)
        }
        Engine(artifact)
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
            require(total <= MAX_MODEL_STREAM_BYTES) { "Model exceeds the size limit" }
            digest.update(buffer, 0, count)
            output.write(buffer, 0, count)
        }
    }
    require(total > 0 && digest.digest().joinToString("") { "%02x".format(it) } == expected) {
        "Invalid local model digest"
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

internal data class Letterbox(val scale: Float, val dx: Float, val dy: Float)

internal fun letterboxFor(imageWidth: Int, imageHeight: Int): Letterbox {
    val scale = 640f / max(imageWidth, imageHeight)
    return Letterbox(scale, (640f - imageWidth * scale) / 2f, (640f - imageHeight * scale) / 2f)
}

internal fun modelToImage(modelX: Float, modelY: Float, lb: Letterbox): Pair<Float, Float> =
    Pair((modelX - lb.dx) / lb.scale, (modelY - lb.dy) / lb.scale)

internal class Engine(file: File) : Closeable {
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

    fun predict(image: Bitmap, keepUnreadable: Boolean = false): List<Reading> {
        val lb = letterboxFor(image.width, image.height)
        val scale = lb.scale
        val dx = lb.dx
        val dy = lb.dy
        val canvas = Canvas(canvasImage)
        canvas.drawColor(Color.rgb(114,114,114))
        canvas.drawBitmap(image, null, RectF(dx, dy, 640-dx, 640-dy), paint)
        canvasImage.getPixels(pixels, 0, 640, 0, 0, 640, 640)
        for (i in pixels.indices) {
            val p = pixels[i]
            channels[i] = ((p shr 16) and 255) / 255f
            channels[i + size] = ((p shr 8) and 255) / 255f
            channels[i + 2*size] = (p and 255) / 255f
        }
        OnnxTensor.createTensor(env, FloatBuffer.wrap(channels), longArrayOf(1,3,640,640)).use { input ->
            session.run(mapOf(session.inputNames.single() to input)).use { outputs ->
                @Suppress("UNCHECKED_CAST")
                val rows = (outputs[0].value as Array<Array<FloatArray>>).single()
                return IranianYolo.decode(rows, keepUnreadable).mapNotNull { r ->
                    val b = r.box
                    if (b.x !in dx..(640-dx) || b.y !in dy..(640-dy)) return@mapNotNull null
                    Reading(b.copy(x=(b.x-dx)/scale, y=(b.y-dy)/scale, w=b.w/scale, h=b.h/scale),
                        r.text, r.confidence, r.valid)
                }
            }
        }
    }

    override fun close() {
        session.close()
        canvasImage.recycle()
    }
}
