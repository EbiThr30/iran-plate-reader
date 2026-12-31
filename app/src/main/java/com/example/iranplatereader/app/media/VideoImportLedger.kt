package com.example.iranplatereader.app.media

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** A decode-only run never claims a results batch. The content hash, not the URI, identifies a file. */
data class CompletedVideoImport(val projectId: String?, val recognized: Int, val decodedFrames: Long)

/** Private append-only history. Open only during selection and completion on the IO dispatcher. */
internal class VideoImportLedger(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "video_import_history.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE completed (
            id INTEGER PRIMARY KEY, digest TEXT NOT NULL, project TEXT,
            recognized INTEGER NOT NULL, frames INTEGER NOT NULL, completed_ms INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX completed_source ON completed(digest, id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Unsupported video history version")

    fun record(digest: String, run: CompletedVideoImport) {
        require(run.decodedFrames > 0 && run.recognized >= 0)
        require((run.projectId != null) == (run.recognized > 0))
        writableDatabase.execSQL(
            "INSERT INTO completed(digest, project, recognized, frames, completed_ms) VALUES(?,?,?,?,?)",
            arrayOf<Any?>(digest, run.projectId, run.recognized, run.decodedFrames, System.currentTimeMillis()),
        )
    }

    // Prefer a previous results batch over a newer decode-only pass of the same bytes.
    fun previous(digest: String): CompletedVideoImport? = readableDatabase.rawQuery(
        """SELECT project, recognized, frames FROM completed WHERE digest = ?
           ORDER BY project IS NOT NULL DESC, id DESC LIMIT 1""", arrayOf(digest),
    ).use { cursor ->
        if (cursor.moveToFirst()) CompletedVideoImport(cursor.getString(0), cursor.getInt(1), cursor.getLong(2))
        else null
    }
}
