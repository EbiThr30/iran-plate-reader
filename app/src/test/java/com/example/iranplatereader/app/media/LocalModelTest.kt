package com.example.iranplatereader.app.media

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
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

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun bothOwnerAssetLayoutsUseRelativePathsAndPreferTheCanonicalFile() {
        val owner = "iran_lpr_yolov8_640.onnx"
        assertNull(LocalModel.ownerAssetPath { emptyList() })
        assertEquals(owner, LocalModel.ownerAssetPath { if (it.isEmpty()) listOf(owner) else emptyList() })
        assertEquals("lpi-model/iran-640.onnx", LocalModel.ownerAssetPath {
            if (it.isEmpty()) listOf(owner) else listOf("iran-640.onnx")
        })
        assertEquals(listOf("lpi-model/iran-640.onnx", owner), LocalModel.ownerAssetPaths {
            if (it.isEmpty()) listOf(owner) else listOf("iran-640.onnx")
        })
    }

    @Test fun runtimeRequiresAnActualProbeAndReportsNativeFailures() {
        for (state in listOf(LocalModelStatus.LOCAL_HASH_MATCH, LocalModelStatus.BUNDLED_UNVERIFIED)) {
            var calls = 0
            assertEquals(LocalModelStatus.RUNTIME_VERIFIED, LocalModel.probeStatus(state) { calls++ })
            assertEquals(1, calls)
            assertEquals(LocalModelStatus.RUNTIME_FAILED, LocalModel.probeStatus(state) { error("probe failed") })
            assertEquals(LocalModelStatus.RUNTIME_FAILED, LocalModel.probeStatus(state) { throw UnsatisfiedLinkError() })
            assertThrows(java.util.concurrent.CancellationException::class.java) {
                LocalModel.probeStatus(state) { throw java.util.concurrent.CancellationException() }
            }
        }
    }

    @Test fun missingAndInvalidCandidatesNeverRunInference() {
        assertEquals(LocalModelStatus.ABSENT, LocalModel.checkRuntime(context))
        modelFile.writeText("not a model")
        assertEquals(LocalModelStatus.LOCAL_INVALID, LocalModel.checkRuntime(context))
        assertEquals("not a model", modelFile.readText())
        for (state in listOf(LocalModelStatus.ABSENT, LocalModelStatus.LOCAL_INVALID)) {
            assertEquals(state, LocalModel.probeStatus(state) { fail("must not probe") })
        }
    }

    @Test fun pinnedDigestIs64LowerHex() {
        assertEquals(64, LocalModel.DIGEST.length)
        assertTrue(LocalModel.DIGEST.all { c -> (c in '0'..'9') || (c in 'a'..'f') })
    }

    @Test fun activationEnabledInAllBuildsAndAbsentModelReportsClearState() {
        assertTrue(LocalModel.activationAllowed)
        assertFalse(LocalModel.installed(context))
        assertEquals(LocalModelStatus.ABSENT, LocalModel.inspectLocalArtifact(context))
    }

    @Test fun missingModelOpenFailsWithClearMessageAndNoCrash() {
        cleanupModel()
        val error = assertThrows(IllegalArgumentException::class.java) { LocalModel.open(context) }
        assertTrue(error.message.orEmpty().contains("Invalid or missing local model"))
        assertFalse(modelFile.exists())
    }

    @Test fun installRejectsInvalidDigestBeforeReplacingExistingFile() {
        val prior = "opaque-existing-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val before = modelDir.list()?.toSet().orEmpty()
        val synthBytes = "not-the-approved-model".toByteArray()
        val error = assertThrows(IllegalArgumentException::class.java) {
            LocalModel.installStream(context, { ByteArrayInputStream(synthBytes) }, expectedDigest = LocalModel.DIGEST)
        }
        assertTrue(error.message.orEmpty().contains("Invalid local model digest"))
        assertArrayEquals(prior, modelFile.readBytes())
        assertEquals(before, modelDir.list()?.toSet().orEmpty())
    }

    @Test fun blankFrameProbeFailureRejectsAndPreservesExistingFile() {
        val prior = "opaque-existing-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val before = modelDir.list()?.toSet().orEmpty()
        val synthBytes = "test-model-bytes".toByteArray()
        val synthDigest = sha256Hex(synthBytes)
        val error = assertThrows(IllegalStateException::class.java) {
            LocalModel.installStream(
                context,
                { ByteArrayInputStream(synthBytes) },
                { throw IllegalStateException("blank frame probe failed") },
                expectedDigest = synthDigest,
            )
        }
        assertTrue(error.message.orEmpty().contains("blank frame probe failed"))
        assertArrayEquals(prior, modelFile.readBytes())
        assertEquals(before, modelDir.list()?.toSet().orEmpty())
    }

    @Test fun nonFiniteBlankOutputFailsRuntimeStatusAndPreservesPreviousModel() {
        val malformed = Array(MODEL_OUTPUT_ROWS) { FloatArray(MODEL_OUTPUT_ANCHORS) }
        malformed[0][8399] = Float.POSITIVE_INFINITY
        val probe = { verifyBlankModelOutput(malformed) }
        assertEquals(LocalModelStatus.RUNTIME_FAILED,
            LocalModel.probeStatus(LocalModelStatus.LOCAL_HASH_MATCH, probe))
        val prior = "opaque-existing-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val synthBytes = "test-model-bytes".toByteArray()
        val before = modelDir.list()?.toSet().orEmpty()
        assertThrows(IllegalStateException::class.java) {
            LocalModel.installStream(context, { ByteArrayInputStream(synthBytes) },
                { probe() }, sha256Hex(synthBytes))
        }
        assertArrayEquals(prior, modelFile.readBytes())
        assertEquals(before, modelDir.list()?.toSet().orEmpty())
    }

    @Test fun validDigestSwapsInFileAndClearsPrior() {
        val prior = "opaque-existing-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val synthBytes = "test-model-bytes".toByteArray()
        val synthDigest = sha256Hex(synthBytes)
        LocalModel.installStream(
            context,
            { ByteArrayInputStream(synthBytes) },
            { }, expectedDigest = synthDigest,
        )
        assertArrayEquals(synthBytes, modelFile.readBytes())
    }

    @Test fun invalidFirstBundledBytesCannotMaskSecondExactCandidate() {
        val prior = "opaque-existing-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val good = "synthetic-exact-candidate".toByteArray()
        val expected = sha256Hex(good)
        val paths = listOf("canonical", "legacy")
        val attempted = mutableListOf<String>()
        var probes = 0
        val result = LocalModel.probeStatus(modelArtifactStatus(true, false, true)) {
            installBundledModelCandidates(paths) { path ->
                attempted += path
                val bytes = if (path == "legacy") good else "wrong bytes".toByteArray()
                LocalModel.installStream(context, { ByteArrayInputStream(bytes) }, { candidate ->
                    probes++
                    assertArrayEquals(good, candidate.readBytes())
                    assertArrayEquals(prior, modelFile.readBytes()) // old file stays until probe succeeds
                    verifyBlankModelOutput(Array(MODEL_OUTPUT_ROWS) { FloatArray(MODEL_OUTPUT_ANCHORS) })
                }, expected)
            }
        }
        assertEquals(LocalModelStatus.RUNTIME_VERIFIED, result)
        assertEquals(paths, attempted)
        assertEquals(1, probes)
        assertArrayEquals(good, modelFile.readBytes())
        assertFalse(modelDir.list().orEmpty().any { it.endsWith(".tmp") })
    }

    @Test fun invalidBundledCandidatesNeverProbeOrReplacePriorArtifact() {
        val prior = "opaque-existing-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val good = "synthetic-exact-candidate".toByteArray()
        val expected = sha256Hex(good)
        var attempts = 0
        val result = LocalModel.probeStatus(modelArtifactStatus(true, false, true)) {
            installBundledModelCandidates(listOf("canonical", "legacy")) {
                attempts++
                LocalModel.installStream(context, { ByteArrayInputStream("wrong bytes".toByteArray()) },
                    { fail("wrong digest must never reach runtime probe") }, expected)
            }
        }
        assertEquals(LocalModelStatus.LOCAL_INVALID, result)
        assertEquals(2, attempts)
        assertArrayEquals(prior, modelFile.readBytes())
        assertFalse(modelDir.list().orEmpty().any { it.endsWith(".tmp") })
    }

    @Test fun validBytesWithRuntimeFailureDoNotFallThroughOrReplacePriorFile() {
        val prior = "opaque-existing-placeholder".toByteArray()
        modelFile.writeBytes(prior)
        val good = "synthetic-exact-candidate".toByteArray()
        val expected = sha256Hex(good)
        val attempted = mutableListOf<String>()
        val result = LocalModel.probeStatus(modelArtifactStatus(true, false, true)) {
            installBundledModelCandidates(listOf("canonical", "legacy")) { path ->
                attempted += path
                LocalModel.installStream(context, { ByteArrayInputStream(good) }, {
                    throw IllegalStateException("synthetic runtime probe failure")
                }, expected)
            }
        }
        assertEquals(LocalModelStatus.RUNTIME_FAILED, result)
        assertEquals(listOf("canonical"), attempted)
        assertArrayEquals(prior, modelFile.readBytes())
        assertFalse(modelDir.list().orEmpty().any { it.endsWith(".tmp") })
    }

    @Test fun gateEnabledReportsAbsentOrInvalidWithoutPendingStates() {
        cleanupModel()
        assertFalse(LocalModel.installed(context))
        assertEquals(LocalModelStatus.ABSENT, LocalModel.inspectLocalArtifact(context))
        modelFile.writeBytes("garbage".toByteArray())
        assertEquals(LocalModelStatus.LOCAL_INVALID, LocalModel.inspectLocalArtifact(context))
        // installs are presence-based; the SHA check rejects the file at open/install time.
        assertTrue(LocalModel.installed(context))
        val openError = assertThrows(IllegalArgumentException::class.java) { LocalModel.open(context) }
        assertTrue(openError.message.orEmpty().contains("Invalid or missing local model"))
    }
}
