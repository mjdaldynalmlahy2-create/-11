package com.example.core.common

import java.security.MessageDigest
import java.util.Collections
import java.util.Locale

object ArabicTextUtils {
    private val EXTRACT_SPLIT_REGEX = Regex("[,،؛;•·🎯⚡💫🎪🎭🎨]+")
    private val LEADING_NUMBER_REGEX = Regex("^\\d+[\\s\\-_.]*")
    private val EDGE_NON_ALNUM_ARABIC_REGEX = Regex("^[^a-zA-Z0-9\\u0600-\\u06FF]+|[^a-zA-Z0-9\\u0600-\\u06FF]+$")
    private val INJECTED_REPEAT_REGEX = Regex("\\[?⚡\\s*صنف مكرر[^\\]\\n]*\\]?")

    private val HEX_CHARS = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f')
    private val threadSha1 = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-1") }
    private val normalizeCache: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(512, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 512
        }
    )

    fun normalizeArabic(raw: String): String {
        if (raw.isBlank()) return ""
        if (raw.length <= 64) {
            normalizeCache[raw]?.let { return it }
        }

        // Pass 1: trim + strip Arabic diacritics [\u064B-\u065F\u0670]
        var start = 0
        var end = raw.length - 1
        while (start <= end && raw[start].isWhitespace()) start++
        while (end >= start && raw[end].isWhitespace()) end--
        if (start > end) return ""

        val noDiacritics = StringBuilder(end - start + 1)
        for (i in start..end) {
            val ch = raw[i]
            val code = ch.code
            if ((code in 0x064B..0x065F) || code == 0x0670) continue
            noDiacritics.append(ch)
        }

        // 2. Remove leading "ال" ONLY as a full prefix when >= 2 chars remain
        var offset = 0
        if (noDiacritics.length >= 4 && noDiacritics[0] == 'ا' && noDiacritics[1] == 'ل') {
            offset = 2
        }

        // Pass 2: remove punctuation/tatweel, unify Arabic letters, collapse spaces, lowercase ASCII
        val out = StringBuilder(noDiacritics.length - offset)
        var pendingSpace = false
        for (i in offset until noDiacritics.length) {
            val ch = noDiacritics[i]
            if (ch == '،' || ch == ',' || ch == '.' || ch == 'ـ') continue
            if (ch.isWhitespace()) {
                if (out.isNotEmpty()) pendingSpace = true
                continue
            }
            if (pendingSpace) {
                out.append(' ')
                pendingSpace = false
            }
            val mapped = when (ch) {
                'ة' -> 'ه'
                'إ', 'أ', 'آ', 'ئ', 'ؤ' -> 'ا'
                'ى' -> 'ي'
                in 'A'..'Z' -> (ch.code + 32).toChar()
                else -> ch.lowercaseChar()
            }
            out.append(mapped)
        }

        var outEnd = out.length
        while (outEnd > 0 && (out[outEnd - 1] == ' ' || out[outEnd - 1] == '.')) {
            outEnd--
        }
        val result = if (outEnd == out.length) out.toString() else out.substring(0, outEnd)
        if (raw.length <= 64) {
            normalizeCache[raw] = result
        }
        return result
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
        val dayStr = DateTimeUtils.dayKey(spentAtMillis)
        val normBeneficiary = normalizeArabic(beneficiary.ifBlank { "غير محدد" })
        val payload = "${itemKey.lowercase(Locale.ROOT)}|$normBeneficiary|$amountMinor|$dayStr"
        val digest = threadSha1.get()!!.apply { reset() }.digest(payload.toByteArray(Charsets.UTF_8))
        val chars = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = HEX_CHARS[v ushr 4]
            chars[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(chars)
    }
}
