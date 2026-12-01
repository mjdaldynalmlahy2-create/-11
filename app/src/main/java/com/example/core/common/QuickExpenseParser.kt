package com.example.core.common

data class ParsedQuickExpense(
    val itemName: String,
    val amountMinor: Long?,
    val spentAtMillis: Long?,
    val rawText: String
)

object QuickExpenseParser {
    private val FILLER_WORDS = setOf(
        "اشتريت", "شريت", "دفعت", "صرفت", "مبلغ", "بـ", "ب", "بقيمة", "بسعر",
        "ريال", "يمني", "ر.ي", "سعودي", "دولار", "دولاراً", "دولارات", "$",
        "درهم", "درهماً", "درهم إماراتي", "ر.س", "على", "في", "من"
    )

    private val WORD_NUMBERS = mapOf(
        "الف" to 1_000.0, "ألف" to 1_000.0, "الاف" to 1_000.0, "آلاف" to 1_000.0,
        "مليون" to 1_000_000.0,
        "مئة" to 100.0, "مائة" to 100.0, "مئتين" to 200.0,
        "الفين" to 2_000.0, "ألفين" to 2_000.0,
        "ثلاثة" to 3.0, "ثلاث" to 3.0,
        "اربعة" to 4.0, "أربعة" to 4.0,
        "خمسة" to 5.0, "خمس" to 5.0,
        "ستة" to 6.0, "ست" to 6.0,
        "سبعة" to 7.0, "سبع" to 7.0,
        "ثمانية" to 8.0, "ثمان" to 8.0,
        "تسعة" to 9.0, "تسع" to 9.0,
        "عشرة" to 10.0, "عشر" to 10.0
    )

    fun parse(rawInput: String, referenceMillis: Long = System.currentTimeMillis()): ParsedQuickExpense {
        val normalizedInput = DateTimeUtils.toLatinDigits(rawInput).trim()
        if (normalizedInput.isEmpty()) {
            return ParsedQuickExpense("", null, null, rawInput)
        }

        val tokens = normalizedInput.split(Regex("\\s+")).toMutableList()
        var detectedDateMillis: Long? = null
        val consumedIndices = mutableSetOf<Int>()

        // 1. Check date keywords ("اليوم", "أمس", or formatted dates)
        for (i in tokens.indices) {
            val tok = tokens[i]
            val lower = tok.lowercase()
            if (lower == "اليوم" || lower == "today" || lower == "أمس" || lower == "امس" || lower == "yesterday" ||
                tok.contains('/') || (tok.contains('-') && tok.length >= 3)
            ) {
                val parsed = DateTimeUtils.parseSmartDate(tok, referenceMillis)
                if (parsed != null) {
                    detectedDateMillis = parsed
                    consumedIndices.add(i)
                    break
                }
            }
        }

        // 2. Detect amount (number + optional multiplier like ألف/آلاف/مليون + optional ونصف)
        var detectedAmount: Double? = null
        for (i in tokens.indices) {
            if (i in consumedIndices) continue
            val clean = tokens[i].replace(",", "").replace("،", "")
            val strippedB = if (clean.startsWith("ب") && clean.length > 1 && clean[1].isDigit()) {
                clean.substring(1)
            } else clean

            val numericVal = strippedB.toDoubleOrNull()
            if (numericVal != null && numericVal > 0.0) {
                var total = numericVal
                consumedIndices.add(i)
                val next = tokens.getOrNull(i + 1)
                if (next == "ألف" || next == "الف" || next == "آلاف" || next == "الاف") {
                    total *= 1_000.0
                    consumedIndices.add(i + 1)
                    if (tokens.getOrNull(i + 2) in setOf("ونصف", "ونص")) {
                        total += 500.0
                        consumedIndices.add(i + 2)
                    }
                } else if (next == "مليون") {
                    total *= 1_000_000.0
                    consumedIndices.add(i + 1)
                    if (tokens.getOrNull(i + 2) in setOf("ونصف", "ونص")) {
                        total += 500_000.0
                        consumedIndices.add(i + 2)
                    }
                }
                detectedAmount = total
                break
            } else if (WORD_NUMBERS.containsKey(clean)) {
                val base = WORD_NUMBERS[clean]!!
                consumedIndices.add(i)
                val next = tokens.getOrNull(i + 1)
                var total = base
                if (base < 100.0 && (next == "آلاف" || next == "الاف" || next == "ألف" || next == "الف")) {
                    total = base * 1_000.0
                    consumedIndices.add(i + 1)
                    if (tokens.getOrNull(i + 2) in setOf("ونصف", "ونص")) {
                        total += 500.0
                        consumedIndices.add(i + 2)
                    }
                } else if (base >= 1000.0 && tokens.getOrNull(i + 1) in setOf("ونصف", "ونص")) {
                    total += 500.0
                    consumedIndices.add(i + 1)
                }
                detectedAmount = total
                break
            }
        }

        // 3. Remaining tokens form item name after dropping filler words
        val remaining = tokens.filterIndexed { index, token ->
            index !in consumedIndices && token !in FILLER_WORDS && !token.startsWith("بـ")
        }.joinToString(" ").trim()

        return ParsedQuickExpense(
            itemName = remaining,
            amountMinor = detectedAmount?.let { MoneyUtils.toMinorUnits(it) },
            spentAtMillis = detectedDateMillis,
            rawText = rawInput
        )
    }
}
