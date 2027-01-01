package com.example.iranplatereader.app.media

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardsTest {
    private val weightExtensions = setOf("onnx", "pt", "pth", "tflite", "h5", "pb", "ort", "safetensors", "ckpt", "torchscript")

    private fun appSources(): String =
        File("src/main").walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java") }
            .joinToString("\n") { it.readText() }

    private fun repoRoot(): File = File("..").canonicalFile.also {
        check(it.resolve("settings.gradle.kts").isFile && it.resolve("app").canonicalFile == File(".").canonicalFile)
    }

    private fun filesWithExtensions(root: File, extensions: Set<String>): List<File> =
        if (root.exists()) root.walkTopDown().filter { it.isFile && it.extension.lowercase() in extensions }.toList() else emptyList()

    @Test
    fun manifestDeclaresNoNetworkOrLocationAndDisablesBackup() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse("fine location permission must not be requested", manifest.contains("ACCESS_FINE_LOCATION"))
        assertFalse("background location permission must not be requested", manifest.contains("ACCESS_BACKGROUND_LOCATION"))
        assertFalse("coarse location permission must not be requested", manifest.contains("ACCESS_COARSE_LOCATION"))
        assertFalse("internet permission must not be declared", manifest.contains("INTERNET"))
        assertTrue("backups disabled for private model storage", manifest.contains("android:allowBackup=\"false\""))
        assertEquals("only the launcher activity may be exported", 1, Regex("android:exported=\"true\"").findAll(manifest).count())
        assertTrue("exported component is the launcher activity", manifest.contains("android:name=\"com.example.iranplatereader.app.MainActivity\""))
    }

    @Test
    fun sourceHasNoLocationTrackingOrNetworkCamera() {
        val sources = appSources()
        assertFalse("no location fix requests", sources.contains("requestLocationUpdates"))
        assertFalse("no last-known location reads", sources.contains("getLastKnownLocation"))
        assertFalse("no location result handling", sources.contains("LocationResult"))
        assertFalse("no fused location client", sources.contains("FusedLocationProviderClient"))
        assertFalse("no RTSP network camera", sources.contains("rtsp://"))
        assertFalse("no RTMP network camera", sources.contains("rtmp://"))
        assertFalse("no ONVIF camera", sources.contains("onvif"))
        assertFalse("no ONVIF camera", sources.contains("ONVIF"))
        assertFalse("no HTTP client", Regex("HttpURLConnection|OKHttp|Retrofit|WebSocket").containsMatchIn(sources))
        assertFalse("no raw socket", Regex("java\\.net\\.Socket|java\\.net\\.http").containsMatchIn(sources))
    }

    @Test
    fun modelPinIsStableAndRepositoryHasNoWeightsOrDatasets() {
        val localModel = File("src/main/java/com/example/iranplatereader/app/media/LocalModel.kt").readText()
        val buildGradle = File("build.gradle.kts").readText()
        val pin = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd"
        assertTrue("DIGEST pin", localModel.contains("val DIGEST = \"$pin\""))
        assertTrue("owner activation flag", localModel.contains("private const val MODEL_RIGHTS_REVIEWED = true"))
        assertTrue("activation no longer DEBUG-only", localModel.contains("get() = MODEL_RIGHTS_REVIEWED"))
        assertTrue("Gradle owner gate", buildGradle.contains("val modelRightsReviewed = true"))
        assertTrue("Gradle SHA pin", buildGradle.contains(pin))
        assertFalse(
            "debug asset staging removed",
            buildGradle.contains("stageApprovedDebugModel") || buildGradle.contains("debugModelAssets") ||
                buildGradle.contains("sourceSets.getByName(\"debug\").assets.srcDir"),
        )
        val weights = filesWithExtensions(repoRoot(), weightExtensions)
            .filter {
                !it.path.contains("${File.separator}build${File.separator}") &&
                    !it.path.contains("${File.separator}.git${File.separator}") &&
                    !it.path.contains("${File.separator}.gradle${File.separator}")
            }
        assertTrue("no model weights in repo: $weights", weights.isEmpty())
        // A new test/private source set must never bypass the ordinary repository guard,
        // even if an asset is hidden under a directory named build.
        val unexpectedAssets = filesWithExtensions(File("src"), weightExtensions)
        assertTrue("no model assets: $unexpectedAssets", unexpectedAssets.isEmpty())
        val modelAssets = repoRoot().resolve("model-assets")
        assertTrue("model-assets directory missing from repository", modelAssets.isDirectory)
        if (modelAssets.exists()) {
            val labels = modelAssets.resolve("labels/data.yaml")
            val unexpected = modelAssets.walkTopDown().filter {
                it.isFile && it.name != ".gitkeep" && it.name != "manifest.json" &&
                    it.relativeTo(modelAssets).invariantSeparatorsPath != "labels/data.yaml"
            }.toList()
            assertTrue("unexpected model-assets files: $unexpected", unexpected.isEmpty())
            // Exactly one small, labels-only manifest is allowed; it is not a training
            // dataset or weight asset. Match every class ID to the runtime decoder.
            assertTrue("pinned labels-only manifest", labels.isFile && labels.length() in 1..4096L &&
                !java.nio.file.Files.isSymbolicLink(labels.toPath()))
            val lines = labels.readLines()
            assertTrue("manifest pin", "# SHA-256: $pin" in lines)
            val content = lines.filter { it.isNotBlank() && !it.startsWith("#") }
            assertEquals(listOf("nc: 41", "names:"), content.take(2))
            val expected = (0..40).map { id -> "  $id: \"${IranianYolo.className(id)}\"" }
            assertEquals("no training paths, missing IDs or unrelated labels", expected, content.drop(2))
        }
        val archives = mutableListOf<File>()
        for (dataRoot in listOf(File("../data-collection"), File("../benchmark"))) {
            archives.addAll(filesWithExtensions(dataRoot, setOf("zip", "tar", "gz", "7z")))
        }
        assertTrue("dataset archives in repo: $archives", archives.isEmpty())
    }

    @Test
    fun pelakTestKeepsMainIdentityAndExactOwnerPrivateTaskAllowlist() {
        val script = File("build.gradle.kts").readText()
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue("unchanged production identity", script.contains("applicationId = \"com.example.iranplatereader\""))
        assertFalse("test ID must not replace default", script.contains("applicationId = \"com.example.iranplatereader.pelaktest\""))
        assertTrue("separate test build", script.contains("create(\"pelakTest\")"))
        assertTrue("test application ID suffix", script.contains("applicationIdSuffix = \".pelaktest\""))
        assertTrue("production and test labels resolved separately", script.contains("manifestPlaceholders[\"appLabel\"] = \"Iranian Plate Reader\"") &&
            script.contains("manifestPlaceholders[\"appLabel\"] = \"Pelak Test\"") && manifest.contains("android:label=\"\${appLabel}\""))
        val permitted = Regex("""listOf\("(:app:assemblePrivate[A-Za-z]+)"\)\s*->\s*"([A-Za-z]+)"""")
            .findAll(script).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertEquals("only two explicit single-task private builds", listOf(":app:assemblePrivateDebug" to "privateDebug",
            ":app:assemblePrivatePelakTest" to "privatePelakTest"), permitted)
        assertTrue("all other tasks rejected", script.contains("when (gradle.startParameter.taskNames)") &&
            script.contains("else -> error(\"The private model is permitted only with"))
        assertTrue("no private variant without explicit private input", script.contains("if (privateModelFile != null)"))
        assertTrue("private assets restricted to exact opted-in variant", script.contains("selector().withBuildType(type)"))
        assertTrue("owner-only build safeguards intact", script.contains("check(hostedEnvironmentMarkers.none") &&
            script.contains("!gradle.startParameter.isBuildCacheEnabled") &&
            script.contains("!gradle.startParameter.isConfigurationCacheRequested") &&
            script.contains("gradle.startParameter.isNoBuildScan") &&
            script.contains("!model.toPath().startsWith(rootProject.projectDir.canonicalFile.toPath())"))
    }

    @Test
    fun installedModelUsesPrivateNoBackupStorageWithAtomicReplacement() {
        val source = File("src/main/java/com/example/iranplatereader/app/media/LocalModel.kt").readText()
        assertTrue("private no-backup storage", source.contains("File(context.noBackupFilesDir, BUNDLED_FILE)"))
        assertTrue("temp file in no-backup storage", source.contains("File.createTempFile(\"onnx\", \".tmp\", context.noBackupFilesDir)"))
        assertTrue("atomic replacement", source.contains("StandardCopyOption.ATOMIC_MOVE"))
        assertTrue("replace existing", source.contains("StandardCopyOption.REPLACE_EXISTING"))
        assertFalse("no external storage", source.contains("getExternalFilesDir") || source.contains("getExternalStorageDirectory"))
    }

    @Test
    fun modelPickerHasNoReleaseOrPendingGate() {
        val source = File("src/main/java/com/example/iranplatereader/app/media/ModelPicker.kt").readText()
        assertFalse("no activation early return", Regex("if\\s*\\(\\s*!\\s*LocalModel\\.activationAllowed\\s*\\)").containsMatchIn(source))
        assertFalse("no release build early return", Regex("BuildConfig\\.DEBUG").containsMatchIn(source))
    }

    @Test
    fun reviewDecisionRequiresExplicitHumanApprovalAndNoAutoDecide() {
        val repo = File("src/main/java/com/example/iranplatereader/app/ui/batch/RoomBatchRepository.kt").readText()
        assertTrue("decide requires an explicit approved flag", repo.contains("private suspend fun decideInternal(entryId: String, approved: Boolean, expected: ReviewRecord?)"))
        assertTrue("approval requires plate text", repo.contains("require(!approved || !record.plate.isNullOrBlank())"))
        assertTrue("approval requires violation and address", repo.contains("require(!record.violation.isNullOrBlank() && !record.address.isNullOrBlank())"))
        val screen = File("src/main/java/com/example/iranplatereader/app/ui/batch/RoomBatchScreen.kt").readText()
        assertTrue("manual approval button present", screen.contains("تأیید دستی"))
        assertTrue("manual review panel present", screen.contains("ثبت دستی"))
        for (path in listOf(
            "src/main/java/com/example/iranplatereader/app/media/VideoProcessingViewModel.kt",
            "src/main/java/com/example/iranplatereader/app/media/CameraProcessingViewModel.kt",
            "src/main/java/com/example/iranplatereader/app/media/PipelineFrameProcessor.kt",
        )) {
            val text = File(path).readText()
            assertFalse("$path must not auto-decide records", text.contains("decide("))
        }
    }

    @Test
    fun exportUsesExplicitSelectionNotAllRecords() {
        val source = File("src/main/java/com/example/iranplatereader/app/ui/export/ExportScreen.kt").readText()
        assertTrue("export requires a non-empty selection", source.contains("require(selected.isNotEmpty())"))
        assertTrue("export filters by selected ids", source.contains("records.filter { it.entry.id in selected }"))
        assertTrue("export requires the exact selected snapshot", source.contains("require(records.size == selected.size"))
        assertTrue("export passes the explicit selection", Regex("writeBatch\\(\\s*database\\s*,\\s*owner\\s*,\\s*extension\\s*,\\s*store\\s*,\\s*selected\\s*,\\s*expected").containsMatchIn(source))
    }
}
