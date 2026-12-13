package com.optimez.riff

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var btn: Button
    private lateinit var status: TextView

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) runOptimez()
        else setStatus("Izin Shizuku ditolak.")
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Shizuku.addRequestPermissionResultListener(permListener)

        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#0F1115"))
            setPadding(dp(24), dp(72), dp(24), dp(24))
        }
        root.addView(TextView(this).apply {
            text = "Aktifkan Optimez"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Optimez membuat HP kamu lebih lancar dengan mematikan skala animasi " +
                "(window, transisi, dan durasi animator) serta mengatur buffer log menjadi 64K, " +
                "sehingga perpindahan layar terasa instan dan beban sistem berkurang."
            textSize = 15f
            setTextColor(Color.parseColor("#B8BEC9"))
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(32))
        })
        btn = Button(this).apply {
            text = "Aktifkan Optimez"
            isAllCaps = false
            textSize = 17f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(Color.parseColor("#2F7DF6"))
            }
            setOnClickListener { onActivate() }
        }
        root.addView(btn, LinearLayout.LayoutParams(-1, dp(56)))
        status = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#8A92A0"))
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, 0)
        }
        root.addView(status)
        setContentView(root)
    }

    private fun setStatus(t: String) = runOnUiThread { status.text = t }

    private fun onActivate() {
        if (!Shizuku.pingBinder()) {
            setStatus("Shizuku belum berjalan. Buka aplikasi Shizuku, lalu start lewat Debug Nirkabel.")
            return
        }
        if (Shizuku.isPreV11()) { setStatus("Versi Shizuku terlalu lama."); return }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) runOptimez()
        else Shizuku.requestPermission(1001)
    }

    private fun sh(cmd: String): Int {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        return p.waitFor()
    }

    private fun runOptimez() {
        btn.isEnabled = false
        setStatus("Menjalankan Optimez...")
        thread {
            val cmds = listOf(
                "settings put global window_animation_scale 0",
                "settings put global transition_animation_scale 0",
                "settings put global animator_duration_scale 0",
                "logcat -b all -G 64K",
                "setprop persist.logd.size 65536"
            )
            val codes = cmds.map { try { sh(it) } catch (e: Throwable) { -1 } }
            val animOk = codes.take(3).all { it == 0 }
            val logOk = codes[3] == 0
            runOnUiThread {
                btn.isEnabled = true
                val msg = when {
                    animOk && logOk -> "Optimez aktif: animasi OFF, buffer log 64K."
                    animOk -> "Animasi OFF. Buffer log gagal diatur."
                    else -> "Gagal. Pastikan izin Shizuku aktif."
                }
                setStatus(msg)
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }
}
