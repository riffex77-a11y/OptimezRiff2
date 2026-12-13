package com.optimez.riff

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_BOOT_COMPLETED) return
        if (Store.bool(c, "auto") && Act.hasSecure(c)) {
            if (Store.bool(c, "opt")) Act.anim(c, true)
            if (Store.bool(c, "touch")) Act.touch(c, true)
        }
        if (Store.bool(c, "gs") && Settings.canDrawOverlays(c)) {
            try {
                val s = Intent(c, GameSpaceService::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s) else c.startService(s)
            } catch (e: Throwable) {
            }
        }
    }
}
