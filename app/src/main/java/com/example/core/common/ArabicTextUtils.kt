package com.example.core.common

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ArabicTextUtils {
    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670]")
    private val PUNCTUATION_TATWEEL_REGEX = Regex("[،,.ـ]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val EXTRACT_SPLIT_REGEX = Regex("[,،؛;•·🎯⚡💫🎪🎭🎨]+")
    private val LEADING_NUMBER_REGEX = Regex("^\\d+[\\s\\-_.]*")
    private val EDGE_NON_ALNUM_ARABIC_REGEX = Regex("^[^a-zA-Z0-9\\u0600-\\u06FF]+|[^a-zA-Z0-9\\u0600-\\u06FF]+$")
    private val INJECTED_REPEAT_REGEX = Regex("\\[?⚡\\s*صنف مكرر[^\\]\\n]*\\]?")

    fun normalizeArabic(raw: String): String {
        if (raw.isBlank()) return ""
        var s = raw.trim()
        // 1. Remove diacritics
        s = DIACRITICS_REGEX.replace(s, "")
        // 2. Remove leading "ال" ONLY as a full prefix when >= 2 chars remain
        if (s.startsWith("ال") && s.length >= 4) {
            s = s.substring(2)
        }
        // 3. Remove punctuation and tatweel
        s = PUNCTUATION_TATWEEL_REGEX.replace(s, "")
        // 4. Unify Arabic letters
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when (ch) {
                    'ة' -> 'ه'
                    'إ', 'أ', 'آ' -> 'ا'
                    'ى' -> 'ي'
                    'ئ', 'ؤ' -> 'ا'
                    else -> ch
                }
            )
        }
        // 5. Collapse spaces, trim trailing dot, lowercase
        return MULTI_SPACE_REGEX.replace(sb.toString(), " ")
            .trim()
            .trimEnd('.')
            .lowercase(Locale.ROOT)
    }

    fun extractItemNames(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return text.split(EXTRACT_SPLIT_REGEX)
            .asSequence()
            .map { it.trim() }
            .map { LEADING_NUMBER_REGEX.replace(it, "") }
            .map { EDGE_NON_ALNUM_ARABIC_REGEX.replace(it, "") }
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .toList()
    }

    fun sanitizeText(input: String, maxLength: Int): String {
        val cleaned = input
            .replace("\u0000", "")
            .trim()
        return if (cleaned.length > maxLength) cleaned.substring(0, maxLength) else cleaned
    }

    fun stripInjectedRepeatText(notes: String): String {
        return INJECTED_REPEAT_REGEX.replace(notes, "").trim()
    }

    fun computeContentSig(
        itemKey: String,
        beneficiary: String,
        amountMinor: Long,
        spentAtMillis: Long
    ): String {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayStr = dayFmt.format(Date(spentAtMillis))
        val normBeneficiary = normalizeArabic(beneficiary.ifBlank { "غير محدد" })
        val payload = "${itemKey.lowercase(Locale.ROOT)}|$normBeneficiary|$amountMinor|$dayStr"
        val digest = MessageDigest.getInstance("SHA-1").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
