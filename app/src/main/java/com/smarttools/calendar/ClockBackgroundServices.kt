package com.smarttools.calendar

import android.app.AlarmManager
import android.app.PendingIntent
import android.service.wallpaper.WallpaperService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Path
import androidx.exifinterface.media.ExifInterface
import android.graphics.RectF
import android.net.Uri
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.SurfaceHolder
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class GoldenClockWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = GoldenClockEngine()

    private inner class GoldenClockEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var photoBitmap: Bitmap? = null
        private var loadedPhotoUri: String? = null
        private var visible = false
        private val drawTask = object : Runnable {
            override fun run() {
                drawClock()
                if (visible) handler.postDelayed(this, 1000L)
            }
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            handler.removeCallbacks(drawTask)
            if (visible) handler.post(drawTask)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            loadClockPhoto(width, height)
            drawClock()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(drawTask)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawTask)
            photoBitmap?.recycle()
            photoBitmap = null
            super.onDestroy()
        }

        private fun drawClock() {
            val holder = surfaceHolder
            val currentPhotoUri = this@GoldenClockWallpaperService
                .getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
                .getString("clock_photo_uri", null)
            if (currentPhotoUri != loadedPhotoUri) {
                val frame = holder.surfaceFrame
                loadClockPhoto(frame.width().coerceAtLeast(1), frame.height().coerceAtLeast(1))
            }
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) render(canvas)
            } catch (_: Exception) {
            } finally {
                val lockedCanvas = canvas
                if (lockedCanvas != null) runCatching { holder.unlockCanvasAndPost(lockedCanvas) }
            }
        }

        private fun loadClockPhoto(targetWidth: Int, targetHeight: Int) {
            val prefs = this@GoldenClockWallpaperService.getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
            val uriText = prefs.getString("clock_photo_uri", null)
            if (uriText == loadedPhotoUri && photoBitmap != null) return
            loadedPhotoUri = uriText
            if (uriText == null) {
                photoBitmap?.recycle()
                photoBitmap = null
                return
            }
            val decoded = runCatching {
                val uri = Uri.parse(uriText)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid image dimensions" }

                // Keep wallpaper decoding bounded on phones with limited memory.
                val safeWidth = targetWidth.coerceIn(1, 2048)
                val safeHeight = targetHeight.coerceIn(1, 2048)
                var sample = 1
                while (bounds.outWidth / sample > safeWidth * 2 ||
                    bounds.outHeight / sample > safeHeight * 2 ||
                    (bounds.outWidth.toLong() / sample) * (bounds.outHeight.toLong() / sample) > 8_000_000L
                ) {
                    sample *= 2
                }

                val orientation = runCatching {
                    contentResolver.openInputStream(uri)?.use { input ->
                        ExifInterface(input).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val raw = contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, options)
                } ?: error("Image could not be decoded")

                val matrix = Matrix()
                when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        matrix.setRotate(90f)
                        matrix.postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        matrix.setRotate(-90f)
                        matrix.postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
                }
                if (orientation == ExifInterface.ORIENTATION_NORMAL ||
                    orientation == ExifInterface.ORIENTATION_UNDEFINED
                ) raw else {
                    val corrected = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                    if (corrected !== raw) raw.recycle()
                    corrected
                }
            }.getOrNull()

            photoBitmap?.recycle()
            photoBitmap = decoded
        }

        private fun render(canvas: Canvas) {
            val w = canvas.width.toFloat()
            val h = canvas.height.toFloat()
            val prefs = this@GoldenClockWallpaperService.getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
            val style = prefs.getString("wallpaper_style", "GOLD") ?: "GOLD"
            val now = LocalDateTime.now()
            val cx = w / 2f
            val cy = h * 0.39f
            val radius = min(w * 0.40f, h * 0.285f)
            val bg: Int
            val face: Int
            val accent: Int
            val minor: Int
            val hourColor: Int
            val minuteColor: Int
            val secondColor: Int
            when (style) {
                "SILVER" -> { bg=Color.rgb(8,14,22); face=Color.rgb(36,47,59); accent=Color.rgb(224,235,245); minor=Color.rgb(135,160,180); hourColor=Color.WHITE; minuteColor=Color.rgb(210,225,238); secondColor=Color.rgb(80,190,255) }
                "NEON" -> { bg=Color.rgb(3,8,18); face=Color.rgb(8,20,35); accent=Color.rgb(0,235,255); minor=Color.rgb(0,115,160); hourColor=Color.rgb(0,255,220); minuteColor=Color.rgb(120,180,255); secondColor=Color.rgb(255,55,190) }
                "CLASSIC" -> { bg=Color.rgb(25,18,13); face=Color.rgb(224,205,165); accent=Color.rgb(100,55,25); minor=Color.rgb(145,105,65); hourColor=Color.rgb(65,35,20); minuteColor=Color.rgb(85,50,25); secondColor=Color.rgb(170,35,25) }
                "MIDNIGHT" -> { bg=Color.rgb(4,5,15); face=Color.rgb(19,20,43); accent=Color.rgb(160,130,255); minor=Color.rgb(83,76,145); hourColor=Color.rgb(220,210,255); minuteColor=Color.rgb(170,160,255); secondColor=Color.rgb(255,100,180) }
                "SPORT" -> { bg=Color.rgb(10,16,13); face=Color.rgb(27,38,31); accent=Color.rgb(170,255,80); minor=Color.rgb(80,135,65); hourColor=Color.WHITE; minuteColor=Color.rgb(205,240,190); secondColor=Color.rgb(255,90,55) }
                else -> { bg=Color.rgb(8,13,23); face=Color.rgb(25,29,39); accent=Color.rgb(255,211,120); minor=Color.rgb(157,118,45); hourColor=Color.rgb(255,215,120); minuteColor=Color.rgb(255,230,166); secondColor=Color.rgb(255,101,79) }
            }
            canvas.drawColor(bg)
            paint.alpha = 255
            paint.style = Paint.Style.FILL
            paint.setShadowLayer(radius * .06f, 0f, radius * .035f, Color.BLACK)
            paint.color = face
            canvas.drawCircle(cx, cy, radius, paint)
            paint.clearShadowLayer()

            // The selected photo is a clock-face texture only; never paint it over the phone wallpaper.
            photoBitmap?.let { bitmap ->
                if (!bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                    val saveCount = canvas.save()
                    val faceClip = Path().apply { addCircle(cx, cy, radius * .985f, Path.Direction.CW) }
                    canvas.clipPath(faceClip)
                    val baseScale = maxOf((radius * 2f) / bitmap.width, (radius * 2f) / bitmap.height)
                    val userZoom = prefs.getFloat("photo_zoom", 1f).coerceIn(1f, 4f)
                    val drawWidth = bitmap.width * baseScale * userZoom
                    val drawHeight = bitmap.height * baseScale * userZoom
                    val density = resources.displayMetrics.density.coerceAtLeast(1f)
                    val previewScale = radius / (120f * density)
                    val panX = prefs.getFloat("photo_pan_x", 0f) * previewScale
                    val panY = prefs.getFloat("photo_pan_y", 0f) * previewScale
                    val destination = RectF(
                        cx - drawWidth / 2f + panX,
                        cy - drawHeight / 2f + panY,
                        cx + drawWidth / 2f + panX,
                        cy + drawHeight / 2f + panY
                    )
                    paint.alpha = 255
                    canvas.drawBitmap(bitmap, null, destination, paint)
                    paint.color = Color.argb(82, 0, 0, 0)
                    canvas.drawCircle(cx, cy, radius * .985f, paint)
                    canvas.restoreToCount(saveCount)
                }
            }
            paint.alpha = 255
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = radius * .035f
            paint.color = accent
            canvas.drawCircle(cx, cy, radius, paint)
            paint.strokeWidth = radius * .009f
            paint.color = minor
            canvas.drawCircle(cx, cy, radius * .94f, paint)
            val clockMode = prefs.getString("clock_mode", "ANALOG") ?: "ANALOG"
            if (clockMode == "DIGITAL") {
                paint.style = Paint.Style.FILL
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
                paint.color = accent
                paint.textSize = radius * .39f
                canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())), cx, cy + radius * .12f, paint)
                paint.color = secondColor
                paint.textSize = radius * .17f
                canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("ss", Locale.getDefault())), cx, cy + radius * .39f, paint)
            } else {
                for (i in 0 until 60) {
                    val angle = Math.PI * i / 30.0 - Math.PI / 2.0
                    val outer = radius * .86f
                    val inner = radius * if (i % 5 == 0) .77f else .82f
                    paint.strokeWidth = if (i % 5 == 0) radius * .018f else radius * .006f
                    paint.color = if (i % 5 == 0) accent else minor
                    canvas.drawLine(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner,
                        cx + cos(angle).toFloat() * outer, cy + sin(angle).toFloat() * outer, paint)
                }
                paint.style = Paint.Style.FILL
    
            }
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            paint.textSize = radius * .13f
            paint.color = accent
            for (n in 1..12) {
                val angle = Math.PI * n / 6.0 - Math.PI / 2.0
                val nr = radius * .66f
                canvas.drawText(n.toString(), cx + cos(angle).toFloat() * nr, cy + sin(angle).toFloat() * nr + paint.textSize * .34f, paint)
            }
            fun hand(value: Float, max: Float, length: Float, stroke: Float, color: Int) {
                val angle = value / max * (2.0 * Math.PI) - Math.PI / 2.0
                paint.color = color
                paint.strokeWidth = stroke
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(cx, cy, cx + cos(angle).toFloat() * radius * length,
                    cy + sin(angle).toFloat() * radius * length, paint)
            }
            hand(now.hour % 12 + now.minute / 60f, 12f, .46f, radius * .055f, hourColor)
            hand(now.minute + now.second / 60f, 60f, .67f, radius * .032f, minuteColor)
            hand(now.second.toFloat(), 60f, .78f, radius * .012f, secondColor)
            paint.style = Paint.Style.FILL
            paint.color = accent
            canvas.drawCircle(cx, cy, radius * .055f, paint)
            paint.color = face
            canvas.drawCircle(cx, cy, radius * .022f, paint)
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            paint.color = accent
            paint.textSize = w * .073f
            if (clockMode == "ANALOG") {
                canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.getDefault())), cx, h * .78f, paint)
            } else {
                paint.textSize = w * .034f
                canvas.drawText("DIGITAL TIMEPIECE", cx, h * .78f, paint)
            }
            paint.textSize = w * .034f
            paint.color = Color.LTGRAY
            canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.getDefault())), cx, h * .835f, paint)
            paint.textSize = w * .027f
            paint.color = minor
            canvas.drawText("SMARTTOOLS  •  " + style + " EDITION", cx, h * .90f, paint)
        }
    }
}

fun ensureHourlyChimeScheduled(context: Context) {
    val prefs = context.getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
    if (!prefs.getBoolean("hourly_chime", false)) return
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) return
    val intent = Intent(context, HourlyChimeReceiver::class.java)
    val pending = PendingIntent.getBroadcast(
        context, 7301, intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val nextHour = LocalDateTime.now().withMinute(0).withSecond(0).withNano(0).plusHours(1)
    alarmManager.setExactAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        nextHour.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        pending
    )
}

class HourlyChimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("hourly_chime", false)) return
        ensureHourlyChimeScheduled(context)

        val pendingResult = goAsync()
        val spokenTime = "The time is " + LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.getDefault()))
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(context.applicationContext) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val language = engine.setLanguage(Locale.getDefault())
                if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.shutdown()
                    pendingResult.finish()
                } else {
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            engine.shutdown()
                            pendingResult.finish()
                        }
                        override fun onError(utteranceId: String?) {
                            engine.shutdown()
                            pendingResult.finish()
                        }
                    })
                    engine.speak(spokenTime, TextToSpeech.QUEUE_FLUSH, null, "smarttools-hourly-chime")
                }
            } else {
                engine.shutdown()
                pendingResult.finish()
            }
        }
    }
}

class ClockBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                ensureHourlyChimeScheduled(context)
                rescheduleCalendarReminders(context)
            }
        }
    }
}
