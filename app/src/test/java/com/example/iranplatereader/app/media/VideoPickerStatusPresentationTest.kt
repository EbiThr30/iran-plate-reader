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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class VideoPickerStatusPresentationTest {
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
}
