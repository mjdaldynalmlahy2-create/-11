package com.example.domain

import android.util.Base64
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBudgetEntity
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class BudgetHealthStatus { SAFE, WARNING, DANGER }

data class ItemBudgetEvaluation(
    val itemKey: String,
    val displayName: String,
    val spentMinor: Long,
    val effectiveBudgetMinor: Long,
    val percent: Int,
    val liquidFraction: Float,
    val status: BudgetHealthStatus,
    val remainingMinor: Long,
    val exceededMinor: Long
) {
    fun statusText(useArabicDigits: Boolean): String {
        return when (status) {
            BudgetHealthStatus.SAFE, BudgetHealthStatus.WARNING -> {
                val rem = MoneyUtils.formatAmount(remainingMinor, useArabicDigits)
                "متبقي $rem"
            }
            BudgetHealthStatus.DANGER -> {
                val exc = MoneyUtils.formatAmount(exceededMinor, useArabicDigits)
                "تجاوز بـ $exc"
            }
        }
    }
}

data class BudgetPlanRow(
    val itemKey: String,
    val displayName: String,
    val totalMinor: Long,
    val activeMonthsCount: Int,
    val suggestedMonthlyMinor: Long
)

data class SharedBudgetPayload(
    val version: Int,
    val month: Int,
    val year: Int,
    val budgetsMajor: Map<String, Long>,
    val timestamp: Long
)

object BudgetCalculator {

    fun evaluate(
        itemKey: String,
        displayName: String,
        spentMinor: Long,
        monthlyBudgetMinor: Long,
        monthsMultiplier: Int = 1
    ): ItemBudgetEvaluation? {
        if (monthlyBudgetMinor <= 0L) return null
        val effectiveBudget = monthlyBudgetMinor * monthsMultiplier.coerceAtLeast(1)
        val percent = ((spentMinor.toDouble() / effectiveBudget.toDouble()) * 100.0).roundToInt()
        val status = when {
            percent < 80 -> BudgetHealthStatus.SAFE
            percent <= 100 -> BudgetHealthStatus.WARNING
            else -> BudgetHealthStatus.DANGER
        }
        val exceeded = (spentMinor - effectiveBudget).coerceAtLeast(0L)
        val remaining = (effectiveBudget - spentMinor).coerceAtLeast(0L)
        return ItemBudgetEvaluation(
            itemKey = itemKey,
            displayName = displayName,
            spentMinor = spentMinor,
            effectiveBudgetMinor = effectiveBudget,
            percent = percent,
            liquidFraction = (percent.coerceIn(0, 100)) / 100f,
            status = status,
            remainingMinor = remaining,
            exceededMinor = exceeded
        )
    }

    fun calculateExceededSummary(
        expensesInScope: List<ExpenseEntity>,
        budgets: Map<String, ItemBudgetEntity>,
        monthsMultiplier: Int = 1
    ): Pair<Long, Int> {
        val grouped = expensesInScope.groupBy { it.itemKey }
        var exceededTotal = 0L
        var exceededCount = 0
        for ((key, budget) in budgets) {
            if (budget.monthlyBudgetMinor <= 0L) continue
            val spent = grouped[key]?.sumOf { it.amountMinor } ?: 0L
            val eval = evaluate(key, budget.displayName, spent, budget.monthlyBudgetMinor, monthsMultiplier)
            if (eval != null && eval.exceededMinor > 0L) {
                exceededTotal += eval.exceededMinor
                exceededCount++
            }
        }
        return exceededTotal to exceededCount
    }

    fun calculateMonthlyPlan(
        expenses: List<ExpenseEntity>,
        upToYearMonth: String? = null
    ): List<BudgetPlanRow> {
        val filtered = if (upToYearMonth.isNullOrBlank()) {
            expenses
        } else {
            expenses.filter { DateTimeUtils.yearMonthKey(it.spentAt) <= upToYearMonth }
        }
        return filtered.groupBy { it.itemKey }
            .map { (key, list) ->
                val display = list.maxByOrNull { it.createdAt }?.itemName ?: key
                val total = list.sumOf { it.amountMinor }
                val months = list.map { DateTimeUtils.yearMonthKey(it.spentAt) }.distinct().size.coerceAtLeast(1)
                val avg = (total.toDouble() / months.toDouble()).roundToLong()
                BudgetPlanRow(
                    itemKey = key,
                    displayName = display,
                    totalMinor = total,
                    activeMonthsCount = months,
                    suggestedMonthlyMinor = avg
                )
            }
            .sortedByDescending { it.suggestedMonthlyMinor }
            .take(20)
    }

    fun encodeShareLink(
        month: Int,
        year: Int,
        budgetsMajor: Map<String, Long>,
        timestamp: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("v", 1)
            put("m", month)
            put("y", year)
            put("b", JSONObject().apply {
                budgetsMajor.forEach { (k, v) -> put(k, v) }
            })
            put("t", timestamp)
        }
        val encoded = Base64.encodeToString(
            root.toString().toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "familyexpenses://budget?d=$encoded"
    }

    private const val MAX_SHARE_LINK_CHARS = 65_536
    private const val MAX_SHARE_BUDGET_ITEMS = 500

    fun decodeShareLink(rawLinkOrToken: String): SharedBudgetPayload? {
        val trimmed = rawLinkOrToken.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_SHARE_LINK_CHARS) return null
        val token = when {
            trimmed.contains("?d=") -> trimmed.substringAfter("?d=").substringBefore("&")
            trimmed.contains("&d=") -> trimmed.substringAfter("&d=").substringBefore("&")
            trimmed.contains("?budget=") -> trimmed.substringAfter("?budget=").substringBefore("&")
            trimmed.contains("&budget=") -> trimmed.substringAfter("&budget=").substringBefore("&")
            else -> trimmed
        }
        if (token.isEmpty() || token.length > MAX_SHARE_LINK_CHARS) return null
        return try {
            val decodedBytes = try {
                Base64.decode(token, Base64.URL_SAFE or Base64.NO_WRAP)
            } catch (_: Exception) {
                Base64.decode(token, Base64.DEFAULT)
            }
            val json = JSONObject(String(decodedBytes, Charsets.UTF_8))
            val bObj = json.optJSONObject("b") ?: return null
            val map = linkedMapOf<String, Long>()
            val keys = bObj.keys()
            while (keys.hasNext() && map.size < MAX_SHARE_BUDGET_ITEMS) {
                val k = keys.next()
                val v = bObj.optLong(k, 0L)
                if (v >= 0L) map[k] = v
            }
            SharedBudgetPayload(
                version = json.optInt("v", 1),
                month = json.optInt("m", 1),
                year = json.optInt("y", 2026),
                budgetsMajor = map,
                timestamp = json.optLong("t", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }
}
