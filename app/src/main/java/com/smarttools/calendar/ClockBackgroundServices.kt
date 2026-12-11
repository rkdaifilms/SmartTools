package com.smarttools.calendar

import android.app.AlarmManager
import android.app.PendingIntent
import android.service.wallpaper.WallpaperService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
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
            super.onDestroy()
        }

        private fun drawClock() {
            val holder = surfaceHolder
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

        private fun render(canvas: Canvas) {
            val w = canvas.width.toFloat()
            val h = canvas.height.toFloat()
            canvas.drawColor(Color.rgb(8, 13, 23))
            val now = LocalDateTime.now()
            val cx = w / 2f
            val cy = h * 0.40f
            val radius = min(w * 0.40f, h * 0.29f)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(25, 29, 39)
            canvas.drawCircle(cx, cy, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.color = Color.rgb(255, 211, 120)
            canvas.drawCircle(cx, cy, radius, paint)
            paint.strokeWidth = 1.5f
            paint.color = Color.rgb(157, 118, 45)
            canvas.drawCircle(cx, cy, radius * .94f, paint)
            for (i in 0 until 60) {
                val angle = Math.PI * i / 30.0 - Math.PI / 2.0
                val outer = radius * .86f
                val inner = radius * if (i % 5 == 0) .74f else .81f
                paint.strokeWidth = if (i % 5 == 0) 4f else 1.5f
                paint.color = if (i % 5 == 0) Color.rgb(255, 215, 120) else Color.rgb(181, 138, 59)
                canvas.drawLine(
                    cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner,
                    cx + cos(angle).toFloat() * outer, cy + sin(angle).toFloat() * outer, paint
                )
            }
            fun hand(value: Float, max: Float, length: Float, stroke: Float, color: Int) {
                val angle = value / max * (2.0 * Math.PI) - Math.PI / 2.0
                paint.color = color
                paint.strokeWidth = stroke
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(cx, cy, cx + cos(angle).toFloat() * radius * length,
                    cy + sin(angle).toFloat() * radius * length, paint)
            }
            hand(now.hour % 12 + now.minute / 60f, 12f, .48f, 12f, Color.rgb(255, 215, 120))
            hand(now.minute + now.second / 60f, 60f, .68f, 7f, Color.rgb(255, 230, 166))
            hand(now.second.toFloat(), 60f, .77f, 3f, Color.rgb(255, 101, 79))
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(255, 215, 120)
            canvas.drawCircle(cx, cy, 10f, paint)
            paint.color = Color.rgb(8, 13, 23)
            canvas.drawCircle(cx, cy, 4f, paint)

            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            paint.color = Color.rgb(255, 215, 120)
            paint.textSize = w * .075f
            canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.getDefault())), cx, h * .79f, paint)
            paint.textSize = w * .035f
            paint.color = Color.LTGRAY
            canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.getDefault())), cx, h * .84f, paint)
            paint.textSize = w * .028f
            paint.color = Color.rgb(181, 138, 59)
            canvas.drawText("SMARTTOOLS  •  GOLDEN TIMEPIECE", cx, h * .90f, paint)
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
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) {
            ensureHourlyChimeScheduled(context)
        }
    }
}
