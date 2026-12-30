package com.example.iranplatereader.app.ui.settings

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
import com.example.iranplatereader.app.media.LocalModelStatus
import com.example.iranplatereader.app.media.LocalModelStatusContent
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import com.example.iranplatereader.core.database.ViolationTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ClearGlassSettingsPresentationTest {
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

    @Test fun compactRtlCatalogPreservesIdentityAndDisablesActionsWhenBusy() {
        val busy = mutableStateOf(false)
        val title = mutableStateOf("عنوان آزمایشی جدید")
        val entries = listOf(
            ViolationTypeEntity("active", "A", "آزمایشی"),
            ViolationTypeEntity("inactive", "B", "آزمایشی قدیمی", isActive = false),
        )
        val events = mutableListOf<String>()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                MaterialTheme(colorScheme = UiSystemTokens.lightColorScheme()) {
                    Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
                        ViolationCatalogContent(entries, title.value, busy.value, false, { title.value = it },
                            { events.add("add:$it") }, { events.add("deactivate:$it") },
                            { id, value -> events.add("replace:$id:$value") }, {})
                    }
                }
            }
        }
        compose.onNodeWithTag("violation_add").assertIsEnabled().performScrollTo().performClick()
        val replace = compose.onNodeWithTag("violation_replace_active")
        replace.performScrollTo().assertIsEnabled()
        val bounds = replace.getBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        replace.performClick()
        compose.onNodeWithTag("violation_deactivate_active").performScrollTo().performClick()
        compose.onNodeWithTag("violation_replace_inactive").assertDoesNotExist()
        compose.onNodeWithTag("violation_deactivate_inactive").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf("add:عنوان آزمایشی جدید", "replace:active:عنوان آزمایشی جدید", "deactivate:active"), events)
            busy.value = true
        }
        compose.onNodeWithTag("violation_add").assertIsNotEnabled()
        compose.onNodeWithTag("violation_replace_active").assertIsNotEnabled()
        compose.onNodeWithTag("violation_deactivate_active").assertIsNotEnabled()
        compose.runOnIdle { busy.value = false; title.value = "آزمایشی" }
        compose.onNodeWithTag("violation_replace_active").assertIsNotEnabled()
    }
}
