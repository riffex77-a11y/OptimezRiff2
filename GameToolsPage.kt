package com.optimez.riff

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

/**
 * Gaming Toolbox V18.
 * Semua alat bekerja lokal: stopwatch + lap, target main harian, countdown dengan notifikasi sistem,
 * checklist pra-main, pemilih game/koin/dadu, kalkulator frame-time, perencana baterai, dan catatan.
 */
class GameToolsPage(private val context: Context, private val accent: Int) {
    private companion object {
        const val KEY_NOTES = "gaming_notes"
        const val KEY_CHECK = "tool_check"
        const val KEY_DAILY = "tool_daily"
        const val KEY_GOAL = "tool_daily_goal"
        const val CHECK_COUNT = 6
    }

    private val handler = Handler(Looper.getMainLooper())

    // stopwatch
    private var watchRunning = false
    private var watchBase = 0L
    private var watchAccum = 0L
    private val laps = ArrayList<Long>()

    // countdown (waktu dinding, agar bertahan saat aplikasi dibuka ulang)
    private var timerEnd = 0L

    // checklist
    private val checked = HashSet<Int>()
    private val checkRows = ArrayList<TextView>()
    private val checkTexts = listOf(
        "Baterai di atas 30% atau charger terpasang",
        "Mode Jangan Ganggu aktif",
        "Aplikasi berat di latar sudah ditutup",
        "Koneksi Wi-Fi/data stabil",
        "Suhu perangkat normal (tidak panas)",
        "Layar dan jari bersih, posisi nyaman"
    )

    private var pickedPkg: String? = null

    private lateinit var watchValue: TextView
    private lateinit var watchButton: TextView
    private lateinit var lapView: TextView
    private lateinit var timerValue: TextView
    private lateinit var timerInput: EditText
    private lateinit var timerButton: TextView
    private lateinit var timerState: TextView
    private lateinit var goalInput: EditText
    private lateinit var dailyText: TextView
    private lateinit var dailyStatus: TextView
    private lateinit var dailyFill: View
    private lateinit var dailyRest: View
    private lateinit var dailyHistory: TextView
    private lateinit var checkSummary: TextView
    private lateinit var pickResult: TextView
    private lateinit var pickPlay: TextView
    private lateinit var fpsInput: EditText
    private lateinit var fpsResult: TextView
    private lateinit var batNow: EditText
    private lateinit var batReserve: EditText
    private lateinit var batDrain: EditText
    private lateinit var batResult: TextView
    private lateinit var noteInput: EditText
    val view: View

    private val tick = object : Runnable {
        override fun run() {
            if (watchRunning) watchValue.text = format(elapsed())
            if (timerEnd > 0L) {
                val rem = (timerEnd - System.currentTimeMillis()).coerceAtLeast(0L)
                timerValue.text = format(rem, true)
                if (rem == 0L) finishTimer()
            }
            if (watchRunning || timerEnd > 0L) handler.postDelayed(this, 250L)
        }
    }

    init { view = build() }

    // ---------- helper tampilan ----------
    private fun dp(v: Int) = Ui.dp(context, v)
    private fun toast(s: String) = Toast.makeText(context, s, Toast.LENGTH_SHORT).show()

    private fun label(s: String) = Ui.tv(context, s, 10f, Pal.DIM, bold = true, mono = true, spacing = 0.12f)
    private fun note(s: String) = Ui.tv(context, s, 10f, Pal.DIM).apply { setPadding(0, dp(5), 0, dp(8)) }

    private fun card(title: String, sub: String?): LinearLayout {
        val c = Ui.card(context)
        c.setPadding(dp(16), dp(15), dp(16), dp(15))
        c.addView(label(title))
        if (sub != null) c.addView(note(sub))
        return c
    }

    private fun LinearLayout.put(v: View, top: Int = 0) {
        addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
    }

    private fun action(caption: String, primary: Boolean, click: () -> Unit): TextView = TextView(context).apply {
        text = caption
        gravity = Gravity.CENTER
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        background = Ui.rr(context, if (primary) accent else Pal.TILE, if (primary) accent else Pal.LINE, 12)
        setPadding(dp(8), dp(12), dp(8), dp(12))
        isClickable = true
        isFocusable = true
        setOnClickListener { click() }
    }

    private fun input(hintText: String, def: String, decimal: Boolean = false): EditText = EditText(context).apply {
        setText(def)
        hint = hintText
        inputType = if (decimal) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL else InputType.TYPE_CLASS_NUMBER
        textSize = 15f
        setTextColor(Color.WHITE)
        setHintTextColor(Pal.DIM)
        background = Ui.rr(context, Pal.TILE, Pal.LINE, 10)
        setPadding(dp(12), 0, dp(12), 0)
        setSingleLine(true)
    }

    private fun hrow(vararg items: View): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        items.forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(0, dp(44), 1f).apply { if (i > 0) leftMargin = dp(8) })
        }
    }

    private fun watcher(after: () -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
        override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) { after() }
    }

    private fun format(ms: Long, up: Boolean = false): String {
        val sec = if (up) (ms + 999L) / 1000L else ms / 1000L
        val total = sec.coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d:%02d", total / 3600L, (total / 60L) % 60L, total % 60L)
    }

    private fun fmtMin(m: Int): String {
        val v = m.coerceAtLeast(0)
        return if (v >= 60) "${v / 60}j ${v % 60}m" else "${v}m"
    }

    private fun num(e: EditText): Double? = e.text?.toString()?.trim()?.replace(',', '.')?.toDoubleOrNull()

    // ---------- bangun halaman ----------
    private fun build(): View {
        val body = Ui.vbox(context, 16, 12, 16, 26)
        body.addView(Ui.tv(context, "GAMING TOOLBOX", 23f, Color.WHITE, bold = true))
        body.addView(Ui.tv(context, "Alat ringan untuk sesi bermain yang lebih terkontrol", 12f, Pal.SOFT).apply { setPadding(0, dp(4), 0, dp(16)) })

        body.put(buildStopwatch(), 0)
        body.put(buildDaily(), 12)
        body.put(buildTimer(), 12)
        body.put(buildChecklist(), 12)
        body.put(buildPicker(), 12)
        body.put(buildFrame(), 12)
        body.put(buildBattery(), 12)
        body.put(buildNotes(), 12)
        body.put(Ui.tv(context,
            "Semua data tersimpan lokal di perangkat. Notifikasi istirahat memakai alarm sistem; waktunya bisa bergeser beberapa menit saat penghemat daya aktif. Estimasi baterai bersifat kasar.",
            10f, Pal.DIM).apply { setPadding(dp(4), 0, dp(4), 0) }, 12)

        syncTimerUi()
        renderDaily()
        updateFrame()
        return ScrollView(context).apply { isFillViewport = true; addView(body) }
    }

    // ---------- 1. stopwatch ----------
    private fun buildStopwatch(): View {
        val c = card("STOPWATCH SESI", "Mulai saat masuk game. Catat sesi untuk menambah ke target harian.")
        watchValue = Ui.tv(context, "00:00:00", 31f, Color.WHITE, bold = true, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(12))
        }
        c.put(watchValue)
        watchButton = action("MULAI", true) { toggleWatch() }
        c.put(hrow(watchButton, action("LAP", false) { addLap() }, action("RESET", false) { resetWatch() }))
        c.put(action("CATAT SESI KE TARGET HARIAN", false) { logSession() }, 8)
        lapView = Ui.tv(context, "", 11f, Pal.SOFT, mono = true).apply {
            setPadding(0, dp(10), 0, 0)
            visibility = View.GONE
        }
        c.put(lapView)
        return c
    }

    private fun elapsed(): Long =
        if (watchRunning) SystemClock.elapsedRealtime() - watchBase + watchAccum else watchAccum

    private fun toggleWatch() {
        if (watchRunning) {
            watchAccum += SystemClock.elapsedRealtime() - watchBase
            watchRunning = false
            watchButton.text = "LANJUTKAN"
            watchValue.text = format(watchAccum)
        } else {
            watchBase = SystemClock.elapsedRealtime()
            watchRunning = true
            watchButton.text = "JEDA"
            ensureTick()
        }
    }

    private fun addLap() {
        val now = elapsed()
        if (now <= 0L) return
        laps.add(now)
        val sb = StringBuilder()
        val start = (laps.size - 6).coerceAtLeast(0)
        for (i in laps.size - 1 downTo start) {
            val prev = if (i == 0) 0L else laps[i - 1]
            sb.append(String.format(Locale.US, "LAP %02d  %s  +%s\n", i + 1, format(laps[i]), format(laps[i] - prev)))
        }
        lapView.text = sb.toString().trimEnd()
        lapView.visibility = View.VISIBLE
    }

    private fun resetWatch() {
        watchRunning = false
        watchAccum = 0L
        laps.clear()
        lapView.text = ""
        lapView.visibility = View.GONE
        watchValue.text = format(0L)
        watchButton.text = "MULAI"
    }

    private fun logSession() {
        val mins = (elapsed() / 60000L).toInt()
        if (mins < 1) {
            toast("Sesi kurang dari 1 menit tidak dicatat")
            return
        }
        val daily = loadDaily()
        val key = dayKey(0)
        daily[key] = (daily[key] ?: 0) + mins
        saveDaily(daily)
        Store.log(context, "SESI TOOLBOX ${fmtMin(mins)}")
        resetWatch()
        renderDaily()
        toast("Sesi ${fmtMin(mins)} dicatat")
    }

    // ---------- 2. target & riwayat harian ----------
    private fun buildDaily(): View {
        val c = card("TARGET MAIN HARIAN", "Pantau durasi bermain supaya tetap seimbang.")
        dailyText = Ui.tv(context, "", 18f, Color.WHITE, bold = true, mono = true)
        c.put(dailyText)
        val bar = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        dailyFill = View(context)
        dailyRest = View(context)
        bar.addView(dailyFill)
        bar.addView(dailyRest)
        c.put(bar, 10)
        dailyStatus = Ui.tv(context, "", 11f, Pal.SOFT).apply { setPadding(0, dp(8), 0, dp(10)) }
        c.put(dailyStatus)
        goalInput = input("Menit", Store.int(context, KEY_GOAL, 180).toString())
        c.put(hrow(goalInput, action("SIMPAN TARGET", true) { saveGoal() }))
        dailyHistory = Ui.tv(context, "", 11f, Pal.SOFT, mono = true).apply { setPadding(0, dp(12), 0, 0) }
        c.put(dailyHistory)
        return c
    }

    private fun dayKey(offset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return String.format(Locale.US, "%04d%02d%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    private fun loadDaily(): MutableMap<String, Int> {
        val m = LinkedHashMap<String, Int>()
        for (part in Store.str(context, KEY_DAILY).split(";")) {
            val p = part.split(":")
            if (p.size == 2) {
                val v = p[1].toIntOrNull()
                if (v != null) m[p[0]] = v
            }
        }
        return m
    }

    private fun saveDaily(m: Map<String, Int>) {
        val keep = (0 until 14).map { dayKey(it) }.toSet()
        Store.setStr(context, KEY_DAILY, m.filter { it.key in keep }.entries.joinToString(";") { "${it.key}:${it.value}" })
    }

    private fun saveGoal() {
        val v = goalInput.text?.toString()?.trim()?.toIntOrNull()
        if (v == null || v !in 10..1440) {
            toast("Masukkan target 10–1440 menit")
            return
        }
        Store.setInt(context, KEY_GOAL, v)
        renderDaily()
        toast("Target disimpan")
    }

    private fun renderDaily() {
        val daily = loadDaily()
        val today = daily[dayKey(0)] ?: 0
        val goal = Store.int(context, KEY_GOAL, 180).coerceAtLeast(1)
        val frac = (today.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
        val over = today >= goal
        dailyText.text = "${fmtMin(today)} / ${fmtMin(goal)}"
        dailyFill.layoutParams = LinearLayout.LayoutParams(0, dp(8), frac)
        dailyRest.layoutParams = LinearLayout.LayoutParams(0, dp(8), 1f - frac)
        dailyFill.background = Ui.rr(context, if (over) Pal.AMBER else accent, 0, 4)
        dailyRest.background = Ui.rr(context, Pal.TILE, 0, 4)
        dailyStatus.text = if (over) "Target tercapai. Waktunya istirahat dan lakukan hal lain."
        else "Sisa ${fmtMin(goal - today)} sebelum target hari ini."
        val fmt = SimpleDateFormat("EEE dd/MM", Locale.getDefault())
        val sb = StringBuilder()
        for (i in 0 until 7) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -i)
            val m = daily[dayKey(i)] ?: 0
            sb.append(String.format(Locale.US, "%-11s %s\n", fmt.format(cal.time), if (m > 0) fmtMin(m) else "-"))
        }
        dailyHistory.text = "7 HARI TERAKHIR\n" + sb.toString().trimEnd()
    }

    // ---------- 3. countdown + notifikasi ----------
    private fun buildTimer(): View {
        val c = card("PENGINGAT ISTIRAHAT", "Countdown dengan notifikasi sistem, tetap berbunyi walau aplikasi ditutup.")
        timerValue = Ui.tv(context, format(15 * 60_000L), 29f, Color.WHITE, bold = true, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(4))
        }
        c.put(timerValue)
        timerState = Ui.tv(context, "Atur durasi lalu mulai.", 10f, Pal.DIM).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        }
        c.put(timerState)
        timerInput = input("Menit", "15")
        timerButton = action("MULAI TIMER", true) { startTimer() }
        val presets = hrow(
            action("15m", false) { setPreset(15) },
            action("30m", false) { setPreset(30) },
            action("45m", false) { setPreset(45) },
            action("60m", false) { setPreset(60) }
        )
        c.put(presets)
        c.put(hrow(timerInput, timerButton), 8)
        c.put(action("HENTIKAN TIMER", false) { cancelTimer() }, 8)
        return c
    }

    private fun setPreset(m: Int) {
        timerInput.setText(m.toString())
        if (timerEnd <= 0L) timerValue.text = format(m * 60_000L)
    }

    private fun alarmHint(): String =
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) "TIMER AKTIF • izinkan notifikasi di pengaturan sistem agar pengingat tampil saat app ditutup"
        else "TIMER AKTIF • notifikasi akan muncul saat waktu habis"

    private fun loadTimer() {
        timerEnd = Store.str(context, BreakAlarm.KEY_END, "0").toLongOrNull() ?: 0L
    }

    private fun syncTimerUi() {
        loadTimer()
        if (timerEnd > 0L) {
            timerButton.text = "MULAI ULANG"
            timerState.text = alarmHint()
            ensureTick()
        } else {
            timerButton.text = "MULAI TIMER"
        }
    }

    private fun startTimer() {
        val mins = timerInput.text?.toString()?.trim()?.toIntOrNull()
        if (mins == null || mins !in 1..1440) {
            timerState.text = "Masukkan 1–1440 menit."
            return
        }
        timerEnd = System.currentTimeMillis() + mins * 60_000L
        Store.setStr(context, BreakAlarm.KEY_END, timerEnd.toString())
        BreakAlarm.schedule(context, timerEnd)
        timerValue.text = format(mins * 60_000L, true)
        timerState.text = alarmHint()
        timerButton.text = "MULAI ULANG"
        ensureTick()
    }

    private fun cancelTimer() {
        BreakAlarm.cancel(context)
        timerEnd = 0L
        Store.setStr(context, BreakAlarm.KEY_END, "0")
        val mins = timerInput.text?.toString()?.trim()?.toIntOrNull() ?: 15
        timerValue.text = format(mins.coerceIn(0, 1440) * 60_000L)
        timerState.text = "Timer dihentikan."
        timerButton.text = "MULAI TIMER"
    }

    private fun finishTimer() {
        timerEnd = 0L
        Store.setStr(context, BreakAlarm.KEY_END, "0")
        timerState.text = "WAKTU HABIS • ISTIRAHAT SEJENAK"
        timerButton.text = "MULAI LAGI"
        timerValue.text = format(0L)
    }

    private fun ensureTick() {
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    // ---------- 4. checklist pra-main ----------
    private fun buildChecklist(): View {
        val c = card("CHECKLIST PRA-MAIN", "Centang sebelum mulai agar sesi lancar.")
        checked.clear()
        for (s in Store.str(context, KEY_CHECK).split(",")) {
            val i = s.toIntOrNull()
            if (i != null && i in 0 until CHECK_COUNT) checked.add(i)
        }
        checkTexts.forEachIndexed { i, t ->
            val row = Ui.tv(context, "", 12f, Color.WHITE).apply {
                setPadding(dp(4), dp(9), dp(4), dp(9))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (!checked.remove(i)) checked.add(i)
                    saveChecks()
                    paintChecks()
                }
            }
            checkRows.add(row)
            c.put(row)
        }
        checkSummary = Ui.tv(context, "", 11f, Pal.SOFT, bold = true).apply { setPadding(0, dp(8), 0, dp(8)) }
        c.put(checkSummary)
        c.put(action("RESET CHECKLIST", false) { checked.clear(); saveChecks(); paintChecks() })
        paintChecks()
        return c
    }

    private fun saveChecks() {
        Store.setStr(context, KEY_CHECK, checked.sorted().joinToString(","))
    }

    private fun paintChecks() {
        checkRows.forEachIndexed { i, r ->
            val on = i in checked
            r.text = (if (on) "☑  " else "☐  ") + checkTexts[i]
            r.setTextColor(if (on) Pal.GREEN else Color.WHITE)
        }
        checkSummary.text = if (checked.size == CHECK_COUNT) "SIAP MAIN" else "${checked.size}/$CHECK_COUNT siap"
    }

    // ---------- 5. pemilih acak ----------
    private fun buildPicker(): View {
        val c = card("PEMILIH ACAK", "Bingung main apa atau siapa yang duluan? Serahkan ke acak.")
        pickResult = Ui.tv(context, "—", 20f, Color.WHITE, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(12))
        }
        c.put(pickResult)
        c.put(action("PILIH GAME ACAK DARI LIBRARY", true) { pickGame() })
        pickPlay = action("BUKA GAME INI", false) { launchPicked() }
        pickPlay.visibility = View.GONE
        c.put(pickPlay, 8)
        c.put(hrow(
            action("KOIN", false) { pickResult.text = if (Random.nextBoolean()) "ANGKA" else "GAMBAR"; hidePlay() },
            action("D6", false) { pickResult.text = "🎲 ${Random.nextInt(1, 7)}"; hidePlay() },
            action("D20", false) { pickResult.text = "🎲 ${Random.nextInt(1, 21)}"; hidePlay() }
        ), 8)
        return c
    }

    private fun hidePlay() {
        pickedPkg = null
        pickPlay.visibility = View.GONE
    }

    private fun pickGame() {
        val list = Store.games(context).toList()
        if (list.isEmpty()) {
            pickResult.text = "Library masih kosong"
            hidePlay()
            toast("Tambahkan game di tab SPACE terlebih dahulu")
            return
        }
        val pkg = list[Random.nextInt(list.size)]
        val pm = context.packageManager
        val name = try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
        pickedPkg = pkg
        pickResult.text = name
        pickPlay.visibility = View.VISIBLE
    }

    private fun launchPicked() {
        val pkg = pickedPkg ?: return
        val i = context.packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) {
            toast("Game tidak dapat dibuka")
            return
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(i)
        } catch (e: Exception) {
            toast("Gagal membuka game")
        }
    }

    // ---------- 6. kalkulator frame-time ----------
    private fun buildFrame(): View {
        val c = card("KALKULATOR FRAME-TIME", "Berapa milidetik yang tersedia untuk tiap frame pada FPS tertentu.")
        fpsInput = input("FPS", "60", true)
        fpsInput.addTextChangedListener(watcher { updateFrame() })
        c.put(fpsInput.also { it.minimumHeight = dp(44) })
        fpsResult = Ui.tv(context, "", 12f, Pal.SOFT, mono = true).apply { setPadding(0, dp(10), 0, 0) }
        c.put(fpsResult)
        return c
    }

    private fun updateFrame() {
        val fps = num(fpsInput)
        if (fps == null || fps <= 0.0 || fps > 1000.0) {
            fpsResult.text = "Masukkan FPS 1–1000."
            return
        }
        val sb = StringBuilder()
        sb.append(String.format(Locale.US, "%.0f FPS = %.2f ms per frame\n\nREFERENSI\n", fps, 1000.0 / fps))
        for (f in listOf(30, 60, 90, 120, 144)) {
            sb.append(String.format(Locale.US, "%3d FPS   %6.2f ms\n", f, 1000.0 / f))
        }
        fpsResult.text = sb.toString().trimEnd()
    }

    // ---------- 7. perencana baterai ----------
    private fun buildBattery(): View {
        val c = card("PERENCANA BATERAI", "Perkirakan lama main. Konsumsi per jam: catat % baterai sebelum dan sesudah satu sesi.")
        batNow = input("Baterai %", currentBattery(), true)
        batReserve = input("Sisa target %", "20", true)
        batDrain = input("Konsumsi %/jam", "20", true)
        c.put(hrow(batNow, batReserve, batDrain))
        batResult = Ui.tv(context, "", 13f, Color.WHITE, bold = true).apply { setPadding(0, dp(12), 0, 0) }
        c.put(action("HITUNG", true) { calcBattery() }, 10)
        c.put(batResult)
        return c
    }

    private fun currentBattery(): String {
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val v = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (v in 1..100) v.toString() else "80"
        } catch (e: Exception) {
            "80"
        }
    }

    private fun calcBattery() {
        val now = num(batNow)
        val res = num(batReserve)
        val drain = num(batDrain)
        if (now == null || res == null || drain == null || drain <= 0.0 || now < 1.0 || now > 100.0 || res < 0.0 || res > 99.0) {
            batResult.text = "Isi baterai 1–100, sisa target 0–99, dan konsumsi per jam lebih dari 0."
            return
        }
        if (now <= res) {
            batResult.text = "Baterai sudah berada di bawah sisa target."
            return
        }
        val mins = ((now - res) / drain * 60.0).toInt()
        batResult.text = "Perkiraan: ${mins / 60} jam ${mins % 60} menit bermain"
    }

    // ---------- 8. catatan ----------
    private fun buildNotes(): View {
        val c = card("CATATAN GAMING", "Simpan build, strategi, target, atau catatan sesi. Tersimpan otomatis saat halaman ditutup.")
        noteInput = EditText(context).apply {
            setText(Store.str(context, KEY_NOTES))
            hint = "Tulis catatan sesi..."
            setTextColor(Color.WHITE)
            setHintTextColor(Pal.DIM)
            textSize = 12f
            minLines = 4
            maxLines = 8
            gravity = Gravity.TOP or Gravity.START
            background = Ui.rr(context, Pal.BG, Pal.LINE, 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        c.put(noteInput)
        c.put(action("SIMPAN CATATAN", true) { saveNotes(true) }, 9)
        return c
    }

    private fun saveNotes(showToast: Boolean) {
        if (!::noteInput.isInitialized) return
        Store.setStr(context, KEY_NOTES, noteInput.text?.toString()?.take(8000).orEmpty())
        if (showToast) toast("Catatan tersimpan")
    }

    // ---------- siklus hidup (dipanggil dari MainActivity) ----------
    fun onHostResume() {
        syncTimerUi()
        if (watchRunning) ensureTick()
        renderDaily()
    }

    fun onHostPause() {
        handler.removeCallbacks(tick)
        saveNotes(false)
    }
}
