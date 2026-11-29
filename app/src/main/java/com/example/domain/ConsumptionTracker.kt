package com.example.domain

import com.example.core.common.ArabicTextUtils
import com.example.core.common.DateTimeUtils
import com.example.core.database.ExpenseEntity
import java.util.Locale
import java.util.concurrent.TimeUnit

object ConsumptionTracker {

    private const val CACHE_MAX = 100
    private val CACHE_TTL_MS = TimeUnit.MINUTES.toMillis(5)

    private data class CacheEntry(val days: Int?, val at: Long)

    private val cache = object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>): Boolean {
            return size > CACHE_MAX
        }
    }

    /**
     * Recomputes daysSinceLast, lastPurchaseAt, and tracked flag across ALL months
     * sorted ascending by spentAt, matching Spec 8.4 and 15.4.
     */
    fun calculateAllItemsConsumption(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        cache.clear()
        val sorted = expenses.sortedWith(compareBy<ExpenseEntity> { it.spentAt }.thenBy { it.createdAt })
        val lastByKey = HashMap<String, Long>()
        val updated = ArrayList<ExpenseEntity>(sorted.size)

        for (exp in sorted) {
            val primaryKey = exp.itemKey.lowercase(Locale.ROOT)
            val subItems = ArabicTextUtils.extractItemNames(exp.notes)
                .map { ArabicTextUtils.normalizeArabic(it).lowercase(Locale.ROOT) }
                .filter { it.length >= 2 }

            var previousAt = lastByKey[primaryKey]
            if (previousAt == null) {
                for (sub in subItems) {
                    val candidate = lastByKey[sub]
                    if (candidate != null && (previousAt == null || candidate > previousAt)) {
                        previousAt = candidate
                    }
                }
            }

            val days = previousAt?.let { prev ->
                DateTimeUtils.daysBetweenCalendarDays(prev, exp.spentAt)
            }

            updated.add(
                exp.copy(
                    daysSinceLast = days,
                    lastPurchaseAt = previousAt,
                    tracked = previousAt != null
                )
            )

            lastByKey[primaryKey] = exp.spentAt
            for (sub in subItems) {
                lastByKey[sub] = exp.spentAt
            }
        }
        return updated
    }

    /**
     * Same-month lookup before `spentAt` (strict `<`) for instant preview on add/edit (Spec 8.4).
     */
    @Synchronized
    fun findPreviousPurchaseInSameMonth(
        itemName: String,
        spentAt: Long,
        existingExpenses: List<ExpenseEntity>
    ): Int? {
        val normKey = ArabicTextUtils.normalizeArabic(itemName).lowercase(Locale.ROOT)
        if (normKey.isBlank()) return null

        val now = System.currentTimeMillis()
        val cacheKey = "$normKey|${DateTimeUtils.dayKey(spentAt)}"
        cache[cacheKey]?.let { entry ->
            if (now - entry.at <= CACHE_TTL_MS) return entry.days
        }

        val matchingPrev = existingExpenses
            .asSequence()
            .filter { it.deletedAt == null }
            .filter { DateTimeUtils.isSameMonth(it.spentAt, spentAt) && it.spentAt < spentAt }
            .filter { exp ->
                val expKey = exp.itemKey.lowercase(Locale.ROOT)
                val noteNames = ArabicTextUtils.extractItemNames(exp.notes)
                    .map { ArabicTextUtils.normalizeArabic(it).lowercase(Locale.ROOT) }
                expKey.contains(normKey) || normKey.contains(expKey) ||
                    noteNames.any { it.contains(normKey) || normKey.contains(it) }
            }
            .maxByOrNull { it.spentAt }

        val days = matchingPrev?.let { DateTimeUtils.daysBetweenCalendarDays(it.spentAt, spentAt) }
        cache[cacheKey] = CacheEntry(days, now)
        return days
    }

    fun formatRepeatBadge(daysSinceLast: Int): String {
        val daysText = when (daysSinceLast) {
            1 -> "يوم واحد"
            2 -> "يومين"
            else -> "$daysSinceLast أيام"
        }
        return "⚡ صنف مكرر - آخر شراء منذ: $daysText"
    }
}
