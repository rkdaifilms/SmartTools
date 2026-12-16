package com.smarttools.calendar

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import javax.microedition.khronos.opengles.GL10
import java.time.ZoneId

/** Native OpenGL ES live wallpaper; renders the clock directly, never through MP4. */
class Native3DClockWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = NativeClockEngine()

    private inner class NativeClockEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var egl: EGL10? = null
        private var display: EGLDisplay? = null
        private var context: EGLContext? = null
        private var surface: EGLSurface? = null
        private var renderer: Clock3DRenderer? = null
        private var gl: GL10? = null
        private var width = 1
        private var height = 1

        private val drawTask = object : Runnable {
            override fun run() {
                if (!visible) return
                drawFrame()
                // Reduce refresh rate in Android battery-saver mode; stop entirely when hidden.
                val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
                val frameDelayMs = if (powerManager.isPowerSaveMode) 100L else 33L
                handler.postDelayed(this, frameDelayMs)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
            super.onSurfaceChanged(holder, format, w, h)
            width = w.coerceAtLeast(1)
            height = h.coerceAtLeast(1)
            releaseEgl()
            if (visible) {
                createEgl(holder)
                drawFrame()
            }
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            handler.removeCallbacks(drawTask)
            if (visible) {
                if (surface == null) createEgl(surfaceHolder)
                drawFrame()
                handler.postDelayed(drawTask, 33L)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(drawTask)
            releaseEgl()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawTask)
            releaseEgl()
            super.onDestroy()
        }

        private fun selectedModel(): ClockModelSpec {
            val prefs = getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
            val id = prefs.getString("wallpaper_style", "GOLD") ?: "GOLD"
            return ClockModelCatalog.models.firstOrNull { it.id == id }
                ?: ClockModelCatalog.models.first()
        }

        private fun selectedZoneId(): String {
            val prefs = getSharedPreferences("smarttools_settings", Context.MODE_PRIVATE)
            val country = prefs.getString("selected_country", "NP") ?: "NP"
            val requested = prefs.getString("selected_timezone", null)
            return runCatching { ZoneId.of(requested ?: countryTimeZoneId(country)).id }
                .getOrElse { countryTimeZoneId(country) }
        }

        private fun createEgl(holder: SurfaceHolder) {
            if (!holder.surface.isValid) return
            try {
                val api = EGLContext.getEGL() as EGL10
                val dpy = api.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
                val version = IntArray(2)
                check(dpy != EGL10.EGL_NO_DISPLAY && api.eglInitialize(dpy, version))
                val attributes = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 16,
                    0x3040, 4, // EGL_RENDERABLE_TYPE: OpenGL ES 2
                    EGL10.EGL_NONE
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val count = IntArray(1)
                check(api.eglChooseConfig(dpy, attributes, configs, 1, count) &&
                    count[0] > 0 && configs[0] != null)
                val config = configs[0]!!
                val ctx = api.eglCreateContext(
                    dpy, config, EGL10.EGL_NO_CONTEXT,
                    intArrayOf(0x3098, 2, EGL10.EGL_NONE)
                )
                check(ctx != null && ctx != EGL10.EGL_NO_CONTEXT)
                val win = api.eglCreateWindowSurface(dpy, config, holder, null)
                check(win != null && win != EGL10.EGL_NO_SURFACE)
                check(api.eglMakeCurrent(dpy, win, win, ctx))

                egl = api
                display = dpy
                context = ctx
                surface = win
                gl = ctx.gl as GL10
                renderer = Clock3DRenderer { selectedModel() }.also {
                    it.onSurfaceCreated(gl, config)
                    it.onSurfaceChanged(gl, width, height)
                    val photoPath = getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
                        .getString("clock_photo_file", null)
                    val photoBitmap = photoPath?.let(::decodeWallpaperPhoto)
                    it.setBackgroundPhoto(photoBitmap)
                }
            } catch (_: Throwable) {
                releaseEgl()
            }
        }

        /**
         * Decode user photos at a bounded texture size instead of loading a full camera
         * original into RAM. RGB_565 is sufficient for an opaque wallpaper background.
         */
        private fun decodeWallpaperPhoto(path: String): android.graphics.Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val maxTextureEdge = 2048
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxTextureEdge ||
                bounds.outHeight / sampleSize > maxTextureEdge) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            val decoded = runCatching { BitmapFactory.decodeFile(path, options) }.getOrNull()
                ?: return null
            // Apply EXIF rotation/mirroring before uploading the image into the clock dial.
            val orientation = runCatching {
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val transform = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> transform.setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    transform.setRotate(90f)
                    transform.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> transform.setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    transform.setRotate(-90f)
                    transform.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> transform.setRotate(270f)
            }
            if (transform.isIdentity) return decoded
            return runCatching {
                android.graphics.Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height, transform, true
                ).also { corrected ->
                    if (corrected !== decoded) decoded.recycle()
                }
            }.getOrElse { decoded }
        }

        private fun drawFrame() {
            val api = egl ?: return
            val dpy = display ?: return
            val win = surface ?: return
            val ctx = context ?: return
            try {
                val current = api.eglMakeCurrent(dpy, win, win, ctx)
                if (!current) {
                    // Surface/context can become invalid while Android changes wallpapers.
                    // Recreate EGL on the next frame instead of leaving a permanently blank view.
                    recoverEglSurface()
                    return
                }

                val prefs = getSharedPreferences("smarttools_clock", Context.MODE_PRIVATE)
                renderer?.timeZoneId = selectedZoneId()
                renderer?.clockMode = prefs.getString("clock_mode", "ANALOG")
                    ?.takeIf { it == "DIGITAL" } ?: "ANALOG"
                renderer?.exportScale = prefs.getFloat("wallpaper_clock_scale", 1f).coerceIn(0.45f, 1.35f)
                renderer?.backgroundPhotoZoom = prefs.getFloat("photo_zoom", 1f).coerceIn(1f, 4f)
                renderer?.backgroundPhotoPanX = prefs.getFloat("photo_pan_x", 0f).coerceIn(-1.5f, 1.5f)
                renderer?.backgroundPhotoPanY = prefs.getFloat("photo_pan_y", 0f).coerceIn(-1.5f, 1.5f)
                val clockX = prefs.getFloat("wallpaper_clock_x", 0.5f).coerceIn(0.12f, 0.88f)
                val clockY = prefs.getFloat("wallpaper_clock_y", 0.39f).coerceIn(0.16f, 0.84f)
                // Convert normalized screen coordinates to camera-space units. The old
                // fixed 2.8 multiplier drifted on tall/narrow phones because it ignored
                // the camera field of view and the actual screen aspect ratio.
                val halfViewHeight = 7.2f * kotlin.math.tan(Math.toRadians(17.5)).toFloat()
                val screenAspect = width.toFloat() / height.coerceAtLeast(1)
                renderer?.exportOffsetX = (clockX - 0.5f) * 2f * halfViewHeight * screenAspect
                renderer?.exportOffsetY = (0.5f - clockY) * 2f * halfViewHeight
                renderer?.onDrawFrame(gl)
                if (!api.eglSwapBuffers(dpy, win)) {
                    // eglSwapBuffers may fail independently of eglMakeCurrent.
                    recoverEglSurface()
                }
            } catch (_: Throwable) {
                // Recover only for EGL lifecycle errors. A renderer/programming exception
                // must not cause an endless destroy/recreate loop on every frame.
                val error = runCatching { api.eglGetError() }.getOrNull()
                if (error == 0x300E || // EGL_CONTEXT_LOST
                    error == 0x300D || // EGL_BAD_SURFACE
                    error == 0x300B || // EGL_BAD_NATIVE_WINDOW
                    error == 0x3006 || // EGL_BAD_CONTEXT
                    error == 0x3008    // EGL_BAD_DISPLAY
                ) {
                    recoverEglSurface()
                }
            }
        }

        /**
         * Tear down a stale EGL context and recreate it from the current wallpaper holder.
         * This runs on the engine's main-thread draw loop, so it cannot race visibility callbacks.
         */
        private fun recoverEglSurface() {
            releaseEgl()
            if (visible && surfaceHolder.surface.isValid) {
                createEgl(surfaceHolder)
            }
        }

        private fun releaseEgl() {
            val api = egl
            val dpy = display
            if (api != null && dpy != null && dpy != EGL10.EGL_NO_DISPLAY) {
                runCatching {
                    api.eglMakeCurrent(
                        dpy, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT
                    )
                }
                surface?.let { runCatching { api.eglDestroySurface(dpy, it) } }
                context?.let { runCatching { api.eglDestroyContext(dpy, it) } }
                runCatching { api.eglTerminate(dpy) }
            }
            renderer = null
            gl = null
            surface = null
            context = null
            display = null
            egl = null
        }
    }
}