package com.optimez.riff

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.os.Handler
import android.os.Looper
import java.util.Locale
import kotlin.concurrent.thread

/** V18 performance profiles reuse the app's existing, permission-aware profile application path. */
class PerformancePage(private val c: Context, private val accent: Int, private val apply: (Int) -> Unit) {
    val view: View
    private val selected = TextView(c)
    private val detail = TextView(c)
    private val cards = LinearLayout(c)
    private fun dp(v: Int) = Ui.dp(c, v)
    private fun label(s: String, size: Float = 12f, color: Int = Color.WHITE, bold: Boolean = false) = Ui.tv(c, s, size, color, bold)
    private fun card() = Ui.card(c).apply { setPadding(dp(15), dp(14), dp(15), dp(14)) }

    init {
        val root = Ui.vbox(c, 16, 12, 16, 28)
        root.addView(label("ROG PERFORMANCE ENGINE", 21f, Color.WHITE, true))
        root.addView(label("Pilih karakter performa untuk sesi bermain.", 12f, Pal.DIM).apply { setPadding(0, dp(3), 0, dp(12)) })
        val hero = card()
        hero.addView(label("PROFIL AKTIF", 10f, Pal.DIM, true))
        selected.textSize = 24f; selected.setTextColor(accent); selected.typeface = android.graphics.Typeface.DEFAULT_BOLD
        selected.setPadding(0, dp(8), 0, dp(4)); hero.addView(selected)
        detail.textSize = 11f; detail.setTextColor(Pal.SOFT); hero.addView(detail)
        root.addView(hero)
        root.addView(Ui.head(c, "PILIH MODE"))
        cards.orientation = LinearLayout.VERTICAL
        val modes = listOf(
            Triple("X-TREME", "Prioritas refresh rate dan respons sentuhan. Memerlukan izin sistem untuk menerapkan pengaturan perangkat.", 3),
            Triple("BALANCED", "Keseimbangan untuk bermain dan penggunaan harian.", 1),
            Triple("ENDURANCE", "Profil hemat untuk mengurangi beban perangkat.", 0),
            Triple("COOLING", "Profil konservatif: refresh rate dan sentuhan diturunkan. Ini bukan pendingin fisik.", 0)
        )
        modes.forEachIndexed { idx, mode ->
            val item = card()
            item.addView(label(mode.first, 14f, if (idx == 0) accent else Color.WHITE, true))
            item.addView(label(mode.second, 10f, Pal.DIM).apply { setPadding(0, dp(5), 0, dp(10)) })
            val btn = label("TERAPKAN MODE", 10f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = Ui.rr(c, if (idx == 0) accent else Color.rgb(48, 35, 43), accent, 10)
                setPadding(dp(10), dp(11), dp(10), dp(11))
                isClickable = true; isFocusable = true
                setOnClickListener { apply(mode.third); Store.setInt(c, "v18_engine_mode", idx); refresh() }
            }
            item.addView(btn)
            cards.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
        }
        root.addView(cards)
        root.addView(Ui.head(c, "GAME DNA • STATISTIK TERSIMPAN"))
        val dna = card()
        val sessions = Sess.list(c)
        val total = Rank.totalSecs(c)
        val hrs = total / 3600L
        val mins = (total % 3600L) / 60L
        dna.addView(label("${hrs}J ${mins}M", 27f, accent, true))
        dna.addView(label("TOTAL WAKTU BERMAIN TERCATAT", 9f, Pal.DIM, true))
        dna.addView(label("${sessions.size} sesi tersimpan • ${sessions.map { it.pkg }.distinct().size} game berbeda pada riwayat sesi", 11f, Pal.SOFT).apply { setPadding(0, dp(10), 0, 0) })
        val top = sessions.groupBy { it.name }.maxByOrNull { it.value.sumOf { row -> row.secs } }
        dna.addView(label("Game teratas di riwayat: ${top?.key ?: "Belum ada data"}", 11f, Color.WHITE).apply { setPadding(0, dp(6), 0, 0) })
        root.addView(dna)
        root.addView(label("Mode menyimpan pilihan aplikasi dan memakai mekanisme profil sistem yang sudah ada. Refresh rate/sentuhan hanya berubah jika Android dan izin perangkat mengizinkan.", 10f, Pal.DIM).apply { setPadding(dp(3), dp(12), dp(3), 0) })
        view = ScrollView(c).apply { isFillViewport = true; addView(root) }
        refresh()
    }

    fun refresh() {
        val profile = Store.int(c, "prof", 1).coerceIn(0, 3)
        val savedMode = Store.int(c, "v18_engine_mode", -1)
        val mode = if (savedMode in 0..3) savedMode else when (profile) { 3 -> 0; 1 -> 1; else -> 2 }
        selected.text = listOf("X-TREME", "BALANCED", "ENDURANCE", "COOLING")[mode]
        detail.text = "Profil sistem tersimpan: ${Prof.names[profile]} • Refresh target ${Act.hzLabel(Prof.hz[profile])}"
    }
}

/** TCP connection diagnostics; explicitly not ICMP or a game-server ping. */
class NetworkPage(private val c: Context, private val accent: Int) {
    val view: View
    private val result = TextView(c)
    private val status = TextView(c)
    private val runButton = TextView(c)
    private val handler = Handler(Looper.getMainLooper())
    private var busy = false
    private fun dp(v: Int) = Ui.dp(c, v)
    init {
        val root = Ui.vbox(c, 16, 12, 16, 28)
        root.addView(Ui.tv(c, "ROG NETWORK CENTER", 21f, Color.WHITE, true))
        root.addView(Ui.tv(c, "Uji kestabilan koneksi dari perangkat.", 12f, Pal.DIM).apply { setPadding(0, dp(3), 0, dp(12)) })
        val panel = Ui.card(c).apply { setPadding(dp(16), dp(16), dp(16), dp(16)) }
        panel.addView(Ui.tv(c, "TCP CONNECT • 1.1.1.1:53", 10f, Pal.DIM, true))
        result.text = "-- ms"; result.textSize = 32f; result.setTextColor(accent); result.typeface = android.graphics.Typeface.DEFAULT_BOLD
        result.setPadding(0, dp(12), 0, dp(4)); panel.addView(result)
        status.text = "Belum ada pengukuran."; status.textSize = 11f; status.setTextColor(Pal.SOFT); panel.addView(status)
        runButton.text = "JALANKAN 5 PENGUJIAN"; runButton.gravity = Gravity.CENTER; runButton.textSize = 11f; runButton.typeface = android.graphics.Typeface.DEFAULT_BOLD
        runButton.setTextColor(Color.WHITE); runButton.background = Ui.rr(c, accent, accent, 11); runButton.setPadding(dp(12), dp(13), dp(12), dp(13))
        runButton.isClickable = true; runButton.isFocusable = true; runButton.setOnClickListener { runTests() }
        panel.addView(runButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        root.addView(panel)
        val info = Ui.card(c).apply { setPadding(dp(15), dp(14), dp(15), dp(14)) }
        info.addView(Ui.tv(c, "CARA MEMBACA", 10f, Pal.DIM, true))
        info.addView(Ui.tv(c, "• Latensi adalah waktu membuka koneksi TCP ke resolver publik.\n• Ini bukan ping ICMP dan bukan ping server game.\n• Packet loss dihitung sebagai kegagalan koneksi pada lima percobaan.\n• Jitter adalah rentang nilai pengukuran yang berhasil, bukan jaminan kualitas jaringan game.", 11f, Pal.SOFT).apply { setPadding(0, dp(8), 0, 0) })
        root.addView(info, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        view = ScrollView(c).apply { isFillViewport = true; addView(root) }
    }
    private fun runTests() {
        if (busy) return
        busy = true; runButton.isEnabled = false; runButton.alpha = .55f
        status.text = "Mengukur koneksi…"; result.text = "…"
        thread {
            val values = ArrayList<Int>()
            var failed = 0
            repeat(5) {
                val v = Act.ping().toIntOrNull()
                if (v == null) failed++ else values.add(v)
                if (it < 4) Thread.sleep(250)
            }
            val sorted = values.sorted()
            val median = if (sorted.isEmpty()) null else sorted[sorted.size / 2]
            val jitter = if (sorted.size >= 2) sorted.last() - sorted.first() else null
            handler.post {
                result.text = median?.let { "$it ms" } ?: "OFFLINE"
                status.text = "Berhasil ${values.size}/5 • gagal $failed/5 • rentang/jitter ${jitter?.let { "$it ms" } ?: "--"}"
                runButton.isEnabled = true; runButton.alpha = 1f; busy = false
            }
        }
    }
}
