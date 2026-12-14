package com.optimez.riff

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Bentuk dengan sudut dipotong miring (chamfer) gaya ROG.
fun chamferPath(
    w: Float, h: Float, c: Float,
    tl: Boolean, tr: Boolean, br: Boolean, bl: Boolean, inset: Float = 0f
): Path {
    val l = inset; val t = inset; val r = w - inset; val b = h - inset
    val cc = min(c, min((r - l) / 2f, (b - t) / 2f).coerceAtLeast(0f))
    val p = Path()
    p.moveTo(if (tl) l + cc else l, t)
    p.lineTo(if (tr) r - cc else r, t)
    if (tr) p.lineTo(r, t + cc)
    p.lineTo(r, if (br) b - cc else b)
    if (br) p.lineTo(r - cc, b)
    p.lineTo(if (bl) l + cc else l, b)
    if (bl) p.lineTo(l, b - cc)
    p.lineTo(l, if (tl) t + cc else t)
    if (tl) p.lineTo(l + cc, t)
    p.close()
    return p
}

class Chamfer(
    private val fill: Int,
    private val stroke: Int,
    private val cut: Float,
    private val sw: Float = 1f,
    private val tl: Boolean = true,
    private val br: Boolean = true,
    private val tr: Boolean = false,
    private val bl: Boolean = false,
    private val bevel: Boolean = true
) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(c: Canvas) {
        val b = bounds
        val wf = b.width().toFloat()
        val hf = b.height().toFloat()
        if (wf <= 0f || hf <= 0f) return
        val path = chamferPath(wf, hf, cut, tl, tr, br, bl, sw / 2f)
        c.save()
        c.translate(b.left.toFloat(), b.top.toFloat())
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = fill
        c.drawPath(path, p)
        if (bevel) {
            p.shader = LinearGradient(
                0f, 0f, 0f, hf * 0.5f,
                Color.argb(26, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            c.drawPath(path, p)
            p.shader = null
        }
        if (stroke != 0) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = sw
            p.color = stroke
            c.drawPath(path, p)
        }
        c.restore()
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

// Bingkai panel 3D ROG: hitam karbon pekat, pola heksagon neon dinamis, bevel 3D, bracket sudut menyala.
class RogFrame(
    c: Context,
    private val tl: Boolean, private val tr: Boolean,
    private val br: Boolean, private val bl: Boolean,
    private val accent: Int = Color.parseColor("#FF1E42")
) : FrameLayout(c) {
    private val d = c.resources.displayMetrics.density
    private val cut = 18 * d
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hexP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bracketP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f * d }
    private var pulse = 0f
    private var lastDraw = 0L
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2200
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        addUpdateListener {
            pulse = it.animatedValue as Float
            val n = SystemClock.uptimeMillis()
            if (n - lastDraw >= 45L) { lastDraw = n; invalidate() }
        }
    }

    init {
        setWillNotDraw(false)
        hexP.shader = BitmapShader(hexTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        fillP.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(Color.parseColor("#F50C1018"), Color.parseColor("#F505070C"), Color.parseColor("#F5080B12")),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
    }

    private fun hexTile(): Bitmap {
        val r = 15 * d
        val tw = Math.ceil((1.732f * r).toDouble()).toInt().coerceAtLeast(8)
        val th = Math.round(3 * r).coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = d
            color = Pal.alpha(accent, 34)
        }
        val hw = tw.toFloat()
        val rr = th / 3f
        fun hex(cx: Float, cy: Float) {
            val p = Path()
            for (k in 0..5) {
                val a = Math.toRadians(60.0 * k - 30.0)
                val x = cx + rr * cos(a).toFloat()
                val y = cy + rr * sin(a).toFloat()
                if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            cv.drawPath(p, lp)
        }
        for (x in listOf(-hw, 0f, hw, 2 * hw)) for (y in listOf(0f, th.toFloat())) hex(x, y)
        for (x in listOf(-hw / 2, hw / 2, 3 * hw / 2)) for (y in listOf(-1.5f * rr, 1.5f * rr, 4.5f * rr)) hex(x, y)
        return bmp
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val shape = chamferPath(w, h, cut, tl, tr, br, bl, 1.5f * d)
        cv.drawPath(shape, fillP)
        cv.save()
        cv.clipPath(shape)
        cv.drawRect(0f, 0f, w, h, hexP)
        cv.restore()

        val r = Color.red(accent); val g = Color.green(accent); val b = Color.blue(accent)
        edgeP.strokeWidth = 6 * d
        edgeP.color = Color.argb((26 + 52 * pulse).toInt(), r, g, b)
        cv.drawPath(shape, edgeP)
        edgeP.strokeWidth = 1.4f * d
        edgeP.color = Color.argb((155 + 100 * pulse).toInt(), r, g, b)
        cv.drawPath(shape, edgeP)

        // Bracket sudut taktikal ROG
        bracketP.color = Color.argb((180 + 75 * pulse).toInt(), 255, 255, 255)
        val blen = 14f * d
        if (!tr) {
            cv.drawLine(w - blen - 3 * d, 3 * d, w - 3 * d, 3 * d, bracketP)
            cv.drawLine(w - 3 * d, 3 * d, w - 3 * d, blen + 3 * d, bracketP)
        }
        if (!bl) {
            cv.drawLine(3 * d, h - blen - 3 * d, 3 * d, h - 3 * d, bracketP)
            cv.drawLine(3 * d, h - 3 * d, blen + 3 * d, h - 3 * d, bracketP)
        }
        super.onDraw(cv)
    }
}

class MaxHeightScroll(c: Context, private val maxH: Int) : ScrollView(c) {
    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
    }
}

// Grafik garis neon ROG (30 titik terakhir) dengan titik puncak bercahaya.
class LineGraph(c: Context, private val accent: Int = Color.parseColor("#FF1E42")) : View(c) {
    private val n = 30
    private val data = FloatArray(n)
    private var count = 0
    private val d = c.resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * d
        strokeJoin = Paint.Join.ROUND
        color = accent
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.2f * d
        strokeJoin = Paint.Join.ROUND
        color = Pal.alpha(accent, 70)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val area = Paint(Paint.ANTI_ALIAS_FLAG)

    fun push(v: Float) {
        if (count < n) { data[count++] = v }
        else { System.arraycopy(data, 1, data, 0, n - 1); data[n - 1] = v }
        invalidate()
    }

    override fun onDraw(cv: Canvas) {
        if (count < 2) return
        val w = width.toFloat(); val h = height.toFloat()
        var mn = data[0]; var mx = data[0]
        for (i in 0 until count) { mn = min(mn, data[i]); mx = max(mx, data[i]) }
        if (mx - mn < 1f) mx = mn + 1f
        val path = Path(); val fillPath = Path()
        var lx = 0f; var ly = 0f
        for (i in 0 until count) {
            val x = w * i / (n - 1)
            val y = h - 3 * d - (data[i] - mn) / (mx - mn) * (h - 6 * d)
            lx = x; ly = y
            if (i == 0) { path.moveTo(x, y); fillPath.moveTo(x, h); fillPath.lineTo(x, y) }
            else { path.lineTo(x, y); fillPath.lineTo(x, y) }
        }
        fillPath.lineTo(w * (count - 1) / (n - 1), h)
        fillPath.close()
        area.shader = LinearGradient(0f, 0f, 0f, h, Pal.alpha(accent, 95), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        cv.drawPath(fillPath, area)
        cv.drawPath(path, glow)
        cv.drawPath(path, line)
        cv.drawCircle(lx, ly, 2.4f * d, dot)
    }
}

// Handle sisi layar 3D: garis neon tipis di tepi layar yang melebar menjadi tab ROG saat disentuh.
class EdgeTab(c: Context, private val onRight: Boolean, private val accent: Int = Color.parseColor("#FF1E42")) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val logo = c.getDrawable(R.drawable.ic_logo)?.mutate()

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val e = ((w - 14 * d) / (30 * d)).coerceIn(0f, 1f)
        val lw = 3.5f * d
        if (e > 0.02f) {
            val path = chamferPath(w, h, 10 * d, onRight, !onRight, !onRight, onRight, d)
            p.style = Paint.Style.FILL
            p.color = Color.argb((242 * e).toInt(), 10, 12, 18)
            cv.drawPath(path, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.6f * d
            p.color = Pal.alpha(accent, (255 * e).toInt())
            cv.drawPath(path, p)
            logo?.let {
                val s = (22 * d).toInt()
                val cx = (w / 2).toInt(); val cy = (h / 2).toInt()
                it.setBounds(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2)
                it.alpha = (255 * e).toInt()
                it.draw(cv)
            }
        }
        p.style = Paint.Style.FILL
        p.color = Pal.alpha(accent, 75)
        if (onRight) cv.drawRect(w - lw * 3, 0f, w, h, p) else cv.drawRect(0f, 0f, lw * 3, h, p)
        p.color = accent
        if (onRight) cv.drawRect(w - lw, 0f, w, h, p) else cv.drawRect(0f, 0f, lw, h, p)
    }
}
