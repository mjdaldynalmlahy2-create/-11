package com.example.core.common

data class ParsedQuickExpense(
    val itemName: String,
    val amountMinor: Long?,
    val spentAtMillis: Long?,
    val rawText: String,
    val categoryGroup: String = "",
    val beneficiary: String = "",
    val firstSegment: String = "",
    val secondSegment: String = ""
)

object QuickExpenseParser {
    private val FILLER_WORDS = setOf(
        "اشتريت", "شريت", "دفعت", "صرفت", "مبلغ", "بـ", "ب", "بقيمة", "بسعر",
        "ريال", "يمني", "ر.ي", "ر.ي.", "سعودي", "دولار", "دولاراً", "دولارات", "$",
        "درهم", "درهماً", "ر.س", "ر.س.", "على", "في", "من"
    )

    private val DEFAULT_BENEFICIARY_HINTS = setOf(
        "المدير", "مدير", "المنزل", "البيت", "الأب", "الاب", "الأم", "الام",
        "الأولاد", "الاولاد", "السيارة", "السياره", "مشترك", "الأسرة", "الاسره",
        "الشخصي", "شخصي", "المكتب", "العمل"
    ).map { ArabicTextUtils.normalizeArabic(it) }.toSet()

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

    private val MULTIPLIER_WORDS = setOf("ألف", "الف", "آلاف", "الاف", "مليون")
    private val HALF_WORDS = setOf("ونصف", "ونص")

    fun parse(
        rawInput: String,
        referenceMillis: Long = System.currentTimeMillis(),
        knownCategories: Set<String> = emptySet(),
        knownBeneficiaries: Set<String> = emptySet(),
        knownItems: Set<String> = emptySet()
    ): ParsedQuickExpense {
        val normalizedInput = DateTimeUtils.toLatinDigits(rawInput).trim()
        if (normalizedInput.isEmpty()) {
            return ParsedQuickExpense("", null, null, rawInput)
        }

        // Tokenize preserving standalone/field-separator dots while splitting attached numbers (e.g. "بنزين5000" -> "بنزين", "5000")
        val tokens = tokenizeSmart(normalizedInput).toMutableList()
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

        // 2. Detect amount smartly anywhere in text (no dot separator needed before amount)
        var detectedAmount: Double? = null
        for (i in tokens.indices) {
            if (i in consumedIndices) continue
            val tok = tokens[i]
            if (tok == ".") continue

            val clean = tok.replace(",", "").replace("،", "")
                .removeSuffix("ريال")
                .removeSuffix("ر.ي")
                .removeSuffix("ر.س")
                .removeSuffix("$")
            val strippedB = if (clean.startsWith("ب") && clean.length > 1 && clean[1].isDigit()) {
                clean.substring(1)
            } else clean

            val numericVal = strippedB.toDoubleOrNull()
            if (numericVal != null && numericVal > 0.0) {
                var total = numericVal
                consumedIndices.add(i)
                val next = nextNonDotTokenIndex(tokens, i + 1, consumedIndices)
                val nextWord = next?.let { tokens[it] }
                if (nextWord in setOf("ألف", "الف", "آلاف", "الاف")) {
                    total *= 1_000.0
                    consumedIndices.add(next!!)
                    val afterMult = nextNonDotTokenIndex(tokens, next + 1, consumedIndices)
                    if (afterMult != null && tokens[afterMult] in HALF_WORDS) {
                        total += 500.0
                        consumedIndices.add(afterMult)
                    }
                } else if (nextWord == "مليون") {
                    total *= 1_000_000.0
                    consumedIndices.add(next!!)
                    val afterMult = nextNonDotTokenIndex(tokens, next + 1, consumedIndices)
                    if (afterMult != null && tokens[afterMult] in HALF_WORDS) {
                        total += 500_000.0
                        consumedIndices.add(afterMult)
                    }
                } else if (nextWord in HALF_WORDS && total >= 100.0) {
                    total += 500.0
                    consumedIndices.add(next!!)
                }
                detectedAmount = total
                break
            } else if (WORD_NUMBERS.containsKey(clean)) {
                val base = WORD_NUMBERS[clean]!!
                consumedIndices.add(i)
                val next = nextNonDotTokenIndex(tokens, i + 1, consumedIndices)
                val nextWord = next?.let { tokens[it] }
                var total = base
                if (base < 100.0 && nextWord in setOf("آلاف", "الاف", "ألف", "الف")) {
                    total = base * 1_000.0
                    consumedIndices.add(next!!)
                    val afterMult = nextNonDotTokenIndex(tokens, next + 1, consumedIndices)
                    if (afterMult != null && tokens[afterMult] in HALF_WORDS) {
                        total += 500.0
                        consumedIndices.add(afterMult)
                    }
                } else if (base >= 1000.0 && nextWord in HALF_WORDS) {
                    total += 500.0
                    consumedIndices.add(next!!)
                }
                detectedAmount = total
                break
            }
        }

        // 3. Reconstruct remaining text and split on non-decimal '.' field separator
        val remainingTokens = tokens.filterIndexed { index, token ->
            index !in consumedIndices && token !in FILLER_WORDS && !token.startsWith("بـ")
        }

        val segments = splitByDotSeparator(remainingTokens)
        val firstSeg = segments.getOrNull(0).orEmpty()
        val secondSeg = segments.getOrNull(1).orEmpty()
        val thirdSeg = segments.getOrNull(2).orEmpty()

        val normCats = knownCategories.map { ArabicTextUtils.normalizeArabic(it) }.filter { it.isNotBlank() }.toSet()
        val normBens = (knownBeneficiaries.map { ArabicTextUtils.normalizeArabic(it) } + DEFAULT_BENEFICIARY_HINTS)
            .filter { it.isNotBlank() }
            .toSet()
        val normItems = knownItems.map { ArabicTextUtils.normalizeArabic(it) }.filter { it.isNotBlank() }.toSet()

        var resolvedCategory = ""
        var resolvedItem = ""
        var resolvedBeneficiary = ""

        when {
            segments.size >= 3 -> {
                val n1 = ArabicTextUtils.normalizeArabic(firstSeg)
                val n3 = ArabicTextUtils.normalizeArabic(thirdSeg)
                val firstIsCategory = CategoryIconMapper.isKnownCategoryGroup(firstSeg) || n1 in normCats
                val firstIsBeneficiary = n1 in normBens || firstSeg.startsWith("لـ")
                val thirdIsBeneficiary = n3 in normBens || thirdSeg.startsWith("لـ")
                val firstIsItem = n1 in normItems
                when {
                    thirdIsBeneficiary -> {
                        // الترتيب القياسي: البند . الصنف . المستفيد (مثال: المدير . قات . 5000 . البيت)
                        resolvedItem = firstSeg
                        resolvedCategory = secondSeg
                        resolvedBeneficiary = thirdSeg.removePrefix("لـ").trim()
                    }
                    firstIsCategory && !firstIsItem -> {
                        resolvedCategory = firstSeg
                        resolvedItem = secondSeg
                        resolvedBeneficiary = thirdSeg.removePrefix("لـ").trim()
                    }
                    firstIsBeneficiary && !firstIsItem -> {
                        resolvedBeneficiary = firstSeg.removePrefix("لـ").trim()
                        resolvedItem = secondSeg
                        resolvedCategory = thirdSeg
                    }
                    else -> {
                        // Primary flow: البند . الصنف . المستفيد
                        resolvedItem = firstSeg
                        resolvedCategory = secondSeg
                        resolvedBeneficiary = thirdSeg.removePrefix("لـ").trim()
                    }
                }
            }
            segments.size == 2 && firstSeg.isNotBlank() && secondSeg.isNotBlank() -> {
                val n1 = ArabicTextUtils.normalizeArabic(firstSeg)
                val n2 = ArabicTextUtils.normalizeArabic(secondSeg)
                val firstIsCategory = CategoryIconMapper.isKnownCategoryGroup(firstSeg) || n1 in normCats
                val firstIsBeneficiary = n1 in normBens || firstSeg.startsWith("لـ")
                val secondIsBeneficiary = n2 in normBens || secondSeg.startsWith("لـ")
                val firstIsItem = n1 in normItems
                val secondIsItem = n2 in normItems

                when {
                    firstIsBeneficiary && !secondIsBeneficiary -> {
                        resolvedBeneficiary = firstSeg.removePrefix("لـ").trim()
                        resolvedItem = secondSeg
                    }
                    secondIsBeneficiary && !firstIsBeneficiary -> {
                        resolvedItem = firstSeg
                        resolvedBeneficiary = secondSeg.removePrefix("لـ").trim()
                    }
                    firstIsCategory && !firstIsItem -> {
                        resolvedCategory = firstSeg
                        resolvedItem = secondSeg
                    }
                    else -> {
                        // Primary flow: البند . الصنف (مثال: خضروات . طماط 1500)
                        resolvedItem = firstSeg
                        resolvedCategory = secondSeg
                    }
                }
            }
            else -> {
                resolvedItem = segments.joinToString(" ").trim()
            }
        }

        return ParsedQuickExpense(
            itemName = resolvedItem,
            amountMinor = detectedAmount?.let { MoneyUtils.toMinorUnits(it) },
            spentAtMillis = detectedDateMillis,
            rawText = rawInput,
            categoryGroup = resolvedCategory,
            beneficiary = resolvedBeneficiary,
            firstSegment = firstSeg,
            secondSegment = secondSeg
        )
    }

    /**
     * Splits an input string into tokens, keeping decimal numbers (`3.5`, `12.50`),
     * date strings (`14/1/2026`, `2026-01-14`), and currency abbreviations (`ر.ي`) intact,
     * while emitting non-decimal `.` as standalone `"."` tokens and separating numbers attached
     * to text (like `بنزين5000` or `5000ريال`).
     */
    private fun tokenizeSmart(input: String): List<String> {
        val rawSpaceTokens = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val result = ArrayList<String>(rawSpaceTokens.size + 4)

        for (rawTok in rawSpaceTokens) {
            if (rawTok in FILLER_WORDS ||
                rawTok.contains('/') ||
                (rawTok.contains('-') && rawTok.any { it.isDigit() })
            ) {
                result.add(rawTok)
                continue
            }

            // Split on field-separator dots (dots NOT between two digits)
            val dotParts = splitNonDecimalDots(rawTok)
            for (part in dotParts) {
                if (part == ".") {
                    result.add(".")
                } else if (part.isNotEmpty()) {
                    splitAttachedLettersAndNumbers(part, result)
                }
            }
        }
        return result
    }

    private fun splitNonDecimalDots(token: String): List<String> {
        if (!token.contains('.')) return listOf(token)
        val out = ArrayList<String>()
        val buf = StringBuilder()
        for (i in token.indices) {
            val ch = token[i]
            if (ch == '.') {
                val prev = token.getOrNull(i - 1)
                val next = token.getOrNull(i + 1)
                val isDecimal = prev?.isDigit() == true && next?.isDigit() == true
                if (isDecimal) {
                    buf.append(ch)
                } else {
                    if (buf.isNotEmpty()) {
                        out.add(buf.toString())
                        buf.clear()
                    }
                    out.add(".")
                }
            } else {
                buf.append(ch)
            }
        }
        if (buf.isNotEmpty()) out.add(buf.toString())
        return out
    }

    private fun splitAttachedLettersAndNumbers(token: String, out: MutableList<String>) {
        // Keep "ب3000" together so amount parser handles prefix "ب" cleanly
        if (token.startsWith("ب") && token.length > 1 && token[1].isDigit() &&
            token.drop(1).all { it.isDigit() || it == '.' || it == ',' || it == '،' }
        ) {
            out.add(token)
            return
        }

        val buf = StringBuilder()
        var prevIsNum: Boolean? = null
        for (i in token.indices) {
            val ch = token[i]
            val isNumChar = ch.isDigit() || (ch == '.' &&
                token.getOrNull(i - 1)?.isDigit() == true &&
                token.getOrNull(i + 1)?.isDigit() == true) ||
                ((ch == ',' || ch == '،') &&
                    token.getOrNull(i - 1)?.isDigit() == true &&
                    token.getOrNull(i + 1)?.isDigit() == true)

            if (prevIsNum != null && prevIsNum != isNumChar && buf.isNotEmpty()) {
                out.add(buf.toString())
                buf.clear()
            }
            buf.append(ch)
            prevIsNum = isNumChar
        }
        if (buf.isNotEmpty()) out.add(buf.toString())
    }

    private fun nextNonDotTokenIndex(
        tokens: List<String>,
        startIndex: Int,
        consumed: Set<Int>
    ): Int? {
        var idx = startIndex
        while (idx < tokens.size) {
            if (idx !in consumed && tokens[idx] != ".") return idx
            if (tokens[idx] == ".") return null
            idx++
        }
        return null
    }

    private fun splitByDotSeparator(tokens: List<String>): List<String> {
        val segments = mutableListOf<String>()
        val current = mutableListOf<String>()
        for (tok in tokens) {
            if (tok == ".") {
                val joined = current.joinToString(" ").trim()
                if (joined.isNotEmpty()) segments.add(joined)
                current.clear()
            } else {
                current.add(tok)
            }
        }
        val tail = current.joinToString(" ").trim()
        if (tail.isNotEmpty()) segments.add(tail)
        return segments
    }
}
