package com.example.iranplatereader.app.media

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.After
import org.junit.Assert.*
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
    @After fun cleanupModel() { modelFile.delete() }

    @Test fun pinnedDigestIs64LowerHex() {
        assertEquals(64, LocalModel.DIGEST.length)
        assertTrue(LocalModel.DIGEST.all { c -> (c in '0'..'9') || (c in 'a'..'f') })
    }

    @Test fun activationAllowedIsOwnerEnabled() {
        assertTrue(LocalModel.activationAllowed)
    }

    @Test fun requireActivationAllowedDoesNotBlockUnderOwnerEnablement() {
        LocalModel.requireActivationAllowed()
        assertTrue(LocalModel.activationAllowed)
    }

    @Test fun inspectReportsAbsentWhenNoModelInstalled() {
        cleanupModel()
        assertEquals(LocalModelStatus.ABSENT, LocalModel.inspectLocalArtifact(context))
        assertFalse(LocalModel.installed(context))
    }

    @Test fun inspectReportsLocalInvalidWhenDigestMismatch() {
        cleanupModel()
        modelFile.writeBytes("not-a-model".toByteArray())
        assertEquals(LocalModelStatus.LOCAL_INVALID, LocalModel.inspectLocalArtifact(context))
        assertFalse(LocalModel.installed(context))
    }

    @Test fun inspectIsDigestOnlyAndNeverOpensEngine() {
        cleanupModel()
        modelFile.writeBytes("garbage-bytes".toByteArray())
        assertEquals(LocalModelStatus.LOCAL_INVALID, LocalModel.inspectLocalArtifact(context))
    }

    @Test fun installRejectsUnresolvableUriBeforeHashAndProbe() {
        cleanupModel()
        assertThrows(IllegalArgumentException::class.java) {
            LocalModel.install(context, Uri.parse("content://no-such-provider/opaque"))
        }
        assertFalse(modelFile.exists())
    }

    @Test fun writePinnedModelRejectsDigestMismatchWithoutTouchingExistingFile() {
        val prior = "previous-installed-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val temp = File.createTempFile("staging-test-", ".tmp", modelDir)
        try {
            assertThrows(IllegalArgumentException::class.java) {
                ByteArray(100).inputStream().use { writePinnedModel(it, temp, LocalModel.DIGEST) }
            }
            assertArrayEquals(prior, modelFile.readBytes())
            assertFalse(temp.exists())
        } finally { temp.delete() }
    }

    @Test fun byteStagingStillRejectsOversizeWithoutTouchingExistingFile() {
        val prior = "opaque-unactivated-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val temp = File.createTempFile("staging-test-", ".tmp", modelDir)
        try {
            assertThrows(IllegalArgumentException::class.java) {
                ByteArray(16_000_001).inputStream().use { writePinnedModel(it, temp, LocalModel.DIGEST) }
            }
            assertArrayEquals(prior, modelFile.readBytes())
        } finally { temp.delete() }
    }
}
