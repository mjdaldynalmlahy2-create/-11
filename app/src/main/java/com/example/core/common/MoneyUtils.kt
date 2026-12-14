package com.example.core.common

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

object MoneyUtils {
    private val integerFormatter = ThreadLocal.withInitial {
        DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    }
    private val decimalFormatter = ThreadLocal.withInitial {
        DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
    }

    fun toMinorUnits(amount: Double): Long = (amount * 100.0).roundToLong()

    fun toMajorDouble(amountMinor: Long): Double = amountMinor / 100.0

    fun parseAmountToMinor(raw: String): Long? {
        val latin = DateTimeUtils.toLatinDigits(raw)
            .replace(",", "")
            .replace("،", "")
            .trim()
        if (latin.isEmpty()) return null
        val value = latin.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value.isNaN() || value.isInfinite()) return null
        return toMinorUnits(value)
    }

    fun formatNumber(
        amountMinor: Long,
        useArabicDigits: Boolean = false
    ): String {
        val raw = if (amountMinor % 100L == 0L) {
            integerFormatter.get()!!.format(amountMinor / 100L)
        } else {
            decimalFormatter.get()!!.format(amountMinor / 100.0)
        }
        return if (useArabicDigits) toArabicDigits(raw) else raw
    }

    fun formatAmount(
        amountMinor: Long,
        useArabicDigits: Boolean = false,
        includeCurrency: Boolean = true,
        currencyLabel: String = "ر.ي"
    ): String {
        val numberStr = formatNumber(amountMinor, useArabicDigits)
        return if (includeCurrency) "$numberStr $currencyLabel" else numberStr
    }

    fun toArabicDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(('٠'.code + (ch.code - '0'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatCount(count: Int, useArabicDigits: Boolean = false): String {
        val str = count.toString()
        return if (useArabicDigits) toArabicDigits(str) else str
    }

    fun currencySymbol(code: String): String = "ر.ي"

    fun amountToArabicWords(amountMinor: Long): String {
        if (amountMinor <= 0L) return ""
        val major = amountMinor / 100L
        val fils = (amountMinor % 100L).toInt()

        val parts = mutableListOf<String>()
        if (major > 0L) {
            val majorUnitText = when {
                major == 1L -> "ريال يمني"
                major == 2L -> "ريالان يمنيان"
                major in 3L..10L -> "${integerToArabicWords(major)} ريالات يمنية"
                (major % 100L) in 11L..99L -> "${integerToArabicWords(major)} ريالاً يمنياً"
                else -> "${integerToArabicWords(major)} ريال يمني"
            }
            parts.add(majorUnitText)
        }
        if (fils > 0) {
            val filsText = when (fils) {
                1 -> "فلس"
                2 -> "فلسان"
                in 3..10 -> "${convertUnderThousand(fils)} فلسات"
                in 11..99 -> "${convertUnderThousand(fils)} فلساً"
                else -> "${convertUnderThousand(fils)} فلس"
            }
            parts.add(filsText)
        }
        return parts.joinToString(" و") + " فقط"
    }

    private fun integerToArabicWords(number: Long): String {
        if (number == 0L) return "صفر"
        if (number < 1000L) return convertUnderThousand(number.toInt())

        val billions = (number / 1_000_000_000L).toInt()
        val millions = ((number % 1_000_000_000L) / 1_000_000L).toInt()
        val thousands = ((number % 1_000_000L) / 1_000L).toInt()
        val remainder = (number % 1_000L).toInt()

        val parts = mutableListOf<String>()
        if (billions > 0) {
            parts.add(formatScale(billions, "مليار", "ملياران", "مليارات", "ملياراً"))
        }
        if (millions > 0) {
            parts.add(formatScale(millions, "مليون", "مليونان", "ملايين", "مليوناً"))
        }
        if (thousands > 0) {
            parts.add(formatScale(thousands, "ألف", "ألفان", "آلاف", "ألفاً"))
        }
        if (remainder > 0) {
            parts.add(convertUnderThousand(remainder))
        }
        return parts.joinToString(" و")
    }

    private fun formatScale(
        count: Int,
        singular: String,
        dual: String,
        plural3To10: String,
        accusative11To99: String
    ): String = when {
        count == 1 -> singular
        count == 2 -> dual
        count in 3..10 -> "${convertUnderThousand(count)} $plural3To10"
        (count % 100) in 11..99 -> "${convertUnderThousand(count)} $accusative11To99"
        else -> {
            val prefix = if (count == 200) "مائتا" else convertUnderThousand(count)
            "$prefix $singular"
        }
    }

    private fun convertUnderThousand(n: Int): String {
        if (n <= 0) return ""
        val hundreds = n / 100
        val rem = n % 100

        val hundredWords = arrayOf(
            "", "مائة", "مائتان", "ثلاثمائة", "أربعمائة",
            "خمسمائة", "ستمائة", "سبعمائة", "ثمانمائة", "تسعمائة"
        )
        val unitWords = arrayOf(
            "", "واحد", "اثنان", "ثلاثة", "أربعة",
            "خمسة", "ستة", "سبعة", "ثمانية", "تسعة"
        )
        val teenWords = arrayOf(
            "عشرة", "أحد عشر", "اثنا عشر", "ثلاثة عشر", "أربعة عشر",
            "خمسة عشر", "ستة عشر", "سبعة عشر", "ثمانية عشر", "تسعة عشر"
        )
        val tenWords = arrayOf(
            "", "", "عشرون", "ثلاثون", "أربعون",
            "خمسون", "ستون", "سبعون", "ثمانون", "تسعون"
        )

        val parts = mutableListOf<String>()
        if (hundreds > 0) {
            parts.add(hundredWords[hundreds])
        }
        if (rem in 1..9) {
            parts.add(unitWords[rem])
        } else if (rem in 10..19) {
            parts.add(teenWords[rem - 10])
        } else if (rem >= 20) {
            val unit = rem % 10
            val ten = rem / 10
            if (unit > 0) {
                parts.add("${unitWords[unit]} و${tenWords[ten]}")
            } else {
                parts.add(tenWords[ten])
            }
        }
        return parts.joinToString(" و")
    }
}
