package com.example.domain

import com.example.core.common.ArabicTextUtils
import com.example.core.database.ExpenseEntity
import kotlin.math.abs

enum class DuplicateLevel(val labelArabic: String) {
    ID_MATCH("ID متطابق"),
    UUID_MATCH("UUID متطابق"),
    CONTENT_MATCH("بيانات متطابقة تماماً"),
    NEAR_TIME_MATCH("إدخال متكرر قريب"),
    NONE("عنصر جديد")
}

data class DuplicateCheckResult(
    val level: DuplicateLevel,
    val matchedExpense: ExpenseEntity? = null
)

data class DuplicateGroup(
    val level: DuplicateLevel,
    val key: String,
    val items: List<ExpenseEntity>
)

data class SmartCorrectionSuggestion(
    val pairKey: String,
    val olderOrMinorName: String,
    val targetCanonicalName: String,
    val normalizedKey: String,
    val countA: Int,
    val countB: Int
)

object DuplicateDetector {

    fun checkCandidate(
        candidateId: String?,
        candidateUuid: String?,
        itemName: String,
        beneficiary: String,
        amountMinor: Long,
        spentAtMillis: Long,
        existingExpenses: List<ExpenseEntity>
    ): DuplicateCheckResult {
        val normKey = ArabicTextUtils.normalizeArabic(itemName)
        val contentSig = ArabicTextUtils.computeContentSig(normKey, beneficiary, amountMinor, spentAtMillis)

        for (exp in existingExpenses) {
            if (!candidateUuid.isNullOrBlank() && (exp.id == candidateUuid || exp.legacyUuid == candidateUuid)) {
                return DuplicateCheckResult(DuplicateLevel.UUID_MATCH, exp)
            }
            if (!candidateId.isNullOrBlank() && (exp.id == candidateId || exp.legacyId == candidateId)) {
                return DuplicateCheckResult(DuplicateLevel.ID_MATCH, exp)
            }
        }

        val contentMatch = existingExpenses.firstOrNull { it.deletedAt == null && it.contentSig == contentSig }
        if (contentMatch != null) {
            return DuplicateCheckResult(DuplicateLevel.CONTENT_MATCH, contentMatch)
        }

        val nearMatch = existingExpenses.firstOrNull {
            it.deletedAt == null &&
                it.itemKey == normKey &&
                it.amountMinor == amountMinor &&
                abs(it.spentAt - spentAtMillis) <= 120_000L
        }
        if (nearMatch != null) {
            return DuplicateCheckResult(DuplicateLevel.NEAR_TIME_MATCH, nearMatch)
        }

        return DuplicateCheckResult(DuplicateLevel.NONE, null)
    }

    fun findDuplicateGroups(expenses: List<ExpenseEntity>): List<DuplicateGroup> {
        val active = expenses.filter { it.deletedAt == null }
        val groups = mutableListOf<DuplicateGroup>()

        // Level 2: exact contentSig
        active.groupBy { it.contentSig }
            .filter { it.value.size > 1 }
            .forEach { (sig, list) ->
                groups.add(DuplicateGroup(DuplicateLevel.CONTENT_MATCH, sig, list.sortedByDescending { it.createdAt }))
            }

        // Level 3: near-time same itemKey & amount within 2 minutes (not already exact contentSig grouped)
        val alreadyGroupedIds = groups.flatMap { g -> g.items.map { it.id } }.toSet()
        active.filter { it.id !in alreadyGroupedIds }
            .groupBy { "${it.itemKey}|${it.amountMinor}" }
            .values
            .forEach { bucket ->
                if (bucket.size > 1) {
                    val sorted = bucket.sortedBy { it.spentAt }
                    val near = mutableListOf<ExpenseEntity>()
                    for (i in 0 until sorted.size - 1) {
                        if (abs(sorted[i + 1].spentAt - sorted[i].spentAt) <= 120_000L) {
                            if (sorted[i] !in near) near.add(sorted[i])
                            if (sorted[i + 1] !in near) near.add(sorted[i + 1])
                        }
                    }
                    if (near.size > 1) {
                        groups.add(DuplicateGroup(DuplicateLevel.NEAR_TIME_MATCH, "${near.first().itemKey}_${near.first().amountMinor}", near.sortedByDescending { it.createdAt }))
                    }
                }
            }
        return groups
    }

    fun findSmartCorrections(
        expenses: List<ExpenseEntity>,
        ignoredPairKeys: Set<String>
    ): List<SmartCorrectionSuggestion> {
        val active = expenses.filter { it.deletedAt == null }
        val nameCounts = active.groupingBy { it.itemName.trim() }.eachCount()
        val byNormalized = nameCounts.keys.groupBy { ArabicTextUtils.normalizeArabic(it) }

        val suggestions = mutableListOf<SmartCorrectionSuggestion>()
        for ((normKey, variants) in byNormalized) {
            if (normKey.isBlank() || variants.size < 2) continue
            val sortedVariants = variants.sortedByDescending { nameCounts[it] ?: 0 }
            val canonical = sortedVariants.first()
            for (i in 1 until sortedVariants.size) {
                val other = sortedVariants[i]
                val pairKey = listOf(canonical, other).sorted().joinToString("||")
                if (pairKey !in ignoredPairKeys) {
                    suggestions.add(
                        SmartCorrectionSuggestion(
                            pairKey = pairKey,
                            olderOrMinorName = other,
                            targetCanonicalName = canonical,
                            normalizedKey = normKey,
                            countA = nameCounts[other] ?: 0,
                            countB = nameCounts[canonical] ?: 0
                        )
                    )
                }
            }
        }
        return suggestions
    }
}
