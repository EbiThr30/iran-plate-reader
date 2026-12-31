package com.example.iranplatereader.app.media

import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.ocr.PlateValidation
import kotlin.math.*

internal data class Hit(val label: Int, val score: Float, val x: Float, val y: Float, val w: Float, val h: Float) {
    fun contains(c: Hit) = abs(c.x - x) <= w/2 && abs(c.y - y) <= h/2

    fun intersects(b: Hit) = abs(x - b.x) < (w + b.w) / 2 && abs(y - b.y) < (h + b.h) / 2

    // Glyphs of different sizes may identify the same slot yet have a low IoU.
    // Mutual center containment catches nested candidates without suppressing
    // ordinary touching neighbors (including legitimate repeated digits).
    fun sharesGlyphSlot(b: Hit) = overlaps(b) || (contains(b) && b.contains(this))

    fun overlaps(b: Hit): Boolean {
        val width = min(x+w/2, b.x+b.w/2) - max(x-w/2, b.x-b.w/2)
        val height = min(y+h/2, b.y+b.h/2) - max(y-h/2, b.y-b.h/2)
        val area = max(0f, width) * max(0f, height)
        return area > .45f * (w*h + b.w*b.h - area)
    }
}

internal class Reading(val box: Hit, val text: String, val confidence: Float, val valid: Boolean = true)

/** A second view of the same frame in 640×640 coordinates. No cropped bitmap is retained. */
internal data class RetryView(
    val cx: Float, val cy: Float, val scale: Float,
    val target: Hit? = null, val exclusions: List<Hit> = emptyList(),
) {
    fun fromOriginal(lb: Letterbox) = Letterbox(
        lb.scale * scale, 320f + (lb.dx - cx) * scale, 320f + (lb.dy - cy) * scale,
    )

    fun toFirst(hit: Hit) = hit.copy(
        x = cx + (hit.x - 320f) / scale, y = cy + (hit.y - 320f) / scale,
        w = hit.w / scale, h = hit.h / scale,
    )
}

// The single-stage model locates plates and glyphs, never whole vehicles.
internal object IranianYolo {
    // A pathological output can retain up to 1000 boxes. Limit only the
    // extra ONNX work, never the number of preserved first-pass observations.
    private const val MAX_ZOOMS_PER_FRAME = 8
    // Class IDs from the exact digest-pinned ONNX metadata `names`, also
    // recorded in model-assets/labels/data.yaml (labels only, not training data).
    private val classNames = listOf(
        "plate", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9",
        "alef", "be", "pe", "te", "se", "jim", "dal", "sin", "shin", "sad",
        "ta", "za", "ein", "fe", "ghaf", "kaf", "gaf", "lam", "mim", "noon",
        "vav", "he", "ye", "ze", "taxi", "disabled", "police", "D", "S", "protocol",
    )
    private const val labels = "0123456789ابپتثجدسشصطظعفقکگلمنوهیز"
    private const val CLASS_COUNT = 41
    internal fun className(label: Int): String? = classNames.getOrNull(label)
    internal fun glyphForClass(label: Int): Char? = labels.getOrNull(label - 1)
    internal fun rawTokenForClass(label: Int): String? = when (label) {
        in 1..labels.length -> glyphForClass(label)?.toString()
        // Metadata identifies these special classes, but does not define a
        // Persian character or an authoritative plate-format grammar for them.
        // Preserve the actual class name as raw review text; never mark it valid.
        in 35 until CLASS_COUNT -> className(label)?.let { "[$it]" }
        else -> null
    }
    private val parser = ConfigurablePlateParser()

    fun decode(out: Array<FloatArray>, keepUnreadable: Boolean = false) =
        readKept(detections(out), keepUnreadable)

    fun detections(out: Array<FloatArray>): List<Hit> {
        require(out.size == 4 + CLASS_COUNT && out.all { it.size == 8400 })
        val hits = mutableListOf<Hit>()
        candidate@ for (i in out[0].indices) {
            for (row in 4 until out.size) if (!out[row][i].isFinite()) continue@candidate
            var best = 4
            for (row in 5 until out.size) if (out[row][i] > out[best][i]) best = row
            val score = out[best][i]
            if (score !in .45f..1f) continue
            val hit = Hit(best-4, score, out[0][i], out[1][i], out[2][i], out[3][i])
            if (hit.x !in 0f..640f || hit.y !in 0f..640f || hit.w !in 1f..640f || hit.h !in 1f..640f) continue
            hits += hit
            // A single anchor can also carry credible competing glyph scores.
            // Keep at most one rival under the same threshold as a standalone
            // detection, so readKept can reject the ambiguity instead of silently
            // accepting the argmax. Never turn a rival plate score into a box.
            if (hit.label != 0) {
                var rival = -1
                for (row in 5 until out.size) {
                    if (row == best || out[row][i] !in .45f..1f) continue
                    if (rival < 0 || out[row][i] > out[rival][i]) rival = row
                }
                if (rival >= 0) hits += hit.copy(label = rival - 4, score = out[rival][i])
            }
        }
        return suppressDuplicates(hits)
    }

    private fun suppressDuplicates(hits: List<Hit>): List<Hit> {
        val kept = mutableListOf<Hit>()
        for (hit in hits.sortedByDescending { it.score }.take(1000)) {
            // Suppress repeated detections of the same class, not competing glyph
            // classes. Choosing the higher score here would hide an ambiguous read.
            if (kept.none { it.label == hit.label &&
                    (if (hit.label == 0) it.overlaps(hit) else it.sharesGlyphSlot(hit)) }) kept += hit
        }
        return kept
    }

    fun read(hits: List<Hit>, keepUnreadable: Boolean = false) =
        readKept(suppressDuplicates(hits), keepUnreadable)

    /** One independent zoom per eligible region. Never splice glyphs across passes. */
    fun readWithRetry(
        first: List<Hit>, keepUnreadable: Boolean, retryDetailScale: Float = 1f,
        detect: (RetryView) -> List<Hit>,
    ): List<Reading> {
        require(retryDetailScale in 1f..2f)
        // The extra source raster has at least as many real pixels per axis as the
        // old 48px threshold. Do not expand eligibility based on interpolation alone.
        val minimumWidth = 48f / retryDetailScale
        val maximumZoom = 6f * retryDetailScale
        val boxes = first.filter { it.label == 0 }
        val glyphs = first.filter { it.label != 0 }
        if (boxes.isEmpty()) return recoverCloseup(glyphs.sortedBy { it.x }, detect)

        // NMS returns descending confidence; only eligible retries spend budget.
        var remaining = MAX_ZOOMS_PER_FRAME
        return readKept(first, true).mapNotNull { original ->
            val plate = original.box
            val fallback = original.takeIf { keepUnreadable || it.text.isNotEmpty() }
            if (remaining == 0 || original.valid || plate.w !in minimumWidth..240f || plate.w / plate.h !in 2f..8f) {
                return@mapNotNull fallback
            }
            val local = glyphs.filter(plate::contains)
            if (local.size > 8 || local.any { glyphForClass(it.label) == null } ||
                (local.isNotEmpty() && original.text.isEmpty())) return@mapNotNull fallback

            val neighbors = boxes.filter { it !== plate && it.intersects(plate) }
            val view = RetryView(plate.x, plate.y, (400f / plate.w).coerceAtMost(maximumZoom), plate, neighbors)
            remaining--
            val second = detect(view).map(view::toFirst)
            if (second.any { it.label == 0 && plate.intersects(it) && !it.overlaps(plate) }) {
                return@mapNotNull fallback
            }
            val row = second.filter { it.label != 0 && plate.contains(it) }
            if (row.size != 8 || row.any { c -> boxes.any { it !== plate && it.intersects(c) } }) {
                return@mapNotNull fallback
            }
            readKept(row + plate, false).singleOrNull()?.takeIf { it.valid } ?: fallback
        }
    }

    private fun recoverCloseup(glyphs: List<Hit>, detect: (RetryView) -> List<Hit>): List<Reading> {
        // A complete row is visible, but not the enclosing plate.
        if (glyphs.size != 8 || glyphs[2].label !in 11..labels.length ||
            glyphs.filterIndexed { i, _ -> i != 2 }.any { it.label !in 1..10 }) return emptyList()
        val span = glyphs.last().x - glyphs.first().x
        val top = glyphs.minOf { it.y }
        val bottom = glyphs.maxOf { it.y }
        if (span < 100f || bottom - top > span * .15f ||
            glyphs.zipWithNext().any { (a, b) -> b.x - a.x !in span * .05f..span * .26f }) return emptyList()
        val view = RetryView((glyphs.first().x + glyphs.last().x) / 2, (top + bottom) / 2, 72f / span)
        val box = detect(view).singleOrNull { it.label == 0 }?.let(view::toFirst) ?: return emptyList()
        if (box.w / box.h !in 2f..8f || box.w > span * 1.65f || !glyphs.all(box::contains)) return emptyList()
        return readKept(glyphs + box, false).filter { it.valid }
    }

    private fun readKept(kept: List<Hit>, keepUnreadable: Boolean): List<Reading> {
        val plates = kept.filter { it.label == 0 }
        return plates.mapNotNull { plate ->
            val chars = kept.filter { it.label != 0 && plate.contains(it) }.sortedBy { it.x }
            val competingGlyphs = chars.size <= 12 && chars.indices.any { i ->
                (i + 1 until chars.size).any { j ->
                    chars[i].label != chars[j].label && chars[i].sharesGlyphSlot(chars[j])
                }
            }
            if (chars.isEmpty() || chars.size > 12 || competingGlyphs ||
                chars.any { c -> rawTokenForClass(c.label) == null ||
                    plates.any { it !== plate && it.intersects(c) } }) {
                // A video can have a real box with no safe OCR. Save the location for manual review.
                return@mapNotNull if (keepUnreadable) Reading(plate, "", plate.score, false) else null
            }
            val text = chars.joinToString("") { checkNotNull(rawTokenForClass(it.label)) }
            val score = min(plate.score, chars.minOf { it.score })
            val parsed = parser.parse(OcrResult(text, null, confidence = score))
            Reading(plate, text, score, parsed.validation == PlateValidation.VALID)
        }
    }
}
