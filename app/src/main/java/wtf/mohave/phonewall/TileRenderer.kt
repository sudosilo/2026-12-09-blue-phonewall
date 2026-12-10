package wtf.mohave.phonewall

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

class TileRenderer(private val density: Float, private val flow: FlowRenderer) {
    private val gap = 0.10
    private val epochSec = 30.0
    private val sweepSec = 2.4
    private val spinSec = 0.9
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val oval = RectF()

    private fun hash(a: Long, b: Long, c: Long): Long {
        var x = a * 0x9E3779B97F4A7C15uL.toLong() xor (b * 0xC2B2AE3D27D4EB4FuL.toLong()) xor (c * 0x165667B19E3779F9L)
        x = x xor (x ushr 31); x *= 0x7FB5D329728EA185L; x = x xor (x ushr 27); x *= -0x7E25210B43D22E5BL; x = x xor (x ushr 33)
        return x and Long.MAX_VALUE
    }

    private fun gridFor(epoch: Long): Int = ((epoch / 3) % 4).toInt()

    private fun squarePattern(p: Int, i: Long, j: Long, epoch: Long): Int = when (p) {
        0 -> ((i + j) and 1L).toInt()
        1 -> (j and 1L).toInt()
        2 -> (i and 1L).toInt()
        3 -> 0
        4 -> (((i shr 1) + (j shr 1)) and 1L).toInt() xor ((i + j) and 1L).toInt()
        else -> (hash(i, j, epoch) and 1L).toInt()
    }

    private fun hexPattern(p: Int, q: Long, r: Long, epoch: Long): Int = when (p) {
        0 -> 0
        1 -> 1
        2 -> (r and 1L).toInt()
        3 -> (q and 1L).toInt()
        4 -> ((q + r) and 1L).toInt()
        else -> (hash(q, r, epoch) and 1L).toInt()
    }

    private fun patternFor(epoch: Long): Int = (hash(epoch, 77, 5) % 6).toInt()

    private fun progress(t: Double, gx: Double, epochStart: Double): Double {
        val local = t - epochStart - gx * sweepSec / 3.0
        return (local / spinSec).coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }
    }

    fun draw(c: Canvas, w: Int, h: Int, slotIn: Int, countIn: Int, ms: Long, live: Boolean) {
        val count = countIn.coerceAtLeast(1)
        val slot = slotIn.coerceIn(0, count - 1)
        val t = (ms % 3_600_000_000L) / 1000.0
        flow.drawBackground(c, w, h, slot, count, t * 0.2, live)
        val epoch = floor(t / epochSec).toLong()
        val epochStart = epoch * epochSec
        val x0 = slot * (1.0 + gap)
        val unit = w.toDouble()
        val grid = gridFor(epoch)
        val gridPrev = gridFor(epoch - 1)
        val fadeIn = if (grid != gridPrev) ((t - epochStart) / 1.2).coerceIn(0.0, 1.0) else 1.0
        if (fadeIn < 1.0) drawGrid(c, w, h, x0, unit, gridPrev, epoch - 1, t, epochStart - epochSec, (255 * (1 - fadeIn)).toInt(), true)
        drawGrid(c, w, h, x0, unit, grid, epoch, t, epochStart, (255 * fadeIn).toInt(), grid == gridPrev)
    }

    private fun drawGrid(c: Canvas, w: Int, h: Int, x0: Double, unit: Double, grid: Int, epoch: Long, t: Double, epochStart: Double, alpha: Int, animate: Boolean) {
        if (alpha <= 2) return
        val pNew = patternFor(epoch)
        val pOld = patternFor(epoch - 1)
        val spinBucket = floor(t / 2.5).toLong()
        if (grid != 1) {
            val s = 1.0 / 6.0
            val S = (s * unit).toFloat()
            glow.strokeWidth = S * 0.22f; core.strokeWidth = (2.6f * density).coerceAtLeast(S * 0.05f)
            glow.color = Color.argb(alpha * 50 / 255, 255, 255, 255)
            core.color = Color.argb(alpha * 225 / 255, 255, 255, 255)
            edge.strokeWidth = 1f * density; edge.color = Color.argb(alpha * 22 / 255, 255, 255, 255)
            val iStart = floor(x0 / s).toLong() - 1
            val iEnd = floor((x0 + 1.0) / s).toLong() + 1
            val jEnd = (h / S).toLong() + 1
            for (i in iStart..iEnd) for (j in 0..jEnd) {
                val gx = (i + 0.5) * s
                val cx = ((gx - x0) * unit).toFloat()
                val cy = ((j + 0.5) * S).toFloat()
                val oNew = squarePattern(pNew, i, j, epoch)
                val oOld = squarePattern(pOld, i, j, epoch - 1)
                var angle = oNew * 90f
                if (animate && oNew != oOld) {
                    angle = oOld * 90f + (if (oNew > oOld) 90f else -90f) * progress(t, gx, epochStart).toFloat()
                }
                if (hash(i, j, spinBucket) % 97L == 0L) {
                    val sp = ((t - spinBucket * 2.5) / spinSec).coerceIn(0.0, 1.0)
                    angle += 180f * (sp * sp * (3 - 2 * sp)).toFloat()
                }
                c.save(); c.translate(cx, cy); c.rotate(angle)
                c.drawRect(-S / 2, -S / 2, S / 2, S / 2, edge)
                for (pass in 0..1) {
                    val p = if (pass == 0) glow else core
                    when (grid) {
                        0 -> {
                            oval.set(-S, -S, 0f, 0f); c.drawArc(oval, 0f, 90f, false, p)
                            oval.set(0f, 0f, S, S); c.drawArc(oval, 180f, 90f, false, p)
                        }
                        2 -> {
                            c.drawLine(-S / 2, -S / 2, S / 2, S / 2, p)
                        }
                        else -> {
                            for (rr in floatArrayOf(S * 0.25f, S * 0.75f)) {
                                oval.set(-S / 2 - rr, -S / 2 - rr, -S / 2 + rr, -S / 2 + rr); c.drawArc(oval, 0f, 90f, false, p)
                                oval.set(S / 2 - rr, S / 2 - rr, S / 2 + rr, S / 2 + rr); c.drawArc(oval, 180f, 90f, false, p)
                            }
                        }
                    }
                }
                c.restore()
            }
        } else {
            val R = 1.0 / 10.0
            val Rp = (R * unit).toFloat()
            val colW = 1.5 * R
            val rowH = sqrt(3.0) * R
            glow.strokeWidth = Rp * 0.24f; core.strokeWidth = (2.6f * density).coerceAtLeast(Rp * 0.05f)
            glow.color = Color.argb(alpha * 50 / 255, 255, 255, 255)
            core.color = Color.argb(alpha * 225 / 255, 255, 255, 255)
            val qStart = floor(x0 / colW).toLong() - 1
            val qEnd = floor((x0 + 1.0) / colW).toLong() + 1
            val rEnd = (h / (rowH * unit)).toLong() + 1
            for (q in qStart..qEnd) for (r in -1..rEnd) {
                val gx = q * colW
                val gy = rowH * (r + 0.5 * (q and 1L))
                val cx = ((gx - x0) * unit).toFloat()
                val cy = (gy * unit).toFloat()
                val oNew = hexPattern(pNew, q, r, epoch)
                val oOld = hexPattern(pOld, q, r, epoch - 1)
                var angle = oNew * 60f
                if (animate && oNew != oOld) {
                    angle = oOld * 60f + (if (oNew > oOld) 60f else -60f) * progress(t, gx, epochStart).toFloat()
                }
                if (hash(q, r, spinBucket) % 89L == 0L) {
                    val sp = ((t - spinBucket * 2.5) / spinSec).coerceIn(0.0, 1.0)
                    angle += 120f * (sp * sp * (3 - 2 * sp)).toFloat()
                }
                c.save(); c.translate(cx, cy); c.rotate(angle)
                val half = Rp / 2f
                for (pass in 0..1) {
                    val p = if (pass == 0) glow else core
                    for (k in 0..2) {
                        val th = (k * 120.0) * PI / 180.0
                        val vx = (Rp * cos(th)).toFloat(); val vy = (Rp * sin(th)).toFloat()
                        oval.set(vx - half, vy - half, vx + half, vy + half)
                        c.drawArc(oval, (k * 120f + 120f), 120f, false, p)
                    }
                }
                c.restore()
            }
        }
    }
}
