package com.example.instantspot.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * A small circular view that renders a pulsing neon-green dot,
 * matching the SCANNING SECTOR indicator on the web app.
 */
class PulsingDotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val dotColor = Color.parseColor("#22C55E")
    private val ringColor = Color.parseColor("#3322C55E")

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dotColor
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ringColor
        style = Paint.Style.FILL
    }

    private var ringScale = 1f
    private var ringAlpha = 1f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1400
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            val t = anim.animatedValue as Float
            ringScale = 1f + t * 1.8f
            ringAlpha = (1f - t).coerceAtLeast(0f)
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val baseRadius = minOf(cx, cy)

        // Draw pulsing ring
        ringPaint.alpha = (ringAlpha * 80).toInt()
        canvas.drawCircle(cx, cy, baseRadius * ringScale, ringPaint)

        // Draw solid dot
        dotPaint.alpha = 255
        canvas.drawCircle(cx, cy, baseRadius * 0.6f, dotPaint)
    }
}
