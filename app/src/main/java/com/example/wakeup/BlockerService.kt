package com.example.wakeup

import android.accessibilityservice.AccessibilityService
import android.content.pm.ApplicationInfo
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class BlockerService : AccessibilityService() {

    // Edit this list to match what you want blocked.
    private val socialApps = setOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.snapchat.android",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.pinterest",
        "com.google.android.youtube"
    )

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (System.currentTimeMillis() >= Prefs.lockUntil(this)) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (isBlocked(pkg)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            Toast.makeText(this, "Locked: you missed your wake-up alarm", Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun isBlocked(pkg: String): Boolean {
        if (pkg in socialApps) return true
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            info.category == ApplicationInfo.CATEGORY_GAME ||
                (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        } catch (e: Exception) {
            false
        }
    }

    override fun onInterrupt() {}
}
