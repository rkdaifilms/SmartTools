package com.smarttools.calendar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES20
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.time.LocalDateTime
import kotlin.math.cos
import kotlin.math.sin

/**
 * Creates a short, silent AVC loop entirely on-device.
 * Call from a worker thread. The resulting MP4 is stored in app-private files.
 */
object ClockVideoGenerator {
    private const val WIDTH = 720
    private const val HEIGHT = 1280
    private const val FPS = 15
    private const val DURATION_SECONDS = 8
    private const val BIT_RATE = 2_000_000

    fun generate(context: Context, styleId: String): File {
        val output = File(context.filesDir, "clock_wallpaper_${safeName(styleId)}.mp4")
        val temporary = File(context.filesDir, output.name + ".partial")
        runCatching { temporary.delete() }

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var egl: EglWindow? = null
        val muxerState = MuxerState()
        var sawEos = false
        val prefs = context.getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
        val background = prefs.getString("clock_photo_file", null)?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
        val clockX = prefs.getFloat("wallpaper_clock_x", 0.5f).coerceIn(0.12f, 0.88f)
        val clockY = prefs.getFloat("wallpaper_clock_y", 0.39f).coerceIn(0.16f, 0.78f)
        val clockScale = prefs.getFloat("wallpaper_clock_scale", 1f).coerceIn(0.45f, 1.35f)
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val encoderInputSurface = encoder.createInputSurface()
            inputSurface = encoderInputSurface
            val outputMuxer = MediaMuxer(temporary.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = outputMuxer
            encoder.start()
            val eglWindow = EglWindow(encoderInputSurface)
            egl = eglWindow
            val clockSpec = ClockModelCatalog.models.firstOrNull { it.id == styleId } ?: ClockModelCatalog.models.first()
            val renderer = Clock3DRenderer { clockSpec }
            renderer.onSurfaceCreated(null, null)
            renderer.onSurfaceChanged(null, WIDTH, HEIGHT)
            renderer.preserveColorBuffer = true
            renderer.exportScale = clockScale
            renderer.exportOffsetX = (clockX - 0.5f) * 1.55f
            renderer.exportOffsetY = (0.5f - clockY) * 1.75f
            val frameCount = FPS * DURATION_SECONDS
            val capturedTime = LocalDateTime.now()
            for (frame in 0 until frameCount) {
                val frameTime = capturedTime.plusNanos(frame * 1_000_000_000L / FPS)
                val bitmap = renderBackdrop(styleId, background)
                try {
                    GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
                    eglWindow.draw(bitmap)
                } finally {
                    bitmap.recycle()
                }
                renderer.exportTime = frameTime
                renderer.onDrawFrame(null)
                eglWindow.swap(frame * 1_000_000_000L / FPS)
                drain(encoder, outputMuxer, muxerState, false)
            }
            encoder.signalEndOfInputStream()
            val deadline = System.nanoTime() + 15_000_000_000L
            while (!sawEos && System.nanoTime() < deadline) {
                sawEos = drain(encoder, outputMuxer, muxerState, true)
            }
            check(sawEos) { "Video encoder did not finish in time" }
            check(muxerState.started && muxerState.track >= 0) { "Video muxer did not receive an encoded track" }
            outputMuxer.stop()
            outputMuxer.release()
            muxer = null
            eglWindow.release()
            egl = null
            encoderInputSurface.release()
            inputSurface = null
            encoder.stop()
            encoder.release()
            background?.recycle()
            check(temporary.isFile && temporary.length() > 20_000L) { "Generated video is empty" }
            val backup = File(context.filesDir, output.name + ".backup")
            if (backup.exists()) check(backup.delete()) { "Could not clear previous video backup" }
            val hadPreviousOutput = output.exists()
            if (hadPreviousOutput) check(output.renameTo(backup)) { "Could not protect previous video" }
            val installed = temporary.renameTo(output)
            if (!installed) {
                if (hadPreviousOutput && backup.exists()) backup.renameTo(output)
                check(false) { "Could not save generated MP4; previous video was restored when possible" }
            }
            if (backup.exists()) backup.delete()
            context.getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
                .edit().putString("video_wallpaper_file", output.absolutePath).apply()
            return output
        } catch (error: Exception) {
            runCatching { muxer?.release() }
            runCatching { egl?.release() }
            runCatching { inputSurface?.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            temporary.delete()
            background?.recycle()
            throw error
        }
    }

    private class MuxerState {
        var track: Int = -1
        var started: Boolean = false
    }

    private fun drain(
        codec: MediaCodec,
        muxer: MediaMuxer,
        state: MuxerState,
        endOfStream: Boolean
    ): Boolean {
        val info = MediaCodec.BufferInfo()
        while (true) {
            when (val index = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)) {
                MediaCodec.INFO_TRY_AGAIN_LATER -> return false
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    check(!state.started) { "Encoder output format changed more than once" }
                    state.track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    state.started = true
                }
                MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                else -> if (index >= 0) {
                    val buffer = codec.getOutputBuffer(index)
                    try {
                        if (info.size > 0 && buffer != null) {
                            check(state.started && state.track >= 0) { "Muxer is not ready for encoded samples" }
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            muxer.writeSampleData(state.track, buffer, info)
                        }
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return true
                    } finally {
                        codec.releaseOutputBuffer(index, false)
                    }
                }
            }
        }
    }


    /** Paint only the optional photo/colour backdrop; the clock itself is rendered in OpenGL 3D. */
    private fun renderBackdrop(styleId: String, background: Bitmap?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val base = palette(styleId)
        if (background != null && !background.isRecycled) {
            drawCenterCrop(canvas, background)
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), Paint().apply {
                color = Color.argb(82, 0, 0, 0)
            })
        } else {
            canvas.drawColor(base.first)
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = base.third
                alpha = 150
            }
            canvas.drawCircle(WIDTH * 0.5f, HEIGHT * 0.39f, WIDTH * 0.48f, glow)
        }
        return bitmap
    }

    private fun renderFrame(styleId: String, frame: Int, total: Int, background: Bitmap?, clockX: Float, clockY: Float, clockScale: Float, capturedTime: LocalDateTime): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = palette(styleId)
        if (background != null && !background.isRecycled) {
            drawCenterCrop(canvas, background)
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), Paint().apply { color = Color.argb(75, 0, 0, 0) })
        } else canvas.drawColor(palette.first)
        val cx = WIDTH * clockX
        val cy = HEIGHT * clockY
        val radius = 275f * clockScale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 8f }
        paint.color = palette.second
        canvas.drawCircle(cx, cy, radius + 24f, paint)
        paint.strokeWidth = 3f
        canvas.drawCircle(cx, cy, radius + 10f, paint)
        paint.color = Color.argb(110, 255, 255, 255)
        canvas.drawCircle(cx, cy, radius - 12f, paint)
        paint.style = Paint.Style.FILL
        paint.color = palette.third
        canvas.drawCircle(cx, cy, radius - 20f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        for (i in 0 until 60) {
            val a = Math.PI * i / 30.0
            val inner = radius - if (i % 5 == 0) 48f else 30f
            val outer = radius - 12f
            paint.color = if (i % 5 == 0) palette.second else Color.argb(150, 220, 220, 220)
            paint.strokeWidth = if (i % 5 == 0) 5f else 2f
            canvas.drawLine(
                cx + cos(a).toFloat() * inner, cy + sin(a).toFloat() * inner,
                cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer, paint
            )
        }
        // Fine inner guilloche rings and raised hour numerals add dial depth.
        paint.color = Color.argb(90, 255, 255, 255)
        paint.strokeWidth = 1.5f
        for (ring in 1..5) {
            canvas.drawCircle(cx, cy, radius * (0.22f + ring * 0.075f), paint)
        }
        val numeralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = radius * 0.105f
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
            setShadowLayer(5f, 1f, 2f, Color.BLACK)
        }
        for (number in 1..12) {
            val a = Math.PI * number / 6.0 - Math.PI / 2.0
            val nx = cx + cos(a).toFloat() * radius * 0.66f
            val ny = cy + sin(a).toFloat() * radius * 0.66f + numeralPaint.textSize * 0.34f
            canvas.drawText(number.toString(), nx, ny, numeralPaint)
        }
        // A small date aperture at six o'clock.
        val dateRect = RectF(cx - radius * 0.17f, cy + radius * 0.69f, cx + radius * 0.17f, cy + radius * 0.79f)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(5, 10, 18)
        canvas.drawRoundRect(dateRect, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = palette.second
        canvas.drawRoundRect(dateRect, 8f, 8f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = radius * 0.045f
        canvas.drawText(capturedTime.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM")), cx, cy + radius * 0.755f, paint)

        // Slowly orbiting jewel markers give the exported loop visible motion.
        val phase = frame.toFloat() / total * (Math.PI * 2.0).toFloat()
        for (i in 0 until 4) {
            val a = phase + i * (Math.PI / 2.0).toFloat()
            paint.color = palette.second
            canvas.drawCircle(cx + cos(a).toFloat() * radius * 0.75f, cy + sin(a).toFloat() * radius * 0.75f, radius * 0.027f, paint)
        }
        val fractionalSecond = capturedTime.second + capturedTime.nano / 1_000_000_000f
        val minuteValue = capturedTime.minute + fractionalSecond / 60f
        val hourValue = capturedTime.hour % 12 + minuteValue / 60f
        val hourAngle = (hourValue / 12f * (2.0 * Math.PI) - Math.PI / 2.0).toFloat()
        val minuteAngle = (minuteValue / 60f * (2.0 * Math.PI) - Math.PI / 2.0).toFloat()
        val secondAngle = (fractionalSecond / 60f * (2.0 * Math.PI) - Math.PI / 2.0).toFloat()
        paint.color = Color.WHITE
        paint.strokeWidth = radius * 0.045f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(cx, cy, cx + cos(hourAngle) * radius * 0.43f, cy + sin(hourAngle) * radius * 0.43f, paint)
        paint.color = palette.second
        paint.strokeWidth = radius * 0.027f
        canvas.drawLine(cx, cy, cx + cos(minuteAngle) * radius * 0.64f, cy + sin(minuteAngle) * radius * 0.64f, paint)
        paint.color = Color.rgb(255, 80, 80)
        paint.strokeWidth = maxOf(2f, radius * 0.009f)
        canvas.drawLine(cx, cy, cx + cos(secondAngle) * radius * 0.78f, cy + sin(secondAngle) * radius * 0.78f, paint)
        paint.style = Paint.Style.FILL
        paint.color = palette.second
        canvas.drawCircle(cx, cy, radius * 0.05f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(cx, cy, radius * 0.018f, paint)
        return bitmap
    }

    /** Center-crops user photos so the wallpaper keeps the original aspect ratio. */
    private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap) {
        val sourceWidth = bitmap.width.toFloat()
        val sourceHeight = bitmap.height.toFloat()
        val targetRatio = WIDTH.toFloat() / HEIGHT.toFloat()
        val sourceRatio = sourceWidth / sourceHeight
        val sourceRect = if (sourceRatio > targetRatio) {
            val cropWidth = sourceHeight * targetRatio
            val left = (sourceWidth - cropWidth) / 2f
            android.graphics.Rect(
                left.toInt(), 0, (left + cropWidth).toInt().coerceAtMost(bitmap.width), bitmap.height
            )
        } else {
            val cropHeight = sourceWidth / targetRatio
            val top = (sourceHeight - cropHeight) / 2f
            android.graphics.Rect(
                0, top.toInt(), bitmap.width, (top + cropHeight).toInt().coerceAtMost(bitmap.height)
            )
        }
        canvas.drawBitmap(bitmap, sourceRect, RectF(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat()), null)
    }

    private fun palette(styleId: String): Triple<Int, Int, Int> = when {
        styleId.contains("JADE", true) || styleId.contains("EMERALD", true) ->
            Triple(Color.rgb(3, 24, 20), Color.rgb(100, 240, 185), Color.rgb(12, 65, 52))
        styleId.contains("SAPPHIRE", true) || styleId.contains("ICE", true) ->
            Triple(Color.rgb(4, 14, 35), Color.rgb(115, 190, 255), Color.rgb(15, 48, 90))
        styleId.contains("RUBY", true) || styleId.contains("CRIMSON", true) ->
            Triple(Color.rgb(28, 5, 12), Color.rgb(255, 105, 125), Color.rgb(85, 16, 30))
        styleId.contains("SILVER", true) || styleId.contains("PLATINUM", true) ->
            Triple(Color.rgb(10, 16, 25), Color.rgb(225, 235, 245), Color.rgb(55, 65, 80))
        else -> Triple(Color.rgb(24, 13, 5), Color.rgb(245, 195, 95), Color.rgb(82, 53, 20))
    }

    private fun safeName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "classic" }

    private class EglWindow(surface: Surface) {
        private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private val context: android.opengl.EGLContext
        private val window: android.opengl.EGLSurface
        private val program: Int
        private val texture: Int
        private val vertices: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(floatArrayOf(-1f,-1f,0f,1f, 1f,-1f,1f,1f, -1f,1f,0f,0f, 1f,1f,1f,0f)); position(0)
            }
        init {
            check(display != EGL14.EGL_NO_DISPLAY) { "EGL display unavailable" }
            check(EGL14.eglInitialize(display, IntArray(2), 0, IntArray(2), 0)) { "EGL init failed" }
            val attrs = intArrayOf(EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,
                EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT, 0x3142,1,EGL14.EGL_NONE)
            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, attrs, 0, configs, 0, 1, count, 0) && count[0] > 0) { "EGL config unavailable" }
            val ctx = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE),0)
            check(ctx != EGL14.EGL_NO_CONTEXT) { "EGL context failed" }
            context = ctx
            val win = EGL14.eglCreateWindowSurface(display, configs[0], surface, intArrayOf(EGL14.EGL_NONE),0)
            check(win != EGL14.EGL_NO_SURFACE) { "EGL window surface failed" }
            window = win
            check(EGL14.eglMakeCurrent(display,window,window,context)) { "EGL make-current failed" }
            program = createProgram()
            val ids = IntArray(1)
            GLES20.glGenTextures(1,ids,0); texture=ids[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR)
            GLES20.glViewport(0,0,WIDTH,HEIGHT)
        }
        fun draw(bitmap: Bitmap) {
            EGL14.eglMakeCurrent(display,window,window,context)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture)
            android.opengl.GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0)
            GLES20.glUseProgram(program)
            vertices.position(0)
            val pos = GLES20.glGetAttribLocation(program,"aPosition")
            val uv = GLES20.glGetAttribLocation(program,"aTexCoord")
            vertices.position(0); GLES20.glEnableVertexAttribArray(pos)
            GLES20.glVertexAttribPointer(pos,2,GLES20.GL_FLOAT,false,16,vertices)
            vertices.position(2); GLES20.glEnableVertexAttribArray(uv)
            GLES20.glVertexAttribPointer(uv,2,GLES20.GL_FLOAT,false,16,vertices)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4)
        }
        fun swap(presentationNs: Long) {
            EGLExt.eglPresentationTimeANDROID(display, window, presentationNs)
            check(EGL14.eglSwapBuffers(display, window)) { "Frame encode failed" }
        }
        fun release() {
            runCatching {
                EGL14.eglMakeCurrent(display,window,window,context)
                GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
                GLES20.glDeleteProgram(program)
            }
            runCatching { EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT) }
            runCatching { EGL14.eglDestroySurface(display,window) }
            runCatching { EGL14.eglDestroyContext(display,context) }
            runCatching { EGL14.eglTerminate(display) }
        }
        private fun createProgram(): Int {
            val vertex = compile(GLES20.GL_VERTEX_SHADER,
                "attribute vec2 aPosition; attribute vec2 aTexCoord; varying vec2 vTex; void main(){ gl_Position=vec4(aPosition,0.0,1.0); vTex=aTexCoord; }")
            val fragment = compile(GLES20.GL_FRAGMENT_SHADER,
                "precision mediump float; varying vec2 vTex; uniform sampler2D uTexture; void main(){ gl_FragColor=texture2D(uTexture,vTex); }")
            return GLES20.glCreateProgram().also { p ->
                GLES20.glAttachShader(p,vertex); GLES20.glAttachShader(p,fragment); GLES20.glLinkProgram(p)
                val status=IntArray(1); GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,status,0)
                check(status[0]==GLES20.GL_TRUE) { "GL shader link failed" }
                GLES20.glUseProgram(p); GLES20.glUniform1i(GLES20.glGetUniformLocation(p,"uTexture"),0)
            }
        }
        private fun compile(type: Int, source: String): Int = GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader,source); GLES20.glCompileShader(shader)
            val status=IntArray(1); GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,status,0)
            check(status[0]==GLES20.GL_TRUE) { "GL shader compile failed" }
        }
    }
}
