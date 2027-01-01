package com.example.iranplatereader.app.media

/** Lives inside one uniquely associated IoU group. A vote may corroborate an
 * observed string, never synthesize an identifier or realign missing glyphs. */
internal class FrameVote {
    private val samples = ArrayDeque<Pair<Reading, Double>>()

    fun add(reading: Reading, quality: Double) {
        if (reading.text.length != 8 || reading.confidence !in .35f..1f) return
        samples.addLast(reading to quality)
        if (samples.size > 15) samples.removeFirst()
    }

    fun confidence(selected: String): Double? {
        val best = samples.sortedByDescending { it.second }.take(10).map { it.first }
        if (best.size < 5 || selected.length != 8 || best.none { it.valid && it.text == selected }) return null
        return selected.indices.minOf { slot ->
            val votes = best.filter { it.text[slot] == selected[slot] }
            if (votes.size < .75 * best.size) return null
            votes.sumOf { it.confidence.toDouble() } / best.size
        }
    }
}
