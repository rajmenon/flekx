package com.flekx.app.data.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.flekx.app.domain.engine.CompletedPushUpSet
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class PushUpSnapshotSaver @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * Renders an OLED proof banner onto [sourceBitmap] (total reps / goal, set breakdown, date)
     * and saves it as a JPEG inside `Pictures/Flekx`.
     */
    suspend fun savePushUpSnapshot(
        sourceBitmap: Bitmap,
        sets: List<CompletedPushUpSet>,
        totalReps: Int,
        goalReps: Int = 100,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val maxDim = 1280
            val scale = if (maxOf(sourceBitmap.width, sourceBitmap.height) > maxDim) {
                maxDim.toFloat() / maxOf(sourceBitmap.width, sourceBitmap.height).toFloat()
            } else {
                1f
            }
            val outW = (sourceBitmap.width * scale).toInt().coerceAtLeast(320)
            val outH = (sourceBitmap.height * scale).toInt().coerceAtLeast(320)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(sourceBitmap, outW, outH, true)
            } else {
                sourceBitmap
            }

            val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            canvas.drawBitmap(scaled, 0f, 0f, null)

            // Draw sleek OLED summary banner at bottom
            val pad = outW * 0.045f
            val bannerH = (outH * 0.22f).coerceIn(130f, 230f)
            val bannerTop = outH - bannerH - pad
            val rect = RectF(pad, bannerTop, outW - pad, outH - pad)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D90E1114")
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D6FF1E")
                style = Paint.Style.STROKE
                strokeWidth = (outW * 0.004f).coerceAtLeast(2f)
            }
            canvas.drawRoundRect(rect, 24f, 24f, bgPaint)
            canvas.drawRoundRect(rect, 24f, 24f, borderPaint)

            val limePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D6FF1E")
                textSize = bannerH * 0.145f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F3F6F8")
                textSize = bannerH * 0.29f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A7B1BC")
                textSize = bannerH * 0.15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
            val textX = rect.left + pad * 0.7f
            canvas.drawText("FLEKX · AI PUSH-UP LOG", textX, rect.top + bannerH * 0.27f, limePaint)
            canvas.drawText("$totalReps / $goalReps REPS · ${sets.size} SETS", textX, rect.top + bannerH * 0.59f, mainPaint)

            val setSummary = sets.joinToString("  ·  ") { "S${it.setNumber}: ${it.reps}" }
            val footer = if (setSummary.isNotEmpty()) "$setSummary   |   $dateStr" else dateStr
            canvas.drawText(footer, textX, rect.top + bannerH * 0.84f, subPaint)

            val fileName = "flekx_pushups_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Flekx")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore image entry.")

            try {
                resolver.openOutputStream(uri)?.use { stream ->
                    output.compress(Bitmap.CompressFormat.JPEG, 92, stream)
                } ?: error("Could not open image output stream.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            } finally {
                output.recycle()
                if (scaled !== sourceBitmap) scaled.recycle()
            }

            uri
        }
    }
}
