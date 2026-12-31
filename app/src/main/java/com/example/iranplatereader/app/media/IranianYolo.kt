package com.example.iranplatereader.app.media

import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.ocr.PlateValidation
import kotlin.math.*

internal data class Hit(val label: Int, val score: Float, val x: Float, val y: Float, val w: Float, val h: Float) {
    fun contains(c: Hit) = abs(c.x - x) <= w/2 && abs(c.y - y) <= h/2

    fun overlaps(b: Hit): Boolean {
        val width = min(x+w/2, b.x+b.w/2) - max(x-w/2, b.x-b.w/2)
        val height = min(y+h/2, b.y+b.h/2) - max(y-h/2, b.y-b.h/2)
        val area = max(0f, width) * max(0f, height)
        return area > .45f * (w*h + b.w*b.h - area)
    }
}

internal class Reading(val box: Hit, val text: String, val confidence: Float, val valid: Boolean = true)

// The single-stage model locates plates and glyphs, never whole vehicles.
internal object IranianYolo {
    private const val labels = "0123456789ابپتثجدسشصطظعفقکگلمنوهیز"
    private val parser = ConfigurablePlateParser()

    fun decode(out: Array<FloatArray>, keepUnreadable: Boolean = false): List<Reading> {
        require(out.size == 45 && out.all { it.size == 8400 })
        val hits = mutableListOf<Hit>()
        candidate@ for (i in out[0].indices) {
            for (row in 4..44) if (!out[row][i].isFinite()) continue@candidate
            var best = 4
            for (row in 5..44) if (out[row][i] > out[best][i]) best = row
            val score = out[best][i]
            if (score !in .45f..1f) continue
            val hit = Hit(best-4, score, out[0][i], out[1][i], out[2][i], out[3][i])
            if (hit.x in 0f..640f && hit.y in 0f..640f && hit.w in 1f..640f && hit.h in 1f..640f) hits += hit
        }
        return read(hits, keepUnreadable)
    }

    fun read(hits: List<Hit>, keepUnreadable: Boolean = false): List<Reading> {
        val kept = mutableListOf<Hit>()
        for (hit in hits.sortedByDescending { it.score }.take(1000)) {
            if (kept.none { (it.label == 0) == (hit.label == 0) && it.overlaps(hit) }) kept += hit
        }
        val plates = kept.filter { it.label == 0 }
        return plates.mapNotNull { plate ->
            val chars = kept.filter { it.label != 0 && plate.contains(it) }.sortedBy { it.x }
            if (chars.isEmpty() || chars.size > 12 || chars.any { c -> c.label !in 1..labels.length ||
                    plates.any { it !== plate && it.contains(c) } }) {
                // A video can have a real box with no safe OCR. Save the location for manual review.
                return@mapNotNull if (keepUnreadable) Reading(plate, "", plate.score, false) else null
            }
            val text = chars.joinToString("") { labels[it.label - 1].toString() }
            val score = min(plate.score, chars.minOf { it.score })
            val parsed = parser.parse(OcrResult(text, null, confidence = score))
            Reading(plate, text, score, parsed.validation == PlateValidation.VALID)
        }
    }
}
