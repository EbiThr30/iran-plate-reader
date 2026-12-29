package com.example.iranplatereader.app.media

import android.media.MediaCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class DecoderOutputTest {
    @Test fun formatChangeIsProgressButNotAReleasableBuffer() {
        assertEquals(DecoderOutput.FORMAT_CHANGED, decoderOutput(MediaCodec.INFO_OUTPUT_FORMAT_CHANGED))
        assertEquals(DecoderOutput.BUFFER, decoderOutput(0))
        assertEquals(DecoderOutput.BUFFER, decoderOutput(4))
        assertEquals(DecoderOutput.RETRY, decoderOutput(MediaCodec.INFO_TRY_AGAIN_LATER))
        assertEquals(DecoderOutput.RETRY, decoderOutput(-99))
    }
}
