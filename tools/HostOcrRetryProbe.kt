package com.example.iranplatereader.app.media

import java.io.DataInputStream
import java.io.FileInputStream
import java.io.File

// Optional host-only harness. Uses actual production decoder and retry
// coordinate transforms; Python supplies Pillow rasterization and local ORT.
private fun readTensor(file: String): Array<FloatArray> = DataInputStream(FileInputStream(file)).use { source ->
    Array(45) { FloatArray(8400) { source.readFloat() } }.also { check(source.read() == -1) }
}

fun main(args: Array<String>) {
    require(args.size == 6)
    val (python, helper, model, source, firstTensor) = args
    val dir = File(args[5])
    val first = IranianYolo.detections(readTensor(firstTensor))
    fun show(label: String, readings: List<Reading>) {
        println("$label: ${readings.size} plate readings")
        readings.forEach {
            // Synthetic fixtures have a left and right intended reading. Keep
            // syntactic validity separate from exact string equality.
            val intended = if (it.box.x < 320f) "12ب34567" else "89ی12345"
            println("  expected='$intended', raw='${it.text}', syntaxValid=${it.valid}, exact=${it.text == intended}, confidence=${it.confidence}")
        }
    }
    show("first pass", IranianYolo.read(first, true))
    val lb = letterboxFor(640, 640)
    var passes = 0
    fun run(vararg command: String) {
        val process = ProcessBuilder(listOf(python, helper) + command).inheritIO().start()
        check(process.waitFor() == 0)
    }
    val final = IranianYolo.readWithRetry(first, true) { view ->
        passes++
        val mapped = view.fromOriginal(lb)
        fun region(b: Hit) = listOf(
            320f + (b.x - view.cx - b.w / 2) * view.scale,
            320f + (b.y - view.cy - b.h / 2) * view.scale,
            320f + (b.x - view.cx + b.w / 2) * view.scale,
            320f + (b.y - view.cy + b.h / 2) * view.scale,
        ).map(Float::toString)
        val rgb = File(dir, "retry-$passes.rgb")
        val output = File(dir, "retry-$passes.tensor")
        run(*(
            listOf("render", source, rgb.path, mapped.dx.toString(), mapped.dy.toString(), mapped.scale.toString()) +
                (view.target?.let { region(it) + view.exclusions.flatMap(::region) } ?: emptyList())
        ).toTypedArray())
        // Use the production contrast-limited enhancement exactly, rather than
        // approximating its behavior in Python. Android Canvas itself is not used.
        view.target?.let { target ->
            val bytes = rgb.readBytes()
            check(bytes.size == 640 * 640 * 3)
            val pixels = IntArray(640 * 640) { i ->
                0xff000000.toInt() or ((bytes[3 * i].toInt() and 255) shl 16) or
                    ((bytes[3 * i + 1].toInt() and 255) shl 8) or (bytes[3 * i + 2].toInt() and 255)
            }
            val enhanced = enhanceDarkRetry(pixels, 640, (target.w * view.scale).toInt().coerceIn(4, 640),
                (target.h * view.scale).toInt().coerceIn(1, 640))
            if (enhanced) {
                for (i in pixels.indices) {
                    bytes[3 * i] = (pixels[i] shr 16).toByte()
                    bytes[3 * i + 1] = (pixels[i] shr 8).toByte()
                    bytes[3 * i + 2] = pixels[i].toByte()
                }
                rgb.writeBytes(bytes)
            }
            println("  retry $passes dark enhancement applied=$enhanced")
        }
        run("infer", model, rgb.path, output.path)
        IranianYolo.detections(readTensor(output.path)).filter {
            it.x in mapped.dx..(mapped.dx + 640 * mapped.scale) &&
                it.y in mapped.dy..(mapped.dy + 640 * mapped.scale)
        }
    }
    println("retry passes=$passes")
    show("final", final)
}
