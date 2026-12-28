package com.example.iranplatereader.app.media

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext<Context>()
    private val modelDir = context.noBackupFilesDir
    private val modelFile = File(modelDir, "iran-640.onnx")

    private fun writeCandidate(bytes: ByteArray): File {
        val candidate = File(modelDir, "candidate.onnx")
        candidate.writeBytes(bytes)
        return candidate
    }

    private fun cleanupModel() {
        modelFile.delete()
    }

    @Test fun pinnedDigestIs64LowerHex() {
        assertEquals(64, LocalModel.DIGEST.length)
        assertTrue(LocalModel.DIGEST.all { c -> (c in '0'..'9') || (c in 'a'..'f') })
    }

    @Test fun installedIsFalseBeforeModelFileExists() {
        cleanupModel()
        assertFalse(LocalModel.installed(context))
    }

    @Test fun installRejectsWrongDigestAndPreservesPriorModel() {
        cleanupModel()
        val prior = "prior-working-model".toByteArray()
        modelFile.writeBytes(prior)
        assertTrue(LocalModel.installed(context))

        val bad = writeCandidate("some other bytes that are not the model".toByteArray())
        try {
            LocalModel.install(context, Uri.fromFile(bad))
            fail("expected IllegalArgumentException for wrong digest")
        } catch (_: IllegalArgumentException) {
            // expected: rejected before touching the committed model
        }

        assertEquals(prior.contentToString(), modelFile.readBytes().contentToString())
        assertTrue(LocalModel.installed(context))
        cleanupModel()
    }

    @Test fun installRejectsOversizedCandidateAndPreservesPriorModel() {
        cleanupModel()
        val prior = "prior-working-model".toByteArray()
        modelFile.writeBytes(prior)

        val over = ByteArray(16_000_001) { 65 }
        try {
            LocalModel.install(context, Uri.fromFile(writeCandidate(over)))
            fail("expected IllegalArgumentException for oversized candidate")
        } catch (_: IllegalArgumentException) {
            // expected: rejected at the size boundary before the digest check
        }

        assertEquals(prior.contentToString(), modelFile.readBytes().contentToString())
        cleanupModel()
    }
}
