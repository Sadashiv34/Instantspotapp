package com.example.instantspot.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

class LeaderboardBackgroundView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var pulseAlpha = 0.1f
    private var pulseScale = 1.0f

    private val glowPaint = Paint().apply {
        isAntiAlias = true
    }

    private val scanlinePaint = Paint().apply {
        style = Paint.Style.FILL
    }

    private val pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 8000
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            val fraction = it.animatedValue as Float
            pulseAlpha = 0.1f + (fraction * 0.05f)
            pulseScale = 1.0f + (fraction * 0.2f)
            postInvalidateOnAnimation()
        }
    }

    init {
        pulseAnimator.start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Dark Sector Base
        canvas.drawColor(Color.parseColor("#050505"))

        // 2. Animated Ambient Glows
        drawGlow(canvas, w * 0.25f, h * 0.1f, w * 0.6f, pulseAlpha, pulseScale)
        drawGlow(canvas, w * 0.75f, h * 0.75f, w * 0.8f, pulseAlpha * 0.5f, 1.2f - (pulseScale - 1f))

        // 3. Scanline HUD Overlay
        drawScanlines(canvas, w, h)
    }

    private fun drawGlow(canvas: Canvas, x: Float, y: Float, radius: Float, alpha: Float, scale: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(scale, scale)
        
        val actualRadius = radius * 0.8f
        val gradient = RadialGradient(
            0f, 0f, actualRadius,
            intArrayOf(Color.parseColor("#3322C55E"), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        glowPaint.shader = gradient
        glowPaint.alpha = (alpha * 255).toInt()
        
        canvas.drawCircle(0f, 0f, actualRadius, glowPaint)
        canvas.restore()
    }

    private fun drawScanlines(canvas: Canvas, w: Float, h: Float) {
        val lineSpacing = 16f // 4px * density roughly
        var y = 0f
        scanlinePaint.color = Color.BLACK
        scanlinePaint.alpha = 8 // ~0.03 opacity
        
        while (y < h) {
            canvas.drawRect(0f, y, w, y + 4f, scanlinePaint)
            y += lineSpacing
        }
    }
}
