package com.optimez.riff

// Perkiraan FPS aplikasi di depan lewat SurfaceFlinger (butuh Shizuku). Bisa gagal di sebagian game/HP.
object Fps {
    private var layer: String? = null
    private var layerPkg = ""
    private var layerAt = 0L

    fun read(pkg: String): Int? {
        if (!Sh.ready()) return null
        val now = System.currentTimeMillis()
        if (layer == null || layerPkg != pkg || now - layerAt > 15000) {
            val r = Sh.run("dumpsys SurfaceFlinger --list | grep '$pkg'")
            val lines = r.second.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.contains("Background for") }
            layer = lines.firstOrNull { it.contains("SurfaceView") } ?: lines.firstOrNull()
            layerPkg = pkg
            layerAt = now
        }
        val l = layer ?: return null
        val r2 = Sh.run("dumpsys SurfaceFlinger --latency '$l'")
        if (r2.first != 0) return null
        val ts = ArrayList<Long>()
        for (line in r2.second.lines().drop(1)) {
            val p = line.trim().split(Regex("\\s+"))
            if (p.size >= 3) {
                val t = p[1].toLongOrNull() ?: continue
                if (t > 0L && t < Long.MAX_VALUE / 2) ts.add(t)
            }
        }
        if (ts.size < 2) return null
        val mx = ts.max()
        val n = ts.count { it > mx - 1_000_000_000L }
        return if (n in 1..240) n else null
    }
}

// Frekuensi CPU tertinggi (MHz). Null kalau HP tidak mengizinkan membaca.
object Cpu {
    fun maxMhz(): Int? {
        var best = 0
        for (i in 0..11) {
            try {
                val v = java.io.File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq").readText().trim().toInt()
                if (v > best) best = v
            } catch (e: Throwable) {}
        }
        if (best == 0 && Sh.ready()) {
            val r = Sh.run("cat /sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq")
            for (line in r.second.lines()) best = maxOf(best, line.trim().toIntOrNull() ?: 0)
        }
        return if (best > 0) best / 1000 else null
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
