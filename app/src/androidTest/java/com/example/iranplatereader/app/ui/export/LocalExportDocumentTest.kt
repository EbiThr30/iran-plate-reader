package com.example.iranplatereader.app.ui.export

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalExportDocumentTest {
    @Test
    fun exportRequestsLocalDestinationWithoutChangingFileTypeOrName() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mime = "text/csv"
        val name = "synthetic.csv"
        val intent = LocalExportDocument(mime).createIntent(context, name)
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
        assertEquals(mime, intent.type)
        assertEquals(name, intent.getStringExtra(Intent.EXTRA_TITLE))
        assertTrue(intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false))
    }
}
