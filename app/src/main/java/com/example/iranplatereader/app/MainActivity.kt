package com.example.iranplatereader.app

import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.iranplatereader.R
import com.example.iranplatereader.BuildConfig
import com.example.iranplatereader.app.media.DecodeStatus
import com.example.iranplatereader.app.media.LiveCameraPreview
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.theme.AndroidThemeSettingsStorage
import com.example.iranplatereader.app.theme.ThemeMode
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.app.theme.ThemeSettingsRepository
import com.example.iranplatereader.app.ui.system.DemoBanner
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import com.example.iranplatereader.app.ui.batch.RoomBatchScreen
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = ThemeSettingsRepository(AndroidThemeSettingsStorage(applicationContext))
        setContent { PlateReaderDemo(repository) }
    }
}

private enum class Screen(val title: String) {
    DASHBOARD("داشبورد"),
    IMPORT("ورودی"),
    PROCESSING("پردازش"),
    RESULTS("نتایج نمونه"),
    SAVED("گروه‌های ثبت‌شده"),
    VEHICLE("جزئیات خودرو"),
    REPORTS("گزارش و خروجی"),
    HISTORY("تاریخچه"),
    MODELS("مدیریت مدل"),
    SETTINGS("تنظیمات"),
    ABOUT("درباره"),
}

private val vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

@Composable
private fun PlateReaderDemo(repository: ThemeSettingsRepository) {
    val context = LocalContext.current
    val videoImport: VideoImportViewModel = viewModel()
    var settings by remember { mutableStateOf(repository.load()) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var minute by remember { mutableIntStateOf(currentMinute()) }
    LaunchedEffect(Unit) {
        while (true) {
            minute = currentMinute()
            delay(30_000)
        }
    }
    val dark = settings.isDark(isSystemInDarkTheme(), minute)
    val typography = Typography().let { base ->
        base.copy(
            bodyLarge = base.bodyLarge.copy(fontFamily = vazirmatn),
            bodyMedium = base.bodyMedium.copy(fontFamily = vazirmatn),
            labelLarge = base.labelLarge.copy(fontFamily = vazirmatn),
            titleLarge = base.titleLarge.copy(fontFamily = vazirmatn),
            titleMedium = base.titleMedium.copy(fontFamily = vazirmatn),
        )
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (dark) UiSystemTokens.darkColorScheme() else UiSystemTokens.lightColorScheme(),
            typography = typography,
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                DemoNavigation(settings, saving, videoImport, BuildConfig.DEMO, DemoFeaturePolicy(liveCameraEnabled = true)) { newSettings ->
                    if (!saving) {
                        saving = true
                        scope.launch {
                            try {
                                if (withContext(Dispatchers.IO) { repository.save(newSettings) }) {
                                    settings = newSettings
                                } else {
                                    Toast.makeText(context, "ذخیره تنظیمات انجام نشد.", Toast.LENGTH_LONG).show()
                                }
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DemoNavigation(
    settings: ThemeSettings,
    saving: Boolean,
    videoImport: VideoImportViewModel,
    demoMode: Boolean,
    featurePolicy: DemoFeaturePolicy,
    saveSettings: (ThemeSettings) -> Unit,
) {
    val navController = rememberNavController()
    val current by navController.currentBackStackEntryAsState()
    val navigate: (Screen) -> Unit = { screen ->
        navController.navigate(screen.name) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(if (demoMode) "پلاک‌خوان — نسخه نمایشی" else "پلاک‌خوان", style = MaterialTheme.typography.titleLarge)
        if (demoMode) DemoBanner()
        Text("تشخیص آزمایشی به مدل محلی نیاز دارد. همهٔ رکوردها نیازمند بازبینی‌اند.")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Screen.entries.filter { screen ->
                (demoMode || screen in setOf(Screen.DASHBOARD, Screen.IMPORT, Screen.RESULTS, Screen.SETTINGS, Screen.ABOUT)) &&
                    (screen != Screen.MODELS || featurePolicy.modelManagerEnabled)
            }.forEach { screen ->
                if (current?.destination?.route == screen.name) {
                    Button(onClick = {}, modifier = Modifier.testTag("nav_${screen.name}")) { Text(if (screen == Screen.RESULTS && !demoMode) "نتایج" else screen.title) }
                } else {
                    OutlinedButton(onClick = { navigate(screen) }, modifier = Modifier.testTag("nav_${screen.name}")) { Text(if (screen == Screen.RESULTS && !demoMode) "نتایج" else screen.title) }
                }
            }
        }
        NavHost(
            navController = navController,
            startDestination = Screen.DASHBOARD.name,
            modifier = Modifier.weight(1f),
        ) {
            composable(Screen.DASHBOARD.name) { Dashboard(navigate, demoMode) }
            composable(Screen.IMPORT.name) { ImportScreen(videoImport, navigate, demoMode, featurePolicy) }
            if (demoMode) {
                composable(Screen.SAVED.name) { RoomBatchScreen() }
                composable(Screen.PROCESSING.name) { ProcessingScreen(navigate) }
                composable(Screen.RESULTS.name) { ResultsScreen(navigate, featurePolicy) }
                composable(Screen.VEHICLE.name) { VehicleScreen() }
                composable(Screen.REPORTS.name) { ReportsScreen(navigate) }
                composable(Screen.HISTORY.name) { HistoryScreen(navigate) }
                if (featurePolicy.modelManagerEnabled) {
                    composable(Screen.MODELS.name) { ModelManagerScreen() }
                }
            } else {
                composable(Screen.RESULTS.name) { RoomBatchScreen() }
            }
            composable(Screen.SETTINGS.name) { SettingsScreen(settings, saving, saveSettings) }
            composable(Screen.ABOUT.name) { AboutScreen(demoMode) }
        }
    }
}

@Composable
private fun Page(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, modifier = Modifier.testTag("page-title"), style = MaterialTheme.typography.titleLarge)
        content()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Dashboard(navigate: (Screen) -> Unit, demoMode: Boolean) = Page("داشبورد") {
    DemoCard("شروع", if (demoMode) "برای آزمایش، ابتدا مدل را در بخش انتخاب ورودی نصب کنید." else "برای بررسی دوربین یا ویدئو، ورودی را انتخاب کنید.")
    Button(onClick = { navigate(Screen.IMPORT) }) { Text("انتخاب ورودی") }
    OutlinedButton(onClick = { navigate(if (demoMode) Screen.SAVED else Screen.RESULTS) }) { Text("گروه‌ها و بازبینی") }
    if (demoMode) OutlinedButton(onClick = { navigate(Screen.RESULTS) }) { Text("مشاهده نتایج نمونه") }
}

@Composable
private fun ImportScreen(
    videoImport: VideoImportViewModel,
    navigate: (Screen) -> Unit,
    demoMode: Boolean,
    featurePolicy: DemoFeaturePolicy,
) = Page("انتخاب ورودی") {
    val state by videoImport.state.collectAsState()
    var projectName by rememberSaveable { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) videoImport.select(uri)
    }
    if (demoMode) {
        OutlinedTextField(
            value = projectName,
            onValueChange = { projectName = it },
            label = { Text("نام پروژه نمونه") },
            modifier = Modifier.fillMaxWidth().testTag("project-name"),
        )
    }
    DemoCard("فایل ویدئو", "پس از نصب مدل، شروع رمزگشایی، تشخیص و ذخیرهٔ شواهد را هم فعال می‌کند.")
    val busy = state.reading || state.decodeStatus == DecodeStatus.RUNNING || state.decodeStatus == DecodeStatus.STOPPING
    com.example.iranplatereader.app.media.ModelPicker(busy)
    Text("پلاک‌های ثبت‌شده در ویدئو: ${state.recognized}")
    OutlinedButton(onClick = { navigate(if (demoMode) Screen.SAVED else Screen.RESULTS) }) { Text("بازبینی و خروجی گروه‌ها") }
    Button(onClick = { launcher.launch(arrayOf("video/*")) }, enabled = !busy) { Text("انتخاب فایل ویدئو") }
    if (state.reading) Text("در حال خواندن مشخصات ویدئو…")
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    state.metadata?.let {
        Text("فرمت: ${it.mimeType} | اندازه: ${it.width} × ${it.height} | چرخش: ${it.rotationDegrees}°")
        Text("مدت: ${it.durationUs?.let { duration -> "${duration / 1_000_000} ثانیه" } ?: "نامشخص"}")
        if (state.durableResume) {
            Text("نقطهٔ ادامه دوره‌ای ذخیره می‌شود؛ پیش از ادامه، محتوای فایل بررسی می‌شود. بازخوانی فایل‌های بزرگ ممکن است زمان ببرد.")
        } else {
            Text("دسترسی پایدار به فایل در دسترس نیست؛ ادامه فقط تا بسته‌شدن برنامه ممکن است.")
        }
        state.resumeWarning?.let { message -> Text(message, color = MaterialTheme.colorScheme.error) }
        Text("فریم‌های خوانده‌شده: ${state.decodedFrames}")
        state.checkpoint?.let { checkpoint -> Text("زمان فریم منبع: ${checkpoint.presentationTimeUs} میکروثانیه") }
        state.preview?.let { preview ->
            Text("پیش‌نمایش فریم ویدئو (رنگ تقریبی)")
            Image(
                bitmap = preview.asImageBitmap(),
                contentDescription = "پیش‌نمایش فریم ویدئو",
                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
            )
        }
        state.previewError?.let { message -> Text(message, color = MaterialTheme.colorScheme.error) }
        when (state.decodeStatus) {
            DecodeStatus.RUNNING -> {
                Text("در حال رمزگشایی فریم‌ها…")
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = videoImport::pause) { Text("توقف موقت") }
                    OutlinedButton(onClick = videoImport::cancel) { Text("لغو") }
                }
            }
            DecodeStatus.STOPPING -> Text("در حال توقف رمزگشا…")
            DecodeStatus.PAUSED -> {
                Text("متوقف شده؛ ادامه از ابتدای فایل بازخوانی می‌کند.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = videoImport::startOrResume) { Text("ادامه") }
                    OutlinedButton(onClick = videoImport::cancel) { Text("لغو") }
                }
            }
            else -> {
                if (state.decodeStatus == DecodeStatus.COMPLETE) Text("رمزگشایی فریم‌ها تمام شد.")
                Button(onClick = videoImport::startOrResume) { Text("شروع رمزگشایی فریم‌ها") }
            }
        }
    }
    if (featurePolicy.liveCameraEnabled) LiveCameraPreview()
    if (demoMode) Button(onClick = { navigate(Screen.PROCESSING) }) { Text("نمایش نمونه پردازش") }
}

@Composable
private fun ProcessingScreen(navigate: (Screen) -> Unit) = Page("پردازش نمونه") {
    DemoCard("وضعیت", "این صفحه نمایشی است؛ تشخیص پلاک انجام نمی‌شود.")
    Button(onClick = { navigate(Screen.RESULTS) }) { Text("نمایش نتایج نمونه") }
}

@Composable
private fun ResultsScreen(navigate: (Screen) -> Unit, featurePolicy: DemoFeaturePolicy) = Page("نتایج نمونه") {
    DemoRepository.vehicles[0].let { DemoCard(it.title, it.description) }
    DemoRepository.vehicles[1].let { DemoCard(it.title, it.description) }
    if (featurePolicy.violationBatchEnabled) ViolationBatchControls()
    Button(onClick = { navigate(Screen.VEHICLE) }) { Text("جزئیات نمونه") }
    OutlinedButton(onClick = { navigate(Screen.REPORTS) }) { Text("گزارش نمونه") }
}

@Composable
private fun ViolationBatchControls() {
    var code by rememberSaveable { mutableStateOf("") }
    var selectedFirst by rememberSaveable { mutableStateOf(false) }
    var selectedSecond by rememberSaveable { mutableStateOf(false) }
    var outcome by rememberSaveable { mutableStateOf("") }
    OutlinedButton(onClick = { selectedFirst = !selectedFirst }) {
        Text(if (selectedFirst) "حذف خودرو نمونه ۱ از انتخاب" else "انتخاب خودرو نمونه ۱")
    }
    OutlinedButton(onClick = { selectedSecond = !selectedSecond }) {
        Text(if (selectedSecond) "حذف خودرو نمونه ۲ از انتخاب" else "انتخاب خودرو نمونه ۲")
    }
    OutlinedTextField(
        value = code,
        onValueChange = { code = it },
        label = { Text("کد تخلف نمونه") },
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        enabled = (selectedFirst || selectedSecond) && code.isNotBlank(),
        onClick = {
            val count = listOf(selectedFirst, selectedSecond).count { it }
            outcome = "کد نمونه «${code.trim()}» برای $count خودرو انتخاب شد."
        },
    ) { Text("اعمال گروهی نمونه") }
    if (outcome.isNotEmpty()) Text(outcome)
    Text("این انتخاب و کد صرفاً نمایشی است و ثبت یا ارسال نمی‌شود.")
}

@Composable
private fun VehicleScreen() = Page("جزئیات خودرو نمونه") {
    var decision by rememberSaveable { mutableStateOf("بدون تصمیم") }
    DemoCard("شواهد", "تصویر خودرو و پلاک واقعی هنوز موجود نیست.")
    Text("بازبینی نتیجه فقط نمونه است و ثبت نمی‌شود.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { decision = "تأیید نمونه" }) { Text("تأیید نمونه") }
        OutlinedButton(onClick = { decision = "رد نمونه" }) { Text("رد نمونه") }
    }
    Text("وضعیت: $decision")
}

@Composable
private fun ReportsScreen(navigate: (Screen) -> Unit) = Page("گزارش و خروجی") {
    DemoCard("خروجی گروهی", "برای دریافت فایل، گروه ثبت‌شده را باز کنید. ZIP شامل تصاویر است.")
    Button(onClick = { navigate(Screen.SAVED) }) { Text("باز کردن گروه‌ها") }
}

@Composable
private fun HistoryScreen(navigate: (Screen) -> Unit) = Page("تاریخچه") {
    DemoCard("تاریخچه نمونه", DemoRepository.history)
    OutlinedButton(onClick = { navigate(Screen.IMPORT) }) { Text("پروژه نمونه جدید") }
}

@Composable
private fun ModelManagerScreen() = Page("مدیریت مدل") {
    DemoCard("مدیریت مدل — نمایشی", DemoRepository.models)
    Button(onClick = {}, enabled = false) { Text("انتخاب مدل در بخش ورودی") }
}

@Composable
private fun SettingsScreen(settings: ThemeSettings, saving: Boolean, save: (ThemeSettings) -> Unit) = Page("تنظیمات") {
    val context = LocalContext.current
    if (saving) Text("در حال ذخیره تنظیمات…")
    val modes = listOf(
        ThemeMode.SYSTEM to "پیروی از سیستم",
        ThemeMode.LIGHT to "روشن",
        ThemeMode.DARK to "تیره",
        ThemeMode.SCHEDULED to "زمان‌بندی",
    )
    modes.forEach { (mode, label) ->
        val selected = settings.mode == mode
        OutlinedButton(
            onClick = {
                if (mode == ThemeMode.SCHEDULED &&
                    (settings.darkStart == null || settings.lightStart == null || settings.darkStart == settings.lightStart)
                ) {
                    Toast.makeText(context, "ابتدا دو زمان متفاوت انتخاب کنید.", Toast.LENGTH_LONG).show()
                } else {
                    save(settings.copy(mode = mode))
                }
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().testTag("theme_${mode.name}"),
        ) { Text(if (selected) "✓ $label" else label) }
    }
    fun chooseTime(dark: Boolean) {
        val now = Calendar.getInstance()
        val stored = if (dark) settings.darkStart else settings.lightStart
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val value = hour * 60 + minute
                val other = if (dark) settings.lightStart else settings.darkStart
                if (settings.mode == ThemeMode.SCHEDULED && value == other) {
                    Toast.makeText(context, "زمان روشن و تیره باید متفاوت باشد.", Toast.LENGTH_LONG).show()
                } else {
                    save(if (dark) settings.copy(darkStart = value) else settings.copy(lightStart = value))
                }
            },
            stored?.div(60) ?: now.get(Calendar.HOUR_OF_DAY),
            stored?.rem(60) ?: now.get(Calendar.MINUTE),
            true,
        ).show()
    }
    OutlinedButton(onClick = { chooseTime(true) }, enabled = !saving, modifier = Modifier.testTag("dark-start")) { Text("شروع حالت تیره: ${formatTime(settings.darkStart)}") }
    OutlinedButton(onClick = { chooseTime(false) }, enabled = !saving, modifier = Modifier.testTag("light-start")) { Text("شروع حالت روشن: ${formatTime(settings.lightStart)}") }
    DemoCard("اطلاعات مدل", "وضعیت مدل را در بخش ورودی ببینید.")
}

@Composable
private fun AboutScreen(demoMode: Boolean) = Page("درباره") {
    val context = LocalContext.current
    var showLicense by rememberSaveable { mutableStateOf(false) }
    Text(if (demoMode) "پلاک‌خوان ایرانی؛ رابط نمایشی آفلاین." else "پلاک‌خوان ایرانی؛ پردازش آفلاین.")
    Text("فونت Vazirmatn تحت مجوز SIL Open Font License 1.1 عرضه شده است.")
    OutlinedButton(onClick = { showLicense = !showLicense }) {
        Text(if (showLicense) "بستن متن مجوز فونت" else "مشاهده متن مجوز فونت")
    }
    if (showLicense) {
        val license = remember {
            context.assets.open("licenses/vazirmatn-ofl.txt").bufferedReader().use { it.readText() }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(license)
        }
    }
    Text("هیچ ادعایی درباره دقت یا تشخیص واقعی در این نسخه وجود ندارد.")
}

@Composable
private fun DemoCard(title: String, body: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body)
        }
    }
}

private fun currentMinute(): Int = Calendar.getInstance().let {
    it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
}

private fun formatTime(minute: Int?): String =
    minute?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "انتخاب نشده"
