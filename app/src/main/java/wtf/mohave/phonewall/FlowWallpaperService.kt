package wtf.mohave.phonewall

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.net.InetSocketAddress
import java.net.Socket

class FlowWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = FlowEngine()

    inner class FlowEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val renderer = FlowRenderer(resources.displayMetrics.density)
        private val tiles = TileRenderer(resources.displayMetrics.density, renderer)
        @Volatile private var live = false
        @Volatile private var frozenMs = ClockSync.now()
        @Volatile private var checking = true
        private var visible = false
        private var w = 0
        private var h = 0
        private val tick = object : Runnable {
            override fun run() {
                frame()
                if (visible) handler.postDelayed(this, if (live) 16L else 1000L)
            }
        }
        private val checker = Thread {
            while (checking) {
                ClockSync.maybeSync()
                val ok = vpnUp() && vncUp()
                if (live && !ok) frozenMs = ClockSync.now()
                live = ok
                try { Thread.sleep(4000) } catch (e: InterruptedException) { break }
            }
        }

        init { checker.isDaemon = true; checker.start() }

        private fun vpnUp(): Boolean = try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            @Suppress("DEPRECATION")
            cm.allNetworks.any { n -> cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
        } catch (e: Exception) { false }

        private fun vncUp(): Boolean = try {
            Socket().use { s -> s.connect(InetSocketAddress("127.0.0.1", 5900), 500); true }
        } catch (e: Exception) { false }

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
            checking = false
            checker.interrupt()
            handler.removeCallbacks(tick)
            super.onDestroy()
        }

        private fun frame() {
            if (w == 0 || h == 0) return
            val holder = surfaceHolder
            val c = try { if (android.os.Build.VERSION.SDK_INT >= 26) holder.lockHardwareCanvas() else holder.lockCanvas() } catch (e: Exception) { try { holder.lockCanvas() } catch (e2: Exception) { null } } ?: return
            try {
                val ms = if (live) ClockSync.now() else frozenMs
                val ctx = this@FlowWallpaperService
                if (FlowPrefs.mode(ctx) == 1) tiles.draw(c, w, h, FlowPrefs.slot(ctx), FlowPrefs.count(ctx), ms, live)
                else renderer.draw(c, w, h, FlowPrefs.slot(ctx), FlowPrefs.count(ctx), ms, live)
            } finally {
                holder.unlockCanvasAndPost(c)
            }
        }
    }
}
