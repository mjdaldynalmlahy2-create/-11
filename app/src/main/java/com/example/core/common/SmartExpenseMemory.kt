package com.example.core.common

import com.example.core.database.ExpenseEntity

data class RankedItemSuggestion(
    val itemName: String,
    val itemKey: String,
    val categoryGroup: String,
    val usageCount: Int,
    val lastSpentAt: Long,
    val distinctDays: Int = 1
) {
    val recurringScore: Int get() = distinctDays * 3 + usageCount
}

data class ExpenseContextPrediction(
    val suggestedCategoryGroup: String,
    val recommendedBeneficiary: String?,
    val beneficiaryOptions: List<String>,
    val quickAmountsMinor: List<Long>,
    val topItems: List<String> = emptyList(),
    val topCategories: List<String> = emptyList(),
    val topNotes: List<String> = emptyList(),
    val globalQuickAmountsMinor: List<Long> = emptyList()
)

object SmartExpenseMemory {
    private const val DAY_MILLIS = 86_400_000L
    val DEFAULT_BENEFICIARIES = listOf("المنزل", "الأب", "الأم", "الأولاد", "السيارة", "مشترك")
    val UNIVERSAL_QUICK_AMOUNTS_MINOR = listOf(
        50_000L,    // 500
        100_000L,   // 1,000
        200_000L,   // 2,000
        500_000L,   // 5,000
        1_000_000L  // 10,000
    )

    /**
     * Ranks item suggestions immediately from the very first character typed,
     * prioritizing daily/recurring items first (distinct days * 3 + total frequency), then recency.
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
                }.thenByDescending { it.recurringScore }
                    .thenByDescending { it.usageCount }
                    .thenByDescending { it.lastSpentAt }
            ).take(limit)
        }

        val trimmedRaw = query.trim()
        val prefixMatches = mutableListOf<RankedItemSuggestion>()
        val containsMatches = mutableListOf<RankedItemSuggestion>()

        for (item in grouped) {
            if (item.itemName.trim() == trimmedRaw) continue
            val normName = item.itemKey
            when {
                normName.startsWith(normQuery) -> prefixMatches.add(item)
                normName.contains(normQuery) -> containsMatches.add(item)
            }
        }

        val comparator = compareByDescending<RankedItemSuggestion> { it.recurringScore }
            .thenByDescending { it.usageCount }
            .thenByDescending {
                normSelectedCat.isNotBlank() &&
                    ArabicTextUtils.normalizeArabic(it.categoryGroup) == normSelectedCat
            }
            .thenByDescending { it.lastSpentAt }

        return (prefixMatches.sortedWith(comparator) + containsMatches.sortedWith(comparator))
            .take(limit)
    }

    /**
     * Computes predictive context for recurring entries across all 5 fields:
     * - Item, Category, Amount, Beneficiary, Note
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

        val contextTopBeneficiaries = rankByDailyAndFrequency(primaryContext) { it.beneficiary.trim() }
        val globalTopBeneficiaries = rankByDailyAndFrequency(existingExpenses) { it.beneficiary.trim() }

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

        val topItems = buildItemStats(existingExpenses)
            .sortedWith(
                compareByDescending<RankedItemSuggestion> { it.recurringScore }
                    .thenByDescending { it.lastSpentAt }
            )
            .map { it.itemName }
            .distinct()
            .take(10)

        val topCategories = buildList {
            if (historyCategory.isNotBlank()) add(historyCategory)
            addAll(
                rankByDailyAndFrequency(existingExpenses) {
                    it.categoryGroup.ifBlank { CategoryIconMapper.inferCategoryGroup(it.itemName) }.trim()
                }
            )
            addAll(CategoryIconMapper.CATEGORY_GROUPS.map { it.name })
        }.distinct().take(10)

        val latestAmount = primaryContext.firstOrNull { it.amountMinor > 0L }?.amountMinor
        val frequentAmounts = rankAmountsByDailyAndFrequency(primaryContext)
        val quickAmounts = buildList {
            latestAmount?.let { add(it) }
            addAll(frequentAmounts)
        }.distinct().take(5)

        val globalFrequentAmounts = rankAmountsByDailyAndFrequency(existingExpenses)
        val globalQuickAmounts = buildList {
            addAll(quickAmounts)
            addAll(globalFrequentAmounts)
            addAll(UNIVERSAL_QUICK_AMOUNTS_MINOR)
        }.distinct().take(8)

        val contextNotes = rankByDailyAndFrequency(primaryContext) {
            it.notes.trim().takeIf { n -> n.isNotBlank() && n.length <= 40 }.orEmpty()
        }
        val globalNotes = rankByDailyAndFrequency(existingExpenses) {
            it.notes.trim().takeIf { n -> n.isNotBlank() && n.length <= 40 }.orEmpty()
        }
        val topNotes = (contextNotes + globalNotes).distinct().take(8)

        return ExpenseContextPrediction(
            suggestedCategoryGroup = suggestedCategory,
            recommendedBeneficiary = latestBeneficiary,
            beneficiaryOptions = beneficiaryOptions,
            quickAmountsMinor = quickAmounts,
            topItems = topItems,
            topCategories = topCategories,
            topNotes = topNotes,
            globalQuickAmountsMinor = globalQuickAmounts
        )
    }

    fun collectDistinctCategories(existingExpenses: List<ExpenseEntity>): List<String> {
        val fromHistory = rankByDailyAndFrequency(existingExpenses) { it.categoryGroup.trim() }
        val defaults = CategoryIconMapper.CATEGORY_GROUPS.map { it.name }
        return (fromHistory + defaults).distinct()
    }

    private fun rankByDailyAndFrequency(
        expenses: List<ExpenseEntity>,
        selector: (ExpenseEntity) -> String
    ): List<String> {
        if (expenses.isEmpty()) return emptyList()
        data class Stat(var count: Int = 0, val days: HashSet<Long> = HashSet(), var latestAt: Long = 0L)
        val stats = LinkedHashMap<String, Stat>()
        for (exp in expenses) {
            val value = selector(exp)
            if (value.isBlank()) continue
            val st = stats.getOrPut(value) { Stat() }
            st.count++
            st.days.add(exp.spentAt / DAY_MILLIS)
            if (exp.spentAt > st.latestAt) st.latestAt = exp.spentAt
        }
        return stats.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Stat>> { it.value.days.size * 3 + it.value.count }
                    .thenByDescending { it.value.latestAt }
            )
            .map { it.key }
    }

    private fun rankAmountsByDailyAndFrequency(expenses: List<ExpenseEntity>): List<Long> {
        if (expenses.isEmpty()) return emptyList()
        data class Stat(var count: Int = 0, val days: HashSet<Long> = HashSet(), var latestAt: Long = 0L)
        val stats = LinkedHashMap<Long, Stat>()
        for (exp in expenses) {
            val amt = exp.amountMinor
            if (amt <= 0L) continue
            val st = stats.getOrPut(amt) { Stat() }
            st.count++
            st.days.add(exp.spentAt / DAY_MILLIS)
            if (exp.spentAt > st.latestAt) st.latestAt = exp.spentAt
        }
        return stats.entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, Stat>> { it.value.days.size * 3 + it.value.count }
                    .thenByDescending { it.value.latestAt }
            )
            .map { it.key }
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
            val distinctDays = list.mapTo(HashSet()) { it.spentAt / DAY_MILLIS }.size.coerceAtLeast(1)
            RankedItemSuggestion(
                itemName = latest.itemName,
                itemKey = key,
                categoryGroup = cat,
                usageCount = list.size,
                lastSpentAt = latest.spentAt,
                distinctDays = distinctDays
            )
        }
    }
}
