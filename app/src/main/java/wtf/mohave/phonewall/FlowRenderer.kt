package wtf.mohave.phonewall

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

object FlowPrefs {
    const val FILE = "phonewall"
    val PALETTE = intArrayOf(
        0xFFFF8A28.toInt(), 0xFF2D7DFF.toInt(), 0xFF26C474.toInt(),
        0xFF9B5CFF.toInt(), 0xFFFF4D5E.toInt(), 0xFFFFC21A.toInt()
    )
    val NAMES = arrayOf("Orange", "Blue", "Green", "Purple", "Red", "Yellow")
    fun slot(c: Context) = c.getSharedPreferences(FILE, 0).getInt("slot", 0)
    fun count(c: Context) = c.getSharedPreferences(FILE, 0).getInt("count", 3)
    fun mode(c: Context) = c.getSharedPreferences(FILE, 0).getInt("mode", 0)
    fun saveMode(c: Context, m: Int) { c.getSharedPreferences(FILE, 0).edit().putInt("mode", m).apply() }
    fun save(c: Context, slot: Int, count: Int) {
        c.getSharedPreferences(FILE, 0).edit().putInt("slot", slot).putInt("count", count).apply()
    }
}

class FlowRenderer(private val density: Float) {
    private val gap = 0.10
    private val ribbons = (0 until 9).map { k ->
        val r = java.util.Random(7L + k * 31L)
        Ribbon(
            base = 0.12 + 0.09 * k,
            amp = 0.05 + 0.03 * r.nextDouble(),
            lam = 1.6 + 1.6 * r.nextDouble(),
            phase = r.nextDouble() * 2 * PI,
            speed = (0.05 + 0.06 * r.nextDouble()) * (if (k % 2 == 0) 1 else -1),
            sparkSpeed = 0.35 + 0.35 * r.nextDouble(),
            sparkOffset = r.nextDouble() * 10.0,
            sparkDir = if (k % 2 == 0) 1 else -1,
            tint = if (k % 3 == 0) Color.rgb(220, 236, 255) else Color.WHITE
        )
    }
    private val bg = Paint()
    private val haze = Paint()
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 22f * density; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val glow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 10f * density; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f * density; strokeCap = Paint.Cap.ROUND
    }
    private val spark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val sparkHead = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    private class Ribbon(
        val base: Double, val amp: Double, val lam: Double, val phase: Double, val speed: Double,
        val sparkSpeed: Double, val sparkOffset: Double, val sparkDir: Int, val tint: Int
    )

    fun mix(a: Int, b: Int, u: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * u).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * u).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * u).toInt()
    )

    fun colorFor(slot: Int, count: Int): Int =
        FlowPrefs.PALETTE[((slot % FlowPrefs.PALETTE.size) + FlowPrefs.PALETTE.size) % FlowPrefs.PALETTE.size]

    private fun ribbonY(r: Ribbon, gx: Double, t: Double, h: Int): Float {
        val a = 2 * PI * gx / r.lam + r.phase + t * r.speed
        val b = 2 * PI * gx / (r.lam * 0.37) + r.phase * 1.7 - t * r.speed * 0.6
        return ((r.base + r.amp * sin(a) + r.amp * 0.3 * sin(b)) * h).toFloat()
    }

    private val terr = Paint(Paint.ANTI_ALIAS_FLAG)
    private val front = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val tpath = Path()

    private fun borderX(seam: Int, gy: Double, t: Double): Double {
        val base = (seam + 1) * (1.0 + gap) - gap / 2
        val ph = seam * 2.1
        val push = 0.30 * sin(t * 2 * PI / 20.0 + ph) + 0.08 * sin(t * 2 * PI / 7.3 + ph * 1.3)
        val wave = 0.05 * sin(gy * 7.0 + t * 1.6 + ph) + 0.025 * sin(gy * 17.0 - t * 2.3)
        return base + push + wave
    }

    private fun drawTerritory(c: Canvas, w: Int, h: Int, x0: Double, seam: Int, t: Double, neighbor: Int, own: Int, leftSide: Boolean) {
        tpath.reset()
        val step = (8f * density).coerceAtLeast(6f)
        val edgeX = if (leftSide) -50f else w + 50f
        tpath.moveTo(edgeX, -10f)
        var y = -10f
        var anyIn = false
        while (y <= h + 10f) {
            val bx = ((borderX(seam, y / w.toDouble(), t) - x0) * w).toFloat()
            if (bx > -60f && bx < w + 60f) anyIn = true
            tpath.lineTo(bx, y)
            y += step
        }
        tpath.lineTo(edgeX, h + 10f)
        tpath.close()
        if (!anyIn) {
            val bx = ((borderX(seam, 0.0, t) - x0) * w).toFloat()
            if ((leftSide && bx < 0) || (!leftSide && bx > w)) return
        }
        terr.color = neighbor
        c.drawPath(tpath, terr)
        val mid = mix(neighbor, own, 0.5f)
        front.color = Color.argb(110, Color.red(mid), Color.green(mid), Color.blue(mid))
        front.strokeWidth = 34f * density
        tpath.reset()
        y = -10f
        var first = true
        while (y <= h + 10f) {
            val bx = ((borderX(seam, y / w.toDouble(), t) - x0) * w).toFloat()
            if (first) { tpath.moveTo(bx, y); first = false } else tpath.lineTo(bx, y)
            y += step
        }
        c.drawPath(tpath, front)
        front.strokeWidth = 14f * density
        front.color = Color.argb(150, Color.red(mid), Color.green(mid), Color.blue(mid))
        c.drawPath(tpath, front)
    }

    fun drawBackground(c: Canvas, w: Int, h: Int, slot: Int, count: Int, t: Double, live: Boolean) {
        val own = colorFor(slot, count)
        c.drawColor(own)
        val x0 = slot * (1.0 + gap)
        val tt = t * 5.0
        if (slot > 0) drawTerritory(c, w, h, x0, slot - 1, tt, colorFor(slot - 1, count), own, true)
        if (slot < count - 1) drawTerritory(c, w, h, x0, slot, tt, colorFor(slot + 1, count), own, false)
        haze.shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
            intArrayOf(Color.argb(70, 255, 255, 255), Color.argb(0, 255, 255, 255), Color.argb(40, 0, 0, 0)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), haze)
        if (!live) {
            c.drawColor(Color.argb(70, 255, 255, 255))
        }
    }

    fun draw(c: Canvas, w: Int, h: Int, slotIn: Int, countIn: Int, ms: Long, live: Boolean = true) {
        val count = countIn.coerceAtLeast(1)
        val slot = slotIn.coerceIn(0, count - 1)
        val ts = (ms % 3_600_000_000L) / 1000.0
        val t = ts * 0.2
        drawBackground(c, w, h, slot, count, t, live)
        val x0 = slot * (1.0 + gap)
        val span = count * (1.0 + gap) - gap
        val step = (6f * density).coerceAtLeast(4f)
        for (r in ribbons) {
            path.reset()
            var x = -step
            var first = true
            while (x <= w + step) {
                val gx = x0 + x / w
                val y = ribbonY(r, gx, t, h)
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
                x += step
            }
            glow.color = Color.argb(28, Color.red(r.tint), Color.green(r.tint), Color.blue(r.tint))
            glow2.color = Color.argb(60, Color.red(r.tint), Color.green(r.tint), Color.blue(r.tint))
            core.color = Color.argb(215, Color.red(r.tint), Color.green(r.tint), Color.blue(r.tint))
            c.drawPath(path, glow)
            c.drawPath(path, glow2)
            c.drawPath(path, core)

            if (!live) continue
            val cycle = span + 1.6
            val raw = (ts * r.sparkSpeed * 0.5 + r.sparkOffset) / cycle
            val frac = raw - floor(raw)
            val head = if (r.sparkDir > 0) frac * cycle - 0.8 else span + 0.8 - frac * cycle
            val tail = 0.45
            val segs = 48
            for (i in 0 until segs) {
                val f0 = i / segs.toDouble()
                val f1 = (i + 1) / segs.toDouble()
                val ga = head - r.sparkDir * tail * (1 - f0)
                val gb = head - r.sparkDir * tail * (1 - f1)
                val xa = ((ga - x0) * w).toFloat()
                val xb = ((gb - x0) * w).toFloat()
                if ((xa < -20 && xb < -20) || (xa > w + 20 && xb > w + 20)) continue
                spark.strokeWidth = (2f + 5f * f1.toFloat()) * density
                spark.color = Color.argb((40 + 215 * f1 * f1).toInt(), 255, 255, 255)
                c.drawLine(xa, ribbonY(r, ga, t, h), xb, ribbonY(r, gb, t, h), spark)
            }
            val hx = ((head - x0) * w).toFloat()
            if (hx > -40 && hx < w + 40) {
                val hy = ribbonY(r, head, t, h)
                sparkHead.color = Color.argb(40, 235, 245, 255)
                c.drawCircle(hx, hy, 16f * density, sparkHead)
                sparkHead.color = Color.argb(90, 235, 245, 255)
                c.drawCircle(hx, hy, 9f * density, sparkHead)
                sparkHead.color = Color.argb(240, 255, 255, 255)
                c.drawCircle(hx, hy, 4.5f * density, sparkHead)
            }
        }
    }
}
