package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class FamilyExtendedColors(
    val themeSpec: AppThemeSpec,
    val primaryGradient: Brush,
    val safeGreen: Color = AppThemes.SafeGreen,
    val warnAmber: Color = AppThemes.WarnAmber,
    val dangerRed: Color = AppThemes.DangerRed,
    val isDark: Boolean
)

val LocalFamilyColors = staticCompositionLocalOf {
    val def = AppThemes.all.first()
    FamilyExtendedColors(
        themeSpec = def,
        primaryGradient = Brush.linearGradient(listOf(def.primary, def.secondary)),
        isDark = false
    )
}

private val FamilyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun animateThemeColor(target: Color, reduceMotion: Boolean, label: String): Color {
    if (reduceMotion) return target
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = MotionTokens.SlowMs, easing = MotionTokens.LuxuryEasing),
        label = label
    )
    return animated
}

@Composable
private fun animatedColorScheme(target: ColorScheme, reduceMotion: Boolean): ColorScheme {
    if (reduceMotion) return target
    return target.copy(
        primary = animateThemeColor(target.primary, reduceMotion, "c_primary"),
        primaryContainer = animateThemeColor(target.primaryContainer, reduceMotion, "c_primaryContainer"),
        secondary = animateThemeColor(target.secondary, reduceMotion, "c_secondary"),
        secondaryContainer = animateThemeColor(target.secondaryContainer, reduceMotion, "c_secondaryContainer"),
        tertiary = animateThemeColor(target.tertiary, reduceMotion, "c_tertiary"),
        background = animateThemeColor(target.background, reduceMotion, "c_background"),
        onBackground = animateThemeColor(target.onBackground, reduceMotion, "c_onBackground"),
        surface = animateThemeColor(target.surface, reduceMotion, "c_surface"),
        onSurface = animateThemeColor(target.onSurface, reduceMotion, "c_onSurface"),
        surfaceVariant = animateThemeColor(target.surfaceVariant, reduceMotion, "c_surfaceVariant"),
        onSurfaceVariant = animateThemeColor(target.onSurfaceVariant, reduceMotion, "c_onSurfaceVariant")
    )
}

@Composable
fun FamilyExpensesTheme(
    themeId: String = "corporate",
    darkMode: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    fontScale: Float = 1.0f,
    uiZoom: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val reduceMotion = remember(ctx) { MotionTokens.isReducedMotionEnabled(ctx) }
    val spec = AppThemes.find(themeId)
    // The explicit user preference always wins; theme presets must not lock the dark-mode switch.
    val effectiveDark = darkMode

    val rawColorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (effectiveDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (effectiveDark) {
        darkColorScheme(
            primary = spec.primary,
            onPrimary = Color.White,
            primaryContainer = spec.darkCardTint,
            onPrimaryContainer = Color(0xFFF8FAFC),
            secondary = spec.secondary,
            onSecondary = Color.White,
            secondaryContainer = spec.darkSurface,
            onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = spec.accent,
            onTertiary = Color.White,
            background = spec.darkBg,
            onBackground = Color(0xFFF8FAFC),
            surface = spec.darkSurface,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = spec.darkCardTint,
            onSurfaceVariant = Color(0xFFCBD5E1),
            outline = Color(0xFF334155),
            error = AppThemes.DangerRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = spec.primary,
            onPrimary = Color.White,
            primaryContainer = spec.lightCardTint,
            onPrimaryContainer = Color(0xFF0F172A),
            secondary = spec.secondary,
            onSecondary = Color.White,
            secondaryContainer = spec.lightCardTint,
            onSecondaryContainer = Color(0xFF1E293B),
            tertiary = spec.accent,
            onTertiary = Color.White,
            background = spec.lightBg,
            onBackground = Color(0xFF0F172A),
            surface = spec.lightSurface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = spec.lightCardTint,
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFCBD5E1),
            error = AppThemes.DangerRed,
            onError = Color.White
        )
    }

    val colorScheme = animatedColorScheme(rawColorScheme, reduceMotion)

    val extended = FamilyExtendedColors(
        themeSpec = spec,
        primaryGradient = Brush.linearGradient(listOf(colorScheme.primary, colorScheme.secondary)),
        isDark = effectiveDark
    )

    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density * uiZoom.coerceIn(0.5f, 2.0f),
        fontScale = baseDensity.fontScale * fontScale.coerceIn(0.8f, 1.5f)
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides scaledDensity,
        LocalFamilyColors provides extended,
        LocalReduceMotion provides reduceMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FamilyTypography,
            shapes = FamilyShapes,
            content = content
        )
    }
}
