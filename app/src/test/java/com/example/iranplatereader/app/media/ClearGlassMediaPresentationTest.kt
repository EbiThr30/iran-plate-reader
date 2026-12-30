package com.example.iranplatereader.app.media

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ClearGlassMediaPresentationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun videoPickerFailureCancellationAndSuccessHaveDistinctFeedback() {
        var attempts = 0
        val selected = mutableListOf<Uri>()
        val syntheticUri = Uri.parse("content://synthetic.invalid/selection")
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                assertTrue(input is Array<*> && input.contentEquals(arrayOf("video/*")))
                attempts++
                when (attempts) {
                    1 -> throw ActivityNotFoundException("synthetic picker failure")
                    2 -> dispatchResult(requestCode, Activity.RESULT_CANCELED, null)
                    3 -> dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(syntheticUri))
                    else -> error("Unexpected synthetic picker launch")
                }
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                MaterialTheme { Column { VideoDocumentPicker(busy = false) { selected.add(it) } } }
            }
        }
        val picker = compose.onNodeWithTag("video_document_picker")
        picker.assertIsEnabled().performClick()
        compose.onNodeWithText("باز کردن انتخاب فایل ویدئو ممکن نشد؛ فایل جدیدی انتخاب نشد. دوباره تلاش کنید.").assertExists()
        picker.assertIsEnabled().performClick()
        compose.onNodeWithTag("video_document_picker_error").assertDoesNotExist()
        compose.onNodeWithText("انتخاب فایل لغو شد").assertExists()
        compose.onNodeWithTag("video_document_picker_cancelled").assertExists()
        compose.runOnIdle {
            assertEquals(2, attempts)
            assertTrue(selected.isEmpty())
        }
        picker.assertIsEnabled().performClick()
        compose.onNodeWithTag("video_document_picker_error").assertDoesNotExist()
        compose.onNodeWithTag("video_document_picker_cancelled").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(3, attempts)
            assertEquals(listOf(syntheticUri), selected)
        }
    }

    @Test fun pendingReadOffersCancelAndInputErrorRemainsVisible() {
        val reading = mutableStateOf(true)
        val error = mutableStateOf<String?>(null)
        var cancelCalls = 0
        compose.setContent {
            MaterialTheme(colorScheme = UiSystemTokens.lightColorScheme()) {
                Column {
                    VideoReadStatusPanel(reading.value, error.value) {
                        cancelCalls++
                        reading.value = false
                    }
                }
            }
        }
        compose.onNodeWithTag("video_read_cancel").performClick()
        compose.onNodeWithTag("video_read_cancel").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, cancelCalls)
            error.value = "خطای مصنوعی فایل"
        }
        compose.onNodeWithText("خطای مصنوعی فایل").assertExists()
        compose.onNodeWithTag("video_read_cancel").assertDoesNotExist()
    }

    @Test fun cameraCountAppearsOnlyAfterAnActualProcessorResultAndResetsOnStop() {
        val session = mutableStateOf(CameraPreviewStatus())
        compose.setContent {
            MaterialTheme(colorScheme = UiSystemTokens.darkColorScheme()) {
                Column { CameraStatusContent(session.value) }
            }
        }
        compose.onNodeWithTag("camera_recognition_status").assertDoesNotExist()
        compose.runOnIdle { session.value = session.value.start(modelCandidatePresent = false) }
        compose.onNodeWithText("فقط پیش‌نمایش").assertExists()
        compose.onNodeWithText("تشخیص مدل غیرفعال است؛ فقط پیش‌نمایش، بدون تشخیص یا ثبت پلاک.").assertExists()
        compose.onNodeWithText("مدل محلی در دسترس نیست", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("camera_review_count").assertDoesNotExist()
        compose.runOnIdle { session.value = session.value.start(modelCandidatePresent = true) }
        compose.onNodeWithText("بررسی مدل").assertExists()
        compose.onNodeWithTag("camera_review_count").assertDoesNotExist()
        compose.runOnIdle { session.value = session.value.processed(session.value.generation, 0) }
        compose.onNodeWithText("در حال پردازش").assertExists()
        compose.onNodeWithText("موارد ثبت‌شده برای بازبینی در این نوبت: 0").assertExists()
        compose.runOnIdle { session.value = session.value.recognitionFailed(session.value.generation, "آزمایشی") }
        compose.onNodeWithText("خطای تشخیص").assertExists()
        compose.runOnIdle { session.value = session.value.stop() }
        compose.onNodeWithTag("camera_review_count").assertDoesNotExist()
    }

    @Test fun compactRtlOptionsRetainSelectedSemanticsAndDisabledState() {
        val options = mutableStateOf(VideoProcessingOptions())
        val editable = mutableStateOf(true)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                MaterialTheme(colorScheme = UiSystemTokens.lightColorScheme()) {
                    Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
                        VideoProcessingOptionsContent(options.value, editable.value) { options.value = it }
                    }
                }
            }
        }
        compose.onNodeWithTag("sampling_STANDARD").assertIsSelected()
        val economy = compose.onNodeWithTag("sampling_ECONOMY")
        economy.performScrollTo()
        val bounds = economy.getBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        economy.performClick().assertIsSelected()
        compose.onNodeWithTag("resolution_STANDARD").performScrollTo().performClick().assertIsSelected()
        compose.runOnIdle {
            assertEquals(VideoProcessingOptions(VideoSampling.ECONOMY, EvidenceResolution.STANDARD), options.value)
            editable.value = false
        }
        economy.assertIsNotEnabled().assertIsSelected()
        compose.onNodeWithTag("resolution_DETAIL").assertIsNotEnabled()
        compose.onNodeWithText("برای تغییر تنظیمات ابتدا ویدئو را تمام یا لغو کنید.").assertExists()
    }
}
