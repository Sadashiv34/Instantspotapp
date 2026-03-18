package com.example.instantspot.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.animation.LinearInterpolator
import com.google.android.material.button.MaterialButton

class ShimmerButton @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = com.google.android.material.R.attr.materialButtonStyle
) : MaterialButton(context, attrs, defStyleAttr) {

    private var shimmerX = -1f
    private val shimmerPaint = Paint().apply {
        isAntiAlias = true
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }

    private val shimmerAnimator = ValueAnimator.ofFloat(-1f, 1f).apply {
        duration = 1500
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            shimmerX = it.animatedValue as Float
            postInvalidateOnAnimation()
        }
    }

    init {
        // High premium green from the design
        setBackgroundColor(Color.parseColor("#22C55E"))
        setTextColor(Color.BLACK)
        letterSpacing = 0.05f
        shimmerAnimator.start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        // Create the shimmer gradient centered at shimmerX
        val currentX = shimmerX * w * 2 // Scope it across double width to ensure clean entry/exit
        
        val shader = LinearGradient(
            currentX - w/2, 0f, currentX + w/2, 0f,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#4DFFFFFF"), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        shimmerPaint.shader = shader

        // Rotate the gradient slightly for a metallic streak effect
        canvas.save()
        canvas.skew(-0.2f, 0f)
        canvas.drawRect(0f, 0f, w * 1.5f, h, shimmerPaint)
        canvas.restore()
    }
}
