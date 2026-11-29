package com.example.ui.theme

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToInt

/**
 * Section 17.2 ("الفخامة الهادئة") Motion Tokens.
 * Single source of truth for durations, curves, springs, stagger, and reduced-motion rules.
 */
object MotionTokens {
    const val InstantMs = 90
    const val FastMs = 160
    const val NormalMs = 280
    const val EmphasizedMs = 420
    const val SlowMs = 600
    const val HeroMs = 900
    const val OdometerMs = 800
    const val CheckmarkTrimMs = 400
    const val ShimmerCycleMs = 1400
    const val ShineCycleMs = 8000
    const val ShineSweepMs = 1200
    const val MeshCycleMs = 26000
    const val GeometricCycleMs = 120000

    const val StaggerStepMs = 40
    const val MaxStaggerItems = 8

    val LuxuryEasing: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val AccelerateEasing: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    fun <T> softSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.8f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> playfulSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.6f,
        stiffness = Spring.StiffnessMedium
    )

    /** Exit duration is ~70% of enter duration (Section 17.2). */
    fun exitDuration(enterMs: Int): Int = (enterMs * 0.7f).roundToInt().coerceAtLeast(1)

    /** Stagger delay capped at MaxStaggerItems (8 items). */
    fun staggerDelayMs(index: Int): Int =
        index.coerceIn(0, MaxStaggerItems - 1) * StaggerStepMs

    fun isReducedMotionEnabled(context: Context): Boolean {
        val animatorDisabled = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) == 0f
        }.getOrDefault(false)
        if (animatorDisabled) return true

        val powerSave = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isPowerSaveMode == true
        }.getOrDefault(false)
        return powerSave
    }
}

val LocalReduceMotion = staticCompositionLocalOf { false }
