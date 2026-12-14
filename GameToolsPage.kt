package com.optimez.riff

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** Lightweight gaming toolbox: real stopwatch, countdown timer and locally persisted session notes. */
class GameToolsPage(private val context: Context, private val accent: Int) {
    private val handler = Handler(Looper.getMainLooper())
    private var watchRunning = false
    private var watchBase = 0L
    private var watchAccum = 0L
    private var timerRunning = false
    private var timerEnd = 0L
    private var timerRemaining = 0L
    private lateinit var watchValue: TextView
    private lateinit var timerValue: TextView
    private lateinit var timerInput: EditText
    private lateinit var watchButton: TextView
    private lateinit var timerButton: TextView
    private lateinit var noteInput: EditText
    private lateinit var timerState: TextView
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
                }
            }
            if (watchRunning || timerRunning) handler.postDelayed(this, 250L)
        }
    }

    init { view = build() }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private fun card(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = Ui.rr(context, Color.rgb(28, 31, 36), Color.rgb(48, 52, 58), 18)
    }
    private fun action(label: String, primary: Boolean, click: () -> Unit) = TextView(context).apply {
        text = label; gravity = Gravity.CENTER; textSize = 11f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        background = Ui.rr(context, if (primary) accent else Color.rgb(35, 40, 49), if (primary) accent else Color.rgb(65, 72, 84), 12)
        setPadding(dp(10), dp(12), dp(10), dp(12))
        isClickable = true; isFocusable = true; setOnClickListener { click() }
    }
    private fun format(ms: Long): String {
        val total = (ms / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d:%02d", total / 3600L, (total / 60L) % 60L, total % 60L)
    }
    private fun build(): View {
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(26)) }
        body.addView(text("GAMING TOOLBOX", 23f, Color.WHITE, true))
        body.addView(text("Tools ringan untuk sesi bermain", 12f, Color.LTGRAY).apply { setPadding(0, dp(4), 0, dp(16)) })

        val watch = card()
        watch.addView(text("STOPWATCH SESI", 10f, Color.LTGRAY, true))
        watchValue = text("00:00:00", 31f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(14)); typeface = android.graphics.Typeface.MONOSPACE }
        watch.addView(watchValue)
        val wr = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        watchButton = action("MULAI", true) { toggleWatch() }
        wr.addView(watchButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(6) })
        wr.addView(action("RESET", false) { watchRunning = false; watchAccum = 0L; watchValue.text = format(0); watchButton.text = "MULAI" }, LinearLayout.LayoutParams(0, dp(44), 1f).apply { leftMargin = dp(6) })
        watch.addView(wr)
        body.addView(watch, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val timer = card()
        timer.addView(text("COUNTDOWN / BREAK REMINDER", 10f, Color.LTGRAY, true))
        timerValue = text("00:15:00", 29f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4)); typeface = android.graphics.Typeface.MONOSPACE }
        timer.addView(timerValue)
        timerState = text("Atur durasi sebelum mulai.", 10f, Color.LTGRAY).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(10)) }
        timer.addView(timerState)
        val tr = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        timerInput = EditText(context).apply {
            setText("15"); inputType = android.text.InputType.TYPE_CLASS_NUMBER
            textSize = 15f; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); hint = "Menit"
            background = Ui.rr(context, Color.rgb(35, 40, 49), Color.rgb(65, 72, 84), 10)
            setPadding(dp(12), 0, dp(12), 0); isSingleLine = true
        }
        tr.addView(timerInput, LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(8) })
        timerButton = action("MULAI TIMER", true) { startTimer() }
        tr.addView(timerButton, LinearLayout.LayoutParams(0, dp(44), 1.2f))
        timer.addView(tr)
        timer.addView(action("HENTIKAN / RESET TIMER", false) { timerRunning = false; timerRemaining = 0L; timerValue.text = format(0); timerButton.text = "MULAI TIMER"; timerState.text = "Timer direset." }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(8) })
        body.addView(timer, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val notes = card()
        notes.addView(text("CATATAN GAMING", 10f, Color.LTGRAY, true))
        notes.addView(text("Simpan build, strategi, target, atau catatan sesi di perangkat ini.", 10f, Color.LTGRAY).apply { setPadding(0, dp(5), 0, dp(8)) })
        noteInput = EditText(context).apply {
            setText(Store.str(context, "gaming_notes")); hint = "Tulis catatan sesi..."
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 12f
            minLines = 4; maxLines = 8; gravity = Gravity.TOP or Gravity.START
            background = Ui.rr(context, Color.rgb(20, 25, 34), Color.rgb(65, 72, 84), 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        notes.addView(noteInput, LinearLayout.LayoutParams(-1, -2))
        notes.addView(action("SIMPAN CATATAN", true) { saveNotes() }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(9) })
        body.addView(notes)
        body.addView(text("Catatan hanya tersimpan secara lokal. Timer berjalan selama aplikasi tetap aktif; tidak membunyikan alarm jika aplikasi ditutup paksa.", 10f, Color.LTGRAY).apply { setPadding(dp(4), dp(12), dp(4), 0) })
        return ScrollView(context).apply { isFillViewport = true; addView(body) }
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
    private fun saveNotes() {
        Store.setStr(context, "gaming_notes", noteInput.text?.toString()?.take(8000).orEmpty())
        android.widget.Toast.makeText(context, "Catatan tersimpan", android.widget.Toast.LENGTH_SHORT).show()
    }
}
