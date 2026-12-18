package com.example.wakeup

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.random.Random

class AlarmActivity : Activity() {

    /** How many problems in a row must be solved to stop the alarm. */
    private val needed = 3
    private var solved = 0
    private var answer = 0

    private lateinit var buttons: LinearLayout
    private lateinit var mathBox: LinearLayout
    private lateinit var question: TextView
    private lateinit var progress: TextView
    private lateinit var input: EditText

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.rgb(7, 8, 22)
        window.navigationBarColor = Color.rgb(7, 8, 22)

        val soft = Color.rgb(169, 172, 214)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }
        root.addView(TextView(this).apply {
            text = "WAKE UP"; textSize = 42f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            letterSpacing = 0.15f
        })

        // Step 1: the two main buttons
        buttons = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        buttons.addView(Ui.button(this, "I'm awake (solve math to stop)", true) { showMath() })
        buttons.addView(Ui.button(this, "Snooze 1 hour (locks games & social media)") { snooze() })
        root.addView(buttons)

        // Step 2: the math problem (hidden until "I'm awake" is tapped)
        mathBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        progress = TextView(this).apply {
            textSize = 16f; gravity = Gravity.CENTER; setTextColor(soft)
        }
        question = TextView(this).apply {
            textSize = 34f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        }
        input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Your answer"
            gravity = Gravity.CENTER
            textSize = 26f
            setTextColor(Color.WHITE)
            setHintTextColor(soft)
        }
        mathBox.addView(progress)
        mathBox.addView(question)
        mathBox.addView(input)
        mathBox.addView(Ui.button(this, "Submit", true) { checkAnswer() })
        root.addView(mathBox)

        val frame = FrameLayout(this)
        frame.addView(
            SpaceBackground(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        frame.addView(
            root,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        setContentView(frame)
    }

    private fun showMath() {
        buttons.visibility = View.GONE
        mathBox.visibility = View.VISIBLE
        solved = 0
        newProblem()
    }

    private fun newProblem() {
        val a = Random.nextInt(12, 40)
        val b = Random.nextInt(3, 10)
        val c = Random.nextInt(10, 90)
        answer = a * b + c
        question.text = "$a × $b + $c = ?"
        progress.text = "Solved $solved of $needed"
        input.setText("")
        input.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun checkAnswer() {
        val given = input.text.toString().trim().toIntOrNull()
        if (given == answer) {
            solved++
            if (solved >= needed) {
                dismissAlarm()
            } else {
                newProblem()
            }
        } else {
            solved = 0
            Toast.makeText(this, "Wrong! Starting over", Toast.LENGTH_SHORT).show()
            newProblem()
        }
    }

    private fun stopRinging() {
        AlarmScheduler.cancelTimeout(this)
        stopService(Intent(this, AlarmService::class.java))
    }

    private fun dismissAlarm() {
        stopRinging()
        finish()
    }

    private fun snooze() {
        stopRinging()
        Prefs.startLock(this)
        AlarmScheduler.scheduleSnooze(this, System.currentTimeMillis() + AlarmScheduler.ONE_HOUR)
        finish()
    }

    @Deprecated("Back is disabled while ringing")
    override fun onBackPressed() { /* must choose a button */ }
}
