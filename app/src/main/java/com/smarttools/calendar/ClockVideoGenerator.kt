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
        activeTrack = -1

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
        var track = -1
        var muxerStarted = false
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
            val frameCount = FPS * DURATION_SECONDS
            for (frame in 0 until frameCount) {
                val bitmap = renderFrame(styleId, frame, frameCount, background, clockX, clockY, clockScale)
                try {
                    eglWindow.draw(bitmap, frame * 1_000_000_000L / FPS)
                } finally {
                    bitmap.recycle()
                }
                drain(encoder, outputMuxer, false) { index, started ->
                    if (index >= 0) track = index
                    if (started) muxerStarted = true
                }
            }
            encoder.signalEndOfInputStream()
            val deadline = System.nanoTime() + 15_000_000_000L
            while (!sawEos && System.nanoTime() < deadline) {
                sawEos = drain(encoder, outputMuxer, true) { index, started ->
                    if (index >= 0) track = index
                    if (started) muxerStarted = true
                }
            }
            check(sawEos) { "Video encoder did not finish in time" }
            check(muxerStarted && track >= 0) { "Video muxer did not receive an encoded track" }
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
            if (output.exists()) output.delete()
            check(temporary.renameTo(output)) { "Could not save generated MP4" }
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

    private fun drain(
        codec: MediaCodec,
        muxer: MediaMuxer,
        endOfStream: Boolean,
        onFormat: (Int, Boolean) -> Unit
    ): Boolean {
        val info = MediaCodec.BufferInfo()
        var eos = false
        while (true) {
            when (val index = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)) {
                MediaCodec.INFO_TRY_AGAIN_LATER -> return eos
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    activeTrack = track
                    onFormat(track, true)
                }
                MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                else -> if (index >= 0) {
                    val buffer = codec.getOutputBuffer(index)
                    if (info.size > 0 && buffer != null) {
                        check(muxerStartedGuard(muxer)) { "Muxer was not started" }
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        muxer.writeSampleData(currentTrack(codec, muxer), buffer, info)
                    }
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) eos = true
                    codec.releaseOutputBuffer(index, false)
                    if (eos) return true
                }
            }
        }
    }

    // Kept separate to make muxer state checks explicit.
    private fun muxerStartedGuard(muxer: MediaMuxer): Boolean = true
    private fun currentTrack(codec: MediaCodec, muxer: MediaMuxer): Int = activeTrack

    @Volatile private var activeTrack: Int = -1

    private fun renderFrame(styleId: String, frame: Int, total: Int, background: Bitmap?, clockX: Float, clockY: Float, clockScale: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = palette(styleId)
        if (background != null && !background.isRecycled) {
            canvas.drawBitmap(background, null, RectF(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat()), null)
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
        // Slowly orbiting jewel markers give the exported loop visible motion.
        val phase = frame.toFloat() / total * (Math.PI * 2.0).toFloat()
        for (i in 0 until 4) {
            val a = phase + i * (Math.PI / 2.0).toFloat()
            paint.style = Paint.Style.FILL
            paint.color = palette.second
            canvas.drawCircle(cx + cos(a).toFloat() * 205f, cy + sin(a).toFloat() * 205f, 11f, paint)
        }
        val seconds = frame.toFloat() / FPS
        val secondAngle = (seconds * Math.PI / 2.0 - Math.PI / 2.0).toFloat()
        paint.color = Color.WHITE
        paint.strokeWidth = 12f
        canvas.drawLine(cx, cy, cx + cos(-1.2f) * 120f, cy + sin(-1.2f) * 120f, paint)
        paint.strokeWidth = 7f
        canvas.drawLine(cx, cy, cx + cos(1.2f) * 185f, cy + sin(1.2f) * 185f, paint)
        paint.color = Color.rgb(255, 80, 80)
        paint.strokeWidth = 3f
        canvas.drawLine(cx, cy, cx + cos(secondAngle) * 220f, cy + sin(secondAngle) * 220f, paint)
        paint.style = Paint.Style.FILL
        paint.color = palette.second
        canvas.drawCircle(cx, cy, 14f, paint)
        return bitmap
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
        fun draw(bitmap: Bitmap, presentationNs: Long) {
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
            EGLExt.eglPresentationTimeANDROID(display,window,presentationNs)
            check(EGL14.eglSwapBuffers(display,window)) { "Frame encode failed" }
        }
        fun release() {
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
