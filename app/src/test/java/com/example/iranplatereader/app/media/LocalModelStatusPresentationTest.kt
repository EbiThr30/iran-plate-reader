package com.example.iranplatereader.app.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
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
            LocalModelStatus.LOCAL_HASH_MATCH to "تطابق هش فایل",
            LocalModelStatus.LOCAL_INVALID to "فایل نامعتبر",
            LocalModelStatus.BUNDLED_UNVERIFIED to "فایل بررسی‌نشده",
            LocalModelStatus.ABSENT to "فقط پیش‌نمایش",
            LocalModelStatus.RUNTIME_VERIFIED to "اجرای مدل تأیید شد",
            LocalModelStatus.RUNTIME_FAILED to "اجرای مدل ناموفق بود",
        )
        cases.forEach { (state, label) ->
            compose.runOnIdle { status.value = state }
            compose.onNodeWithText(label).assertExists()
            compose.onNodeWithText("آمادهٔ تشخیص").assertDoesNotExist()
            if (state != LocalModelStatus.RUNTIME_VERIFIED) {
                compose.onNodeWithText("اجرای مدل تأیید شد").assertDoesNotExist()
            } else {
                compose.onNodeWithText("ابعاد و مقادیر خروجی خام بررسی شدند", substring = true).assertExists()
                compose.onNodeWithText("دقت خواندن پلاک را تأیید نمی‌کند", substring = true).assertExists()
            }
        }
        compose.runOnIdle { busy.value = true }
        compose.onNodeWithText("پردازش فعال").assertExists()
    }

    @Test fun bothAssetsAndSuccessfulPairProbeRequiredForVerifiedLabels() {
        val names = mutableStateOf(setOf(BundledModels.detector.name))
        val verified = mutableStateOf(false)
        compose.setContent { PlatrixInventory(names.value, verified.value) }
        val success = "هش و اجرای آزمایشی تأیید شد"
        compose.onNodeWithText("فایل موجود نیست").assertExists()
        compose.onNodeWithText(success).assertDoesNotExist()
        compose.runOnIdle { names.value += BundledModels.reader.name }
        compose.onAllNodesWithText("فایل موجود است").assertCountEquals(2)
        compose.onNodeWithText(success).assertDoesNotExist()
        compose.runOnIdle { verified.value = true }
        compose.onAllNodesWithText(success).assertCountEquals(2)
        compose.runOnIdle { names.value -= BundledModels.detector.name }
        compose.onNodeWithText(success).assertDoesNotExist()
    }
}
