package com.optimez.riff

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * ROG ARMORY TOOLBOX V18:
 * 1. Crosshair Studio (5 gaya, 5 warna, 3 ukuran, live preview & sinkron ke overlay)
 * 2. Reflex & Touch Rate Lab (tes reaksi milidetik + pad multi-touch & input Hz nyata)
 * 3. Network Stability & Jitter Lab (8x TCP probe ke Cloudflare/Google/Quad9)
 * 4. Overlay & HUD Customizer (posisi handle bawah/sisi + elemen HUD)
 * 5. Session Stopwatch + Lap Split + Countdown Break Reminder (preset + getar/nada)
 * 6. Catatan Gaming Lokal
 */
class GameToolsPage(private val context: Context, private val accent: Int) {
    private val handler = Handler(Looper.getMainLooper())
    private var watchRunning = false
    private var watchBase = 0L
    private var watchAccum = 0L
    private val laps = ArrayList<String>()

    private var timerRunning = false
    private var timerEnd = 0L
    private var timerRemaining = 0L

    private lateinit var watchValue: TextView
    private lateinit var lapListTv: TextView
    private lateinit var timerValue: TextView
    private lateinit var timerInput: EditText
    private lateinit var watchButton: TextView
    private lateinit var timerButton: TextView
    private lateinit var noteInput: EditText
    private lateinit var timerState: TextView

    // Crosshair studio
    private lateinit var crossPreview: Cross
    private val crossStyleBtns = ArrayList<TextView>()
    private val crossColorBtns = ArrayList<View>()
    private val crossSizeBtns = ArrayList<TextView>()

    // Reflex lab
    private var reactState = 0 // 0 idle, 1 waiting, 2 go!
    private var reactGoNs = 0L
    private var reactBest = Long.MAX_VALUE
    private val reactHistory = ArrayList<Long>()
    private lateinit var reactPad: TextView
    private lateinit var reactStatsTv: TextView
    private val reactGoTask = Runnable {
        reactState = 2
        reactGoNs = System.nanoTime()
        reactPad.text = "TAP SEKARANG!"
        reactPad.background = Ui.chamfer(context, Pal.alpha(Pal.GREEN, 160), Pal.GREEN, 12)
    }

    // Network lab
    private var netHost = "1.1.1.1"
    private var netTesting = false
    private lateinit var netResultTv: TextView
    private val netHostBtns = ArrayList<TextView>()

    val view: View

    private val tick = object : Runnable {
        override fun run() {
            if (watchRunning) {
                watchValue.text = format(SystemClock.elapsedRealtime() - watchBase + watchAccum)
            }
            if (timerRunning) {
                timerRemaining = (timerEnd - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                timerValue.text = format(timerRemaining)
                if (timerRemaining == 0L) {
                    timerRunning = false
                    timerState.text = "WAKTU HABIS • ISTIRAHAT SEJENAK"
                    timerButton.text = "MULAI LAGI"
                    notifyTimerDone()
                }
            }
            if (watchRunning || timerRunning) handler.postDelayed(this, 200L)
        }
    }

    init { view = build() }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun text(s: String, size: Float, color: Int, bold: Boolean = false, mono: Boolean = false) = TextView(context).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
        if (mono) typeface = android.graphics.Typeface.MONOSPACE
    }

    private fun card(tilt: Boolean = false): LinearLayout {
        val c = Ui.card(context, accent, tilt = tilt)
        val inner = Ui.vbox(context, 15, 14, 15, 14)
        c.addView(inner)
        return inner
    }

    private fun wrapCard(inner: LinearLayout, tilt: Boolean = false): Rog3DCard {
        val c = Ui.card(context, accent, tilt = tilt)
        c.addView(inner)
        return c
    }

    private fun action(label: String, primary: Boolean, click: () -> Unit) = TextView(context).apply {
        text = label; gravity = Gravity.CENTER; textSize = 10.5f
        typeface = android.graphics.Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
        setTextColor(Color.WHITE)
        background = Ui.chamfer(context, if (primary) accent else Pal.TILE, if (primary) accent else Pal.LINE, 10)
        setPadding(dp(10), dp(11), dp(10), dp(11))
        isClickable = true; isFocusable = true; setOnClickListener { click() }
    }

    private fun format(ms: Long): String {
        val total = (ms / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d:%02d", total / 3600L, (total / 60L) % 60L, total % 60L)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun build(): View {
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(28)) }
        body.addView(text("ROG ARMORY TOOLBOX", 22f, Color.WHITE, true).apply { letterSpacing = 0.06f })
        body.addView(text("Crosshair Studio, Reflex & Touch Lab, Network Lab, & Timer", 11.5f, Pal.DIM).apply { setPadding(0, dp(3), 0, dp(14)) })

        // ==================== 1. CROSSHAIR STUDIO ====================
        val chCard = Ui.card(context, accent)
        val chIn = Ui.vbox(context, 15, 14, 15, 14)
        chIn.addView(text("CROSSHAIR STUDIO (SINKRON OVERLAY)", 10f, accent, true, mono = true))
        chIn.addView(text("Atur gaya, warna, & ukuran bidikan untuk overlay in-game.", 10f, Pal.DIM).apply { setPadding(0, dp(3), 0, dp(10)) })

        val previewBox = FrameLayout(context).apply {
            background = Ui.chamfer(context, Color.parseColor("#05070C"), Pal.LINE, 12)
        }
        crossPreview = Cross(context).apply { loadFromStore(context) }
        previewBox.addView(crossPreview, FrameLayout.LayoutParams(dp(86), dp(86), Gravity.CENTER))
        chIn.addView(previewBox, LinearLayout.LayoutParams(-1, dp(102)).apply { bottomMargin = dp(10) })

        chIn.addView(text("GAYA RETICLE", 9f, Pal.DIM, true, mono = true).apply { setPadding(0, 0, 0, dp(5)) })
        val styleRow1 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val styleRow2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        Cross.STYLE_NAMES.forEachIndexed { idx, nm ->
            val btn = text(nm, 9.5f, Pal.DIM, true, mono = true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(9), dp(4), dp(9))
                setOnClickListener {
                    Store.setInt(context, "cross_style", idx)
                    syncCrossStudio()
                }
            }
            crossStyleBtns.add(btn)
            val lp = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
            if (idx < 3) styleRow1.addView(btn, lp) else styleRow2.addView(btn, lp)
        }
        chIn.addView(styleRow1)
        chIn.addView(styleRow2, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

        chIn.addView(text("WARNA & UKURAN", 9f, Pal.DIM, true, mono = true).apply { setPadding(0, 0, 0, dp(6)) })
        val colorRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        Cross.COLORS.forEachIndexed { idx, col ->
            val swatch = View(context).apply {
                background = Ui.rr(context, col, Color.WHITE, 14)
                setOnClickListener {
                    Store.setInt(context, "cross_color", idx)
                    syncCrossStudio()
                }
            }
            crossColorBtns.add(swatch)
            colorRow.addView(swatch, LinearLayout.LayoutParams(dp(28), dp(28)).apply { rightMargin = dp(8) })
        }
        val sizes = listOf("S", "M", "L")
        sizes.forEachIndexed { idx, lbl ->
            val sb = text(lbl, 10f, Pal.DIM, true, mono = true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(6))
                setOnClickListener {
                    Store.setInt(context, "cross_size", idx)
                    syncCrossStudio()
                }
            }
            crossSizeBtns.add(sb)
            colorRow.addView(sb, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(4) })
        }
        chIn.addView(colorRow)
        chCard.addView(chIn)
        body.addView(chCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        syncCrossStudio()

        // ==================== 2. REFLEX & TOUCH RATE LAB ====================
        val refCard = Ui.card(context, accent)
        val refIn = Ui.vbox(context, 15, 14, 15, 14)
        refIn.addView(text("REFLEX & TOUCH SENSOR LAB", 10f, accent, true, mono = true))
        refIn.addView(text("Latih kecepatan refleks & cek sampling rate sentuhan layar (Hz).", 10f, Pal.DIM).apply { setPadding(0, dp(3), 0, dp(10)) })

        reactPad = text("KETUK UNTUK TES REAKSI", 13f, Color.WHITE, true, mono = true).apply {
            gravity = Gravity.CENTER
            background = Ui.chamfer(context, Pal.TILE, Pal.LINE, 12)
            setPadding(dp(12), dp(22), dp(12), dp(22))
            setOnTouchListener { _, e ->
                if (e.actionMasked == MotionEvent.ACTION_DOWN) onReactTap()
                true
            }
        }
        refIn.addView(reactPad, LinearLayout.LayoutParams(-1, -2))
        reactStatsTv = text("Terbaik: --  ·  Rata-rata: --", 10f, Pal.SOFT, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(10))
        }
        refIn.addView(reactStatsTv)

        val touchPad = TouchTelemetryPad(context, accent)
        refIn.addView(touchPad, LinearLayout.LayoutParams(-1, dp(115)))
        refCard.addView(refIn)
        body.addView(refCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // ==================== 3. NETWORK STABILITY LAB ====================
        val netCard = Ui.card(context, accent)
        val netIn = Ui.vbox(context, 15, 14, 15, 14)
        netIn.addView(text("NETWORK PING & JITTER LAB", 10f, accent, true, mono = true))
        netIn.addView(text("Uji stabilitas koneksi TCP (bukan ICMP/server game spesifik).", 10f, Pal.DIM).apply { setPadding(0, dp(3), 0, dp(8)) })
        val hostRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val hosts = listOf("1.1.1.1" to "CF 1.1.1.1", "8.8.8.8" to "Google DNS", "9.9.9.9" to "Quad9")
        hosts.forEachIndexed { idx, (ip, lbl) ->
            val hb = text(lbl, 9.5f, Pal.DIM, true, mono = true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(9), dp(4), dp(9))
                setOnClickListener {
                    netHost = ip
                    syncNetHostBtns(hosts)
                }
            }
            netHostBtns.add(hb)
            hostRow.addView(hb, LinearLayout.LayoutParams(0, -2, 1f).apply { if (idx > 0) leftMargin = dp(6) })
        }
        syncNetHostBtns(hosts)
        netIn.addView(hostRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        netResultTv = text("Jaringan: ${Net.summary(context)}\nKetuk UJI STABILITAS untuk 8x probe TCP.", 10.5f, Pal.SOFT, mono = true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = Ui.chamfer(context, Color.parseColor("#070A10"), Pal.LINE, 8)
        }
        netIn.addView(netResultTv, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        netIn.addView(action("UJI STABILITAS (8x PROBE)", true) { runNetLab() }, LinearLayout.LayoutParams(-1, dp(42)))
        netCard.addView(netIn)
        body.addView(netCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // ==================== 4. OVERLAY & HUD CUSTOMIZER ====================
        val ovCard = Ui.card(context, accent)
        val ovIn = Ui.vbox(context, 15, 14, 15, 14)
        ovIn.addView(text("KUSTOMISASI HANDLE & HUD IN-GAME", 10f, accent, true, mono = true))
        ovIn.addView(text("Berlaku saat membuka game berikutnya (atau toggle HUD/handle).", 10f, Pal.DIM).apply { setPadding(0, dp(3), 0, dp(10)) })

        val handleRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val hBottom = text("PIL BAWAH", 10f, Color.WHITE, true, mono = true)
        val hSide = text("TAB TEPI LAYAR", 10f, Color.WHITE, true, mono = true)
        fun paintHandleMode() {
            val side = Store.int(context, "handle_mode", 0) == 1
            hBottom.background = Ui.chamfer(context, if (!side) accent else Pal.TILE, if (!side) accent else Pal.LINE, 10)
            hBottom.setTextColor(if (!side) Color.WHITE else Pal.DIM)
            hSide.background = Ui.chamfer(context, if (side) accent else Pal.TILE, if (side) accent else Pal.LINE, 10)
            hSide.setTextColor(if (side) Color.WHITE else Pal.DIM)
        }
        hBottom.apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10)); setOnClickListener { Store.setInt(context, "handle_mode", 0); paintHandleMode() } }
        hSide.apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10)); setOnClickListener { Store.setInt(context, "handle_mode", 1); paintHandleMode() } }
        paintHandleMode()
        handleRow.addView(hBottom, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(5) })
        handleRow.addView(hSide, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
        ovIn.addView(handleRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val hudOpts = listOf(
            "hud_ram" to "Tampilkan RAM di HUD",
            "hud_temp" to "Tampilkan Suhu (°C) di HUD",
            "hud_fps" to "Tampilkan FPS di HUD",
            "hud_ping" to "Tampilkan Ping (ms) di HUD",
            "hud_hz" to "Tampilkan Refresh Rate (Hz) di HUD"
        )
        hudOpts.forEach { (k, lbl) ->
            val r = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(4), 0, dp(4)) }
            r.addView(text(lbl, 11f, Pal.SOFT), LinearLayout.LayoutParams(0, -2, 1f))
            val sw = Switch(context).apply {
                isChecked = Store.bool(context, k, true)
                setOnCheckedChangeListener { _, chk -> Store.setBool(context, k, chk) }
            }
            r.addView(sw)
            ovIn.addView(r)
        }
        ovCard.addView(ovIn)
        body.addView(ovCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // ==================== 5. STOPWATCH + LAP ====================
        val watchCard = Ui.card(context, accent)
        val watch = Ui.vbox(context, 15, 14, 15, 14)
        watch.addView(text("STOPWATCH SESI & LAP", 10f, Pal.DIM, true, mono = true))
        watchValue = text("00:00:00", 31f, Color.WHITE, true, mono = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(12)) }
        watch.addView(watchValue)
        val wr = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        watchButton = action("MULAI", true) { toggleWatch() }
        wr.addView(watchButton, LinearLayout.LayoutParams(0, dp(42), 1.1f).apply { rightMargin = dp(5) })
        wr.addView(action("LAP", false) { recordLap() }, LinearLayout.LayoutParams(0, dp(42), 0.8f).apply { leftMargin = dp(3); rightMargin = dp(3) })
        wr.addView(action("RESET", false) { resetWatch() }, LinearLayout.LayoutParams(0, dp(42), 0.8f).apply { leftMargin = dp(5) })
        watch.addView(wr)
        lapListTv = text("", 10f, Pal.SOFT, mono = true).apply { setPadding(0, dp(8), 0, 0); visibility = View.GONE }
        watch.addView(lapListTv)
        watchCard.addView(watch)
        body.addView(watchCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // ==================== 6. COUNTDOWN / BREAK REMINDER ====================
        val timerCard = Ui.card(context, accent)
        val timer = Ui.vbox(context, 15, 14, 15, 14)
        timer.addView(text("COUNTDOWN / BREAK REMINDER", 10f, Pal.DIM, true, mono = true))
        timerValue = text("00:15:00", 29f, Color.WHITE, true, mono = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(4)) }
        timer.addView(timerValue)
        timerState = text("Atur durasi atau pilih preset cepat.", 10f, Pal.DIM).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(8)) }
        timer.addView(timerState)
        val presets = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(15, 30, 45, 60).forEachIndexed { idx, m ->
            val pb = text("${m}M", 10f, Color.WHITE, true, mono = true).apply {
                gravity = Gravity.CENTER
                background = Ui.chamfer(context, Pal.TILE, Pal.LINE, 8)
                setPadding(0, dp(8), 0, dp(8))
                setOnClickListener {
                    timerInput.setText(m.toString())
                    startTimer()
                }
            }
            presets.addView(pb, LinearLayout.LayoutParams(0, -2, 1f).apply { if (idx > 0) leftMargin = dp(6) })
        }
        timer.addView(presets, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        val tr = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        timerInput = EditText(context).apply {
            setText("15"); inputType = InputType.TYPE_CLASS_NUMBER
            textSize = 15f; setTextColor(Color.WHITE); setHintTextColor(Pal.DIM); hint = "Menit"
            background = Ui.chamfer(context, Pal.TILE, Pal.LINE, 10)
            setPadding(dp(12), 0, dp(12), 0); singleLine = true
        }
        tr.addView(timerInput, LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(8) })
        timerButton = action("MULAI TIMER", true) { startTimer() }
        tr.addView(timerButton, LinearLayout.LayoutParams(0, dp(44), 1.3f))
        timer.addView(tr)
        timer.addView(action("RESET TIMER", false) {
            timerRunning = false; timerRemaining = 0L; timerValue.text = format(0)
            timerButton.text = "MULAI TIMER"; timerState.text = "Timer direset."
        }, LinearLayout.LayoutParams(-1, dp(40)).apply { topMargin = dp(8) })
        timerCard.addView(timer)
        body.addView(timerCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        // ==================== 7. CATATAN GAMING ====================
        val notesCard = Ui.card(context, accent)
        val notes = Ui.vbox(context, 15, 14, 15, 14)
        notes.addView(text("CATATAN GAMING TAKTIKAL", 10f, Pal.DIM, true, mono = true))
        notes.addView(text("Simpan build hero, sensitivitas gyro, strategi, atau target sesi.", 10f, Pal.DIM).apply { setPadding(0, dp(4), 0, dp(8)) })
        noteInput = EditText(context).apply {
            setText(Store.str(context, "gaming_notes")); hint = "Tulis catatan sesi..."
            setTextColor(Color.WHITE); setHintTextColor(Pal.DIM); textSize = 12f
            minLines = 4; maxLines = 8; gravity = Gravity.TOP or Gravity.START
            background = Ui.chamfer(context, Color.parseColor("#070A10"), Pal.LINE, 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        notes.addView(noteInput, LinearLayout.LayoutParams(-1, -2))
        val nr = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        nr.addView(action("SIMPAN CATATAN", true) { saveNotes() }, LinearLayout.LayoutParams(0, dp(42), 1.3f).apply { rightMargin = dp(6) })
        nr.addView(action("HAPUS", false) { noteInput.setText(""); saveNotes() }, LinearLayout.LayoutParams(0, dp(42), 0.7f).apply { leftMargin = dp(6) })
        notes.addView(nr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
        notesCard.addView(notes)
        body.addView(notesCard)

        return ScrollView(context).apply { isFillViewport = true; addView(body) }
    }

    private fun syncCrossStudio() {
        crossPreview.loadFromStore(context)
        val st = Store.int(context, "cross_style", 0).coerceIn(0, 4)
        crossStyleBtns.forEachIndexed { i, b ->
            val on = i == st
            b.background = Ui.chamfer(context, if (on) accent else Pal.TILE, if (on) accent else Pal.LINE, 8)
            b.setTextColor(if (on) Color.WHITE else Pal.DIM)
        }
        val ci = Store.int(context, "cross_color", 0).coerceIn(0, Cross.COLORS.size - 1)
        crossColorBtns.forEachIndexed { i, v ->
            val on = i == ci
            v.background = Ui.rr(context, Cross.COLORS[i], if (on) Color.WHITE else Pal.LINE, 14)
            v.scaleX = if (on) 1.15f else 0.92f
            v.scaleY = if (on) 1.15f else 0.92f
        }
        val sz = Store.int(context, "cross_size", 1).coerceIn(0, 2)
        crossSizeBtns.forEachIndexed { i, b ->
            val on = i == sz
            b.background = Ui.chamfer(context, if (on) accent else Pal.TILE, if (on) accent else Pal.LINE, 8)
            b.setTextColor(if (on) Color.WHITE else Pal.DIM)
        }
    }

    private fun onReactTap() {
        handler.removeCallbacks(reactGoTask)
        when (reactState) {
            0 -> {
                reactState = 1
                reactPad.text = "TUNGGU HIJAU..."
                reactPad.background = Ui.chamfer(context, Pal.alpha(Pal.AMBER, 90), Pal.AMBER, 12)
                val delay = 1200L + (SystemClock.uptimeMillis() % 2100L)
                handler.postDelayed(reactGoTask, delay)
            }
            1 -> {
                reactState = 0
                reactPad.text = "TERLALU CEPAT! KETUK ULANG"
                reactPad.background = Ui.chamfer(context, Pal.alpha(Pal.BAD, 90), Pal.BAD, 12)
            }
            2 -> {
                val ms = ((System.nanoTime() - reactGoNs) / 1_000_000L).coerceAtLeast(1L)
                reactState = 0
                if (ms < reactBest) reactBest = ms
                reactHistory.add(ms)
                if (reactHistory.size > 5) reactHistory.removeAt(0)
                val avg = reactHistory.sum() / reactHistory.size
                reactPad.text = "$ms ms · KETUK LAGI"
                reactPad.background = Ui.chamfer(context, Pal.TILE, accent, 12)
                reactStatsTv.text = "Terbaik: ${reactBest}ms  ·  Rata (${reactHistory.size}x): ${avg}ms"
            }
        }
    }

    private fun syncNetHostBtns(hosts: List<Pair<String, String>>) {
        netHostBtns.forEachIndexed { i, b ->
            val on = hosts[i].first == netHost
            b.background = Ui.chamfer(context, if (on) accent else Pal.TILE, if (on) accent else Pal.LINE, 8)
            b.setTextColor(if (on) Color.WHITE else Pal.DIM)
        }
    }

    private fun runNetLab() {
        if (netTesting) return
        netTesting = true
        netResultTv.text = "Mengirim 8 probe TCP ke $netHost:53..."
        val target = netHost
        thread {
            val samples = ArrayList<Int>()
            var lost = 0
            repeat(8) {
                try {
                    Socket().use { sk ->
                        val st = System.nanoTime()
                        sk.connect(InetSocketAddress(target, 53), 1500)
                        samples.add(((System.nanoTime() - st) / 1_000_000L).toInt())
                    }
                } catch (_: Throwable) {
                    lost++
                }
                try { Thread.sleep(160) } catch (_: Throwable) {}
            }
            val netSum = Net.summary(context)
            handler.post {
                netTesting = false
                if (samples.isEmpty()) {
                    netResultTv.text = "Jaringan: $netSum\nSemua probe ($lost/8) gagal. Periksa koneksi."
                } else {
                    val mn = samples.minOrNull() ?: 0
                    val mx = samples.maxOrNull() ?: 0
                    val av = samples.sum() / samples.size
                    val jitter = mx - mn
                    val grade = when {
                        lost >= 2 || av > 130 -> "KURANG STABIL"
                        jitter > 50 || av > 80 -> "CUKUP"
                        else -> "PRIMA (ESPORTS READY)"
                    }
                    netResultTv.text = "Jaringan: $netSum · Target: $target\nMin: ${mn}ms · Rata: ${av}ms · Maks: ${mx}ms · Jitter: ${jitter}ms · Drop: $lost/8\nStatus: $grade"
                }
            }
        }
    }

    private fun toggleWatch() {
        if (watchRunning) {
            watchAccum += SystemClock.elapsedRealtime() - watchBase
            watchRunning = false; watchButton.text = "LANJUTKAN"
            watchValue.text = format(watchAccum)
        } else {
            watchBase = SystemClock.elapsedRealtime(); watchRunning = true; watchButton.text = "JEDA"
            handler.removeCallbacks(tick); handler.post(tick)
        }
    }

    private fun recordLap() {
        val elapsed = if (watchRunning) SystemClock.elapsedRealtime() - watchBase + watchAccum else watchAccum
        if (elapsed <= 0L) return
        laps.add(0, "LAP #${laps.size + 1}  ·  ${format(elapsed)}")
        lapListTv.visibility = View.VISIBLE
        lapListTv.text = laps.take(5).joinToString("\n")
    }

    private fun resetWatch() {
        watchRunning = false; watchAccum = 0L; watchValue.text = format(0); watchButton.text = "MULAI"
        laps.clear(); lapListTv.text = ""; lapListTv.visibility = View.GONE
    }

    private fun startTimer() {
        val mins = timerInput.text.toString().toIntOrNull()
        if (mins == null || mins !in 1..1440) {
            timerState.text = "Masukkan 1–1440 menit."; return
        }
        timerRemaining = mins * 60_000L
        timerEnd = SystemClock.elapsedRealtime() + timerRemaining
        timerRunning = true; timerState.text = "TIMER AKTIF • tetap di aplikasi untuk pembaruan waktu"
        timerButton.text = "MULAI ULANG"
        handler.removeCallbacks(tick); handler.post(tick)
    }

    @Suppress("DEPRECATION")
    private fun notifyTimerDone() {
        try {
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE))
                else vib.vibrate(350)
            }
        } catch (_: Throwable) {}
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 300)
            handler.postDelayed({ try { tg.release() } catch (_: Throwable) {} }, 500)
        } catch (_: Throwable) {}
    }

    private fun saveNotes() {
        Store.setStr(context, "gaming_notes", noteInput.text?.toString()?.take(8000).orEmpty())
        Toast.makeText(context, "Catatan tersimpan", Toast.LENGTH_SHORT).show()
    }

    // Pad interaktif untuk mengukur multi-touch & input polling rate (Hz) dari MotionEvent nyata.
    private class TouchTelemetryPad(c: Context, private val accent: Int) : View(c) {
        private val d = c.resources.displayMetrics.density
        private val sp = c.resources.displayMetrics.scaledDensity
        private val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#06090F") }
        private val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d; color = Pal.LINE }
        private val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f * d; color = accent }
        private val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER; color = Pal.SOFT; textSize = 10f * sp
        }
        private val ptsX = FloatArray(10)
        private val ptsY = FloatArray(10)
        private var ptrCount = 0
        private var lastEventNs = 0L
        private var estHz = 0

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val now = System.nanoTime()
                    if (lastEventNs > 0L && ev.actionMasked == MotionEvent.ACTION_MOVE) {
                        val dtNs = now - lastEventNs
                        if (dtNs in 500_000L..200_000_000L) {
                            val hz = (1_000_000_000L / dtNs).toInt().coerceIn(1, 1000)
                            estHz = if (estHz == 0) hz else (estHz * 4 + hz) / 5
                        }
                    }
                    lastEventNs = now
                    ptrCount = minOf(ev.pointerCount, 10)
                    for (i in 0 until ptrCount) {
                        ptsX[i] = ev.getX(i)
                        ptsY[i] = ev.getY(i)
                    }
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    ptrCount = 0
                    lastEventNs = 0L
                    invalidate()
                }
            }
            return true
        }

        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val path = chamferPath(w, h, 10 * d, true, false, true, false)
            cv.drawPath(path, bgP)
            cv.drawPath(path, borderP)
            if (ptrCount == 0) {
                cv.drawText("TOUCH SENSOR PAD · SENTUH / GESER UNTUK CEK HZ", w / 2f, h / 2f + 4 * d, txtP)
            } else {
                for (i in 0 until ptrCount) {
                    cv.drawCircle(ptsX[i], ptsY[i], 22f * d, ringP)
                    cv.drawLine(ptsX[i] - 28f * d, ptsY[i], ptsX[i] + 28f * d, ptsY[i], borderP)
                    cv.drawLine(ptsX[i], ptsY[i] - 28f * d, ptsX[i], ptsY[i] + 28f * d, borderP)
                }
                cv.drawText("SENTUH: $ptrCount JARI  ·  INPUT RATE: ~${estHz} Hz", w / 2f, 18f * d, txtP)
            }
        }
    }
}
