package com.example.iranplatereader.app.media

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.nio.FloatBuffer
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the packaged JNI runtime on a disposable emulator. No learned weights or camera. */
@RunWith(AndroidJUnit4::class)
class OnnxNativeSmokeTest {
    @Test fun executesFloatNegationThroughAndroidJni() {
        // ONNX IR 8, opset 13: graph jni(float[1] x) -> float[1] y = Neg(x), no initializers.
        val graph = Base64.getDecoder().decode(
            "CAg6NAoLCgF4EgF5IgNOZWcSA2puaVoPCgF4EgoKCAgBEgQKAggBYg8KAXkSCgoICAESBAoCCAFCBAoAEA0="
        )
        val env = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            env.createSession(graph, options).use { session ->
                OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(.625f)), longArrayOf(1)).use { input ->
                    session.run(mapOf("x" to input)).use { result ->
                        assertEquals(-.625f, (result[0].value as FloatArray).single(), 0f)
                    }
                }
            }
        }
    }
}
