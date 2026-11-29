package com.example.core.common

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

object MoneyUtils {
    private val integerFormatter = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    private val decimalFormatter = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))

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
            integerFormatter.format(amountMinor / 100L)
        } else {
            decimalFormatter.format(amountMinor / 100.0)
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

    fun currencySymbol(code: String): String = when (code.uppercase(Locale.ROOT)) {
        "YER" -> "ر.ي"
        "SAR" -> "ر.س"
        "USD" -> "$"
        "AED" -> "د.إ"
        else -> code
    }
}
