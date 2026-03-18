package com.example.instantspot.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.random.Random

class KineticParticleView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val particles = mutableListOf<Particle>()
    private val dataStreams = mutableListOf<DataStream>()
    private val novae = mutableListOf<Nova>()
    
    private val paint = Paint().apply { isAntiAlias = true }
    private val novaPaint = Paint().apply { isAntiAlias = true }
    
    // Intensity scaling (0f to 1f)
    var intensity = 0.3f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    private class Particle(val x: Float, var y: Float, val vx: Float, val vy: Float, val size: Float, val alpha: Int, val color: Int)
    private class DataStream(var x: Float, var y: Float, val speed: Float, val length: Float, val alpha: Int)
    private class Nova(val xFrac: Float, val yFrac: Float, val maxRadius: Float, var phase: Float, val speed: Float)

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 16
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            updateSystems()
            postInvalidateOnAnimation()
        }
    }

    init {
        // Dust Particles
        for (i in 0 until 40) particles.add(createRandomParticle(true))
        
        // Data Streams (Vertical)
        for (i in 0 until 15) {
            dataStreams.add(DataStream(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 10f + 5f, Random.nextFloat() * 100f + 50f, Random.nextInt(30, 80)))
        }

        // Novae (Slow Pulsating Orbs)
        novae.add(Nova(0.8f, 0.2f, 400f, 0f, 0.005f))
        novae.add(Nova(0.2f, 0.8f, 600f, 0.5f, 0.003f))
        
        animator.start()
    }

    private fun createRandomParticle(initial: Boolean = false): Particle {
        val w = width.toFloat().coerceAtLeast(1000f)
        val h = height.toFloat().coerceAtLeast(1000f)
        return Particle(
            if (initial) Random.nextFloat() * w else -10f,
            Random.nextFloat() * h,
            Random.nextFloat() * 1.5f + 0.5f,
            (Random.nextFloat() - 0.5f) * 0.5f,
            Random.nextFloat() * 4f + 2f,
            Random.nextInt(20, 100),
            if (Random.nextBoolean()) Color.parseColor("#22C55E") else Color.WHITE
        )
    }

    private fun updateSystems() {
        if (width == 0 || height == 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val speedMultiplier = 1f + (intensity * 2f)

        // Update Dust
        particles.forEach { p ->
            (p as? Any) // Just to access properties if needed
            // Wait, Kotlin properties are val in the class above, let's fix that if needed.
            // Actually I'll just use a more direct approach in the draw loop update.
        }
        
        // Let's rewrite the update logic inside the loop properly
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        // 1. Draw Novae (Background layer)
        novae.forEach { n ->
            n.phase = (n.phase + n.speed) % 1.0f
            val pulse = (Math.sin(n.phase * 2.0 * Math.PI).toFloat() + 1f) / 2f
            val radius = n.maxRadius * (0.8f + pulse * 0.2f) * (0.5f + intensity * 0.5f)
            
            val gradient = RadialGradient(
                w * n.xFrac, h * n.yFrac, radius,
                intArrayOf(Color.parseColor("#1A22C55E"), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            novaPaint.shader = gradient
            canvas.drawCircle(w * n.xFrac, h * n.yFrac, radius, novaPaint)
        }

        // 2. Draw Data Streams (Parallax layer)
        paint.strokeWidth = 2f
        dataStreams.forEach { s ->
            s.y += s.speed * (0.5f + intensity)
            if (s.y > h) {
                s.y = -s.length
                s.x = Random.nextFloat() * w
            }
            paint.color = Color.parseColor("#22C55E")
            paint.alpha = (s.alpha * (0.3f + intensity * 0.7f)).toInt().coerceIn(0, 255)
            canvas.drawLine(s.x, s.y, s.x, s.y + s.length, paint)
        }

        // 3. Draw Dust Particles
        paint.style = Paint.Style.FILL
        particles.forEachIndexed { i, p ->
            // Re-use properties for update
            val newX = (canvas.matrix.let { m -> 0f } + (System.currentTimeMillis() * 0.05f * p.vx) % (w + 40)) - 20
            val yOffset = Math.sin(System.currentTimeMillis() * 0.001 + i).toFloat() * 20f
            
            paint.color = p.color
            paint.alpha = (p.alpha * (0.4f + intensity * 0.6f)).toInt().coerceIn(0, 255)
            canvas.drawCircle(newX, p.y + yOffset, p.size, paint)
        }
    }
}
