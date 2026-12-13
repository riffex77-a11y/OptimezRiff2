package com.optimez.riff

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class Cross(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E02B2B")
        strokeWidth = 2 * c.resources.displayMetrics.density
        style = Paint.Style.STROKE
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val g = w * 0.12f
        cv.drawLine(cx, 0f, cx, cy - g, p)
        cv.drawLine(cx, cy + g, cx, h, p)
        cv.drawLine(0f, cy, cx - g, cy, p)
        cv.drawLine(cx + g, cy, w, cy, p)
        p.style = Paint.Style.FILL
        cv.drawCircle(cx, cy, w * 0.035f, p)
        p.style = Paint.Style.STROKE
    }
}

class GameSpaceService : Service() {

    private val RED = Color.parseColor("#E02B2B")
    private val DIM = Color.parseColor("#8A8A92")
    private val LINE = Color.parseColor("#2A2A2E")

    private lateinit var wm: WindowManager
    private val ui = Handler(Looper.getMainLooper())
    private var handle: View? = null
    private var panel: View? = null
    private var cross: View? = null

    private var timeTv: TextView? = null
    private var ramTv: TextView? = null
    private var tempTv: TextView? = null
    private var pingTv: TextView? = null
    private var hzTv: TextView? = null

    private val tick = object : Runnable {
        override fun run() {
            updateStats()
            ui.postDelayed(this, 2000)
        }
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
        addHandle()
        applyCross(Store.bool(this, "cross"))
        return START_STICKY
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        hidePanel()
    }

    override fun onDestroy() {
        ui.removeCallbacks(tick)
        panel?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        handle?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        cross?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        panel = null; handle = null; cross = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun startFg() {
        val ch = "gamespace"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(ch, "Game Space", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, ch) else Notification.Builder(this)
        val n = b.setContentTitle("Game Space aktif")
            .setContentText("Geser dari tepi kanan layar untuk membuka")
            .setSmallIcon(R.drawable.ic_logo)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    @Suppress("DEPRECATION")
    private fun otype(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun toast(t: String) = ui.post { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

    // ===== Garis merah di tepi kanan =====
    private fun addHandle() {
        if (handle != null) return
        val d = resources.displayMetrics.density
        val fl = FrameLayout(this)
        val line = View(this)
        line.background = GradientDrawable().apply {
            setColor(RED)
            cornerRadius = 3 * d
        }
        fl.addView(
            line,
            FrameLayout.LayoutParams((3 * d).toInt(), (120 * d).toInt(), Gravity.END or Gravity.CENTER_VERTICAL)
        )
        var sx = 0f
        var fired = false
        fl.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; fired = false }
                MotionEvent.ACTION_MOVE -> {
                    if (!fired && sx - e.rawX > 36 * d) {
                        fired = true
                        showPanel()
                    }
                }
            }
            true
        }
        val lp = WindowManager.LayoutParams(
            (24 * d).toInt(), (200 * d).toInt(), otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        wm.addView(fl, lp)
        handle = fl
    }

    // ===== Crosshair =====
    private fun applyCross(on: Boolean) {
        if (on && cross == null) {
            val d = resources.displayMetrics.density
            val s = (40 * d).toInt()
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

    // ===== Panel gaya Game Genie =====
    private fun showPanel() {
        if (panel != null) return
        val dm = resources.displayMetrics
        val d = dm.density
        fun dp(v: Int) = (v * d).toInt()
        val land = dm.widthPixels > dm.heightPixels

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#99000000"))
        root.setOnClickListener { hidePanel() }

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.isClickable = true
        card.setPadding(dp(14), dp(12), dp(14), dp(14))
        card.background = GradientDrawable().apply {
            setColor(Color.parseColor("#F20B0B0D"))
            setStroke(dp(1), RED)
            cornerRadius = dp(10).toFloat()
        }

        fun tv(t: String, sz: Float, col: Int, bold: Boolean = false, mono: Boolean = false): TextView {
            val x = TextView(this)
            x.text = t
            x.textSize = sz
            x.setTextColor(col)
            if (bold) x.typeface = android.graphics.Typeface.DEFAULT_BOLD
            if (mono) x.typeface = android.graphics.Typeface.MONOSPACE
            return x
        }

        // Header
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val title = tv("GAME SPACE", 15f, Color.WHITE, bold = true)
        title.letterSpacing = 0.12f
        val tTime = tv("", 12f, DIM, mono = true)
        val close = tv("✕", 18f, Color.WHITE)
        close.setPadding(dp(14), 0, 0, 0)
        close.setOnClickListener { hidePanel() }
        head.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(tTime)
        head.addView(close)
        card.addView(head)
        timeTv = tTime

        // Garis pemisah
        val div1 = View(this)
        div1.setBackgroundColor(RED)
        card.addView(div1, LinearLayout.LayoutParams(-1, dp(2)).apply { topMargin = dp(8); bottomMargin = dp(8) })

        // Statistik
        val statRow = LinearLayout(this)
        statRow.orientation = LinearLayout.HORIZONTAL
        fun stat(name: String): TextView {
            val v = tv("--", 14f, Color.WHITE, mono = true)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER
            col.addView(tv(name, 9f, DIM, mono = true))
            col.addView(v)
            statRow.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            return v
        }
        ramTv = stat("RAM FREE")
        tempTv = stat("TEMP")
        pingTv = stat("PING")
        hzTv = stat("DISPLAY")
        card.addView(statRow)

        val div2 = View(this)
        div2.setBackgroundColor(LINE)
        card.addView(div2, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(10); bottomMargin = dp(4) })

        // Tile
        fun tile(icon: String, name: String, sub: String, on: (TextView) -> Unit): Pair<View, TextView> {
            val s = tv(sub, 9f, RED, mono = true)
            s.gravity = Gravity.CENTER
            val box = tv(icon, 18f, Color.WHITE)
            box.gravity = Gravity.CENTER
            box.background = GradientDrawable().apply {
                setColor(Color.parseColor("#161618"))
                setStroke(dp(1), LINE)
                cornerRadius = dp(6).toFloat()
            }
            val nm = tv(name, 10f, Color.WHITE)
            nm.gravity = Gravity.CENTER
            nm.setPadding(0, dp(4), 0, 0)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            col.setPadding(0, dp(8), 0, dp(4))
            col.addView(box, LinearLayout.LayoutParams(dp(46), dp(46)))
            col.addView(nm)
            col.addView(s)
            col.setOnClickListener { on(s) }
            return Pair(col, s)
        }

        val needShizuku = "Shizuku belum aktif"

        // 1. Bersihkan RAM
        val ramT = tile("⚡", "BERSIHKAN RAM", "TAP") { s ->
            if (!Sh.ready()) { toast(needShizuku); return@tile }
            s.text = "..."
            thread {
                val r = Act.clean(this)
                Store.log(this, "RAM dibersihkan (overlay)")
                ui.post {
                    s.text = "TAP"
                    toast(if (r != null) "RAM ${r.first} MB → ${r.second} MB" else "Gagal")
                }
            }
        }

        // 2. Rekam layar
        val recT = tile("●", "REKAM LAYAR", "SIAP") { s ->
            if (!Sh.ready()) { toast(needShizuku); return@tile }
            thread {
                if (Act.recording()) {
                    Act.recStop()
                    Store.log(this, "Rekam layar stop (overlay)")
                    ui.post { s.text = "SIAP"; toast("Rekaman disimpan di Movies/OptimezRiff") }
                } else {
                    val ok = Act.recStart()
                    Store.log(this, "Rekam layar mulai (overlay)")
                    ui.post {
                        s.text = if (ok) "REC ●" else "GAGAL"
                        if (ok) hidePanel()
                    }
                }
            }
        }

        // 3. Screenshot
        val shotT = tile("▣", "SCREENSHOT", "TAP") { _ ->
            if (!Sh.ready()) { toast(needShizuku); return@tile }
            hidePanel()
            thread {
                Thread.sleep(600)
                val ok = Act.shot()
                toast(if (ok) "Tersimpan di Pictures/OptimezRiff" else "Gagal")
            }
        }

        // 4. Crosshair
        val crossT = tile("✛", "CROSSHAIR", if (Store.bool(this, "cross")) "ON" else "OFF") { s ->
            val on = !Store.bool(this, "cross")
            Store.setBool(this, "cross", on)
            applyCross(on)
            s.text = if (on) "ON" else "OFF"
        }

        // 5. Refresh rate
        val hzT = tile("⟳", "REFRESH RATE", Act.hzLabel(Store.int(this, "hz"))) { s ->
            if (!Sh.ready()) { toast(needShizuku); return@tile }
            val cur = Act.hzList.indexOf(Store.int(this, "hz"))
            val nx = Act.hzList[(cur + 1) % Act.hzList.size]
            s.text = "..."
            thread {
                val ok = Act.hz(this, nx)
                ui.post {
                    s.text = Act.hzLabel(Store.int(this, "hz"))
                    if (!ok) toast("Gagal (tergantung merek HP)")
                }
            }
        }

        // 6. Touch response
        val touchT = tile("◎", "TOUCH BOOST", if (Store.bool(this, "touch")) "ON" else "OFF") { s ->
            if (!Sh.ready() && !Act.hasSecure(this)) { toast(needShizuku); return@tile }
            val on = !Store.bool(this, "touch")
            s.text = "..."
            thread {
                val ok = Act.touch(this, on)
                ui.post {
                    s.text = if (Store.bool(this, "touch")) "ON" else "OFF"
                    if (!ok) toast("Gagal")
                }
            }
        }

        val tiles = listOf(ramT, recT, shotT, crossT, hzT, touchT)
        val per = if (land) 6 else 3
        tiles.chunked(per).forEach { rowTiles ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            rowTiles.forEach { row.addView(it.first, LinearLayout.LayoutParams(0, -2, 1f)) }
            repeat(per - rowTiles.size) { row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            card.addView(row)
        }

        val foot = tv("Ketuk di luar panel untuk menutup", 10f, DIM, mono = true)
        foot.gravity = Gravity.CENTER
        foot.setPadding(0, dp(10), 0, 0)
        card.addView(foot)

        // status rekam saat panel dibuka
        if (Sh.ready()) {
            thread {
                val r = Act.recording()
                ui.post { recT.second.text = if (r) "REC ●" else "SIAP" }
            }
        }

        val w = minOf(dm.widthPixels - dp(16), dp(640))
        root.addView(
            card,
            FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                .apply { topMargin = dp(if (land) 16 else 56) }
        )

        val lp = WindowManager.LayoutParams(
            -1, -1, otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(root, lp)
        panel = root

        card.alpha = 0f
        card.translationX = dp(160).toFloat()
        card.animate().alpha(1f).translationX(0f).setDuration(200).start()

        ui.removeCallbacks(tick)
        ui.post(tick)
    }

    private fun hidePanel() {
        val p = panel ?: return
        panel = null
        ui.removeCallbacks(tick)
        timeTv = null; ramTv = null; tempTv = null; pingTv = null; hzTv = null
        p.animate().alpha(0f).setDuration(150).withEndAction {
            try { wm.removeView(p) } catch (e: Throwable) {}
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun updateStats() {
        ramTv?.text = "${Act.freeMb(this)} MB"
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
        val lvl = b?.getIntExtra("level", -1) ?: -1
        val sc = b?.getIntExtra("scale", 100) ?: 100
        val pct = if (lvl >= 0 && sc > 0) lvl * 100 / sc else 0
        tempTv?.text = String.format("%.1f °C", t)
        hzTv?.text = String.format("%.0f Hz", wm.defaultDisplay.refreshRate)
        val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        timeTv?.text = "$now  $pct%"
        thread {
            val ms = Act.ping()
            ui.post { pingTv?.text = "$ms ms" }
        }
    }
}
