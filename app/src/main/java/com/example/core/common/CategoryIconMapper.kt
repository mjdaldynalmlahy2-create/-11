package com.example.core.common

import kotlin.math.abs

object CategoryIconMapper {
    val ICONS = listOf(
        "🛒", "💳", "💰", "📦", "🏷️", "💎", "⭐", "🎁",
        "🧸", "📚", "🍕", "🚗", "🏠", "👗", "🎮", "💊"
    )

    fun iconFor(name: String): String {
        if (name.isBlank()) return ICONS[0]
        var hash = 0
        for (ch in name) {
            hash = 31 * hash + ch.code
        }
        val idx = abs(hash) % ICONS.size
        return ICONS[idx]
    }
}
