package com.example.iranplatereader.app.media

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class ModelRuntimeTest {
    @Test fun loadsPinnedModelOnAndroidAndRunsBlankFrame() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val assets = instrumentation.context.assets
        assumeTrue("SKIP: runtime contract asset contract.onnx missing; no model inference executed",
            assets.list("").orEmpty().contains("contract.onnx"))
        val file = File.createTempFile("runtime", ".onnx", instrumentation.targetContext.cacheDir)
        try {
            assets.open("contract.onnx").use { input -> file.outputStream().use { input.copyTo(it) } }
            val hash = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            assertEquals(LocalModel.DIGEST, hash.joinToString("") { "%02x".format(it) })
            Engine(file).use { engine ->
                val blank = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
                try {
                    engine.probeBlank(blank) // exact model-installation probe, checks raw tensor
                } finally { blank.recycle() }
            }
        } finally { file.delete() }
    }
}
