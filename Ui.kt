package com.optimez.riff

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin

// Palet ROG EXTREME bersama untuk seluruh halaman dan overlay.
object Pal {
    var BG = Color.parseColor("#06080E")
    var CARD = Color.parseColor("#0D131F")
    var CARD_HI = Color.parseColor("#162033")
    var TILE = Color.parseColor("#131B2B")
    var LINE = Color.parseColor("#27354D")
    var BEVEL_HI = Color.parseColor("#475B7D")
    var BEVEL_LO = Color.parseColor("#04060A")
    val DIM = Color.parseColor("#8D97A8")
    val SOFT = Color.parseColor("#CFD7E6")
    val GREEN = Color.parseColor("#2EE59D")
    val AMBER = Color.parseColor("#FFA93B")
    val BAD = Color.parseColor("#FF3B5C")
    val CYAN = Color.parseColor("#18D8F0")

    val ACCENT_NAMES = listOf(
        "ROG CRIMSON", "CYBER COBALT", "TOXIC MATRIX", "HYPER VIOLET",
        "SOLAR OVERDRIVE", "ARC CYAN", "PLASMA MAGENTA", "TITAN GOLD"
    )

    fun accent(index: Int): Int = when (index) {
        1 -> Color.parseColor("#3B8BFF")
        2 -> Color.parseColor("#2EE59D")
        3 -> Color.parseColor("#A36BFF")
        4 -> Color.parseColor("#FF7A2F")
        5 -> Color.parseColor("#18D8F0")
        6 -> Color.parseColor("#FF3C9E")
        7 -> Color.parseColor("#F5C43D")
        else -> Color.parseColor("#FF1E42")
    }

    fun init(amoled: Boolean) {
        if (amoled) {
            BG = Color.parseColor("#000000")
            CARD = Color.parseColor("#070A10")
            CARD_HI = Color.parseColor("#0E1522")
            TILE = Color.parseColor("#0E1624")
            LINE = Color.parseColor("#1E2C42")
            BEVEL_HI = Color.parseColor("#384B68")
            BEVEL_LO = Color.parseColor("#000000")
        } else {
            BG = Color.parseColor("#06080E")
            CARD = Color.parseColor("#0D131F")
            CARD_HI = Color.parseColor("#162033")
            TILE = Color.parseColor("#131B2B")
            LINE = Color.parseColor("#27354D")
            BEVEL_HI = Color.parseColor("#475B7D")
            BEVEL_LO = Color.parseColor("#04060A")
        }
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.argb(
            (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).toInt(),
            (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
        )
    }

    fun alpha(c: Int, a: Int): Int = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
}

object Ui {
    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun rr(c: Context, fill: Int, stroke: Int, r: Int): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(c, r).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(dp(c, 1), stroke)
    }

    fun chamfer(c: Context, fill: Int, stroke: Int, cutDp: Int = 12, swDp: Float = 1.2f): Chamfer {
        val d = c.resources.displayMetrics.density
        return Chamfer(fill, stroke, cutDp * d, swDp * d, tl = true, br = true, tr = false, bl = false)
    }

    fun lp(w: Int, h: Int, weight: Float = 0f): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h, weight)

    fun tv(c: Context, t: String, size: Float, color: Int, bold: Boolean = false, mono: Boolean = false, spacing: Float = 0f): TextView =
        TextView(c).apply {
            text = t
            textSize = size
            setTextColor(color)
            letterSpacing = spacing
            if (bold) typeface = Typeface.DEFAULT_BOLD
            if (mono) typeface = Typeface.MONOSPACE
        }

    fun vbox(c: Context, l: Int, t: Int, r: Int, b: Int): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b))
    }

    // Kartu 3D ROG dengan chamfer miring, bevel metalik, dan bracket sudut.
    fun card(c: Context, accent: Int = Pal.accent(0), tilt: Boolean = false): Rog3DCard =
        Rog3DCard(c, accent, cutDp = 14, tiltEnabled = tilt)

    fun head(c: Context, t: String, accent: Int = Pal.DIM): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(c, 2), dp(c, 20), 0, dp(c, 8))
        addView(View(c).apply { background = rr(accent, 0, 2) }, lp(dp(c, 3), dp(c, 11)).apply { rightMargin = dp(c, 8) })
        addView(tv(c, t, 10f, Pal.DIM, bold = true, mono = true, spacing = 0.16f))
    }
}

object SplashState {
    @Volatile var shown = false
}

// Latar Aurora 3D dengan perspektif cahaya neon ROG yang bergerak halus.
class Aurora(c: Context, private val accent: Int, private val base: Int, private val radiusDp: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f * d }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
    private val rf = RectF()
    private val clip = Path()
    private val c2 = Pal.mix(accent, Color.parseColor("#3B8BFF"), 0.55f)
    private val c3 = Pal.mix(accent, Color.parseColor("#A36BFF"), 0.5f)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        rf.set(0f, 0f, w.toFloat(), h.toFloat())
        clip.reset()
        if (radiusDp > 0) clip.addPath(chamferPath(w.toFloat(), h.toFloat(), radiusDp * d, true, false, true, false))
        else clip.addRect(rf, Path.Direction.CW)
    }

    private fun blob(cv: Canvas, x: Float, y: Float, r: Float, col: Int, a: Int) {
        p.shader = RadialGradient(x, y, r, Pal.alpha(col, a), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        cv.drawCircle(x, y, r, p)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = SystemClock.uptimeMillis() / 1000f
        cv.save()
        cv.clipPath(clip)
        cv.drawColor(base)
        val big = maxOf(w, h)
        blob(cv, w * (0.22f + 0.14f * sin(t * 0.5f)), h * (0.35f + 0.25f * cos(t * 0.41f)), big * 0.65f, accent, 115)
        blob(cv, w * (0.82f + 0.10f * cos(t * 0.37f)), h * (0.70f + 0.22f * sin(t * 0.47f)), big * 0.58f, c2, 85)
        blob(cv, w * (0.55f + 0.18f * sin(t * 0.29f)), h * (0.12f + 0.20f * cos(t * 0.53f)), big * 0.48f, c3, 75)

        // Kisi perspektif 3D halus di bagian bawah aurora
        gridP.color = Pal.alpha(accent, 28)
        val horizon = h * 0.55f
        val cx = w / 2f
        for (i in -5..5) {
            cv.drawLine(cx + i * w * 0.06f, horizon, cx + i * w * 0.24f, h, gridP)
        }
        val flow = (t * 0.4f) % 1f
        for (j in 0..4) {
            val f = ((j + flow) / 5f)
            val y = horizon + (h - horizon) * f * f
            cv.drawLine(0f, y, w, y, gridP)
        }
        cv.restore()
        if (radiusDp > 0) {
            edge.color = Pal.alpha(accent, 140)
            cv.drawPath(clip, edge)
        }
        postInvalidateOnAnimation()
    }
}

// Cincin Level 3D ROG: dua cincin gyroscopic, gerigi holografik, angka level bercahaya.
class LevelRing(c: Context, private val accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var shown = 0f
    private var last = 0L
    private val rf = RectF()
    private val rfInner = RectF()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 9f * d }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 9f * d; strokeCap = Paint.Cap.ROUND
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 18f * d; strokeCap = Paint.Cap.ROUND
    }
    private val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d }
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.8f * d; strokeCap = Paint.Cap.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; color = Color.WHITE
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER
        letterSpacing = 0.22f; color = Pal.SOFT
    }

    var level = 1
        set(v) { field = v; invalidate() }
    var frac = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) / 2f - 16f * d
        if (r <= 0f) return
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0.016f else ((now - last) / 1000f).coerceIn(0f, 0.05f)
        last = now
        shown += (frac - shown) * minOf(1f, dt * 3.2f)
        if (Math.abs(frac - shown) <= 0.002f) shown = frac
        val t = now / 1000f

        // Gerigi taktikal 48 segmen
        for (i in 0 until 48) {
            val a = (i / 48f) * 6.2831853f - 1.5707963f
            val on = i / 48f <= shown
            tick.color = if (on) Pal.alpha(accent, 230) else Pal.alpha(Color.WHITE, 36)
            val r1 = r + 8f * d
            val r2 = r + (if (i % 4 == 0) 14f else 11f) * d
            cv.drawLine(cx + r1 * cos(a), cy + r1 * sin(a), cx + r2 * cos(a), cy + r2 * sin(a), tick)
        }

        // Cincin lintasan & busur 3D bercahaya
        rf.set(cx - r, cy - r, cx + r, cy + r)
        track.color = Pal.alpha(Color.WHITE, 20)
        cv.drawCircle(cx, cy, r, track)
        if (shown > 0.004f) {
            glow.color = Pal.alpha(accent, 55)
            cv.drawArc(rf, -90f, 360f * shown, false, glow)
            arc.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, Pal.mix(accent, Color.WHITE, 0.25f), accent, Shader.TileMode.CLAMP)
            cv.drawArc(rf, -90f, 360f * shown, false, arc)
        }

        // Cincin dalam berputar lambat
        val ri = r - 14f * d
        rfInner.set(cx - ri, cy - ri, cx + ri, cy + ri)
        inner.color = Pal.alpha(accent, 90)
        val rot = (t * 28f) % 360f
        cv.drawArc(rfInner, rot, 110f, false, inner)
        cv.drawArc(rfInner, rot + 180f, 110f, false, inner)

        txt.textSize = 40f * sp
        cv.drawText(level.toString(), cx, cy - (txt.ascent() + txt.descent()) / 2f + 4f * d, txt)
        small.textSize = 9f * sp
        cv.drawText("ROG LVL", cx, cy - 30f * d, small)
        postInvalidateDelayed(33)
    }
}

// Lencana heksagon 3D metalik dengan kilau bevel.
class BadgeView(c: Context, private val accent: Int, private val glyph: String, private val on: Boolean) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val path = Path()
    private val innerPath = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension((48 * d).toInt(), (48 * d).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy) - 3f * d
        path.reset()
        innerPath.reset()
        for (i in 0 until 6) {
            val a = Math.toRadians((-90 + 60 * i).toDouble())
            val x = cx + r * Math.cos(a).toFloat()
            val y = cy + r * Math.sin(a).toFloat()
            val xi = cx + (r - 4f * d) * Math.cos(a).toFloat()
            val yi = cy + (r - 4f * d) * Math.sin(a).toFloat()
            if (i == 0) { path.moveTo(x, y); innerPath.moveTo(xi, yi) }
            else { path.lineTo(x, y); innerPath.lineTo(xi, yi) }
        }
        path.close()
        innerPath.close()
        if (on) {
            fill.shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                Pal.mix(accent, Color.WHITE, 0.35f), Pal.mix(accent, Color.BLACK, 0.55f), Shader.TileMode.CLAMP
            )
            edge.color = Pal.alpha(Color.WHITE, 180)
        } else {
            fill.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), Pal.CARD_HI, Pal.BEVEL_LO, Shader.TileMode.CLAMP)
            edge.color = Pal.LINE
        }
        cv.drawPath(path, fill)
        cv.drawPath(path, edge)
        if (on) {
            edge.color = Pal.alpha(Color.WHITE, 55)
            cv.drawPath(innerPath, edge)
        }
        txt.color = if (on) Color.WHITE else Pal.DIM
        txt.textSize = (if (glyph.length > 2) 10.5f else 13.5f) * sp
        cv.drawText(glyph, cx, cy - (txt.ascent() + txt.descent()) / 2f, txt)
    }
}
