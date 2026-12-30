package com.example.iranplatereader.app.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LocalModelStatusPresentationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun modelReportsActualArtifactStateAndNeverLabelsHashAsRecognitionReady() {
        val status = mutableStateOf<LocalModelStatus?>(null)
        val busy = mutableStateOf(false)
        compose.setContent {
            MaterialTheme(colorScheme = UiSystemTokens.darkColorScheme()) {
                LocalModelStatusContent(busy.value, status.value)
            }
        }
        compose.onNodeWithText("در حال بررسی فایل محلی…").assertExists()
        val cases = listOf(
            LocalModelStatus.RELEASE_BLOCKED to "تشخیص غیرفعال",
            LocalModelStatus.LICENSE_PENDING_ABSENT to "مجوز در انتظار بررسی",
            LocalModelStatus.LICENSE_PENDING_FILE_PRESENT to "فایل موجود، غیرفعال",
            LocalModelStatus.LOCAL_HASH_MATCH to "تطابق هش فایل",
            LocalModelStatus.LOCAL_INVALID to "فایل نامعتبر",
            LocalModelStatus.BUNDLED_UNVERIFIED to "فایل بررسی‌نشده",
            LocalModelStatus.ABSENT to "فقط پیش‌نمایش",
        )
        cases.forEach { (state, label) ->
            compose.runOnIdle { status.value = state }
            compose.onNodeWithText(label).assertExists()
            compose.onNodeWithText("آمادهٔ تشخیص").assertDoesNotExist()
        }
        compose.runOnIdle { busy.value = true }
        compose.onNodeWithText("پردازش فعال").assertExists()
    }

}
