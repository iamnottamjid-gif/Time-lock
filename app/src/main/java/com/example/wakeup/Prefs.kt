package com.example.wakeup

import android.content.Context

object Prefs {
    /** How long games/social apps stay blocked after a missed or snoozed alarm. */
    const val LOCK_HOURS = 6L

    private fun sp(c: Context) = c.getSharedPreferences("wakeup", Context.MODE_PRIVATE)

    fun enabled(c: Context) = sp(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("enabled", v).apply()

    fun hour(c: Context) = sp(c).getInt("hour", 7)
    fun minute(c: Context) = sp(c).getInt("minute", 0)
    fun setTime(c: Context, h: Int, m: Int) =
        sp(c).edit().putInt("hour", h).putInt("minute", m).apply()

    fun sound(c: Context): String? = sp(c).getString("sound", null)
    fun setSound(c: Context, uri: String) = sp(c).edit().putString("sound", uri).apply()

    fun lockUntil(c: Context) = sp(c).getLong("lockUntil", 0L)
    fun startLock(c: Context) = sp(c).edit()
        .putLong("lockUntil", System.currentTimeMillis() + LOCK_HOURS * 3_600_000L).apply()
}
