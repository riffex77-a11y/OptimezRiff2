package com.optimez.riff

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

// Ouroboros 3D Reactor: ular mekanik ROG melingkar dengan cincin gyroskop 3D berputar,
// sisik metalik bervolume, serta gelombang kejut saat ditekan atau selesai optimasi.
class SnakeOrb(c: Context, private val accent: Int) : View(c) {
    companion object {
        const val IDLE = 0
        const val RUN = 1
        const val DONE = 2
        private val OK = Color.parseColor("#2EE59D")
        private const val TWO_PI = 6.2831855f
        private const val COLS = 120
        private const val SEGS = 96
        private const val NECK = 0.2f
        private const val TAIL_END = 0.2f
    }

    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var shown = 0f
    private var last = 0L
    private var doneAt = 0L
    private var pulseAt = -5000L
    private var crawl = 0f
    private var cx = 0f
    private var cy = 0f
    private var rad = 0f

    var state = IDLE
        set(v) {
            if (field != v) {
                field = v
                if (v == RUN) shown = 0f
                if (v == DONE) doneAt = SystemClock.uptimeMillis()
            }
            invalidate()
        }

    var target = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    var score = -1
        set(v) { field = v; invalidate() }
    var scoreColor = Color.WHITE
        set(v) { field = v; invalidate() }

    fun pulseShockwave() {
        pulseAt = SystemClock.uptimeMillis()
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            pulseShockwave()
        }
        return super.onTouchEvent(event)
    }

    private val tube = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val ridge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val gyroP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 0.9f * d
    }
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val glowP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val haloP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; color = Color.WHITE
    }
    private val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER
        letterSpacing = 0.16f; color = Pal.SOFT
    }
    private val headPath = Path()
    private val fangPath = Path()
    private val litArr = FloatArray(COLS * 8)
    private val dimArr = FloatArray(COLS * 8)
    private val px = FloatArray(SEGS + 1)
    private val py = FloatArray(SEGS + 1)
    private val pw = FloatArray(SEGS + 1)
    private val tmp = FloatArray(4)

    private var fT = 0f
    private var fK = 1f
    private var fAmp = 0f
    private var fBw = 0f
    private var fHead = 0f
    private var fSweep = 0f

    private fun mx(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
        )
    }

    private fun pt(u: Float) {
        val th = fHead - NECK - u * fSweep
        val r = 76f * fK + sin(u * 22f + fT * 2.4f) * fAmp
        val q = ((u - 0.89f) / 0.11f).coerceIn(0f, 1f)
        tmp[0] = cx + r * cos(th)
        tmp[1] = cy + r * sin(th)
        tmp[2] = fBw * (1f - 0.82f * Math.pow(q.toDouble(), 1.6).toFloat())
        tmp[3] = th
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        cx = w / 2f
        cy = h / 2f
        rad = minOf(w, h) / 2f - 6f * d
        if (rad > 0f) {
            glowP.shader = RadialGradient(
                cx, cy, rad * 0.88f,
                intArrayOf(Pal.alpha(accent, 85), Pal.alpha(accent, 18), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
    }

    override fun onDetachedFromWindow() {
        last = 0L
        super.onDetachedFromWindow()
    }

    private fun tongue(t: Float): Float {
        val period = if (state == RUN) 0.9f else 2.1f
        val p = (t % period) / period
        return when {
            p < 0.12f -> p / 0.12f
            p < 0.40f -> 1f
            p < 0.55f -> 1f - (p - 0.40f) / 0.15f
            else -> 0f
        }
    }

    // Gambar cincin gyroskop 3D berputar dengan proyeksi perspektif manual (ringan & 60/120fps)
    private fun drawGyroRing(cv: Canvas, radius: Float, tiltX: Float, tiltY: Float, spin: Float, col: Int, widthPx: Float) {
        val steps = 48
        val cosX = cos(tiltX)
        val sinX = sin(tiltX)
        val cosY = cos(tiltY)
        val sinY = sin(tiltY)
        var prevX = 0f; var prevY = 0f; var prevZ = 0f
        for (i in 0..steps) {
            val a = spin + (i.toFloat() / steps) * TWO_PI
            val x0 = radius * cos(a)
            val y0 = radius * sin(a)
            val z0 = 0f
            // Rotasi X
            val y1 = y0 * cosX - z0 * sinX
            val z1 = y0 * sinX + z0 * cosX
            // Rotasi Y
            val x2 = x0 * cosY + z1 * sinY
            val z2 = -x0 * sinY + z1 * cosY
            val persp = 1f / (1f - z2 / (radius * 4.2f))
            val sx = cx + x2 * persp
            val sy = cy + y1 * persp
            if (i > 0) {
                val depthAlpha = (45 + 115 * ((prevZ + radius) / (2f * radius)).coerceIn(0f, 1f)).toInt()
                gyroP.color = Pal.alpha(col, depthAlpha)
                gyroP.strokeWidth = widthPx * (0.7f + 0.5f * ((prevZ + radius) / (2f * radius)).coerceIn(0f, 1f))
                cv.drawLine(prevX, prevY, sx, sy, gyroP)
            }
            prevX = sx; prevY = sy; prevZ = z2
        }
    }

    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        if (rad <= 0f) return
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0.016f else ((now - last) / 1000f).coerceIn(0f, 0.05f)
        last = now
        val t = now / 1000f
        val k = rad / 100f
        val goal: Float = if (state == RUN) target else if (state == DONE) 1f else if (score >= 0) score / 100f else 0f
        shown += (goal - shown) * minOf(1f, dt * 5f)
        val run = state == RUN
        val good = state == DONE
        crawl = (crawl + dt * (if (run) 5.5f + 15f * shown else if (good) 1.8f else 1.2f)) % 1000f

        fT = t
        fK = k
        fAmp = (0.7f + (if (run) 1.0f else 0f)) * k
        fBw = 10f * k * (1f + 0.025f * sin(t * 1.7f))
        fHead = -0.62f + 0.03f * sin(t * 0.8f)
        fSweep = TWO_PI - NECK - TAIL_END

        val litC = if (good) OK else if (state == IDLE && score >= 0) scoreColor else accent
        val glow = if (state == IDLE) 0.50f else 0.65f + 0.35f * shown

        // 1. Cahaya reaktor di pusat
        glowP.alpha = (255 * glow).toInt().coerceIn(0, 255)
        cv.drawCircle(cx, cy, rad * 0.88f, glowP)

        // 2. Cincin gyroskop 3D berputar di belakang/sekitar ular
        val gSpd = if (run) 2.4f else 0.55f
        drawGyroRing(cv, 92f * k, 1.08f + 0.15f * sin(t * 0.7f), 0.38f * cos(t * 0.5f), t * gSpd, litC, 1.4f * d)
        drawGyroRing(cv, 58f * k, -0.95f + 0.12f * cos(t * 0.8f), 0.52f * sin(t * 0.6f), -t * gSpd * 1.3f, Color.WHITE, 1.0f * d)

        // 3. Badan ular 3D: bayangan luar -> pengisi metalik -> punggung specular 3D
        for (i in 0..SEGS) {
            pt(i / SEGS.toFloat())
            px[i] = tmp[0]; py[i] = tmp[1]; pw[i] = tmp[2]
        }
        val edgeLit = mx(Color.WHITE, litC, 0.25f)
        val edgeDim = Color.parseColor("#4D5666")
        val fillLit = mx(Color.parseColor("#161B24"), litC, 0.26f)
        val fillDim = Color.parseColor("#10141C")
        for (pass in 0..2) {
            for (i in 0 until SEGS) {
                val lit = (i + 0.5f) / SEGS <= shown
                val wd = pw[i] + pw[i + 1]
                when (pass) {
                    0 -> {
                        tube.color = if (lit) edgeLit else edgeDim
                        tube.strokeWidth = wd + 2.8f * d
                        cv.drawLine(px[i], py[i], px[i + 1], py[i + 1], tube)
                    }
                    1 -> {
                        tube.color = if (lit) fillLit else fillDim
                        tube.strokeWidth = wd
                        cv.drawLine(px[i], py[i], px[i + 1], py[i + 1], tube)
                    }
                    else -> {
                        // Kilau punggung 3D di bagian atas badan
                        if (lit) {
                            ridge.color = Pal.alpha(Color.WHITE, 70)
                            ridge.strokeWidth = wd * 0.26f
                            cv.drawLine(px[i], py[i] - 1.2f * d, px[i + 1], py[i + 1] - 1.2f * d, ridge)
                        }
                    }
                }
            }
        }

        // 4. Sisik cyber melingkar
        var nl = 0
        var nd = 0
        val frac = crawl % 1f
        val step = fSweep * 76f * k / COLS
        for (j in 0 until COLS) {
            val u = (j + 1f - frac) / COLS
            pt(u)
            val w = tmp[2]
            if (w < 1.4f * k) continue
            val th = tmp[3]
            val nx = cos(th) * w * 0.86f
            val ny = sin(th) * w * 0.86f
            val tx = -sin(th) * step * 0.9f
            val ty = cos(th) * step * 0.9f
            val x = tmp[0]
            val y = tmp[1]
            val arr = if (u <= shown) litArr else dimArr
            var n = if (u <= shown) nl else nd
            arr[n++] = x - nx - tx; arr[n++] = y - ny - ty; arr[n++] = x + nx + tx; arr[n++] = y + ny + ty
            arr[n++] = x - nx + tx; arr[n++] = y - ny + ty; arr[n++] = x + nx - tx; arr[n++] = y + ny - ty
            if (u <= shown) nl = n else nd = n
        }
        hatch.color = Color.parseColor("#6B7588")
        hatch.alpha = 85
        if (nd > 0) cv.drawLines(dimArr, 0, nd, hatch)
        hatch.color = mx(Color.WHITE, litC, 0.16f)
        hatch.alpha = (205 + 50 * sin(t * 1.9f)).toInt().coerceIn(0, 255)
        if (nl > 0) cv.drawLines(litArr, 0, nl, hatch)

        // 5. Penanda ujung progres
        if (shown > 0.01f && shown < 0.995f) {
            pt(shown)
            haloP.style = Paint.Style.FILL
            haloP.color = litC
            haloP.alpha = (100 + 70 * sin(t * 6f)).toInt().coerceIn(0, 255)
            cv.drawCircle(tmp[0], tmp[1], 5.5f * k, haloP)
            haloP.alpha = 255
            cv.drawCircle(tmp[0], tmp[1], 2.2f * k, haloP)
            haloP.style = Paint.Style.STROKE
        }

        // 6. Kepala Ouroboros 3D
        val ext = tongue(t)
        val m = (0.5f + 1.0f * ext) * k
        val hx = cx + 76f * k * cos(fHead)
        val hy = cy + 76f * k * sin(fHead)
        cv.save()
        cv.translate(hx, hy)
        cv.rotate((fHead + 1.5707964f + 0.1f) * 180f / Math.PI.toFloat())
        headPath.reset()
        headPath.moveTo(-20f * k, -11f * k)
        headPath.quadTo(-10f * k, -15.5f * k, 2f * k, -13.5f * k)
        headPath.quadTo(18f * k, -12.5f * k, 30f * k, -7f * k)
        headPath.lineTo(31.5f * k, -4.4f * k - m)
        headPath.lineTo(14f * k, -2.6f * k - m * 0.6f)
        headPath.lineTo(5f * k, 0f)
        headPath.lineTo(14f * k, 2.8f * k + m * 0.6f)
        headPath.lineTo(30f * k, 4.6f * k + m)
        headPath.lineTo(31f * k, 6.8f * k + m)
        headPath.quadTo(14f * k, 12f * k, -2f * k, 12.5f * k)
        headPath.quadTo(-12f * k, 12.5f * k, -20f * k, 10f * k)
        headPath.close()
        fillP.color = fillLit
        cv.drawPath(headPath, fillP)
        lineP.color = edgeLit
        lineP.strokeWidth = 1.5f * d
        cv.drawPath(headPath, lineP)

        lineP.strokeWidth = 0.9f * d
        lineP.alpha = 150
        for (i in 0..5) {
            val x = (-15f + i * 5.5f) * k
            cv.drawLine(x, -11f * k, x + 3f * k, -5f * k, lineP)
            cv.drawLine(x, 10f * k, x + 3f * k, 5f * k, lineP)
        }
        cv.drawLine(4f * k, -9f * k, 26f * k, -6.5f * k, lineP)
        lineP.alpha = 255

        fangPath.reset()
        fangPath.moveTo(25f * k, -3.4f * k - m * 0.8f)
        fangPath.lineTo(21.5f * k, -3f * k - m * 0.7f)
        fangPath.lineTo(23.6f * k, 2.2f * k - m * 0.2f)
        fangPath.close()
        fillP.color = Color.WHITE
        cv.drawPath(fangPath, fillP)
        fangPath.reset()
        fangPath.moveTo(25f * k, 4f * k + m * 0.8f)
        fangPath.lineTo(22f * k, 3.6f * k + m * 0.7f)
        fangPath.lineTo(23.4f * k, 0.2f * k + m * 0.3f)
        fangPath.close()
        cv.drawPath(fangPath, fillP)

        fillP.color = litC
        fillP.alpha = 110
        cv.drawCircle(8f * k, -8f * k, 4.2f * k, fillP)
        fillP.alpha = 255
        fillP.color = mx(Color.WHITE, litC, 0.35f)
        cv.drawCircle(8f * k, -8f * k, 2.1f * k, fillP)
        lineP.color = Color.parseColor("#0B0C0E")
        lineP.strokeWidth = 0.9f * d
        cv.drawLine(8f * k, -9.7f * k, 8f * k, -6.3f * k, lineP)
        fillP.color = Color.WHITE
        cv.drawCircle(27f * k, -6.2f * k, 0.7f * k, fillP)

        if (ext > 0.02f) {
            val len = 22f * k * ext
            val a0 = 0.95f + sin(t * 40f) * 0.04f
            val bx = 29f * k
            val by = 3f * k
            val sx = bx + cos(a0) * len * 0.62f
            val sy = by + sin(a0) * len * 0.62f
            lineP.color = Color.WHITE
            lineP.strokeWidth = 1.3f * d
            cv.drawLine(bx, by, sx, sy, lineP)
            cv.drawLine(sx, sy, sx + cos(a0 - 0.45f) * len * 0.38f, sy + sin(a0 - 0.45f) * len * 0.38f, lineP)
            cv.drawLine(sx, sy, sx + cos(a0 + 0.45f) * len * 0.38f, sy + sin(a0 + 0.45f) * len * 0.38f, lineP)
        }
        cv.restore()

        // 7. Gelombang kejut saat selesai atau ditekan
        val elDone = if (good) (now - doneAt) / 1000f else 99f
        val elPulse = (now - pulseAt) / 1000f
        val shockEl = minOf(elDone, elPulse)
        if (shockEl in 0f..0.85f) {
            val p = shockEl / 0.85f
            haloP.color = if (good) OK else litC
            haloP.strokeWidth = 3f * d
            haloP.alpha = (210 * (1f - p)).toInt().coerceIn(0, 255)
            cv.drawCircle(cx, cy, 18f * k + p * (rad - 14f * k), haloP)
        }

        // 8. Teks tengah
        when (state) {
            RUN -> {
                txt.textSize = 26f * sp
                cv.drawText((shown * 100f).toInt().toString() + "%", cx, cy - (txt.ascent() + txt.descent()) / 2f - 5f * d, txt)
                sub.textSize = 8f * sp
                cv.drawText(if (target < 0.13f) "SCANNING" else "X-OPTIMIZING", cx, cy + 22f * d, sub)
            }
            DONE -> {
                Ico.draw(cv, Ico.CHECK, cx, cy - 10f * d, 26f * d, Color.WHITE)
                txt.textSize = 15f * sp
                cv.drawText("X-READY", cx, cy + 20f * d, txt)
            }
            else -> {
                if (score >= 0) {
                    txt.textSize = 32f * sp
                    cv.drawText((shown * 100f + 0.5f).toInt().toString(), cx, cy - (txt.ascent() + txt.descent()) / 2f - 5f * d, txt)
                    sub.textSize = 8f * sp
                    cv.drawText("ROG SCORE", cx, cy + 22f * d, sub)
                } else {
                    Ico.draw(cv, Ico.BOLT, cx, cy - 6f * d, 30f * d, Color.WHITE)
                    sub.textSize = 8f * sp
                    cv.drawText("OPTIMIZE", cx, cy + 22f * d, sub)
                }
            }
        }
        postInvalidateOnAnimation()
    }
}
