package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import androidx.room.withTransaction
import com.example.iranplatereader.core.database.*
import com.example.iranplatereader.core.model.SourceKind
import java.io.Closeable
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.*

/** One serial, plate-only session. A matching string suppresses repeated entries
 * within this input. No vehicle classification or auto-confirmation is inferred. */
internal class PlateSession(private val kind: SourceKind, private val locator: String? = null) {
    private val project = UUID.randomUUID().toString()
    private val now = Instant.now()
    private val seen = mutableSetOf<String>()
    val count get() = seen.size

    suspend fun record(db: PlateReaderDatabase, store: EvidenceStore, bitmap: Bitmap, ticks: Long, reading: Reading) {
        if (reading.text in seen) return
        val b = reading.box
        val x = (b.x-b.w/2).toInt().coerceIn(0,bitmap.width-1)
        val y = (b.y-b.h/2).toInt().coerceIn(0,bitmap.height-1)
        val right = (b.x+b.w/2).toInt().coerceIn(x+1,bitmap.width)
        val bottom = (b.y+b.h/2).toInt().coerceIn(y+1,bitmap.height)
        val crop = Bitmap.createBitmap(bitmap,x,y,right-x,bottom-y)
        val track = UUID.randomUUID().toString()
        val observation = UUID.randomUUID().toString()
        val result = UUID.randomUUID().toString()
        val name = (if (kind == SourceKind.VIDEO_FILE) "ویدئو " else "دوربین ") + now
        val status = "needs_review"
        val score = reading.confidence.toDouble()
        val text = reading.text
        // Complete the paired files and DB transaction together even if the UI leaves.
        withContext(NonCancellable + Dispatchers.IO) {
            val frameId = store.save(bitmap)
            try {
                val cropId = store.save(crop)
                try {
                    db.withTransaction {
                        if (seen.isEmpty()) {
                            db.projectDao().insert(ProjectEntity(project,name,now.epochSecond,now.nano,
                                kind.name,locator,1,1_000_000))
                            db.batchDao().upsert(BatchEntity(project,name,project,now.epochSecond,now.nano))
                        }
                        db.vehicleTrackDao().upsert(VehicleTrackEntity(track,project,ticks,ticks,1,1_000_000,1))
                        db.plateObservationDao().upsert(PlateObservationEntity(observation,track,ticks,
                            1,1_000_000,text,text,score,status))
                        db.vehicleResultDao().upsert(VehicleResultEntity(result,track,observation,
                            text,text,text,score,status,null,null,
                            frameImageId=frameId.toString(),cropImageId=cropId.toString()))
                        db.plateEntryDao().upsert(PlateEntryEntity(UUID.randomUUID().toString(),project,track,result))
                    }
                } catch (e: Exception) {
                    store.delete(cropId)
                    throw e
                }
            } catch (e: Exception) {
                store.delete(frameId)
                throw e
            } finally { if (crop !== bitmap) crop.recycle() }
            seen += text
        }
    }
}

internal class PlateProcessor(context: Context, private val session: PlateSession) : Closeable {
    private val store = EvidenceStore(context)
    private val db = PlateReaderDatabase.create(context.applicationContext)
    private val model = LocalModel.open(context)
    private var last: Long? = null
    fun due(timeUs: Long) = last?.let { timeUs - it >= 200_000L } ?: true
    suspend fun process(bitmap: Bitmap, timeUs: Long): Int {
        last = timeUs
        for (r in model.predict(bitmap)) {
            currentCoroutineContext().ensureActive()
            session.record(db,store,bitmap,timeUs,r)
        }
        return session.count
    }
    override fun close() {
        try { model.close() } finally { db.close() }
    }
}
