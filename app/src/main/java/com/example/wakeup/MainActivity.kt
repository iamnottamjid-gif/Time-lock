package com.example.wakeup

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var picker: TimePicker
    private lateinit var spinner: Spinner
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var status: TextView
    private val titles = mutableListOf<String>()
    private val uris = mutableListOf<String>()
    private var hasCustom = false
    private var player: MediaPlayer? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.rgb(7, 8, 22)
        window.navigationBarColor = Color.rgb(7, 8, 22)

        // If the app ever crashes, remember why so we can show it next time.
        val oldHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                getSharedPreferences("crash", MODE_PRIVATE).edit()
                    .putString("last", e.stackTraceToString().take(2500)).commit()
            } catch (x: Exception) {
            }
            oldHandler?.uncaughtException(t, e)
        }

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        status = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.rgb(207, 198, 255))
        }
        root.addView(status)

        picker = TimePicker(this).apply {
            hour = Prefs.hour(this@MainActivity)
            minute = Prefs.minute(this@MainActivity)
        }
        root.addView(picker)

        loadSounds()
        // A song the user picked earlier (not one of the built-in sounds)
        val savedSound = Prefs.sound(this)
        if (savedSound != null && !uris.contains(savedSound)) insertCustom(savedSound)

        adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, titles
        )
        spinner = Spinner(this).apply {
            adapter = this@MainActivity.adapter
            val saved = uris.indexOf(savedSound)
            if (saved >= 0) setSelection(saved)
        }
        root.addView(spinner)

        root.addView(button("Preview sound") { previewSound() })
        root.addView(button("Choose a song from my phone") { pickSong() })
        root.addView(button("Save & turn alarm ON", true) { save() })
        root.addView(button("Turn alarm OFF") {
            Prefs.setEnabled(this, false)
            AlarmScheduler.cancelDaily(this)
            toast("Alarm off")
            onResume()
        })
        root.addView(button("Test alarm now") {
            sendBroadcast(
                Intent(this, AlarmReceiver::class.java).setAction(AlarmScheduler.ACTION_RING)
            )
        })

        root.addView(TextView(this).apply {
            text = "\nSetup (do all three):"; textSize = 16f
            setTextColor(Color.rgb(169, 172, 214))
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

        val frame = FrameLayout(this)
        frame.addView(
            SpaceBackground(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        frame.addView(
            ScrollView(this).apply { addView(root) },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        setContentView(frame)

        // Allow reading the phone's built-in sounds
        if (checkSelfPermission(audioPermission()) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(audioPermission()), 2)
        }

        // Show the reason if the last run crashed
        val prefs = getSharedPreferences("crash", MODE_PRIVATE)
        val crash = prefs.getString("last", null)
        if (crash != null) {
            prefs.edit().remove("last").apply()
            AlertDialog.Builder(this)
                .setTitle("Last crash - send this to Claude")
                .setMessage(crash)
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun audioPermission() =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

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
        stopPreview()
        super.onPause()
    }

    private fun loadSounds() {
        try {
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
        } catch (e: Exception) {
            // keep going with whatever was loaded
        }
        if (uris.isEmpty()) {
            titles += "Default alarm sound"
            uris += RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM).toString()
        }
    }

    // ---- custom songs -------------------------------------------------

    private fun displayName(uri: String): String {
        try {
            contentResolver.query(
                Uri.parse(uri), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { c ->
                if (c.moveToFirst()) return c.getString(0)
            }
        } catch (e: Exception) {
        }
        return "My song"
    }

    /** Puts the custom song at the top of the list (replacing an older custom one). */
    private fun insertCustom(uri: String) {
        if (hasCustom) {
            titles.removeAt(0)
            uris.removeAt(0)
        }
        titles.add(0, "★ " + displayName(uri))
        uris.add(0, uri)
        hasCustom = true
    }

    private fun pickSong() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        try {
            startActivityForResult(i, 10)
        } catch (e: Exception) {
            toast("No file picker found on this phone")
        }
    }

    @Deprecated("simple picker result")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 10 && res == RESULT_OK) {
            val u = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) {
            }
            insertCustom(u.toString())
            adapter.notifyDataSetChanged()
            spinner.setSelection(0)
            toast("Song selected - now tap Preview, then Save")
        }
    }

    // ---- preview ------------------------------------------------------

    private fun stopPreview() {
        try {
            player?.stop()
        } catch (e: Exception) {
        }
        try {
            player?.release()
        } catch (e: Exception) {
        }
        player = null
    }

    private fun previewSound() {
        stopPreview()
        val i = spinner.selectedItemPosition
        if (i < 0 || i >= uris.size) return
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@MainActivity, Uri.parse(uris[i]))
                prepare()
                start()
            }
        } catch (e: Exception) {
            stopPreview()
            AlertDialog.Builder(this)
                .setTitle("This sound can't be played")
                .setMessage(e.toString().take(600))
                .setPositiveButton("OK", null)
                .show()
        }
    }

    // ---- save ---------------------------------------------------------

    private fun save() {
        try {
            val h = picker.hour
            val m = picker.minute
            val i = spinner.selectedItemPosition
            if (i in uris.indices) Prefs.setSound(this, uris[i])
            Prefs.setTime(this, h, m)
            Prefs.setEnabled(this, true)
            AlarmScheduler.scheduleDaily(this)
            toast("Alarm set for %02d:%02d".format(h, m))
            onResume()
        } catch (e: Exception) {
            Prefs.setEnabled(this, false)
            AlertDialog.Builder(this)
                .setTitle("Could not set alarm - send this to Claude")
                .setMessage(e.stackTraceToString().take(1500))
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun button(label: String, primary: Boolean = false, action: () -> Unit) =
        Ui.button(this, label, primary, action)

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
