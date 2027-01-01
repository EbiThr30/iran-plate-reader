package com.example.iranplatereader.app.media

import kotlin.math.*

/** Ephemeral, bounded grayscale view; never part of evidence or a saved checkpoint. */
internal class MotionFrame(
    val width: Int, val height: Int, val referenceWidth: Int, val referenceHeight: Int,
    internal val gray: IntArray,
) {
    init { require(width in 1..320 && height in 1..320 && gray.size == width * height &&
        referenceWidth in width..640 && referenceHeight in height..640) }
    val sx = width.toFloat() / referenceWidth
    val sy = height.toFloat() / referenceHeight
    fun sameGeometry(other: MotionFrame) = width == other.width && height == other.height &&
        referenceWidth == other.referenceWidth && referenceHeight == other.referenceHeight

    companion object {
        fun fromArgb(width: Int, height: Int, argb: IntArray): MotionFrame {
            require(width in 1..640 && height in 1..640 && argb.size == width * height)
            val (w, h) = previewSize(width, height, 320)
            val gray = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                val left = x * width / w; val right = (x + 1) * width / w
                val top = y * height / h; val bottom = (y + 1) * height / h
                var sum = 0
                for (sy in top until bottom) for (sx in left until right) {
                    val p = argb[sy * width + sx]
                    sum += (77 * (p shr 16 and 255) + 150 * (p shr 8 and 255) + 29 * (p and 255)) ushr 8
                }
                gray[y * w + x] = sum / ((right - left) * (bottom - top))
            }
            return MotionFrame(w, h, width, height, gray)
        }
    }
}

private data class Patch(val x: Int, val y: Int, val rx: Int, val ry: Int) {
    fun moved(dx: Int, dy: Int) = copy(x = x + dx, y = y + dy)
    fun fits(frame: MotionFrame) = x - rx >= 0 && x + rx < frame.width && y - ry >= 0 && y + ry < frame.height
}

private class Template(frame: MotionFrame, val patch: Patch, step: Int) {
    private val width = frame.width
    private val offsets: IntArray
    private val samples: IntArray
    private val sum: Long
    private val energy: Double
    init {
        val n = (2 * patch.rx / step + 1) * (2 * patch.ry / step + 1)
        offsets = IntArray(n); samples = IntArray(n)
        var k = 0; var s = 0L; var sq = 0L
        for (dy in -patch.ry..patch.ry step step) for (dx in -patch.rx..patch.rx step step) {
            val offset = dy * width + dx
            val v = frame.gray[patch.y * width + patch.x + offset]
            offsets[k] = offset; samples[k++] = v
            s += v; sq += v.toLong() * v
        }
        sum = s
        energy = (n.toLong() * sq - s * s).toDouble()
    }
    // Reject low-contrast or featureless patches; a uniform background cannot track a plate.
    val textured get() = energy >= 100.0 * samples.size * samples.size

    fun score(target: MotionFrame, dx: Int, dy: Int): Double {
        if (!textured || !patch.moved(dx, dy).fits(target)) return -2.0
        val center = (patch.y + dy) * target.width + patch.x + dx
        var s = 0L; var sq = 0L; var cross = 0L
        for (i in offsets.indices) {
            val v = target.gray[center + offsets[i]]
            s += v; sq += v.toLong() * v; cross += v.toLong() * samples[i]
        }
        val n = samples.size.toLong()
        val targetEnergy = (n * sq - s * s).toDouble()
        if (targetEnergy < 100.0 * n * n) return -2.0
        return (n * cross - s * sum).toDouble() / sqrt(energy * targetEnergy)
    }
}

private data class Peak(val dx: Int, val dy: Int, val value: Double)
private data class Shift(val ix: Int, val iy: Int, val x: Float, val y: Float)
private const val SEARCH = 20 // +/-40 reference pixels at 640, bounded per sampled frame.
private const val GRID = 2 * SEARCH + 1
// Nearby horizontal shoulders belong to the same broad plate-shaped peak.
// A separate reply 6px away horizontally (12 reference pixels) or 3px vertically
// is still a competitor; do not pretend adjacent samples are distinct objects.
private fun samePeak(dx: Int, dy: Int, peak: Peak) = abs(dx - peak.dx) <= 5 && abs(dy - peak.dy) <= 2

/** Coarse subsampled template searches the entire bounded window. Refine both the
 * winning peak and its strongest spatially distinct rival at full patch resolution.
 * Do not use a peak touching the search boundary, or an ambiguous repeated pattern. */
private fun match(frame: MotionFrame, other: MotionFrame, patch: Patch): Shift? {
    if (!patch.fits(frame) || !patch.fits(other)) return null
    val coarse = Template(frame, patch, 2)
    val values = DoubleArray(GRID * GRID) { -2.0 }
    var best = Peak(0, 0, -2.0)
    for (dy in -SEARCH..SEARCH) for (dx in -SEARCH..SEARCH) {
        val score = coarse.score(other, dx, dy)
        values[(dy + SEARCH) * GRID + dx + SEARCH] = score
        if (score > best.value) best = Peak(dx, dy, score)
    }
    if (best.value < .88 || abs(best.dx) >= SEARCH - 1 || abs(best.dy) >= SEARCH - 1) return null
    var rival = Peak(0, 0, -2.0)
    for (dy in -SEARCH..SEARCH) for (dx in -SEARCH..SEARCH) {
        if (samePeak(dx, dy, best)) continue
        val score = values[(dy + SEARCH) * GRID + dx + SEARCH]
        if (score > rival.value) rival = Peak(dx, dy, score)
    }
    if (best.value - rival.value < .045) return null
    val full = Template(frame, patch, 1)
    fun refine(peak: Peak, radius: Int, outside: Peak? = null): Peak {
        var found = Peak(peak.dx, peak.dy, -2.0)
        for (dy in max(-SEARCH, peak.dy - radius)..min(SEARCH, peak.dy + radius))
            for (dx in max(-SEARCH, peak.dx - radius)..min(SEARCH, peak.dx + radius)) {
                if (outside != null && samePeak(dx, dy, outside)) continue
                val score = full.score(other, dx, dy)
                if (score > found.value) found = Peak(dx, dy, score)
            }
        return found
    }
    best = refine(best, 2)
    if (best.value < .90 || abs(best.dx) >= SEARCH - 1 || abs(best.dy) >= SEARCH - 1) return null
    rival = refine(rival, 2, best)
    if (best.value - rival.value < .045) return null
    fun subpixel(lo: Double, center: Double, hi: Double): Float {
        if (lo < 0 || hi < 0) return 0f
        val curvature = lo - 2 * center + hi
        return if (curvature >= -1e-8) 0f else (.5 * (lo - hi) / curvature).toFloat().coerceIn(-.5f, .5f)
    }
    val fx = subpixel(full.score(other, best.dx - 1, best.dy), best.value, full.score(other, best.dx + 1, best.dy))
    val fy = subpixel(full.score(other, best.dx, best.dy - 1), best.value, full.score(other, best.dx, best.dy + 1))
    return Shift(best.dx, best.dy, best.dx + fx, best.dy + fy)
}

private fun MotionFrame.context(box: Hit) = Patch((box.x * sx).roundToInt(),
    ((box.y - .8f * box.w) * sy).roundToInt(), (box.w * sx * 1.6f).roundToInt().coerceIn(8, 24),
    (box.w * sy * 1.2f).roundToInt().coerceIn(6, 18))

/** Support must come from the plate neighborhood AND several textured context quadrants,
 * not merely a panoramic background. Never infer identity from blank OCR. */
private fun agrees(frame: MotionFrame, other: MotionFrame, box: Hit, dx: Int, dy: Int, anchor: Boolean): Boolean {
    val context = frame.context(box)
    if (!context.fits(frame) || !context.moved(dx, dy).fits(other)) return false
    if (Template(frame, context, 1).score(other, dx, dy) < if (anchor) .78 else .90) return false
    val plate = Patch((box.x * frame.sx).roundToInt(), (box.y * frame.sy).roundToInt(),
        (box.w * frame.sx * .65f).roundToInt().coerceIn(3, 12),
        (box.h * frame.sy * .8f).roundToInt().coerceIn(3, 8))
    if (!plate.fits(frame) || Template(frame, plate, 1).score(other, dx, dy) < if (anchor) .65 else .72) return false
    var support = 0
    val rx = context.rx / 2; val ry = context.ry / 2
    for (x in listOf(-rx, rx)) for (y in listOf(-ry, ry)) {
        val part = Patch(context.x + x, context.y + y, rx, ry)
        val template = Template(frame, part, 1)
        if (template.textured) {
            val score = template.score(other, dx, dy)
            if (score < if (anchor) .55 else .72) return false
            if (score >= if (anchor) .68 else .82) support++
        }
    }
    return support >= 3
}

/** Only short, continuous VIDEO samples and at most four concurrent active tracks.
 * If evidence is weak or any track is uncertain in a multi-track scene, suppress the
 * motion aid entirely. Ordinary geometric and conflicting-text gates remain in PlateSession. */
internal class VideoMotionAid {
    private data class Trace(val box: Hit, val anchorFrame: MotionFrame, val anchorBox: Hit, val seen: Long)
    private var previous: MotionFrame? = null
    private var lastTicks: Long? = null
    private val traces = mutableMapOf<String, Trace>()

    fun advance(current: MotionFrame, ticks: Long, active: Set<String>): Map<String, Hit> {
        val prior = previous
        val earlier = lastTicks
        previous = current; lastTicks = ticks
        traces.keys.retainAll(active)
        if (prior == null || earlier == null || ticks <= earlier || ticks - earlier > 500_000L ||
            !prior.sameGeometry(current) || active.size > 4) {
            traces.clear()
            return emptyMap()
        }
        val predictions = mutableMapOf<String, Hit>()
        for ((key, trace) in traces.toMap()) {
            fun predict(): Hit? {
                if (ticks - trace.seen !in 1..1_500_000L || trace.box.w <= 0 || trace.box.h <= 0) return null
                val patch = prior.context(trace.box)
                val forward = match(prior, current, patch) ?: return null
                val reverse = match(current, prior, patch.moved(forward.ix, forward.iy)) ?: return null
                if (abs(forward.ix + reverse.ix) > 1 || abs(forward.iy + reverse.iy) > 1) return null
                if (!agrees(prior, current, trace.box, forward.ix, forward.iy, false)) return null
                val predicted = trace.box.copy(x = trace.box.x + forward.x / current.sx,
                    y = trace.box.y + forward.y / current.sy)
                // Recheck the last *observed* appearance to prevent chaining drift through missing detections.
                if (!agrees(trace.anchorFrame, current, trace.anchorBox,
                        ((predicted.x - trace.anchorBox.x) * current.sx).roundToInt(),
                        ((predicted.y - trace.anchorBox.y) * current.sy).roundToInt(), true)) return null
                return predicted
            }
            val prediction = predict()
            if (prediction == null) traces.remove(key)
            else { traces[key] = trace.copy(box = prediction); predictions[key] = prediction }
        }
        // Missing visual evidence for one of several possible identities is ambiguous.
        if (active.size > 1 && predictions.keys != active) return emptyMap()
        return predictions
    }

    fun reset() {
        traces.clear(); previous = null; lastTicks = null
    }

    fun observed(current: MotionFrame, ticks: Long, active: Set<String>, seen: Map<String, Hit>) {
        traces.keys.retainAll(active)
        if (active.size > 4 || lastTicks != ticks || previous !== current) { traces.clear(); return }
        for ((key, box) in seen) if (key in active) traces[key] = Trace(box, current, box, ticks)
    }
}
