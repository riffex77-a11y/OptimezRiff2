package com.optimez.riff

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class GameSpaceService : Service() {

    private val RED = Color.parseColor("#FF3B3B")
    private val DIM = Color.parseColor("#8B8B98")
    private val LINE = Color.parseColor("#2A2A34")
    private val TILE = Color.parseColor("#1A1A24")

    private lateinit var wm: WindowManager
    private val ui = Handler(Looper.getMainLooper())
    private var pollThread: HandlerThread? = null
    private var poll: Handler? = null
    private var tracker: FgTracker? = null
    private var alive = false

    private var curGame: String? = null
    private var curName = ""
    private var sessionStart = 0L
    private var lastBoostPkg = ""
    private var lastBoostAt = 0L
    private var lastPing = "--"

    private var bubble: View? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var panel: View? = null
    private var cross: View? = null
    private var hud: TextView? = null

    private var subTv: TextView? = null
    private var ramTv: TextView? = null
    private var tempTv: TextView? = null
    private var pingTv: TextView? = null
    private var hzTv: TextView? = null

    private val envLock = Any()
    private var prevZen: String? = null
    private var prevHeads: String? = null
    private var appliedDnd = false
    private var appliedHeads = false
    private var lastBr = 0L

    private val tick = object : Runnable {
        override fun run() {
            updateStats()
            ui.postDelayed(this, 2000)
        }
    }

    private val pollTask = object : Runnable {
        override fun run() {
            val p = try { tracker?.current() } catch (e: Throwable) { null }
            ui.post { if (alive) onFg(p) }
            poll?.postDelayed(this, 2000)
        }
    }

    private val fadeTask = Runnable {
        bubble?.animate()?.alpha(0.4f)?.setDuration(300)?.start()
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        startFg()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!alive) {
            alive = true
            tracker = FgTracker(this)
            pollThread = HandlerThread("riff-poll").also { it.start() }
            poll = Handler(pollThread!!.looper)
            poll?.post(pollTask)
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        hidePanel()
        ui.postDelayed({ snap() }, 400)
    }

    override fun onDestroy() {
        alive = false
        poll?.removeCallbacksAndMessages(null)
        pollThread?.quitSafely()
        ui.removeCallbacksAndMessages(null)
        if (curGame != null) restoreEnv()
        curGame = null
        panel?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        bubble?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        cross?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        hud?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        panel = null; bubble = null; cross = null; hud = null
        super.onDestroy()
    }

    // ================= Notifikasi =================
    private fun buildNotif(text: String): Notification {
        val ch = "gamespace"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(ch, "Game Space", NotificationManager.IMPORTANCE_LOW)
            )
        }
        @Suppress("DEPRECATION")
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, ch) else Notification.Builder(this)
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return b.setContentTitle("Game Space")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun startFg() {
        val n = buildNotif("Siaga. Bubble muncul otomatis saat game dibuka.")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun notif(text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(1, buildNotif(text))
    }

    // ================= Helpers =================
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun otype(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun toast(t: String) = ui.post { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

    private fun rr(fill: Int, stroke: Int, r: Int): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(r).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun tv(t: String, sz: Float, col: Int, bold: Boolean = false, mono: Boolean = false): TextView {
        val x = TextView(this)
        x.text = t
        x.textSize = sz
        x.setTextColor(col)
        if (bold) x.typeface = Typeface.DEFAULT_BOLD
        if (mono) x.typeface = Typeface.MONOSPACE
        return x
    }

    private fun labelOf(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Throwable) { pkg }

    private fun backVal(v: String?, d: String): String =
        if (v != null && v.matches(Regex("\\d+"))) v else d

    // ================= Deteksi game =================
    private fun onFg(pkg: String?) {
        if (pkg == null) return
        if (pkg in Store.games(this)) {
            if (curGame != pkg) enter(pkg)
        } else if (curGame != null) {
            exit()
        }
    }

    private fun enter(pkg: String) {
        if (curGame != null) exit()
        curGame = pkg
        curName = labelOf(pkg)
        sessionStart = System.currentTimeMillis()
        addBubble()
        applyCross(Store.bool(this, "cross"))
        applyHud(Store.bool(this, "g_hud"))
        applyEnv()
        notif("Bermain: $curName")
        ui.removeCallbacks(tick)
        ui.post(tick)
        if (Store.bool(this, "g_auto", true)) autoBoost(pkg)
    }

    private fun exit() {
        val mins = (System.currentTimeMillis() - sessionStart) / 60000
        curGame = null
        hidePanel()
        removeBubble()
        applyCross(false)
        applyHud(false)
        restoreEnv()
        ui.removeCallbacks(tick)
        notif("Siaga. Bubble muncul otomatis saat game dibuka.")
        toast("Game Space ditutup. Sesi $mins menit")
    }

    private fun autoBoost(pkg: String) {
        val now = System.currentTimeMillis()
        if (pkg == lastBoostPkg && now - lastBoostAt < 90_000) return
        lastBoostPkg = pkg
        lastBoostAt = now
        if (!Sh.ready()) return
        thread {
            val r = Act.clean(this, Store.int(this, "mode", 1), setOf(pkg))
            Act.gameMode(pkg)
            Store.log(this, "AUTO-BOOST $curName")
            if (r != null) toast("Game Space: RAM ${r.first} → ${r.second} MB")
        }
    }

    // ================= Lingkungan game (DND, popup, layar) =================
    private fun applyEnv() {
        val dnd = Store.bool(this, "g_dnd")
        val heads = Store.bool(this, "g_heads", true)
        thread {
            synchronized(envLock) {
                if (!Sh.ready()) return@thread
                if (dnd && !appliedDnd) {
                    if (prevZen == null) prevZen = Sh.run("settings get global zen_mode").second
                    Sh.ok("settings put global zen_mode 1")
                    appliedDnd = true
                } else if (!dnd && appliedDnd) {
                    Sh.ok("settings put global zen_mode " + backVal(prevZen, "0"))
                    appliedDnd = false
                }
                if (heads && !appliedHeads) {
                    if (prevHeads == null) prevHeads = Sh.run("settings get global heads_up_notifications_enabled").second
                    Sh.ok("settings put global heads_up_notifications_enabled 0")
                    appliedHeads = true
                } else if (!heads && appliedHeads) {
                    Sh.ok("settings put global heads_up_notifications_enabled " + backVal(prevHeads, "1"))
                    appliedHeads = false
                }
            }
        }
        ui.post { applyAwake() }
    }

    private fun restoreEnv() {
        thread {
            synchronized(envLock) {
                if (!Sh.ready()) return@thread
                if (appliedDnd) {
                    Sh.ok("settings put global zen_mode " + backVal(prevZen, "0"))
                    appliedDnd = false
                }
                if (appliedHeads) {
                    Sh.ok("settings put global heads_up_notifications_enabled " + backVal(prevHeads, "1"))
                    appliedHeads = false
                }
                prevZen = null
                prevHeads = null
            }
        }
    }

    private fun applyAwake() {
        val lp = bubbleLp ?: return
        val v = bubble ?: return
        val f = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        lp.flags = if (Store.bool(this, "g_awake")) lp.flags or f else lp.flags and f.inv()
        try { wm.updateViewLayout(v, lp) } catch (e: Throwable) {}
    }

    // ================= Bubble =================
    private fun addBubble() {
        if (bubble != null) return
        val dm = resources.displayMetrics
        val size = dp(46)
        val fl = FrameLayout(this)
        fl.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#EE101017"))
            setStroke(dp(2), RED)
        }
        val iv = ImageView(this)
        iv.setImageResource(R.drawable.ic_logo)
        fl.addView(iv, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        fl.alpha = 0.8f

        val left = Store.int(this, "bs", 1) == 0
        val m = dp(6)
        val lp = WindowManager.LayoutParams(
            size, size, otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = if (left) m else dm.widthPixels - size - m
        lp.y = Store.int(this, "by", dm.heightPixels / 3).coerceIn(0, maxOf(0, dm.heightPixels - size))

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        fl.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    ui.removeCallbacks(fadeTask)
                    v.animate().cancel(); v.alpha = 1f
                    sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sx; val dy = e.rawY - sy
                    if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) moved = true
                    if (moved) {
                        lp.x = (ox + dx).toInt(); lp.y = (oy + dy).toInt()
                        try { wm.updateViewLayout(v, lp) } catch (ex: Throwable) {}
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) snap() else showPanel()
                    ui.postDelayed(fadeTask, 2500)
                }
                MotionEvent.ACTION_CANCEL -> ui.postDelayed(fadeTask, 2500)
            }
            true
        }
        wm.addView(fl, lp)
        bubble = fl
        bubbleLp = lp
        applyAwake()
        ui.postDelayed(fadeTask, 3500)
    }

    private fun snap() {
        val lp = bubbleLp ?: return
        val v = bubble ?: return
        val dm = resources.displayMetrics
        val size = dp(46)
        val m = dp(6)
        val left = lp.x + size / 2 < dm.widthPixels / 2
        lp.x = if (left) m else dm.widthPixels - size - m
        lp.y = lp.y.coerceIn(0, maxOf(0, dm.heightPixels - size))
        try { wm.updateViewLayout(v, lp) } catch (e: Throwable) {}
        Store.setInt(this, "bs", if (left) 0 else 1)
        Store.setInt(this, "by", lp.y)
    }

    private fun removeBubble() {
        ui.removeCallbacks(fadeTask)
        bubble?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        bubble = null
        bubbleLp = null
    }

    // ================= Crosshair & HUD =================
    private fun applyCross(on: Boolean) {
        if (on && cross == null && curGame != null) {
            val s = dp(40)
            val v = Cross(this)
            val lp = WindowManager.LayoutParams(
                s, s, otype(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }
            wm.addView(v, lp)
            cross = v
        }
        if (!on) {
            cross?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
            cross = null
        }
    }

    private fun applyHud(on: Boolean) {
        if (on && hud == null && curGame != null) {
            val t = tv("", 10f, Color.WHITE, mono = true)
            t.setPadding(dp(10), dp(4), dp(10), dp(4))
            t.background = rr(Color.parseColor("#AA000000"), 0, 10)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, otype(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(6) }
            wm.addView(t, lp)
            hud = t
        }
        if (!on) {
            hud?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
            hud = null
        }
    }

    // ================= Panel =================
    private inner class Tile(icon: String, name: String, click: (Tile) -> Unit) {
        val sub = tv("", 9f, DIM, mono = true)
        val view = LinearLayout(this@GameSpaceService)

        init {
            val ic = tv(icon, 20f, Color.WHITE)
            ic.gravity = Gravity.CENTER
            val nm = tv(name, 9f, Color.WHITE, bold = true)
            nm.gravity = Gravity.CENTER
            nm.maxLines = 1
            nm.ellipsize = TextUtils.TruncateAt.END
            sub.gravity = Gravity.CENTER
            sub.maxLines = 1
            view.orientation = LinearLayout.VERTICAL
            view.gravity = Gravity.CENTER
            view.setPadding(dp(2), dp(10), dp(2), dp(8))
            view.addView(ic)
            view.addView(nm)
            view.addView(sub)
            on(false)
            view.setOnClickListener {
                it.animate().scaleX(0.92f).scaleY(0.92f).setDuration(60).withEndAction {
                    it.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                }.start()
                click(this)
            }
        }

        fun on(b: Boolean) {
            view.background = if (b) rr(Color.parseColor("#33FF3B3B"), RED, 14) else rr(TILE, LINE, 14)
            sub.setTextColor(if (b) RED else DIM)
        }

        fun text(s: String) { sub.text = s }
    }

    private fun needSh(): Boolean {
        if (Sh.ready()) return false
        toast("Butuh Shizuku aktif")
        return true
    }

    private fun slider(icon: String, mx: Int, cur: Int, onChange: (Int, Boolean) -> Unit): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(tv(icon, 16f, Color.WHITE), LinearLayout.LayoutParams(dp(28), -2))
        val sb = SeekBar(this)
        sb.max = mx
        sb.progress = cur.coerceIn(0, mx)
        sb.progressTintList = ColorStateList.valueOf(RED)
        sb.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        sb.progressBackgroundTintList = ColorStateList.valueOf(LINE)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) onChange(p, false) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { onChange(s?.progress ?: 0, true) }
        })
        row.addView(sb, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    private fun setBrightness(v: Int, force: Boolean) {
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastBr < 250) return
        lastBr = now
        if (!Sh.ready()) { if (force) toast("Kecerahan butuh Shizuku"); return }
        thread {
            Sh.run("settings put system screen_brightness_mode 0; settings put system screen_brightness ${v.coerceAtLeast(1)}")
        }
    }

    private fun showPanel() {
        val pkg = curGame ?: return
        if (panel != null) return
        val dm = resources.displayMetrics
        val land = dm.widthPixels > dm.heightPixels

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#88000000"))
        root.setOnClickListener { hidePanel() }

        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(16), dp(14), dp(16), dp(if (land) 14 else 30))

        // ---- Header ----
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val ic = ImageView(this)
        try { ic.setImageDrawable(packageManager.getApplicationIcon(pkg)) } catch (e: Throwable) { ic.setImageResource(R.drawable.ic_logo) }
        head.addView(ic, LinearLayout.LayoutParams(dp(40), dp(40)))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(12), 0, dp(8), 0)
        val nm = tv(curName, 15f, Color.WHITE, bold = true)
        nm.maxLines = 1
        nm.ellipsize = TextUtils.TruncateAt.END
        col.addView(nm)
        val st = tv("", 11f, DIM, mono = true)
        col.addView(st)
        subTv = st
        head.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val close = tv("✕", 18f, Color.WHITE)
        close.setPadding(dp(12), dp(6), dp(4), dp(6))
        close.setOnClickListener { hidePanel() }
        head.addView(close)
        body.addView(head)

        // ---- Statistik ----
        val statRow = LinearLayout(this)
        statRow.orientation = LinearLayout.HORIZONTAL
        statRow.background = rr(TILE, LINE, 14)
        statRow.setPadding(dp(6), dp(10), dp(6), dp(10))
        fun stat(name: String): TextView {
            val v = tv("--", 14f, Color.WHITE, bold = true, mono = true)
            v.gravity = Gravity.CENTER
            val c = LinearLayout(this)
            c.orientation = LinearLayout.VERTICAL
            c.gravity = Gravity.CENTER_HORIZONTAL
            val l = tv(name, 9f, DIM, mono = true)
            l.gravity = Gravity.CENTER
            c.addView(l)
            c.addView(v)
            statRow.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
            return v
        }
        ramTv = stat("RAM FREE")
        tempTv = stat("TEMP")
        pingTv = stat("PING")
        hzTv = stat("DISPLAY")
        body.addView(statRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        // ---- Slider ----
        val br = try { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) } catch (e: Throwable) { 128 }
        body.addView(
            slider("☀", 255, br) { v, force -> setBrightness(v, force) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
        )
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val vmax = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        body.addView(
            slider("🔊", vmax, am.getStreamVolume(AudioManager.STREAM_MUSIC)) { v, _ ->
                try { am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) } catch (e: Throwable) {}
            },
            LinearLayout.LayoutParams(-1, -2)
        )

        // ---- Tile ----
        val boostT = Tile("⚡", "BOOST") boost@{ t ->
            if (needSh()) return@boost
            t.text("...")
            thread {
                val r = Act.clean(this, Store.int(this, "mode", 1), setOf(pkg))
                Store.log(this, "BOOST (game space)")
                ui.post {
                    t.text("TAP")
                    toast(if (r != null) "RAM ${r.first} → ${r.second} MB" else "Gagal")
                }
            }
        }
        boostT.text("TAP")

        val shotT = Tile("📸", "SCREENSHOT") shot@{ _ ->
            if (needSh()) return@shot
            hidePanel()
            thread {
                Thread.sleep(600)
                toast(if (Act.shot()) "Tersimpan di Pictures/OptimezRiff" else "Gagal")
            }
        }
        shotT.text("TAP")

        val recT = Tile("⏺", "REKAM") rec@{ t ->
            if (needSh()) return@rec
            thread {
                if (Act.recording()) {
                    Act.recStop()
                    ui.post { t.text("SIAP"); t.on(false); toast("Tersimpan di Movies/OptimezRiff") }
                } else {
                    val ok = Act.recStart()
                    ui.post { t.text(if (ok) "REC" else "GAGAL"); t.on(ok); if (ok) hidePanel() }
                }
            }
        }
        recT.text("SIAP")
        if (Sh.ready()) thread {
            val r = Act.recording()
            ui.post { recT.on(r); recT.text(if (r) "REC" else "SIAP") }
        }

        fun toggleTile(icon: String, name: String, key: String, def: Boolean, after: (Boolean) -> Unit): Tile {
            val t = Tile(icon, name) { x ->
                val on = !Store.bool(this, key, def)
                Store.setBool(this, key, on)
                x.on(on); x.text(if (on) "ON" else "OFF")
                after(on)
            }
            val cur = Store.bool(this, key, def)
            t.on(cur); t.text(if (cur) "ON" else "OFF")
            return t
        }

        val crossT = toggleTile("✛", "CROSSHAIR", "cross", false) { applyCross(it) }
        val dndT = toggleTile("🔕", "JANGAN GANGGU", "g_dnd", false) { applyEnv() }
        val popT = toggleTile("💬", "BLOK POPUP", "g_heads", true) { applyEnv() }
        val hudT = toggleTile("📊", "HUD", "g_hud", false) { applyHud(it) }
        val awakeT = toggleTile("💡", "LAYAR NYALA", "g_awake", false) { applyEnv() }

        val touchT = Tile("👆", "SENTUHAN") touch@{ t ->
            if (!Sh.ready() && !Act.hasSecure(this)) { toast("Butuh Shizuku aktif"); return@touch }
            val nx = (Store.int(this, "tp", 0) + 1) % 3
            t.text("...")
            thread {
                val ok = Act.touch(this, nx)
                ui.post {
                    val v = Store.int(this, "tp", 0)
                    t.text(Act.touchNames[v]); t.on(v > 0)
                    if (!ok) toast("Gagal")
                }
            }
        }
        val tpv = Store.int(this, "tp", 0)
        touchT.text(Act.touchNames[tpv]); touchT.on(tpv > 0)

        val hzT = Tile("🔄", "REFRESH") hz@{ t ->
            if (needSh()) return@hz
            val nx = Act.hzList[(Act.hzList.indexOf(Store.int(this, "hz", 0)) + 1) % Act.hzList.size]
            t.text("...")
            thread {
                val ok = Act.hz(this, nx)
                ui.post {
                    val v = Store.int(this, "hz", 0)
                    t.text(Act.hzLabel(v)); t.on(v > 0)
                    if (!ok) toast("Gagal (tergantung merek HP)")
                }
            }
        }
        val hzv = Store.int(this, "hz", 0)
        hzT.text(Act.hzLabel(hzv)); hzT.on(hzv > 0)

        val perfT = Tile("🎮", "PERFORMA") perf@{ t ->
            if (needSh()) return@perf
            t.text("...")
            thread {
                val ok = Act.gameMode(pkg)
                ui.post {
                    t.text(if (ok) "ON" else "N/A"); t.on(ok)
                    toast(if (ok) "Mode performa game diaktifkan" else "HP ini tidak mendukung Game Mode")
                }
            }
        }
        perfT.text("TAP")

        val tiles = listOf(boostT, perfT, shotT, recT, touchT, hzT, crossT, hudT, dndT, popT, awakeT)
        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.VERTICAL
        tiles.chunked(4).forEach { rowTiles ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            rowTiles.forEach {
                row.addView(it.view, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            repeat(4 - rowTiles.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            grid.addView(row)
        }
        body.addView(grid, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        // ---- Bungkus + scroll ----
        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        scroll.isClickable = true
        scroll.addView(body, FrameLayout.LayoutParams(-1, -2))
        val wrap = FrameLayout(this)
        wrap.isClickable = true
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#F7101017"))
        bg.setStroke(dp(1), LINE)
        if (land) bg.cornerRadius = dp(20).toFloat()
        else {
            val r = dp(24).toFloat()
            bg.cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }
        wrap.background = bg
        wrap.addView(scroll, FrameLayout.LayoutParams(-1, -2))

        val lpCard = if (land) {
            FrameLayout.LayoutParams(minOf(dp(400), (dm.widthPixels * 0.72f).toInt()), -2, Gravity.END or Gravity.CENTER_VERTICAL)
                .apply { setMargins(0, dp(12), dp(12), dp(12)) }
        } else {
            FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        }
        root.addView(wrap, lpCard)

        val lp = WindowManager.LayoutParams(
            -1, -1, otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        wm.addView(root, lp)
        panel = root

        wrap.alpha = 0f
        if (land) wrap.translationX = dp(120).toFloat() else wrap.translationY = dp(200).toFloat()
        wrap.animate().alpha(1f).translationX(0f).translationY(0f).setDuration(220).start()

        updateStats()
    }

    private fun hidePanel() {
        val p = panel ?: return
        panel = null
        subTv = null; ramTv = null; tempTv = null; pingTv = null; hzTv = null
        p.animate().alpha(0f).setDuration(140).withEndAction {
            try { wm.removeView(p) } catch (e: Throwable) {}
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun updateStats() {
        val free = Act.freeMb(this)
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
        val lvl = b?.getIntExtra("level", -1) ?: -1
        val sc = b?.getIntExtra("scale", 100) ?: 100
        val pct = if (lvl >= 0 && sc > 0) lvl * 100 / sc else 0
        val hzs = String.format(Locale.US, "%.0f", wm.defaultDisplay.refreshRate)
        val secs = (System.currentTimeMillis() - sessionStart) / 1000
        val sess = String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60)

        ramTv?.text = "$free MB"
        tempTv?.text = String.format(Locale.US, "%.1f°C", t)
        tempTv?.setTextColor(if (t >= 43f) RED else if (t >= 38f) Color.parseColor("#FFA93B") else Color.WHITE)
        hzTv?.text = "$hzs Hz"
        subTv?.text = "Sesi $sess  •  Baterai $pct%"
        hud?.text = "RAM ${free}M  ${String.format(Locale.US, "%.0f", t)}°C  ${lastPing}ms  ${hzs}Hz  " +
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        thread {
            val ms = Act.ping()
            ui.post { lastPing = ms; pingTv?.text = "$ms ms" }
        }
    }
}
