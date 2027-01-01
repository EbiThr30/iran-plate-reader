package com.example.iranplatereader.app.media

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.app.ui.batch.reviewPlateParts
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.model.SourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Explicit opt-in only. Uses native host graphics and the production Kotlin pipeline. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlatrixHostTest {
    private val dir = File(requireNotNull(System.getenv("PLATRIX_PROBE_DIR")))
    private fun session(asset: PinnedAsset): OrtSession {
        val bytes = dir.resolve(asset.name).inputStream().use(asset::snapshot)
        return OrtSession.SessionOptions().use {
            it.setIntraOpNumThreads(2)
            OrtEnvironment.getEnvironment().createSession(bytes, it)
        }
    }

    private fun scene(i: Int, expected: String): Bitmap {
        val image = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        image.eraseColor(Color.rgb(69, 69, 69))
        if (i == 0) return image
        val canvas = Canvas(image)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.translate(120f + 65*i, 340f)
        canvas.scale((200+24*i)/420f, (44+5*i)/90f)
        canvas.drawRect(0f,0f,420f,90f,paint)
        paint.color = Color.WHITE
        canvas.drawRect(4f,4f,416f,86f,paint)
        paint.color = Color.BLUE
        canvas.drawRect(4f,4f,35f,86f,paint)
        paint.color = Color.BLACK
        canvas.drawRect(330f,0f,333f,90f,paint)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 54f
        expected.forEachIndexed { j, ch ->
            val glyph = if (ch.isDigit()) '۰' + ch.digitToInt() else ch
            canvas.drawText(glyph.toString(), 42f+j*48, 67f, paint)
        }
        return image
    }

    // Separate sessions keep scales independent of the application's temporal voting.
    private fun verifyCard(frame: Bitmap, reading: Reading, index: Int) = runBlocking(Dispatchers.IO) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/$index")
            session.recordFrame(db, store, frame, 0, listOf(reading))
            val repository = RoomBatchRepository(db, store)
            val card = repository.load(db.batchDao().getAll().single().id).records.single()
            check(card.entry.reviewStatus == "needs_review" && card.entry.manualPlateText == null)
            check(card.plate == reading.text)
            val (prefix, letter, serial, region) = requireNotNull(reviewPlateParts(card.plate))
            check("$prefix$letter$serial$region" == reading.text)
            println("synthetic card=$index slots=$prefix/$letter/$serial/$region status=needs_review")
        } finally {
            db.close()
        }
    }

    @Test fun syntheticPredictions() {
        session(BundledModels.detector).use { detector ->
            session(BundledModels.reader).use { reader ->
                val engine = PlatrixEngine(detector, reader)
                engine.probe()
                var hits = 0
                var exact = 0
                var cards = 0
                val expected = "12ب34567"
                for (i in 0..8) {
                    val frame = scene(i, expected)
                    val results = try {
                        engine.predict(frame, true).also { outputs ->
                            outputs.singleOrNull()?.takeIf { it.valid }?.let {
                                verifyCard(frame, it, i)
                                cards++
                            }
                        }
                    } finally { frame.recycle() }
                    println("synthetic frame=$i outputs=" + results.map { it.text to it.valid })
                    if (i == 0) check(results.isEmpty())
                    else {
                        if (results.isNotEmpty()) hits++
                        if (results.singleOrNull()?.let { it.valid && it.text == expected } == true) exact++
                    }
                }
                println("Synthetic host only. Same label, eight scales. Detected=$hits exact=$exact cards=$cards")
                check(cards > 0 && hits > 0 && PlatrixTimings.latest?.reader?.summary() != null)
            }
        }
    }
}
