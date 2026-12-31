package com.example.iranplatereader.app.media

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuardsTest {
    private fun manifestText() = File("src/main/AndroidManifest.xml").readText()
    private fun appSources() =
        File("src/main").walkTopDown().filter { it.extension == "kt" }.map { it.readText() }.joinToString("\n")

    @Test fun manifestDeclaresNoLocationOrInternetAndBackupIsDisabled() {
        val manifest = manifestText()
        assertFalse("location permission must not be requested", manifest.contains("ACCESS_FINE_LOCATION"))
        assertFalse("background location permission must not be requested", manifest.contains("ACCESS_BACKGROUND_LOCATION"))
        assertFalse("coarse location permission must not be requested", manifest.contains("ACCESS_COARSE_LOCATION"))
        assertFalse("internet permission must not be declared (no network camera/upload)", manifest.contains("INTERNET"))
        assertTrue("backups disabled for private model storage", manifest.contains("android:allowBackup=\"false\""))
    }

    @Test fun sourceHasNoLocationTrackingOrNetworkCamera() {
        val sources = appSources()
        assertFalse("no location fix requests", sources.contains("requestLocationUpdates"))
        assertFalse("no last-known location reads", sources.contains("getLastKnownLocation"))
        assertFalse("no location result handling", sources.contains("LocationResult"))
        assertFalse("no fused location client", sources.contains("FusedLocationProviderClient"))
        assertFalse("no RTSP/RTMP network camera", sources.contains("rtsp://"))
        assertFalse("no RTMP network camera", sources.contains("rtmp://"))
        assertFalse("no ONVIF camera", sources.contains("onvif"))
        assertFalse("no ONVIF camera", sources.contains("ONVIF"))
    }

    @Test fun reviewDecisionRequiresExplicitHumanApproval() {
        val repo = File("src/main/java/com/example/iranplatereader/app/ui/batch/RoomBatchRepository.kt").readText()
        assertTrue("decide requires an explicit approved flag",
            repo.contains("private suspend fun decideInternal(entryId: String, approved: Boolean, expected: ReviewRecord?)"))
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
}
