package wtf.mohave.phonewall

import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class FlowWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = FlowEngine()

    inner class FlowEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val renderer = FlowRenderer(resources.displayMetrics.density)
        private var visible = false
        private var w = 0
        private var h = 0
        private val tick = object : Runnable {
            override fun run() { frame(); if (visible) handler.postDelayed(this, 33) }
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            handler.removeCallbacks(tick)
            if (v) handler.post(tick)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            w = width; h = height
            frame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(tick)
        }

        override fun onDestroy() {
            handler.removeCallbacks(tick)
            super.onDestroy()
        }

        private fun frame() {
            if (w == 0 || h == 0) return
            val holder = surfaceHolder
            val c = try { holder.lockCanvas() } catch (e: Exception) { null } ?: return
            try {
                renderer.draw(c, w, h, FlowPrefs.slot(this@FlowWallpaperService), FlowPrefs.count(this@FlowWallpaperService), System.currentTimeMillis())
            } finally {
                holder.unlockCanvasAndPost(c)
            }
        }
    }
}
