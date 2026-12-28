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

/** One serial session per input. Match by recent geometry, never just text. */
internal class PlateSession(private val kind: SourceKind, private val locator: String? = null) {
    private val project = UUID.randomUUID().toString()
    private val now = Instant.now()
    private class Active(
        val id: String, val result: String, var last: Long, var best: Reading, var box: Hit,
    )
    private val active = mutableListOf<Active>()
    var count = 0
        private set

    suspend fun record(db: PlateReaderDatabase, store: EvidenceStore, bitmap: Bitmap, ticks: Long, reading: Reading) {
        val b = reading.box
        active.removeAll { ticks - it.last > 1_500_000L || ticks < it.last }
        val candidates = active.filter { ticks > it.last && it.box.overlaps(b) &&
            (!reading.valid || !it.best.valid || it.best.text.zip(reading.text).count { (a,b) -> a != b } <= 1) }
        val previous = candidates.singleOrNull()
        val track = previous?.id ?: UUID.randomUUID().toString()
        val result = previous?.result ?: UUID.randomUUID().toString()
        val observation = UUID.randomUUID().toString()
        val status = "needs_review"
        val score = reading.confidence.toDouble()
        val text = reading.text
        suspend fun append() {
            val old = db.vehicleTrackDao().findById(track)
            db.vehicleTrackDao().upsert(VehicleTrackEntity(track,project,old?.firstSeenTicks ?: ticks,
                ticks,1,1_000_000,(old?.observationCount ?: 0) + 1))
            db.plateObservationDao().upsert(PlateObservationEntity(observation,track,ticks,
                1,1_000_000,text,text.takeIf { reading.valid },score,status))
        }
        if (previous != null && ((!reading.valid && previous.best.valid) ||
            (reading.valid == previous.best.valid && reading.confidence <= previous.best.confidence))) {
            db.withTransaction { append() }
            previous.last = ticks
            previous.box = b
            return
        }
        val x = (b.x-b.w/2).toInt().coerceIn(0,bitmap.width-1)
        val y = (b.y-b.h/2).toInt().coerceIn(0,bitmap.height-1)
        val right = (b.x+b.w/2).toInt().coerceIn(x+1,bitmap.width)
        val bottom = (b.y+b.h/2).toInt().coerceIn(y+1,bitmap.height)
        val crop = Bitmap.createBitmap(bitmap,x,y,right-x,bottom-y)
        val name = (if (kind == SourceKind.VIDEO_FILE) "ویدئو " else "دوربین ") + now
        // Complete the paired files and DB transaction together even if the UI leaves.
        withContext(NonCancellable + Dispatchers.IO) {
            val superseded = previous?.let { db.vehicleResultDao().findById(result) }
            val frameId = store.save(bitmap)
            try {
                val cropId = store.save(crop)
                try {
                    db.withTransaction {
                        if (count == 0) {
                            db.projectDao().insert(ProjectEntity(project,name,now.epochSecond,now.nano,
                                kind.name,locator,1,1_000_000))
                            db.batchDao().upsert(BatchEntity(project,name,project,now.epochSecond,now.nano))
                        }
                        append()
                        db.vehicleResultDao().upsert(VehicleResultEntity(result,track,observation,
                            text,text.takeIf { reading.valid },text.takeIf { reading.valid },score,status,null,null,
                            frameImageId=frameId.toString(),cropImageId=cropId.toString()))
                        if (previous == null) db.plateEntryDao().upsert(PlateEntryEntity(UUID.randomUUID().toString(),project,track,result))
                    }
                } catch (e: Exception) {
                    store.delete(cropId)
                    throw e
                }
            } catch (e: Exception) {
                store.delete(frameId)
                throw e
            } finally { if (crop !== bitmap) crop.recycle() }
            if (previous == null) {
                active += Active(track,result,ticks,reading,b)
                count++
            } else {
                for (id in listOfNotNull(superseded?.frameImageId, superseded?.cropImageId)) {
                    try {
                        store.delete(com.example.iranplatereader.core.export.EvidenceImageId(UUID.fromString(id)))
                    } catch (_: java.io.IOException) { /* committed replacement remains valid */ }
                }
                previous.best = reading
                previous.last = ticks
                previous.box = b
            }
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
