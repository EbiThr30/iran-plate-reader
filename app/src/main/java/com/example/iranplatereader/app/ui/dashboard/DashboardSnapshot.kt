package com.example.iranplatereader.app.ui.dashboard

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.iranplatereader.app.media.DecodeStatus
import com.example.iranplatereader.app.media.VideoImportState
import com.example.iranplatereader.app.media.VideoRecognitionMode
import kotlinx.coroutines.CancellationException

internal data class DashboardSnapshot(
    val counts: List<Number?>? = null,
    val loading: Boolean = true,
    val loadError: Boolean = false,
)

internal fun dashboardDecoding(decode: DecodeStatus): Boolean =
    decode == DecodeStatus.RUNNING || decode == DecodeStatus.STOPPING

/** One local-history read per explicit trigger. Live frame updates only recompose the
 * session counters and never restart this effect. No periodic history scan is used. */
@Composable
internal fun rememberDashboardSnapshot(
    foreground: Boolean,
    decode: DecodeStatus,
    refreshRequest: Int,
    load: suspend (decoding: Boolean) -> List<Number?>,
): DashboardSnapshot {
    var snapshot by remember { mutableStateOf(DashboardSnapshot()) }
    val currentLoad by rememberUpdatedState(load)
    LaunchedEffect(foreground, decode, refreshRequest) {
        if (!foreground) {
            // Never present an old foreground snapshot as current after return.
            snapshot = DashboardSnapshot()
            return@LaunchedEffect
        }
        snapshot = snapshot.copy(loading = true, loadError = false)
        try {
            snapshot = DashboardSnapshot(counts = currentLoad(dashboardDecoding(decode)), loading = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            snapshot = DashboardSnapshot(loading = false, loadError = true)
        }
    }
    return snapshot
}

/** Current/last decode session's counters already produced by the ViewModel, not estimates of
 * saved-history totals, model accuracy, or independently detected vehicles. */
@Composable
internal fun DashboardLiveStats(state: VideoImportState) {
    if (!dashboardDecoding(state.decodeStatus)) return
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Text("پردازش همین ویدئو (زنده)", style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.testTag("dashboard_live_session"))
    Text("فریم‌های خوانده‌شده در این ویدئو: ${state.decodedFrames}", color = color,
        modifier = Modifier.testTag("dashboard_live_frames"))
    Text(when (state.recognitionMode) {
        VideoRecognitionMode.LOCAL_MODEL -> "گروه‌های ثبت‌شده برای بازبینی در این ویدئو: ${state.recognized}"
        VideoRecognitionMode.DECODE_ONLY -> "فقط رمزگشایی؛ تشخیص پلاک اجرا نشده است."
        VideoRecognitionMode.NOT_STARTED -> "مدل تشخیص در حال بررسی است."
    }, color = color, modifier = Modifier.testTag("dashboard_live_records"))
    Text("آمار کلی زنده نیست؛ آخرین شمارش از حافظهٔ محلی است؛ برای خواندن دوباره «به‌روزرسانی آمار» را بزنید.",
        color = color, style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.testTag("dashboard_snapshot_notice"))
}
