package com.optimez.riff

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

// Profil performa 4-tier ROG (HEMAT / SEIMBANG / PERFORMA / X-MODE).
object Prof {
    val names = listOf("HEMAT", "SEIMBANG", "PERFORMA", "X-MODE")
    val mode = intArrayOf(0, 1, 1, 2)
    val hz = intArrayOf(60, 0, 90, 120)
    val tp = intArrayOf(0, 1, 2, 2)
    val desc = listOf(
        "Eco Stealth: hemat baterai & suhu. 60 Hz, sentuhan normal, pembersihan ringan.",
        "Balanced: untuk harian. Refresh rate otomatis, sentuhan seimbang.",
        "Pro Gaming: untuk game berat. 90 Hz, sentuhan agresif, pembersihan seimbang.",
        "X-Mode Extreme: performa penuh. 120 Hz+, sentuhan agresif, pembersihan agresif."
    )

    private val ex = Executors.newSingleThreadExecutor()
    private var prevHz = 0
    private var prevTp = 0
    private var active = false

    fun forGame(c: Context, pkg: String): Int = Store.int(c, "gp_$pkg", -1)

    fun setForGame(c: Context, pkg: String, v: Int) { Store.setInt(c, "gp_$pkg", v) }

    @Synchronized
    fun begin(c: Context, i: Int) {
        if (!Sh.ready()) return
        val app = c.applicationContext
        if (!active) {
            prevHz = Store.int(app, "hz", 0)
            prevTp = Store.int(app, "tp", 0)
            active = true
        }
        val k = i.coerceIn(0, 3)
        ex.execute {
            try {
                Act.touch(app, tp[k])
                Act.hz(app, hz[k])
            } catch (_: Throwable) {}
        }
    }

    @Synchronized
    fun end(c: Context) {
        if (!active) return
        active = false
        val app = c.applicationContext
        val h = prevHz
        val t = prevTp
        ex.execute {
            try {
                Act.touch(app, t.coerceIn(0, 2))
                Act.hz(app, h.coerceAtLeast(0))
            } catch (_: Throwable) {}
        }
    }
}

// Laporan sesi bermain (16 terakhir): waktu, suhu puncak, baterai terpakai, rata-rata FPS.
object Sess {
    class Row(val ts: Long, val pkg: String, val name: String, val secs: Long, val bat: Int, val maxT: Float, val fps: Int)

    @Synchronized
    fun save(c: Context, pkg: String, name: String, secs: Long, bat: Int, maxT: Float, fps: Int) {
        if (secs < 20L) return
        val clean = name.replace('|', ' ').replace('\n', ' ')
        val line = System.currentTimeMillis().toString() + "|" + pkg + "|" + clean + "|" + secs + "|" +
            bat + "|" + String.format(Locale.US, "%.1f", maxT) + "|" + fps
        val old = Store.str(c, "sesslog").split("\n").filter { it.isNotBlank() }
        Store.setStr(c, "sesslog", (listOf(line) + old).take(16).joinToString("\n"))
        Store.setInt(c, "sess_cnt", Store.int(c, "sess_cnt", 0) + 1)
    }

    @Synchronized
    fun list(c: Context): List<Row> {
        val out = ArrayList<Row>()
        for (l in Store.str(c, "sesslog").split("\n")) {
            val p = l.split("|")
            if (p.size != 7) continue
            out.add(
                Row(
                    p[0].toLongOrNull() ?: 0L, p[1], p[2], p[3].toLongOrNull() ?: 0L,
                    p[4].toIntOrNull() ?: 0, p[5].toFloatOrNull() ?: 0f, p[6].toIntOrNull() ?: 0
                )
            )
        }
        return out
    }

    @Synchronized
    fun clear(c: Context) {
        Store.setStr(c, "sesslog", "")
    }
}

// Level, XP, streak, dan lencana ROG. Semua dihitung dari data nyata yang tersimpan.
object Rank {
    class Badge(val glyph: String, val title: String, val desc: String, val on: Boolean)

    private val titles = listOf("ROOKIE", "SCOUT", "RAIDER", "VETERAN", "ELITE", "CHAMPION", "LEGEND", "MYTHIC", "ROG IMMORTAL")
    private val df = SimpleDateFormat("yyyyMMdd", Locale.US)

    private class Entry(val day: String, val pkg: String, val secs: Long)

    private fun entries(c: Context): List<Entry> {
        val out = ArrayList<Entry>()
        for (l in Store.str(c, "playlog").split("\n")) {
            val p = l.split("|")
            if (p.size != 3) continue
            out.add(Entry(p[0], p[1], p[2].toLongOrNull() ?: 0L))
        }
        return out
    }

    fun totalSecs(c: Context): Long {
        val life = Store.str(c, "life_secs").toLongOrNull() ?: 0L
        return maxOf(life, entries(c).sumOf { it.secs })
    }

    fun xp(c: Context): Long =
        totalSecs(c) / 60L * 2L + Store.int(c, "opt_cnt", 0) * 20L + Store.int(c, "sess_cnt", 0) * 10L

    fun level(xp: Long): Int = (Math.floor(Math.sqrt(xp / 60.0)).toInt() + 1).coerceIn(1, 99)
    fun floorXp(l: Int): Long = 60L * (l - 1) * (l - 1)
    fun ceilXp(l: Int): Long = 60L * l * l
    fun title(l: Int): String = titles[((l - 1) / 3).coerceIn(0, titles.size - 1)]

    private fun dayTotals(c: Context): Map<String, Long> {
        val m = HashMap<String, Long>()
        for (e in entries(c)) m[e.day] = (m[e.day] ?: 0L) + e.secs
        return m
    }

    fun streak(c: Context): Int {
        val days = dayTotals(c)
        val cal = Calendar.getInstance()
        if ((days[df.format(cal.time)] ?: 0L) < 60L) cal.add(Calendar.DAY_OF_YEAR, -1)
        var s = 0
        while ((days[df.format(cal.time)] ?: 0L) >= 60L) {
            s++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return s
    }

    fun bestDay(c: Context): Long = dayTotals(c).values.maxOrNull() ?: 0L

    fun games(c: Context): List<Pair<String, Long>> {
        val m = HashMap<String, Long>()
        for (e in entries(c)) m[e.pkg] = (m[e.pkg] ?: 0L) + e.secs
        return m.entries.sortedByDescending { it.value }.map { Pair(it.key, it.value) }
    }

    fun badges(c: Context): List<Badge> {
        val sess = Store.int(c, "sess_cnt", 0)
        val opt = Store.int(c, "opt_cnt", 0)
        val st = streak(c)
        val lv = level(xp(c))
        val cool = Sess.list(c).any { it.secs >= 1200L && it.maxT in 1f..37.9f }
        return listOf(
            Badge("1", "PEMULA", "Selesaikan sesi game pertama", sess >= 1),
            Badge("5S", "X-RAIDER", "Selesaikan 5 sesi Game Space", sess >= 5),
            Badge("10", "TUNER", "Jalankan OPTIMIZE NOW 10 kali", opt >= 10),
            Badge("3H", "KONSISTEN", "Main 3 hari berturut-turut", st >= 3),
            Badge("7H", "BESI", "Main 7 hari berturut-turut", st >= 7),
            Badge("3J", "MARATON", "Main 3 jam dalam satu hari", bestDay(c) >= 10800L),
            Badge("5G", "PENJELAJAH", "Mainkan 5 game berbeda", games(c).size >= 5),
            Badge("AC", "ICE COOL", "Sesi 20 mnt dengan suhu < 38°C", cool),
            Badge("L5", "OUROBOROS", "Capai ROG Level 5", lv >= 5),
            Badge("L10", "CYBER GOD", "Capai ROG Level 10", lv >= 10)
        )
    }
}

// Halaman ARENA / SESI: kartu level 3D aurora, statistik, grafik batang 3D 7 hari, lencana hex 3D, dan log sesi.
class PlayerPage(private val c: Context, private val accent: Int) {
    private val body = Ui.vbox(c, 16, 8, 16, 28)
    val view: View = ScrollView(c).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }
    private val dfTime = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

    fun refresh() {
        body.removeAllViews()
        body.addView(Ui.tv(c, "ROG ARENA & SESI", 22f, Color.WHITE, bold = true, spacing = 0.08f))
        body.addView(Ui.tv(c, "Pangkat pemain, lencana metalik 3D, & statistik sesi", 11.5f, Pal.DIM).apply {
            setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 14))
        })

        val xp = Rank.xp(c)
        val lv = Rank.level(xp)
        val lo = Rank.floorXp(lv)
        val hi = Rank.ceilXp(lv)
        val frac = ((xp - lo).toFloat() / (hi - lo).toFloat()).coerceIn(0f, 1f)

        // Kartu level 3D + Aurora
        val hero = Rog3DCard(c, accent, cutDp = 16, tiltEnabled = true)
        hero.addView(Aurora(c, accent, Pal.CARD, 16), FrameLayout.LayoutParams(-1, -1))
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(Ui.dp(c, 16), Ui.dp(c, 18), Ui.dp(c, 16), Ui.dp(c, 18))
        }
        val ring = LevelRing(c, accent)
        ring.level = lv
        ring.frac = frac
        col.addView(ring, Ui.lp(Ui.dp(c, 176), Ui.dp(c, 176)))
        col.addView(Ui.tv(c, Rank.title(lv), 18f, Color.WHITE, bold = true, spacing = 0.25f).apply {
            gravity = Gravity.CENTER
            setPadding(0, Ui.dp(c, 6), 0, 0)
        })
        col.addView(Ui.tv(c, "$xp XP  ·  " + (hi - xp) + " XP ke level " + (lv + 1), 11f, Pal.SOFT, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, Ui.dp(c, 4), 0, 0)
        })
        hero.addView(col, FrameLayout.LayoutParams(-1, -2))
        body.addView(hero, Ui.lp(-1, -2))

        // Empat statistik dalam 2x2 grid
        val total = Rank.totalSecs(c)
        val st = Rank.streak(c)
        val row1 = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(statTile("TOTAL MAIN", if (total <= 0L) "0m" else Play.dur(total)), Ui.lp(0, -2, 1f).apply { rightMargin = Ui.dp(c, 5) })
        row1.addView(statTile("STREAK HARIAN", "$st hari"), Ui.lp(0, -2, 1f).apply { leftMargin = Ui.dp(c, 5) })
        body.addView(row1, Ui.lp(-1, -2).apply { topMargin = Ui.dp(c, 10) })

        val row2 = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(statTile("OPTIMASI", Store.int(c, "opt_cnt", 0).toString() + "x"), Ui.lp(0, -2, 1f).apply { rightMargin = Ui.dp(c, 5) })
        row2.addView(statTile("TOTAL SESI", Store.int(c, "sess_cnt", 0).toString() + "x"), Ui.lp(0, -2, 1f).apply { leftMargin = Ui.dp(c, 5) })
        body.addView(row2, Ui.lp(-1, -2).apply { topMargin = Ui.dp(c, 8) })

        // Grafik batang 3D 7 hari
        body.addView(Ui.head(c, "7 HARI TERAKHIR (3D)", accent))
        val wc = Ui.card(c, accent)
        val wcIn = Ui.vbox(c, 12, 14, 12, 10)
        val wb = WeekBars(c, accent)
        wb.set(Play.week(c), Play.dayLabels())
        wcIn.addView(wb, Ui.lp(-1, -2))
        wc.addView(wcIn)
        body.addView(wc, Ui.lp(-1, -2))

        // Lencana heksagon 3D
        val bs = Rank.badges(c)
        body.addView(Ui.head(c, "LENCANA ROG  " + bs.count { it.on } + " / " + bs.size, accent))
        val grid = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        bs.chunked(2).forEachIndexed { idx, pair ->
            val r = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
            r.addView(badgeTile(pair[0]), Ui.lp(0, -2, 1f).apply { rightMargin = Ui.dp(c, 5) })
            if (pair.size > 1) r.addView(badgeTile(pair[1]), Ui.lp(0, -2, 1f).apply { leftMargin = Ui.dp(c, 5) })
            else r.addView(View(c), Ui.lp(0, 1, 1f).apply { leftMargin = Ui.dp(c, 5) })
            grid.addView(r, Ui.lp(-1, -2).apply { if (idx > 0) topMargin = Ui.dp(c, 8) })
        }
        body.addView(grid, Ui.lp(-1, -2))

        // Game teratas
        val tg = Rank.games(c).take(5)
        if (tg.isNotEmpty()) {
            body.addView(Ui.head(c, "GAME TERATAS", accent))
            val gc = Ui.card(c, accent)
            val gcIn = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            val mx = (tg[0].second).coerceAtLeast(1L).toFloat()
            tg.forEachIndexed { i, g ->
                val r = Ui.vbox(c, 16, 12, 16, 12)
                val line = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
                line.addView(Ui.tv(c, labelOf(g.first), 13f, Color.WHITE, bold = true).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, Ui.lp(0, -2, 1f))
                line.addView(Ui.tv(c, Play.dur(g.second), 11f, Pal.SOFT, mono = true))
                r.addView(line, Ui.lp(-1, -2))
                val m = Meter(c)
                m.color = accent
                m.frac = g.second / mx
                r.addView(m, Ui.lp(-1, Ui.dp(c, 6)).apply { topMargin = Ui.dp(c, 8) })
                gcIn.addView(r, Ui.lp(-1, -2))
                if (i < tg.size - 1) gcIn.addView(View(c).apply { setBackgroundColor(Pal.LINE) }, Ui.lp(-1, 1))
            }
            gc.addView(gcIn)
            body.addView(gc, Ui.lp(-1, -2))
        }

        // Log sesi lengkap
        val sessList = Sess.list(c)
        body.addView(Ui.head(c, "LOG SESI BERMAIN (${sessList.size})", accent))
        val sc = Ui.card(c, accent)
        val scIn = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        if (sessList.isEmpty()) {
            scIn.addView(Ui.tv(c, "Belum ada sesi tercatat. Buka game melalui Game Space untuk merekam durasi, suhu puncak, dan FPS.", 11f, Pal.DIM).apply {
                setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14))
            })
        } else {
            sessList.forEachIndexed { i, s ->
                val r = Ui.vbox(c, 16, 11, 16, 11)
                val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
                top.addView(Ui.tv(c, s.name, 13f, Color.WHITE, bold = true).apply {
                    maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                }, Ui.lp(0, -2, 1f))
                if (s.ts > 0L) top.addView(Ui.tv(c, dfTime.format(java.util.Date(s.ts)), 9.5f, Pal.DIM, mono = true))
                r.addView(top)
                val parts = ArrayList<String>()
                parts.add(Play.dur(s.secs))
                if (s.maxT > 0f) parts.add(String.format(Locale.US, "puncak %.1f°C", s.maxT))
                if (s.bat > 0) parts.add("baterai -" + s.bat + "%")
                if (s.fps > 0) parts.add("rata " + s.fps + " fps")
                r.addView(Ui.tv(c, parts.joinToString("  ·  "), 10f, Pal.SOFT, mono = true).apply { setPadding(0, Ui.dp(c, 3), 0, 0) })
                scIn.addView(r, Ui.lp(-1, -2))
                if (i < sessList.size - 1) scIn.addView(View(c).apply { setBackgroundColor(Pal.LINE) }, Ui.lp(-1, 1))
            }
            val clr = Ui.tv(c, "BERSIHKAN LOG SESI", 10f, accent, bold = true, mono = true, spacing = 0.1f).apply {
                gravity = Gravity.CENTER
                setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 12))
                setOnClickListener {
                    Sess.clear(c)
                    refresh()
                }
            }
            scIn.addView(View(c).apply { setBackgroundColor(Pal.LINE) }, Ui.lp(-1, 1))
            scIn.addView(clr, Ui.lp(-1, -2))
        }
        sc.addView(scIn)
        body.addView(sc, Ui.lp(-1, -2))
    }

    private fun statTile(label: String, value: String): View {
        val card = Ui.card(c, accent, tilt = true)
        val t = Ui.vbox(c, 13, 12, 13, 12)
        t.addView(Ui.tv(c, label, 9f, Pal.DIM, bold = true, mono = true, spacing = 0.12f))
        t.addView(Ui.tv(c, value, 18f, Color.WHITE, bold = true).apply { setPadding(0, Ui.dp(c, 4), 0, 0) })
        card.addView(t)
        return card
    }

    private fun badgeTile(b: Rank.Badge): View {
        val t = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10))
            background = Ui.chamfer(
                c,
                if (b.on) Pal.alpha(accent, 42) else Pal.CARD,
                if (b.on) accent else Pal.LINE,
                10
            )
        }
        t.addView(BadgeView(c, accent, b.glyph, b.on))
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(c, 10), 0, 0, 0)
        }
        col.addView(Ui.tv(c, b.title, 10.5f, if (b.on) Color.WHITE else Pal.DIM, bold = true, mono = true))
        col.addView(Ui.tv(c, b.desc, 9f, Pal.DIM).apply { setPadding(0, Ui.dp(c, 2), 0, 0) })
        t.addView(col, Ui.lp(0, -2, 1f))
        return t
    }

    @Suppress("DEPRECATION")
    private fun labelOf(pkg: String): String = try {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Throwable) { pkg }
}
