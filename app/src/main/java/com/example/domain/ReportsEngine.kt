package com.example.domain

import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TrendDirection(val arabicLabel: String) {
    INCREASE("زيادة"),
    DECREASE("نقصان"),
    STABLE("مستقر")
}

data class MonthSummary(
    val yearMonth: String,
    val label: String,
    val totalMinor: Long,
    val count: Int,
    val barFraction: Float
)

data class ItemMonthlyTrend(
    val itemKey: String,
    val displayName: String,
    val oldestMinor: Long,
    val newestMinor: Long,
    val changePercent: Double,
    val direction: TrendDirection
)

data class MonthlyComparisonResult(
    val months: List<MonthSummary>,
    val averageMinor: Long,
    val highestMonth: MonthSummary?,
    val lowestMonth: MonthSummary?,
    val peakMonthTop5Items: List<Pair<String, Long>>,
    val itemTrends: List<ItemMonthlyTrend>
)

data class CategoryRankItem(
    val rank: Int,
    val itemKey: String,
    val displayName: String,
    val totalMinor: Long,
    val count: Int,
    val percent: Double
)

object ReportsEngine {

    fun computeMonthlyComparison(expenses: List<ExpenseEntity>): MonthlyComparisonResult? {
        val active = expenses.filter { it.deletedAt == null }
        val byMonth = active.groupBy { DateTimeUtils.yearMonthKey(it.spentAt) }
        if (byMonth.size < 2) return null

        val sortedKeysDesc = byMonth.keys.sortedDescending()
        val last12Keys = sortedKeysDesc.take(12).reversed()
        val maxTotal = last12Keys.maxOf { ym -> byMonth[ym]?.sumOf { it.amountMinor } ?: 0L }.coerceAtLeast(1L)

        val monthSummaries = last12Keys.map { ym ->
            val list = byMonth[ym].orEmpty()
            val total = list.sumOf { it.amountMinor }
            MonthSummary(
                yearMonth = ym,
                label = DateTimeUtils.formatYearMonthLabel(ym),
                totalMinor = total,
                count = list.size,
                barFraction = (total.toFloat() / maxTotal.toFloat()).coerceIn(0f, 1f)
            )
        }

        val allTotals = sortedKeysDesc.map { ym -> byMonth[ym]?.sumOf { it.amountMinor } ?: 0L }
        val avg = if (allTotals.isNotEmpty()) allTotals.sum() / allTotals.size else 0L
        val highest = monthSummaries.maxByOrNull { it.totalMinor }
        val lowest = monthSummaries.minByOrNull { it.totalMinor }

        val peakItems = highest?.let { peak ->
            byMonth[peak.yearMonth].orEmpty()
                .groupBy { it.itemKey }
                .map { (_, list) -> (list.maxByOrNull { it.createdAt }?.itemName ?: "") to list.sumOf { it.amountMinor } }
                .sortedByDescending { it.second }
                .take(5)
        } ?: emptyList()

        // Compare oldest vs newest month for item trends (threshold ±15% per Spec 8.7 & 15.4)
        val oldestKey = sortedKeysDesc.last()
        val newestKey = sortedKeysDesc.first()
        val oldestByItem = byMonth[oldestKey].orEmpty().groupBy { it.itemKey }
        val newestByItem = byMonth[newestKey].orEmpty().groupBy { it.itemKey }
        val allKeys = (oldestByItem.keys + newestByItem.keys).distinct()

        val trends = allKeys.mapNotNull { key ->
            val oldSum = oldestByItem[key]?.sumOf { it.amountMinor } ?: 0L
            val newSum = newestByItem[key]?.sumOf { it.amountMinor } ?: 0L
            if (oldSum == 0L && newSum == 0L) return@mapNotNull null
            val display = newestByItem[key]?.maxByOrNull { it.createdAt }?.itemName
                ?: oldestByItem[key]?.maxByOrNull { it.createdAt }?.itemName
                ?: key
            val pct = if (oldSum > 0L) ((newSum - oldSum).toDouble() / oldSum.toDouble()) * 100.0 else 100.0
            val dir = evaluateMonthlyTrend(oldSum, newSum)
            ItemMonthlyTrend(key, display, oldSum, newSum, pct, dir)
        }.sortedByDescending { abs(it.changePercent) }

        return MonthlyComparisonResult(
            months = monthSummaries,
            averageMinor = avg,
            highestMonth = highest,
            lowestMonth = lowest,
            peakMonthTop5Items = peakItems,
            itemTrends = trends
        )
    }

    fun evaluateMonthlyTrend(oldestMinor: Long, newestMinor: Long): TrendDirection {
        if (oldestMinor <= 0L) return if (newestMinor > 0L) TrendDirection.INCREASE else TrendDirection.STABLE
        val pct = ((newestMinor - oldestMinor).toDouble() / oldestMinor.toDouble()) * 100.0
        return when {
            pct > 15.0 -> TrendDirection.INCREASE
            pct < -15.0 -> TrendDirection.DECREASE
            else -> TrendDirection.STABLE
        }
    }

    fun computeTopCategories(expenses: List<ExpenseEntity>, limit: Int = 10): List<CategoryRankItem> {
        val active = expenses.filter { it.deletedAt == null }
        val grandTotal = active.sumOf { it.amountMinor }.coerceAtLeast(1L)
        return active.groupBy { it.itemKey }
            .entries
            .map { (key, list) ->
                val total = list.sumOf { it.amountMinor }
                val name = list.maxByOrNull { it.createdAt }?.itemName ?: key
                Triple(key, name, list) to total
            }
            .sortedByDescending { it.second }
            .take(limit)
            .mapIndexed { idx, (meta, total) ->
                CategoryRankItem(
                    rank = idx + 1,
                    itemKey = meta.first,
                    displayName = meta.second,
                    totalMinor = total,
                    count = meta.third.size,
                    percent = (total.toDouble() / grandTotal.toDouble()) * 100.0
                )
            }
    }

    fun buildChartSlices(expenses: List<ExpenseEntity>): List<Pair<String, Long>> {
        val ranked = computeTopCategories(expenses, limit = 1000)
        if (ranked.size <= 8) {
            return ranked.map { it.displayName to it.totalMinor }
        }
        val top8 = ranked.take(8).map { it.displayName to it.totalMinor }
        val otherSum = ranked.drop(8).sumOf { it.totalMinor }
        return top8 + ("أخرى" to otherSum)
    }

    /**
     * Spec 8.10 & 15.4: WhatsApp category distribution report with ±10% stability threshold (`|pct| < 10.0`).
     */
    fun buildWhatsAppReport(
        expenses: List<ExpenseEntity>,
        periodLabel: String,
        selectedMonths: Set<String>,
        useArabicDigits: Boolean
    ): String {
        val active = expenses.filter { it.deletedAt == null }
        val grandTotal = active.sumOf { it.amountMinor }
        val sb = StringBuilder()
        sb.append("📊 تقرير توزيع المصاريف — ").append(periodLabel).append("\n")
        sb.append("الإجمالي: ").append(MoneyUtils.formatAmount(grandTotal, useArabicDigits)).append("\n\n")

        val ranked = computeTopCategories(active, limit = Int.MAX_VALUE)
        for (cat in ranked) {
            val icon = CategoryIconMapper.iconFor(cat.displayName)
            val amt = MoneyUtils.formatAmount(cat.totalMinor, useArabicDigits)
            val pct = "${cat.percent.roundToInt()}%"
            sb.append("$icon ${cat.displayName}: $amt ($pct)\n")
        }

        if (selectedMonths.size >= 2) {
            val sortedMonths = selectedMonths.sorted()
            val firstYm = sortedMonths.first()
            val lastYm = sortedMonths.last()
            val firstMap = active.filter { DateTimeUtils.yearMonthKey(it.spentAt) == firstYm }.groupBy { it.itemKey }
            val lastMap = active.filter { DateTimeUtils.yearMonthKey(it.spentAt) == lastYm }.groupBy { it.itemKey }

            val increased = mutableListOf<Pair<String, Double>>()
            val decreased = mutableListOf<Pair<String, Double>>()
            val stable = mutableListOf<Pair<String, Double>>()
            val newItems = mutableListOf<Pair<String, Long>>()

            for ((key, lastList) in lastMap) {
                val lastSum = lastList.sumOf { it.amountMinor }
                val firstSum = firstMap[key]?.sumOf { it.amountMinor } ?: 0L
                val name = lastList.maxByOrNull { it.createdAt }?.itemName ?: key
                if (firstSum == 0L) {
                    newItems.add(name to lastSum)
                } else {
                    val pct = ((lastSum - firstSum).toDouble() / firstSum.toDouble()) * 100.0
                    when {
                        abs(pct) < 10.0 -> stable.add(name to pct)
                        pct > 0.0 -> increased.add(name to pct)
                        else -> decreased.add(name to pct)
                    }
                }
            }

            sb.append("\n📈 مقارنة (${DateTimeUtils.formatYearMonthLabel(firstYm)} ← ${DateTimeUtils.formatYearMonthLabel(lastYm)}):\n")
            if (increased.isNotEmpty()) {
                sb.append("🔺 أعلى 5 زادت:\n")
                increased.sortedByDescending { it.second }.take(5).forEach {
                    sb.append("• ${it.first}: +${it.second.roundToInt()}%\n")
                }
            }
            if (decreased.isNotEmpty()) {
                sb.append("🔻 أعلى 5 نقصت:\n")
                decreased.sortedBy { it.second }.take(5).forEach {
                    sb.append("• ${it.first}: ${it.second.roundToInt()}%\n")
                }
            }
            if (stable.isNotEmpty()) {
                sb.append("➖ أعلى 5 مستقرة:\n")
                stable.sortedBy { abs(it.second) }.take(5).forEach {
                    sb.append("• ${it.first}: ${it.second.roundToInt()}%\n")
                }
            }
            if (newItems.isNotEmpty()) {
                sb.append("🆕 أعلى 3 أصناف جديدة:\n")
                newItems.sortedByDescending { it.second }.take(3).forEach {
                    sb.append("• ${it.first}: ${MoneyUtils.formatAmount(it.second, useArabicDigits)}\n")
                }
            }
        }

        sb.append("\nإعداد: مجد الدين الملاهي")
        return sb.toString()
    }
}
