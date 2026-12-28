package com.example.iranplatereader.app.media

import ai.onnxruntime.*
import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.Closeable
import java.io.File
import java.nio.FloatBuffer
import java.security.MessageDigest
import kotlin.math.*

internal object LocalModel {
    const val DIGEST = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd"
    private fun file(context: Context) = File(context.noBackupFilesDir, "iran-640.onnx")
    fun installed(context: Context) = com.example.iranplatereader.BuildConfig.DEBUG && file(context).isFile

    fun install(context: Context, uri: Uri) {
        val temp = File.createTempFile("onnx", ".tmp", context.noBackupFilesDir)
        try {
            val hash = MessageDigest.getInstance("SHA-256")
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                temp.outputStream().use { out ->
                    val bytes = ByteArray(65536)
                    var total = 0
                    while (true) {
                        val n = input.read(bytes)
                        if (n < 0) break
                        total += n
                        require(total <= 16_000_000)
                        hash.update(bytes, 0, n)
                        out.write(bytes, 0, n)
                    }
                }
            }
            require(hash.digest().joinToString("") { "%02x".format(it) } == DIGEST)
            Engine(temp).use { it.predict(Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888)) }
            check(temp.renameTo(file(context)))
        } finally { temp.delete() }
    }

    fun open(context: Context) = Engine(file(context))
}

internal data class Letterbox(val scale: Float, val dx: Float, val dy: Float)

internal fun letterboxFor(imageWidth: Int, imageHeight: Int): Letterbox {
    val scale = 640f / max(imageWidth, imageHeight)
    return Letterbox(scale, (640f - imageWidth * scale) / 2f, (640f - imageHeight * scale) / 2f)
}

internal fun modelToImage(modelX: Float, modelY: Float, lb: Letterbox): Pair<Float, Float> =
    Pair((modelX - lb.dx) / lb.scale, (modelY - lb.dy) / lb.scale)

internal class Engine(file: File) : Closeable {
    private val env = OrtEnvironment.getEnvironment()
    private val session = OrtSession.SessionOptions().use {
        it.setIntraOpNumThreads(2)
        env.createSession(file.absolutePath, it)
    }
    private val size = 640 * 640
    private val pixels = IntArray(size)
    private val channels = FloatArray(size * 3)
    private val canvasImage = Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun predict(image: Bitmap): List<Reading> {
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
                return IranianYolo.decode(rows).mapNotNull { r ->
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
