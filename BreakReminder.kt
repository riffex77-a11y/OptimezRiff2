package com.optimez.riff

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Pengingat istirahat yang tetap berbunyi saat aplikasi ditutup.
 * Memakai AlarmManager (tanpa izin alarm tepat) + notifikasi. Waktu bunyi bisa bergeser
 * beberapa menit bila Android sedang dalam mode hemat daya (Doze).
 */
object BreakAlarm {
    const val ACTION = "com.optimez.riff.BREAK_DONE"
    const val KEY_END = "tool_timer_end"
    private const val CHANNEL = "riff_break"
    private const val NOTIF_ID = 7701
    private const val REQ = 7702

    private fun pending(c: Context, flags: Int): PendingIntent? {
        val i = Intent(c, BreakReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(c, REQ, i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(c: Context, atWallMs: Long) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(c, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atWallMs, pi)
        } catch (e: Exception) {
            // Alarm gagal dijadwalkan; timer dalam aplikasi tetap berjalan.
        }
    }

    fun cancel(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(c, PendingIntent.FLAG_NO_CREATE)
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    @Suppress("DEPRECATION")
    fun notifyDone(c: Context) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Pengingat istirahat", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val open = PendingIntent.getActivity(
            c, 0,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, CHANNEL) else Notification.Builder(c)
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Waktunya istirahat")
            .setContentText("Timer main selesai. Rehat sebentar, minum, dan regangkan jari.")
            .setAutoCancel(true)
            .setContentIntent(open)
        if (Build.VERSION.SDK_INT < 26) {
            b.setPriority(Notification.PRIORITY_HIGH)
            b.setDefaults(Notification.DEFAULT_ALL)
        }
        try {
            nm.notify(NOTIF_ID, b.build())
        } catch (e: Exception) {
            // Izin notifikasi belum diberikan.
        }
    }
}

class BreakReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != BreakAlarm.ACTION) return
        Store.setStr(context, BreakAlarm.KEY_END, "0")
        BreakAlarm.notifyDone(context)
    }
}
