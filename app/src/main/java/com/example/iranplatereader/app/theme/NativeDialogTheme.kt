package com.example.iranplatereader.app.theme

/** Native dialogs do not inherit the Compose application's Material color scheme. */
internal fun nativeTimePickerTheme(dark: Boolean): Int =
    if (dark) android.R.style.Theme_Material_Dialog_Alert
    else android.R.style.Theme_Material_Light_Dialog_Alert
