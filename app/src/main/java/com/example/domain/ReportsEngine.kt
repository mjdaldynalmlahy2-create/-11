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

    private class MutableItemStats(
        val key: String,
        var displayName: String,
        var latestCreatedAt: Long,
        var totalMinor: Long = 0L,
        var count: Int = 0
    )

    fun computeMonthlySeries(expenses: List<ExpenseEntity>): List<MonthSummary> {
        val byMonth = HashMap<String, MutableList<ExpenseEntity>>()
        val monthTotals = HashMap<String, Long>()
        for (exp in expenses) {
            if (exp.deletedAt != null) continue
            val ym = DateTimeUtils.yearMonthKey(exp.spentAt)
            byMonth.getOrPut(ym) { ArrayList() }.add(exp)
            monthTotals[ym] = (monthTotals[ym] ?: 0L) + exp.amountMinor
        }
        if (byMonth.isEmpty()) return emptyList()

        val last12Keys = byMonth.keys.sortedDescending().take(12).reversed()
        var maxTotal = 1L
        for (ym in last12Keys) {
            val t = monthTotals[ym] ?: 0L
            if (t > maxTotal) maxTotal = t
        }

        return last12Keys.map { ym ->
            val list = byMonth[ym].orEmpty()
            val total = monthTotals[ym] ?: 0L
            MonthSummary(
                yearMonth = ym,
                label = DateTimeUtils.formatYearMonthLabel(ym),
                totalMinor = total,
                count = list.size,
                barFraction = (total.toFloat() / maxTotal.toFloat()).coerceIn(0f, 1f)
            )
        }
    }

    fun computeMonthlyComparison(expenses: List<ExpenseEntity>): MonthlyComparisonResult? {
        val byMonth = HashMap<String, MutableList<ExpenseEntity>>()
        val monthTotals = HashMap<String, Long>()
        for (exp in expenses) {
            if (exp.deletedAt != null) continue
            val ym = DateTimeUtils.yearMonthKey(exp.spentAt)
            byMonth.getOrPut(ym) { ArrayList() }.add(exp)
            monthTotals[ym] = (monthTotals[ym] ?: 0L) + exp.amountMinor
        }
        if (byMonth.size < 2) return null

        val sortedKeysDesc = byMonth.keys.sortedDescending()
        val last12Keys = sortedKeysDesc.take(12).reversed()
        var maxTotal = 1L
        for (ym in last12Keys) {
            val t = monthTotals[ym] ?: 0L
            if (t > maxTotal) maxTotal = t
        }

        val monthSummaries = last12Keys.map { ym ->
            val list = byMonth[ym].orEmpty()
            val total = monthTotals[ym] ?: 0L
            MonthSummary(
                yearMonth = ym,
                label = DateTimeUtils.formatYearMonthLabel(ym),
                totalMinor = total,
                count = list.size,
                barFraction = (total.toFloat() / maxTotal.toFloat()).coerceIn(0f, 1f)
            )
        }

        var sumAll = 0L
        for (ym in sortedKeysDesc) {
            sumAll += monthTotals[ym] ?: 0L
        }
        val avg = if (sortedKeysDesc.isNotEmpty()) sumAll / sortedKeysDesc.size else 0L
        val highest = monthSummaries.maxByOrNull { it.totalMinor }
        val lowest = monthSummaries.minByOrNull { it.totalMinor }

        val peakItems = highest?.let { peak ->
            val map = HashMap<String, MutableItemStats>()
            for (exp in byMonth[peak.yearMonth].orEmpty()) {
                val existing = map[exp.itemKey]
                if (existing == null) {
                    map[exp.itemKey] = MutableItemStats(exp.itemKey, exp.itemName, exp.createdAt, exp.amountMinor, 1)
                } else {
                    existing.totalMinor += exp.amountMinor
                    existing.count++
                    if (exp.createdAt > existing.latestCreatedAt) {
                        existing.latestCreatedAt = exp.createdAt
                        existing.displayName = exp.itemName
                    }
                }
            }
            map.values
                .sortedByDescending { it.totalMinor }
                .take(5)
                .map { it.displayName to it.totalMinor }
        } ?: emptyList()

        // Compare oldest vs newest month for item trends (threshold ±15% per Spec 8.7 & 15.4)
        val oldestKey = sortedKeysDesc.last()
        val newestKey = sortedKeysDesc.first()
        val oldestStats = HashMap<String, MutableItemStats>()
        for (exp in byMonth[oldestKey].orEmpty()) {
            val s = oldestStats[exp.itemKey]
            if (s == null) {
                oldestStats[exp.itemKey] = MutableItemStats(exp.itemKey, exp.itemName, exp.createdAt, exp.amountMinor, 1)
            } else {
                s.totalMinor += exp.amountMinor
                if (exp.createdAt > s.latestCreatedAt) {
                    s.latestCreatedAt = exp.createdAt
                    s.displayName = exp.itemName
                }
            }
        }
        val newestStats = HashMap<String, MutableItemStats>()
        for (exp in byMonth[newestKey].orEmpty()) {
            val s = newestStats[exp.itemKey]
            if (s == null) {
                newestStats[exp.itemKey] = MutableItemStats(exp.itemKey, exp.itemName, exp.createdAt, exp.amountMinor, 1)
            } else {
                s.totalMinor += exp.amountMinor
                if (exp.createdAt > s.latestCreatedAt) {
                    s.latestCreatedAt = exp.createdAt
                    s.displayName = exp.itemName
                }
            }
        }
        val allKeys = LinkedHashSet<String>(oldestStats.size + newestStats.size)
        allKeys.addAll(oldestStats.keys)
        allKeys.addAll(newestStats.keys)

        val trends = ArrayList<ItemMonthlyTrend>(allKeys.size)
        for (key in allKeys) {
            val oldSt = oldestStats[key]
            val newSt = newestStats[key]
            val oldSum = oldSt?.totalMinor ?: 0L
            val newSum = newSt?.totalMinor ?: 0L
            if (oldSum == 0L && newSum == 0L) continue
            val display = newSt?.displayName ?: oldSt?.displayName ?: key
            val pct = if (oldSum > 0L) ((newSum - oldSum).toDouble() / oldSum.toDouble()) * 100.0 else 100.0
            trends.add(ItemMonthlyTrend(key, display, oldSum, newSum, pct, evaluateMonthlyTrend(oldSum, newSum)))
        }
        trends.sortByDescending { abs(it.changePercent) }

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
        var grandTotalRaw = 0L
        val byItem = HashMap<String, MutableItemStats>()
        for (exp in expenses) {
            if (exp.deletedAt != null) continue
            grandTotalRaw += exp.amountMinor
            val st = byItem[exp.itemKey]
            if (st == null) {
                byItem[exp.itemKey] = MutableItemStats(exp.itemKey, exp.itemName, exp.createdAt, exp.amountMinor, 1)
            } else {
                st.totalMinor += exp.amountMinor
                st.count++
                if (exp.createdAt > st.latestCreatedAt) {
                    st.latestCreatedAt = exp.createdAt
                    st.displayName = exp.itemName
                }
            }
        }
        val grandTotal = grandTotalRaw.coerceAtLeast(1L).toDouble()
        return byItem.values
            .sortedByDescending { it.totalMinor }
            .take(limit)
            .mapIndexed { idx, st ->
                CategoryRankItem(
                    rank = idx + 1,
                    itemKey = st.key,
                    displayName = st.displayName,
                    totalMinor = st.totalMinor,
                    count = st.count,
                    percent = (st.totalMinor.toDouble() / grandTotal) * 100.0
                )
            }
    }

    fun buildChartSlices(expenses: List<ExpenseEntity>): List<Pair<String, Long>> {
        val ranked = computeTopCategories(expenses, limit = 1000)
        if (ranked.size <= 8) {
            return ranked.map { it.displayName to it.totalMinor }
        }
        val top8 = ranked.take(8).map { it.displayName to it.totalMinor }
        var otherSum = 0L
        for (i in 8 until ranked.size) {
            otherSum += ranked[i].totalMinor
        }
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
