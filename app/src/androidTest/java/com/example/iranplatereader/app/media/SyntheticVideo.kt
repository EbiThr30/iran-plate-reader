package com.example.iranplatereader.app.media

import android.content.Context
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertTrue

internal fun withSyntheticVideo(assetName: String = "synthetic-video.mp4", block: (Context, Uri) -> Unit) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    val file = File.createTempFile("video-test-", ".mp4", context.cacheDir)
    try {
        instrumentation.context.assets.open(assetName).use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        block(context, Uri.fromFile(file))
    } finally {
        assertTrue("Could not remove temporary test video", file.delete())
    }
}
