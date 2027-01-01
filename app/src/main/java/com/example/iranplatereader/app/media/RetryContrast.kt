package com.example.iranplatereader.app.media

import kotlin.math.roundToInt

/** Contrast-limited adaptive histogram equalization for a dark, isolated retry only.
 * Four horizontal tiles follow the long axis of a plate. Interpolate between tile
 * centres to avoid a visible seam through a digit. Never mutate source evidence.
 */
internal fun enhanceDarkRetry(pixels: IntArray, side: Int, width: Int, height: Int): Boolean {
    require(width in 4..side && height in 1..side && pixels.size == side * side)
    val left = (side - width) / 2
    val top = (side - height) / 2
    val padding = 0xff727272.toInt()
    val maps = Array(4) { IntArray(256) }
    val counts = IntArray(4)
    var total = 0L
    var low = 255
    var high = 0
    fun luma(p: Int) = (77 * (p shr 16 and 255) + 150 * (p shr 8 and 255) + 29 * (p and 255)) ushr 8
    for (y in top until top + height) for (x in 0 until width) {
        val p = pixels[y * side + left + x]
        if (p == padding) continue
        val v = luma(p)
        val tile = x * 4 / width
        maps[tile][v]++
        counts[tile]++
        total += v
        low = minOf(low, v)
        high = maxOf(high, v)
    }
    if (high - low < 12 || total >= 90L * counts.sum()) return false
    for (tile in maps.indices) {
        val histogram = maps[tile]
        val n = counts[tile]
        if (n < 64) {
            for (i in histogram.indices) histogram[i] = i
            continue
        }
        val cap = maxOf(1, n / 64)
        var excess = 0
        for (i in histogram.indices) {
            excess += (histogram[i] - cap).coerceAtLeast(0)
            histogram[i] = minOf(histogram[i], cap)
        }
        var cdf = 0
        for (i in histogram.indices) {
            cdf += histogram[i]
            histogram[i] = ((cdf + excess * (i + 1) / 256) * 255 / n).coerceIn(0, 255)
        }
    }
    for (x in 0 until width) {
        val tile = ((x + .5f) * 4 / width - .5f).coerceIn(0f, 3f)
        val a = tile.toInt()
        val b = minOf(3, a + 1)
        for (y in top until top + height) {
            val index = y * side + left + x
            val p = pixels[index]
            if (p == padding) continue
            val v = luma(p)
            val mapped = maps[a][v] + (maps[b][v] - maps[a][v]) * (tile - a)
            val delta = (mapped.roundToInt() - v).coerceIn(-16, 48)
            fun channel(shift: Int) = (((p ushr shift and 255) + delta).coerceIn(0, 255) shl shift)
            pixels[index] = (p and 0xff000000.toInt()) or channel(16) or channel(8) or channel(0)
        }
    }
    return true
}
