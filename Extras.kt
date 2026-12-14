package com.optimez.riff

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build

// FPS nyata dari SurfaceFlinger (butuh Shizuku). Dihitung dari selang waktu frame yang benar-benar
// ditampilkan dalam 1 detik terakhir. Bila datanya basi atau tidak valid hasilnya null (ditampilkan "--"),
// tidak pernah memakai angka lama atau tebakan.
object Fps {
    private class Sample(val fps: Int, val last: Long)

    private var layer: String? = null
    private var layerPkg = ""
    private var layerAt = 0L
    private var failAt = 0L

    fun reset() { layer = null; layerPkg = ""; failAt = 0L }

    private fun sample(l: String): Sample? {
        val r = Sh.run("dumpsys SurfaceFlinger --latency '$l'")
        if (r.first != 0) return null
        val nowNs = System.nanoTime()
        val ts = ArrayList<Long>()
        for (line in r.second.lines().drop(1)) {
            val p = line.trim().split(Regex("\\s+"))
            if (p.size < 3) continue
            val t = p[1].toLongOrNull() ?: continue
            if (t <= 0L || t >= Long.MAX_VALUE / 2) continue
            ts.add(t)
        }
        if (ts.size < 3) return null
        ts.sort()
        val last = ts[ts.size - 1]
        if (nowNs - last > 1_500_000_000L) return null
        val win = ts.filter { it >= last - 1_000_000_000L }
        if (win.size < 3) return null
        val span = last - win[0]
        if (span < 300_000_000L) return null
        val fps = Math.round((win.size - 1) * 1e9 / span).toInt()
        return if (fps in 1..240) Sample(fps, last) else null
    }

    private fun candidates(pkg: String): List<String> {
        val r = Sh.run("dumpsys SurfaceFlinger --list")
        if (r.first != 0) return emptyList()
        return r.second.lines().map { it.trim() }.filter {
            it.contains(pkg) && !it.startsWith("Background for") && !it.startsWith("Bounds for") &&
                !it.contains("Task=") && !it.contains("ActivityRecord") && !it.contains("WindowToken")
        }.distinct().sortedByDescending { if (it.contains("SurfaceView")) 1 else 0 }.take(4)
    }

    private fun resolve(pkg: String): Pair<String, Sample>? {
        var best: Pair<String, Sample>? = null
        for (c in candidates(pkg)) {
            val s = sample(c) ?: continue
            if (best == null || s.fps > best.second.fps) best = Pair(c, s)
        }
        return best
    }

    @Synchronized
    fun read(pkg: String): Int? {
        if (!Sh.ready()) return null
        val now = System.currentTimeMillis()
        val l = layer
        if (l != null && layerPkg == pkg && now - layerAt < 20_000L) {
            val s = sample(l)
            if (s != null) return s.fps
            layer = null
        }
        if (now - failAt < 4_000L) return null
        val r = resolve(pkg)
        if (r == null) { failAt = now; return null }
        layer = r.first
        layerPkg = pkg
        layerAt = now
        return r.second.fps
    }
}

// Pembaca frekuensi CPU nyata (total maks + matriks per-core MHz). Null kalau diblokir sistem & tanpa Shizuku.
object Cpu {
    private var shellAt = 0L
    private var shellVal: Int? = null
    private var coresAt = 0L
    private var coresCache: Pair<IntArray, IntArray>? = null

    private fun coreDirs(): List<java.io.File> {
        val cpuRoot = java.io.File("/sys/devices/system/cpu")
        return cpuRoot.listFiles()
            ?.filter { it.isDirectory && it.name.matches(Regex("cpu\\d+")) }
            ?.sortedBy { it.name.removePrefix("cpu").toIntOrNull() ?: 999 }
            .orEmpty()
    }

    fun coreCount(): Int = maxOf(coreDirs().size, Runtime.getRuntime().availableProcessors())

    fun coresMhz(): Pair<IntArray, IntArray>? {
        val cores = coreDirs()
        if (cores.isNotEmpty()) {
            val cur = IntArray(cores.size)
            val maxA = IntArray(cores.size)
            var okCount = 0
            for (i in cores.indices) {
                try {
                    val v = java.io.File(cores[i], "cpufreq/scaling_cur_freq").readText().trim().toInt()
                    val m = try {
                        java.io.File(cores[i], "cpufreq/cpuinfo_max_freq").readText().trim().toInt()
                    } catch (_: Throwable) { v }
                    if (v > 0) {
                        cur[i] = v / 1000
                        maxA[i] = maxOf(m / 1000, cur[i])
                        okCount++
                    }
                } catch (_: Throwable) {}
            }
            if (okCount > 0) return Pair(cur, maxA)
        }
        if (!Sh.ready()) return null
        val now = System.currentTimeMillis()
        if (now - coresAt < 5000L) return coresCache
        coresAt = now
        val rCur = Sh.run("for d in /sys/devices/system/cpu/cpu[0-9]*; do cat \$d/cpufreq/scaling_cur_freq 2>/dev/null || echo 0; done")
        val rMax = Sh.run("for d in /sys/devices/system/cpu/cpu[0-9]*; do cat \$d/cpufreq/cpuinfo_max_freq 2>/dev/null || echo 0; done")
        val curList = rCur.second.lines().mapNotNull { it.trim().toIntOrNull() }
        val maxList = rMax.second.lines().mapNotNull { it.trim().toIntOrNull() }
        if (curList.isEmpty() || curList.all { it <= 0 }) return null
        val cur = IntArray(curList.size) { (curList[it] / 1000).coerceAtLeast(0) }
        val maxA = IntArray(curList.size) { i ->
            val m = maxList.getOrNull(i)?.div(1000) ?: 0
            maxOf(m, cur[i], 1000)
        }
        coresCache = Pair(cur, maxA)
        return coresCache
    }

    fun maxMhz(): Int? {
        var best = 0
        for (core in coreDirs()) {
            try {
                val v = java.io.File(core, "cpufreq/scaling_cur_freq").readText().trim().toInt()
                if (v > best) best = v
            } catch (_: Throwable) {}
        }
        if (best > 0) return best / 1000
        if (!Sh.ready()) return null
        val now = System.currentTimeMillis()
        if (now - shellAt < 6000L) return shellVal
        shellAt = now
        val r = Sh.run("cat /sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq")
        var b2 = 0
        for (line in r.second.lines()) b2 = maxOf(b2, line.trim().toIntOrNull() ?: 0)
        shellVal = if (b2 > 0) b2 / 1000 else null
        return shellVal
    }
}

// Info jaringan nyata (tipe koneksi, Wi-Fi link speed & kekuatan sinyal RSSI).
object Net {
    @Suppress("DEPRECATION")
    fun summary(c: Context): String {
        return try {
            val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return "Offline"
            val caps = cm.getNetworkCapabilities(net) ?: return "Offline"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                    val wm = c.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    val info = wm?.connectionInfo
                    val rssi = info?.rssi ?: -999
                    val spd = info?.linkSpeed ?: -1
                    buildString {
                        append("Wi-Fi")
                        if (spd > 0) append(" ${spd}Mbps")
                        if (rssi in -120..-1) append(" (${rssi}dBm)")
                    }
                }
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Terhubung"
            }
        } catch (_: Throwable) {
            "Tidak terbaca"
        }
    }
}

// Replay 30 detik terakhir: rekam potongan 15 detik bergilir (3 slot), simpan 2 terbaru.
object Rep {
    private const val D = "/sdcard/Movies/OptimezRiff"

    fun start(): Boolean = Sh.spawn(
        "mkdir -p $D/.buf; echo \$\$ > $D/.buf/pid; i=0; " +
            "while true; do screenrecord --time-limit 15 $D/.buf/seg_\$((i%3)).mp4 >/dev/null 2>&1 || sleep 2; i=\$((i+1)); done"
    )

    fun save(): Boolean {
        val ok = Sh.ok(
            "kill \$(cat $D/.buf/pid) 2>/dev/null; kill -2 \$(pidof screenrecord) 2>/dev/null; sleep 2; " +
                "ts=\$(date +%Y%m%d_%H%M%S); n=1; " +
                "for f in \$(ls -tr $D/.buf/seg_*.mp4 2>/dev/null | tail -2); do cp \$f $D/Replay_\${ts}_\$n.mp4; n=\$((n+1)); done; " +
                "[ \$n -gt 1 ]"
        )
        Sh.ok("rm -f $D/.buf/seg_*.mp4")
        return ok
    }

    fun stop() {
        Sh.ok("kill \$(cat $D/.buf/pid) 2>/dev/null; kill -2 \$(pidof screenrecord) 2>/dev/null; rm -f $D/.buf/seg_*.mp4")
    }
}

// Catatan waktu bermain per hari per game (disimpan di Store "playlog": hari|paket|detik).
object Play {
    private val df = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)

    private fun day(back: Int): String {
        val c = java.util.Calendar.getInstance()
        c.add(java.util.Calendar.DAY_OF_YEAR, -back)
        return df.format(c.time)
    }

    @Synchronized
    fun add(c: Context, pkg: String, secs: Long) {
        if (secs <= 0L) return
        Store.setStr(c, "life_secs", ((Store.str(c, "life_secs").toLongOrNull() ?: 0L) + secs).toString())
        val d = day(0)
        val lines = Store.str(c, "playlog").split("\n").filter { it.isNotBlank() }.toMutableList()
        var found = false
        for (i in lines.indices) {
            val p = lines[i].split("|")
            if (p.size == 3 && p[0] == d && p[1] == pkg) {
                lines[i] = d + "|" + pkg + "|" + ((p[2].toLongOrNull() ?: 0L) + secs)
                found = true
                break
            }
        }
        if (!found) lines.add(d + "|" + pkg + "|" + secs)
        Store.setStr(c, "playlog", lines.takeLast(300).joinToString("\n"))
    }

    @Synchronized
    fun week(c: Context): LongArray {
        val out = LongArray(7)
        val days = (0..6).map { day(it) }
        for (l in Store.str(c, "playlog").split("\n")) {
            val p = l.split("|")
            if (p.size != 3) continue
            val i = days.indexOf(p[0])
            if (i >= 0) out[6 - i] = out[6 - i] + (p[2].toLongOrNull() ?: 0L)
        }
        return out
    }

    @Synchronized
    fun todayTop(c: Context): Pair<String, Long>? {
        val d = day(0)
        var best: Pair<String, Long>? = null
        for (l in Store.str(c, "playlog").split("\n")) {
            val p = l.split("|")
            if (p.size != 3 || p[0] != d) continue
            val s = p[2].toLongOrNull() ?: continue
            val b = best
            if (b == null || s > b.second) best = Pair(p[1], s)
        }
        return best
    }

    @Synchronized
    fun dayLabels(): List<String> {
        val names = "MSSRKJS"
        return (6 downTo 0).map {
            val c = java.util.Calendar.getInstance()
            c.add(java.util.Calendar.DAY_OF_YEAR, -it)
            names[c.get(java.util.Calendar.DAY_OF_WEEK) - 1].toString()
        }
    }

    fun dur(secs: Long): String =
        if (secs >= 3600L) (secs / 3600L).toString() + "j " + ((secs % 3600L) / 60L) + "m" else (secs / 60L).toString() + "m"
}
