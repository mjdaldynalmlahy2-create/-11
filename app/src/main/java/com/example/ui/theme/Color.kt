package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class AppThemeSpec(
    val id: String,
    val arabicName: String,
    val emoji: String,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val lightBg: Color,
    val lightSurface: Color,
    val lightCardTint: Color,
    val darkBg: Color,
    val darkSurface: Color,
    val darkCardTint: Color,
    val preferDarkDefault: Boolean = false
)

object AppThemes {
    val SafeGreen = Color(0xFF10B981)
    val WarnAmber = Color(0xFFF59E0B)
    val DangerRed = Color(0xFFEF4444)
    val InfoBlue = Color(0xFF3B82F6)

    val all: List<AppThemeSpec> = listOf(
        AppThemeSpec(
            id = "corporate",
            arabicName = "احترافي",
            emoji = "💼",
            primary = Color(0xFF2563EB),
            secondary = Color(0xFF1E40AF),
            accent = Color(0xFF0EA5E9),
            lightBg = Color(0xFFF8FAFC),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFEFF6FF),
            darkBg = Color(0xFF0A0A0A),
            darkSurface = Color(0xFF171717),
            darkCardTint = Color(0xFF1E293B)
        ),
        AppThemeSpec(
            id = "neon",
            arabicName = "نيون",
            emoji = "⚡",
            primary = Color(0xFF06B6D4),
            secondary = Color(0xFFD946EF),
            accent = Color(0xFF22D3EE),
            lightBg = Color(0xFFECFEFF),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFE0F2FE),
            darkBg = Color(0xFF0B0F1A),
            darkSurface = Color(0xFF131B2E),
            darkCardTint = Color(0xFF1E293B)
        ),
        AppThemeSpec(
            id = "nature",
            arabicName = "طبيعي",
            emoji = "🌿",
            primary = Color(0xFF059669),
            secondary = Color(0xFF047857),
            accent = Color(0xFF10B981),
            lightBg = Color(0xFFF0FDF4),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFDCFCE7),
            darkBg = Color(0xFF061611),
            darkSurface = Color(0xFF0E241C),
            darkCardTint = Color(0xFF133328)
        ),
        AppThemeSpec(
            id = "gold",
            arabicName = "ذهبي",
            emoji = "✨",
            primary = Color(0xFFD97706),
            secondary = Color(0xFFB45309),
            accent = Color(0xFFF59E0B),
            lightBg = Color(0xFFFFFBEB),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFFEF3C7),
            darkBg = Color(0xFF161108),
            darkSurface = Color(0xFF241B0D),
            darkCardTint = Color(0xFF332613)
        ),
        AppThemeSpec(
            id = "modern",
            arabicName = "عصري",
            emoji = "🎨",
            primary = Color(0xFF8B5CF6),
            secondary = Color(0xFFEC4899),
            accent = Color(0xFFA78BFA),
            lightBg = Color(0xFFFAF5FF),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFF3E8FF),
            darkBg = Color(0xFF110C1D),
            darkSurface = Color(0xFF1C142E),
            darkCardTint = Color(0xFF281D42)
        ),
        AppThemeSpec(
            id = "night",
            arabicName = "ليلي",
            emoji = "🌙",
            primary = Color(0xFF3B82F6),
            secondary = Color(0xFF1D4ED8),
            accent = Color(0xFF60A5FA),
            lightBg = Color(0xFFF1F5F9),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFE2E8F0),
            darkBg = Color(0xFF090D16),
            darkSurface = Color(0xFF111827),
            darkCardTint = Color(0xFF1F2937),
            preferDarkDefault = true
        ),
        AppThemeSpec(
            id = "nature-calm",
            arabicName = "طبيعي هادئ",
            emoji = "🍃",
            primary = Color(0xFF10B981),
            secondary = Color(0xFF0D9488),
            accent = Color(0xFF34D399),
            lightBg = Color(0xFFF3FBF8),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFD1FAE5),
            darkBg = Color(0xFF0A1916),
            darkSurface = Color(0xFF122723),
            darkCardTint = Color(0xFF1A3631)
        ),
        AppThemeSpec(
            id = "ocean",
            arabicName = "محيطي",
            emoji = "🌊",
            primary = Color(0xFF0EA5E9),
            secondary = Color(0xFF0284C7),
            accent = Color(0xFF38BDF8),
            lightBg = Color(0xFFF0F9FF),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFE0F2FE),
            darkBg = Color(0xFF061622),
            darkSurface = Color(0xFF0D2336),
            darkCardTint = Color(0xFF16324A)
        ),
        AppThemeSpec(
            id = "royal",
            arabicName = "ملكي",
            emoji = "👑",
            primary = Color(0xFF7C3AED),
            secondary = Color(0xFF4F46E5),
            accent = Color(0xFF8B5CF6),
            lightBg = Color(0xFFF5F3FF),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFEDE9FE),
            darkBg = Color(0xFF120B24),
            darkSurface = Color(0xFF1E1338),
            darkCardTint = Color(0xFF2B1C50)
        ),
        AppThemeSpec(
            id = "luxury",
            arabicName = "فخامة",
            emoji = "💎",
            primary = Color(0xFFC59B27),
            secondary = Color(0xFF927012),
            accent = Color(0xFFEAB308),
            lightBg = Color(0xFFFCFBF7),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFFEF9C3),
            darkBg = Color(0xFF12100B),
            darkSurface = Color(0xFF1E1A11),
            darkCardTint = Color(0xFF2D2719)
        ),
        AppThemeSpec(
            id = "prestige",
            arabicName = "ملكي فاخر",
            emoji = "🏛️",
            primary = Color(0xFFB88A2B),
            secondary = Color(0xFF24364B),
            accent = Color(0xFFD8B96E),
            lightBg = Color(0xFFF7F5F0),
            lightSurface = Color(0xFFFFFFFF),
            lightCardTint = Color(0xFFF0E9D8),
            darkBg = Color(0xFF0D1420),
            darkSurface = Color(0xFF172334),
            darkCardTint = Color(0xFF243449)
        )
    )

    fun find(id: String): AppThemeSpec = all.firstOrNull { it.id == id } ?: all.first()
}
