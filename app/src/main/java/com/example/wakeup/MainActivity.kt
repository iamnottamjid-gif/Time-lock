package com.example.wakeup

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var picker: TimePicker
    private lateinit var spinner: Spinner
    private lateinit var status: TextView
    private val titles = mutableListOf<String>()
    private val uris = mutableListOf<String>()
    private var preview: Ringtone? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        status = TextView(this).apply { textSize = 16f }
        root.addView(status)

        picker = TimePicker(this).apply {
            hour = Prefs.hour(this@MainActivity)
            minute = Prefs.minute(this@MainActivity)
        }
        root.addView(picker)

        loadSounds()
        spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity, android.R.layout.simple_spinner_dropdown_item, titles
            )
            val saved = uris.indexOf(Prefs.sound(this@MainActivity))
            if (saved >= 0) setSelection(saved)
        }
        root.addView(spinner)

        root.addView(button("Preview sound") { previewSound() })
        root.addView(button("Save & turn alarm ON") { save() })
        root.addView(button("Turn alarm OFF") {
            Prefs.setEnabled(this, false)
            AlarmScheduler.cancelDaily(this)
            toast("Alarm off")
        })
        root.addView(button("Test alarm now") {
            sendBroadcast(
                Intent(this, AlarmReceiver::class.java).setAction(AlarmScheduler.ACTION_RING)
            )
        })

        root.addView(TextView(this).apply {
            text = "\nSetup (do all three):"; textSize = 16f
        })
        root.addView(button("1. Allow notifications") {
            if (Build.VERSION.SDK_INT >= 33)
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        root.addView(button("2. Allow full-screen alarm") {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")
                    )
                )
            } else toast("Not needed on this Android version")
        })
        root.addView(button("3. Enable app blocker (Accessibility)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        val left = Prefs.lockUntil(this) - System.currentTimeMillis()
        status.text = buildString {
            append(if (Prefs.enabled(this@MainActivity))
                "Alarm ON: %02d:%02d".format(Prefs.hour(this@MainActivity), Prefs.minute(this@MainActivity))
            else "Alarm OFF")
            if (left > 0) append("\nLOCKED for ${left / 60000} more minutes")
        }
    }

    override fun onPause() {
        preview?.stop()
        super.onPause()
    }

    private fun loadSounds() {
        val rm = RingtoneManager(this)
        rm.setType(
            RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE or
                RingtoneManager.TYPE_NOTIFICATION
        )
        val cur = rm.cursor
        while (cur.moveToNext()) {
            titles += cur.getString(RingtoneManager.TITLE_COLUMN_INDEX)
            uris += rm.getRingtoneUri(cur.position).toString()
        }
    }

    private fun previewSound() {
        preview?.stop()
        val i = spinner.selectedItemPosition
        if (i < 0 || i >= uris.size) return
        preview = RingtoneManager.getRingtone(this, Uri.parse(uris[i])).also { it.play() }
    }

    private fun save() {
        Prefs.setTime(this, picker.hour, picker.minute)
        val i = spinner.selectedItemPosition
        if (i in uris.indices) Prefs.setSound(this, uris[i])
        Prefs.setEnabled(this, true)
        AlarmScheduler.scheduleDaily(this)
        toast("Alarm set for %02d:%02d".format(picker.hour, picker.minute))
        onResume()
    }

    private fun button(label: String, action: () -> Unit) =
        Button(this).apply { text = label; setOnClickListener { action() } }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
