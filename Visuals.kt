package com.optimez.riff

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private fun blend(a: Int, b: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    return Color.argb(
        (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).toInt(),
        (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
    )
}

// Animasi masuk 3D berurutan (fade + naik + skala kedalaman). Jalan walau Animation Scale OFF.
object Fx {
    fun cascade(parent: ViewGroup) {
        val d = parent.resources.displayMetrics.density
        val t0 = SystemClock.uptimeMillis()
        val n = minOf(parent.childCount, 10)
        for (i in 0 until n) {
            val v = parent.getChildAt(i)
            v.alpha = 0f
            v.translationY = 22f * d
            v.scaleX = 0.96f
            v.scaleY = 0.96f
        }
        val step = object : Runnable {
            override fun run() {
                val el = SystemClock.uptimeMillis() - t0
                var done = true
                for (i in 0 until minOf(parent.childCount, 10)) {
                    val v = parent.getChildAt(i)
                    val t = if (el > 1500L) 1f else ((el - i * 45L) / 340f).coerceIn(0f, 1f)
                    val e = 1f - (1f - t) * (1f - t) * (1f - t)
                    v.alpha = e
                    v.translationY = (1f - e) * 22f * d
                    val sc = 0.96f + 0.04f * e
                    v.scaleX = sc
                    v.scaleY = sc
                    if (t < 1f) done = false
                }
                if (!done) parent.postOnAnimation(this)
            }
        }
        parent.postOnAnimation(step)
    }
}

// Handle Game Space 3D di overlay: chassis chamfered, inti energi, kilau bergerak, panah naik.
class HandleView(c: Context, private val accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val cut = 8f * d
    private var clip = Path()
    private val arrow = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d }
    private val bevel = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d }
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chev = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.8f * d
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.22f
        textAlign = Paint.Align.CENTER; color = Color.WHITE
    }
    private val sheenW = 64f * d

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension((192 * d).toInt(), (32 * d).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        clip = chamferPath(w.toFloat(), h.toFloat(), cut, true, true, true, true, d)
        val mid = blend(Color.parseColor("#F00C1018"), accent, 0.32f)
        fill.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(Color.parseColor("#F0090C12"), mid, Color.parseColor("#F0090C12")),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        sheen.shader = LinearGradient(
            0f, 0f, sheenW, 0f,
            intArrayOf(Color.TRANSPARENT, Color.argb(85, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val now = SystemClock.uptimeMillis()
        val pulse = (0.5 + 0.5 * sin(now / 480.0)).toFloat()

        cv.drawPath(clip, fill)
        cv.save()
        cv.clipPath(clip)
        val f = (now % 2600L) / 2600f
        cv.translate(-sheenW + (w + 2 * sheenW) * f, 0f)
        cv.drawRect(0f, 0f, sheenW, h, sheen)
        cv.restore()

        bevel.color = Color.argb(45, 255, 255, 255)
        cv.drawLine(cut, 2f * d, w - cut, 2f * d, bevel)

        edge.color = Color.argb(
            (130 + 125 * pulse).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent)
        )
        cv.drawPath(clip, edge)

        val bob = (sin(now / 340.0) * 1.6 * d).toFloat()
        chev.color = Color.argb((160 + 90 * pulse).toInt(), 255, 255, 255)
        val cy = h / 2f + bob
        for (x in floatArrayOf(18f * d, w - 18f * d)) {
            arrow.reset()
            arrow.moveTo(x - 4.5f * d, cy + 2.2f * d)
            arrow.lineTo(x, cy - 2.2f * d)
            arrow.lineTo(x + 4.5f * d, cy + 2.2f * d)
            cv.drawPath(arrow, chev)
        }

        txt.textSize = 9f * sp
        val fm = txt.fontMetrics
        cv.drawText("ROG X-SPACE", w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f, txt)
        postInvalidateDelayed(36)
    }
}

// Grafik batang 3D isometrik 7 hari waktu bermain. Batang memiliki sisi depan, sisi kanan 3D, dan tutup atas.
class WeekBars(c: Context, private val accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var data = LongArray(7)
    private var labels: List<String> = emptyList()
    private val shown = FloatArray(7)
    private var lastT = 0L
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sideP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER
    }

    fun set(v: LongArray, l: List<String>) {
        if (v.contentEquals(data) && l == labels) return
        data = v.copyOf()
        labels = l
        lastT = 0L
        invalidate()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (108 * d).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastT == 0L) 16f else (now - lastT).coerceIn(0L, 64L).toFloat()
        lastT = now
        val mx = max(data.maxOrNull() ?: 0L, 1800L).toFloat()
        val w = width.toFloat()
        val h = height.toFloat()
        val labelH = 18f * d
        val topPad = 20f * d
        val chartH = h - labelH - topPad
        val slot = w / 7f
        val bw = slot * 0.44f
        val depth = min(bw * 0.30f, 7f * d)
        var moving = false

        for (i in 0 until 7) {
            val tgt = data[i] / mx
            shown[i] += (tgt - shown[i]) * (1f - exp(-dt / 170f))
            if (abs(tgt - shown[i]) < 0.004f) shown[i] = tgt else moving = true

            val cx = slot * (i + 0.5f)
            val bh = max(shown[i] * chartH, 4f * d)
            val l = cx - bw / 2f
            val r = cx + bw / 2f
            val bot = topPad + chartH
            val top = bot - bh
            val today = i == 6

            val baseCol = if (today) accent else Color.parseColor("#323B4B")
            if (today && data[i] > 0L) {
                glowP.color = Pal.alpha(accent, 42)
                cv.drawRect(l - 4f * d, top - 4f * d, r + depth + 3f * d, bot + 2f * d, glowP)
            }

            // Muka depan
            bar.shader = LinearGradient(l, top, l, bot, baseCol, Pal.mix(baseCol, Color.BLACK, 0.45f), Shader.TileMode.CLAMP)
            cv.drawRect(l, top, r, bot, bar)

            // Sisi samping kanan 3D
            sideP.color = Pal.mix(baseCol, Color.BLACK, 0.62f)
            path.reset()
            path.moveTo(r, top)
            path.lineTo(r + depth, top - depth * 0.65f)
            path.lineTo(r + depth, bot - depth * 0.65f)
            path.lineTo(r, bot)
            path.close()
            cv.drawPath(path, sideP)

            // Tutup atas 3D
            topP.color = Pal.mix(baseCol, Color.WHITE, if (today) 0.42f else 0.20f)
            path.reset()
            path.moveTo(l, top)
            path.lineTo(l + depth, top - depth * 0.65f)
            path.lineTo(r + depth, top - depth * 0.65f)
            path.lineTo(r, top)
            path.close()
            cv.drawPath(path, topP)

            if (i < labels.size) {
                txt.textSize = 9f * sp
                txt.color = if (today) Color.WHITE else Pal.DIM
                cv.drawText(labels[i], cx, h - 3f * d, txt)
            }
            if (today && data[i] > 0L) {
                txt.textSize = 9f * sp
                txt.color = Color.WHITE
                cv.drawText(Play.dur(data[i]), cx, max(top - depth - 4f * d, 10f * d), txt)
            }
        }
        if (moving) postInvalidateOnAnimation()
    }
}
