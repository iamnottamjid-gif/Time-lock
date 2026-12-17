package com.example.wakeup

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object AlarmScheduler {
    const val ACTION_RING = "com.example.wakeup.RING"
    const val ACTION_TIMEOUT = "com.example.wakeup.TIMEOUT"
    private const val RC_DAILY = 1
    private const val RC_TIMEOUT = 2
    private const val RC_SNOOZE = 3
    const val ONE_HOUR = 3_600_000L

    private fun pi(c: Context, rc: Int, action: String): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            c, rc, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun showPi(c: Context) = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )

    private fun setClock(c: Context, at: Long, rc: Int) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPi(c)), pi(c, rc, ACTION_RING))
    }

    fun scheduleDaily(c: Context) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, Prefs.hour(c))
            set(Calendar.MINUTE, Prefs.minute(c))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 1000) add(Calendar.DAY_OF_YEAR, 1)
        }
        setClock(c, cal.timeInMillis, RC_DAILY)
    }

    fun scheduleSnooze(c: Context, at: Long) = setClock(c, at, RC_SNOOZE)

    /** If the alarm is still ringing 1 hour after it started, the lockout begins. */
    fun scheduleTimeout(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + ONE_HOUR,
            pi(c, RC_TIMEOUT, ACTION_TIMEOUT)
        )
    }

    fun cancelTimeout(c: Context) {
        c.getSystemService(AlarmManager::class.java).cancel(pi(c, RC_TIMEOUT, ACTION_TIMEOUT))
    }

    fun cancelDaily(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.cancel(pi(c, RC_DAILY, ACTION_RING))
    }
}
