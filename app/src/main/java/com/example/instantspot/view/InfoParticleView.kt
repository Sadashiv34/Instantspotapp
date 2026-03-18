package com.example.instantspot.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.random.Random

class InfoParticleView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private class Particle(
        var x: Float,
        var y: Float,
        var width: Float,
        var speed: Float,
        var delay: Long
    )

    private val particles = mutableListOf<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animator: ValueAnimator? = null
    private var progress = 0f

    init {
        // Create 6 random particles like in the web version
        for (i in 0 until 6) {
            particles.add(
                Particle(
                    x = -150f,
                    y = Random.nextFloat(), // relative 0..1
                    width = Random.nextFloat() * 100f + 50f,
                    speed = Random.nextFloat() * 1000f + 500f, // duration in ms
                    delay = (Random.nextFloat() * 2000f).toLong()
                )
            )
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimation()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    private fun startAnimation() {
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        particles.forEachIndexed { index, p ->
            // Calculate individual particle progress based on global animator + delay/speed
            val individualProgress = ((System.currentTimeMillis() + p.delay) % p.speed.toLong()) / p.speed
            val currentX = -p.width + (individualProgress * (w + p.width + 150f))
            val currentY = p.y * h

            // Gradient: transparent -> neon green -> transparent
            val gradient = LinearGradient(
                currentX, currentY, currentX + p.width, currentY,
                intArrayOf(0x0022C55E, 0xFF22C55E.toInt(), 0x0022C55E),
                null, Shader.TileMode.CLAMP
            )
            paint.shader = gradient
            paint.strokeWidth = 2f
            
            canvas.drawLine(currentX, currentY, currentX + p.width, currentY, paint)
        }
    }
}
