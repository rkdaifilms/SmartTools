package com.smarttools.calendar

import android.media.MediaPlayer
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.io.File

/**
 * Plays a previously rendered, locally stored MP4 as a wallpaper.
 * It never renders clock geometry and performs no network or backend work.
 */
class VideoClockWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()

    private inner class VideoEngine : Engine() {
        private var player: MediaPlayer? = null
        private var visible = false
        private var surfaceReady = false
        private var prepared = false
        private var destroyed = false

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceReady = true
            prepareLocalVideo(holder)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            // Android may deliver onSurfaceChanged without a usable onSurfaceCreated
            // callback for this engine lifecycle. Always make the surface ready here
            // and start preparing the saved MP4 if no player exists yet.
            surfaceReady = true
            val current = player
            if (current == null) {
                prepareLocalVideo(holder)
            } else {
                runCatching { current.setDisplay(holder) }
                    .onFailure { prepareLocalVideo(holder) }
            }
            syncPlayback()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            syncPlayback()
        }

        override fun onDestroy() {
            destroyed = true
            visible = false
            releasePlayer()
            super.onDestroy()
        }

        private fun prepareLocalVideo(holder: SurfaceHolder) {
            releasePlayer()
            val path = getSharedPreferences("smarttools_clock", MODE_PRIVATE)
                .getString("video_wallpaper_file", null) ?: return
            val file = File(path)
            if (!file.isFile || file.length() <= 0L) return

            val next = MediaPlayer()
            player = next
            prepared = false
            try {
                next.setDisplay(holder)
                next.isLooping = true
                next.setVolume(0f, 0f)
                next.setOnPreparedListener { media ->
                    if (destroyed || player !== media) return@setOnPreparedListener
                    prepared = true
                    syncPlayback()
                }
                next.setOnErrorListener { media, _, _ ->
                    if (player === media) releasePlayer()
                    true
                }
                next.setDataSource(file.absolutePath)
                next.prepareAsync()
            } catch (_: Exception) {
                releasePlayer()
            }
        }

        private fun syncPlayback() {
            val current = player ?: return
            if (!prepared || destroyed || !surfaceReady) return
            try {
                if (visible && !current.isPlaying) current.start()
                else if (!visible && current.isPlaying) current.pause()
            } catch (_: IllegalStateException) {
                releasePlayer()
            }
        }

        private fun releasePlayer() {
            prepared = false
            val old = player
            player = null
            if (old != null) {
                runCatching { old.setOnPreparedListener(null) }
                runCatching { old.setOnErrorListener(null) }
                runCatching { old.stop() }
                runCatching { old.reset() }
                runCatching { old.release() }
            }
        }
    }
}
