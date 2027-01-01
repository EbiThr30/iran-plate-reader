package com.example.iranplatereader.app.media

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.io.Closeable
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest

internal interface PlateEngine : Closeable {
    fun predict(image: Bitmap, keepUnreadable: Boolean = false, detail: FrameDetail<Bitmap>? = null): List<Reading>
}

internal class PinnedAsset(val name: String, val size: Int, val digest: String) {
    fun snapshot(stream: InputStream): ByteBuffer {
        require(size in 1..16_000_000)
        val buffer = ByteBuffer.allocateDirect(size)
        val hash = MessageDigest.getInstance("SHA-256")
        val chunk = ByteArray(65536)
        while (buffer.hasRemaining()) {
            val n = stream.read(chunk, 0, minOf(chunk.size, buffer.remaining()))
            if (n <= 0) throw RejectedModelArtifactException("Incomplete asset")
            hash.update(chunk, 0, n)
            buffer.put(chunk, 0, n)
        }
        if (stream.read() != -1 || hash.digest().joinToString("") { "%02x".format(it) } != digest)
            throw RejectedModelArtifactException("Invalid asset")
        buffer.flip()
        return buffer
    }

    fun open(context: Context): OrtSession {
        LocalModel.requireActivationAllowed()
        val bytes = context.assets.open("models/$name").use(::snapshot)
        return OrtSession.SessionOptions().use {
            it.setIntraOpNumThreads(2)
            OrtEnvironment.getEnvironment().createSession(bytes, it)
        }
    }
}

internal object BundledModels {
    val detector = PinnedAsset("plate_yolo_fallback.onnx", 12265080,
        "a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af")
    val reader = PinnedAsset("ocr_crnn.onnx", 10452525,
        "45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e")

    fun inventory(context: Context): Set<String> = try {
        context.assets.list("models").orEmpty().filterTo(mutableSetOf()) {
            it == detector.name || it == reader.name
        }
    } catch (_: java.io.IOException) { emptySet() }

    fun present(context: Context) = inventory(context).isNotEmpty()

    fun verified(context: Context): PlatrixEngine {
        val first = detector.open(context)
        try {
            val second = reader.open(context)
            try {
                return PlatrixEngine(first, second).also { it.probe() }
            } catch (failure: Throwable) {
                second.close()
                throw failure
            }
        } catch (failure: Throwable) {
            first.close()
            throw failure
        }
    }
}
