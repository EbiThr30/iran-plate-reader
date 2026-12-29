package com.example.iranplatereader.app.ui.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    OutlinedCard(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("وضعیت منابع ورودی", style = MaterialTheme.typography.titleMedium)
            Text("دوربین گوشی: ${phoneSourceLabel(hasCamera, cameraGranted, decode)}")
            Text("ویدئو: ${videoSourceLabel(decode)}")
            Text("دوربین خارجی / شبکه‌ای: در این نسخه متصل نمی‌شود")
            Text("GPS: ${gpsSystemLabel(gpsEnabled)}")
            Text("GPS شواهد: غیرفعال؛ هیچ مختصاتی ذخیره یا ارسال نمی‌شود")
            Text("سرور: غیرفعال • برنامه آفلاین")
        }
    }
}
