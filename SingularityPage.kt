package com.optimez.riff

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.concurrent.thread

/** V18 ROG DEVICE INTELLIGENCE: hardware dossier, quick system arsenal, & Ouroboros 3.0 advisor. */
class SingularityPage(private val context: Context, private val accent: Int) {
    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private val valueViews = LinkedHashMap<String, TextView>()
    private lateinit var status: TextView
    private lateinit var profile: TextView
    private lateinit var tips: LinearLayout
    private lateinit var actionNote: TextView
    val view: View

    private val tick = object : Runnable {
        override fun run() {
            if (!active) return
            refresh()
            handler.postDelayed(this, 4000L)
        }
    }

    init { view = build() }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false, mono: Boolean = false) = TextView(context).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
        if (mono) typeface = android.graphics.Typeface.MONOSPACE
    }
    private fun card(tilt: Boolean = false) = Ui.card(context, accent, tilt = tilt)

    private fun actionBtn(label: String, filled: Boolean, click: () -> Unit): TextView = TextView(context).apply {
        text = label; gravity = Gravity.CENTER; textSize = 10.5f
        typeface = android.graphics.Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
        setTextColor(Color.WHITE)
        background = Ui.chamfer(context, if (filled) accent else Pal.TILE, if (filled) accent else Pal.LINE, 10)
        setPadding(dp(10), dp(11), dp(10), dp(11))
        setOnClickListener { click() }
    }

    private fun build(): View {
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(26)) }
        body.addView(text("DEVICE INTELLIGENCE", 22f, Color.WHITE, true).apply { letterSpacing = 0.06f })
        body.addView(text("OUROBOROS 3.0 · ARSENAL HARDWARE & TELEMETRI NYATA", 10f, accent, true, mono = true).apply { setPadding(0, dp(3), 0, dp(14)) })

        val statusCard = card(tilt = true)
        val scIn = Ui.vbox(context, 15, 14, 15, 14)
        status = text("MEMINDAI PROFIL PERANGKAT…", 12.5f, Color.WHITE, true)
        profile = text("OUROBOROS 3.0 · ANALYZING", 10f, accent, true, mono = true)
        scIn.addView(status)
        scIn.addView(profile.apply { setPadding(0, dp(7), 0, 0) })
        statusCard.addView(scIn)
        body.addView(statusCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val hwCard = card()
        val hwIn = Ui.vbox(context, 15, 13, 15, 13)
        hwIn.addView(text("SPESIFIKASI & TELEMETRI LIVE", 10f, Pal.DIM, true, mono = true).apply { setPadding(0, 0, 0, dp(8)) })
        val keys = listOf(
            "MODEL" to "${Build.MANUFACTURER.uppercase(Locale.US)} ${Build.MODEL}",
            "SOC / HARDWARE" to "--",
            "CPU CORES / ABI" to "--",
            "LAYAR & HZ" to "--",
            "RAM" to "--",
            "BATERAI / ARUS" to "--",
            "SUHU & THERMAL" to "--",
            "PENYIMPANAN" to "--",
            "JARINGAN" to "--",
            "ANDROID / AKSES" to "--"
        )
        keys.forEach { (key, initial) ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(5), 0, dp(5)) }
            row.addView(text(key, 9.5f, Pal.DIM, true, mono = true), LinearLayout.LayoutParams(0, -2, 0.9f))
            val value = text(initial, 10.5f, Color.WHITE, true, mono = true).apply { gravity = Gravity.END }
            valueViews[key] = value
            row.addView(value, LinearLayout.LayoutParams(0, -2, 1.2f))
            hwIn.addView(row)
        }
        hwCard.addView(hwIn)
        body.addView(hwCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        // Quick Arsenal
        val arsenalCard = card()
        val arIn = Ui.vbox(context, 15, 13, 15, 13)
        arIn.addView(text("QUICK HARDWARE ARSENAL", 10f, Pal.DIM, true, mono = true).apply { setPadding(0, 0, 0, dp(8)) })
        actionNote = text("Kontrol langsung terverifikasi sistem (tanpa manipulasi palsu).", 10f, Pal.SOFT).apply { setPadding(0, 0, 0, dp(10)) }
        arIn.addView(actionNote)
        val r1 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        r1.addView(actionBtn("PINDAI CACHE", true) { scanCacheNow() }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(5) })
        r1.addView(actionBtn("TOGGLE ANIM 0x/1x", false) { toggleAnimNow() }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
        arIn.addView(r1, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        val r2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        r2.addView(actionBtn("SPEED-PROFILE APP", false) { compileNow() }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(5) })
        r2.addView(actionBtn("OPSI PENGEMBANG", false) { openDevOpts() }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
        arIn.addView(r2)
        arsenalCard.addView(arIn)
        body.addView(arsenalCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val recCard = card()
        val recIn = Ui.vbox(context, 15, 13, 15, 13)
        recIn.addView(text("REKOMENDASI PINTAR", 10f, Pal.DIM, true, mono = true).apply { setPadding(0, 0, 0, dp(8)) })
        tips = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        recIn.addView(tips)
        recCard.addView(recIn)
        body.addView(recCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val note = card()
        val nIn = Ui.vbox(context, 15, 13, 15, 13)
        nIn.addView(text("HYBRID SAFETY MODEL", 10f, accent, true, mono = true))
        nIn.addView(text("Telemetri perangkat bersifat baca-saja dan transparan. Shizuku hanya membuka fitur yang izin serta perintah shell-nya lolos verifikasi perangkat. Tidak ada overclock palsu atau bypass pelindung termal.", 10.5f, Pal.SOFT).apply { setPadding(0, dp(7), 0, 0) })
        note.addView(nIn)
        body.addView(note)
        return ScrollView(context).apply { isFillViewport = true; addView(body) }
    }

    private fun scanCacheNow() {
        actionNote.text = "Mengukur ukuran cache aplikasi..."
        thread {
            val sz = try { Junk.measure(context) } catch (_: Throwable) { null }
            val freed = try { Junk.cleanOwn(context) } catch (_: Throwable) { 0L }
            handler.post {
                actionNote.text = if (sz != null) {
                    "Cache terdeteksi: ${Fmt.bytes(sz.bytes)} (${if (sz.allApps) "semua app" else "app ini"}) · Dibersihkan lokal: ${Fmt.bytes(freed)}."
                } else "Tidak dapat membaca ukuran cache."
            }
        }
    }

    private fun toggleAnimNow() {
        if (!Sh.ready() && !Act.hasSecure(context)) {
            actionNote.text = "Butuh Shizuku atau izin WRITE_SECURE_SETTINGS."
            return
        }
        thread {
            val curOff = try {
                Act.animKeys.all { Settings.Global.getFloat(context.contentResolver, it, 1f) == 0f }
            } catch (_: Throwable) { false }
            val nextOff = !curOff
            val ok = Act.anim(context, nextOff)
            handler.post {
                actionNote.text = if (ok) {
                    Store.setBool(context, "opt", nextOff)
                    "Skala animasi sistem diubah ke ${if (nextOff) "0x (OFF)" else "1x (NORMAL)"}."
                } else "Sistem menolak perubahan skala animasi."
            }
        }
    }

    private fun compileNow() {
        if (!Sh.ready()) {
            actionNote.text = "Speed-profile compile membutuhkan Shizuku aktif."
            return
        }
        actionNote.text = "Menjalankan cmd package compile -m speed-profile -a..."
        thread {
            val r = Sh.run("cmd package compile -m speed-profile -a")
            handler.post {
                actionNote.text = if (r.first == 0) "Kompilasi speed-profile selesai!" else "Gagal: ${r.second.take(60)}"
            }
        }
    }

    private fun openDevOpts() {
        try {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            Toast.makeText(context, "Opsi Pengembang belum aktif di Pengaturan HP.", Toast.LENGTH_SHORT).show()
        }
    }

    fun start() { if (!active) { active = true; refresh(); handler.postDelayed(tick, 4000L) } }
    fun stop() { active = false; handler.removeCallbacks(tick) }

    private fun refresh() {
        val s = SingularityCore.sample(context)
        SingularityCore.record(context, s)
        status.text = "${s.deviceTier}  •  API ${s.androidApi}  •  ${if (s.shizukuAvailable) "SHIZUKU READY" else "STANDARD MODE"}"
        profile.text = "OUROBOROS 3.0  •  ${SingularityCore.ouroborosProfile(s)}"
        valueViews["SOC / HARDWARE"]?.text = s.socLabel
        valueViews["CPU CORES / ABI"]?.text = "${s.cpuCores} Cores · ${Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM"}"
        valueViews["LAYAR & HZ"]?.text = s.displayModesText
        valueViews["RAM"]?.text = if (s.ramUsedPercent != null && s.ramAvailableMb != null) "${s.ramUsedPercent}% (${Fmt.mb(s.ramAvailableMb)} bebas)" else "Unavailable"
        valueViews["BATERAI / ARUS"]?.text = buildString {
            append(s.batteryPercent?.let { "$it%" } ?: "--")
            if (s.batteryCurrentMa != null) append(" · ${s.batteryCurrentMa} mA")
        }
        valueViews["SUHU & THERMAL"]?.text = buildString {
            append(s.batteryTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--")
            if (s.thermalStatus != null) append(" · Status ${s.thermalStatus}")
        }
        valueViews["PENYIMPANAN"]?.text = if (s.storageFreeGb != null && s.storageTotalGb != null) {
            String.format(Locale.US, "%.1f / %.1f GB bebas", s.storageFreeGb, s.storageTotalGb)
        } else "Unavailable"
        valueViews["JARINGAN"]?.text = s.networkText
        valueViews["ANDROID / AKSES"]?.text = "API ${s.androidApi} / ${if (s.shizukuAvailable) "Shizuku" else "Standard"}"

        tips.removeAllViews()
        for (tip in SingularityCore.recommendations(s).take(5)) {
            val item = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
            val color = when (tip.severity) { 2 -> Pal.BAD; 1 -> Pal.AMBER; else -> accent }
            item.addView(text(tip.title, 12f, color, true))
            item.addView(text(tip.detail, 10f, Pal.SOFT).apply { setPadding(0, dp(2), 0, 0) })
            item.addView(text("▸ " + tip.action, 10f, Color.WHITE).apply { setPadding(0, dp(3), 0, 0) })
            tips.addView(item)
        }
    }
}
