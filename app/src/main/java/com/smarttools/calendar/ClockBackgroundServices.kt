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
            val style = prefs.getString("wallpaper_style", "GOLD") ?: "GOLD"
            val appLocale = selectedClockLocale(this@GoldenClockWallpaperService)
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
            paint.shader = android.graphics.RadialGradient(
                cx - radius * .28f, cy - radius * .38f, radius * 1.65f,
                intArrayOf(Color.rgb(250, 232, 185), accent, Color.rgb(72, 48, 22)),
                floatArrayOf(0f, .58f, 1f), android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius * 1.055f, paint)
            paint.clearShadowLayer()
            paint.shader = null
            paint.color = Color.rgb(12, 16, 25)
            canvas.drawCircle(cx, cy, radius * 1.015f, paint)
            paint.shader = android.graphics.RadialGradient(
                cx - radius * .32f, cy - radius * .42f, radius * 1.35f,
                intArrayOf(Color.rgb(92, 102, 119), face, Color.rgb(5, 8, 14)),
                null, android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius * .985f, paint)
            paint.shader = null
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
        val appLocale = selectedClockLocale(context)
        val spokenTime = spokenTimePrefix(appLocale.toLanguageTag()) + LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", appLocale))
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(context.applicationContext) { result ->
            if (result == TextToSpeech.SUCCESS) {
                var language = engine.setLanguage(appLocale)
                var phrase = spokenTime
                if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                    language = engine.setLanguage(appLocale)
                    phrase = "The time is " + LocalDateTime.now()
                        .format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a", appLocale))
                }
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
                    engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "smarttools-hourly-chime")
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
