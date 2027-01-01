package com.example.iranplatereader.app.ui.export

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts

/** Request local-only destinations; an external provider may still sync independently. */
internal class LocalExportDocument(mimeType: String) : ActivityResultContracts.CreateDocument(mimeType) {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}
