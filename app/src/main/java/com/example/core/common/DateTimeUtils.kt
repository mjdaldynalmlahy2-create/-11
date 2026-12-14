package com.example.core.common

import android.os.Build
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.Calendar
import java.util.Collections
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

    private val ISO_DATE_REGEX = Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})(?:[T\\s].*)?$")
    private val DMY_DATE_REGEX = Regex("^(\\d{1,2})[-/](\\d{1,2})[-/](\\d{2}|\\d{4})$")
    private val DM_DATE_REGEX = Regex("^(\\d{1,2})[-/](\\d{1,2})$")
    private val NAMED_MONTH_REGEX = Regex("^(\\d{1,2})\\s+([\\p{L}]+)(?:\\s+(\\d{4}))?$")

    private val UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
    private val ADEN_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Aden")

    private val threadCalMap = ThreadLocal.withInitial { HashMap<String, Calendar>(4) }
    private val threadStrictCalMap = ThreadLocal.withInitial { HashMap<String, Calendar>(4) }

    private val hijriCache: MutableMap<Int, String> = Collections.synchronizedMap(
        object : LinkedHashMap<Int, String>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, String>?): Boolean = size > 256
        }
    )

    private fun scratchCal(timeZone: TimeZone): Calendar {
        val map = threadCalMap.get()!!
        val id = timeZone.id
        var cal = map[id]
        if (cal == null) {
            cal = Calendar.getInstance(timeZone)
            map[id] = cal
        } else if (cal.timeZone.rawOffset != timeZone.rawOffset) {
            cal.timeZone = timeZone
        }
        return cal
    }

    private fun strictCal(timeZone: TimeZone): Calendar {
        val map = threadStrictCalMap.get()!!
        val id = timeZone.id
        var cal = map[id]
        if (cal == null) {
            cal = Calendar.getInstance(timeZone).apply { isLenient = false }
            map[id] = cal
        } else {
            cal.isLenient = false
        }
        return cal
    }

    fun toLatinDigits(input: String): String {
        var hasNonLatin = false
        for (i in 0 until input.length) {
            val ch = input[i]
            if ((ch in '٠'..'٩') || (ch in '۰'..'۹')) {
                hasNonLatin = true
                break
            }
        }
        if (!hasNonLatin) return input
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
        val refCal = scratchCal(timeZone).apply { timeInMillis = referenceMillis }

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
        ISO_DATE_REGEX.matchEntire(input)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            return validateAndBuild(y, mo, d, 1900..2100, timeZone)
        }

        // D/M/YYYY or D/M/YY or D-M-YYYY or D-M-YY
        DMY_DATE_REGEX.matchEntire(input)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val yRaw = m.groupValues[3]
            val y = if (yRaw.length == 2) 2000 + yRaw.toInt() else yRaw.toInt()
            return validateAndBuild(y, mo, d, 1900..2100, timeZone)
        }

        // D/M or D-M (current year)
        DM_DATE_REGEX.matchEntire(input)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val y = refCal.get(Calendar.YEAR)
            return validateAndBuild(y, mo, d, 1900..2100, timeZone)
        }

        // Named month: "14 يناير 2026" or "14 January 2026" (optional year)
        NAMED_MONTH_REGEX.matchEntire(lower)?.let { m ->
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
        val cal = strictCal(timeZone).apply {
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
        val cal = scratchCal(timeZone)
        cal.timeInMillis = millis1
        val y1 = cal.get(Calendar.YEAR)
        val d1 = cal.get(Calendar.DAY_OF_YEAR)
        cal.timeInMillis = millis2
        return y1 == cal.get(Calendar.YEAR) && d1 == cal.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameMonth(millis1: Long, millis2: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean {
        val cal = scratchCal(timeZone)
        cal.timeInMillis = millis1
        val y1 = cal.get(Calendar.YEAR)
        val m1 = cal.get(Calendar.MONTH)
        cal.timeInMillis = millis2
        return y1 == cal.get(Calendar.YEAR) && m1 == cal.get(Calendar.MONTH)
    }

    fun startOfDayMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        return scratchCal(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        return scratchCal(timeZone).apply {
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
        val cal = scratchCal(timeZone).apply { timeInMillis = millis }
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
        val cal = scratchCal(timeZone).apply { timeInMillis = millis }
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
        val utcCal = scratchCal(UTC_TIME_ZONE).apply { timeInMillis = utcMillis }
        val y = utcCal.get(Calendar.YEAR)
        val mo = utcCal.get(Calendar.MONTH) + 1
        val d = utcCal.get(Calendar.DAY_OF_MONTH)
        return noonMillis(
            year = y,
            month = mo,
            day = d,
            timeZone = localZone
        ) ?: utcMillis
    }

    fun localMillisToUtcPickerMillis(
        localMillis: Long,
        localZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val localCal = scratchCal(localZone).apply { timeInMillis = localMillis }
        val y = localCal.get(Calendar.YEAR)
        val m = localCal.get(Calendar.MONTH)
        val d = localCal.get(Calendar.DAY_OF_MONTH)
        val utcCal = scratchCal(UTC_TIME_ZONE).apply {
            clear()
            set(y, m, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    fun startOfMonthMillis(
        referenceMillis: Long = System.currentTimeMillis(),
        monthOffset: Int = 0,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        return scratchCal(timeZone).apply {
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
        return scratchCal(timeZone).apply {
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
        val cal = scratchCal(timeZone).apply { timeInMillis = millis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val period = if (hour24 < 12) 'ص' else 'م'
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val sb = StringBuilder(7)
        if (hour12 < 10) sb.append('0')
        sb.append(hour12).append(':')
        if (minute < 10) sb.append('0')
        sb.append(minute).append(' ').append(period)
        val formatted = sb.toString()
        return if (useArabicDigits) MoneyUtils.toArabicDigits(formatted) else formatted
    }

    fun formatYemenTime(
        millis: Long = System.currentTimeMillis(),
        useArabicDigits: Boolean = false
    ): String {
        return formatTime12Hour(millis, useArabicDigits, ADEN_TIME_ZONE)
    }

    fun formatYearMonthLabel(yearMonth: String): String {
        val dashIdx = yearMonth.indexOf('-')
        if (dashIdx <= 0 || dashIdx >= yearMonth.length - 1) return yearMonth
        val year = yearMonth.substring(0, dashIdx)
        val monthStr = yearMonth.substring(dashIdx + 1)
        val monthIdx = (monthStr.toIntOrNull() ?: 1) - 1
        val monthName = ARABIC_MONTHS.getOrElse(monthIdx) { monthStr }
        return "$monthName $year"
    }

    fun yearMonthKey(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = scratchCal(timeZone).apply { timeInMillis = millis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val sb = StringBuilder(7)
        if (y < 1000) sb.append(y.toString().padStart(4, '0')) else sb.append(y)
        sb.append('-')
        if (m < 10) sb.append('0')
        sb.append(m)
        return sb.toString()
    }

    fun dayKey(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = scratchCal(timeZone).apply { timeInMillis = millis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val sb = StringBuilder(10)
        if (y < 1000) sb.append(y.toString().padStart(4, '0')) else sb.append(y)
        sb.append('-')
        if (m < 10) sb.append('0')
        sb.append(m)
        sb.append('-')
        if (d < 10) sb.append('0')
        sb.append(d)
        return sb.toString()
    }

    fun formatIsoDate(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String = dayKey(millis, timeZone)

    fun formatHijriDate(millis: Long): String {
        val cal = scratchCal(TimeZone.getDefault()).apply { timeInMillis = millis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val cacheKey = y * 10000 + m * 100 + d
        hijriCache[cacheKey]?.let { return it }

        val computed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val localDate = LocalDate.of(y, m, d)
            val hijri = HijrahDate.from(localDate)
            val hd = hijri.get(ChronoField.DAY_OF_MONTH)
            val hm = HIJRI_MONTHS.getOrElse(hijri.get(ChronoField.MONTH_OF_YEAR) - 1) { "" }
            val hy = hijri.get(ChronoField.YEAR)
            "$hd $hm $hy هـ"
        } else {
            val local = jdToHijri(gregorianToJd(y, m, d))
            "${local.third} ${HIJRI_MONTHS.getOrElse(local.second - 1) { "" }} ${local.first} هـ"
        }
        hijriCache[cacheKey] = computed
        return computed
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
        val cal = scratchCal(TimeZone.getDefault()).apply { timeInMillis = nowMillis }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        return (maxDay - today + 1).coerceAtLeast(1)
    }
}
