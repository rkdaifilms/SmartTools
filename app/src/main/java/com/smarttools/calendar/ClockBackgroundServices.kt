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
import android.graphics.PointF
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
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin


internal fun spokenTimePrefix(languageTag: String): String = when (languageTag.substringBefore('-').lowercase(Locale.ROOT)) {
    "hi" -> "अभी समय है "
    "ne" -> "अहिलेको समय "
    "bn" -> "এখন সময় "
    "ur" -> "اب وقت ہے "
    else -> "The time is "
}

private fun selectedClockLocale(context: Context): Locale {
    val language = context.getSharedPreferences("smarttools_settings", Context.MODE_PRIVATE)
        .getString("app_language", "en") ?: "en"
    return Locale.forLanguageTag(language)
}

private fun selectedClockZone(context: Context): ZoneId {
    val settings = context.getSharedPreferences("smarttools_settings", Context.MODE_PRIVATE)
    val country = settings.getString("selected_country", "NP") ?: "NP"
    val requested = settings.getString("selected_timezone", null)
    return runCatching { ZoneId.of(requested ?: countryTimeZoneId(country)) }
        .getOrElse { ZoneId.of(countryTimeZoneId(country)) }
}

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
                if (visible) handler.postDelayed(this, 100L)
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
                fun openPhotoStream(): java.io.InputStream? =
                    if (uri.scheme == "file") uri.path?.let { java.io.FileInputStream(it) }
                    else contentResolver.openInputStream(uri)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openPhotoStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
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
                    openPhotoStream()?.use { input ->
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
                val raw = openPhotoStream()?.use { input ->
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
            val selectedStyleKey = prefs.getString("wallpaper_style", "GOLD") ?: "GOLD"
            val selectedModel = ClockModelCatalog.models.firstOrNull { it.id == selectedStyleKey }
            val style = selectedModel?.paletteKey ?: selectedStyleKey
            val appLocale = selectedClockLocale(this@GoldenClockWallpaperService)
            val now = ZonedDateTime.now(selectedClockZone(this@GoldenClockWallpaperService)).toLocalDateTime()
            val clockX = prefs.getFloat("wallpaper_clock_x", 0.5f).coerceIn(0.12f, 0.88f)
            val clockY = prefs.getFloat("wallpaper_clock_y", 0.39f).coerceIn(0.16f, 0.78f)
            val clockScale = prefs.getFloat("wallpaper_clock_scale", 1f).coerceIn(0.45f, 1.35f)
            val cx = w * clockX
            val cy = h * clockY
            val requestedRadius = min(w * 0.40f, h * 0.285f) * clockScale
            // Keep the complete bezel (including its outermost 1.031x details) on-screen.
            val edgeSafeRadius = minOf(cx, w - cx, cy, h - cy).coerceAtLeast(1f) / 1.04f
            val radius = min(requestedRadius, edgeSafeRadius)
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
                "SAPPHIRE" -> { bg=Color.rgb(4,12,32); face=Color.rgb(18,39,83); accent=Color.rgb(90,165,255); minor=Color.rgb(65,105,170); hourColor=Color.WHITE; minuteColor=Color.rgb(190,220,255); secondColor=Color.rgb(255,100,130) }
                "ROSE" -> { bg=Color.rgb(28,8,20); face=Color.rgb(65,25,48); accent=Color.rgb(255,145,190); minor=Color.rgb(160,75,115); hourColor=Color.WHITE; minuteColor=Color.rgb(255,210,230); secondColor=Color.rgb(255,90,130) }
                "EMERALD" -> { bg=Color.rgb(3,22,19); face=Color.rgb(15,55,47); accent=Color.rgb(90,230,180); minor=Color.rgb(55,135,112); hourColor=Color.WHITE; minuteColor=Color.rgb(185,255,225); secondColor=Color.rgb(255,190,90) }
                "COPPER" -> { bg=Color.rgb(24,12,8); face=Color.rgb(65,37,24); accent=Color.rgb(225,145,90); minor=Color.rgb(145,85,52); hourColor=Color.rgb(255,235,215); minuteColor=Color.rgb(240,190,150); secondColor=Color.rgb(255,90,65) }
                "PLATINUM" -> { bg=Color.rgb(12,17,25); face=Color.rgb(55,65,78); accent=Color.rgb(220,230,242); minor=Color.rgb(130,145,165); hourColor=Color.WHITE; minuteColor=Color.rgb(220,230,245); secondColor=Color.rgb(90,190,255) }
                "RUBY" -> { bg=Color.rgb(25,4,10); face=Color.rgb(67,13,25); accent=Color.rgb(255,80,105); minor=Color.rgb(150,45,65); hourColor=Color.WHITE; minuteColor=Color.rgb(255,195,200); secondColor=Color.rgb(255,205,90) }
                "AMETHYST" -> { bg=Color.rgb(16,6,28); face=Color.rgb(48,22,75); accent=Color.rgb(190,130,255); minor=Color.rgb(110,75,165); hourColor=Color.WHITE; minuteColor=Color.rgb(225,205,255); secondColor=Color.rgb(255,110,190) }
                "ICE" -> { bg=Color.rgb(5,19,28); face=Color.rgb(30,65,80); accent=Color.rgb(150,235,255); minor=Color.rgb(80,155,180); hourColor=Color.WHITE; minuteColor=Color.rgb(210,250,255); secondColor=Color.rgb(70,160,255) }
                "CARBON" -> { bg=Color.rgb(4,5,8); face=Color.rgb(25,28,34); accent=Color.rgb(175,185,200); minor=Color.rgb(85,95,110); hourColor=Color.WHITE; minuteColor=Color.rgb(210,215,225); secondColor=Color.rgb(255,85,75) }
                "BRONZE" -> { bg=Color.rgb(20,13,5); face=Color.rgb(58,42,20); accent=Color.rgb(205,150,65); minor=Color.rgb(125,88,35); hourColor=Color.rgb(255,230,175); minuteColor=Color.rgb(230,190,120); secondColor=Color.rgb(245,95,60) }
                "OCEAN" -> { bg=Color.rgb(2,15,27); face=Color.rgb(10,48,68); accent=Color.rgb(45,205,225); minor=Color.rgb(35,115,145); hourColor=Color.WHITE; minuteColor=Color.rgb(175,240,250); secondColor=Color.rgb(255,155,100) }
                "FOREST" -> { bg=Color.rgb(6,17,10); face=Color.rgb(24,52,31); accent=Color.rgb(145,205,110); minor=Color.rgb(75,125,70); hourColor=Color.WHITE; minuteColor=Color.rgb(210,235,185); secondColor=Color.rgb(255,175,90) }
                "SUNSET" -> { bg=Color.rgb(27,9,18); face=Color.rgb(75,30,35); accent=Color.rgb(255,145,95); minor=Color.rgb(170,75,65); hourColor=Color.WHITE; minuteColor=Color.rgb(255,210,165); secondColor=Color.rgb(255,80,130) }
                "ARCTIC" -> { bg=Color.rgb(8,18,30); face=Color.rgb(42,65,85); accent=Color.rgb(180,225,255); minor=Color.rgb(105,155,190); hourColor=Color.WHITE; minuteColor=Color.rgb(225,245,255); secondColor=Color.rgb(80,180,255) }
                "ROYAL" -> { bg=Color.rgb(14,8,32); face=Color.rgb(43,28,82); accent=Color.rgb(245,205,95); minor=Color.rgb(125,90,175); hourColor=Color.WHITE; minuteColor=Color.rgb(255,230,170); secondColor=Color.rgb(255,100,145) }
                "ONYX" -> { bg=Color.rgb(2,3,6); face=Color.rgb(18,20,25); accent=Color.rgb(125,140,160); minor=Color.rgb(65,75,90); hourColor=Color.WHITE; minuteColor=Color.rgb(190,200,215); secondColor=Color.rgb(255,75,75) }
                "PEARL" -> { bg=Color.rgb(23,24,29); face=Color.rgb(100,105,112); accent=Color.rgb(255,240,220); minor=Color.rgb(175,175,180); hourColor=Color.WHITE; minuteColor=Color.rgb(245,240,230); secondColor=Color.rgb(255,130,110) }
                "LAVA" -> { bg=Color.rgb(22,5,3); face=Color.rgb(65,18,8); accent=Color.rgb(255,105,35); minor=Color.rgb(155,55,20); hourColor=Color.WHITE; minuteColor=Color.rgb(255,205,125); secondColor=Color.rgb(255,230,80) }
                "AURORA" -> { bg=Color.rgb(4,10,25); face=Color.rgb(22,40,62); accent=Color.rgb(100,245,205); minor=Color.rgb(65,125,155); hourColor=Color.WHITE; minuteColor=Color.rgb(190,230,255); secondColor=Color.rgb(255,120,210) }
                "CRIMSON_1" -> { bg=Color.rgb(19,6,8); face=Color.rgb(71,32,39); accent=Color.rgb(250,95,121); minor=Color.rgb(133,69,80); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,190); secondColor=Color.rgb(255,139,56) }
                "VIOLET_1" -> { bg=Color.rgb(15,6,19); face=Color.rgb(58,32,71); accent=Color.rgb(196,95,250); minor=Color.rgb(110,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(219,180,240); secondColor=Color.rgb(255,56,209) }
                "TURQUOISE_1" -> { bg=Color.rgb(6,17,19); face=Color.rgb(32,66,71); accent=Color.rgb(95,229,250); minor=Color.rgb(69,124,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,232,240); secondColor=Color.rgb(56,112,255) }
                "CHAMPAGNE_1" -> { bg=Color.rgb(19,14,6); face=Color.rgb(71,57,32); accent=Color.rgb(250,193,95); minor=Color.rgb(133,109,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,218,180); secondColor=Color.rgb(212,255,56) }
                "INDIGO_1" -> { bg=Color.rgb(6,6,19); face=Color.rgb(32,33,71); accent=Color.rgb(95,98,250); minor=Color.rgb(69,70,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,181,240); secondColor=Color.rgb(169,56,255) }
                "CORAL_1" -> { bg=Color.rgb(19,10,6); face=Color.rgb(71,45,32); accent=Color.rgb(250,147,95); minor=Color.rgb(133,90,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,200,180); secondColor=Color.rgb(255,238,56) }
                "JADE_1" -> { bg=Color.rgb(6,19,12); face=Color.rgb(32,71,48); accent=Color.rgb(95,250,160); minor=Color.rgb(69,133,95); hourColor=Color.WHITE; minuteColor=Color.rgb(180,240,205); secondColor=Color.rgb(56,255,255) }
                "ICEBLUE_1" -> { bg=Color.rgb(6,14,19); face=Color.rgb(32,57,71); accent=Color.rgb(95,193,250); minor=Color.rgb(69,109,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,218,240); secondColor=Color.rgb(56,66,255) }
                "MAGENTA_1" -> { bg=Color.rgb(19,6,13); face=Color.rgb(71,32,53); accent=Color.rgb(250,95,178); minor=Color.rgb(133,69,103); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,212); secondColor=Color.rgb(255,66,56) }
                "AMBER_1" -> { bg=Color.rgb(19,13,6); face=Color.rgb(71,53,32); accent=Color.rgb(250,178,95); minor=Color.rgb(133,103,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,212,180); secondColor=Color.rgb(232,255,56) }
                "TEAL_1" -> { bg=Color.rgb(6,19,18); face=Color.rgb(32,71,69); accent=Color.rgb(95,250,240); minor=Color.rgb(69,133,128); hourColor=Color.WHITE; minuteColor=Color.rgb(180,240,236); secondColor=Color.rgb(56,152,255) }
                "LILAC_1" -> { bg=Color.rgb(18,6,19); face=Color.rgb(67,32,71); accent=Color.rgb(232,95,250); minor=Color.rgb(125,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(233,180,240); secondColor=Color.rgb(255,56,162) }
                "GRAPHITE_1" -> { bg=Color.rgb(6,10,19); face=Color.rgb(32,45,71); accent=Color.rgb(95,147,250); minor=Color.rgb(69,90,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,200,240); secondColor=Color.rgb(106,56,255) }
                "MINT_1" -> { bg=Color.rgb(6,19,15); face=Color.rgb(32,71,58); accent=Color.rgb(95,250,196); minor=Color.rgb(69,133,110); hourColor=Color.WHITE; minuteColor=Color.rgb(180,240,219); secondColor=Color.rgb(56,209,255) }
                "BURGUNDY_1" -> { bg=Color.rgb(19,6,8); face=Color.rgb(71,32,37); accent=Color.rgb(250,95,113); minor=Color.rgb(133,69,76); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,187); secondColor=Color.rgb(255,149,56) }
                "CRIMSON_2" -> { bg=Color.rgb(19,8,6); face=Color.rgb(71,37,32); accent=Color.rgb(250,113,95); minor=Color.rgb(133,76,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,187,180); secondColor=Color.rgb(255,195,56) }
                "VIOLET_2" -> { bg=Color.rgb(18,6,19); face=Color.rgb(69,32,71); accent=Color.rgb(240,95,250); minor=Color.rgb(128,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(236,180,240); secondColor=Color.rgb(255,56,152) }
                "TURQUOISE_2" -> { bg=Color.rgb(6,14,19); face=Color.rgb(32,55,71); accent=Color.rgb(95,185,250); minor=Color.rgb(69,106,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,215,240); secondColor=Color.rgb(56,56,255) }
                "CHAMPAGNE_2" -> { bg=Color.rgb(19,18,6); face=Color.rgb(71,68,32); accent=Color.rgb(250,237,95); minor=Color.rgb(133,127,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,235,180); secondColor=Color.rgb(156,255,56) }
                "INDIGO_2" -> { bg=Color.rgb(10,6,19); face=Color.rgb(43,32,71); accent=Color.rgb(136,95,250); minor=Color.rgb(86,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(196,180,240); secondColor=Color.rgb(225,56,255) }
                "CORAL_2" -> { bg=Color.rgb(19,14,6); face=Color.rgb(71,56,32); accent=Color.rgb(250,191,95); minor=Color.rgb(133,108,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,217,180); secondColor=Color.rgb(215,255,56) }
                "JADE_2" -> { bg=Color.rgb(6,19,15); face=Color.rgb(32,71,60); accent=Color.rgb(95,250,203); minor=Color.rgb(69,133,114); hourColor=Color.WHITE; minuteColor=Color.rgb(180,240,222); secondColor=Color.rgb(56,199,255) }
                "ICEBLUE_2" -> { bg=Color.rgb(6,11,19); face=Color.rgb(32,46,71); accent=Color.rgb(95,149,250); minor=Color.rgb(69,91,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,201,240); secondColor=Color.rgb(103,56,255) }
                "MAGENTA_2" -> { bg=Color.rgb(19,6,9); face=Color.rgb(71,32,42); accent=Color.rgb(250,95,134); minor=Color.rgb(133,69,85); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,195); secondColor=Color.rgb(255,122,56) }
                "AMBER_2" -> { bg=Color.rgb(19,17,6); face=Color.rgb(71,64,32); accent=Color.rgb(250,221,95); minor=Color.rgb(133,121,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,229,180); secondColor=Color.rgb(175,255,56) }
                "TEAL_2" -> { bg=Color.rgb(6,16,19); face=Color.rgb(32,63,71); accent=Color.rgb(95,216,250); minor=Color.rgb(69,119,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,227,240); secondColor=Color.rgb(56,96,255) }
                "LILAC_2" -> { bg=Color.rgb(19,6,17); face=Color.rgb(71,32,65); accent=Color.rgb(250,95,224); minor=Color.rgb(133,69,122); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,230); secondColor=Color.rgb(255,56,106) }
                "GRAPHITE_2" -> { bg=Color.rgb(6,7,19); face=Color.rgb(32,34,71); accent=Color.rgb(95,103,250); minor=Color.rgb(69,72,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,183,240); secondColor=Color.rgb(162,56,255) }
                "MINT_2" -> { bg=Color.rgb(6,19,18); face=Color.rgb(32,71,69); accent=Color.rgb(95,250,240); minor=Color.rgb(69,133,128); hourColor=Color.WHITE; minuteColor=Color.rgb(180,240,236); secondColor=Color.rgb(56,152,255) }
                "BURGUNDY_2" -> { bg=Color.rgb(19,8,6); face=Color.rgb(71,39,32); accent=Color.rgb(250,121,95); minor=Color.rgb(133,80,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,190,180); secondColor=Color.rgb(255,205,56) }
                "CRIMSON_3" -> { bg=Color.rgb(19,11,6); face=Color.rgb(71,48,32); accent=Color.rgb(250,157,95); minor=Color.rgb(133,94,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,204,180); secondColor=Color.rgb(255,252,56) }
                "VIOLET_3" -> { bg=Color.rgb(19,6,16); face=Color.rgb(71,32,63); accent=Color.rgb(250,95,216); minor=Color.rgb(133,69,119); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,227); secondColor=Color.rgb(255,56,96) }
                "TURQUOISE_3" -> { bg=Color.rgb(6,10,19); face=Color.rgb(32,44,71); accent=Color.rgb(95,141,250); minor=Color.rgb(69,88,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,198,240); secondColor=Color.rgb(112,56,255) }
                "CHAMPAGNE_3" -> { bg=Color.rgb(17,19,6); face=Color.rgb(64,71,32); accent=Color.rgb(219,250,95); minor=Color.rgb(120,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(228,240,180); secondColor=Color.rgb(99,255,56) }
                "INDIGO_3" -> { bg=Color.rgb(13,6,19); face=Color.rgb(54,32,71); accent=Color.rgb(180,95,250); minor=Color.rgb(104,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(213,180,240); secondColor=Color.rgb(255,56,228) }
                "CORAL_3" -> { bg=Color.rgb(19,18,6); face=Color.rgb(71,67,32); accent=Color.rgb(250,234,95); minor=Color.rgb(133,126,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,234,180); secondColor=Color.rgb(159,255,56) }
                "JADE_3" -> { bg=Color.rgb(6,19,19); face=Color.rgb(32,71,71); accent=Color.rgb(95,250,247); minor=Color.rgb(69,133,132); hourColor=Color.WHITE; minuteColor=Color.rgb(180,240,239); secondColor=Color.rgb(56,142,255) }
                "ICEBLUE_3" -> { bg=Color.rgb(6,7,19); face=Color.rgb(32,35,71); accent=Color.rgb(95,105,250); minor=Color.rgb(69,73,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,184,240); secondColor=Color.rgb(159,56,255) }
                "MAGENTA_3" -> { bg=Color.rgb(19,7,6); face=Color.rgb(71,33,32); accent=Color.rgb(250,100,95); minor=Color.rgb(133,71,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,182,180); secondColor=Color.rgb(255,179,56) }
                "AMBER_3" -> { bg=Color.rgb(18,19,6); face=Color.rgb(67,71,32); accent=Color.rgb(234,250,95); minor=Color.rgb(126,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(234,240,180); secondColor=Color.rgb(119,255,56) }
                "TEAL_3" -> { bg=Color.rgb(6,13,19); face=Color.rgb(32,52,71); accent=Color.rgb(95,172,250); minor=Color.rgb(69,101,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,210,240); secondColor=Color.rgb(73,56,255) }
                "LILAC_3" -> { bg=Color.rgb(19,6,13); face=Color.rgb(71,32,54); accent=Color.rgb(250,95,180); minor=Color.rgb(133,69,104); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,213); secondColor=Color.rgb(255,63,56) }
                "GRAPHITE_3" -> { bg=Color.rgb(9,6,19); face=Color.rgb(41,32,71); accent=Color.rgb(131,95,250); minor=Color.rgb(84,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(194,180,240); secondColor=Color.rgb(219,56,255) }
                "MINT_3" -> { bg=Color.rgb(6,16,19); face=Color.rgb(32,63,71); accent=Color.rgb(95,216,250); minor=Color.rgb(69,119,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,227,240); secondColor=Color.rgb(56,96,255) }
                "BURGUNDY_3" -> { bg=Color.rgb(19,12,6); face=Color.rgb(71,50,32); accent=Color.rgb(250,165,95); minor=Color.rgb(133,98,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,207,180); secondColor=Color.rgb(248,255,56) }
                "CRIMSON_4" -> { bg=Color.rgb(19,15,6); face=Color.rgb(71,59,32); accent=Color.rgb(250,201,95); minor=Color.rgb(133,112,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,221,180); secondColor=Color.rgb(202,255,56) }
                "VIOLET_4" -> { bg=Color.rgb(19,6,13); face=Color.rgb(71,32,52); accent=Color.rgb(250,95,172); minor=Color.rgb(133,69,101); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,210); secondColor=Color.rgb(255,73,56) }
                "TURQUOISE_4" -> { bg=Color.rgb(6,6,19); face=Color.rgb(32,33,71); accent=Color.rgb(95,98,250); minor=Color.rgb(69,70,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,181,240); secondColor=Color.rgb(169,56,255) }
                "CHAMPAGNE_4" -> { bg=Color.rgb(13,19,6); face=Color.rgb(52,71,32); accent=Color.rgb(175,250,95); minor=Color.rgb(102,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(211,240,180); secondColor=Color.rgb(56,255,69) }
                "INDIGO_4" -> { bg=Color.rgb(17,6,19); face=Color.rgb(65,32,71); accent=Color.rgb(224,95,250); minor=Color.rgb(122,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(230,180,240); secondColor=Color.rgb(255,56,172) }
                "CORAL_4" -> { bg=Color.rgb(17,19,6); face=Color.rgb(64,71,32); accent=Color.rgb(221,250,95); minor=Color.rgb(121,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(229,240,180); secondColor=Color.rgb(103,255,56) }
                "JADE_4" -> { bg=Color.rgb(6,16,19); face=Color.rgb(32,61,71); accent=Color.rgb(95,209,250); minor=Color.rgb(69,116,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,224,240); secondColor=Color.rgb(56,86,255) }
                "ICEBLUE_4" -> { bg=Color.rgb(9,6,19); face=Color.rgb(41,32,71); accent=Color.rgb(129,95,250); minor=Color.rgb(83,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(193,180,240); secondColor=Color.rgb(215,56,255) }
                "MAGENTA_4" -> { bg=Color.rgb(19,10,6); face=Color.rgb(71,45,32); accent=Color.rgb(250,144,95); minor=Color.rgb(133,89,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,199,180); secondColor=Color.rgb(255,235,56) }
                "AMBER_4" -> { bg=Color.rgb(14,19,6); face=Color.rgb(56,71,32); accent=Color.rgb(191,250,95); minor=Color.rgb(108,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(217,240,180); secondColor=Color.rgb(63,255,56) }
                "TEAL_4" -> { bg=Color.rgb(6,9,19); face=Color.rgb(32,41,71); accent=Color.rgb(95,129,250); minor=Color.rgb(69,83,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,193,240); secondColor=Color.rgb(129,56,255) }
                "LILAC_4" -> { bg=Color.rgb(19,6,10); face=Color.rgb(71,32,43); accent=Color.rgb(250,95,136); minor=Color.rgb(133,69,86); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,196); secondColor=Color.rgb(255,119,56) }
                "GRAPHITE_4" -> { bg=Color.rgb(13,6,19); face=Color.rgb(52,32,71); accent=Color.rgb(175,95,250); minor=Color.rgb(102,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(211,180,240); secondColor=Color.rgb(255,56,235) }
                "MINT_4" -> { bg=Color.rgb(6,13,19); face=Color.rgb(32,52,71); accent=Color.rgb(95,172,250); minor=Color.rgb(69,101,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,210,240); secondColor=Color.rgb(73,56,255) }
                "BURGUNDY_4" -> { bg=Color.rgb(19,16,6); face=Color.rgb(71,61,32); accent=Color.rgb(250,209,95); minor=Color.rgb(133,116,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,224,180); secondColor=Color.rgb(192,255,56) }
                "CRIMSON_5" -> { bg=Color.rgb(19,19,6); face=Color.rgb(71,70,32); accent=Color.rgb(250,245,95); minor=Color.rgb(133,130,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,238,180); secondColor=Color.rgb(146,255,56) }
                "VIOLET_5" -> { bg=Color.rgb(19,6,9); face=Color.rgb(71,32,41); accent=Color.rgb(250,95,129); minor=Color.rgb(133,69,83); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,193); secondColor=Color.rgb(255,129,56) }
                "TURQUOISE_5" -> { bg=Color.rgb(10,6,19); face=Color.rgb(43,32,71); accent=Color.rgb(136,95,250); minor=Color.rgb(86,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(196,180,240); secondColor=Color.rgb(225,56,255) }
                "CHAMPAGNE_5" -> { bg=Color.rgb(9,19,6); face=Color.rgb(41,71,32); accent=Color.rgb(131,250,95); minor=Color.rgb(84,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(194,240,180); secondColor=Color.rgb(56,255,126) }
                "INDIGO_5" -> { bg=Color.rgb(19,6,18); face=Color.rgb(71,32,67); accent=Color.rgb(250,95,232); minor=Color.rgb(133,69,125); hourColor=Color.WHITE; minuteColor=Color.rgb(240,180,233); secondColor=Color.rgb(255,56,116) }
                "CORAL_5" -> { bg=Color.rgb(13,19,6); face=Color.rgb(53,71,32); accent=Color.rgb(178,250,95); minor=Color.rgb(103,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(212,240,180); secondColor=Color.rgb(56,255,66) }
                "JADE_5" -> { bg=Color.rgb(6,12,19); face=Color.rgb(32,50,71); accent=Color.rgb(95,165,250); minor=Color.rgb(69,98,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,207,240); secondColor=Color.rgb(83,56,255) }
                "ICEBLUE_5" -> { bg=Color.rgb(13,6,19); face=Color.rgb(52,32,71); accent=Color.rgb(172,95,250); minor=Color.rgb(101,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(210,180,240); secondColor=Color.rgb(255,56,238) }
                "MAGENTA_5" -> { bg=Color.rgb(19,14,6); face=Color.rgb(71,56,32); accent=Color.rgb(250,188,95); minor=Color.rgb(133,107,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,216,180); secondColor=Color.rgb(219,255,56) }
                "AMBER_5" -> { bg=Color.rgb(10,19,6); face=Color.rgb(45,71,32); accent=Color.rgb(147,250,95); minor=Color.rgb(90,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(200,240,180); secondColor=Color.rgb(56,255,106) }
                "TEAL_5" -> { bg=Color.rgb(7,6,19); face=Color.rgb(35,32,71); accent=Color.rgb(105,95,250); minor=Color.rgb(73,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(184,180,240); secondColor=Color.rgb(185,56,255) }
                "LILAC_5" -> { bg=Color.rgb(19,6,6); face=Color.rgb(71,33,32); accent=Color.rgb(250,98,95); minor=Color.rgb(133,70,69); hourColor=Color.WHITE; minuteColor=Color.rgb(240,181,180); secondColor=Color.rgb(255,175,56) }
                "GRAPHITE_5" -> { bg=Color.rgb(17,6,19); face=Color.rgb(64,32,71); accent=Color.rgb(219,95,250); minor=Color.rgb(120,69,133); hourColor=Color.WHITE; minuteColor=Color.rgb(228,180,240); secondColor=Color.rgb(255,56,179) }
                "MINT_5" -> { bg=Color.rgb(6,9,19); face=Color.rgb(32,41,71); accent=Color.rgb(95,129,250); minor=Color.rgb(69,83,133); hourColor=Color.WHITE; minuteColor=Color.rgb(180,193,240); secondColor=Color.rgb(129,56,255) }
                "BURGUNDY_5" -> { bg=Color.rgb(19,19,6); face=Color.rgb(71,71,32); accent=Color.rgb(247,250,95); minor=Color.rgb(132,133,69); hourColor=Color.WHITE; minuteColor=Color.rgb(239,240,180); secondColor=Color.rgb(136,255,56) }
                else -> { bg=Color.rgb(8,13,23); face=Color.rgb(25,29,39); accent=Color.rgb(255,211,120); minor=Color.rgb(157,118,45); hourColor=Color.rgb(255,215,120); minuteColor=Color.rgb(255,230,166); secondColor=Color.rgb(255,101,79) }
            }
            // Premium depth background: a subtle vertical midnight gradient instead of a flat fill.
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, w, h, intArrayOf(Color.rgb(5, 9, 18), bg, Color.rgb(2, 4, 10)),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            // Multi-layer machined-metal case with soft drop shadow and radial depth.
            paint.alpha = 255
            paint.style = Paint.Style.FILL
            paint.setShadowLayer(radius * .085f, 0f, radius * .055f, Color.argb(210, 0, 0, 0))
            val metalHighlight = when (style) {
                "SILVER", "PLATINUM", "ICE", "ARCTIC", "PEARL" -> Color.rgb(248, 252, 255)
                "ROSE", "COPPER", "BRONZE" -> Color.rgb(255, 220, 205)
                else -> Color.rgb(255, 238, 190)
            }
            paint.shader = android.graphics.RadialGradient(
                cx - radius * .28f, cy - radius * .38f, radius * 1.65f,
                intArrayOf(metalHighlight, accent, Color.rgb(42, 48, 60)),
                floatArrayOf(0f, .58f, 1f), android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius * 1.055f, paint)
            paint.clearShadowLayer()
            paint.shader = null
            paint.color = Color.rgb(12, 16, 25)
            canvas.drawCircle(cx, cy, radius * 1.015f, paint)
            paint.shader = android.graphics.RadialGradient(
                cx - radius * .32f, cy - radius * .42f, radius * 1.35f,
                intArrayOf(Color.rgb(112, 126, 145), face, Color.rgb(3, 6, 12)),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius * .985f, paint)
            paint.shader = null

            // Eight distinct machined-bezel treatments, selected deterministically per theme.
            // These details are drawn locally on the phone and add no network/backend work.
            val bezelVariant = (style.hashCode() and Int.MAX_VALUE) % 8
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            when (bezelVariant) {
                0 -> { // Diamond-set luxury bezel
                    paint.strokeWidth = radius * .008f
                    paint.color = Color.argb(210, 255, 255, 255)
                    canvas.drawCircle(cx, cy, radius * 1.012f, paint)
                    for (i in 0 until 12) {
                        val a = Math.PI * i / 6.0 - Math.PI / 2.0
                        val gx = cx + cos(a).toFloat() * radius * 1.018f
                        val gy = cy + sin(a).toFloat() * radius * 1.018f
                        val gem = Path().apply {
                            moveTo(gx, gy - radius * .018f); lineTo(gx + radius * .012f, gy)
                            lineTo(gx, gy + radius * .018f); lineTo(gx - radius * .012f, gy); close()
                        }
                        paint.style = Paint.Style.FILL
                        paint.color = if (i % 2 == 0) Color.WHITE else accent
                        canvas.drawPath(gem, paint)
                    }
                }
                1 -> { // Precision screw heads
                    paint.strokeWidth = radius * .009f
                    paint.color = accent
                    canvas.drawCircle(cx, cy, radius * 1.012f, paint)
                    for (i in 0 until 8) {
                        val a = Math.PI * i / 4.0 - Math.PI / 2.0
                        val x = cx + cos(a).toFloat() * radius * 1.018f
                        val y = cy + sin(a).toFloat() * radius * 1.018f
                        paint.style = Paint.Style.FILL
                        paint.color = Color.rgb(18, 22, 30)
                        canvas.drawCircle(x, y, radius * .014f, paint)
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = radius * .004f
                        paint.color = Color.WHITE
                        canvas.drawLine(x - radius * .008f, y, x + radius * .008f, y, paint)
                    }
                }
                2 -> { // Double polished ring
                    paint.strokeWidth = radius * .012f
                    paint.color = accent
                    canvas.drawCircle(cx, cy, radius * 1.008f, paint)
                    paint.strokeWidth = radius * .004f
                    paint.color = Color.argb(220, 255, 255, 255)
                    canvas.drawCircle(cx, cy, radius * 1.027f, paint)
                }
                3 -> { // Fluted metal edge
                    paint.strokeWidth = radius * .009f
                    paint.color = accent
                    for (i in 0 until 120) {
                        val a = Math.PI * i / 60.0 - Math.PI / 2.0
                        val inner = radius * if (i % 5 == 0) 1.001f else 1.008f
                        val outer = radius * 1.026f
                        canvas.drawLine(cx + cos(a).toFloat() * inner, cy + sin(a).toFloat() * inner,
                            cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer, paint)
                    }
                }
                4 -> { // Crystal hour markers around the outer bezel
                    for (i in 0 until 12) {
                        val a = Math.PI * i / 6.0 - Math.PI / 2.0
                        val x = cx + cos(a).toFloat() * radius * 1.018f
                        val y = cy + sin(a).toFloat() * radius * 1.018f
                        paint.style = Paint.Style.FILL
                        paint.color = if (i % 3 == 0) Color.WHITE else accent
                        canvas.drawCircle(x, y, radius * if (i % 3 == 0) .014f else .009f, paint)
                    }
                }
                5 -> { // Sport tachymeter-style segmented markings
                    paint.strokeWidth = radius * .007f
                    paint.color = accent
                    for (i in 0 until 60 step 2) {
                        val a = Math.PI * i / 30.0 - Math.PI / 2.0
                        val inner = radius * 1.004f
                        val outer = radius * if (i % 10 == 0) 1.029f else 1.018f
                        canvas.drawLine(cx + cos(a).toFloat() * inner, cy + sin(a).toFloat() * inner,
                            cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer, paint)
                    }
                }
                6 -> { // Octagonal-inspired indexed accents
                    paint.strokeWidth = radius * .008f
                    paint.color = accent
                    for (i in 0 until 8) {
                        val a = Math.PI * i / 4.0 - Math.PI / 2.0
                        val x = cx + cos(a).toFloat() * radius * 1.017f
                        val y = cy + sin(a).toFloat() * radius * 1.017f
                        paint.style = Paint.Style.STROKE
                        canvas.drawRoundRect(RectF(x-radius*.014f,y-radius*.014f,x+radius*.014f,y+radius*.014f), radius*.004f, radius*.004f, paint)
                    }
                }
                else -> { // Minimalist brushed titanium ring
                    paint.strokeWidth = radius * .005f
                    paint.color = Color.argb(175, 235, 240, 248)
                    canvas.drawCircle(cx, cy, radius * 1.014f, paint)
                    paint.strokeWidth = radius * .0025f
                    paint.color = minor
                    canvas.drawCircle(cx, cy, radius * 1.031f, paint)
                }
            }
            paint.style = Paint.Style.FILL
            paint.strokeCap = Paint.Cap.BUTT
            paint.color = face
            canvas.drawCircle(cx, cy, radius * .925f, paint)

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
            // Premium inner-dial architecture: guilloche sunburst, chapter rings and jewel indices.
            val finishColor = when {
                style == "SILVER" || style == "PLATINUM" || style == "ICE" || style == "ARCTIC" ||
                    style == "PEARL" || style.startsWith("ICEBLUE") || style.startsWith("GRAPHITE") ->
                    Color.rgb(220, 232, 244)
                style == "ROSE" || style == "COPPER" || style == "BRONZE" || style.startsWith("CORAL") ->
                    Color.rgb(235, 165, 145)
                style.startsWith("CRIMSON") || style == "RUBY" -> Color.rgb(255, 105, 128)
                style.startsWith("JADE") || style.startsWith("MINT") || style == "EMERALD" -> Color.rgb(125, 230, 175)
                style.startsWith("VIOLET") || style == "AMETHYST" -> Color.rgb(195, 145, 255)
                else -> Color.rgb(255, 215, 125)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = radius * .0035f
            paint.color = Color.argb(30, Color.red(finishColor), Color.green(finishColor), Color.blue(finishColor))
            for (i in 0 until 120) {
                val a = Math.PI * i / 60.0 - Math.PI / 2.0
                val inner = radius * if (i % 5 == 0) .23f else .31f
                val outer = radius * if (i % 5 == 0) .82f else .77f
                canvas.drawLine(cx + cos(a).toFloat() * inner, cy + sin(a).toFloat() * inner,
                    cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer, paint)
            }
            paint.strokeWidth = radius * .009f
            paint.color = Color.argb(155, Color.red(finishColor), Color.green(finishColor), Color.blue(finishColor))
            canvas.drawCircle(cx, cy, radius * .885f, paint)
            paint.strokeWidth = radius * .003f
            paint.color = Color.argb(110, 255, 255, 255)
            canvas.drawCircle(cx, cy, radius * .735f, paint)
            paint.style = Paint.Style.FILL
            // Four raised crystal cabochons and eight smaller cut stones inside the dial.
            for (i in 0 until 12) {
                val a = Math.PI * i / 6.0 - Math.PI / 2.0
                val x = cx + cos(a).toFloat() * radius * .905f
                val y = cy + sin(a).toFloat() * radius * .905f
                paint.color = if (i % 3 == 0) Color.WHITE else finishColor
                paint.setShadowLayer(radius * .012f, 0f, radius * .006f, Color.BLACK)
                canvas.drawCircle(x, y, radius * if (i % 3 == 0) .019f else .011f, paint)
                paint.clearShadowLayer()
                paint.color = Color.argb(190, 255, 255, 255)
                canvas.drawCircle(x - radius * .004f, y - radius * .004f, radius * .003f, paint)
            }
            // Distinct inner complication plate: concentric mechanical rings and tiny screws.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = radius * .006f
            paint.color = Color.argb(170, Color.red(finishColor), Color.green(finishColor), Color.blue(finishColor))
            canvas.drawCircle(cx, cy, radius * .115f, paint)
            paint.strokeWidth = radius * .0025f
            paint.color = Color.argb(125, 255, 255, 255)
            canvas.drawCircle(cx, cy, radius * .135f, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(190, 8, 13, 22)
            canvas.drawCircle(cx, cy, radius * .105f, paint)

            // Each catalogue entry selects a stable geometry seed. The 200 blueprints vary
            // the ten procedural dial families across twenty distinct detail configurations.
            val modelCode = selectedModel?.layoutCode ?: style.hashCode().ushr(1)
            val dialFamily = modelCode % 10
            val detailVariant = modelCode / 10
            val dialGold = accent
            val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = dialGold
                strokeWidth = radius * .008f
            }
            val dialCenter = PointF(cx, cy)
            fun polar(r: Float, degrees: Double): PointF {
                val a = Math.toRadians(degrees - 90.0)
                return PointF(cx + cos(a).toFloat() * radius * r, cy + sin(a).toFloat() * radius * r)
            }
            fun gear(x: Float, y: Float, r: Float, teeth: Int, color: Int) {
                detailPaint.color = color
                detailPaint.style = Paint.Style.STROKE
                detailPaint.strokeWidth = radius * .012f
                val path = Path()
                for (i in 0 until teeth * 4) {
                    val angle = Math.PI * 2.0 * i / (teeth * 4)
                    val rr = r * if (i % 4 == 0 || i % 4 == 1) 1.0f else .86f
                    val px = x + cos(angle).toFloat() * rr
                    val py = y + sin(angle).toFloat() * rr
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, detailPaint)
                detailPaint.strokeWidth = radius * .006f
                canvas.drawCircle(x, y, r * .58f, detailPaint)
                canvas.drawCircle(x, y, r * .18f, detailPaint)
                for (i in 0 until 4) {
                    val a = Math.PI * i / 2.0
                    canvas.drawLine(x, y, x + cos(a).toFloat() * r * .5f,
                        y + sin(a).toFloat() * r * .5f, detailPaint)
                }
            }
            fun star(rOuter: Float, rInner: Float, points: Int, rotation: Double) {
                val path = Path()
                for (i in 0 until points * 2) {
                    val a = Math.toRadians(rotation + i * 180.0 / points - 90.0)
                    val rr = if (i % 2 == 0) rOuter else rInner
                    val x = cx + cos(a).toFloat() * radius * rr
                    val y = cy + sin(a).toFloat() * radius * rr
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                detailPaint.style = Paint.Style.FILL
                detailPaint.color = Color.argb(65, Color.red(dialGold), Color.green(dialGold), Color.blue(dialGold))
                canvas.drawPath(path, detailPaint)
                detailPaint.style = Paint.Style.STROKE
                detailPaint.strokeWidth = radius * .009f
                detailPaint.color = dialGold
                canvas.drawPath(path, detailPaint)
            }
            when (dialFamily) {
                0 -> { // Imperial ornament: layered medallions and curling flourishes.
                    for (i in 0 until 8) {
                        val p = polar(.49f, i * 45.0)
                        detailPaint.color = dialGold
                        detailPaint.strokeWidth = radius * .009f
                        val curl = Path().apply {
                            moveTo(p.x, p.y)
                            cubicTo(p.x - radius*.08f, p.y - radius*.10f,
                                p.x + radius*.10f, p.y - radius*.13f, p.x + radius*.035f, p.y)
                            cubicTo(p.x - radius*.02f, p.y + radius*.07f, p.x + radius*.10f, p.y + radius*.07f, p.x + radius*.07f, p.y + radius*.015f)
                        }
                        canvas.drawPath(curl, detailPaint)
                    }
                    for (r in listOf(.25f,.31f,.39f,.55f)) canvas.drawCircle(cx,cy,radius*r,detailPaint)
                    star(.34f,.22f,12,detailVariant*4.0)
                }
                1 -> { // Compass rose: eight-point raised star and cardinal needles.
                    star(.57f,.17f,8,detailVariant*3.0)
                    star(.39f,.23f,8,22.5+detailVariant*2.0)
                    for (i in 0 until 8) {
                        val p=polar(.68f,i*45.0)
                        canvas.drawCircle(p.x,p.y,radius*.018f,detailPaint)
                    }
                }
                2 -> { // Open skeleton: visible gears around an exposed central bridge.
                    gear(cx-radius*.31f,cy-radius*.20f,radius*.19f,12,dialGold)
                    gear(cx+radius*.29f,cy-radius*.18f,radius*.16f,10,dialGold)
                    gear(cx-radius*.22f,cy+radius*.28f,radius*.17f,11,dialGold)
                    gear(cx+radius*.25f,cy+radius*.25f,radius*.14f,9,dialGold)
                    detailPaint.strokeWidth=radius*.025f
                    canvas.drawCircle(cx,cy,radius*.20f,detailPaint)
                    detailPaint.strokeWidth=radius*.009f
                    canvas.drawLine(cx-radius*.48f,cy,cx+radius*.48f,cy,detailPaint)
                }
                3 -> { // Diamond gallery: faceted bezels and jewel-set hour stations.
                    for(i in 0 until 12) {
                        val p=polar(.69f,i*30.0)
                        val gem=Path().apply {
                            moveTo(p.x,p.y-radius*.045f); lineTo(p.x+radius*.027f,p.y)
                            lineTo(p.x,p.y+radius*.045f); lineTo(p.x-radius*.027f,p.y); close()
                        }
                        detailPaint.style=Paint.Style.FILL
                        detailPaint.color=if(i%3==0) Color.WHITE else dialGold
                        canvas.drawPath(gem,detailPaint)
                        detailPaint.style=Paint.Style.STROKE
                        detailPaint.color=dialGold
                        canvas.drawPath(gem,detailPaint)
                    }
                    for(r in listOf(.28f,.42f,.58f,.78f)) canvas.drawCircle(cx,cy,radius*r,detailPaint)
                }
                4 -> { // Guilloche engine-turning: dense radial waves and concentric tracks.
                    for(i in 0 until 144) {
                        val a=Math.PI*2*i/144.0
                        val r1=radius*(.24f + .035f*kotlin.math.sin(i*detailVariant*.17).toFloat())
                        val r2=radius*(.72f - .025f*kotlin.math.cos(i*.31).toFloat())
                        detailPaint.strokeWidth=radius*.0035f
                        canvas.drawLine(cx+cos(a).toFloat()*r1,cy+sin(a).toFloat()*r1,
                            cx+cos(a).toFloat()*r2,cy+sin(a).toFloat()*r2,detailPaint)
                    }
                }
                5 -> { // Celestial astrolabe: orbit ellipses, stars and moons.
                    detailPaint.strokeWidth=radius*.008f
                    for(i in 0 until 4) {
                        val oval=RectF(cx-radius*(.24f+i*.13f),cy-radius*(.18f+i*.13f),
                            cx+radius*(.24f+i*.13f),cy+radius*(.18f+i*.13f))
                        canvas.drawOval(oval,detailPaint)
                    }
                    for(i in 0 until 16) {
                        val p=polar(.72f,i*22.5)
                        canvas.drawCircle(p.x,p.y,radius*(if(i%4==0).025f else .012f),detailPaint)
                    }
                    star(.30f,.12f,8,detailVariant*7.0)
                }
                6 -> { // Floral jewel dial: petal geometry around the central boss.
                    for(i in 0 until 12) {
                        val a=Math.toRadians(i*30.0)
                        val px=cx+cos(a).toFloat()*radius*.31f
                        val py=cy+sin(a).toFloat()*radius*.31f
                        detailPaint.style=Paint.Style.STROKE
                        detailPaint.strokeWidth=radius*.012f
                        canvas.drawOval(RectF(px-radius*.10f,py-radius*.055f,px+radius*.10f,py+radius*.055f),detailPaint)
                    }
                    for(r in listOf(.20f,.42f,.62f)) canvas.drawCircle(cx,cy,radius*r,detailPaint)
                }
                7 -> { // Turbine / racing chronograph: segmented scales and radial bridges.
                    for(i in 0 until 10) {
                        val a=i*36.0+detailVariant*2.0
                        val p1=polar(.30f,a); val p2=polar(.76f,a+12.0)
                        detailPaint.strokeWidth=radius*.025f
                        canvas.drawLine(p1.x,p1.y,p2.x,p2.y,detailPaint)
                        detailPaint.strokeWidth=radius*.007f
                    }
                    for(i in 0 until 60 step 2) {
                        val p1=polar(.79f,i*6.0); val p2=polar(if(i%10==0).72f else .76f,i*6.0)
                        canvas.drawLine(p1.x,p1.y,p2.x,p2.y,detailPaint)
                    }
                }
                8 -> { // Art-deco stepped architecture.
                    for(i in 0 until 4) {
                        val rr=radius*(.28f+i*.13f)
                        val rect=RectF(cx-rr,cy-rr,cx+rr,cy+rr)
                        detailPaint.strokeWidth=radius*.009f
                        canvas.drawRoundRect(rect,radius*.035f,radius*.035f,detailPaint)
                    }
                    for(i in 0 until 8) {
                        val p=polar(.67f,i*45.0)
                        canvas.drawCircle(p.x,p.y,radius*.035f,detailPaint)
                    }
                }
                else -> { // Futuristic layered energy rings.
                    for(i in 0 until 12) {
                        val start=i*30f+detailVariant*3f
                        detailPaint.strokeWidth=radius*(if(i%3==0).018f else .008f)
                        canvas.drawArc(RectF(cx-radius*.70f,cy-radius*.70f,cx+radius*.70f,cy+radius*.70f),
                            start,18f,false,detailPaint)
                    }
                    star(.43f,.30f,16,detailVariant*2.0)
                }
            }
            // Distinct model-specific numeral and marker treatment.
            detailPaint.style=Paint.Style.STROKE
            detailPaint.strokeWidth=radius*.004f
            for(i in 0 until 60) {
                val p1=polar(.84f,i*6.0)
                val p2=polar(if(i%5==0).79f else .825f,i*6.0)
                canvas.drawLine(p1.x,p1.y,p2.x,p2.y,detailPaint)
            }
            detailPaint.style=Paint.Style.FILL
            for(i in 0 until 12) {
                val p=polar(.90f,i*30.0)
                detailPaint.color=if(i%3==0) Color.WHITE else dialGold
                canvas.drawCircle(p.x,p.y,radius*(if(i%3==0).018f else .011f),detailPaint)
            }

            // Polished bezel, inner bevel and glass edge.
            paint.alpha = 255
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = radius * .042f
            paint.shader = android.graphics.LinearGradient(
                cx - radius, cy - radius, cx + radius, cy + radius,
                intArrayOf(Color.WHITE, accent, Color.rgb(75, 48, 20), accent),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius * .985f, paint)
            paint.shader = null
            paint.strokeWidth = radius * .014f
            paint.color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawCircle(cx, cy, radius * .945f, paint)
            paint.strokeWidth = radius * .006f
            paint.color = Color.argb(150, 255, 255, 255)
            canvas.drawCircle(cx, cy, radius * .91f, paint)

            // Curved glass reflection, subtle enough to preserve legibility.
            paint.style = Paint.Style.FILL
            paint.shader = android.graphics.LinearGradient(
                cx - radius * .5f, cy - radius, cx + radius * .45f, cy + radius * .05f,
                intArrayOf(Color.argb(76, 255, 255, 255), Color.argb(12, 255, 255, 255), Color.TRANSPARENT),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            val glass = Path().apply {
                moveTo(cx - radius * .82f, cy - radius * .48f)
                quadTo(cx, cy - radius * 1.03f, cx + radius * .82f, cy - radius * .48f)
                quadTo(cx + radius * .25f, cy - radius * .18f, cx - radius * .82f, cy - radius * .48f)
                close()
            }
            canvas.drawPath(glass, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = radius * .004f
            paint.color = Color.argb(110, 255, 255, 255)
            canvas.drawArc(
                cx - radius * .96f, cy - radius * .96f,
                cx + radius * .96f, cy + radius * .96f, 205f, 125f, false, paint
            )
            val clockMode = prefs.getString("clock_mode", "ANALOG") ?: "ANALOG"
            if (clockMode == "DIGITAL") {
                paint.style = Paint.Style.FILL
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
                paint.color = accent
                paint.textSize = radius * .39f
                canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm", appLocale)), cx, cy + radius * .12f, paint)
                paint.color = secondColor
                paint.textSize = radius * .17f
                canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("ss", appLocale)), cx, cy + radius * .39f, paint)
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
                paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            paint.textSize = radius * .13f
            paint.color = accent
            for (n in 1..12) {
                // Keep the six-o'clock position clear for the integrated time sub-dial.
                if (n != 6) {
                    val angle = Math.PI * n / 6.0 - Math.PI / 2.0
                    val nr = radius * .66f
                    canvas.drawText(n.toString(), cx + cos(angle).toFloat() * nr, cy + sin(angle).toFloat() * nr + paint.textSize * .34f, paint)
                }
            }
            // A recessed, legible time window integrated into the lower part of the watch face.
            paint.style = Paint.Style.FILL
            val timeWindow = RectF(
                cx - radius * .49f, cy + radius * .795f,
                cx + radius * .49f, cy + radius * .955f
            )
            paint.color = Color.argb(220, 7, 12, 20)
            canvas.drawRoundRect(timeWindow, radius * .075f, radius * .075f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = radius * .008f
            paint.shader = android.graphics.LinearGradient(
                timeWindow.left, timeWindow.top, timeWindow.right, timeWindow.bottom,
                intArrayOf(Color.WHITE, accent, Color.rgb(86, 55, 22)),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(timeWindow, radius * .075f, radius * .075f, paint)
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
            paint.textSize = radius * .105f
            paint.color = Color.WHITE
            canvas.drawText(
                now.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", appLocale)),
                cx, cy + radius * .905f, paint
            )
            fun hand(value: Float, max: Float, length: Float, stroke: Float, color: Int) {
                val angle = value / max * (2.0 * Math.PI) - Math.PI / 2.0
                val ex = cx + cos(angle).toFloat() * radius * length
                val ey = cy + sin(angle).toFloat() * radius * length
                // Raised shadow, metallic hand body and fine highlight edge.
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = stroke * 1.65f
                paint.color = Color.argb(180, 0, 0, 0)
                paint.setShadowLayer(radius * .018f, radius * .008f, radius * .012f, Color.BLACK)
                canvas.drawLine(cx + radius * .012f, cy + radius * .016f, ex + radius * .012f, ey + radius * .016f, paint)
                paint.clearShadowLayer()
                paint.strokeWidth = stroke
                paint.color = color
                canvas.drawLine(cx, cy, ex, ey, paint)
                paint.strokeWidth = maxOf(radius * .003f, stroke * .16f)
                paint.color = Color.argb(170, 255, 255, 255)
                canvas.drawLine(cx - radius * .004f, cy - radius * .004f, ex - radius * .004f, ey - radius * .004f, paint)
                paint.style = Paint.Style.FILL
            }
            hand(now.hour % 12 + now.minute / 60f + now.second / 3600f, 12f, .46f, radius * .055f, hourColor)
            hand(now.minute + now.second / 60f + now.nano / 60_000_000_000f, 60f, .67f, radius * .032f, minuteColor)
            hand(now.second + now.nano / 1_000_000_000f, 60f, .78f, radius * .012f, secondColor)
            paint.style = Paint.Style.FILL
            paint.setShadowLayer(radius * .025f, 0f, radius * .012f, Color.BLACK)
            paint.shader = android.graphics.RadialGradient(
                cx - radius * .012f, cy - radius * .018f, radius * .07f,
                intArrayOf(Color.WHITE, accent, Color.rgb(74, 48, 22)),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius * .062f, paint)
            paint.clearShadowLayer()
            paint.shader = null
            paint.color = face
            canvas.drawCircle(cx, cy, radius * .021f, paint)
            }
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            paint.color = accent
            // Time is displayed inside the watch face (analog sub-dial or digital display),
            // never as a duplicate line beneath the watch.
            paint.textSize = w * .034f
            paint.color = Color.LTGRAY
            canvas.drawText(now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", appLocale)), cx, h * .835f, paint)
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
    val selectedZone = selectedClockZone(context)
    val triggerAtMillis = nextHourlyChimeInstant(ZonedDateTime.now(selectedZone)).toEpochMilli()

    // Keep the hourly alarm alive if exact-alarm access is revoked between checks.
    runCatching {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
    }.recoverCatching {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
    }
}

class HourlyChimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("hourly_chime", false)) return
        ensureHourlyChimeScheduled(context)

        val pendingResult = goAsync()
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        fun finishPending() {
            if (finished.compareAndSet(false, true)) pendingResult.finish()
        }
        val appLocale = selectedClockLocale(context)
        val selectedZone = selectedClockZone(context)
        val spokenTime = spokenTimePrefix(appLocale.toLanguageTag()) + ZonedDateTime.now(selectedZone).toLocalDateTime()
            .format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", appLocale))
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(context.applicationContext) { result ->
            if (result == TextToSpeech.SUCCESS) {
                var language = engine.setLanguage(appLocale)
                var phrase = spokenTime
                if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Fall back to a known default voice instead of retrying the same unsupported locale.
                    language = engine.setLanguage(Locale.US)
                    phrase = "The time is " + ZonedDateTime.now(selectedZone).toLocalDateTime()
                        .format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.US))
                }
                if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                    runCatching { engine.shutdown() }
                    finishPending()
                } else {
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            runCatching { engine.shutdown() }
                            finishPending()
                        }
                        override fun onError(utteranceId: String?) {
                            runCatching { engine.shutdown() }
                            finishPending()
                        }
                    })
                    val speakStatus = runCatching {
                        engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "smarttools-hourly-chime")
                    }.getOrDefault(TextToSpeech.ERROR)
                    if (speakStatus == TextToSpeech.ERROR) {
                        runCatching { engine.shutdown() }
                        finishPending()
                    }
                }
            } else {
                runCatching { engine.shutdown() }
                finishPending()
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
