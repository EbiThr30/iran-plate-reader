package com.example.iranplatereader.app.media

import ai.onnxruntime.*
import android.graphics.*
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.ocr.PlateValidation
import java.nio.FloatBuffer
import kotlin.math.*

internal const val PLATRIX_LABELS = "0123456789ابتثجحدزسشصطعقلمنهوپژی"
private val passengerParser = ConfigurablePlateParser()

internal fun passenger(text: String, score: Float) =
    text.length == 8 && text[2] in PLATRIX_LABELS.drop(10) &&
        text.indices.all { it == 2 || text[it] in '0'..'9' } &&
        passengerParser.parse(OcrResult(text, null, confidence = score)).validation == PlateValidation.VALID

internal fun originalBox(hit: Hit, width: Int, height: Int): Hit? {
    val lb = letterboxFor(width, height)
    val (x, y) = modelToImage(hit.x, hit.y, lb)
    val w = hit.w / (2 * lb.scale)
    val h = hit.h / (2 * lb.scale)
    val left = max(0f, x-w)
    val right = min(width.toFloat(), x+w)
    val top = max(0f, y-h)
    val bottom = min(height.toFloat(), y+h)
    if (right-left < 2 || bottom-top < 2) return null
    return hit.copy(x = (left+right)/2, y = (top+bottom)/2, w = right-left, h = bottom-top)
}

internal fun decodeCtc(rows: Array<FloatArray>): Pair<String, Float> {
    var previous = -1
    var score = 1f
    val text = buildString {
        for (row in rows) {
            val id = row.indices.maxBy { row[it] }
            if (id != previous && id < PLATRIX_LABELS.length) {
                append(PLATRIX_LABELS[id])
                val probability = 1.0 / row.sumOf { exp((it - row[id]).toDouble()) }
                score = min(score, probability.toFloat())
            }
            previous = id
        }
    }
    return text to if (text.isEmpty()) 0f else score
}

/** Only a complete, supported, confident reading may prefill a review card. */
internal fun platrixReading(box: Hit, rows: Array<FloatArray>, keepUnreadable: Boolean): Reading? {
    val (text, confidence) = decodeCtc(rows)
    val score = min(confidence, box.score)
    val valid = score >= .35f && passenger(text, score)
    return if (!valid && !keepUnreadable) null else Reading(box, text, score, valid)
}

internal class PlatrixEngine(private val detector: OrtSession, private val reader: OrtSession) : PlateEngine {
    private val timings = PlatrixTimings()
    private val paint by lazy { Paint(Paint.FILTER_BITMAP_FLAG) }
    private val rgb = FloatArray(3*640*640)

    private fun run(session: OrtSession, values: FloatArray, shape: LongArray, rows: Int, cols: Int): Array<FloatArray> {
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(values), shape).use { tensor ->
            session.run(mapOf(session.inputNames.single() to tensor)).use { result ->
                check(result.size() == 1)
                val output = result[0] as OnnxTensor
                check(output.info.shape.contentEquals(longArrayOf(1, rows.toLong(), cols.toLong())))
                val buffer = output.floatBuffer
                return Array(rows) { FloatArray(cols).also { buffer.get(it) } }.also {
                    check(it.all { row -> row.all(Float::isFinite) })
                }
            }
        }
    }

    private fun detect() = run(detector, rgb, longArrayOf(1,3,640,640), 5, 8400)
    private fun read(gray: FloatArray) = run(reader, gray, longArrayOf(1,1,32,128), 31, 33)

    fun probe() {
        check(detect()[4].all { it in 0f..1f && it < .35f })
        decodeCtc(read(FloatArray(4096)))
    }

    override fun predict(image: Bitmap, keepUnreadable: Boolean, detail: FrameDetail<Bitmap>?): List<Reading> =
        timings.measure(timings.prediction) { predictFrame(image, keepUnreadable, detail) }

    private fun predictFrame(image: Bitmap, keepUnreadable: Boolean, detail: FrameDetail<Bitmap>?): List<Reading> {
        val width = image.width
        val height = image.height
        val lb = letterboxFor(width, height)
        val canvas = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
        try {
            canvas.eraseColor(Color.rgb(114,114,114))
            Canvas(canvas).drawBitmap(image, null, RectF(lb.dx, lb.dy, 640-lb.dx, 640-lb.dy), paint)
            val pixels = IntArray(640*640)
            canvas.getPixels(pixels, 0, 640, 0, 0, 640, 640)
            for (i in pixels.indices) {
                rgb[i] = Color.red(pixels[i])/255f
                rgb[i+pixels.size] = Color.green(pixels[i])/255f
                rgb[i+2*pixels.size] = Color.blue(pixels[i])/255f
            }
        } finally { canvas.recycle() }
        val boxes = timings.measure(timings.detector) { detect() }
        val kept = mutableListOf<Hit>()
        for (i in boxes[4].indices.filter { boxes[4][it] >= .35f }.sortedByDescending { boxes[4][it] }) {
            val box = originalBox(Hit(0, boxes[4][i], boxes[0][i], boxes[1][i], boxes[2][i], boxes[3][i]),
                width, height) ?: continue
            if (kept.none { it.overlaps(box) }) kept.add(box)
            if (kept.size == 32) break
        }
        if (kept.isEmpty()) return emptyList()
        val original = detail?.forEvidence(true) ?: image
        val sx = original.width.toFloat()/width
        val sy = original.height.toFloat()/height
        return kept.mapNotNull { box ->
            val source = Rect(floor((box.x-box.w/2)*sx).toInt().coerceAtLeast(0),
                floor((box.y-box.h/2)*sy).toInt().coerceAtLeast(0),
                ceil((box.x+box.w/2)*sx).toInt().coerceAtMost(original.width),
                ceil((box.y+box.h/2)*sy).toInt().coerceAtMost(original.height))
            val crop = Bitmap.createBitmap(128,32,Bitmap.Config.ARGB_8888)
            val pixels = IntArray(4096)
            try {
                Canvas(crop).drawBitmap(original, source, Rect(0,0,128,32), paint)
                crop.getPixels(pixels,0,128,0,0,128,32)
            } finally { crop.recycle() }
            val gray = FloatArray(4096) {
                val p = pixels[it]
                (.299f*Color.red(p)+.587f*Color.green(p)+.114f*Color.blue(p))/255f
            }
            val rows = timings.measure(timings.reader) { read(gray) }
            platrixReading(box, rows, keepUnreadable)
        }
    }

    override fun close() {
        try { reader.close() } finally { detector.close() }
    }
}
