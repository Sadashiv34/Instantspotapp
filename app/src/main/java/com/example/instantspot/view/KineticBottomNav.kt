package com.example.instantspot.view

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

/**
 * KineticBottomNav manages the high-end spring physics and glassmorphism transitions
 * for the bottom navigation bar. Translated from the "Kinetic Glass" spec.
 */
class KineticBottomNav(
    private val context: Context,
    private val navActivePill: View,
    private val navActiveNeonLine: View,
    private val navHapticPulse: View,
    private val navAmbientGlow: View,
    private val items: Map<String, NavItemViews>
) {

    data class NavItemViews(
        val root: View,
        val container: LinearLayout,
        val icon: ImageView,
        val text: TextView
    )

    private var activeTab: String? = null

    // Spring Forces
    private val pillSpringX = SpringAnimation(navActivePill, DynamicAnimation.TRANSLATION_X).apply {
        spring = SpringForce().apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM // ~300 as per spec
            dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY // organic feel
        }
    }

    private val neonSpringX = SpringAnimation(navActiveNeonLine, DynamicAnimation.TRANSLATION_X).apply {
        spring = SpringForce().apply {
            stiffness = 400f // snappy projectivity
            dampingRatio = 0.6f
        }
    }

    private val glowSpringX = SpringAnimation(navAmbientGlow, DynamicAnimation.TRANSLATION_X).apply {
        spring = SpringForce().apply {
            stiffness = SpringForce.STIFFNESS_LOW
            dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
        }
    }

    fun selectTab(target: String, animate: Boolean = true) {
        if (activeTab == target) return
        val targetViews = items[target] ?: return

        // Update Colors & States
        items.forEach { (key, views) ->
            val isActive = key == target
            
            // Icon handling
            if (isActive) {
                views.icon.setColorFilter(Color.parseColor("#22C55E"))
                if (animate) {
                    views.container.animate()
                        .scaleX(1.1f)
                        .scaleY(1.1f)
                        .translationY(-4f)
                        .setDuration(300)
                        .start()
                } else {
                    views.container.scaleX = 1.1f
                    views.container.scaleY = 1.1f
                    views.container.translationY = -4f
                }
            } else {
                views.icon.setColorFilter(Color.parseColor("#6B7280"))
                views.container.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .translationY(0f)
                    .setDuration(200)
                    .start()
            }

            // Text handling (Spec: only active shows)
            if (isActive) {
                views.text.visibility = View.VISIBLE
                views.text.alpha = 0f
                views.text.translationY = 10f
                views.text.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(300)
                    .start()
            } else {
                views.text.animate()
                    .alpha(0f)
                    .translationY(10f)
                    .setDuration(200)
                    .withEndAction { views.text.visibility = View.GONE }
                    .start()
            }
        }

        // Spring Projection of the Indicator
        targetViews.root.post {
            // Absolute X center of the target item container
            val targetCenterX = targetViews.root.x + (targetViews.root.width / 2f)
            
            val pillWidth = navActivePill.width
            val targetPillX = targetCenterX - (pillWidth / 2f)
            
            val neonWidth = navActiveNeonLine.width
            val targetNeonX = targetCenterX - (neonWidth / 2f)

            val glowWidth = navAmbientGlow.width
            val targetGlowX = targetCenterX - (glowWidth / 2f)
            
            if (animate) {
                pillSpringX.animateToFinalPosition(targetPillX)
                neonSpringX.animateToFinalPosition(targetNeonX)
                glowSpringX.animateToFinalPosition(targetGlowX)
                
                triggerHapticPulse(targetPillX)
            } else {
                navActivePill.translationX = targetPillX
                navActiveNeonLine.translationX = targetNeonX
                navAmbientGlow.translationX = targetGlowX
            }
        }

        activeTab = target
    }

    private fun triggerHapticPulse(targetX: Float) {
        navHapticPulse.translationX = targetX
        navHapticPulse.scaleX = 0.8f
        navHapticPulse.scaleY = 0.8f
        navHapticPulse.alpha = 0.8f
        
        navHapticPulse.animate()
            .scaleX(2.2f)
            .scaleY(2.2f)
            .alpha(0f)
            .setDuration(500)
            .start()
    }
}
