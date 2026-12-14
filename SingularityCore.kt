package com.optimez.riff

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.view.WindowManager
import java.util.Locale

/** Read-only device telemetry shared by the V18 ROG Intelligence modules. */
data class SingularitySnapshot(
    val capturedAt: Long,
    val ramTotalMb: Long?,
    val ramAvailableMb: Long?,
    val ramUsedPercent: Int?,
    val batteryPercent: Int?,
    val batteryTempC: Float?,
    val batteryCurrentMa: Int?,
    val thermalStatus: Int?,
    val storageFreeGb: Float?,
    val storageTotalGb: Float?,
    val shizukuAvailable: Boolean,
    val androidApi: Int,
    val deviceTier: String,
    val socLabel: String,
    val cpuCores: Int,
    val displayModesText: String,
    val networkText: String
)

data class SingularityRecommendation(val severity: Int, val title: String, val detail: String, val action: String)

object SingularityCore {
    @Suppress("DEPRECATION")
    fun sample(context: Context): SingularitySnapshot {
        val c = context.applicationContext
        var total: Long? = null
        var available: Long? = null
        try {
            val info = ActivityManager.MemoryInfo()
            (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
            total = info.totalMem / 1048576L
            available = info.availMem / 1048576L
        } catch (_: Throwable) {}
        val used = if (total != null && available != null && total > 0L)
            (((total - available) * 100L) / total).toInt().coerceIn(0, 100) else null

        var battery: Int? = null
        var temp: Float? = null
        try {
            val intent = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) battery = (level * 100f / scale).toInt().coerceIn(0, 100)
                val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
                if (rawTemp > 0) temp = rawTemp / 10f
            }
        } catch (_: Throwable) {}
        var currentMa: Int? = null
        try {
            val bm = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (battery == null && cap in 0..100) battery = cap
            val cur = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (cur != Int.MIN_VALUE && cur != 0) {
                currentMa = if (kotlin.math.abs(cur) > 20000) cur / 1000 else cur
            }
        } catch (_: Throwable) {}

        val thermal = if (Build.VERSION.SDK_INT >= 29) try {
            (c.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
        } catch (_: Throwable) { null } else null

        var storageFree: Float? = null
        var storageTotal: Float? = null
        try {
            val s = StatFs(Environment.getDataDirectory().path)
            storageFree = s.availableBytes / 1073741824f
            storageTotal = s.totalBytes / 1073741824f
        } catch (_: Throwable) {}

        val tier = when {
            total == null -> "UNKNOWN"
            total >= 10000L -> "FLAGSHIP CLASS"
            total >= 5500L -> "PERFORMANCE CLASS"
            total >= 3000L -> "BALANCED CLASS"
            else -> "ENTRY CLASS"
        }

        val soc = if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL.isNotBlank() && Build.SOC_MODEL != Build.UNKNOWN) {
            "${Build.SOC_MODEL} (${Build.HARDWARE})"
        } else {
            "${Build.BOARD} / ${Build.HARDWARE}"
        }

        val displayModes = try {
            val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val d = wm.defaultDisplay
            val hzSet = d.supportedModes.map { Math.round(it.refreshRate) }.distinct().sorted()
            val dm = c.resources.displayMetrics
            "${dm.widthPixels}x${dm.heightPixels} · ${hzSet.joinToString("/")}Hz"
        } catch (_: Throwable) {
            val dm = c.resources.displayMetrics
            "${dm.widthPixels}x${dm.heightPixels}"
        }

        return SingularitySnapshot(
            System.currentTimeMillis(), total, available, used, battery, temp, currentMa,
            thermal, storageFree, storageTotal, Sh.ready(), Build.VERSION.SDK_INT, tier,
            soc, Cpu.coreCount(), displayModes, Net.summary(c)
        )
    }

    fun recommendations(s: SingularitySnapshot): List<SingularityRecommendation> {
        val out = ArrayList<SingularityRecommendation>()
        val ram = s.ramUsedPercent
        if (ram != null && ram >= 90) out.add(SingularityRecommendation(2, "Memory pressure tinggi", "RAM terpakai $ram%. Tutup aplikasi latar lewat kontrol Android atau OPTIMIZE NOW.", "Pilih profil SEIMBANG / HEMAT dan bersihkan proses."))
        else if (ram != null && ram >= 80) out.add(SingularityRecommendation(1, "RAM mulai padat", "Penggunaan RAM mencapai $ram%.", "Jalankan Boost sebelum masuk game berat."))
        val temp = s.batteryTempC
        if (temp != null && temp >= 42f) out.add(SingularityRecommendation(2, "Baterai panas", String.format(Locale.US, "Suhu baterai %.1f°C.", temp), "Hentikan sesi atau turunkan ke profil HEMAT sampai suhu turun."))
        else if (temp != null && temp >= 39f) out.add(SingularityRecommendation(1, "Suhu meningkat", String.format(Locale.US, "Suhu baterai %.1f°C.", temp), "Pantau suhu dan hindari X-MODE saat mengisi daya."))
        if (s.thermalStatus != null && s.thermalStatus >= 3) out.add(SingularityRecommendation(2, "Thermal framework memberi peringatan", "Android melaporkan thermal status ${s.thermalStatus}.", "Kurangi beban grafis game agar throttling berkurang."))
        if (s.batteryPercent != null && s.batteryPercent <= 15) out.add(SingularityRecommendation(1, "Baterai rendah", "Sisa baterai ${s.batteryPercent}%.", "Aktifkan profil HEMAT atau sambungkan pengisi daya."))
        if (s.storageFreeGb != null && s.storageFreeGb < 2f) out.add(SingularityRecommendation(1, "Penyimpanan hampir penuh", String.format(Locale.US, "Ruang kosong %.1f GB.", s.storageFreeGb), "Bersihkan cache dan tinjau file besar yang tidak diperlukan."))
        if (!s.shizukuAvailable) out.add(SingularityRecommendation(0, "Mode kompatibilitas aktif", "Shizuku tidak aktif. Telemetri baca-saja berjalan normal; kontrol sistem lanjutan terkunci.", "Aktifkan Shizuku bila ingin kontrol Game Mode, Hz, & FPS real-time."))
        if (out.isEmpty()) out.add(SingularityRecommendation(0, "Kondisi optimal untuk X-MODE", "Seluruh indikator suhu, RAM, dan penyimpanan berada di zona aman.", "Siap bermain dengan performa maksimal."))
        return out.sortedByDescending { it.severity }
    }

    fun ouroborosProfile(s: SingularitySnapshot): String {
        if ((s.batteryTempC ?: 0f) >= 42f || (s.thermalStatus ?: 0) >= 4) return "COOLING GUARD"
        if ((s.ramUsedPercent ?: 0) >= 90 || (s.batteryPercent ?: 100) <= 12) return "BALANCED SAFE"
        return "X-MODE READY"
    }

    fun record(context: Context, s: SingularitySnapshot) {
        val row = listOf(s.capturedAt.toString(), s.ramUsedPercent?.toString() ?: "-",
            s.batteryTempC?.let { String.format(Locale.US, "%.1f", it) } ?: "-",
            s.batteryPercent?.toString() ?: "-").joinToString("|")
        val old = Store.str(context, "singularity_history").split('\n').filter { it.isNotBlank() }
        Store.setStr(context, "singularity_history", (old + row).takeLast(240).joinToString("\n"))
    }
}
