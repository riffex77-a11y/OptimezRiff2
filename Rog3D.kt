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
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Mesin visual 3D ROG EXTREME:
 * - Kartu 3D chamfered dengan bevel metalik, garis neon taktikal, dan kemiringan sentuh 3D nyata.
 * - Latar belakang cyber-grid perspektif 3D dengan partikel energi hidup.
 * - Matriks frekuensi CPU per-core dengan batang 3D isometrik.
 */
class Rog3DCard(
    c: Context,
    var accent: Int = Pal.accent(0),
    private val cutDp: Int = 14,
    private val tiltEnabled: Boolean = false
) : FrameLayout(c) {
    private val d = c.resources.displayMetrics.density
    private val cut = cutDp * d
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bevelP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d }
    private val innerP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d }
    private val bracketP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f * d; strokeCap = Paint.Cap.SQUARE
    }
    private val sheenP = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shape = Path()
    private var innerShape = Path()
    private var touchX = 0.5f
    private var touchY = 0.5f
    private var pressed = false

    init {
        setWillNotDraw(false)
        clipChildren = false
        cameraDistance = 14000f * d
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w <= 0 || h <= 0) return
        val wf = w.toFloat()
        val hf = h.toFloat()
        shape = chamferPath(wf, hf, cut, tl = true, tr = false, br = true, bl = false, inset = 1f * d)
        innerShape = chamferPath(wf, hf, max(4f * d, cut - 3f * d), tl = true, tr = false, br = true, bl = false, inset = 4f * d)
        fillP.shader = LinearGradient(
            0f, 0f, wf * 0.4f, hf,
            intArrayOf(Pal.CARD_HI, Pal.CARD, Pal.mix(Pal.CARD, Pal.BEVEL_LO, 0.4f)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        bevelP.shader = LinearGradient(
            0f, 0f, wf, hf,
            intArrayOf(Pal.BEVEL_HI, Pal.LINE, Pal.alpha(accent, 140)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (tiltEnabled && width > 0 && height > 0) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    pressed = true
                    touchX = (ev.x / width).coerceIn(0f, 1f)
                    touchY = (ev.y / height).coerceIn(0f, 1f)
                    val rx = (0.5f - touchY) * 6.5f
                    val ry = (touchX - 0.5f) * 6.5f
                    animate().cancel()
                    rotationX = rx
                    rotationY = ry
                    scaleX = 0.988f
                    scaleY = 0.988f
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    pressed = false
                    animate().rotationX(0f).rotationY(0f).scaleX(1f).scaleY(1f).setDuration(220).start()
                    invalidate()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Basis chassis 3D beveled
        cv.drawPath(shape, fillP)

        // Kilau kaca diagonal saat ditekan atau sebagai sheen atas halus
        cv.save()
        cv.clipPath(shape)
        val sx = if (pressed) w * touchX else w * 0.25f
        val sy = if (pressed) h * touchY else 0f
        sheenP.shader = LinearGradient(
            sx - w * 0.35f, sy - h * 0.25f, sx + w * 0.35f, sy + h * 0.55f,
            intArrayOf(Color.TRANSPARENT, Color.argb(if (pressed) 34 else 14, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        cv.drawRect(0f, 0f, w, h, sheenP)
        cv.restore()

        // Garis bevel luar & reses dalam
        cv.drawPath(shape, bevelP)
        innerP.color = Pal.alpha(Color.BLACK, 110)
        cv.drawPath(innerShape, innerP)

        // Bracket sudut taktikal menyala (kanan atas & kiri bawah)
        val bLen = 12f * d
        bracketP.color = Pal.alpha(accent, if (pressed) 255 else 185)
        cv.drawLine(w - bLen - 2 * d, 2 * d, w - 2 * d, 2 * d, bracketP)
        cv.drawLine(w - 2 * d, 2 * d, w - 2 * d, bLen + 2 * d, bracketP)
        cv.drawLine(2 * d, h - bLen - 2 * d, 2 * d, h - 2 * d, bracketP)
        cv.drawLine(2 * d, h - 2 * d, bLen + 2 * d, h - 2 * d, bracketP)

        super.onDraw(cv)
    }
}

// Latar belakang 3D perspektif ROG Cyber-Grid + partikel melayang hidup.
class RogCyberBackdrop(c: Context, private var accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d }
    private val horizonP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val emberP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val emberX = FloatArray(18) { ((it * 37) % 100) / 100f }
    private val emberY = FloatArray(18) { ((it * 53 + 17) % 100) / 100f }
    private val emberSpd = FloatArray(18) { 0.04f + (it % 5) * 0.018f }
    private var lastFrame = 0L

    var animated = true
        set(v) { field = v; invalidate() }

    fun setAccentColor(c: Int) {
        accent = c
        invalidate()
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        cv.drawColor(Pal.BG)

        val now = SystemClock.uptimeMillis()
        val t = if (animated) now / 1000f else 1.2f

        // Cahaya atmosfer atas
        horizonP.shader = LinearGradient(
            0f, 0f, 0f, h * 0.55f,
            Pal.alpha(accent, 34), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        cv.drawRect(0f, 0f, w, h * 0.55f, horizonP)

        // Kisi lantai 3D perspektif di bagian bawah layar
        val horY = h * 0.52f
        val cx = w * 0.5f
        gridP.color = Pal.alpha(accent, 26)
        for (i in -6..6) {
            val topX = cx + i * w * 0.045f
            val botX = cx + i * w * 0.22f
            cv.drawLine(topX, horY, botX, h, gridP)
        }
        val phase = (t * 0.28f) % 1f
        for (row in 0..7) {
            val f = (row + phase) / 8f
            val y = horY + (h - horY) * f * f
            gridP.color = Pal.alpha(accent, (12 + 26 * f).toInt())
            cv.drawLine(0f, y, w, y, gridP)
        }

        // Partikel energi melayang
        for (i in emberX.indices) {
            val py = ((emberY[i] - t * emberSpd[i]) % 1f + 1f) % 1f
            val px = emberX[i] + 0.03f * sin(t * 1.4f + i)
            val rad = (1.5f + (i % 3) * 0.9f) * d
            emberP.color = Pal.alpha(accent, (45 + 75 * (1f - py)).toInt().coerceIn(0, 140))
            cv.drawCircle(px * w, py * h, rad, emberP)
        }

        if (animated && visibility == VISIBLE) {
            if (now - lastFrame >= 32L) lastFrame = now
            postInvalidateOnAnimation()
        }
    }
}

// Grafik batang 3D isometrik untuk CPU Per-Core Clock Matrix.
class CpuCoreMatrixView(c: Context, private val accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var curMhz = IntArray(0)
    private var maxMhz = IntArray(0)
    private var shown = FloatArray(0)
    private var lastT = 0L

    private val frontP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sideP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pal.alpha(Color.WHITE, 14) }
    private val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER; color = Pal.DIM
    }
    private val path = Path()

    fun update(cur: IntArray, maxArr: IntArray) {
        if (cur.size != shown.size) {
            shown = FloatArray(cur.size)
        }
        curMhz = cur
        maxMhz = maxArr
        invalidate()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (104 * d).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val n = curMhz.size
        val w = width.toFloat()
        val h = height.toFloat()
        if (n == 0 || w <= 0f) return

        val now = SystemClock.uptimeMillis()
        val dt = if (lastT == 0L) 16f else (now - lastT).coerceIn(0L, 64L).toFloat()
        lastT = now

        val labelH = 18f * d
        val topPad = 18f * d
        val chartH = h - labelH - topPad
        val slot = w / n
        val bw = min(slot * 0.54f, 26f * d)
        val depth = min(bw * 0.28f, 6f * d)
        var moving = false

        for (i in 0 until n) {
            val mx = maxMhz.getOrNull(i)?.coerceAtLeast(1000) ?: 3000
            val tgt = (curMhz[i].toFloat() / mx.toFloat()).coerceIn(0.04f, 1f)
            shown[i] += (tgt - shown[i]) * (1f - exp(-dt / 150f))
            if (abs(tgt - shown[i]) > 0.004f) moving = true else shown[i] = tgt

            val cx = slot * (i + 0.5f)
            val l = cx - bw / 2f
            val r = cx + bw / 2f
            val bot = topPad + chartH
            val bh = max(6f * d, shown[i] * chartH)
            val top = bot - bh

            // Latar trek
            cv.drawRect(l, topPad, r, bot, bgP)

            val col = when {
                shown[i] > 0.85f -> Pal.BAD
                shown[i] > 0.60f -> Pal.AMBER
                else -> accent
            }
            // Muka depan 3D
            frontP.shader = LinearGradient(l, top, l, bot, col, Pal.mix(col, Color.BLACK, 0.55f), Shader.TileMode.CLAMP)
            cv.drawRect(l, top, r, bot, frontP)

            // Sisi samping kanan 3D
            sideP.color = Pal.mix(col, Color.BLACK, 0.65f)
            path.reset()
            path.moveTo(r, top)
            path.lineTo(r + depth, top - depth * 0.7f)
            path.lineTo(r + depth, bot - depth * 0.7f)
            path.lineTo(r, bot)
            path.close()
            cv.drawPath(path, sideP)

            // Tutup atas 3D
            topP.color = Pal.mix(col, Color.WHITE, 0.42f)
            path.reset()
            path.moveTo(l, top)
            path.lineTo(l + depth, top - depth * 0.7f)
            path.lineTo(r + depth, top - depth * 0.7f)
            path.lineTo(r, top)
            path.close()
            cv.drawPath(path, topP)

            // Label core & GHz
            txtP.textSize = 8f * sp
            txtP.color = Pal.DIM
            cv.drawText("C$i", cx, h - 4f * d, txtP)
            txtP.color = Color.WHITE
            cv.drawText(String.format("%.1f", curMhz[i] / 1000f), cx, max(top - depth - 3f * d, 9f * d), txtP)
        }
        if (moving) postInvalidateOnAnimation()
    }
}
