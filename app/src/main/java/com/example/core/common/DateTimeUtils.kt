package com.example.core.common

import android.os.Build
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor

object DateTimeUtils {

    private val ARABIC_MONTHS = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    private val ARABIC_MONTH_SYNONYMS = mapOf(
        "يناير" to 1, "january" to 1, "jan" to 1,
        "فبراير" to 2, "february" to 2, "feb" to 2,
        "مارس" to 3, "march" to 3, "mar" to 3,
        "أبريل" to 4, "ابريل" to 4, "april" to 4, "apr" to 4,
        "مايو" to 5, "may" to 5,
        "يونيو" to 6, "june" to 6, "jun" to 6,
        "يوليو" to 7, "july" to 7, "jul" to 7,
        "أغسطس" to 8, "اغسطس" to 8, "august" to 8, "aug" to 8,
        "سبتمبر" to 9, "september" to 9, "sep" to 9,
        "أكتوبر" to 10, "اكتوبر" to 10, "october" to 10, "oct" to 10,
        "نوفمبر" to 11, "november" to 11, "nov" to 11,
        "ديسمبر" to 12, "december" to 12, "dec" to 12
    )

    private val ARABIC_DAYS = listOf(
        "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    )

    private val HIJRI_MONTHS = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    fun toLatinDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Parses smart Arabic/English/numeric date strings per Spec 8.8 & 15.4.
     * Returns epoch millis at 12:00:00 local time for the parsed date, or null if invalid.
     */
    fun parseSmartDate(
        rawInput: String,
        referenceMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val input = toLatinDigits(rawInput).trim()
        if (input.isEmpty()) return null

        val lower = input.lowercase(Locale.ROOT)
        val refCal = Calendar.getInstance(timeZone).apply { timeInMillis = referenceMillis }

        if (lower == "اليوم" || lower == "today") {
            return noonMillis(refCal.get(Calendar.YEAR), refCal.get(Calendar.MONTH) + 1, refCal.get(Calendar.DAY_OF_MONTH), timeZone)
        }
        if (lower == "أمس" || lower == "امس" || lower == "yesterday") {
            refCal.add(Calendar.DAY_OF_MONTH, -1)
            return noonMillis(refCal.get(Calendar.YEAR), refCal.get(Calendar.MONTH) + 1, refCal.get(Calendar.DAY_OF_MONTH), timeZone)
        }

        // Single day number 1..31
        input.toIntOrNull()?.let { dayOnly ->
            if (dayOnly in 1..31) {
                return noonMillis(refCal.get(Calendar.YEAR), refCal.get(Calendar.MONTH) + 1, dayOnly, timeZone)
            }
            return null
        }

        // YYYY-MM-DD or YYYY/MM/DD
        val isoRegex = Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})(?:[T\\s].*)?$")
        isoRegex.matchEntire(input)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            return validateAndBuild(y, mo, d, 1900..2100, timeZone)
        }

        // D/M/YYYY or D/M/YY or D-M-YYYY or D-M-YY
        val dmyRegex = Regex("^(\\d{1,2})[-/](\\d{1,2})[-/](\\d{2}|\\d{4})$")
        dmyRegex.matchEntire(input)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val yRaw = m.groupValues[3]
            val y = if (yRaw.length == 2) 2000 + yRaw.toInt() else yRaw.toInt()
            return validateAndBuild(y, mo, d, 1900..2100, timeZone)
        }

        // D/M or D-M (current year)
        val dmRegex = Regex("^(\\d{1,2})[-/](\\d{1,2})$")
        dmRegex.matchEntire(input)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val y = refCal.get(Calendar.YEAR)
            return validateAndBuild(y, mo, d, 1900..2100, timeZone)
        }

        // Named month: "14 يناير 2026" or "14 January 2026" (optional year)
        val namedMonthRegex = Regex("^(\\d{1,2})\\s+([\\p{L}]+)(?:\\s+(\\d{4}))?$")
        namedMonthRegex.matchEntire(lower)?.let { m ->
            val d = m.groupValues[1].toInt()
            val monthToken = m.groupValues[2]
            val y = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt() ?: refCal.get(Calendar.YEAR)
            val matchedMonth = ARABIC_MONTH_SYNONYMS[monthToken]
                ?: ARABIC_MONTH_SYNONYMS.entries.firstOrNull { monthToken.contains(it.key) || it.key.contains(monthToken) }?.value
            if (matchedMonth != null) {
                return validateAndBuild(y, matchedMonth, d, 2000..2100, timeZone)
            }
        }

        return null
    }

    private fun validateAndBuild(
        year: Int,
        month: Int,
        day: Int,
        yearRange: IntRange,
        timeZone: TimeZone
    ): Long? {
        if (year !in yearRange || month !in 1..12 || day !in 1..31) return null
        return noonMillis(year, month, day, timeZone)
    }

    private fun noonMillis(year: Int, month: Int, day: Int, timeZone: TimeZone): Long? {
        val cal = Calendar.getInstance(timeZone).apply {
            isLenient = false
            clear()
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return try {
            cal.timeInMillis
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun resolveExpenseTimestamp(
        dateInput: String?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        if (dateInput.isNullOrBlank()) return nowMillis
        val parsed = parseSmartDate(dateInput, nowMillis, timeZone) ?: return nowMillis
        return if (isSameDay(parsed, nowMillis, timeZone)) nowMillis else parsed
    }

    fun isSameDay(millis1: Long, millis2: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean {
        val c1 = Calendar.getInstance(timeZone).apply { timeInMillis = millis1 }
        val c2 = Calendar.getInstance(timeZone).apply { timeInMillis = millis2 }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameMonth(millis1: Long, millis2: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean {
        val c1 = Calendar.getInstance(timeZone).apply { timeInMillis = millis1 }
        val c2 = Calendar.getInstance(timeZone).apply { timeInMillis = millis2 }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.MONTH) == c2.get(Calendar.MONTH)
    }

    fun startOfDayMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun daysBetweenCalendarDays(earlierMillis: Long, laterMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val d1 = startOfDayMillis(earlierMillis, timeZone)
        val d2 = startOfDayMillis(laterMillis, timeZone)
        return floor(kotlin.math.abs(d2 - d1) / 86_400_000.0).toInt()
    }

    fun parseExcelSerialDate(serial: Double): Long {
        return ((serial - 25569.0) * 86_400.0 * 1000.0).toLong()
    }

    fun formatOfficialArabicDate(
        millis: Long,
        useArabicDigits: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        val dayOfWeek = ARABIC_DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = ARABIC_MONTHS[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        val formatted = "$dayOfWeek $day $month $year"
        return if (useArabicDigits) MoneyUtils.toArabicDigits(formatted) else formatted
    }

    fun formatShortArabicDate(
        millis: Long,
        useArabicDigits: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = ARABIC_MONTHS[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        val formatted = "$day $month $year"
        return if (useArabicDigits) MoneyUtils.toArabicDigits(formatted) else formatted
    }

    fun utcPickerMillisToLocalNoon(
        utcMillis: Long,
        localZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return noonMillis(
            year = utcCal.get(Calendar.YEAR),
            month = utcCal.get(Calendar.MONTH) + 1,
            day = utcCal.get(Calendar.DAY_OF_MONTH),
            timeZone = localZone
        ) ?: utcMillis
    }

    fun localMillisToUtcPickerMillis(
        localMillis: Long,
        localZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val localCal = Calendar.getInstance(localZone).apply {
            timeInMillis = localMillis
        }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    fun startOfMonthMillis(
        referenceMillis: Long = System.currentTimeMillis(),
        monthOffset: Int = 0,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
            add(Calendar.MONTH, monthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfMonthMillis(
        referenceMillis: Long = System.currentTimeMillis(),
        monthOffset: Int = 0,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = referenceMillis
            add(Calendar.MONTH, monthOffset)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun formatTime12Hour(
        millis: Long,
        useArabicDigits: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val period = if (hour24 < 12) "ص" else "م"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val formatted = String.format(Locale.US, "%02d:%02d %s", hour12, minute, period)
        return if (useArabicDigits) MoneyUtils.toArabicDigits(formatted) else formatted
    }

    fun formatYemenTime(
        millis: Long = System.currentTimeMillis(),
        useArabicDigits: Boolean = false
    ): String {
        return formatTime12Hour(millis, useArabicDigits, TimeZone.getTimeZone("Asia/Aden"))
    }

    fun formatYearMonthLabel(yearMonth: String): String {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return yearMonth
        val year = parts[0]
        val monthIdx = (parts[1].toIntOrNull() ?: 1) - 1
        val monthName = ARABIC_MONTHS.getOrElse(monthIdx) { parts[1] }
        return "$monthName $year"
    }

    fun yearMonthKey(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("yyyy-MM", Locale.US).apply { this.timeZone = timeZone }
        return fmt.format(Date(millis))
    }

    fun dayKey(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        return fmt.format(Date(millis))
    }

    fun formatIsoDate(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String = dayKey(millis, timeZone)

    fun formatHijriDate(millis: Long): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val localDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
            val hijri = HijrahDate.from(localDate)
            val d = hijri.get(ChronoField.DAY_OF_MONTH)
            val m = HIJRI_MONTHS.getOrElse(hijri.get(ChronoField.MONTH_OF_YEAR) - 1) { "" }
            val y = hijri.get(ChronoField.YEAR)
            "$d $m $y هـ"
        } else {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            val local = jdToHijri(gregorianToJd(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)))
            "${local.third} ${HIJRI_MONTHS.getOrElse(local.second - 1) { "" }} ${local.first} هـ"
        }
    }

    private fun gregorianToJd(y: Int, m: Int, d: Int): Int {
        val a = (14 - m) / 12
        val yr = y + 4800 - a
        val mo = m + 12 * a - 3
        return d + (153 * mo + 2) / 5 + 365 * yr + yr / 4 - yr / 100 + yr / 400 - 32045
    }

    private fun jdToHijri(jd: Int): Triple<Int, Int, Int> {
        var l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l) / 709
        val day = l - (709 * month) / 24
        val year = 30 * n + j - 30
        return Triple(year, month, day)
    }

    fun remainingDaysInCurrentMonth(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        return (maxDay - today + 1).coerceAtLeast(1)
    }
}
