package com.example.core.common

import com.example.core.database.ExpenseEntity

data class RankedItemSuggestion(
    val itemName: String,
    val itemKey: String,
    val categoryGroup: String,
    val usageCount: Int,
    val lastSpentAt: Long
)

data class ExpenseContextPrediction(
    val suggestedCategoryGroup: String,
    val recommendedBeneficiary: String?,
    val beneficiaryOptions: List<String>,
    val quickAmountsMinor: List<Long>
)

object SmartExpenseMemory {
    val DEFAULT_BENEFICIARIES = listOf("المنزل", "الأب", "الأم", "الأولاد", "السيارة", "مشترك")
    val UNIVERSAL_QUICK_AMOUNTS_MINOR = listOf(
        50_000L,    // 500
        100_000L,   // 1,000
        200_000L,   // 2,000
        500_000L,   // 5,000
        1_000_000L  // 10,000
    )

    /**
     * Ranks item suggestions immediately from the very first character typed:
     * 1. Prefix matches (`startsWith`) sorted by highest usage count descending, then recency.
     * 2. Substring matches (`contains`) sorted by highest usage count descending, then recency.
     */
    fun rankItemSuggestions(
        query: String,
        existingExpenses: List<ExpenseEntity>,
        selectedCategory: String = "",
        limit: Int = 8
    ): List<RankedItemSuggestion> {
        val grouped = buildItemStats(existingExpenses)
        if (grouped.isEmpty()) return emptyList()

        val normQuery = ArabicTextUtils.normalizeArabic(query)
        val normSelectedCat = ArabicTextUtils.normalizeArabic(selectedCategory)

        if (normQuery.isEmpty()) {
            return grouped.sortedWith(
                compareByDescending<RankedItemSuggestion> {
                    normSelectedCat.isNotBlank() &&
                        ArabicTextUtils.normalizeArabic(it.categoryGroup) == normSelectedCat
                }.thenByDescending { it.usageCount }
                    .thenByDescending { it.lastSpentAt }
            ).take(limit)
        }

        val trimmedRaw = query.trim()
        val prefixMatches = mutableListOf<RankedItemSuggestion>()
        val containsMatches = mutableListOf<RankedItemSuggestion>()

        for (item in grouped) {
            if (item.itemName.trim() == trimmedRaw) continue
            val normName = item.itemKey
            val sameCategoryBoost = normSelectedCat.isNotBlank() &&
                ArabicTextUtils.normalizeArabic(item.categoryGroup) == normSelectedCat
            when {
                normName.startsWith(normQuery) -> prefixMatches.add(item)
                normName.contains(normQuery) -> containsMatches.add(item)
            }
            @Suppress("UNUSED_EXPRESSION")
            sameCategoryBoost
        }

        val comparator = compareByDescending<RankedItemSuggestion> { it.usageCount }
            .thenByDescending {
                normSelectedCat.isNotBlank() &&
                    ArabicTextUtils.normalizeArabic(it.categoryGroup) == normSelectedCat
            }
            .thenByDescending { it.lastSpentAt }

        return (prefixMatches.sortedWith(comparator) + containsMatches.sortedWith(comparator))
            .take(limit)
    }

    /**
     * Computes predictive context for recurring entries:
     * - Last & top beneficiaries for the matching item (or category fallback)
     * - Suggested category group
     * - Fast one-tap recent/frequent amount shortcuts
     */
    fun predictContextForEntry(
        itemName: String,
        categoryGroup: String,
        existingExpenses: List<ExpenseEntity>
    ): ExpenseContextPrediction {
        val normItem = ArabicTextUtils.normalizeArabic(itemName)
        val normCat = ArabicTextUtils.normalizeArabic(categoryGroup)

        val itemMatches = if (normItem.isNotBlank()) {
            existingExpenses.filter { it.itemKey == normItem }
                .ifEmpty {
                    if (normItem.length >= 2) {
                        existingExpenses.filter { it.itemKey.startsWith(normItem) }
                    } else emptyList()
                }
        } else emptyList()

        val catMatches = if (normCat.isNotBlank()) {
            existingExpenses.filter {
                val resolvedGroup = it.categoryGroup.ifBlank { CategoryIconMapper.inferCategoryGroup(it.itemName) }
                ArabicTextUtils.normalizeArabic(resolvedGroup) == normCat
            }
        } else emptyList()

        val primaryContext = itemMatches.ifEmpty { catMatches }
            .sortedByDescending { it.spentAt.coerceAtLeast(it.createdAt) }

        val latestBeneficiary = primaryContext
            .firstOrNull { it.beneficiary.isNotBlank() }
            ?.beneficiary

        val contextTopBeneficiaries = primaryContext
            .map { it.beneficiary.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }

        val globalTopBeneficiaries = existingExpenses
            .map { it.beneficiary.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }

        val beneficiaryOptions = buildList {
            latestBeneficiary?.let { add(it) }
            addAll(contextTopBeneficiaries)
            addAll(globalTopBeneficiaries)
            addAll(DEFAULT_BENEFICIARIES)
        }.distinct().take(10)

        val historyCategory = itemMatches
            .sortedByDescending { it.spentAt }
            .firstOrNull { it.categoryGroup.isNotBlank() }
            ?.categoryGroup
            .orEmpty()

        val suggestedCategory = when {
            historyCategory.isNotBlank() -> historyCategory
            itemName.isNotBlank() -> CategoryIconMapper.inferCategoryGroup(itemName)
            else -> ""
        }

        val latestAmount = primaryContext.firstOrNull { it.amountMinor > 0L }?.amountMinor
        val frequentAmounts = primaryContext
            .filter { it.amountMinor > 0L }
            .groupingBy { it.amountMinor }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }

        val quickAmounts = buildList {
            latestAmount?.let { add(it) }
            addAll(frequentAmounts)
        }.distinct().take(4)

        return ExpenseContextPrediction(
            suggestedCategoryGroup = suggestedCategory,
            recommendedBeneficiary = latestBeneficiary,
            beneficiaryOptions = beneficiaryOptions,
            quickAmountsMinor = quickAmounts
        )
    }

    fun collectDistinctCategories(existingExpenses: List<ExpenseEntity>): List<String> {
        val fromHistory = existingExpenses
            .mapNotNull { it.categoryGroup.trim().takeIf { g -> g.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
        val defaults = CategoryIconMapper.CATEGORY_GROUPS.map { it.name }
        return (fromHistory + defaults).distinct()
    }

    private fun buildItemStats(existingExpenses: List<ExpenseEntity>): List<RankedItemSuggestion> {
        if (existingExpenses.isEmpty()) return emptyList()
        val byKey = HashMap<String, MutableList<ExpenseEntity>>()
        for (exp in existingExpenses) {
            val key = exp.itemKey.ifBlank { ArabicTextUtils.normalizeArabic(exp.itemName) }
            if (key.isBlank()) continue
            byKey.getOrPut(key) { mutableListOf() }.add(exp)
        }
        return byKey.map { (key, list) ->
            val latest = list.maxByOrNull { it.spentAt.coerceAtLeast(it.createdAt) } ?: list.first()
            val cat = list.sortedByDescending { it.spentAt }
                .firstOrNull { it.categoryGroup.isNotBlank() }
                ?.categoryGroup
                ?: CategoryIconMapper.inferCategoryGroup(latest.itemName)
            RankedItemSuggestion(
                itemName = latest.itemName,
                itemKey = key,
                categoryGroup = cat,
                usageCount = list.size,
                lastSpentAt = latest.spentAt
            )
        }
    }
}
