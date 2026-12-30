package com.example.iranplatereader.core.fusion

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Pure, bounded sharpness heuristic for a plate crop, in `0.0..1.0` (higher = sharper).
 * Operates on a caller-supplied luminance sample (`0.0..1.0` per pixel, row-major) so it is
 * independent of Android image types and safe for uniform, tiny or over-exposed crops.
 *
 * A fixed-size block-averaged grid makes the score independent of crop dimensions; normalized
 * edge energy is then squashed with `1 - exp(-mean/scale)`, which is always finite and stays
 * in `(0.0, 1.0)`: uniform/over-exposed (no edges) -> 0.0, strong edges -> asymptotically 1.0.
 *
 * This is a heuristic for evidence selection, not a calibrated confidence or model score.
 */
fun plateSharpness(
    luminance: DoubleArray,
    width: Int,
    height: Int,
    sample: Int = 48,
): Double {
    require(width > 0 && height > 0) { "Dimensions must be positive" }
    require(sample > 0) { "Sample size must be positive" }
    if (width < 2 || height < 2) return 0.0

    val n = sample.coerceAtMost(width).coerceAtMost(height).coerceAtLeast(2)
    val grid = DoubleArray(n * n)
    val blockW = width.toDouble() / n
    val blockH = height.toDouble() / n
    for (gy in 0 until n) {
        for (gx in 0 until n) {
            var sum = 0.0
            var count = 0
            val x0 = (gx * blockW).toInt()
            val x1 = ((gx + 1) * blockW).toInt().coerceAtMost(width)
            val y0 = (gy * blockH).toInt()
            val y1 = ((gy + 1) * blockH).toInt().coerceAtMost(height)
            for (y in y0 until y1) {
                val base = y * width
                for (x in x0 until x1) {
                    sum += luminance[base + x]
                    count++
                }
            }
            grid[gy * n + gx] = if (count > 0) sum / count else 0.0
        }
    }

    var energy = 0.0
    for (i in 0 until grid.size) {
        val row = i / n
        val col = i % n
        val gx = if (col < n - 1) abs(grid[i] - grid[i + 1]) else 0.0
        val gy = if (row < n - 1) abs(grid[i] - grid[i + n]) else 0.0
        energy += hypot(gx, gy)
    }
    val mean = energy / grid.size
    return 1.0 - exp(-mean / 0.1)
}
