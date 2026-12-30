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

    @Test fun pendingGateReportsAbsenceWithoutActivation() {
        cleanupModel()
        assertFalse(LocalModel.activationAllowed)
        assertFalse(LocalModel.installed(context))
        assertEquals(LocalModelStatus.LICENSE_PENDING_ABSENT, LocalModel.inspectLocalArtifact(context))
    }

    @Test fun pendingGateRejectsInstallBeforeOpeningUriAndPreservesExistingFile() {
        val prior = "opaque-unactivated-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val before = modelDir.list()?.toSet().orEmpty()
        assertFalse(LocalModel.installed(context))
        assertEquals(LocalModelStatus.LICENSE_PENDING_FILE_PRESENT, LocalModel.inspectLocalArtifact(context))
        val error = assertThrows(IllegalStateException::class.java) {
            LocalModel.install(context, Uri.parse("content://invalid-do-not-open/opaque"))
        }
        assertTrue(error.message.orEmpty().contains("rights review pending"))
        assertArrayEquals(prior, modelFile.readBytes())
        assertEquals(before, modelDir.list()?.toSet().orEmpty())
    }

    @Test fun pendingGateRejectsOpenAndDirectEngineBeforeAnyNativeOrFileRead() {
        cleanupModel()
        for (error in listOf(
            assertThrows(IllegalStateException::class.java) { LocalModel.open(context) },
            assertThrows(IllegalStateException::class.java) { Engine(modelFile) },
        )) assertTrue(error.message.orEmpty().contains("rights review pending"))
        assertFalse(modelFile.exists())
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
