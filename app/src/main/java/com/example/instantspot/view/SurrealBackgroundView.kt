package com.example.instantspot.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.random.Random

class SurrealBackgroundView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val particles = mutableListOf<Particle>()
    private val particlePaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val corePaint = Paint().apply {
        isAntiAlias = true
        color = Color.WHITE
        style = Paint.Style.STROKE
    }

    private var particlePulse = 1f
    private val particlePulseAnimator = ValueAnimator.ofFloat(0.4f, 1f).apply {
        duration = 3000
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            particlePulse = it.animatedValue as Float
            postInvalidateOnAnimation()
        }
    }

    private var beamPulse = 1f
    private val beamAnimator = ValueAnimator.ofFloat(1f, 1.2f).apply {
        duration = 2000
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            beamPulse = it.animatedValue as Float
            postInvalidateOnAnimation()
        }
    }

    init {
        for (i in 0 until 30) {
            particles.add(Particle(
                Random.nextFloat(),
                Random.nextFloat(),
                Random.nextFloat() * 0.3f + 0.2f, // Opacity between 0.2 and 0.5
                Random.nextFloat() * 0.001f + 0.0005f // Slower, more atmospheric drift
            ))
        }
        beamAnimator.start()
        particlePulseAnimator.start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        // Background - Pure Dark Base
        canvas.drawColor(Color.parseColor("#050505"))

        drawAtmosphericElements(canvas)
        drawParticles(canvas)

        postInvalidateOnAnimation()
    }

    private fun drawAtmosphericElements(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Bottom Ambient Glow (Large Green Radial)
        val bottomGlowPaint = Paint().apply {
            val gradient = RadialGradient(
                w / 2, h * 1.1f, w * 0.8f,
                intArrayOf(Color.parseColor("#3322C55E"), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            shader = gradient
        }
        canvas.drawRect(0f, h * 0.6f, w, h, bottomGlowPaint)

        // 2. Intense Focused Neon Beam (Comet Effect)
        canvas.save()
        // Originating top-left, rotated -35 degrees
        canvas.translate(w * 0.1f, h * -0.15f)
        canvas.rotate(-35f)
        
        val beamW = w * 1.4f
        val beamH = h * 0.5f

        // A. Broad Ambient Glow (Green)
        val ambientPaint = Paint().apply {
            val gradient = LinearGradient(0f, 0f, beamW, 0f,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#3322C55E"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            shader = gradient
            maskFilter = BlurMaskFilter(80f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRect(0f, beamH * 0.4f, beamW, beamH * 0.6f, ambientPaint)

        // B. Skewed Streak (Green Motion Blur)
        canvas.save()
        canvas.skew(-0.45f, 0f)
        val streakPaint = Paint().apply {
            val gradient = LinearGradient(0f, 0f, beamW, 0f,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#994ADE80"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            shader = gradient
            maskFilter = BlurMaskFilter(30f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRect(0f, beamH * 0.48f, beamW, beamH * 0.52f, streakPaint)
        canvas.restore()

        // C. Hot Pulsing Core (White)
        corePaint.strokeWidth = 3f * beamPulse
        val coreGradient = LinearGradient(0f, 0f, beamW, 0f,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#CCFFFFFF"), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        corePaint.shader = coreGradient
        corePaint.maskFilter = BlurMaskFilter(2f, BlurMaskFilter.Blur.NORMAL)
        canvas.drawLine(0f, beamH * 0.5f, beamW, beamH * 0.5f, corePaint)

        canvas.restore()
    }

    private fun drawParticles(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        particles.forEach { p ->
            p.y -= p.speed
            if (p.y < -0.1f) p.y = 1.1f
            
            // Opacity pulsing
            val alpha = (p.alpha * particlePulse * 255).toInt()
            particlePaint.alpha = alpha
            canvas.drawCircle(p.x * w, p.y * h, 2f, particlePaint)
        }
    }

    private class Particle(var x: Float, var y: Float, val alpha: Float, val speed: Float)
}
