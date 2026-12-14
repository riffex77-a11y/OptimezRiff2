package com.optimez.riff

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private var BG = Pal.BG
    private var CARD = Pal.CARD
    private var TILE = Pal.TILE
    private var LINE = Pal.LINE
    private var RED = Pal.accent(0)
    private val DIM = Pal.DIM
    private val SOFT = Pal.SOFT
    private val GREEN = Pal.GREEN
    private val AMBER = Pal.AMBER

    // backdrop & header
    private lateinit var backdrop: RogCyberBackdrop
    private lateinit var pillDot: View
    private lateinit var pillTv: TextView

    // penyetelan
    private lateinit var profChips: Chips
    private lateinit var profDescTv: TextView
    private lateinit var touchChips: Chips
    private lateinit var hzChips: Chips
    private lateinit var toolTv: TextView
    private lateinit var histTv: TextView

    // game page
    private lateinit var hzNowTv: TextView
    private var pendingLaunch: String? = null
    private lateinit var gsBox: View
    private lateinit var gsHead: View
    private val tileSyncs = ArrayList<() -> Unit>()

    private class Opt(val icon: String, val name: String, val key: String, val def: Boolean)
    private val profNames = Prof.names
    private val profMode = Prof.mode
    private val profHz = Prof.hz
    private val profTp = Prof.tp
    private val profDesc = Prof.desc
    private lateinit var permOverlay: TextView
    private lateinit var permUsage: TextView
    private lateinit var permShizuku: TextView
    private lateinit var countTv: TextView
    private lateinit var listHolder: LinearLayout

    // izin & status
    private lateinit var permBanner: LinearLayout
    private lateinit var bannerTv: TextView
    private lateinit var bannerStepsTv: TextView
    private lateinit var onboard: View
    private lateinit var obOverlaySt: TextView
    private lateinit var obUsageSt: TextView
    private lateinit var obNotifSt: TextView
    private lateinit var obBattSt: TextView
    private lateinit var obShSt: TextView
    private lateinit var obFinish: TextView
    private lateinit var gsStatusTv: TextView
    private lateinit var gsStatusSub: TextView
    private lateinit var gsActBtn: TextView
    private lateinit var gsAutoSw: Switch
    private lateinit var permNotif: TextView
    private lateinit var permBatt: TextView
    private lateinit var permHead: View
    private lateinit var permCard: View
    private lateinit var obHead: View
    private lateinit var obCard: View
    private lateinit var obAllOk: TextView
    private val permBoxes = HashMap<String, View>()
    private val obBoxes = HashMap<String, View>()
    private var obSkipped = false
    private var bannerKey = ""

    // layar utama Game Space
    private lateinit var gsPillDot: View
    private lateinit var gsPillTv: TextView
    private lateinit var carousel: GameCarousel
    private lateinit var carDots: CarouselDots
    private lateinit var carName: TextView
    private lateinit var carSub: TextView
    private lateinit var carCount: TextView
    private lateinit var carEmpty: TextView
    private lateinit var carBody: View
    private lateinit var optBtn: OptimizeButton
    private lateinit var snake: SnakeOrb
    private lateinit var scoreTitle: TextView
    private lateinit var scoreSub: TextView
    private lateinit var scoreFactors: TextView
    private var scoreBase = -1
    private var scoreNow = -1
    private lateinit var optStatus: TextView
    private val stepRows = ArrayList<FeatureRow>()
    private lateinit var tFps: InfoTile
    private lateinit var tTemp: InfoTile
    private lateinit var tRam: InfoTile
    private lateinit var tDisk: InfoTile
    private var allApps: List<AppItem> = emptyList()
    private val iconMap = HashMap<String, Drawable?>()
    private var curPkg: String? = null
    private var curName = ""
    private var carTotal = 0
    private var optimizing = false
    private var fpsBusy = false
    private var curTab = 0
    private lateinit var gameSearch: EditText
    private lateinit var favoriteFilter: TextView
    private var favoritesOnly = false

    // halaman lain
    private var amoled = false
    private lateinit var monitor: MonitorPage
    private lateinit var player: PlayerPage
    private lateinit var singularity: SingularityPage
    private lateinit var gamingTools: GameToolsPage
    private val gpViews = ArrayList<TextView>()
    private lateinit var gpDescTv: TextView
    private val settingsIdx = 5

    private lateinit var motionSw: Switch
    private val pages = ArrayList<View>()
    private val tabIcons = ArrayList<TextView>()
    private val tabLabels = ArrayList<TextView>()
    private val tabBars = ArrayList<View>()
    private val selGames = HashSet<String>()

    private var compiling = false
    private var pendingAct: (() -> Unit)? = null
    private val perm = "android.permission.WRITE_SECURE_SETTINGS"
    private val handler = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 4000)
        }
    }

    private val permTick = object : Runnable {
        override fun run() {
            refreshPerms()
            handler.postDelayed(this, 2000)
        }
    }

    private val homeTick = object : Runnable {
        override fun run() {
            refreshHome()
            handler.postDelayed(this, 2000)
        }
    }

    private val optReset = Runnable {
        if (!optimizing && ::optBtn.isInitialized) {
            optBtn.state = OptimizeButton.IDLE
            if (::snake.isInitialized) { snake.state = SnakeOrb.IDLE; snake.target = 0f }
            optBtn.text = "OPTIMIZE NOW"
            optBtn.target = 0f
            optStatus.text = optIdleText()
        }
    }

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        runOnUiThread {
            if (result == PackageManager.PERMISSION_GRANTED) {
                val a = pendingAct
                pendingAct = null
                a?.invoke()
            } else toast("Izin Shizuku ditolak.")
        }
    }

    // ================= Helpers UI =================
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rr(fill: Int, stroke: Int, r: Int): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(r).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun ch(fill: Int, stroke: Int, cutDp: Int = 10) = Ui.chamfer(this, fill, stroke, cutDp)

    private fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

    private fun tv(t: String, size: Float, color: Int, bold: Boolean = false, mono: Boolean = false, spacing: Float = 0f) =
        TextView(this).apply {
            text = t; textSize = size; setTextColor(color); letterSpacing = spacing
            if (bold) typeface = Typeface.DEFAULT_BOLD
            if (mono) typeface = Typeface.MONOSPACE
        }

    private fun vbox(l: Int, t: Int, r: Int, b: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(l), dp(t), dp(r), dp(b))
    }

    // Kartu 3D ROG dengan slot konten vertikal terpadu
    private fun card(tilt: Boolean = false): LinearLayout {
        val wrapper = Ui.card(this, RED, tilt = tilt)
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        wrapper.addView(inner, FrameLayout.LayoutParams(-1, -2))
        return inner
    }

    private fun cardView(inner: LinearLayout): View = inner.parent as View

    private fun divider() = View(this).apply { setBackgroundColor(LINE) }

    private fun sectionHead(t: String) = Ui.head(this, t, RED)

    private fun collapsible(title: String, key: String, defOpen: Boolean, content: View): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(20), dp(4), dp(8))
        }
        val arrow = tv("", 12f, RED, bold = true)
        head.addView(View(this).apply { background = rr(RED, 0, 2) }, lp(dp(3), dp(11)).apply { rightMargin = dp(8) })
        head.addView(tv(title, 10f, DIM, bold = true, mono = true, spacing = 0.16f), lp(0, -2, 1f))
        head.addView(arrow)
        var open = Store.bool(this, key, defOpen)
        fun render() {
            content.visibility = if (open) View.VISIBLE else View.GONE
            arrow.text = if (open) "▾" else "▸"
        }
        head.setOnClickListener {
            open = !open
            Store.setBool(this, key, open)
            render()
        }
        render()
        box.addView(head, lp(-1, -2))
        box.addView(content, lp(-1, -2))
        return box
    }

    private fun fx(v: View) {
        v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
        }.start()
    }

    private fun btn(t: String, filled: Boolean, click: () -> Unit): TextView = TextView(this).apply {
        text = t; textSize = 11.5f; letterSpacing = 0.12f; gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        background = if (filled) ch(RED, Pal.mix(RED, Color.WHITE, 0.3f), 10) else ch(TILE, LINE, 10)
        setOnClickListener { fx(it); click() }
    }

    private fun styledSwitch() = Switch(this).apply {
        thumbTintList = ColorStateList.valueOf(Color.WHITE)
        trackTintList = ColorStateList.valueOf(RED)
    }

    private fun iconBox(t: String) = TextView(this).apply {
        text = t; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        background = ch(TILE, LINE, 8)
    }

    private fun switchRow(icon: String, title: String, sub: String, s: Switch): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        r.addView(iconBox(icon), lp(dp(38), dp(38)))
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        col.addView(tv(title, 13.5f, Color.WHITE, bold = true))
        col.addView(tv(sub, 10.5f, DIM))
        r.addView(col, lp(0, -2, 1f))
        r.addView(s)
        return r
    }

    private fun pageHeader(title: String, sub: String): LinearLayout {
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(tv(title, 22f, Color.WHITE, bold = true, spacing = 0.08f))
        c.addView(tv(sub, 11.5f, DIM).apply { setPadding(0, dp(2), 0, dp(14)) })
        return c
    }

    private fun toast(t: String) = runOnUiThread { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

    inner class Chips(labels: List<String>, sel: Int, private val onPick: (Int) -> Unit) {
        val row = LinearLayout(this@MainActivity)
        private val items = ArrayList<TextView>()

        init {
            row.orientation = LinearLayout.HORIZONTAL
            labels.forEachIndexed { i, l ->
                val t = tv(l, 10f, DIM, bold = true, mono = true)
                t.gravity = Gravity.CENTER
                t.setPadding(0, dp(11), 0, dp(11))
                t.setOnClickListener { fx(it); onPick(i) }
                row.addView(t, lp(0, -2, 1f).apply { if (i > 0) leftMargin = dp(6) })
                items.add(t)
            }
            set(sel)
        }

        fun set(i: Int) {
            items.forEachIndexed { k, t ->
                t.background = if (k == i) ch(RED, Pal.mix(RED, Color.WHITE, 0.25f), 9) else ch(TILE, LINE, 9)
                t.setTextColor(if (k == i) Color.WHITE else DIM)
            }
        }
    }

    // ================= onCreate =================
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Shizuku.addRequestPermissionResultListener(permListener)
        RED = Pal.accent(Store.int(this, "accent", 0))
        amoled = Store.bool(this, "amoled", false)
        Pal.init(amoled)
        BG = Pal.BG; CARD = Pal.CARD; TILE = Pal.TILE; LINE = Pal.LINE
        window.statusBarColor = BG
        window.navigationBarColor = BG
        selGames.addAll(Store.games(this))

        val shell = FrameLayout(this)
        backdrop = RogCyberBackdrop(this, RED).apply {
            animated = Store.bool(this@MainActivity, "motion", true)
        }
        shell.addView(backdrop, FrameLayout.LayoutParams(-1, -1))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
        }

        // ----- Top bar -----
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(8))
        }
        top.addView(ImageView(this).apply { setImageResource(R.drawable.ic_logo) }, lp(dp(36), dp(36)))
        val tcol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        tcol.addView(tv("RIFFEX7 // ROG", 16f, Color.WHITE, bold = true, spacing = 0.14f))
        tcol.addView(tv("EXTREME EDITION V18", 9f, RED, bold = true, mono = true, spacing = 0.2f))
        top.addView(tcol, lp(0, -2, 1f))
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ch(CARD, LINE, 10)
            setPadding(dp(10), dp(6), dp(12), dp(6))
            setOnClickListener { openShizuku() }
        }
        pillDot = View(this).apply { background = rr(GREEN, 0, 5) }
        pill.addView(pillDot, lp(dp(8), dp(8)).apply { rightMargin = dp(7) })
        pillTv = tv("SHIZUKU", 9.5f, Color.WHITE, bold = true, mono = true)
        pill.addView(pillTv)
        top.addView(pill)
        root.addView(top, lp(-1, -2))

        // ----- Banner izin dicabut -----
        permBanner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ch(Color.parseColor("#33FFA93B"), AMBER, 10)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            visibility = View.GONE
        }
        bannerTv = tv("", 12f, Color.WHITE, bold = true)
        bannerStepsTv = tv("", 10f, SOFT).apply { setPadding(0, dp(4), 0, dp(8)) }
        permBanner.addView(bannerTv)
        permBanner.addView(bannerStepsTv)
        permBanner.addView(btn("PULIHKAN IZIN", true) { fixFirst(GS.required(this)) }, lp(-1, dp(38)))
        root.addView(permBanner, lp(-1, -2).apply { setMargins(dp(16), 0, dp(16), dp(6)) })

        // ----- Pages -----
        val content = FrameLayout(this)
        pages.add(buildGamePage())
        monitor = MonitorPage(this, RED)
        pages.add(monitor.view)
        player = PlayerPage(this, RED)
        pages.add(player.view)
        gamingTools = GameToolsPage(this, RED)
        pages.add(gamingTools.view)
        singularity = SingularityPage(this, RED)
        pages.add(singularity.view)
        pages.add(buildSettingsPage())
        pages.forEach { content.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        root.addView(content, lp(-1, 0, 1f))

        // ----- Nav bawah ROG -----
        root.addView(divider(), lp(-1, dp(1)))
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Pal.alpha(BG, 240))
        }
        val navs = listOf("▣" to "SPACE", "↗" to "MONITOR", "★" to "ARENA", "⌁" to "TOOLS", "✧" to "DEVICE", "⚙" to "SETELAN")
        navs.forEachIndexed { i, n ->
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            col.setPadding(0, 0, 0, dp(7))
            val ind = View(this)
            val ic = tv(n.first, 17f, DIM, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(7), 0, 0) }
            val t = tv(n.second, 8.5f, DIM, bold = true, mono = true, spacing = 0.11f).apply { gravity = Gravity.CENTER }
            col.addView(ind, lp(dp(30), dp(3)))
            col.addView(ic, lp(-1, -2))
            col.addView(t, lp(-1, -2))
            col.setOnClickListener { selectTab(i) }
            bar.addView(col, lp(0, -2, 1f))
            tabIcons.add(ic); tabLabels.add(t); tabBars.add(ind)
        }
        root.addView(bar, lp(-1, -2))
        shell.addView(root, FrameLayout.LayoutParams(-1, -1))

        if (!GS.setupDone(this) && GS.enabled(this) && GS.required(this).isEmpty()) Store.setBool(this, "gs_setup", true)
        val frame = FrameLayout(this)
        frame.addView(shell, FrameLayout.LayoutParams(-1, -1))
        onboard = buildOnboarding()
        frame.addView(onboard, FrameLayout.LayoutParams(-1, -1))
        onboard.visibility = if (GS.setupDone(this)) View.GONE else View.VISIBLE
        if (!SplashState.shown) {
            SplashState.shown = true
            showSplash(frame)
        }
        setContentView(frame)
        selectTab(0)
        renderHist()
        loadGames()
    }

    private fun selectTab(i: Int) {
        curTab = i
        handler.removeCallbacks(homeTick)
        if (i == 0) handler.post(homeTick)
        pages.forEachIndexed { k, p ->
            if (k == i) {
                p.visibility = View.VISIBLE
                if (Store.bool(this, "motion", true)) {
                    p.alpha = 0f
                    p.translationY = dp(8).toFloat()
                    p.animate().alpha(1f).translationY(0f).setDuration(190).start()
                    if (i == 0) ((p as? ViewGroup)?.getChildAt(0) as? ViewGroup)?.let { Fx.cascade(it) }
                }
            } else p.visibility = View.GONE
        }
        tabLabels.forEachIndexed { k, t -> t.setTextColor(if (k == i) Color.WHITE else DIM) }
        tabIcons.forEachIndexed { k, t -> t.setTextColor(if (k == i) RED else DIM) }
        tabBars.forEachIndexed { k, b -> b.background = if (k == i) rr(RED, 0, 2) else null }
        if (i == 0) refreshPerms()
        if (::monitor.isInitialized) { if (i == 1) monitor.start() else monitor.stop() }
        if (i == 2 && ::player.isInitialized) player.refresh()
        if (::singularity.isInitialized) { if (i == 4) singularity.start() else singularity.stop() }
        if (i == settingsIdx && ::motionSw.isInitialized) motionSw.isChecked = Store.bool(this, "motion", true)
    }

    // ================= PAGE: GAME SPACE =================
    private fun buildGamePage(): View {
        val body = vbox(16, 6, 16, 26)
        body.addView(buildGsHeader(), lp(-1, -2))
        body.addView(buildHero(), lp(-1, -2))
        body.addView(buildOptimizeCard(), lp(-1, -2).apply { topMargin = dp(14) })
        body.addView(sectionHead("TELEMETRI LANGSUNG"))
        body.addView(buildInfoGrid(), lp(-1, -2))
        gsHead = sectionHead("STATUS GAME SPACE")
        body.addView(gsHead)

        val main = card()
        main.setPadding(dp(16), dp(14), dp(16), dp(14))
        gsStatusTv = tv("", 14f, Color.WHITE, bold = true, spacing = 0.06f)
        gsStatusSub = tv("", 11f, DIM).apply { setPadding(0, dp(4), 0, 0) }
        gsActBtn = btn("AKTIFKAN KEMBALI", true) { gsAct() }
        main.addView(gsStatusTv)
        main.addView(gsStatusSub)
        main.addView(gsActBtn, lp(-1, dp(42)).apply { topMargin = dp(12) })
        val mainView = cardView(main)
        body.addView(mainView, lp(-1, -2))
        gsBox = mainView

        // ----- Izin -----
        permHead = sectionHead("IZIN YANG DIBUTUHKAN")
        body.addView(permHead)
        val pc = card()
        permOverlay = tv("", 11f, DIM, mono = true)
        permUsage = tv("", 11f, DIM, mono = true)
        permShizuku = tv("", 11f, DIM, mono = true)
        permNotif = tv("", 11f, DIM, mono = true)
        permBatt = tv("", 11f, DIM, mono = true)
        fun permRow(key: String, name: String, status: TextView, action: String?, click: () -> Unit): LinearLayout {
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(dp(14), dp(10), dp(10), dp(10))
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(tv(name, 13f, Color.WHITE, bold = true))
            col.addView(status)
            r.addView(col, lp(0, -2, 1f))
            if (action != null) r.addView(btn(action, true) { click() }, lp(dp(96), dp(36)))
            val box = LinearLayout(this)
            box.orientation = LinearLayout.VERTICAL
            box.addView(r)
            box.addView(divider(), lp(-1, dp(1)))
            permBoxes[key] = box
            return box
        }
        pc.addView(permRow("overlay", "Tampil di atas app lain", permOverlay, "IZINKAN") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        pc.addView(permRow("usage", "Deteksi game (Akses penggunaan)", permUsage, "IZINKAN") { grantUsage() })
        pc.addView(permRow("notif", "Notifikasi", permNotif, "IZINKAN") { askNotif() })
        pc.addView(permRow("batt", "Tanpa batasan baterai", permBatt, "ATUR") { askBattery() })
        pc.addView(permRow("shizuku", "Shizuku", permShizuku, "BUKA") { openShizuku() })
        val pcView = cardView(pc)
        body.addView(pcView, lp(-1, -2))
        permCard = pcView

        // ----- Opsi saat bermain -----
        val oc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val opts = listOf(
            Opt("↯", "AUTO-BOOST", "g_auto", true), Opt("▤", "BLOK POPUP", "g_heads", true),
            Opt("⊖", "JANGAN GANGGU", "g_dnd", false), Opt("☎", "BLOK PANGGILAN", "g_calls", false),
            Opt("◉", "LAYAR NYALA", "g_awake", false), Opt("▥", "HUD", "g_hud", false),
            Opt("✛", "CROSSHAIR", "cross", false), Opt("▶", "OPTIMASI SAAT PLAY", "pre_opt", false),
            Opt("♨", "PELINDUNG SUHU", "g_guard", true), Opt("▣", "KUNCI GESTUR", "g_gest", false)
        )
        opts.chunked(2).forEachIndexed { idx, pair ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            r.addView(toggleTile(pair[0]), lp(0, -2, 1f).apply { rightMargin = dp(5) })
            if (pair.size > 1) r.addView(toggleTile(pair[1]), lp(0, -2, 1f).apply { leftMargin = dp(5) })
            else r.addView(View(this), lp(0, -2, 1f).apply { leftMargin = dp(5) })
            oc.addView(r, lp(-1, -2).apply { if (idx > 0) topMargin = dp(8) })
        }
        body.addView(collapsible("OPSI SAAT BERMAIN", "sec_opts", true, oc), lp(-1, -2))
        body.addView(collapsible("LANJUTAN & KALIBRASI", "sec_adv", false, buildAdvCard()), lp(-1, -2))

        // ----- Game saya -----
        val gameBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        countTv = tv("", 11f, DIM, mono = true).apply { setPadding(dp(4), 0, 0, dp(8)) }
        gameBox.addView(countTv)
        val addRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        addRow.addView(btn("+ TAMBAH GAME", true) { pickGameSystem() }, lp(0, dp(44), 1.3f).apply { rightMargin = dp(4) })
        addRow.addView(btn("DETEKSI OTOMATIS", false) { detectGames() }, lp(0, dp(44), 1f).apply { leftMargin = dp(4) })
        gameBox.addView(addRow, lp(-1, -2).apply { bottomMargin = dp(10) })
        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        gameSearch = EditText(this).apply {
            setSingleLine(true)
            textSize = 12f
            setTextColor(Color.WHITE)
            setHintTextColor(DIM)
            hint = "Cari game..."
            background = ch(TILE, LINE, 10)
            setPadding(dp(12), 0, dp(12), 0)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderGameList() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        filterRow.addView(gameSearch, lp(0, dp(44), 1f).apply { rightMargin = dp(6) })
        favoriteFilter = tv("★ FAVORIT", 10f, DIM, bold = true, mono = true).apply {
            gravity = Gravity.CENTER
            background = ch(TILE, LINE, 10)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener {
                favoritesOnly = !favoritesOnly
                setTextColor(if (favoritesOnly) RED else DIM)
                renderGameList()
            }
        }
        filterRow.addView(favoriteFilter, lp(-2, dp(44)))
        gameBox.addView(filterRow, lp(-1, -2).apply { bottomMargin = dp(8) })
        listHolder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listHolder.addView(tv("Memuat daftar game...", 12f, DIM).apply { setPadding(dp(4), dp(8), 0, 0) })
        gameBox.addView(listHolder, lp(-1, -2))
        body.addView(collapsible("GAME SAYA", "sec_games", true, gameBox), lp(-1, -2))

        val hp = card()
        histTv = tv("", 11f, SOFT, mono = true).apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }
        hp.addView(histTv)
        body.addView(collapsible("RIWAYAT AKTIVITAS", "sec_hist", false, cardView(hp)), lp(-1, -2))

        return ScrollView(this).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }
    }

    private fun toggleTile(o: Opt): View {
        val t = LinearLayout(this)
        t.orientation = LinearLayout.HORIZONTAL
        t.gravity = Gravity.CENTER_VERTICAL
        t.setPadding(dp(12), dp(13), dp(10), dp(13))
        val ic = tv(o.icon, 15f, DIM, bold = true)
        val nm = tv(o.name, 10f, DIM, bold = true, mono = true, spacing = 0.05f)
        nm.maxLines = 1
        nm.ellipsize = TextUtils.TruncateAt.END
        nm.setPadding(dp(8), 0, 0, 0)
        t.addView(ic, lp(dp(20), -2))
        t.addView(nm, lp(0, -2, 1f))
        val onFill = Color.argb(56, Color.red(RED), Color.green(RED), Color.blue(RED))
        fun paint() {
            val on = Store.bool(this, o.key, o.def)
            t.background = if (on) ch(onFill, RED, 10) else ch(TILE, LINE, 10)
            ic.setTextColor(if (on) RED else DIM)
            nm.setTextColor(if (on) Color.WHITE else DIM)
        }
        t.setOnClickListener {
            fx(it)
            Store.setBool(this, o.key, !Store.bool(this, o.key, o.def))
            paint()
        }
        tileSyncs.add { paint() }
        paint()
        return t
    }

    private fun applyProfile(i: Int) {
        Store.setInt(this, "prof", i)
        Store.setInt(this, "mode", profMode[i])
        Store.setInt(this, "hz", profHz[i])
        Store.setInt(this, "tp", profTp[i])
        profChips.set(i)
        profDescTv.text = profDesc[i]
        hzChips.set(Act.hzList.indexOf(profHz[i]).coerceAtLeast(0))
        touchChips.set(profTp[i])
        if (!Sh.ready() && !Act.hasSecure(this)) {
            toast("Profil " + profNames[i] + " disimpan. Aktifkan Shizuku agar langsung diterapkan.")
            return
        }
        thread {
            val a = Act.touch(this, profTp[i])
            val b = if (Sh.ready()) Act.hz(this, profHz[i]) else true
            Store.log(this, "PROFIL " + profNames[i])
            runOnUiThread {
                toast(if (a && b) "Profil " + profNames[i] + " aktif." else "Profil disimpan, sebagian gagal diterapkan.")
                renderHist()
            }
        }
    }

    private fun buildAdvCard(): View {
        val c = card()
        val box = vbox(14, 14, 14, 12)
        val hzHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        hzHead.addView(tv("REFRESH RATE", 10f, DIM, mono = true, spacing = 0.12f), lp(0, -2, 1f))
        hzNowTv = tv("", 10f, DIM, mono = true)
        hzHead.addView(hzNowTv)
        box.addView(hzHead, lp(-1, -2))
        val hzIdx = Act.hzList.indexOf(Store.int(this, "hz", 0)).coerceAtLeast(0)
        hzChips = Chips(Act.hzList.map { Act.hzLabel(it) }, hzIdx) { i -> setHz(Act.hzList[i]) }
        box.addView(hzChips.row, lp(-1, -2).apply { topMargin = dp(8) })
        box.addView(tv("SENTUHAN", 10f, DIM, mono = true, spacing = 0.12f).apply { setPadding(0, dp(16), 0, 0) })
        touchChips = Chips(Act.touchNames, Store.int(this, "tp", 0)) { i -> setTouch(i) }
        box.addView(touchChips.row, lp(-1, -2).apply { topMargin = dp(8) })
        box.addView(tv("Seimbang: tahan-lama 300 ms. Agresif: 250 ms. Tap pelan tetap aman.", 10f, DIM)
            .apply { setPadding(0, dp(8), 0, 0) })
        c.addView(box, lp(-1, -2))
        c.addView(divider(), lp(-1, dp(1)))
        toolTv = tv("Siap.", 11f, SOFT, mono = true).apply { setPadding(dp(14), dp(12), dp(14), dp(4)) }
        c.addView(toolTv, lp(-1, -2))
        c.addView(btn("OPTIMASI APP", false) { compileApps() },
            lp(-1, dp(44)).apply { setMargins(dp(10), dp(6), dp(10), 0) })
        c.addView(btn("KEMBALIKAN KE NORMAL", false) { doRestore() },
            lp(-1, dp(44)).apply { setMargins(dp(10), dp(8), dp(10), dp(12)) })
        return cardView(c)
    }

    // ================= GAME LIST =================
    private fun loadGames() {
        thread {
            val pm = packageManager
            val first = !Store.bool(this, "g_init")
            val found = if (first) Games.launchable(this).filter { it.isGame }.map { it.pkg } else emptyList()
            runOnUiThread {
                if (first) {
                    selGames.addAll(found)
                    Store.setGames(this, selGames)
                    Store.setBool(this, "g_init", true)
                }
                thread {
                    val apps = Games.resolve(this, selGames)
                    val icons = apps.map { try { pm.getApplicationIcon(it.pkg) } catch (_: Throwable) { null } }
                    runOnUiThread { if (!isDestroyed) fillGames(apps, icons) }
                }
            }
        }
    }

    private fun updateCount() {
        countTv.text = "${selGames.size} game · ${Store.favorites(this).size} favorit. ★ untuk favorit, ✕ untuk hapus."
    }

    private fun fillGames(apps: List<AppItem>, icons: List<Drawable?>) {
        allApps = apps
        iconMap.clear()
        apps.forEachIndexed { i, a -> iconMap[a.pkg] = icons.getOrNull(i) }
        renderGameList()
        updateCount()
        refreshCarousel()
    }

    private fun renderGameList() {
        if (!::listHolder.isInitialized) return
        listHolder.removeAllViews()
        val query = if (::gameSearch.isInitialized) gameSearch.text.toString().trim() else ""
        val favorites = Store.favorites(this)
        val filtered = allApps.filter { a ->
            (query.isEmpty() || a.name.contains(query, true) || a.pkg.contains(query, true)) &&
                (!favoritesOnly || a.pkg in favorites)
        }.sortedWith(compareByDescending<AppItem> { it.pkg in favorites }.thenBy { it.name.lowercase(Locale.getDefault()) })
        if (filtered.isEmpty()) {
            val message = when {
                allApps.isEmpty() -> "Belum ada game. Ketuk TAMBAH GAME untuk memilih aplikasi."
                favoritesOnly -> "Belum ada game favorit. Tekan ★ pada game untuk menambah favorit."
                else -> "Game tidak ditemukan. Coba kata kunci lain."
            }
            listHolder.addView(tv(message, 12f, DIM).apply { setPadding(dp(4), dp(8), 0, dp(4)) })
        } else {
            val c = card()
            c.setPadding(dp(4), dp(6), dp(4), dp(6))
            filtered.forEach { a ->
                c.addView(gameRow(a, iconMap[a.pkg]), lp(-1, -2).apply {
                    topMargin = dp(4); bottomMargin = dp(4)
                    leftMargin = dp(4); rightMargin = dp(4)
                })
            }
            listHolder.addView(cardView(c), lp(-1, -2))
        }
    }

    private fun gameRow(a: AppItem, icon: Drawable?): View {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(dp(12), dp(10), dp(6), dp(10))
        r.background = ch(TILE, LINE, 10)
        val iv = ImageView(this)
        if (icon != null) iv.setImageDrawable(icon) else iv.setImageResource(R.drawable.ic_logo)
        r.addView(iv, lp(dp(42), dp(42)))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(12), 0, dp(8), 0)
        val nm = tv(a.name, 13.5f, Color.WHITE, bold = true)
        nm.maxLines = 1; nm.ellipsize = TextUtils.TruncateAt.END
        val pk = tv(a.pkg, 9.5f, DIM, mono = true)
        pk.maxLines = 1; pk.ellipsize = TextUtils.TruncateAt.END
        col.addView(nm); col.addView(pk)
        r.addView(col, lp(0, -2, 1f))
        val star = tv(if (a.pkg in Store.favorites(this)) "★" else "☆", 19f,
            if (a.pkg in Store.favorites(this)) RED else DIM, bold = true).apply {
            gravity = Gravity.CENTER
            contentDescription = "Favorit ${a.name}"
            setOnClickListener {
                fx(it)
                val current = Store.favorites(this@MainActivity).toMutableSet()
                if (!current.add(a.pkg)) current.remove(a.pkg)
                Store.setFavorites(this@MainActivity, current)
                updateCount()
                renderGameList()
                refreshCarousel()
            }
        }
        r.addView(star, lp(dp(38), dp(42)))
        val x = tv("✕", 15f, DIM, bold = true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { fx(it); removeGame(a.pkg) }
        }
        r.addView(x, lp(dp(40), dp(42)))
        return r
    }

    private fun removeGame(pkg: String) {
        selGames.remove(pkg)
        Store.setGames(this, selGames)
        Store.setFavorites(this, Store.favorites(this) - pkg)
        val left = allApps.filter { it.pkg != pkg }
        fillGames(left, left.map { iconMap[it.pkg] })
    }

    private fun pickGameSystem() {
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val pick = Intent(Intent.ACTION_PICK_ACTIVITY)
        pick.putExtra(Intent.EXTRA_INTENT, main)
        pick.putExtra(Intent.EXTRA_TITLE, "Pilih game")
        try {
            startActivityForResult(pick, 78)
        } catch (_: Throwable) {
            pickGameFallback()
        }
    }

    private fun pickGameFallback() {
        thread {
            val list = Games.launchable(this).filter { it.pkg !in selGames }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (list.isEmpty()) { toast("Tidak ada aplikasi lain untuk ditambahkan."); return@runOnUiThread }
                val names = list.map { it.name }.toTypedArray()
                val chosen = BooleanArray(list.size)
                AlertDialog.Builder(this)
                    .setTitle("Pilih game")
                    .setMultiChoiceItems(names, chosen) { _, i, on -> chosen[i] = on }
                    .setPositiveButton("TAMBAH") { _, _ ->
                        addGames(list.filterIndexed { i, _ -> chosen[i] }.map { it.pkg })
                    }
                    .setNegativeButton("BATAL", null)
                    .show()
            }
        }
    }

    private fun addGames(pkgs: List<String>) {
        val fresh = pkgs.filter { it != packageName && it !in selGames }
        if (fresh.isEmpty()) { toast("Game sudah ada di daftar."); return }
        selGames.addAll(fresh)
        Store.setGames(this, selGames)
        Store.log(this, "TAMBAH GAME " + fresh.size)
        renderHist()
        toast(fresh.size.toString() + " game ditambahkan.")
        loadGames()
    }

    private fun detectGames() {
        thread {
            val found = Games.launchable(this).filter { it.isGame }.map { it.pkg }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (found.isEmpty()) toast("Sistem HP tidak menandai game apa pun. Pakai TAMBAH GAME.")
                else addGames(found)
            }
        }
    }

    private fun refreshPerms() {
        val ov = Settings.canDrawOverlays(this)
        permOverlay.text = if (ov) "● AKTIF" else "○ BELUM"
        permOverlay.setTextColor(if (ov) GREEN else AMBER)
        val us = Games.hasUsage(this)
        permUsage.text = if (us) "● AKTIF" else if (Sh.ready()) "○ BELUM (bisa pakai Shizuku)" else "○ BELUM"
        permUsage.setTextColor(if (us) GREEN else AMBER)
        val sh = Sh.ready()
        permShizuku.text = if (sh) "● SIAP" else if (Sh.on()) "○ IZIN BELUM DIBERIKAN" else "○ TIDAK BERJALAN"
        permShizuku.setTextColor(if (sh) GREEN else AMBER)
        val nt = GS.notifOk(this)
        val bt = GS.batteryOk(this)
        stRow(permNotif, nt, "AKTIF", "BELUM")
        stRow(permBatt, bt, "TANPA BATASAN", "BELUM (disarankan)")
        val okMap = mapOf("overlay" to ov, "usage" to us, "notif" to nt, "batt" to bt, "shizuku" to sh)
        okMap.forEach { (k, v) -> permBoxes[k]?.visibility = if (v) View.GONE else View.VISIBLE }
        val all = okMap.values.all { it }
        permHead.visibility = if (all) View.GONE else View.VISIBLE
        permCard.visibility = if (all) View.GONE else View.VISIBLE
        updateGsUi()
    }

    private fun grantUsage() {
        if (Games.hasUsage(this)) { toast("Sudah aktif."); return }
        thread {
            val ok = Games.grantUsage(this)
            runOnUiThread {
                if (ok) { toast("Akses penggunaan diberikan."); refreshPerms() }
                else startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
    }

    // ================= LAYAR UTAMA GAME SPACE 3D =================
    @SuppressLint("ClickableViewAccessibility")
    private fun pressFx(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { view.scaleX = 0.97f; view.scaleY = 0.97f; view.translationY = dp(2).toFloat() }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { view.scaleX = 1f; view.scaleY = 1f; view.translationY = 0f }
            }
            false
        }
    }

    private fun buildGsHeader(): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        r.addView(pageHeader("ROG X-SPACE", "3D Tactical Arena · Profil & Pengontrolan Langsung"), lp(0, -2, 1f))
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ch(CARD, LINE, 10)
            setPadding(dp(10), dp(6), dp(12), dp(6))
        }
        gsPillDot = View(this).apply { background = rr(DIM, 0, 5) }
        pill.addView(gsPillDot, lp(dp(8), dp(8)).apply { rightMargin = dp(7) })
        gsPillTv = tv("...", 9.5f, Color.WHITE, bold = true, mono = true)
        pill.addView(gsPillTv)
        r.addView(pill, lp(-2, -2).apply { bottomMargin = dp(12); leftMargin = dp(8) })
        return r
    }

    private fun buildHero(): View {
        val heroCard = Ui.card(this, RED, tilt = true)
        heroCard.addView(Aurora(this, RED, Pal.CARD, 14), FrameLayout.LayoutParams(-1, -1))
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, dp(16))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(18), dp(6))
        }
        head.addView(tv("3D GAMING ARENA", 10f, RED, bold = true, mono = true, spacing = 0.16f), lp(0, -2, 1f))
        carCount = tv("", 10f, SOFT, mono = true)
        head.addView(carCount)
        hero.addView(head, lp(-1, -2))

        carEmpty = tv("Memuat daftar game...", 12f, DIM).apply {
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(36), dp(24), dp(36))
        }
        carEmpty.setOnClickListener { pickGameSystem() }
        hero.addView(carEmpty, lp(-1, -2))

        val cb = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        carousel = GameCarousel(this, RED)
        cb.addView(carousel, lp(-1, carousel.viewHeight()))
        carDots = CarouselDots(this, RED)
        cb.addView(carDots, lp(-1, dp(14)).apply { topMargin = dp(2) })
        carName = tv("", 17f, Color.WHITE, bold = true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(20), dp(6), dp(20), 0)
        }
        carSub = tv("", 10f, SOFT, mono = true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.MIDDLE
            setPadding(dp(20), dp(2), dp(20), dp(12))
        }
        cb.addView(carName, lp(-1, -2))
        cb.addView(carSub, lp(-1, -2))
        cb.addView(buildGameProf(), lp(-1, -2))
        val play = OptimizeButton(this, RED).apply {
            icon = Ico.PLAY
            text = "LAUNCH IN X-SPACE"
            setOnClickListener { playSelected() }
        }
        pressFx(play)
        cb.addView(play, lp(-1, dp(52)).apply { leftMargin = dp(16); rightMargin = dp(16) })
        cb.visibility = View.GONE
        carBody = cb
        hero.addView(cb, lp(-1, -2))

        carousel.onPos = { carDots.pos = it }
        carousel.onSelect = { i, item -> onCarSelect(i, item) }
        heroCard.addView(hero, FrameLayout.LayoutParams(-1, -2))
        return heroCard
    }

    private fun iconCopy(pkg: String): Drawable? {
        val d = iconMap[pkg] ?: return null
        return try { d.constantState?.newDrawable(resources)?.mutate() ?: d } catch (_: Throwable) { d }
    }

    private fun refreshCarousel() {
        if (!::carousel.isInitialized) return
        val favs = Store.favorites(this)
        val items = allApps
            .sortedByDescending { it.pkg in favs }
            .map { GameCarousel.Item(it.pkg, it.name, iconCopy(it.pkg), it.isGame, it.pkg in favs) }
        carTotal = items.size
        if (items.isEmpty()) {
            curPkg = null
            carEmpty.text = "Belum ada game.\nKetuk di sini untuk menambah game dari aplikasi HP-mu."
            carEmpty.visibility = View.VISIBLE
            carBody.visibility = View.GONE
            carCount.text = ""
            return
        }
        carEmpty.visibility = View.GONE
        carBody.visibility = View.VISIBLE
        carDots.count = items.size
        carousel.setItems(items, curPkg ?: Store.str(this, "car_sel"))
    }

    private fun onCarSelect(i: Int, item: GameCarousel.Item) {
        val changed = curPkg != item.pkg
        curPkg = item.pkg
        curName = item.name
        carName.text = item.name
        val last = Sess.list(this).firstOrNull { it.pkg == item.pkg }
        carSub.text = if (last == null) item.pkg
        else String.format(Locale.US, "terakhir %d mnt  ·  puncak %.0f°C", last.secs / 60, last.maxT)
        carCount.text = String.format(Locale.US, "%02d / %02d", i + 1, carTotal)
        carDots.count = carTotal
        if (::gpDescTv.isInitialized) paintGameProf()
        if (changed) {
            Store.setStr(this, "car_sel", item.pkg)
            if (::tFps.isInitialized) setFps(null, "Menunggu game aktif")
        }
    }

    private fun buildGameProf(): View {
        val box = vbox(16, 0, 16, 12)
        box.addView(tv("PROFIL GAME INI", 9f, DIM, mono = true, spacing = 0.15f).apply { setPadding(0, 0, 0, dp(6)) })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val labels = listOf("AUTO", "HEMAT", "SEIMB.", "PERFO.", "X-MODE")
        labels.forEachIndexed { i, l ->
            val t = tv(l, 9f, DIM, bold = true, mono = true)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(9), 0, dp(9))
            t.setOnClickListener { fx(it); pickGameProf(i - 1) }
            row.addView(t, lp(0, -2, 1f).apply { if (i > 0) leftMargin = dp(5) })
            gpViews.add(t)
        }
        box.addView(row, lp(-1, -2))
        gpDescTv = tv("", 10f, SOFT).apply { setPadding(0, dp(6), 0, 0) }
        box.addView(gpDescTv, lp(-1, -2))
        return box
    }

    private fun paintGameProf() {
        val pkg = curPkg ?: return
        val cur = Prof.forGame(this, pkg)
        gpViews.forEachIndexed { k, t ->
            val on = (k - 1) == cur
            t.background = if (on) ch(RED, Pal.mix(RED, Color.WHITE, 0.25f), 8) else ch(TILE, LINE, 8)
            t.setTextColor(if (on) Color.WHITE else DIM)
        }
        gpDescTv.text = if (cur < 0) "Mengikuti profil global: " + profNames[Store.int(this, "prof", 1).coerceIn(0, 3)] + "."
        else "Dipasang otomatis saat game dibuka: " + profDesc[cur]
    }

    private fun pickGameProf(v: Int) {
        val pkg = curPkg ?: return
        Prof.setForGame(this, pkg, v)
        paintGameProf()
        Store.log(this, (if (v < 0) "PROFIL AUTO " else "PROFIL " + profNames[v] + " ") + curName.take(18))
        renderHist()
    }

    private fun playSelected() {
        val pkg = curPkg
        if (pkg == null) { toast("Tambah game dulu lewat TAMBAH GAME."); return }
        if (Store.bool(this, "pre_opt") && Sh.ready() && !optimizing) {
            pendingLaunch = pkg
            toast("Mengoptimalkan dulu, lalu game dibuka...")
            startOptimize()
            return
        }
        launchGame(pkg)
    }

    private fun launchGame(pkg: String) {
        val i = packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) { toast("Game tidak bisa dibuka."); return }
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (GS.setupDone(this) && GS.enabled(this)) GS.ensure(this)
            startActivity(i)
            Store.log(this, "PLAY " + (allApps.firstOrNull { it.pkg == pkg }?.name ?: pkg).take(18))
            renderHist()
        } catch (_: Throwable) {
            toast("Game tidak bisa dibuka.")
        }
    }

    // ----- OPTIMIZE NOW + LIVE 6-STEP PIPELINE -----
    private fun optIdleText(): String {
        val last = Store.str(this, "opt_last")
        return if (last.isEmpty()) "Pindai & optimalkan 6 subsistem dengan satu ketukan." else "Terakhir: $last"
    }

    private fun buildOptimizeCard(): View {
        val c = card(tilt = true)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), 0)
        }
        head.addView(tv("X-MODE REACTOR CORE", 10f, RED, bold = true, mono = true, spacing = 0.15f), lp(0, -2, 1f))
        scoreFactors = tv("", 9.5f, SOFT, mono = true)
        head.addView(scoreFactors)
        c.addView(head, lp(-1, -2))

        snake = SnakeOrb(this, RED)
        c.addView(snake, lp(-1, dp(238)).apply { topMargin = dp(4) })
        scoreTitle = tv("--", 20f, Color.WHITE, bold = true, spacing = 0.12f).apply { gravity = Gravity.CENTER }
        scoreSub = tv("Menghitung kondisi perangkat...", 11f, DIM).apply {
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(2), dp(20), 0)
        }
        c.addView(scoreTitle, lp(-1, -2))
        c.addView(scoreSub, lp(-1, -2))

        optBtn = OptimizeButton(this, RED).apply { setOnClickListener { doOptimize() } }
        pressFx(optBtn)
        c.addView(optBtn, lp(-1, dp(56)).apply { setMargins(dp(14), dp(14), dp(14), 0) })
        optStatus = tv(optIdleText(), 10f, SOFT, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        c.addView(optStatus, lp(-1, -2))

        // Live 6-Step Pipeline Breakdown (sejalan dengan konstanta Optimizer J=0..P=5)
        val pipeBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        stepRows.clear()
        stepRows.add(FeatureRow(this, Ico.TRASH, "JUNK CLEANER", "Menunggu scan cache", RED))
        stepRows.add(FeatureRow(this, Ico.LOG, "LOG BUFFER 64 KB", "Kecilkan buffer logd", RED))
        stepRows.add(FeatureRow(this, Ico.ANIM, "ANIMATION SCALE 0x", "Percepat respons transisi", RED))
        stepRows.add(FeatureRow(this, Ico.LAYERS, "BACKGROUND TRIM", "Bersihkan proses latar aman", RED))
        stepRows.add(FeatureRow(this, Ico.BOLT, "GAME MODE ENGINE", "Set mode performa Android 12+", RED))
        stepRows.add(FeatureRow(this, Ico.CHIP, "HZ & TOUCH PROFILE", "Terapkan refresh & sentuhan", RED))
        stepRows.forEach { pipeBox.addView(it, lp(-1, -2)) }

        c.addView(divider(), lp(-1, dp(1)))
        val pipeWrap = collapsible("PIPELINE OPTIMASI (6 MODUL)", "sec_pipe", false, pipeBox)
        pipeWrap.setPadding(dp(10), 0, dp(10), dp(6))
        c.addView(pipeWrap, lp(-1, -2))

        c.addView(divider(), lp(-1, dp(1)))
        val mrow = vbox(14, 12, 14, 14)
        mrow.addView(tv("PROFIL PERFORMA GLOBAL", 10f, DIM, mono = true, spacing = 0.15f).apply { setPadding(0, 0, 0, dp(8)) })
        val pi = Store.int(this, "prof", 1).coerceIn(0, 3)
        profChips = Chips(profNames, pi) { i -> applyProfile(i) }
        mrow.addView(profChips.row)
        profDescTv = tv(profDesc[pi], 10.5f, SOFT).apply { setPadding(0, dp(10), 0, 0) }
        mrow.addView(profDescTv)
        c.addView(mrow, lp(-1, -2))
        return cardView(c)
    }

    private fun doOptimize() {
        if (optimizing) return
        snake.pulseShockwave()
        withSh { startOptimize() }
    }

    private fun startOptimize() {
        if (optimizing) return
        optimizing = true
        handler.removeCallbacks(optReset)
        stepRows.forEach { it.set(Optimizer.St.WAIT, null) }
        snake.state = SnakeOrb.RUN
        snake.target = 0f
        optBtn.state = OptimizeButton.RUN
        optBtn.target = 0f
        optBtn.text = "SCANNING 0%"
        optStatus.text = "Memulai pemindaian 6 modul..."
        val keep = curPkg
        val mode = Store.int(this, "mode", 1)
        scoreBase = scoreNow
        thread {
            val s: Optimizer.Summary? = try {
                Optimizer.run(
                    this, keep, mode,
                    { p, label -> runOnUiThread { onOptProgress(p, label) } },
                    { idx, st, detail -> runOnUiThread { stepRows.getOrNull(idx)?.set(st, detail) } }
                )
            } catch (_: Throwable) { null }
            runOnUiThread { finishOptimize(s) }
        }
    }

    private fun onOptProgress(p: Float, label: String) {
        if (isDestroyed) return
        optBtn.target = p
        snake.target = p
        optBtn.text = (if (p < 0.13f) "SCANNING " else "X-OPTIMIZING ") + (p * 100).toInt() + "%"
        optStatus.text = label
    }

    private fun finishOptimize(s: Optimizer.Summary?) {
        optimizing = false
        val launch = pendingLaunch
        pendingLaunch = null
        if (isDestroyed) return
        if (launch != null) handler.postDelayed({ if (!isDestroyed) launchGame(launch) }, 900)
        optBtn.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        optBtn.target = 1f
        optBtn.state = OptimizeButton.DONE
        snake.target = 1f
        snake.state = if (s == null) SnakeOrb.IDLE else SnakeOrb.DONE
        if (s == null) {
            optBtn.text = "GAGAL"
            optStatus.text = "Optimasi gagal. Coba lagi."
            handler.postDelayed(optReset, 4000)
            return
        }
        Store.setInt(this, "opt_cnt", Store.int(this, "opt_cnt", 0) + 1)
        val d = s.ramAfter - s.ramBefore
        optBtn.text = "X-READY"
        val parts = ArrayList<String>()
        if (s.junkFreed > 0L) parts.add("Sampah " + Fmt.bytes(s.junkFreed))
        parts.add(if (d > 0) "RAM +$d MB" else "RAM optimal")
        if (s.killed > 0) parts.add("${s.killed} app dihentikan")
        parts.add("${s.ok}/6 modul penuh")
        val line = parts.joinToString("  ·  ")
        optStatus.text = line
        val stamp = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
        Store.setStr(this, "opt_last", "$stamp  $line")
        val summary = "$stamp  •  OPTIMIZE NOW\n$line"
        Store.setStr(this, "last", summary)
        Store.log(this, "OPTIMIZE NOW" + (if (d > 0) " +$d MB" else ""))
        renderHist()
        refresh()
        refreshHome()
        handler.postDelayed(optReset, 5000)
    }

    // ----- Grid Telemetri 2x2 di Home -----
    private fun buildInfoGrid(): View {
        val g = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tFps = InfoTile(this, Ico.PULSE, "FPS GAME", true)
        tTemp = InfoTile(this, Ico.TEMP, "SUHU BATERAI", true)
        tRam = InfoTile(this, Ico.CHIP, "RAM BEBAS", true)
        tDisk = InfoTile(this, Ico.DRIVE, "PENYIMPANAN", true)

        val r1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r1.addView(tFps, lp(0, -2, 1f).apply { rightMargin = dp(5) })
        r1.addView(tTemp, lp(0, -2, 1f).apply { leftMargin = dp(5) })
        val r2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r2.addView(tRam, lp(0, -2, 1f).apply { rightMargin = dp(5) })
        r2.addView(tDisk, lp(0, -2, 1f).apply { leftMargin = dp(5) })

        g.addView(r1, lp(-1, -2))
        g.addView(r2, lp(-1, -2).apply { topMargin = dp(10) })
        g.addView(tv("Grafik & CPU Per-Core Matrix tersedia lengkap di tab MONITOR.", 10f, DIM).apply { setPadding(dp(4), dp(8), 0, 0) })
        setFps(null, "Menunggu game aktif")
        return g
    }

    @Suppress("DEPRECATION")
    private fun setFps(f: Int?, sub: String) {
        tFps.value.text = if (f == null) "--" else "$f FPS"
        tFps.sub.text = sub
        val hz = windowManager.defaultDisplay.refreshRate.coerceAtLeast(30f)
        val fr = if (f == null) 0f else f / hz
        tFps.meter?.apply {
            frac = fr
            color = if (f == null) AMBER else if (fr >= 0.8f) GREEN else if (fr >= 0.5f) AMBER else RED
        }
    }

    private fun readFps() {
        val pkg = curPkg
        if (!Sh.ready()) {
            setFps(null, if (Sh.on()) "Izin Shizuku belum ada" else "Butuh Shizuku")
            return
        }
        if (pkg == null) { setFps(null, "Pilih game dulu"); return }
        if (fpsBusy) return
        fpsBusy = true
        thread {
            val f = try { Fps.read(pkg) } catch (_: Throwable) { null }
            runOnUiThread {
                fpsBusy = false
                if (!isDestroyed && curTab == 0) setFps(f, if (f == null) "Menunggu game aktif" else "Game aktif")
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun refreshHome() {
        if (!::tFps.isInitialized) return
        if (::hzNowTv.isInitialized) hzNowTv.text = String.format(Locale.US, "layar sekarang %.0f Hz", windowManager.defaultDisplay.refreshRate)
        val free = Act.freeMb(this)
        val total = Act.totalMb(this).coerceAtLeast(1L)
        val ff = free.toFloat() / total
        tRam.value.text = Fmt.mb(free)
        tRam.sub.text = String.format(Locale.US, "%.0f%% bebas dari %s", ff * 100f, Fmt.mb(total))
        tRam.meter?.apply {
            frac = (1f - ff).coerceIn(0f, 1f)
            color = if (ff < 0.15f) RED else if (ff < 0.25f) AMBER else GREEN
        }

        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val raw = b?.getIntExtra("temperature", 0) ?: 0
        val tempC = if (raw > 0) raw / 10f else null
        if (tempC != null) {
            tTemp.value.text = String.format(Locale.US, "%.1f°C", tempC)
            tTemp.sub.text = if (tempC >= 43f) "Panas tinggi" else if (tempC >= 38f) "Hangat" else "Suhu aman"
            tTemp.meter?.apply {
                frac = ((tempC - 20f) / 30f).coerceIn(0.05f, 1f)
                color = if (tempC >= 43f) RED else if (tempC >= 38f) AMBER else GREEN
            }
        } else {
            tTemp.value.text = "--"
            tTemp.sub.text = "Sensor tidak terbaca"
        }

        val st = Dev.storage()
        if (st != null) {
            val diskFreeF = st.free.toFloat() / st.total
            tDisk.value.text = Fmt.gb(st.free)
            tDisk.sub.text = "tersedia dari " + Fmt.gb(st.total)
            tDisk.meter?.apply {
                frac = (1f - diskFreeF).coerceIn(0f, 1f)
                color = if (diskFreeF < 0.10f) RED else if (diskFreeF < 0.20f) AMBER else Pal.CYAN
            }
        }

        updateScore(ff, tempC, if (st == null) null else st.free.toFloat() / st.total)
        readFps()
    }

    private fun updateScore(ramF: Float, temp: Float?, stoF: Float?) {
        if (!::snake.isInitialized || !::scoreTitle.isInitialized) return
        var sum = (ramF / 0.35f).coerceIn(0f, 1f) * 0.45f
        var wt = 0.45f
        if (temp != null) { sum += (1f - (temp - 30f) / 15f).coerceIn(0f, 1f) * 0.35f; wt += 0.35f }
        if (stoF != null) { sum += (stoF / 0.25f).coerceIn(0f, 1f) * 0.20f; wt += 0.20f }
        val sc = Math.round(100f * sum / wt)
        scoreNow = sc
        snake.score = sc
        val hot = temp != null && temp >= 43f
        val label: String
        val msg: String
        val color: Int
        when {
            sc >= 85 -> { label = "PRIMA"; msg = "Siap tempur. Perangkat dalam kondisi puncak."; color = GREEN }
            sc >= 65 -> { label = "BAGUS"; msg = "Kondisi baik. OPTIMIZE NOW melegakan RAM."; color = GREEN }
            sc >= 40 -> { label = "CUKUP"; msg = "Mulai terbebani. Jalankan OPTIMIZE NOW sebelum main."; color = AMBER }
            else -> { label = "BERAT"; msg = "Perangkat berat. Optimalkan dulu sebelum main."; color = RED }
        }
        scoreTitle.text = label
        scoreTitle.setTextColor(color)
        snake.scoreColor = color
        val delta = if (scoreBase >= 0) sc - scoreBase else 0
        val extra = when {
            hot -> "\nSuhu tinggi: istirahatkan HP sebentar."
            delta > 0 -> "\n▲ +$delta setelah optimasi"
            delta < 0 -> "\n▼ $delta sejak optimasi"
            else -> ""
        }
        scoreSub.text = msg + extra
        val f = ArrayList<String>()
        f.add(String.format(Locale.US, "RAM %d%%", Math.round(ramF * 100f)))
        if (temp != null) f.add(String.format(Locale.US, "%.0f°C", temp))
        if (stoF != null) f.add(String.format(Locale.US, "DISK %d%%", Math.round(stoF * 100f)))
        scoreFactors.text = f.joinToString("  ·  ")
    }

    // ================= PENGENALAN, IZIN & STATUS GAME SPACE =================
    private var lastEnsure = 0L
    private var gsAct: () -> Unit = {}

    private fun stRow(t: TextView, ok: Boolean, yes: String, no: String) {
        t.text = if (ok) "● $yes" else "○ $no"
        t.setTextColor(if (ok) GREEN else AMBER)
    }

    private fun fixFirst(miss: List<Need>) {
        if (miss.isEmpty()) return
        try {
            startActivity(GS.fixIntent(this, miss[0].key))
        } catch (_: Throwable) {
            toast("Buka Pengaturan > Aplikasi > Optimez Riff, lalu aktifkan izinnya.")
        }
    }

    private fun askNotif() {
        val granted = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted && !Store.bool(this, "asked_notif")) {
            Store.setBool(this, "asked_notif", true)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        } else {
            try {
                startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                )
            } catch (_: Throwable) {
                toast("Buka Pengaturan > Aplikasi > Optimez Riff > Notifikasi.")
            }
        }
    }

    private fun askBattery() {
        try {
            startActivity(GS.fixIntent(this, "battery"))
        } catch (_: Throwable) {
            try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Throwable) {
                toast("Buka Pengaturan > Baterai > Optimez Riff > Tanpa batasan.")
            }
        }
    }

    private fun openShizuku() {
        if (Sh.on() && !Sh.granted()) {
            Shizuku.requestPermission(1001)
            return
        }
        val i = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (i != null) startActivity(i) else toast("Shizuku belum terpasang.")
    }

    private fun showOnboarding() {
        obSkipped = false
        onboard.alpha = 1f
        onboard.visibility = View.VISIBLE
        updateGsUi()
    }

    private fun obRow(
        title: String, tag: String, desc: String, st: TextView, action: String?, click: () -> Unit
    ): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(dp(14), dp(12), dp(10), dp(12))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(tv(title, 13f, Color.WHITE, bold = true))
        head.addView(tv("   $tag", 9f, RED, bold = true, mono = true))
        col.addView(head)
        col.addView(tv(desc, 11f, DIM).apply { setPadding(0, dp(2), 0, dp(3)) })
        col.addView(st)
        r.addView(col, lp(0, -2, 1f))
        if (action != null) r.addView(btn(action, true) { click() }, lp(dp(88), dp(36)).apply { leftMargin = dp(8) })
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.addView(r)
        box.addView(divider(), lp(-1, dp(1)))
        obBoxes[title] = box
        return box
    }

    private fun buildOnboarding(): View {
        val body = vbox(20, 28, 20, 32)
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(ImageView(this).apply { setImageResource(R.drawable.ic_logo) }, lp(dp(42), dp(42)))
        head.addView(tv("RIFFEX7 // ROG EXTREME", 17f, Color.WHITE, bold = true, spacing = 0.14f).apply { setPadding(dp(12), 0, 0, 0) })
        body.addView(head)
        body.addView(tv("Selamat datang di ROG X-Space", 22f, Color.WHITE, bold = true).apply { setPadding(0, dp(18), 0, dp(6)) })
        body.addView(
            tv(
                "Panel taktikal ROG yang muncul otomatis saat game pilihanmu dibuka. " +
                    "Cukup siapkan izin sekali, setelah itu layanan berjalan mandiri di latar.",
                12.5f, SOFT
            )
        )
        body.addView(sectionHead("ARSENAL UTAMA V18"))
        val feat = card()
        feat.setPadding(dp(16), dp(12), dp(16), dp(12))
        listOf(
            "3D Coverflow Launcher & Reactor Core 6-Modul",
            "Overlay ROG X-Space: FPS, CPU, Temp, Ping, AFK Lock",
            "Crosshair Studio, Reflex & Touch Hz Lab, Network Lab",
            "Monitor CPU Per-Core Matrix & Profil Per Game"
        ).forEach { feat.addView(tv("▸  $it", 11.5f, SOFT).apply { setPadding(0, dp(3), 0, dp(3)) }) }
        body.addView(cardView(feat), lp(-1, -2))

        obHead = sectionHead("IZIN YANG DIPERLUKAN")
        body.addView(obHead)
        obOverlaySt = tv("", 11f, DIM, mono = true)
        obUsageSt = tv("", 11f, DIM, mono = true)
        obNotifSt = tv("", 11f, DIM, mono = true)
        obBattSt = tv("", 11f, DIM, mono = true)
        obShSt = tv("", 11f, DIM, mono = true)
        val pc = card()
        pc.addView(
            obRow("Tampil di atas app lain", "WAJIB", "Agar handle dan panel ROG tampil di atas game.", obOverlaySt, "IZINKAN") {
                startActivity(GS.fixIntent(this, "overlay"))
            }
        )
        pc.addView(
            obRow("Akses penggunaan", "WAJIB*", "Mendeteksi game yang sedang berjalan (*atau Shizuku).", obUsageSt, "IZINKAN") {
                grantUsage()
            }
        )
        pc.addView(obRow("Notifikasi", "DISARANKAN", "Status Game Space & peringatan jika izin dicabut.", obNotifSt, "IZINKAN") { askNotif() })
        pc.addView(obRow("Tanpa batasan baterai", "DISARANKAN", "Menjaga layanan overlay tidak dimatikan sistem.", obBattSt, "ATUR") { askBattery() })
        pc.addView(obRow("Shizuku", "OPSIONAL", "Membuka FPS SurfaceFlinger, boost RAM, Game Mode, Hz, & rekam.", obShSt, "BUKA") { openShizuku() })
        val pcView = cardView(pc)
        body.addView(pcView, lp(-1, -2))
        obCard = pcView
        obAllOk = tv("✓ Semua izin sudah siap.", 12f, GREEN, bold = true).apply { setPadding(dp(4), dp(4), 0, 0); visibility = View.GONE }
        body.addView(obAllOk)

        obFinish = btn("SELESAI & AKTIFKAN", true) { finishSetup() }
        body.addView(obFinish, lp(-1, dp(50)).apply { topMargin = dp(22) })
        body.addView(
            tv("Tombol aktif setelah izin WAJIB diberikan.", 10f, DIM).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0) },
            lp(-1, -2)
        )
        body.addView(
            tv("LEWATI DULU", 11f, DIM, bold = true, mono = true, spacing = 0.12f).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(18), 0, dp(6))
                setOnClickListener { obSkipped = true; onboard.visibility = View.GONE }
            },
            lp(-1, -2)
        )
        return ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Pal.CARD_HI, BG))
            fitsSystemWindows = true
            isClickable = true
            addView(body, ViewGroup.LayoutParams(-1, -2))
        }
    }

    private fun finishSetup() {
        if (!Settings.canDrawOverlays(this)) {
            toast("Izinkan 'Tampil di atas app lain' dulu.")
            return
        }
        if (!Games.hasUsage(this) && !Sh.ready()) {
            toast("Izinkan 'Akses penggunaan' atau jalankan Shizuku dulu.")
            return
        }
        Store.setBool(this, "gs_setup", true)
        Store.setBool(this, "gs", true)
        syncAuto(true)
        GS.start(this)
        Store.log(this, "GAME SPACE AKTIF (setup selesai)")
        onboard.animate().alpha(0f).setDuration(220).withEndAction {
            onboard.visibility = View.GONE
            onboard.alpha = 1f
        }.start()
        toast("ROG X-Space aktif otomatis.")
        if (selGames.isEmpty()) {
            selectTab(0)
            toast("Pilih game kamu di daftar bawah.")
        }
        renderHist()
        updateGsUi()
    }

    private fun reenableGs() {
        if (!GS.setupDone(this)) { showOnboarding(); return }
        val miss = GS.required(this)
        if (miss.isNotEmpty()) { fixFirst(miss); return }
        Store.setBool(this, "gs", true)
        GS.start(this)
        Store.log(this, "GAME SPACE ON")
        renderHist()
        updateGsUi()
    }

    private fun gsAutoToggle(on: Boolean) {
        if (on) {
            reenableGs()
            gsAutoSw.isChecked = GS.enabled(this)
            syncAuto(GS.enabled(this))
        } else {
            syncAuto(false)
            Store.setBool(this, "gs", false)
            stopService(Intent(this, GameSpaceService::class.java))
            Store.log(this, "GAME SPACE OFF")
            renderHist()
            toast("Game Space dinonaktifkan. Nyalakan lagi dari Setelan.")
            updateGsUi()
        }
    }

    private fun updateGsUi() {
        if (!::gsStatusTv.isInitialized || !::onboard.isInitialized) return
        val miss = GS.required(this)
        val setup = GS.setupDone(this)
        val on = GS.enabled(this)
        val broken = setup && on && miss.isNotEmpty()

        when {
            !setup -> {
                gsStatusTv.text = "BELUM DIKONFIGURASI"
                gsStatusTv.setTextColor(AMBER)
                gsStatusSub.text = "Selesaikan pengenalan dan izin agar ROG X-Space aktif otomatis."
                gsActBtn.text = "MULAI KONFIGURASI"
                gsActBtn.visibility = View.VISIBLE
                gsAct = { showOnboarding() }
            }
            broken -> {
                gsStatusTv.text = "TERHENTI: IZIN KURANG"
                gsStatusTv.setTextColor(AMBER)
                gsStatusSub.text = miss.joinToString("\n") { "○ " + it.title }
                gsActBtn.text = "PULIHKAN IZIN"
                gsActBtn.visibility = View.VISIBLE
                gsAct = { fixFirst(GS.required(this)) }
            }
            on -> {
                gsStatusTv.text = "● AKTIF"
                gsStatusTv.setTextColor(GREEN)
                gsStatusSub.text = "Berjalan otomatis di latar, termasuk setelah aplikasi ditutup atau HP restart."
                gsActBtn.visibility = View.GONE
            }
            else -> {
                gsStatusTv.text = "NONAKTIF"
                gsStatusTv.setTextColor(DIM)
                gsStatusSub.text = "Dimatikan dari Setelan."
                gsActBtn.text = "AKTIFKAN KEMBALI"
                gsActBtn.visibility = View.VISIBLE
                gsAct = { reenableGs() }
            }
        }

        if (::gsBox.isInitialized) {
            val vis = if (setup && on) View.GONE else View.VISIBLE
            gsBox.visibility = vis
            gsHead.visibility = vis
        }

        if (::gsPillTv.isInitialized) {
            val pt: String
            val pc: Int
            when {
                !setup -> { pt = "SETUP"; pc = AMBER }
                broken -> { pt = "IZIN KURANG"; pc = AMBER }
                on -> { pt = "X-SPACE ON"; pc = GREEN }
                else -> { pt = "OFF"; pc = DIM }
            }
            gsPillTv.text = pt
            gsPillDot.background = rr(pc, 0, 5)
        }

        if (broken) {
            permBanner.visibility = View.VISIBLE
            bannerTv.text = "⚠ Izin dicabut: " + miss.joinToString(", ") { it.title }
            bannerStepsTv.text = miss[0].steps
            bannerKey = miss.joinToString(",") { it.key }
        } else {
            permBanner.visibility = View.GONE
            if (bannerKey.isNotEmpty() && on) toast("Izin pulih. Game Space aktif kembali.")
            bannerKey = ""
        }

        val now = System.currentTimeMillis()
        if (setup && on && miss.none { it.key == "overlay" } && !GS.running && now - lastEnsure > 8000L) {
            lastEnsure = now
            GS.start(this)
        }

        if (onboard.visibility == View.VISIBLE) {
            val ov = Settings.canDrawOverlays(this)
            val us = Games.hasUsage(this)
            val sh = Sh.ready()
            stRow(obOverlaySt, ov, "AKTIF", "BELUM DIIZINKAN")
            stRow(obUsageSt, us, "AKTIF", if (sh) "BELUM (Shizuku siap)" else "BELUM DIIZINKAN")
            stRow(obNotifSt, GS.notifOk(this), "AKTIF", "BELUM")
            stRow(obBattSt, GS.batteryOk(this), "TANPA BATASAN", "BELUM")
            stRow(obShSt, sh, "SIAP", if (Sh.on()) "IZIN BELUM DIBERIKAN" else "TIDAK BERJALAN")
            obFinish.alpha = if (ov && (us || sh)) 1f else 0.4f
            val nt = GS.notifOk(this)
            val bt = GS.batteryOk(this)
            val okMap = mapOf(
                "Tampil di atas app lain" to ov, "Akses penggunaan" to us,
                "Notifikasi" to nt, "Tanpa batasan baterai" to bt, "Shizuku" to sh
            )
            okMap.forEach { (k, v) -> obBoxes[k]?.visibility = if (v) View.GONE else View.VISIBLE }
            val all = okMap.values.all { it }
            obHead.visibility = if (all) View.GONE else View.VISIBLE
            obCard.visibility = if (all) View.GONE else View.VISIBLE
            obAllOk.visibility = if (all) View.VISIBLE else View.GONE
        }
    }

    // ================= DIAGNOSTIK, BACKUP, PENGATURAN =================
    @Suppress("DEPRECATION")
    private fun diagnosticReport(): String {
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempRaw = battery?.getIntExtra("temperature", 0) ?: 0
        val level = battery?.getIntExtra("level", -1) ?: -1
        val scale = battery?.getIntExtra("scale", 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val total = Act.totalMb(this)
        val free = Act.freeMb(this)
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "18.0" } catch (_: Throwable) { "18.0" }
        return buildString {
            appendLine("OPTIMEZ RIFF ROG EXTREME — LAPORAN DIAGNOSTIK")
            appendLine("Versi aplikasi: $version")
            appendLine("Perangkat: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.HARDWARE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("CPU Cores: ${Cpu.coreCount()}")
            appendLine("RAM: $free MB tersedia / $total MB total")
            appendLine("Baterai: ${if (batteryPct >= 0) "$batteryPct%" else "tidak tersedia"}")
            appendLine("Suhu baterai: ${if (tempRaw > 0) String.format(Locale.US, "%.1f°C", tempRaw / 10f) else "tidak tersedia"}")
            appendLine("Jaringan: ${Net.summary(this@MainActivity)}")
            appendLine("Shizuku: ${if (Sh.ready()) "aktif dan diizinkan" else "belum siap"}")
            appendLine("Game tersimpan: ${Store.games(this@MainActivity).size}")
            appendLine("Waktu laporan: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
            appendLine()
            appendLine("Catatan: laporan ini tidak berisi IMEI, nomor telepon, akun, atau daftar aplikasi pribadi.")
        }
    }

    private fun shareDiagnosticReport() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Laporan diagnostik OptimezRiff ROG")
            putExtra(Intent.EXTRA_TEXT, diagnosticReport())
        }
        startActivity(Intent.createChooser(send, "Bagikan laporan diagnostik"))
    }

    private fun exportPreferencesBackup() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "OptimezRiff_ROG_Backup_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())}.json")
        }
        startActivityForResult(i, 79)
    }

    private fun importPreferencesBackup() {
        AlertDialog.Builder(this).setTitle("Pulihkan backup?")
            .setMessage("Pemulihan akan mengganti preferensi dan data lokal OptimezRiff saat ini dengan isi file backup. Ekspor backup terbaru terlebih dahulu jika ingin menyimpannya.")
            .setNegativeButton("BATAL", null).setPositiveButton("PILIH FILE") { _, _ ->
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/json" }
                startActivityForResult(i, 80)
            }.show()
    }

    private fun confirmResetPreferences() {
        AlertDialog.Builder(this)
            .setTitle("Reset preferensi aplikasi?")
            .setMessage("Warna, tampilan, dan preferensi OptimezRiff akan kembali ke bawaan. Daftar game dan perubahan sistem Android tidak dihapus atau diubah.")
            .setNegativeButton("BATAL", null)
            .setPositiveButton("RESET") { _, _ ->
                getSharedPreferences("riff", Context.MODE_PRIVATE).edit()
                    .remove("accent").remove("amoled").remove("motion").remove("bs").apply()
                recreate()
            }
            .show()
    }

    private fun buildSettingsPage(): View {
        val body = vbox(16, 8, 16, 28)
        body.addView(pageHeader("PENGATURAN ROG", "Tema 3D, tampilan AMOLED, overlay, & pemulihan"))

        body.addView(sectionHead("TEMA WARNA ROG EXTREME"))
        val selected = Store.int(this, "accent", 0)
        for (rowStart in 0..4 step 4) {
            val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (index in rowStart until rowStart + 4) {
                val col = Pal.accent(index)
                val item = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = ch(TILE, if (selected == index) col else LINE, 10)
                    setPadding(dp(4), dp(12), dp(4), dp(12))
                    setOnClickListener {
                        Store.setInt(this@MainActivity, "accent", index)
                        recreate()
                    }
                }
                val swatch = View(this).apply { background = rr(col, 0, 20) }
                item.addView(swatch, lp(dp(22), dp(22)))
                item.addView(tv(Pal.ACCENT_NAMES[index].split(" ").last(), 8.5f, if (selected == index) Color.WHITE else DIM, bold = true, mono = true).apply {
                    setPadding(0, dp(7), 0, 0)
                })
                colorRow.addView(item, lp(0, -2, 1f).apply { if (index > rowStart) leftMargin = dp(7) })
            }
            body.addView(colorRow, lp(-1, -2).apply { if (rowStart > 0) topMargin = dp(7) })
        }

        body.addView(sectionHead("TAMPILAN & 3D FX"))
        val themeCard = card()
        val amoledSw = styledSwitch().apply {
            isChecked = amoled
            setOnCheckedChangeListener { _, checked ->
                if (checked != amoled) {
                    Store.setBool(this@MainActivity, "amoled", checked)
                    recreate()
                }
            }
        }
        themeCard.addView(switchRow("●", "Mode AMOLED Void", "Hitam murni #000000 untuk layar OLED", amoledSw))
        themeCard.addView(divider(), lp(-1, dp(1)))
        motionSw = styledSwitch().apply {
            isChecked = Store.bool(this@MainActivity, "motion", true)
            setOnCheckedChangeListener { _, checked ->
                Store.setBool(this@MainActivity, "motion", checked)
                if (::backdrop.isInitialized) backdrop.animated = checked
            }
        }
        themeCard.addView(switchRow("⌁", "Animasi 3D & Cyber-Grid", "Latar grid 3D bergerak dan transisi tab halus", motionSw))
        body.addView(cardView(themeCard), lp(-1, -2))

        body.addView(sectionHead("OTOMATISASI & SISI PANEL"))
        val gsCard = card()
        gsAutoSw = styledSwitch().apply { setOnClickListener { gsAutoToggle(isChecked) } }
        gsCard.addView(switchRow("▣", "ROG X-Space Otomatis", "Berjalan mandiri di latar & muncul saat game dibuka", gsAutoSw))
        gsCard.addView(divider(), lp(-1, dp(1)))
        val sideSw = styledSwitch().apply {
            isChecked = Store.int(this@MainActivity, "bs", 1) != 0
            setOnCheckedChangeListener { _, checked -> Store.setInt(this@MainActivity, "bs", if (checked) 1 else 0) }
        }
        gsCard.addView(switchRow("◧", "Panel Landscape di Kanan", "Matikan untuk menempatkan panel overlay di sisi kiri", sideSw))
        body.addView(cardView(gsCard), lp(-1, -2))

        body.addView(sectionHead("DIAGNOSTIK & BACKUP"))
        val toolsCard = card()
        toolsCard.setPadding(dp(14), dp(14), dp(14), dp(14))
        toolsCard.addView(tv("LAPORAN DIAGNOSTIK", 11f, Color.WHITE, bold = true, mono = true))
        toolsCard.addView(tv("Bagikan ringkasan spesifikasi dan status aplikasi untuk pemeriksaan masalah.", 10f, DIM).apply { setPadding(0, dp(5), 0, dp(10)) })
        toolsCard.addView(btn("BUAT & BAGIKAN LAPORAN", true) { shareDiagnosticReport() }, lp(-1, dp(42)))
        toolsCard.addView(View(this).apply { setBackgroundColor(LINE) }, lp(-1, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(10) })
        toolsCard.addView(tv("BACKUP & PEMULIHAN", 11f, Color.WHITE, bold = true, mono = true))
        toolsCard.addView(tv("Simpan game pilihan, profil, kustomisasi crosshair, dan riwayat ke file JSON lokal.", 10f, DIM).apply { setPadding(0, dp(5), 0, dp(10)) })
        toolsCard.addView(btn("EKSPOR BACKUP", true) { exportPreferencesBackup() }, lp(-1, dp(42)))
        toolsCard.addView(btn("PULIHKAN BACKUP", false) { importPreferencesBackup() }, lp(-1, dp(42)).apply { topMargin = dp(7) })
        toolsCard.addView(View(this).apply { setBackgroundColor(LINE) }, lp(-1, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(10) })
        toolsCard.addView(tv("RESET PREFERENSI", 11f, Color.WHITE, bold = true, mono = true))
        toolsCard.addView(tv("Kembalikan warna dan tampilan ke bawaan tanpa menghapus daftar game.", 10f, DIM).apply { setPadding(0, dp(5), 0, dp(10)) })
        toolsCard.addView(btn("RESET PREFERENSI APLIKASI", false) { confirmResetPreferences() }, lp(-1, dp(42)))
        body.addView(cardView(toolsCard), lp(-1, -2))

        body.addView(sectionHead("TENTANG"))
        val about = card()
        about.setPadding(dp(16), dp(15), dp(16), dp(15))
        about.addView(tv("OPTIMEZ RIFF  ·  V18.0 ROG EXTREME", 12f, Color.WHITE, bold = true, mono = true))
        about.addView(tv("Edisi ROG Extreme 3D dengan Coverflow Launcher, CPU Per-Core Matrix, Crosshair Studio, Reflex & Touch Lab, Network Jitter Lab, dan ROG X-Space Floating Overlay.", 11f, SOFT).apply {
            setPadding(0, dp(7), 0, 0)
        })
        body.addView(cardView(about), lp(-1, -2))
        return ScrollView(this).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }
    }

    // ================= Splash 3D ROG EXTREME =================
    private fun showSplash(frame: FrameLayout) {
        val f = FrameLayout(this).apply {
            setBackgroundColor(BG)
            isClickable = true
        }
        f.addView(Aurora(this, RED, BG, 0), FrameLayout.LayoutParams(-1, -1))
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val orb = SnakeOrb(this, RED)
        col.addView(orb, lp(dp(240), dp(240)))
        col.addView(tv("RIFFEX7", 28f, Color.WHITE, bold = true, spacing = 0.34f).apply { gravity = Gravity.CENTER })
        col.addView(tv("ROG EXTREME  ·  V18.0", 11f, RED, bold = true, mono = true, spacing = 0.28f).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        })
        val bootLog = tv("INIT 3D ENGINE · SHIZUKU BUS · X-SPACE...", 9.5f, SOFT, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        col.addView(bootLog)
        f.addView(col, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        frame.addView(f, FrameLayout.LayoutParams(-1, -1))
        orb.state = SnakeOrb.RUN
        var dismissed = false
        fun dismiss() {
            if (dismissed) return
            dismissed = true
            f.animate().alpha(0f).setDuration(320).withEndAction {
                try { frame.removeView(f) } catch (_: Throwable) {}
            }.start()
        }
        f.setOnClickListener { dismiss() }
        val t0 = android.os.SystemClock.uptimeMillis()
        val step = object : Runnable {
            override fun run() {
                if (isDestroyed || dismissed) return
                val p = ((android.os.SystemClock.uptimeMillis() - t0) / 1350f).coerceIn(0f, 1f)
                orb.target = 1f - (1f - p) * (1f - p)
                if (p < 1f) {
                    handler.postDelayed(this, 16)
                } else {
                    orb.state = SnakeOrb.DONE
                    bootLog.text = "SYSTEM READY · TAP TO ENTER"
                    handler.postDelayed({ dismiss() }, 520)
                }
            }
        }
        handler.post(step)
    }

    // ================= Lifecycle =================
    override fun onResume() {
        super.onResume()
        handler.post(tick)
        handler.post(permTick)
        if (curTab == 0) { handler.removeCallbacks(homeTick); handler.post(homeTick) }
        if (curTab == 1 && ::monitor.isInitialized) monitor.start()
        if (curTab == 4 && ::singularity.isInitialized) singularity.start()
        renderHist()
        if (GS.setupDone(this) && GS.enabled(this)) GS.ensure(this)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        handler.removeCallbacks(permTick)
        handler.removeCallbacks(homeTick)
        if (::monitor.isInitialized) monitor.stop()
        if (::singularity.isInitialized) singularity.stop()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(optReset)
        if (::singularity.isInitialized) singularity.stop()
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }

    private fun refresh() {
        val on = Sh.on()
        pillTv.text = if (on) "SHIZUKU READY" else "SHIZUKU OFF"
        pillDot.background = rr(if (on) GREEN else RED, 0, 5)

        profChips.set(Store.int(this, "prof", 1).coerceIn(0, 3))
        touchChips.set(Store.int(this, "tp", 0))
        hzChips.set(Act.hzList.indexOf(Store.int(this, "hz", 0)).coerceAtLeast(0))
        gsAutoSw.isChecked = GS.enabled(this)
        tileSyncs.forEach { it() }
    }

    private fun renderHist() {
        if (!::histTv.isInitialized) return
        val l = Store.hist(this).take(12)
        histTv.text = if (l.isEmpty()) "Belum ada aktivitas." else l.joinToString("\n")
    }

    private fun toolSay(t: String) = runOnUiThread { toolTv.text = t }

    private fun withSh(act: () -> Unit) {
        if (Sh.on() && !Sh.granted()) {
            pendingAct = act
            Shizuku.requestPermission(1001)
            return
        }
        act()
    }

    private fun needShizuku(): Boolean {
        if (Sh.ready()) return false
        toolSay("Butuh Shizuku aktif dan izin sudah diberikan.")
        return true
    }

    private fun doRestore() {
        withSh {
            thread {
                val ok = Act.restore(this)
                Store.log(this, "RESTORE")
                runOnUiThread {
                    toast(if (ok) "Dikembalikan ke normal." else "Sebagian gagal. Cek izin Shizuku.")
                    toolTv.text = "Pengaturan dikembalikan ke normal."
                    refresh(); renderHist()
                }
            }
        }
    }

    private fun setTouch(level: Int) {
        if (!Sh.ready() && !Act.hasSecure(this)) {
            toolSay("Butuh Shizuku aktif dan izin sudah diberikan.")
            return
        }
        touchChips.set(level)
        thread {
            val ok = Act.touch(this, level)
            Store.log(this, "SENTUHAN " + Act.touchNames[level])
            toolSay(if (ok) "Sentuhan: " + Act.touchNames[level] else "Gagal mengatur sentuhan.")
            runOnUiThread { refresh(); renderHist() }
        }
    }

    private fun setHz(v: Int) {
        if (needShizuku()) return
        hzChips.set(Act.hzList.indexOf(v).coerceAtLeast(0))
        thread {
            val ok = Act.hz(this, v)
            Store.log(this, "REFRESH " + Act.hzLabel(v))
            toolSay(if (ok) "Refresh rate: " + Act.hzLabel(v) else "Gagal mengatur refresh rate (tergantung merek HP).")
            runOnUiThread { refresh(); renderHist() }
        }
    }

    private fun syncAuto(on: Boolean) {
        if (!on) { Store.setBool(this, "auto", false); return }
        if (Act.hasSecure(this)) { Store.setBool(this, "auto", true); return }
        if (!Sh.ready()) return
        thread {
            if (Sh.ok("pm grant $packageName $perm")) Store.setBool(this, "auto", true)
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

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (res != RESULT_OK) return
        if (rc == 79 || rc == 80) {
            val uri = data?.data ?: return
            thread {
                val result = try {
                    if (rc == 79) {
                        val payload = PrefBackup.create(this); val stream = contentResolver.openOutputStream(uri)
                        if (stream == null) Pair(false, "Tidak bisa membuat file backup.") else { stream.bufferedWriter().use { it.write(payload) }; Pair(true, "Backup berhasil disimpan.") }
                    } else {
                        val payload = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        if (payload == null) Pair(false, "File tidak dapat dibaca.") else PrefBackup.restore(this, payload)
                    }
                } catch (e: Throwable) { Pair(false, "Operasi backup gagal: ${e.message ?: "kesalahan file"}.") }
                runOnUiThread { AlertDialog.Builder(this).setTitle(if (result.first) "Berhasil" else "Tidak berhasil").setMessage(result.second)
                    .setPositiveButton("OK") { _, _ -> if (result.first && rc == 80) recreate() }.show() }
            }; return
        }
        if (rc == 78) {
            val pkg = data?.component?.packageName
            if (pkg != null) addGames(listOf(pkg)) else toast("Game tidak terbaca.")
            return
        }
    }
}
