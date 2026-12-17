package com.example.wakeup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            AlarmScheduler.ACTION_RING -> {
                if (Prefs.enabled(c)) AlarmScheduler.scheduleDaily(c) // set up tomorrow
                AlarmScheduler.scheduleTimeout(c)
                ContextCompat.startForegroundService(c, Intent(c, AlarmService::class.java))
            }
            AlarmScheduler.ACTION_TIMEOUT -> Prefs.startLock(c) // ignored for 1 hour
        }
    }
}
