package com.example.iranplatereader.app.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeDialogThemeTest {
    @Test
    fun timePickerThemeMatchesSelectedAppearance() {
        assertEquals(android.R.style.Theme_Material_Dialog_Alert, nativeTimePickerTheme(true))
        assertEquals(android.R.style.Theme_Material_Light_Dialog_Alert, nativeTimePickerTheme(false))
    }
}
