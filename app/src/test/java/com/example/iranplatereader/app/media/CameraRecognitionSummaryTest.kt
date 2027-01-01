package com.example.iranplatereader.app.media

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CameraRecognitionSummaryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun recognitionStateIsPoliteWhileCountsAndTimingDoNotChangeItsAnnouncement() {
        val session = mutableStateOf(CameraPreviewStatus())
        compose.setContent {
            MaterialTheme {
                Column { CameraRecognitionSummary(session.value.recognition, session.value.records) }
            }
        }
        val status = compose.onNodeWithTag("camera_recognition_status")
        val count = compose.onNodeWithTag("camera_review_count")
        fun assertStatus(text: String) {
            status.assertTextEquals(text)
            assertEquals(LiveRegionMode.Polite,
                status.fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        }
        status.assertDoesNotExist()
        count.assertDoesNotExist()
        compose.runOnIdle { session.value = session.value.start(modelCandidatePresent = false) }
        assertStatus("مدل محلی در دسترس نیست؛ فقط پیش‌نمایش، بدون تشخیص یا ثبت پلاک.")
        count.assertDoesNotExist()
        compose.runOnIdle { session.value = session.value.stop().start(modelCandidatePresent = true) }
        assertStatus("در انتظار بررسی مدل و دریافت فریم؛ تشخیص هنوز تأیید نشده است.")
        count.assertDoesNotExist()

        val processing = "پردازش مدل محلی؛ موارد ثبت‌شده نیازمند بازبینی هستند."
        compose.runOnIdle {
            val current = session.value
            session.value = current.processed(current.generation, 0, CameraProcessingMetrics(50_000_000L, 5.0))
        }
        assertStatus(processing)
        count.assertTextEquals("موارد ثبت‌شده برای بازبینی در این نوبت: 0")
        assertFalse(count.fetchSemanticsNode().config.contains(SemanticsProperties.LiveRegion))
        // Changing count, metrics and frame timing must not change the live-region message.
        repeat(3) { index ->
            compose.runOnIdle {
                val current = session.value
                session.value = current.frame(current.generation, index.toLong())
                    .processed(current.generation, index + 1, CameraProcessingMetrics(60_000_000L, 4.0))
            }
            assertStatus(processing)
            count.assertTextEquals("موارد ثبت‌شده برای بازبینی در این نوبت: ${index + 1}")
            assertFalse(count.fetchSemanticsNode().config.contains(SemanticsProperties.LiveRegion))
        }
        compose.runOnIdle {
            val current = session.value
            session.value = current.recognitionFailed(current.generation, "synthetic failure")
        }
        assertStatus("تشخیص متوقف است؛ برای تلاش دوباره دوربین را متوقف و از نو شروع کنید.")
        count.assertTextEquals("موارد ثبت‌شده برای بازبینی در این نوبت: 3")
        compose.runOnIdle { session.value = session.value.stop() }
        status.assertDoesNotExist()
        count.assertDoesNotExist()
    }
}
