package com.example.iranplatereader.app

import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.iranplatereader.app.theme.nativeTimePickerTheme
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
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
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.iranplatereader.R
import com.example.iranplatereader.app.media.DecodeStatus
import com.example.iranplatereader.app.media.canDismissPreview
import com.example.iranplatereader.app.media.showPreviewResumeStatus
import com.example.iranplatereader.app.media.LiveCameraPreview
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.media.VideoDocumentPicker
import com.example.iranplatereader.app.media.VideoReadStatusPanel
import com.example.iranplatereader.app.media.VideoRecognitionMode
import com.example.iranplatereader.app.theme.AndroidThemeSettingsStorage
import com.example.iranplatereader.app.theme.ThemeMode
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.app.theme.ThemeSettingsRepository
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import com.example.iranplatereader.app.ui.system.lpiTypography
import com.example.iranplatereader.app.ui.batch.RoomBatchScreen
import com.example.iranplatereader.app.ui.dashboard.SourceStatusPanel
import com.example.iranplatereader.app.ui.settings.ViolationSettingsPanel
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import com.example.iranplatereader.app.ui.LocalUiDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(savedInstanceState)
        val repository = ThemeSettingsRepository(AndroidThemeSettingsStorage(applicationContext))
        enableEdgeToEdge()
        // Recover only the capture journal from the production database. The same lock
        // covers all new evidence transactions, so startup may safely run off the UI thread.
        lifecycleScope.launch(Dispatchers.IO) {
            val db = com.example.iranplatereader.core.database.PlateReaderDatabase.create(applicationContext)
            try {
                val removed = com.example.iranplatereader.app.media.EvidenceStore(applicationContext)
                    .recoverPendingObservations(db)
                // Aggregate count only: no filenames, IDs, paths or recognized plate data.
                android.util.Log.i("EvidenceRecovery", "Removed orphan evidence images: $removed")
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                android.util.Log.w("EvidenceRecovery", "Pending evidence recovery deferred")
            } finally { db.close() }
        }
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
    val typography = remember { lpiTypography(vazirmatn) }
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
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.background)),
        ).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 920.dp).fillMaxSize().padding(horizontal = 12.dp)) {
            AppHeader()
            NavHost(
                navController = navController,
                startDestination = Screen.DASHBOARD.name,
                modifier = Modifier.weight(1f),
            ) {
                composable(Screen.DASHBOARD.name) {
                    val state by videoImport.state.collectAsState()
                    Dashboard(navigate, state.decodeStatus)
                }
                composable(Screen.IMPORT.name) {
                    ImportScreen(videoImport, navigate, featurePolicy) { id ->
                        navController.navigate("prior/${android.net.Uri.encode(id)}")
                    }
                }
                composable("prior/{batchId}") { entry ->
                    RoomBatchScreen(showGroupDateFilter = false, initialBatchId = entry.arguments?.getString("batchId"))
                }
                composable(Screen.RESULTS.name) { RoomBatchScreen(showGroupDateFilter = false) }
                composable(Screen.REPORTS.name) { RoomBatchScreen(pageTitle = "گزارش و خروجی") }
                composable(Screen.HISTORY.name) { RoomBatchScreen(pageTitle = "تاریخچه", historyView = true) }
                if (featurePolicy.modelManagerEnabled) {
                    composable(Screen.MODELS.name) {
                        val state by videoImport.state.collectAsState()
                        Page("مدیریت مدل") {
                            val busy = state.reading || state.decodeStatus in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING)
                            GlassPanel {
                                SectionLead(R.drawable.lpi_ic_plate, "بررسی مدل محلی")
                                com.example.iranplatereader.app.media.LocalModelManager(busy)
                            }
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
}

@Composable
private fun AppHeader() {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
            shape = RoundedCornerShape(12.dp)) {
            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(R.mipmap.ic_launcher), contentDescription = null,
                    modifier = Modifier.size(38.dp).testTag("app-brand-icon"))
            }
        }
        Text("پلاک‌خوان", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        Surface(color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer,
            shape = RoundedCornerShape(10.dp)) {
            Text("آفلاین", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun NavLabel(icon: Int, title: String, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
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
    val primary = listOf(
        Triple(Screen.DASHBOARD, "خانه", R.drawable.lpi_ic_home),
        Triple(Screen.IMPORT, "ورودی", R.drawable.lpi_ic_video),
        Triple(Screen.RESULTS, "بازبینی", R.drawable.lpi_ic_review),
    )
    val secondary = listOf(Screen.REPORTS, Screen.HISTORY, Screen.MODELS, Screen.SETTINGS, Screen.ABOUT)
        .filter { it != Screen.MODELS || featurePolicy.modelManagerEnabled }
    val moreSelected = secondary.any { it.name == currentRoute }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .98f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            primary.forEach { (screen, title, icon) ->
                val active = currentRoute == screen.name
                TextButton(
                    onClick = { if (!active) navigate(screen) },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag("nav_${screen.name}")
                        .semantics { selected = active },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = RoundedCornerShape(15.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                ) { NavLabel(icon, title, active) }
            }
            Box(Modifier.weight(1f)) {
                TextButton(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("nav_MORE")
                        .semantics { selected = moreSelected },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if (moreSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        contentColor = if (moreSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = RoundedCornerShape(15.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                ) { NavLabel(R.drawable.lpi_ic_more, "بیشتر", moreSelected) }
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
        Text(title, modifier = Modifier.testTag("page-title").semantics { heading() }.padding(top = 2.dp, bottom = 2.dp),
            style = MaterialTheme.typography.titleLarge)
        content()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Dashboard(navigate: (Screen) -> Unit, decode: DecodeStatus) = Page("داشبورد") {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var foreground by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var counts by remember { mutableStateOf<List<Number?>?>(null) }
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
                    val database = LocalUiDatabase.get(context)
                    val stats = database.plateEntryDao().dashboardCounts()
                    val links = if (decoding) null else try {
                        com.example.iranplatereader.app.ui.batch.DuplicateWorkflow(context, database)
                            .use { it.dashboard() }.takeIf { it.recordsCount == stats.total }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) { null }
                    listOf(stats.total, stats.pending, stats.confirmed, stats.rejected,
                        stats.recognized, stats.unreadable, stats.observations, stats.tracks,
                        links?.pendingCount, links?.logicalRecordCount)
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
    GlassPanel {
        SectionLead(R.drawable.lpi_ic_plate, "پیش‌نمایش و رمزگشایی محلی")
        Text("پردازش محلی • بدون ارسال خودکار", color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Direct the owner to the runtime check. This page does not load the model.
        Text(
            "برای خواندن پلاک، مدل آفلاین را در «بیشتر ← مدیریت مدل» نصب و آزمایش کنید. نتیجه‌ها نیاز به بازبینی دارند.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(
            onClick = { navigate(Screen.IMPORT) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("شروع نوبت • دوربین یا ویدئو", fontWeight = FontWeight.Bold) }
    }
    GlassPanel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("آمار محلی", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(
                onClick = { refreshRequest++ }, enabled = !loading,
                modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_refresh"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(painterResource(R.drawable.lpi_ic_refresh), contentDescription = null, modifier = Modifier.size(18.dp))
                Text("به‌روزرسانی آمار", style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(start = 4.dp))
            }
        }
        val colors = MaterialTheme.colorScheme
        val metrics = listOf(
            "رکوردهای ذخیره‌شده" to colors.primary,
            "در انتظار بازبینی" to colors.tertiary,
            "تأیید دستی" to colors.primary,
            "رد شده" to colors.error,
            "دارای متن پلاک (شامل دستی)" to colors.primary,
            "بدون متن پلاک" to colors.tertiary,
            "مشاهده‌های ثبت‌شده" to colors.primary,
            "مسیرهای ثبت‌شدهٔ پلاک" to colors.primary,
            "موارد مشکوک به تکرار" to colors.tertiary,
            "رکوردها پس از پیوند دستی" to colors.primary,
        )
        metrics.indices.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { index ->
                    Surface(modifier = Modifier.weight(1f).heightIn(min = 88.dp), color = colors.surfaceVariant,
                        contentColor = colors.onSurface, shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(counts?.get(index)?.toString() ?: "—", color = metrics[index].second,
                                style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("dashboard_count_$index"))
                            Text(metrics[index].first, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        Text(when {
            loading -> if (counts == null) "در حال خواندن آمار محلی…" else "در حال به‌روزرسانی؛ آخرین آمار نمایش داده شده است."
            loadError -> "آمار ذخیره‌شده در دسترس نیست."
            decoding -> "آمار تکراری‌ها و پیوندها پس از توقف پردازش به‌روز می‌شود."
            // An empty state is valid only after the local snapshot succeeds; unknown/error take precedence.
            counts?.firstOrNull()?.toInt() == 0 -> "هنوز رکوردی در حافظهٔ محلی ثبت نشده است."
            else -> "آخرین آمار خوانده‌شده از حافظهٔ محلی"
        }, color = if (loadError) colors.error else colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            modifier = if (!loading && !decoding) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
        Text("این آمار فقط رکوردهای ذخیره‌شده را می‌شمارد؛ تعداد فریم‌های پیش‌نمایش نیست.",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text("دقت اندازه‌گیری‌شده: نامعلوم", style = MaterialTheme.typography.labelLarge)
        Text("نرخ تأیید دستی با دقت مدل یکسان نیست.", color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
    }
    GlassPanel {
        SectionLead(R.drawable.lpi_ic_review, "سوابق و گزارش‌ها")
        OutlinedButton(onClick = { navigate(Screen.RESULTS) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
            Text("سوابق ذخیره‌شده و بازبینی دستی")
        }
        OutlinedButton(onClick = { navigate(Screen.HISTORY) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
            Text("تاریخچهٔ ثبت محلی")
        }
    }
    SourceStatusPanel(decode)
}

@Composable
private fun ImportScreen(
    videoImport: VideoImportViewModel,
    navigate: (Screen) -> Unit,
    featurePolicy: DemoFeaturePolicy,
    openPrevious: (String) -> Unit,
) = Page("انتخاب ورودی") {
    val state by videoImport.state.collectAsState()
    val busy = state.reading || state.decodeStatus == DecodeStatus.RUNNING || state.decodeStatus == DecodeStatus.STOPPING
    val showResults = { navigate(Screen.RESULTS) }
    GlassPanel {
        SectionLead(R.drawable.lpi_ic_video, "فایل ویدئو")
        Text("فیلم ضبط‌شده را از حافظهٔ گوشی انتخاب کنید.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        VideoDocumentPicker(busy = busy, onSelected = videoImport::select)
        Text(
            if (com.example.iranplatereader.app.media.LocalModel.activationAllowed)
                "برای تشخیص، مدل آفلاین معتبر لازم است؛ بدون مدل فقط پیش‌نمایش ممکن است."
            else "مجوز مدل در انتظار بررسی است؛ تشخیص غیرفعال است و فقط پیش‌نمایش فریم‌های ویدئو ممکن است.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VideoReadStatusPanel(state.reading, state.error, videoImport::cancel)
    }
    if (!state.reading) state.metadata?.let {
        GlassPanel {
            SectionLead(R.drawable.lpi_ic_file, "ویدئوی انتخاب‌شده")
            if (state.decodeStatus == DecodeStatus.IDLE) state.previousImport?.let { prior ->
                Text("این ویدئو قبلاً پردازش شده است. ${prior.decodedFrames} فریم، ${prior.recognized} مورد برای بازبینی")
                prior.projectId?.let { id ->
                    OutlinedButton(onClick = { openPrevious(id) }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("previous_video_results")) {
                        Text("نمایش نتایج قبلی همین ویدئو")
                    }
                }
            }
            when (state.recognitionMode) {
                VideoRecognitionMode.NOT_STARTED -> Text(
                    if (com.example.iranplatereader.app.media.LocalModel.activationAllowed)
                        "با شروع پردازش، مدل نصب‌شده بررسی می‌شود. بدون مدل فقط فریم‌ها خوانده می‌شوند."
                    else "مجوز مدل در انتظار بررسی است؛ تشخیص غیرفعال است."
                )
                VideoRecognitionMode.DECODE_ONLY -> Text("تشخیص پلاک اجرا نشده است؛ فقط فریم‌های ویدئو خوانده می‌شوند.")
                VideoRecognitionMode.LOCAL_MODEL -> Text("موارد پیدا‌شده برای بازبینی: ${state.recognized}")
            }
            Text("فرمت: ${it.mimeType} | اندازه: ${it.width} × ${it.height} | چرخش: ${it.rotationDegrees}°")
            Text("مدت: ${it.durationUs?.let { duration -> "${duration / 1_000_000} ثانیه" } ?: "نامشخص"}")
            if (showPreviewResumeStatus(state.decodeStatus)) {
                if (state.durableResume) {
                    Text(when (state.recognitionMode) {
                        VideoRecognitionMode.LOCAL_MODEL -> "جای ویدئو و وضعیت تشخیص دوره‌ای ذخیره می‌شود. برای ادامه، فایل اصلی و همان مدل باید در دسترس باشند."
                        VideoRecognitionMode.DECODE_ONLY -> "جای ویدئو برای ادامهٔ پیش‌نمایش ذخیره می‌شود."
                        VideoRecognitionMode.NOT_STARTED -> "هنگام پردازش، جای ویدئو برای ادامه ذخیره می‌شود."
                    })
                } else {
                    Text("دسترسی پایدار به فایل در دسترس نیست؛ ادامه فقط تا بسته‌شدن برنامه ممکن است.")
                }
            }
            state.resumeWarning?.let { message -> Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text("فریم‌های خوانده‌شده: ${state.decodedFrames}")
            state.checkpoint?.let { checkpoint -> Text("زمان فریم منبع: ${checkpoint.presentationTimeUs / 1_000_000} ثانیه؛ مهر زمانی فایل، نه تاریخ و ساعت واقعی.") }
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = videoImport::pause,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) { Text("توقف موقت") }
                        OutlinedButton(onClick = videoImport::cancel,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) { Text("لغو") }
                    }
                }
                DecodeStatus.STOPPING -> Text("در حال توقف رمزگشا…")
                DecodeStatus.PAUSED -> {
                    Text(if (state.checkpoint == null) "متوقف شده؛ ادامه از ابتدای فایل آغاز می‌شود."
                        else "متوقف شده؛ ادامه از ابتدا بازخوانی می‌کند و فریم‌های تا نقطهٔ قبلی را رد می‌کند. رسیدن به آن نقطه ممکن است زمان ببرد.")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = videoImport::startOrResume,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) { Text("ادامه") }
                        OutlinedButton(onClick = videoImport::cancel,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) { Text("لغو") }
                    }
                }
                DecodeStatus.COMPLETE -> {
                        Text("رمزگشایی فریم‌ها تمام شد.")
                        if (state.recognitionMode == VideoRecognitionMode.LOCAL_MODEL) {
                            if (state.recognized > 0) Button(onClick = showResults,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                                Text("نمایش پلاک‌های پیدا‌شده و خروجی ZIP")
                            }
                            else Text("در فریم‌های بررسی‌شده موردی برای بازبینی پیدا نشد.")
                        } else if (state.recognitionMode == VideoRecognitionMode.DECODE_ONLY) {
                            Text("فقط پیش‌نمایش انجام شد؛ هیچ آزمون تشخیص یا ثبت خودکار انجام نشد.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                }
                DecodeStatus.ERROR -> Text("برای تلاش دوباره، فایل ویدئو را انتخاب کنید.",
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                DecodeStatus.IDLE -> Button(onClick = videoImport::startOrResume,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("video_start"), shape = RoundedCornerShape(12.dp)) {
                    Text(if (state.previousImport == null) "شروع رمزگشایی فریم‌ها" else "پردازش دوباره از ابتدا")
                }
            }
            if (!busy && canDismissPreview(state.decodeStatus)) {
                OutlinedButton(
                    onClick = videoImport::cancel,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dismiss-local-preview"),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("بستن پیش‌نمایش و پاک‌کردن ورودی") }
            }
        }
    }
    if (featurePolicy.liveCameraEnabled) {
        GlassPanel {
            SectionLead(R.drawable.lpi_ic_camera, "دوربین گوشی")
            if (!com.example.iranplatereader.app.media.LocalModel.activationAllowed) {
                Text("حالت فعلی: فقط پیش‌نمایش؛ شمارندهٔ تشخیص فعال نیست.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!busy && state.decodeStatus != DecodeStatus.PAUSED && !com.example.iranplatereader.app.security.LocalIsAppLocked.current) LiveCameraPreview()
            else Text("در زمان قفل یا پردازش و توقف موقت ویدئو، دوربین گوشی فعال نیست.")
        }
    }
    OutlinedButton(onClick = showResults, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp)) { Text("سوابق ذخیره‌شده و بازبینی دستی") }
    GlassPanel {
        SectionLead(R.drawable.lpi_ic_plate, "مدل آفلاین")
        com.example.iranplatereader.app.media.ModelPicker(busy)
    }
    GlassPanel {
        com.example.iranplatereader.app.media.VideoProcessingOptionsPanel(videoImport)
    }
}

@Composable
private fun SettingsScreen(settings: ThemeSettings, saving: Boolean, save: (ThemeSettings) -> Unit, decode: DecodeStatus, videoImport: VideoImportViewModel) = Page("تنظیمات") {
    var tab by rememberSaveable { mutableStateOf("عمومی") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("عمومی", "تخلفات", "منابع ورودی", "حساب و قفل").chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { label ->
                    val selectedTab = tab == label
                    OutlinedButton(
                        onClick = { tab = label },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = selectedTab },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedTab) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            contentColor = if (selectedTab) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        ),
                    ) { Text(label, fontWeight = if (selectedTab) FontWeight.Bold else FontWeight.Normal) }
                }
            }
        }
    }
    when (tab) {
        "تخلفات" -> ViolationSettingsPanel()
        "منابع ورودی" -> SourceStatusPanel(decode)
        "حساب و قفل" -> GlassPanel { com.example.iranplatereader.app.security.LocalAppLockSettings() }
        else -> {
            GlassPanel { GeneralSettings(settings, saving, save) }
            GlassPanel { com.example.iranplatereader.app.media.VideoProcessingOptionsPanel(videoImport) }
        }
    }
}

@Composable
private fun GeneralSettings(settings: ThemeSettings, saving: Boolean, save: (ThemeSettings) -> Unit) {
    val context = LocalContext.current
    val pickerTheme = nativeTimePickerTheme(MaterialTheme.colorScheme.background.luminance() < 0.5f)
    var scheduleError by rememberSaveable { mutableStateOf<String?>(null) }
    // Native dialogs own a separate window. Keep at most one for this settings
    // composition and release it when navigation or recreation disposes the UI.
    var activePicker by remember(context) { mutableStateOf<TimePickerDialog?>(null) }
    DisposableEffect(context) {
        onDispose { activePicker?.dismiss() }
    }
    if (saving) Text("در حال ذخیره تنظیمات…")
    val modes = listOf(
        ThemeMode.SYSTEM to "پیروی از سیستم",
        ThemeMode.LIGHT to "روشن",
        ThemeMode.DARK to "تیره",
        ThemeMode.SCHEDULED to "زمان‌بندی",
    )
    Text("ظاهر برنامه", style = MaterialTheme.typography.titleMedium)
    modes.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pair.forEach { (mode, label) ->
                val selectedMode = settings.mode == mode
                OutlinedButton(
                    onClick = {
                        if (mode == ThemeMode.SCHEDULED &&
                            (settings.darkStart == null || settings.lightStart == null || settings.darkStart == settings.lightStart)
                        ) {
                            scheduleError = "ابتدا دو زمان متفاوت انتخاب کنید."
                        } else {
                            scheduleError = null
                            save(settings.copy(mode = mode))
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("theme_${mode.name}")
                        .semantics { selected = selectedMode },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (selectedMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        contentColor = if (selectedMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    ),
                ) { Text(if (selectedMode) "✓ $label" else label, textAlign = TextAlign.Center) }
            }
        }
    }
    scheduleError?.let { message ->
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth()
                .testTag("theme_schedule_error")
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Text("زمان‌بندی روشنایی", style = MaterialTheme.typography.titleSmall)
    fun chooseTime(dark: Boolean) {
        if (activePicker?.isShowing == true) return
        val now = Calendar.getInstance()
        val stored = if (dark) settings.darkStart else settings.lightStart
        val dialog = TimePickerDialog(
            context,
            pickerTheme,
            { _, hour, minute ->
                val value = hour * 60 + minute
                val other = if (dark) settings.lightStart else settings.darkStart
                if (settings.mode == ThemeMode.SCHEDULED && value == other) {
                    scheduleError = "زمان روشن و تیره باید متفاوت باشد."
                } else {
                    scheduleError = null
                    save(if (dark) settings.copy(darkStart = value) else settings.copy(lightStart = value))
                }
            },
            stored?.div(60) ?: now.get(Calendar.HOUR_OF_DAY),
            stored?.rem(60) ?: now.get(Calendar.MINUTE),
            true,
        )
        dialog.setOnDismissListener {
            if (activePicker === dialog) activePicker = null
        }
        activePicker = dialog
        dialog.show()
    }
    OutlinedButton(onClick = { chooseTime(true) }, enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dark-start"), shape = RoundedCornerShape(12.dp)) { Text("شروع حالت تیره: ${formatTime(settings.darkStart)}") }
    OutlinedButton(onClick = { chooseTime(false) }, enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("light-start"), shape = RoundedCornerShape(12.dp)) { Text("شروع حالت روشن: ${formatTime(settings.lightStart)}") }
    InfoCard("اطلاعات مدل", "وضعیت مدل را در بخش ورودی ببینید.")
}

@Composable
private fun AboutScreen() = Page("درباره") {
    val context = LocalContext.current
    var showLicense by rememberSaveable { mutableStateOf(false) }
    GlassPanel {
        SectionLead(R.drawable.lpi_ic_plate, "پلاک‌خوان ایرانی؛ پردازش آفلاین.")
        Text("فونت Vazirmatn تحت مجوز SIL Open Font License 1.1 عرضه شده است.")
        OutlinedButton(onClick = { showLicense = !showLicense }, modifier = Modifier.heightIn(min = 48.dp)) {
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
}

@Composable
private fun SectionLead(icon: Int, title: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
            shape = RoundedCornerShape(10.dp)) {
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
    }
}

/** Static high-opacity surface and one decorative edge; never alters media pixels. */
@Composable
private fun GlassPanel(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface.copy(alpha = .97f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun currentMinute(): Int = Calendar.getInstance().let {
    it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
}

private fun formatTime(minute: Int?): String =
    minute?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "انتخاب نشده"
