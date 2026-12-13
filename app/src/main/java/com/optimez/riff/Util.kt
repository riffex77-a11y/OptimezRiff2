package com.optimez.riff

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import rikka.shizuku.Shizuku
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Sh {
    fun on(): Boolean =
        try { Shizuku.pingBinder() && !Shizuku.isPreV11() } catch (e: Throwable) { false }

    fun granted(): Boolean =
        try { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (e: Throwable) { false }

    fun ready(): Boolean = on() && granted()

    private fun proc(cmd: String): Process {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
        return m.invoke(null, arrayOf("sh", "-c", "exec 2>&1; $cmd"), null, null) as Process
    }

    fun run(cmd: String): Pair<Int, String> = try {
        val p = proc(cmd)
        val out = p.inputStream.bufferedReader().readText()
        Pair(p.waitFor(), out.trim())
    } catch (e: Throwable) {
        Pair(-1, e.message ?: "error")
    }

    fun ok(cmd: String): Boolean = run(cmd).first == 0

    fun spawn(cmd: String): Boolean = try { proc(cmd); true } catch (e: Throwable) { false }
}

object Store {
    private fun p(c: Context) = c.getSharedPreferences("riff", Context.MODE_PRIVATE)
    fun bool(c: Context, k: String, d: Boolean = false): Boolean = p(c).getBoolean(k, d)
    fun setBool(c: Context, k: String, v: Boolean) { p(c).edit().putBoolean(k, v).apply() }
    fun int(c: Context, k: String, d: Int = 0): Int = p(c).getInt(k, d)
    fun setInt(c: Context, k: String, v: Int) { p(c).edit().putInt(k, v).apply() }

    fun hist(c: Context): List<String> =
        (p(c).getString("hist", "") ?: "").split("\n").filter { it.isNotBlank() }

    fun log(c: Context, t: String) {
        val stamp = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
        val l = listOf("$stamp  $t") + hist(c)
        p(c).edit().putString("hist", l.take(30).joinToString("\n")).apply()
    }
}

object Act {
    val animKeys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
    val hzList = listOf(0, 60, 90, 120)

    fun hzLabel(v: Int): String = if (v == 0) "AUTO" else "$v Hz"

    fun hasSecure(c: Context): Boolean =
        c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    fun anim(c: Context, enable: Boolean): Boolean {
        val v = if (enable) "0" else "1"
        if (Sh.ready()) {
            return animKeys.map { Sh.ok("settings put global $it $v") }.all { it }
        }
        if (hasSecure(c)) {
            return try {
                animKeys.forEach { Settings.Global.putFloat(c.contentResolver, it, v.toFloat()) }
                true
            } catch (e: Throwable) { false }
        }
        return false
    }

    fun hz(c: Context, v: Int): Boolean {
        if (!Sh.ready()) return false
        val a = if (v == 0) Sh.ok("settings delete system peak_refresh_rate")
        else Sh.ok("settings put system peak_refresh_rate $v")
        val b = if (v == 0) Sh.ok("settings delete system min_refresh_rate")
        else Sh.ok("settings put system min_refresh_rate $v")
        if (a && b) Store.setInt(c, "hz", v)
        return a && b
    }

    fun touch(c: Context, enable: Boolean): Boolean {
        val lp = if (enable) 200 else 400
        val mp = if (enable) 200 else 300
        if (Sh.ready()) {
            val a = Sh.ok("settings put secure long_press_timeout $lp")
            val b = Sh.ok("settings put secure multi_press_timeout $mp")
            if (a && b) Store.setBool(c, "touch", enable)
            return a && b
        }
        if (hasSecure(c)) {
            return try {
                Settings.Secure.putInt(c.contentResolver, "long_press_timeout", lp)
                Settings.Secure.putInt(c.contentResolver, "multi_press_timeout", mp)
                Store.setBool(c, "touch", enable)
                true
            } catch (e: Throwable) { false }
        }
        return false
    }

    fun freeMb(c: Context): Long {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / 1048576
    }

    // Jalankan di thread background. Hasil: (sebelum, sesudah) dalam MB
    fun clean(c: Context): Pair<Long, Long>? {
        if (!Sh.ready()) return null
        val before = freeMb(c)
        Sh.run("am kill-all")
        Thread.sleep(1200)
        return Pair(before, freeMb(c))
    }

    fun shot(): Boolean =
        Sh.ok("mkdir -p /sdcard/Pictures/OptimezRiff; screencap -p /sdcard/Pictures/OptimezRiff/Riff_\$(date +%Y%m%d_%H%M%S).png")

    fun recording(): Boolean {
        val r = Sh.run("pidof screenrecord")
        return r.first == 0 && r.second.isNotEmpty()
    }

    fun recStart(): Boolean =
        Sh.spawn("mkdir -p /sdcard/Movies/OptimezRiff; screenrecord --time-limit 180 /sdcard/Movies/OptimezRiff/Riff_\$(date +%Y%m%d_%H%M%S).mp4 >/dev/null 2>&1")

    fun recStop(): Boolean = Sh.ok("kill -2 \$(pidof screenrecord)")

    fun ping(): String = try {
        val sk = Socket()
        val st = System.nanoTime()
        sk.connect(InetSocketAddress("1.1.1.1", 53), 1500)
        val ms = (System.nanoTime() - st) / 1_000_000
        sk.close()
        "$ms"
    } catch (e: Throwable) { "--" }
}
