package com.optimez.riff

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var btn: Button
    private lateinit var resetBtn: Button
    private lateinit var info: TextView
    private lateinit var rowShizuku: TextView
    private lateinit var rowAnim: TextView
    private lateinit var rowLog: TextView
    private var pending = true
    private val perm = "android.permission.WRITE_SECURE_SETTINGS"
    private val keys = listOf(
        "window_animation_scale", "transition_animation_scale", "animator_duration_scale"
    )

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) go(pending)
        else say("Izin Shizuku ditolak.")
    }

    private fun shizukuOn(): Boolean =
        try { Shizuku.pingBinder() && !Shizuku.isPreV11() } catch (e: Throwable) { false }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Shizuku.addRequestPermissionResultListener(permListener)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun bg(color: String, r: Int) = GradientDrawable().apply {
            cornerRadius = dp(r).toFloat(); setColor(Color.parseColor(color))
        }
        fun row() = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#D5DAE3"))
            setPadding(0, dp(5), 0, dp(5))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#0F1115"))
            setPadding(dp(24), dp(64), dp(24), dp(24))
        }
        root.addView(TextView(this).apply {
            text = "OPTIMEZ RIFF"
            textSize = 12f
            letterSpacing = 0.2f
            setTextColor(Color.parseColor("#2F7DF6"))
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Aktifkan Optimez"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })
        root.addView(TextView(this).apply {
            text = "Optimez membuat HP kamu lebih lancar dengan mematikan skala animasi " +
                "(window, transisi, dan durasi animator) serta mengatur buffer log menjadi 64K, " +
                "sehingga perpindahan layar terasa instan dan beban sistem berkurang."
            textSize = 15f
            setTextColor(Color.parseColor("#B8BEC9"))
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(24))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg("#171A21", 16)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        rowShizuku = row(); rowAnim = row(); rowLog = row()
        card.addView(rowShizuku); card.addView(rowAnim); card.addView(rowLog)
        root.addView(card, LinearLayout.LayoutParams(-1, -2))

        btn = Button(this).apply {
            text = "Aktifkan Optimez"
            isAllCaps = false
            textSize = 17f
            setTextColor(Color.WHITE)
            background = bg("#2F7DF6", 28)
            setOnClickListener { go(true) }
        }
        root.addView(btn, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(24) })

        resetBtn = Button(this).apply {
            text = "Kembalikan ke normal"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.parseColor("#B8BEC9"))
            background = bg("#1D212A", 28)
            setOnClickListener { go(false) }
        }
        root.addView(resetBtn, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(12) })

        info = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#8A92A0"))
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        }
        root.addView(info)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val a = Settings.Global.getFloat(contentResolver, keys[2], 1f)
        val log64 = getSharedPreferences("o", 0).getBoolean("log64", false)
        val sOn = shizukuOn()
        val sText = when {
            !sOn -> "Belum berjalan"
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> "Siap"
            else -> "Berjalan, belum diizinkan"
        }
        rowShizuku.text = "Shizuku:   $sText"
        rowAnim.text = "Skala animasi:   " + (if (a == 0f) "OFF" else "${a}x")
        rowLog.text = "Buffer log:   " + (if (log64) "64K" else "Bawaan sistem")
    }

    private fun say(t: String) = runOnUiThread { info.text = t }

    private fun busy(b: Boolean) = runOnUiThread {
        btn.isEnabled = !b
        resetBtn.isEnabled = !b
    }

    private fun sh(cmd: String): Boolean = try {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        p.waitFor() == 0
    } catch (e: Throwable) { false }

    private fun go(enable: Boolean) {
        val sOn = shizukuOn()
        val secure = checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
        if (sOn && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            pending = enable
            Shizuku.requestPermission(1001)
            return
        }
        if (!sOn && !secure) {
            say("Shizuku belum berjalan. Buka Shizuku, lalu start lewat Debug Nirkabel.")
            return
        }
        busy(true)
        say("Memproses...")
        thread {
            val v = if (enable) "0" else "1"
            val animOk: Boolean
            var logOk = false
            if (sOn) {
                animOk = keys.map { sh("settings put global $it $v") }.all { it }
                logOk = sh(if (enable) "logcat -b all -G 64K" else "logcat -b all -G 256K")
                sh(if (enable) "setprop persist.logd.size 65536" else "setprop persist.logd.size ''")
            } else {
                animOk = try {
                    keys.forEach { Settings.Global.putFloat(contentResolver, it, v.toFloat()) }
                    true
                } catch (e: Throwable) { false }
            }
            getSharedPreferences("o", 0).edit().putBoolean("log64", enable && logOk).apply()
            val msg = when {
                !animOk -> "Gagal. Cek izin Shizuku."
                !enable -> "Dikembalikan ke normal."
                logOk -> "Optimez aktif: animasi OFF, buffer log 64K."
                !sOn -> "Animasi OFF. Buffer log butuh Shizuku."
                else -> "Animasi OFF. Buffer log gagal diatur."
            }
            busy(false)
            say(msg)
            runOnUiThread { refresh() }
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }
}
