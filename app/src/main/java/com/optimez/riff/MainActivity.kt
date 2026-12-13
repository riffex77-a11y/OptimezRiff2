package com.optimez.riff

import android.Manifest
import android.app.Activity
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
import android.net.Uri
import android.os.Build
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
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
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
    private val SOFT = Color.parseColor("#B5B5BC")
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

    private lateinit var gsSw: Switch
    private lateinit var touchSw: Switch
    private lateinit var autoSw: Switch
    private lateinit var hzBtn: Button
    private lateinit var toolTv: TextView
    private lateinit var histTv: TextView

    private lateinit var recTv: TextView
    private lateinit var recBtn: Button

    private lateinit var termIn: EditText
    private lateinit var termOut: TextView
    private lateinit var termScroll: ScrollView

    private val pages = ArrayList<View>()
    private val tabLabels = ArrayList<TextView>()
    private val tabBars = ArrayList<View>()

    private var pending = true
    private var msg: String? = null
    private var compiling = false
    private val perm = "android.permission.WRITE_SECURE_SETTINGS"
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

    private fun divider() = View(this).apply { setBackgroundColor(LINE) }

    private fun fx(v: View) {
        v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
        }.start()
    }

    private fun btn(t: String, filled: Boolean, click: () -> Unit): Button = Button(this).apply {
        text = t; isAllCaps = true; textSize = 12f; letterSpacing = 0.12f
        setTextColor(Color.WHITE)
        background = if (filled) box(RED, 0, 2) else box(Color.TRANSPARENT, Color.parseColor("#4A4A50"), 2)
        setOnClickListener { fx(it); click() }
    }

    private fun styledSwitch() = Switch(this).apply {
        thumbTintList = ColorStateList.valueOf(Color.WHITE)
        trackTintList = ColorStateList.valueOf(RED)
    }

    private fun iconBox(t: String) = TextView(this).apply {
        text = t; textSize = 14f; setTextColor(DIM); typeface = MONO; gravity = Gravity.CENTER
        background = box(Color.parseColor("#161618"), LINE, 4)
    }

    private fun switchRow(icon: String, title: String, sub: String, s: Switch): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        r.addView(iconBox(icon), lp(dp(36), dp(36)))
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        col.addView(label(title, 14f, Color.WHITE, false, 0f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        col.addView(label(sub, 11f, DIM, false, 0f))
        r.addView(col, lp(0, -2, 1f))
        r.addView(s)
        return r
    }

    private fun sectionHead(t: String) = label(t, 10f, DIM, true, 0.15f).apply {
        setPadding(0, dp(24), 0, dp(8))
    }

    private fun pageTitle(t: String): LinearLayout {
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(label(t, 22f, Color.WHITE, false, 0.2f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        c.addView(View(this).apply { setBackgroundColor(RED) }, lp(dp(48), dp(3)).apply {
            topMargin = dp(6); bottomMargin = dp(16)
        })
        return c
    }

    private fun toast(t: String) = runOnUiThread { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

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
        root.addView(divider(), lp(-1, dp(1)))

        // ===== Pages =====
        val content = FrameLayout(this)
        pages.add(buildOptimizePage())
        pages.add(buildRecordPage())
        pages.add(buildTerminalPage())
        pages.forEach { content.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        root.addView(content, lp(-1, 0, 1f))

        // ===== Tab bar bawah =====
        root.addView(divider(), lp(-1, dp(1)))
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#0B0B0D"))
        }
        listOf("OPTIMIZE", "RECORD", "TERMINAL").forEachIndexed { i, n ->
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            val ind = View(this)
            val t = label(n, 11f, DIM, true, 0.15f).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(14))
            }
            col.addView(ind, lp(-1, dp(2)))
            col.addView(t, lp(-1, -2))
            col.setOnClickListener { selectTab(i) }
            bar.addView(col, lp(0, -2, 1f))
            tabLabels.add(t); tabBars.add(ind)
        }
        root.addView(bar, lp(-1, -2))

        setContentView(root)
        selectTab(0)
        renderHist()
    }

    private fun selectTab(i: Int) {
        pages.forEachIndexed { k, p -> p.visibility = if (k == i) View.VISIBLE else View.GONE }
        tabLabels.forEachIndexed { k, t -> t.setTextColor(if (k == i) Color.WHITE else DIM) }
        tabBars.forEachIndexed { k, b -> b.setBackgroundColor(if (k == i) RED else Color.TRANSPARENT) }
        if (i == 1) refreshRec()
    }

    // ================= PAGE: OPTIMIZE =================
    private fun buildOptimizePage(): View {
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }
        body.addView(pageTitle("OPTIMIZE"))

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

        // ----- Engine -----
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

        val eng = panel()
        desc = label("", 12f, SOFT, true, 0f).apply { setPadding(dp(14), dp(14), dp(14), dp(14)) }
        eng.addView(desc)
        eng.addView(divider(), lp(-1, dp(1)))

        sw = styledSwitch().apply { setOnClickListener { go(isChecked) } }
        eng.addView(switchRow("◐", "Animasi OFF + Log 64K", "Matikan animasi sistem", sw))

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(2), dp(14), dp(14))
        }
        optBtn = Button(this).apply {
            isAllCaps = true; textSize = 13f; letterSpacing = 0.15f
            setOnClickListener { fx(it); go(true) }
        }
        resBtn = Button(this).apply {
            text = "RESTORE"; isAllCaps = true; textSize = 13f; letterSpacing = 0.15f
            setTextColor(Color.WHITE)
            background = box(Color.TRANSPARENT, Color.parseColor("#4A4A50"), 2)
            setOnClickListener { fx(it); go(false) }
        }
        btnRow.addView(optBtn, lp(0, dp(48), 1.3f).apply { rightMargin = dp(8) })
        btnRow.addView(resBtn, lp(0, dp(48), 1f))
        eng.addView(btnRow)
        eng.addView(divider(), lp(-1, dp(1)))

        val term = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { selectTab(2) }
        }
        term.addView(iconBox(">_"), lp(dp(36), dp(36)))
        term.addView(label("Module .sh Terminal", 14f, Color.WHITE, false, 0f).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(12), 0, 0, 0)
        }, lp(0, -2, 1f))
        term.addView(label("›", 20f, DIM, false, 0f))
        eng.addView(term)
        body.addView(eng, lp(-1, -2))

        // ----- Game Space -----
        body.addView(sectionHead("GAME SPACE"))
        val gs = panel()
        gsSw = styledSwitch().apply { setOnClickListener { toggleGs(isChecked) } }
        gs.addView(switchRow("◈", "Aktifkan Game Space", "Geser garis merah di tepi kanan layar", gsSw))
        gs.addView(divider(), lp(-1, dp(1)))
        gs.addView(label(
            "Saat aktif, muncul garis merah tipis di tepi kanan layar. Geser ke kiri untuk membuka panel (RAM, rekam layar, crosshair, refresh rate, dll).",
            11f, DIM, false, 0f
        ).apply { setPadding(dp(14), dp(10), dp(14), dp(12)) })
        body.addView(gs, lp(-1, -2))

        // ----- Tools -----
        body.addView(sectionHead("TOOLS"))
        val tools = panel()
        toolTv = label("Siap.", 12f, SOFT, true, 0f).apply { setPadding(dp(14), dp(14), dp(14), dp(10)) }
        tools.addView(toolTv)
        val tr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), 0, dp(14), dp(8))
        }
        tr.addView(btn("BERSIHKAN RAM", true) { cleanRam() }, lp(0, dp(46), 1f).apply { rightMargin = dp(6) })
        tr.addView(btn("OPTIMASI APP", false) { compileApps() }, lp(0, dp(46), 1f).apply { leftMargin = dp(6) })
        tools.addView(tr)
        hzBtn = btn("", false) { cycleHz() }
        tools.addView(hzBtn, lp(-1, dp(46)).apply { setMargins(dp(14), 0, dp(14), dp(10)) })
        tools.addView(divider(), lp(-1, dp(1)))
        touchSw = styledSwitch().apply { setOnClickListener { toggleTouch(isChecked) } }
        tools.addView(switchRow("◎", "Touch Response", "Percepat respons sentuhan", touchSw))
        tools.addView(divider(), lp(-1, dp(1)))
        autoSw = styledSwitch().apply { setOnClickListener { toggleAuto(isChecked) } }
        tools.addView(switchRow("↻", "Terapkan otomatis", "Pasang ulang setelah HP restart", autoSw))
        body.addView(tools, lp(-1, -2))

        // ----- Riwayat -----
        body.addView(sectionHead("RIWAYAT AKTIVITAS"))
        val hp = panel()
        histTv = label("", 11f, SOFT, true, 0f).apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        hp.addView(histTv)
        body.addView(hp, lp(-1, -2))

        return ScrollView(this).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }
    }

    // ================= PAGE: RECORD =================
    private fun buildRecordPage(): View {
        val pg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }
        pg.addView(pageTitle("RECORD"))
        recTv = label("SIAP", 30f, Color.WHITE, true, 0.1f).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(40), 0, dp(8))
        }
        pg.addView(recTv, lp(-1, -2))
        pg.addView(label(
            "Maks. 3 menit per rekaman.\nDisimpan di Movies/OptimezRiff.\nButuh Shizuku aktif.",
            11f, DIM, true, 0f
        ).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(28)) }, lp(-1, -2))
        recBtn = btn("MULAI REKAM", true) { toggleRec() }
        pg.addView(recBtn, lp(-1, dp(52)))
        pg.addView(btn("SCREENSHOT", false) { screenshot() }, lp(-1, dp(52)).apply { topMargin = dp(10) })
        return pg
    }

    // ================= PAGE: TERMINAL =================
    private fun buildTerminalPage(): View {
        val pg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(12))
        }
        pg.addView(pageTitle("TERMINAL"))
        termIn = EditText(this).apply {
            hint = "ketik perintah shell..."
            setHintTextColor(DIM)
            setTextColor(Color.WHITE)
            typeface = MONO
            textSize = 13f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_GO
            background = box(PANEL, LINE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnEditorActionListener { _, _, _ -> runTermInput(); true }
        }
        pg.addView(termIn, lp(-1, -2))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(btn("RUN", true) { runTermInput() }, lp(0, dp(44), 1f).apply { rightMargin = dp(4) })
        row.addView(btn("IMPORT .SH", false) { pickScript() }, lp(0, dp(44), 1.3f).apply { leftMargin = dp(4); rightMargin = dp(4) })
        row.addView(btn("CLEAR", false) { termOut.text = "" }, lp(0, dp(44), 1f).apply { leftMargin = dp(4) })
        pg.addView(row, lp(-1, -2).apply { topMargin = dp(8) })

        termOut = label("", 12f, Color.parseColor("#C9C9D0"), true, 0f).apply {
            setTextIsSelectable(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        termScroll = ScrollView(this).apply {
            background = box(PANEL, LINE)
            addView(termOut, ViewGroup.LayoutParams(-1, -2))
        }
        pg.addView(termScroll, lp(-1, 0, 1f).apply { topMargin = dp(10) })
        return pg
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
        renderHist()
    }

    override fun onPause() { handler.removeCallbacks(tick); super.onPause() }

    @Suppress("DEPRECATION")
    private fun refresh() {
        ramVal.text = "${Act.freeMb(this)} MB"
        val am = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        ramRuler.frac = mi.availMem.toFloat() / mi.totalMem.toFloat()

        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
        tempVal.text = String.format("%.1f °C", t)
        tempRuler.frac = (t - 20f) / 40f

        hzVal.text = String.format("%.0f Hz", windowManager.defaultDisplay.refreshRate)

        val a = Settings.Global.getFloat(contentResolver, Act.animKeys[2], 1f)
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
        val on = Sh.on()
        badge.text = if (on) "RIFFEX7 READY" else "RIFFEX7 OFFLINE"
        badge.setTextColor(if (on) Color.WHITE else Color.parseColor("#FF7B7B"))
        desc.text = msg ?: if (opt) "Optimez aktif. Animasi OFF dan buffer log 64K."
            else "Tekan OPTIMIZE untuk mematikan animasi dan mengatur buffer log 64K."

        hzBtn.text = "REFRESH RATE: " + Act.hzLabel(Store.int(this, "hz"))
        touchSw.isChecked = Store.bool(this, "touch")
        autoSw.isChecked = Store.bool(this, "auto") && Act.hasSecure(this)
        gsSw.isChecked = Store.bool(this, "gs") && Settings.canDrawOverlays(this)
    }

    private fun renderHist() {
        if (!::histTv.isInitialized) return
        val l = Store.hist(this).take(12)
        histTv.text = if (l.isEmpty()) "Belum ada aktivitas." else l.joinToString("\n")
    }

    private fun pingOnce() {
        thread {
            val r = Act.ping()
            runOnUiThread { pingVal.text = "$r ms" }
        }
    }

    private fun say(t: String) = runOnUiThread { msg = t; desc.text = t }

    private fun toolSay(t: String) = runOnUiThread { toolTv.text = t }

    private fun busy(b: Boolean) = runOnUiThread {
        optBtn.isEnabled = !b; resBtn.isEnabled = !b; sw.isEnabled = !b
    }

    // ================= Engine: animasi + log =================
    private fun go(enable: Boolean) {
        val sOn = Sh.on()
        val secure = checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
        if (sOn && !Sh.granted()) {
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
            val animOk = Act.anim(this, enable)
            var logOk = false
            if (sOn) {
                logOk = Sh.ok(if (enable) "logcat -b all -G 64K" else "logcat -b all -G 256K")
                Sh.ok(if (enable) "setprop persist.logd.size 65536" else "setprop persist.logd.size ''")
            }
            if (animOk) Store.setBool(this, "opt", enable)
            Store.log(this, if (enable) "OPTIMIZE" else "RESTORE")
            val text = when {
                !animOk -> "Gagal. Cek izin Shizuku."
                !enable -> "Dikembalikan ke normal."
                logOk -> "Optimez aktif. Animasi OFF dan buffer log 64K."
                !sOn -> "Animasi OFF. Buffer log butuh Shizuku."
                else -> "Animasi OFF. Buffer log gagal diatur."
            }
            busy(false)
            say(text)
            runOnUiThread { refresh(); renderHist() }
        }
    }

    // ================= Game Space =================
    private fun toggleGs(on: Boolean) {
        if (on) {
            if (!Settings.canDrawOverlays(this)) {
                gsSw.isChecked = false
                toast("Aktifkan izin 'Tampil di atas aplikasi lain', lalu nyalakan lagi.")
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
                return
            }
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
            }
            Store.setBool(this, "gs", true)
            val i = Intent(this, GameSpaceService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            Store.log(this, "GAME SPACE ON")
            toast("Game Space aktif. Geser dari tepi kanan layar.")
        } else {
            Store.setBool(this, "gs", false)
            stopService(Intent(this, GameSpaceService::class.java))
            Store.log(this, "GAME SPACE OFF")
        }
        renderHist()
    }

    // ================= Tools =================
    private fun needShizuku(): Boolean {
        if (Sh.ready()) return false
        toolSay("Butuh Shizuku aktif dan izin sudah diberikan.")
        return true
    }

    private fun cleanRam() {
        if (needShizuku()) return
        toolSay("Membersihkan RAM...")
        thread {
            val r = Act.clean(this)
            Store.log(this, "BERSIHKAN RAM")
            toolSay(if (r == null) "Gagal." else "RAM bebas: ${r.first} MB → ${r.second} MB")
            runOnUiThread { renderHist(); refresh() }
        }
    }

    private fun compileApps() {
        if (needShizuku()) return
        if (compiling) { toolSay("Optimasi masih berjalan..."); return }
        compiling = true
        toolSay("Mengoptimasi aplikasi... bisa beberapa menit. Jangan matikan Shizuku.")
        thread {
            val r = Sh.run("cmd package compile -m speed-profile -a")
            compiling = false
            Store.log(this, "OPTIMASI APP")
            toolSay(if (r.first == 0) "Optimasi aplikasi selesai." else "Gagal: ${r.second.take(80)}")
            runOnUiThread { renderHist() }
        }
    }

    private fun cycleHz() {
        if (needShizuku()) return
        val cur = Act.hzList.indexOf(Store.int(this, "hz"))
        val nx = Act.hzList[(cur + 1) % Act.hzList.size]
        thread {
            val ok = Act.hz(this, nx)
            Store.log(this, "REFRESH ${Act.hzLabel(nx)}")
            toolSay(if (ok) "Refresh rate: ${Act.hzLabel(nx)}" else "Gagal mengatur refresh rate (tergantung merek HP).")
            runOnUiThread { refresh(); renderHist() }
        }
    }

    private fun toggleTouch(on: Boolean) {
        if (!Sh.ready() && !Act.hasSecure(this)) {
            touchSw.isChecked = !on
            toolSay("Butuh Shizuku aktif dan izin sudah diberikan.")
            return
        }
        thread {
            val ok = Act.touch(this, on)
            Store.log(this, if (on) "TOUCH ON" else "TOUCH OFF")
            toolSay(if (ok) (if (on) "Touch Response: ON" else "Touch Response: normal") else "Gagal mengatur touch response.")
            runOnUiThread { refresh(); renderHist() }
        }
    }

    private fun toggleAuto(on: Boolean) {
        if (!on) {
            Store.setBool(this, "auto", false)
            toolSay("Terapkan otomatis: OFF")
            return
        }
        if (Act.hasSecure(this)) {
            Store.setBool(this, "auto", true)
            toolSay("Terapkan otomatis: ON")
            return
        }
        if (!Sh.ready()) {
            autoSw.isChecked = false
            toolSay("Butuh Shizuku aktif sekali untuk memberi izin permanen.")
            return
        }
        thread {
            val ok = Sh.ok("pm grant $packageName $perm")
            if (ok) Store.setBool(this, "auto", true)
            toolSay(if (ok) "Terapkan otomatis: ON (izin permanen diberikan)" else "Gagal memberi izin permanen.")
            runOnUiThread { refresh() }
        }
    }

    // ================= Record =================
    private fun toggleRec() {
        if (!Sh.ready()) { toast("Shizuku belum aktif / izin belum diberikan"); return }
        thread {
            if (Act.recording()) {
                Act.recStop()
                Store.log(this, "REKAM stop")
            } else {
                Act.recStart()
                Store.log(this, "REKAM mulai")
            }
            Thread.sleep(700)
            runOnUiThread { renderHist() }
            refreshRec()
        }
    }

    private fun refreshRec() {
        thread {
            val on = if (Sh.ready()) Act.recording() else false
            runOnUiThread {
                recTv.text = if (on) "● REC" else "SIAP"
                recTv.setTextColor(if (on) RED else Color.WHITE)
                recBtn.text = if (on) "STOP" else "MULAI REKAM"
            }
        }
    }

    private fun screenshot() {
        if (!Sh.ready()) { toast("Shizuku belum aktif / izin belum diberikan"); return }
        thread {
            val ok = Act.shot()
            Store.log(this, "SCREENSHOT")
            toast(if (ok) "Tersimpan di Pictures/OptimezRiff" else "Gagal")
            runOnUiThread { renderHist() }
        }
    }

    // ================= Terminal =================
    private fun appendTerm(t: String) {
        termOut.append(t)
        if (termOut.length() > 20000) termOut.text = termOut.text.takeLast(15000)
        termScroll.post { termScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun runTerm(cmd: String, shown: String) {
        if (!Sh.ready()) {
            appendTerm("Shizuku belum aktif / izin belum diberikan.\n\n")
            return
        }
        appendTerm("$ $shown\n")
        thread {
            val r = Sh.run(cmd)
            Store.log(this, "TERMINAL: " + shown.replace("\n", " ").take(24))
            runOnUiThread {
                appendTerm((if (r.second.isEmpty()) "" else r.second + "\n") + "[exit ${r.first}]\n\n")
                renderHist()
            }
        }
    }

    private fun runTermInput() {
        val c = termIn.text.toString().trim()
        if (c.isEmpty()) return
        termIn.setText("")
        runTerm(c, c)
    }

    private fun pickScript() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(i, 77)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc != 77 || res != RESULT_OK) return
        val u = data?.data ?: return
        thread {
            val txt = try {
                contentResolver.openInputStream(u)?.bufferedReader()?.use { it.readText() }
            } catch (e: Throwable) { null }
            runOnUiThread {
                if (txt == null) appendTerm("Gagal membaca file.\n\n")
                else runTerm(txt.take(65536), "[import .sh] " + (u.lastPathSegment ?: ""))
            }
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }
}
