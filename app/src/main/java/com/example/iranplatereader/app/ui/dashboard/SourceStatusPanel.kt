package com.example.iranplatereader.app.ui.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.iranplatereader.R
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.iranplatereader.app.media.DecodeStatus

/** Hardware presence and processing state are not camera connections or GPS fixes. */
internal fun phoneSourceLabel(hasCamera: Boolean, permissionGranted: Boolean, decoding: DecodeStatus): String = when {
    !hasCamera -> "سخت‌افزار دوربین در دسترس نیست"
    decoding in setOf(DecodeStatus.RUNNING, DecodeStatus.STOPPING, DecodeStatus.PAUSED) ->
        "متوقف تا پایان یا لغو پردازش ویدئو"
    !permissionGranted -> "برای شروع، اجازهٔ دوربین لازم است"
    else -> "آمادهٔ شروع دستی؛ در حال ضبط نیست"
}

internal fun videoSourceLabel(status: DecodeStatus): String = when (status) {
    DecodeStatus.IDLE -> "آمادهٔ انتخاب فایل"
    DecodeStatus.RUNNING -> "در حال پردازش فایل"
    DecodeStatus.STOPPING -> "در حال توقف"
    DecodeStatus.PAUSED -> "متوقف موقت"
    DecodeStatus.COMPLETE -> "پردازش پایان یافته"
    DecodeStatus.ERROR -> "خطا؛ انتخاب دوبارهٔ فایل"
}

internal fun gpsSystemLabel(enabled: Boolean?): String = when (enabled) {
    true -> "مکان‌یابی دستگاه روشن است؛ مکان ثبت نمی‌شود"
    false -> "مکان‌یابی دستگاه خاموش است؛ مکان ثبت نمی‌شود"
    null -> "وضعیت مکان‌یابی نامشخص؛ مکان ثبت نمی‌شود"
}

@Composable
internal fun SourceStatusPanel(decode: DecodeStatus, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    val gpsEnabled = runCatching {
        context.getSystemService(LocationManager::class.java)?.isLocationEnabled
    }.getOrNull()
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface.copy(alpha = .97f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("وضعیت منابع ورودی", style = MaterialTheme.typography.titleMedium)
            SourceLine(R.drawable.lpi_ic_camera, "دوربین گوشی: ${phoneSourceLabel(hasCamera, cameraGranted, decode)}")
            SourceLine(R.drawable.lpi_ic_video, "ویدئو: ${videoSourceLabel(decode)}")
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant,
                contentColor = colors.onSurfaceVariant) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("دوربین خارجی / شبکه‌ای: در این نسخه متصل نمی‌شود", style = MaterialTheme.typography.bodyMedium)
                    Text("GPS: ${gpsSystemLabel(gpsEnabled)}", style = MaterialTheme.typography.bodyMedium)
                    Text("GPS شواهد: غیرفعال؛ هیچ مختصاتی ذخیره یا ارسال نمی‌شود", style = MaterialTheme.typography.bodyMedium)
                    Text("سرور: غیرفعال • برنامه آفلاین", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun SourceLine(icon: Int, label: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}
