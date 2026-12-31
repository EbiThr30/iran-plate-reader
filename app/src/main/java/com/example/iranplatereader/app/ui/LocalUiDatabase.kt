package com.example.iranplatereader.app.ui

import android.content.Context
import com.example.iranplatereader.core.database.PlateReaderDatabase

/**
 * One default Room handle for the application's local UI routes. A navigation
 * transition or Activity recreation can cancel a suspending query without
 * synchronously joining its database work; never close this handle from a
 * composable's disposal. Room serializes its transactions for this process.
 *
 * The application context is retained, not an Activity. Explicit test/other
 * database handles still use the existing factory and retain caller ownership.
 */
internal object LocalUiDatabase {
    @Volatile private var instance: PlateReaderDatabase? = null

    fun get(context: Context): PlateReaderDatabase = instance ?: synchronized(this) {
        instance ?: PlateReaderDatabase.create(context.applicationContext).also { instance = it }
    }
}
