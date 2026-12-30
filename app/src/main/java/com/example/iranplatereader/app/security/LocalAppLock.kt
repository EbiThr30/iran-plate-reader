package com.example.iranplatereader.app.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.iranplatereader.app.ui.system.OperationalStatusPanel
import com.example.iranplatereader.app.ui.system.OperationalStatusTone
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val PREFERENCES = "local_app_lock"
private const val ENABLED = "enabled"

private data class AppLockControls(
    val state: AppLockState,
    val error: String?,
    val authenticate: (AppLockRequest) -> Unit,
    val lockNow: () -> Unit,
    val openDeviceSecurity: () -> Unit,
)

private val LocalLockControls = compositionLocalOf<AppLockControls?> { null }
internal val LocalIsAppLocked = compositionLocalOf { false }

/** An opt-in local UI lock, not a cloud account or an additional data-encryption layer. */
@Composable
internal fun LocalAppLock(
    onLocked: () -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext
    val window = remember(context) { context.hostActivity()?.window }
    val manager = remember(app) { app.getSystemService(KeyguardManager::class.java) }
    val preferences = remember(app) { app.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val pauseProtectedWork by rememberUpdatedState(onLocked)
    fun secureDevice(): Boolean = manager?.isDeviceSecure == true
    var state by remember(preferences, manager) {
        mutableStateOf(AppLockState(preferences.getBoolean(ENABLED, false)).withDeviceSecurity(secureDevice()))
    }
    var error by remember { mutableStateOf<String?>(null) }
    // Preserve navigation and active ActivityResult contracts after first unlock. The locked
    // presentation masks content, removes its accessibility semantics and takes window focus.
    var hasMountedContent by remember { mutableStateOf(!state.locked) }

    fun update(next: AppLockState) {
        val becameLocked = !state.locked && next.locked
        state = next
        if (!next.locked) hasMountedContent = true
        if (becameLocked) pauseProtectedWork()
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val secure = secureDevice()
        val before = state
        val next = before.credentialResult(result.resultCode == Activity.RESULT_OK, secure)
        if (next.enabled == before.enabled || preferences.edit().putBoolean(ENABLED, next.enabled).commit()) {
            update(next)
        } else {
            update(before.credentialResult(granted = false, secureNow = secure))
            error = "ذخیرهٔ تنظیم قفل انجام نشد."
        }
    }

    fun authenticate(request: AppLockRequest) {
        error = null
        val secure = secureDevice()
        val ready = state.withDeviceSecurity(secure)
        val next = ready.begin(request)
        update(next)
        if (next == ready) return
        try {
            val intent = manager?.confirmCredential()
            if (intent != null) {
                launcher.launch(intent)
            } else {
                update(next.credentialResult(granted = false, secureNow = secureDevice()))
                error = "احراز هویت دستگاه در دسترس نیست."
            }
        } catch (_: RuntimeException) {
            update(next.credentialResult(granted = false, secureNow = secureDevice()))
            error = "باز کردن صفحهٔ احراز هویت دستگاه انجام نشد."
        }
    }

    fun openDeviceSecurity() {
        error = null
        try {
            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        } catch (_: RuntimeException) {
            error = "تنظیمات امنیت دستگاه را مستقیماً باز کنید."
        }
    }

    DisposableEffect(lifecycle, manager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> update(state.withDeviceSecurity(secureDevice()))
                Lifecycle.Event.ON_STOP -> update(state.background())
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    DisposableEffect(window, state.enabled) {
        val flag = WindowManager.LayoutParams.FLAG_SECURE
        val ownsFlag = state.enabled && window != null && window.attributes.flags and flag == 0
        if (ownsFlag) window?.addFlags(flag)
        onDispose { if (ownsFlag) window?.clearFlags(flag) }
    }

    val controls = AppLockControls(state, error, ::authenticate, { update(state.background()) }, ::openDeviceSecurity)
    Box(Modifier.fillMaxSize()) {
        if (hasMountedContent) {
            CompositionLocalProvider(LocalLockControls provides controls, LocalIsAppLocked provides state.locked) {
                val accessibility = if (state.locked) Modifier.clearAndSetSemantics { } else Modifier
                Box(
                    Modifier.fillMaxSize().drawWithContent { if (!state.locked) drawContent() }.then(accessibility),
                ) { content() }
            }
        }
        if (state.locked) LockedAppDialog(controls)
    }
}

@Suppress("DEPRECATION")
private fun KeyguardManager.confirmCredential(): Intent? =
    createConfirmDeviceCredentialIntent("باز کردن قفل پلاک‌خوان", "با رمز، الگو یا PIN دستگاه تأیید کنید.")

private fun Context.hostActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        val base = current.baseContext
        if (base === current) return null
        current = base
    }
    return current as? Activity
}

@Composable
private fun LockedAppDialog(controls: AppLockControls) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            securePolicy = SecureFlagPolicy.SecureOn,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("پلاک‌خوان قفل است", style = MaterialTheme.typography.titleLarge)
                        if (controls.state.deviceSecure) {
                            Text("برای دیدن داده‌ها، هویت خود را با قفل دستگاه تأیید کنید.")
                            Button(
                                onClick = { controls.authenticate(AppLockRequest.UNLOCK) },
                                enabled = controls.state.request == null,
                            ) { Text("باز کردن قفل") }
                        } else {
                            Text("قفل امن دستگاه موجود نیست. برای دسترسی، ابتدا در تنظیمات Android آن را فعال کنید.")
                            OutlinedButton(onClick = controls.openDeviceSecurity) { Text("تنظیمات امنیت دستگاه") }
                        }
                        controls.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

/** Place in the existing settings route; null when a host deliberately omits LocalAppLock. */
@Composable
internal fun LocalAppLockSettings() {
    val controls = LocalLockControls.current ?: return
    val state = controls.state
    val control = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("قفل محلی برنامه", style = MaterialTheme.typography.titleMedium)
        OperationalStatusPanel(
            title = if (state.enabled) "قفل روشن" else "قفل خاموش",
            detail = if (state.enabled) "روشن است. با ترک برنامه، داده‌ها تا تأیید دوباره پنهان می‌شوند."
            else "خاموش است. برای محافظت از داده‌ها می‌توانید از قفل امن دستگاه استفاده کنید.",
            tone = if (state.enabled) OperationalStatusTone.NEUTRAL else OperationalStatusTone.ATTENTION,
            announceChanges = true,
        )
        if (state.enabled) {
            OutlinedButton(modifier = control, onClick = controls.lockNow, enabled = state.request == null) { Text("همین حالا قفل کن") }
            OutlinedButton(
                modifier = control,
                onClick = { controls.authenticate(AppLockRequest.DISABLE) },
                enabled = state.request == null,
            ) { Text("غیرفعال کردن قفل") }
        } else if (state.deviceSecure) {
            OutlinedButton(
                modifier = control,
                onClick = { controls.authenticate(AppLockRequest.ENABLE) },
                enabled = state.request == null,
            ) { Text("فعال کردن قفل برنامه") }
        } else {
            OutlinedButton(modifier = control, onClick = controls.openDeviceSecurity) { Text("تنظیم قفل امن دستگاه") }
        }
        controls.error?.let {
            OperationalStatusPanel("خطای قفل", it, tone = OperationalStatusTone.ERROR, announceChanges = true)
        }
    }
}
