package com.example.iranplatereader.app

import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.view.WindowCompat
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.withTransaction
import com.example.iranplatereader.R
import com.example.iranplatereader.app.media.DecodeStatus
import com.example.iranplatereader.app.media.LiveCameraPreview
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.media.VideoRecognitionMode
import com.example.iranplatereader.app.theme.AndroidThemeSettingsStorage
import com.example.iranplatereader.app.theme.ThemeMode
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.app.theme.ThemeSettingsRepository
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import com.example.iranplatereader.app.ui.batch.RoomBatchScreen
import com.example.iranplatereader.app.ui.dashboard.SourceStatusPanel
import com.example.iranplatereader.app.ui.settings.ViolationSettingsPanel
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import com.example.iranplatereader.core.database.PlateReaderDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = ThemeSettingsRepository(AndroidThemeSettingsStorage(applicationContext))
        enableEdgeToEdge()
        setContent {
            val window = this.window
            PlateReaderApp(repository) { dark ->
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
        }
    }
}

private enum class Screen(val title: String) {
    DASHBOARD("داشبورد"),
    IMPORT("ورودی"),
    RESULTS("بازبینی کارت‌ها"),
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
private fun PlateReaderApp(repository: ThemeSettingsRepository, updateSystemBars: (Boolean) -> Unit) {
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
    SideEffect { updateSystemBars(dark) }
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
            com.example.iranplatereader.app.security.LocalAppLock(onLocked = {
                if (videoImport.state.value.decodeStatus == DecodeStatus.RUNNING) videoImport.pause()
            }) {
            Surface(modifier = Modifier.fillMaxSize()) {
                // The installable debug app uses real routes, not demonstration records.
                OperationalNavigation(settings, saving, videoImport, DemoFeaturePolicy(liveCameraEnabled = true, modelManagerEnabled = true)) { newSettings ->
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
}

@Composable
internal fun OperationalNavigation(
    settings: ThemeSettings,
    saving: Boolean,
    videoImport: VideoImportViewModel,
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
    Column(modifier = Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.background))
    ).safeDrawingPadding().padding(horizontal = 12.dp)) {
        Text("پلاک‌خوان", modifier = Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
        NavHost(
            navController = navController,
            startDestination = Screen.DASHBOARD.name,
            modifier = Modifier.weight(1f),
        ) {
            composable(Screen.DASHBOARD.name) {
                val state by videoImport.state.collectAsState()
                Dashboard(navigate, state.decodeStatus)
            }
            composable(Screen.IMPORT.name) { ImportScreen(videoImport, navigate, featurePolicy) }
            composable(Screen.RESULTS.name) { RoomBatchScreen() }
            composable(Screen.REPORTS.name) { RoomBatchScreen(pageTitle = "گزارش و خروجی") }
            composable(Screen.HISTORY.name) { RoomBatchScreen(pageTitle = "تاریخچه", historyView = true) }
            if (featurePolicy.modelManagerEnabled) {
                composable(Screen.MODELS.name) {
                    val state by videoImport.state.collectAsState()
                    Page("مدیریت مدل") {
                        val busy = state.reading || state.decodeStatus in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING)
                        com.example.iranplatereader.app.media.LocalModelManager(busy)
                    }
                }
            }
            composable(Screen.SETTINGS.name) {
                val state by videoImport.state.collectAsState()
                SettingsScreen(settings, saving, saveSettings, state.decodeStatus, videoImport)
            }
            composable(Screen.ABOUT.name) { AboutScreen() }
        }
        CompactNavigation(current?.destination?.route, featurePolicy, navigate)
    }
}

/** Equal-width, always visible destinations for a narrow screen. Other routes are explicit menu entries. */
@Composable
private fun CompactNavigation(
    currentRoute: String?,
    featurePolicy: DemoFeaturePolicy,
    navigate: (Screen) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val primary = listOf(Screen.DASHBOARD to "خانه", Screen.IMPORT to "ورودی", Screen.RESULTS to "بازبینی")
    val secondary = listOf(Screen.REPORTS, Screen.HISTORY, Screen.MODELS, Screen.SETTINGS, Screen.ABOUT)
        .filter { it != Screen.MODELS || featurePolicy.modelManagerEnabled }
    val moreSelected = secondary.any { it.name == currentRoute }
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            primary.forEach { (screen, title) ->
                val active = currentRoute == screen.name
                TextButton(
                    onClick = { if (!active) navigate(screen) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("nav_${screen.name}")
                        .semantics { selected = active },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if (active) MaterialTheme.colorScheme.primary.copy(alpha = .17f) else MaterialTheme.colorScheme.surface,
                        contentColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                ) { Text(title, textAlign = TextAlign.Center) }
            }
            Box(Modifier.weight(1f)) {
                TextButton(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("nav_MORE")
                        .semantics { selected = moreSelected },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if (moreSelected) MaterialTheme.colorScheme.primary.copy(alpha = .17f) else MaterialTheme.colorScheme.surface,
                        contentColor = if (moreSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                ) { Text("بیشتر", textAlign = TextAlign.Center) }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    secondary.forEach { screen ->
                        DropdownMenuItem(
                            text = { Text(screen.title) },
                            onClick = {
                                expanded = false
                                if (currentRoute != screen.name) navigate(screen)
                            },
                            modifier = Modifier.testTag("nav_${screen.name}")
                                .semantics { selected = currentRoute == screen.name },
                        )
                    }
                }
            }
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
private fun Dashboard(navigate: (Screen) -> Unit, decode: DecodeStatus) = Page("داشبورد") {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var foreground by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var counts by remember { mutableStateOf<List<Int>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var refreshRequest by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val decoding = decode == DecodeStatus.RUNNING || decode == DecodeStatus.STOPPING
    LaunchedEffect(foreground, decode, refreshRequest) {
        if (!foreground) {
            // Never present an old foreground snapshot as current after return.
            counts = null
            loading = true
            loadError = false
            return@LaunchedEffect
        }
        do {
            loading = true
            loadError = false
            try {
                counts = withContext(Dispatchers.IO) {
                    val database = PlateReaderDatabase.create(context.applicationContext)
                    try {
                        // Read the same existing local counters from one Room snapshot.
                        database.withTransaction {
                            val dao = database.plateEntryDao()
                            listOf(dao.countAll(), dao.countStatus("needs_review"), dao.countStatus("human_confirmed"), dao.countStatus("rejected"))
                        }
                    } finally { database.close() }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                counts = null
                loadError = true
            } finally { loading = false }
            // Video processing may continue on another route or return to Home.
            // Poll only while decoding is active and Home is foreground; otherwise
            // refresh on foreground return, decode-state change, or explicit request.
            if (decoding) delay(3_000L)
        } while (decoding)
    }
    Button(onClick = { navigate(Screen.IMPORT) }, modifier = Modifier.fillMaxWidth()) { Text("شروع نوبت • دوربین یا ویدئو") }
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .94f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("مرکز ثبت و بازبینی پلاک", style = MaterialTheme.typography.titleLarge)
            Text("پردازش محلی • بدون ارسال خودکار", color = MaterialTheme.colorScheme.primary)
            val labels = listOf("رکوردهای ذخیره‌شده", "در انتظار بازبینی", "تأیید دستی", "رد شده")
            for ((index, label) in labels.withIndex()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label)
                    Text(counts?.get(index)?.toString() ?: "—", color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("dashboard_count_$index"))
                }
            }
            when {
                loading -> Text(if (counts == null) "در حال خواندن آمار محلی…" else "در حال به‌روزرسانی؛ آخرین آمار نمایش داده شده است.")
                loadError -> Text("آمار ذخیره‌شده در دسترس نیست.", color = MaterialTheme.colorScheme.error)
                else -> Text("آخرین آمار خوانده‌شده از حافظهٔ محلی")
            }
            OutlinedButton(
                onClick = { refreshRequest++ },
                enabled = !loading,
                modifier = Modifier.testTag("dashboard_refresh"),
            ) { Text("به‌روزرسانی آمار") }
            Text("دقت اندازه‌گیری‌شده: نامعلوم")
            Text("نرخ تأیید دستی با دقت مدل یکسان نیست.")
        }
    }
    SourceStatusPanel(decode)
    OutlinedButton(onClick = { navigate(Screen.RESULTS) }, modifier = Modifier.fillMaxWidth()) { Text("گزارش‌گیری و بازبینی کارت‌ها") }
    OutlinedButton(onClick = { navigate(Screen.HISTORY) }, modifier = Modifier.fillMaxWidth()) { Text("تاریخچهٔ ثبت محلی") }
}

@Composable
private fun ImportScreen(
    videoImport: VideoImportViewModel,
    navigate: (Screen) -> Unit,
    featurePolicy: DemoFeaturePolicy,
) = Page("انتخاب ورودی") {
    val state by videoImport.state.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) videoImport.select(uri)
    }
    InfoCard("فایل ویدئو", "پس از نصب مدل، شروع رمزگشایی، تشخیص و ذخیرهٔ شواهد را هم فعال می‌کند.")
    val busy = state.reading || state.decodeStatus == DecodeStatus.RUNNING || state.decodeStatus == DecodeStatus.STOPPING
    com.example.iranplatereader.app.media.ModelPicker(busy)
    com.example.iranplatereader.app.media.VideoProcessingOptionsPanel(videoImport)
    val showResults = { navigate(Screen.RESULTS) }
    when (state.recognitionMode) {
        VideoRecognitionMode.NOT_STARTED -> Text("برای تشخیص پلاک، مدل آفلاین را انتخاب کنید.")
        VideoRecognitionMode.DECODE_ONLY -> Text("تشخیص پلاک اجرا نشده است؛ فقط فریم‌های ویدئو خوانده می‌شوند.")
        VideoRecognitionMode.LOCAL_MODEL -> Text("موارد پیدا‌شده برای بازبینی: ${state.recognized}")
    }
    OutlinedButton(onClick = showResults) { Text("بازبینی و خروجی گروه‌ها") }
    Button(onClick = { launcher.launch(arrayOf("video/*")) }, enabled = !busy) { Text("انتخاب فایل ویدئو") }
    if (state.reading) Text("در حال خواندن مشخصات ویدئو…")
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    state.metadata?.let {
        Text("فرمت: ${it.mimeType} | اندازه: ${it.width} × ${it.height} | چرخش: ${it.rotationDegrees}°")
        Text("مدت: ${it.durationUs?.let { duration -> "${duration / 1_000_000} ثانیه" } ?: "نامشخص"}")
        if (state.durableResume) {
            Text("نقطهٔ ادامهٔ رمزگشایی دوره‌ای ذخیره می‌شود. بعد از بسته‌شدن برنامه، ادامه فقط فریم‌ها را می‌خواند؛ برای تشخیص از ابتدا فایل را دوباره انتخاب کنید.")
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
                Text(if (state.recognitionMode == VideoRecognitionMode.LOCAL_MODEL)
                    "در حال جست‌وجوی پلاک در ویدئو…" else "در حال خواندن فریم‌های ویدئو…")
                val elapsed = state.checkpoint?.presentationTimeUs
                val duration = it.durationUs?.takeIf { length -> length > 0 }
                if (elapsed != null && duration != null) {
                    val progress = (elapsed.toDouble() / duration).coerceIn(0.0, 1.0).toFloat()
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                } else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("برای ادامهٔ پردازش ویدئوی طولانی، برنامه را باز نگه دارید.")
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
            DecodeStatus.COMPLETE -> {
                    Text("رمزگشایی فریم‌ها تمام شد.")
                    if (state.recognitionMode == VideoRecognitionMode.LOCAL_MODEL) {
                        if (state.recognized > 0) Button(onClick = showResults) { Text("نمایش پلاک‌های پیدا‌شده و خروجی ZIP") }
                        else Text("در فریم‌های بررسی‌شده موردی برای بازبینی پیدا نشد.")
                    }
            }
            DecodeStatus.ERROR -> Text("برای تلاش دوباره، فایل ویدئو را انتخاب کنید.")
            DecodeStatus.IDLE -> Button(onClick = videoImport::startOrResume) { Text("شروع رمزگشایی فریم‌ها") }
        }
    }
    if (featurePolicy.liveCameraEnabled) {
        if (!busy && state.decodeStatus != DecodeStatus.PAUSED && !com.example.iranplatereader.app.security.LocalIsAppLocked.current) LiveCameraPreview()
        else Text("در زمان قفل یا پردازش و توقف موقت ویدئو، دوربین گوشی فعال نیست.")
    }
}

@Composable
private fun SettingsScreen(settings: ThemeSettings, saving: Boolean, save: (ThemeSettings) -> Unit, decode: DecodeStatus, videoImport: VideoImportViewModel) = Page("تنظیمات") {
    var tab by rememberSaveable { mutableStateOf("عمومی") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("عمومی", "تخلفات", "منابع ورودی", "حساب و قفل").chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { label ->
                    if (tab == label) Button(onClick = {}, modifier = Modifier.weight(1f)) { Text(label) }
                    else OutlinedButton(onClick = { tab = label }, modifier = Modifier.weight(1f)) { Text(label) }
                }
            }
        }
    }
    when (tab) {
        "تخلفات" -> ViolationSettingsPanel()
        "منابع ورودی" -> SourceStatusPanel(decode)
        "حساب و قفل" -> com.example.iranplatereader.app.security.LocalAppLockSettings()
        else -> {
            GeneralSettings(settings, saving, save)
            com.example.iranplatereader.app.media.VideoProcessingOptionsPanel(videoImport)
        }
    }
}

@Composable
private fun GeneralSettings(settings: ThemeSettings, saving: Boolean, save: (ThemeSettings) -> Unit) {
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
    InfoCard("اطلاعات مدل", "وضعیت مدل را در بخش ورودی ببینید.")
}

@Composable
private fun AboutScreen() = Page("درباره") {
    val context = LocalContext.current
    var showLicense by rememberSaveable { mutableStateOf(false) }
    Text("پلاک‌خوان ایرانی؛ پردازش آفلاین.")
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
private fun InfoCard(title: String, body: String) {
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
