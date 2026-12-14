package com.optimez.riff

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator

// Lingkaran utama: busur = RAM terpakai, tengah = tombol BOOST.
class BoostView(c: Context) : View(c) {
    var ratio = 0.5f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var progress = -1f
        set(v) { field = v; invalidate() }
    var title = "BOOST"
        set(v) { field = v; invalidate() }
    var sub = ""
        set(v) { field = v; invalidate() }
    var done = false
        set(v) { field = v; invalidate() }

    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#182030"); strokeWidth = 12 * d
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 12 * d
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rect = RectF()
    private var spin = 0f
    private val anim = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1100; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { spin = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (progress >= 0f && !done) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    fun running(on: Boolean) { if (on) { if (!anim.isRunning) anim.start() } else anim.cancel(); invalidate() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h / 2f
        val r = minOf(w, h) / 2f - 16 * d
        rect.set(cx - r, cy - r, cx + r, cy + r)

        glow.shader = android.graphics.RadialGradient(
            cx, cy, r, intArrayOf(Color.parseColor("#38FF1E42"), Color.TRANSPARENT), null, Shader.TileMode.CLAMP
        )
        cv.drawCircle(cx, cy, r, glow)

        cv.drawArc(rect, 135f, 270f, false, track)
        arc.shader = LinearGradient(
            0f, h, w, 0f, Color.parseColor("#FF1E42"), Color.parseColor("#FF8A3D"), Shader.TileMode.CLAMP
        )
        val frac = if (progress >= 0f) progress else ratio
        cv.drawArc(rect, 135f, 270f * frac.coerceIn(0.02f, 1f), false, arc)

        if (progress >= 0f && !done) {
            arc.shader = null
            arc.color = Color.WHITE
            arc.strokeWidth = 4 * d
            val r2 = r - 18 * d
            val rr = RectF(cx - r2, cy - r2, cx + r2, cy + r2)
            cv.drawArc(rr, spin, 70f, false, arc)
            arc.strokeWidth = 12 * d
        }

        tx.textSize = 28 * sp
        tx.color = Color.WHITE
        val fm = tx.fontMetrics
        cv.drawText(title, cx, cy - (fm.ascent + fm.descent) / 2f - 4 * d, tx)
        tx.textSize = 12 * sp
        tx.typeface = Typeface.MONOSPACE
        tx.color = Pal.DIM
        cv.drawText(sub, cx, cy + 30 * d, tx)
        tx.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
}

// Bar 3D tipis dengan kilau kaca.
class Meter(c: Context) : View(c) {
    var frac = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var color = Color.parseColor("#FF1E42")
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hi = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rf = RectF()
    override fun onDraw(cv: Canvas) {
        val h = height.toFloat(); val w = width.toFloat()
        if (w <= 0f || h <= 0f) return
        p.shader = null
        p.color = Color.parseColor("#182030")
        rf.set(0f, 0f, w, h)
        cv.drawRoundRect(rf, h / 2, h / 2, p)
        val fillW = maxOf(h, w * frac)
        p.shader = LinearGradient(0f, 0f, fillW, 0f, Pal.mix(color, Color.BLACK, 0.25f), color, Shader.TileMode.CLAMP)
        rf.set(0f, 0f, fillW, h)
        cv.drawRoundRect(rf, h / 2, h / 2, p)
        hi.color = Color.argb(80, 255, 255, 255)
        cv.drawRoundRect(2f, 0.5f, (fillW - 2f).coerceAtLeast(2f), h * 0.42f, h / 4, h / 4, hi)
    }
}

// Crosshair Taktikal Multi-Gaya (5 gaya, warna kustom, skala ukuran, outline kontras tinggi).
class Cross(c: Context) : View(c) {
    companion object {
        val STYLE_NAMES = listOf("CLASSIC +", "LASER DOT", "HOLO RING", "ROG CHEVRON", "TACTICAL T")
        val COLORS = intArrayOf(
            Color.parseColor("#FF1E42"),
            Color.parseColor("#2EE59D"),
            Color.parseColor("#18D8F0"),
            Color.parseColor("#F5C43D"),
            Color.WHITE
        )
        val COLOR_NAMES = listOf("CRIMSON", "NEON GREEN", "CYAN", "GOLD", "WHITE")
    }

    var style: Int = 0
        set(v) { field = v.coerceIn(0, 4); invalidate() }
    var crossColor: Int = COLORS[0]
        set(v) { field = v; invalidate() }
    var sizeScale: Float = 1f
        set(v) { field = v.coerceIn(0.6f, 1.6f); invalidate() }
    var crossAlpha: Int = 255
        set(v) { field = v.coerceIn(60, 255); invalidate() }

    private val d = c.resources.displayMetrics.density
    private val outP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 0, 0, 0)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()

    fun loadFromStore(ctx: Context) {
        style = Store.int(ctx, "cross_style", 0).coerceIn(0, 4)
        val ci = Store.int(ctx, "cross_color", 0).coerceIn(0, COLORS.size - 1)
        crossColor = COLORS[ci]
        sizeScale = when (Store.int(ctx, "cross_size", 1)) {
            0 -> 0.72f
            2 -> 1.35f
            else -> 1.0f
        }
        crossAlpha = Store.int(ctx, "cross_alpha", 255).coerceIn(80, 255)
        invalidate()
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.42f * sizeScale
        val g = r * 0.28f
        val sw = 2.1f * d

        val col = Pal.alpha(crossColor, crossAlpha)
        outP.color = Color.argb((crossAlpha * 0.65f).toInt().coerceIn(0, 200), 0, 0, 0)
        outP.strokeWidth = sw + 2.0f * d
        p.color = col
        p.strokeWidth = sw

        fun strokeBoth(drawFn: (Paint) -> Unit) {
            drawFn(outP)
            drawFn(p)
        }

        when (style) {
            1 -> {
                // LASER DOT
                strokeBoth { pt ->
                    pt.style = Paint.Style.STROKE
                    cv.drawCircle(cx, cy, r * 0.44f, pt)
                }
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy, 3.0f * d * sizeScale, p)
                p.style = Paint.Style.STROKE
            }
            2 -> {
                // HOLO RING
                strokeBoth { pt ->
                    pt.style = Paint.Style.STROKE
                    cv.drawCircle(cx, cy, r * 0.62f, pt)
                    cv.drawLine(cx, cy - r, cx, cy - r * 0.46f, pt)
                    cv.drawLine(cx, cy + r * 0.46f, cx, cy + r, pt)
                    cv.drawLine(cx - r, cy, cx - r * 0.46f, cy, pt)
                    cv.drawLine(cx + r * 0.46f, cy, cx + r, cy, pt)
                }
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy, 2.2f * d, p)
                p.style = Paint.Style.STROKE
            }
            3 -> {
                // ROG CHEVRON
                path.reset()
                path.moveTo(cx - r * 0.62f, cy + r * 0.36f)
                path.lineTo(cx, cy - r * 0.28f)
                path.lineTo(cx + r * 0.62f, cy + r * 0.36f)
                strokeBoth { pt ->
                    pt.style = Paint.Style.STROKE
                    cv.drawPath(path, pt)
                    cv.drawLine(cx - r * 0.9f, cy, cx - r * 0.45f, cy, pt)
                    cv.drawLine(cx + r * 0.45f, cy, cx + r * 0.9f, cy, pt)
                }
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy, 2.2f * d, p)
                p.style = Paint.Style.STROKE
            }
            4 -> {
                // TACTICAL T
                strokeBoth { pt ->
                    pt.style = Paint.Style.STROKE
                    cv.drawLine(cx - r, cy, cx - g, cy, pt)
                    cv.drawLine(cx + g, cy, cx + r, cy, pt)
                    cv.drawLine(cx, cy + g, cx, cy + r, pt)
                }
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy, 2.3f * d, p)
                p.style = Paint.Style.STROKE
            }
            else -> {
                // CLASSIC +
                strokeBoth { pt ->
                    pt.style = Paint.Style.STROKE
                    cv.drawLine(cx, cy - r, cx, cy - g, pt)
                    cv.drawLine(cx, cy + g, cx, cy + r, pt)
                    cv.drawLine(cx - r, cy, cx - g, cy, pt)
                    cv.drawLine(cx + g, cy, cx + r, cy, pt)
                }
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy, 2.1f * d, p)
                p.style = Paint.Style.STROKE
            }
        }
    }
}
