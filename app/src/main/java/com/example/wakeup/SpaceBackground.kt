package com.example.wakeup

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Animated space background: glowing nebula, twinkling floating stars, shooting stars. */
class SpaceBackground(context: Context) : View(context) {

    private class Star(
        var x: Float, var y: Float, val r: Float, val v: Float,
        val phase: Float, val color: Int
    )

    private val stars = ArrayList<Star>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val nebPaint1 = Paint()
    private val nebPaint2 = Paint()
    private val d = resources.displayMetrics.density
    private val colors = intArrayOf(
        Color.WHITE, Color.rgb(190, 210, 255), Color.rgb(220, 190, 255)
    )
    private var t = 0f
    private var shootX = 0f
    private var shootY = 0f
    private var shootLife = -1

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        stars.clear()
        for (i in 0 until 110) {
            stars.add(
                Star(
                    Random.nextFloat() * w,
                    Random.nextFloat() * h,
                    (0.6f + Random.nextFloat() * 1.6f) * d,
                    (0.15f + Random.nextFloat() * 0.6f) * d,
                    Random.nextFloat() * 6.28f,
                    colors[i % 3]
                )
            )
        }
        val r1 = w * 0.9f
        nebPaint1.shader = RadialGradient(
            w * 0.2f, h * 0.25f, r1,
            Color.argb(75, 110, 70, 220), Color.argb(0, 110, 70, 220), Shader.TileMode.CLAMP
        )
        val r2 = w * 1.0f
        nebPaint2.shader = RadialGradient(
            w * 0.85f, h * 0.75f, r2,
            Color.argb(60, 40, 110, 230), Color.argb(0, 40, 110, 230), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        t += 0.012f
        c.drawColor(Color.rgb(7, 8, 22))

        c.save()
        c.translate(sin(t) * 20f * d, 0f)
        c.drawRect(-w, -h, 2 * w, 2 * h, nebPaint1)
        c.restore()
        c.save()
        c.translate(cos(t * 0.8f) * 20f * d, 0f)
        c.drawRect(-w, -h, 2 * w, 2 * h, nebPaint2)
        c.restore()

        for (s in stars) {
            s.y -= s.v
            s.x += sin(t + s.phase) * 0.15f
            if (s.y < -5f) {
                s.y = h + 5f
                s.x = Random.nextFloat() * w
            }
            val a = 0.45f + 0.55f * abs(sin(t * 2f + s.phase))
            paint.color = s.color
            paint.alpha = (a * 255).toInt()
            c.drawCircle(s.x, s.y, s.r, paint)
        }

        if (shootLife < 0 && Random.nextFloat() < 0.004f) {
            shootX = w * 0.2f + Random.nextFloat() * w * 0.8f
            shootY = Random.nextFloat() * h * 0.4f
            shootLife = 0
        }
        if (shootLife >= 0) {
            shootX -= 7f * d
            shootY += 3.5f * d
            shootLife++
            paint.color = Color.WHITE
            paint.alpha = (255 * (1f - shootLife / 28f)).toInt().coerceIn(0, 255)
            paint.strokeWidth = 1.5f * d
            c.drawLine(shootX, shootY, shootX + 36f * d, shootY - 18f * d, paint)
            if (shootLife > 28) shootLife = -1
        }

        postInvalidateOnAnimation()
    }
}

/** Shared look for buttons on the space background. */
object Ui {
    fun button(c: Context, label: String, primary: Boolean = false, action: () -> Unit): Button {
        val d = c.resources.displayMetrics.density
        val b = Button(c)
        b.text = label
        b.setAllCaps(false)
        b.textSize = 16f
        b.setTextColor(Color.WHITE)
        b.stateListAnimator = null
        val bg = GradientDrawable()
        bg.cornerRadius = 12f * d
        if (primary) {
            bg.setColor(Color.rgb(109, 74, 255))
        } else {
            bg.setColor(Color.argb(35, 255, 255, 255))
            bg.setStroke(maxOf(1, d.toInt()), Color.argb(90, 255, 255, 255))
        }
        b.background = bg
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = (8 * d).toInt()
        b.layoutParams = lp
        b.setOnClickListener { action() }
        return b
    }
}
