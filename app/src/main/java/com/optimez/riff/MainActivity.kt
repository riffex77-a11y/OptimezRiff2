package com.optimez.riff

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

class Ruler(c: Context) : View(c) {
    var frac = 0.5f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        p.color = Color.parseColor("#B02A2A")
        p.strokeWidth = d
        val n = 32
        for (i in 0..n) {
            val x = w * i / n
            val len = if (i % 4 == 0) h * 0.55f else h * 0.35f
            cv.drawLine(x, h, x, h - len, p)
        }
        p.color = Color.parseColor("#E02B2B")
        val mx = w * frac
        val path = Path().apply {
            moveTo(mx - 4 * d, 0f); lineTo(mx + 4 * d, 0f); lineTo(mx, 6 * d); close()
        }
        cv.drawPath(path, p)
    }
}

class MainActivity : Activity() {

    private val RED = Color.parseColor("#E02B2B")
    private val DIM = Color.parseColor("#8A8A92")
    private val LINE = Color.parseColor("#2A2A2E")
    private val PANEL = Color.parseColor("#111113")
    private val MONO = Typeface.MONOSPACE

    private lateinit var badge: TextView
    private lateinit var ramVal: TextView
    private lateinit var tempVal: TextView
    private lateinit var hzVal: TextView
    private lateinit var pingVal: TextView
    private lateinit var ramRuler: Ruler
    private lateinit var tempRuler: Ruler
    private lateinit var desc: TextView
    private lateinit var sw: Switch
    private lateinit var optBtn: Button
    private lateinit var resBtn: Button

    private var pending = true
    private var msg: String? = null
    private val perm = "android.permission.WRITE_SECURE_SETTINGS"
    private val keys = listOf(
        "window_animation_scale", "transition_animation_scale", "animator_duration_scale"
    )
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            refresh(); pingOnce()
            handler.postDelayed(this, 4000)
        }
    }

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) go(pending)
        else say("Izin Shizuku ditolak.")
    }

    private fun shizukuOn(): Boolean =
        try { Shizuku.pingBinder() && !Shizuku.isPreV11() } catch (e: Throwable) { false }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(fill: Int, stroke: Int, r: Int = 4) = GradientDrawable().apply {
        cornerRadius = dp(r).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun label(t: String, size: Float, color: Int, mono: Boolean = false, spacing: Float = 0.12f) =
        TextView(this).apply {
            text = t; textSize = size; setTextColor(color); letterSpacing = spacing
            if (mono) typeface = MONO
        }

    private fun panel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = box(PANEL, LINE)
    }

    private fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Shizuku.addRequestPermissionResultListener(permListener)
        window.statusBarColor = Color.parseColor("#0B0B0D")
        window.navigationBarColor = Color.parseColor("#0B0B0D")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0B0D"))
        }

        // ===== Top bar =====
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(36), dp(16), dp(14))
        }
        top.addView(ImageView(this).apply { setImageResource(R.drawable.ic_logo) }, lp(dp(32), dp(32)))
        top.addView(TextView(this).apply {
            val t = SpannableString("RIFFEX7 BY RIFF")
            t.setSpan(ForegroundColorSpan(RED), 8, t.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            text = t; textSize = 14f; setTextColor(Color.WHITE)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.12f
            setPadding(dp(10), 0, 0, 0)
        }, lp(0, -2, 1f))
        badge = label("RIFFEX7 READY", 10f, Color.WHITE, true, 0.08f).apply {
            background = box(Color.TRANSPARENT, Color.WHITE, 2)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        top.addView(badge)
        root.addView(top, lp(-1, -2))
        root.addView(View(this).apply { setBackgroundColor(LINE) }, lp(-1, dp(1)))

        // ===== Scroll content =====
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }
        body.addView(label("OPTIMIZE", 22f, Color.WHITE, false, 0.2f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        body.addView(View(this).apply { setBackgroundColor(RED) }, lp(dp(48), dp(3)).apply {
            topMargin = dp(6); bottomMargin = dp(16)
        })

        // Stat cards
        fun stat(name: String, v: TextView, r: Ruler): LinearLayout = panel().apply {
            setPadding(dp(12), dp(12), dp(12), dp(10))
            addView(label(name, 10f, DIM, true, 0.15f))
            v.apply { textSize = 22f; setTextColor(Color.WHITE); typeface = MONO; setPadding(0, dp(6), 0, dp(8)) }
            addView(v)
            addView(r, lp(-1, dp(14)))
        }
        ramVal = TextView(this); tempVal = TextView(this)
        ramRuler = Ruler(this); tempRuler = Ruler(this)
        val statRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        statRow.addView(stat("RAM FREE", ramVal, ramRuler), lp(0, -2, 1f).apply { rightMargin = dp(6) })
        statRow.addView(stat("TEMP", tempVal, tempRuler), lp(0, -2, 1f).apply { leftMargin = dp(6) })
        body.addView(statRow, lp(-1, -2))

        hzVal = TextView(this); pingVal = TextView(this)
        fun mini(name: String, v: TextView) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            addView(label(name, 10f, DIM, true, 0.15f), lp(0, -2, 1f))
            v.apply { textSize = 15f; setTextColor(Color.WHITE); typeface = MONO }
            addView(v)
        }
        val miniRow = panel().apply { orientation = LinearLayout.HORIZONTAL }
        miniRow.addView(mini("DISPLAY", hzVal), lp(0, -2, 1f))
        miniRow.addView(View(this).apply { setBackgroundColor(LINE) }, lp(dp(1), -1))
        miniRow.addView(mini("PING", pingVal), lp(0, -2, 1f))
        body.addView(miniRow, lp(-1, -2).apply { topMargin = dp(12) })

        // Engine header
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(label("OPTIMIZATION ENGINE", 10f, DIM, true, 0.15f), lp(0, -2, 1f))
        head.addView(label("RIFFEX7", 10f, Color.WHITE, true, 0.1f).apply {
            background = box(Color.TRANSPARENT, Color.WHITE, 2)
            setPadding(dp(8), dp(4), dp(8), dp(4))
        })
        body.addView(head, lp(-1, -2).apply { topMargin = dp(24); bottomMargin = dp(8) })

        // Engine card
        val eng = panel()
        desc = label("", 12f, Color.parseColor("#B5B5BC"), true, 0f).apply { setPadding(dp(14), dp(14), dp(14), dp(14)) }
        eng.addView(desc)
        eng.addView(View(this).apply { setBackgroundColor(LINE) }, lp(-1, dp(1)))

        fun iconBox(t: String) = TextView(this).apply {
            text = t; textSize = 14f; setTextColor(DIM); typeface = MONO; gravity = Gravity.CENTER
            background = box(Color.parseColor("#161618"), LINE, 4)
        }
        val swRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        swRow.addView(iconBox("◐"), lp(dp(36), dp(36)))
        swRow.addView(label("Animasi OFF + Log 64K", 14f, Color.WHITE, false, 0f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(12), 0, 0, 0)
        }, lp(0, -2, 1f))
        sw = Switch(this).apply {
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList.valueOf(RED)
            setOnClickListener { go(isChecked) }
        }
        swRow.addView(sw)
        eng.addView(swRow)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(2), dp(14), dp(14))
        }
        optBtn = Button(this).apply {
            isAllCaps = true; textSize = 13f; letterSpacing = 0.15f
            setOnClickListener { go(true) }
        }
        resBtn = Button(this).apply {
            text = "RESTORE"; isAllCaps = true; textSize = 13f; letterSpacing = 0.15f
            setTextColor(Color.WHITE)
            background = box(Color.TRANSPARENT, Color.parseColor("#4A4A50"), 2)
            setOnClickListener { go(false) }
        }
        btnRow.addView(optBtn, lp(0, dp(48), 1.3f).apply { rightMargin = dp(8) })
        btnRow.addView(resBtn, lp(0, dp(48), 1f))
        eng.addView(btnRow)
        eng.addView(View(this).apply { setBackgroundColor(LINE) }, lp(-1, dp(1)))

        val term = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { Toast.makeText(context, "Segera hadir", Toast.LENGTH_SHORT).show() }
        }
        term.addView(iconBox(">_"), lp(dp(36), dp(36)))
        term.addView(label("Module .sh Terminal", 14f, Color.WHITE, false, 0f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(12), 0, 0, 0)
        }, lp(0, -2, 1f))
        term.addView(label("›", 20f, DIM, false, 0f))
        eng.addView(term)
        body.addView(eng, lp(-1, -2))

        root.addView(ScrollView(this).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }, lp(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() { super.onResume(); handler.post(tick) }
    override fun onPause() { handler.removeCallbacks(tick); super.onPause() }

    @Suppress("DEPRECATION")
    private fun refresh() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        ramVal.text = "${mi.availMem / 1048576} MB"
        ramRuler.frac = mi.availMem.toFloat() / mi.totalMem.toFloat()

        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
        tempVal.text = String.format("%.1f °C", t)
        tempRuler.frac = (t - 20f) / 40f

        hzVal.text = String.format("%.0f Hz", windowManager.defaultDisplay.refreshRate)

        val a = Settings.Global.getFloat(contentResolver, keys[2], 1f)
        val opt = a == 0f
        sw.isChecked = opt
        if (opt) {
            optBtn.text = "OPTIMIZED"
            optBtn.setTextColor(Color.parseColor("#C98A8A"))
            optBtn.background = box(Color.parseColor("#5A1E1E"), 0, 2)
        } else {
            optBtn.text = "OPTIMIZE"
            optBtn.setTextColor(Color.WHITE)
            optBtn.background = box(RED, 0, 2)
        }
        val on = shizukuOn()
        badge.text = if (on) "RIFFEX7 READY" else "RIFFEX7 OFFLINE"
        badge.setTextColor(if (on) Color.WHITE else Color.parseColor("#FF7B7B"))
        desc.text = msg ?: if (opt) "Optimez aktif. Animasi OFF dan buffer log 64K."
            else "Tekan OPTIMIZE untuk mematikan animasi dan mengatur buffer log 64K."
    }

    private fun pingOnce() {
        thread {
            val r = try {
                val sk = Socket()
                val st = System.nanoTime()
                sk.connect(InetSocketAddress("1.1.1.1", 53), 1500)
                val ms = (System.nanoTime() - st) / 1_000_000
                sk.close()
                "$ms"
            } catch (e: Throwable) { "--" }
            runOnUiThread { pingVal.text = "$r ms" }
        }
    }

    private fun say(t: String) = runOnUiThread { msg = t; desc.text = t }

    private fun busy(b: Boolean) = runOnUiThread {
        optBtn.isEnabled = !b; resBtn.isEnabled = !b; sw.isEnabled = !b
    }

    private fun sh(cmd: String): Boolean = try {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        p.waitFor() == 0
    } catch (e: Throwable) { false }

    private fun go(enable: Boolean) {
        val sOn = shizukuOn()
        val secure = checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
        if (sOn && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            pending = enable
            Shizuku.requestPermission(1001)
            return
        }
        if (!sOn && !secure) {
            say("Shizuku belum berjalan. Buka Shizuku, lalu start lewat Debug Nirkabel.")
            runOnUiThread { sw.isChecked = !enable }
            return
        }
        busy(true)
        say("Memproses...")
        thread {
            val v = if (enable) "0" else "1"
            val animOk: Boolean
            var logOk = false
            if (sOn) {
                animOk = keys.map { sh("settings put global $it $v") }.all { it }
                logOk = sh(if (enable) "logcat -b all -G 64K" else "logcat -b all -G 256K")
                sh(if (enable) "setprop persist.logd.size 65536" else "setprop persist.logd.size ''")
            } else {
                animOk = try {
                    keys.forEach { Settings.Global.putFloat(contentResolver, it, v.toFloat()) }
                    true
                } catch (e: Throwable) { false }
            }
            val text = when {
                !animOk -> "Gagal. Cek izin Shizuku."
                !enable -> "Dikembalikan ke normal."
                logOk -> "Optimez aktif. Animasi OFF dan buffer log 64K."
                !sOn -> "Animasi OFF. Buffer log butuh Shizuku."
                else -> "Animasi OFF. Buffer log gagal diatur."
            }
            busy(false)
            say(text)
            runOnUiThread { refresh() }
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }
}
