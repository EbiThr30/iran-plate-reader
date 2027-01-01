package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class PlatrixTest {
    private val box = Hit(0, .9f, 320f, 320f, 100f, 20f)
    private val example = "00ب00000"

    @Test fun acceptsOnlyExactAssetBytes() {
        val pin = PinnedAsset("fixture", 3, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        assertTrue(pin.snapshot("abc".byteInputStream()).isDirect)
        for (bad in listOf("abd", "ab", "abcd"))
            assertThrows(RejectedModelArtifactException::class.java) { pin.snapshot(bad.byteInputStream()) }
    }

    @Test fun cropUsesSourceGeometryAndDiscardsPadding() {
        val mapped = requireNotNull(originalBox(box, 3840, 2160))
        assertEquals(600f, mapped.w, .001f)
        assertEquals(1080f, mapped.y, .001f)
        assertNull(originalBox(box.copy(y = 20f), 3840, 2160))
    }

    @Test fun onlySupportedGrammar() {
        assertTrue(passenger(example, .9f))
        assertFalse(passenger(example.drop(1), .9f))
        assertFalse(passenger("00000000", .9f))
    }

    @Test fun ctcPreservesSeparatedRepeatsAndAcceptsBlank() {
        fun logits(vararg ids: Int) = Array(ids.size) { i -> FloatArray(33).apply { this[ids[i]] = 20f } }
        assertEquals("", decodeCtc(logits(32,32)).first)
        assertEquals("00", decodeCtc(logits(0,0,32,0)).first)
    }

    @Test fun partialVotesCannotInventText() {
        val vote = FrameVote()
        repeat(4) { vote.add(Reading(box, example, .9f), .8) }
        assertNull(vote.confidence(example))
        vote.add(Reading(box, "00ب0000?", .9f, false), .7)
        assertEquals(.72, requireNotNull(vote.confidence(example)), .001)
        assertNull(vote.confidence("00ب00001"))
    }
}
