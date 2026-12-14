package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.AiConversationSession
import com.example.core.ai.AiConversationStore
import com.example.core.ai.QuickButtonSpec
import com.example.core.ai.mergeNewButton
import com.example.ui.viewmodel.AiChatMessage
import com.example.core.common.ArabicTextUtils
import com.example.core.common.CategoryIconMapper
import com.example.core.common.CustomQuickButton
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.QuickExpenseParser
import com.example.core.common.SmartExpenseMemory
import com.example.core.common.UuidGenerator
import com.example.core.database.ExpenseEntity
import com.example.core.database.SyncState
import com.example.data.FamilyExpensesRepository
import com.example.domain.BudgetCalculator
import com.example.domain.BudgetHealthStatus
import com.example.domain.ConsumptionTracker
import com.example.domain.DuplicateDetector
import com.example.domain.DuplicateLevel
import com.example.domain.ImportExportManager
import com.example.domain.ReportsEngine
import com.example.domain.TrendDirection
import com.example.ui.viewmodel.DateRangeFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DomainAndSyncTest {

    private fun calMillis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        return Calendar.getInstance(TimeZone.getDefault()).apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun makeExpense(
        id: String = UuidGenerator.nextId("EXP"),
        itemName: String,
        beneficiary: String = "المنزل",
        amountMajor: Double,
        spentAt: Long,
        notes: String = "",
        editedManually: Boolean = false
    ): ExpenseEntity {
        val key = ArabicTextUtils.normalizeArabic(itemName)
        val minor = MoneyUtils.toMinorUnits(amountMajor)
        return ExpenseEntity(
            id = id,
            itemName = itemName,
            itemKey = key,
            beneficiary = beneficiary,
            amountMinor = minor,
            notes = notes,
            dateText = DateTimeUtils.formatOfficialArabicDate(spentAt),
            amountText = MoneyUtils.formatNumber(minor),
            spentAt = spentAt,
            createdAt = spentAt,
            createdBy = "owner",
            createdByName = "مدير",
            updatedAt = spentAt,
            updatedBy = "owner",
            editedManually = editedManually,
            contentSig = ArabicTextUtils.computeContentSig(key, beneficiary, minor, spentAt),
            syncState = SyncState.SYNCED
        )
    }

    @Test
    fun `smart date parser handles all 9 reference inputs`() {
        val ref = calMillis(2026, 2, 20)

        fun assertYmd(parsed: Long?, y: Int, m: Int, d: Int) {
            assertNotNull("Expected valid parsed date for $y-$m-$d", parsed)
            val c = Calendar.getInstance().apply { timeInMillis = parsed!! }
            assertEquals(y, c.get(Calendar.YEAR))
            assertEquals(m, c.get(Calendar.MONTH) + 1)
            assertEquals(d, c.get(Calendar.DAY_OF_MONTH))
            assertEquals(12, c.get(Calendar.HOUR_OF_DAY))
        }

        assertYmd(DateTimeUtils.parseSmartDate("14/1/2026", ref), 2026, 1, 14)
        assertYmd(DateTimeUtils.parseSmartDate("١٤/١/٢٠٢٦", ref), 2026, 1, 14)
        assertYmd(DateTimeUtils.parseSmartDate("2026-01-14", ref), 2026, 1, 14)
        assertYmd(DateTimeUtils.parseSmartDate("14/01", ref), 2026, 1, 14)
        assertYmd(DateTimeUtils.parseSmartDate("14", ref), 2026, 2, 14)
        assertYmd(DateTimeUtils.parseSmartDate("اليوم", ref), 2026, 2, 20)
        assertYmd(DateTimeUtils.parseSmartDate("أمس", ref), 2026, 2, 19)
        assertYmd(DateTimeUtils.parseSmartDate("14 يناير 2026", ref), 2026, 1, 14)
        assertNull(DateTimeUtils.parseSmartDate("32/13/2026", ref))
    }

    @Test
    fun `official arabic date and 12h time formatting`() {
        val ts = calMillis(2026, 1, 14, 15, 30)
        val formattedDate = DateTimeUtils.formatOfficialArabicDate(ts, false)
        assertTrue(formattedDate.contains("يناير"))
        assertTrue(formattedDate.contains("2026"))
        assertEquals("03:30 م", DateTimeUtils.formatTime12Hour(ts, false))
    }

    @Test
    fun `arabic normalization unifies alef teh-marbuta diacritics and tatweel`() {
        assertEquals(
            ArabicTextUtils.normalizeArabic("أحمد البقالةّ"),
            ArabicTextUtils.normalizeArabic("احمد البقاله")
        )
        assertEquals("قهوه", ArabicTextUtils.normalizeArabic("قَهْـوَة"))
    }

    @Test
    fun `budget calculator computes exact percentages statuses and share links`() {
        val e1 = BudgetCalculator.evaluate("غاز", "غاز", MoneyUtils.toMinorUnits(79.4), MoneyUtils.toMinorUnits(100.0))!!
        assertEquals(79, e1.percent)
        assertEquals(BudgetHealthStatus.SAFE, e1.status)

        val e2 = BudgetCalculator.evaluate("غاز", "غاز", MoneyUtils.toMinorUnits(80.0), MoneyUtils.toMinorUnits(100.0))!!
        assertEquals(80, e2.percent)
        assertEquals(BudgetHealthStatus.WARNING, e2.status)

        val e3 = BudgetCalculator.evaluate("غاز", "غاز", MoneyUtils.toMinorUnits(100.0), MoneyUtils.toMinorUnits(100.0))!!
        assertEquals(100, e3.percent)
        assertEquals(BudgetHealthStatus.WARNING, e3.status)

        val e4 = BudgetCalculator.evaluate("غاز", "غاز", MoneyUtils.toMinorUnits(125.0), MoneyUtils.toMinorUnits(100.0))!!
        assertEquals(125, e4.percent)
        assertEquals(BudgetHealthStatus.DANGER, e4.status)
        assertEquals(1.0f, e4.liquidFraction)

        val link = BudgetCalculator.encodeShareLink(2, 2026, mapOf("غاز" to 5000L), 123456L)
        val decoded = BudgetCalculator.decodeShareLink(link)!!
        assertEquals(2, decoded.month)
        assertEquals(2026, decoded.year)
        assertEquals(5000L, decoded.budgetsMajor["غاز"])
    }

    @Test
    fun `consumption tracker tracks days across months and same-month preview`() {
        val jan28 = calMillis(2026, 1, 28)
        val feb1 = calMillis(2026, 2, 1)
        val feb10 = calMillis(2026, 2, 10)

        val list = listOf(
            makeExpense(itemName = "حليب", amountMajor = 500.0, spentAt = jan28),
            makeExpense(itemName = "حليب", amountMajor = 500.0, spentAt = feb1)
        )
        val updated = ConsumptionTracker.calculateAllItemsConsumption(list)
        assertNull(updated[0].daysSinceLast)
        assertEquals(4, updated[1].daysSinceLast)
        assertTrue(updated[1].tracked)

        val sameMonthDays = ConsumptionTracker.findPreviousPurchaseInSameMonth("حليب", feb10, updated)
        assertEquals(9, sameMonthDays)
    }

    @Test
    fun `reports engine respects 15 percent monthly trend and 10 percent whatsapp threshold`() {
        assertEquals(TrendDirection.STABLE, ReportsEngine.evaluateMonthlyTrend(10000L, 11400L))
        assertEquals(TrendDirection.INCREASE, ReportsEngine.evaluateMonthlyTrend(10000L, 11600L))
        assertEquals(TrendDirection.DECREASE, ReportsEngine.evaluateMonthlyTrend(10000L, 8400L))

        val jan = calMillis(2026, 1, 10)
        val feb = calMillis(2026, 2, 10)
        val report = ReportsEngine.buildWhatsAppReport(
            expenses = listOf(
                makeExpense(itemName = "قهوة", amountMajor = 100.0, spentAt = jan),
                makeExpense(itemName = "قهوة", amountMajor = 109.0, spentAt = feb),
                makeExpense(itemName = "غاز", amountMajor = 100.0, spentAt = jan),
                makeExpense(itemName = "غاز", amountMajor = 120.0, spentAt = feb)
            ),
            periodLabel = "يناير - فبراير",
            selectedMonths = setOf("2026-01", "2026-02"),
            useArabicDigits = false
        )
        assertTrue(report.contains("مستقرة"))
        assertTrue(report.contains("قهوة"))
        assertTrue(report.contains("غاز"))
    }

    @Test
    fun `duplicate detector detects exact, near-time, and smart corrections`() {
        val t1 = calMillis(2026, 2, 1, 10, 0)
        val t2 = calMillis(2026, 2, 1, 10, 1)
        val e1 = makeExpense(itemName = "خبز", amountMajor = 200.0, spentAt = t1)
        val resExact = DuplicateDetector.checkCandidate(e1.id, null, "خبز", "المنزل", e1.amountMinor, t1, listOf(e1))
        assertEquals(DuplicateLevel.ID_MATCH, resExact.level)

        val resContent = DuplicateDetector.checkCandidate(null, null, "خبز", "المنزل", e1.amountMinor, t2, listOf(e1))
        assertEquals(DuplicateLevel.CONTENT_MATCH, resContent.level)

        val resNear = DuplicateDetector.checkCandidate(null, null, "خبز", "أحمد", e1.amountMinor, t2, listOf(e1))
        assertEquals(DuplicateLevel.NEAR_TIME_MATCH, resNear.level)

        val variants = listOf(
            makeExpense(itemName = "بقالة", amountMajor = 100.0, spentAt = t1),
            makeExpense(itemName = "بقاله", amountMajor = 100.0, spentAt = t2)
        )
        val suggestions = DuplicateDetector.findSmartCorrections(variants, emptySet())
        assertEquals(1, suggestions.size)
    }

    @Test
    fun `quick expense parser extracts arabic words numbers and dates`() {
        val ref = calMillis(2026, 2, 20)
        val p = QuickExpenseParser.parse("اشتريت غاز 3 ألف ونصف أمس", ref)
        assertEquals("غاز", p.itemName)
        assertEquals(350_000L, p.amountMinor)
        assertNotNull(p.spentAtMillis)
    }

    @Test
    fun `xlsx round trip and legacy json migration are idempotent with matching totals`() {
        val t = calMillis(2026, 2, 15)
        val exp = makeExpense(itemName = "خضار", amountMajor = 1500.0, spentAt = t)
        val baos = ByteArrayOutputStream()
        ImportExportManager.exportToXlsx(baos, listOf(exp), emptyList(), emptyMap())

        val preview = ImportExportManager.parseSpreadsheetOrCsv(
            input = ByteArrayInputStream(baos.toByteArray()),
            fileName = "export.xlsx",
            existingExpenses = emptyList(),
            actorUid = "u1",
            actorName = "مجد",
            hiddenItems = emptySet()
        )
        assertEquals(1, preview.uniqueRows.size)
        assertEquals(MoneyUtils.toMinorUnits(1500.0), preview.uniqueRows.first().expense.amountMinor)

        val legacyJson = """
            {
              "expenses": {
                "-Legacy1": {"item": "غاز", "beneficiary": "المنزل", "amount": 3000, "spentAt": $t},
                "-Legacy2": {"item": "ماء", "beneficiary": "المنزل", "amount": 500, "spentAt": $t}
              }
            }
        """.trimIndent()
        val firstRun = ImportExportManager.parseBackupOrLegacyJson(legacyJson, emptyList(), "u1", "مجد")
        assertEquals(2, firstRun.expensesImported)
        assertTrue(firstRun.totalMatches)

        val secondRun = ImportExportManager.parseBackupOrLegacyJson(legacyJson, firstRun.parsedExpenses, "u1", "مجد")
        assertEquals(0, secondRun.expensesImported)
        assertEquals(2, secondRun.expensesSkippedExisting)
        assertFalse(secondRun.parsedExpenses.isNotEmpty())
    }

    @Test
    fun `custom quick button json round trip and merge preserves latest items`() {
        val spec1 = QuickButtonSpec(
            label = "قهوة الصباح",
            emoji = "☕",
            itemName = "قهوة",
            beneficiary = "المنزل",
            amountMajor = 500.0,
            currency = "YER"
        )
        val merged = CustomQuickButton.mergeNewButton(emptyList(), spec1)
        assertEquals(1, merged.size)
        val encoded = CustomQuickButton.encodeList(merged)
        val decoded = CustomQuickButton.decodeList(encoded)
        assertEquals(1, decoded.size)
        assertEquals("قهوة الصباح", decoded.first().label)
        assertEquals(500.0, decoded.first().amountMajor, 0.001)
        assertEquals("YER", decoded.first().currency)
    }

    @Test
    fun `legacy RTDB migration URL validator enforces HTTPS and Firebase RTDB host allowlist`() {
        assertEquals(
            "https://my-family-app.firebaseio.com/.json",
            FamilyExpensesRepository.validateLegacyRtdbJsonUrl("https://my-family-app.firebaseio.com")
        )
        assertEquals(
            "https://my-family-app-default-rtdb.europe-west1.firebasedatabase.app/.json",
            FamilyExpensesRepository.validateLegacyRtdbJsonUrl("https://my-family-app-default-rtdb.europe-west1.firebasedatabase.app/")
        )

        assertTrue(runCatching { FamilyExpensesRepository.validateLegacyRtdbJsonUrl("http://my-app.firebaseio.com") }.isFailure)
        assertTrue(runCatching { FamilyExpensesRepository.validateLegacyRtdbJsonUrl("https://evil.com/data.json") }.isFailure)
        assertTrue(runCatching { FamilyExpensesRepository.validateLegacyRtdbJsonUrl("https://user:pass@my-app.firebaseio.com") }.isFailure)
        assertTrue(runCatching { FamilyExpensesRepository.validateLegacyRtdbJsonUrl("https://firebaseio.com") }.isFailure)
        assertTrue(runCatching { FamilyExpensesRepository.validateLegacyRtdbJsonUrl("") }.isFailure)
    }

    @Test
    fun `decodeShareLink rejects oversized tokens cleanly`() {
        val encoded = BudgetCalculator.encodeShareLink(12, 2026, mapOf("غاز" to 3000L))
        val parsed = BudgetCalculator.decodeShareLink(encoded)
        assertNotNull(parsed)
        assertEquals(3000L, parsed?.budgetsMajor?.get("غاز"))

        val oversized = "familyexpenses://budget?d=" + "A".repeat(70_000)
        assertNull(BudgetCalculator.decodeShareLink(oversized))
    }

    @Test
    fun `utc picker millis round trips to exact calendar date across timezones`() {
        listOf("America/Los_Angeles", "Asia/Aden", "UTC").forEach { tzId ->
            val tz = TimeZone.getTimeZone(tzId)
            val localDate = Calendar.getInstance(tz).apply {
                set(2026, Calendar.MARCH, 5, 22, 45, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val utcPicker = DateTimeUtils.localMillisToUtcPickerMillis(localDate, tz)
            val roundTripNoon = DateTimeUtils.utcPickerMillisToLocalNoon(utcPicker, tz)
            assertEquals("2026-03-05", DateTimeUtils.formatIsoDate(roundTripNoon, tz))
        }
    }

    @Test
    fun `date range filter normalizes swapped bounds and matches full inclusive days`() {
        val dec01Morning = calMillis(2026, 12, 1, 0, 5)
        val dec05Late = calMillis(2026, 12, 5, 23, 55)
        val dec10Noon = calMillis(2026, 12, 10, 12, 0)
        val nov30Late = calMillis(2026, 11, 30, 23, 59)
        val dec06Early = calMillis(2026, 12, 6, 0, 0)

        // Swapped start & end
        val swapped = DateRangeFilter(
            startMillis = calMillis(2026, 12, 5, 12, 0),
            endMillis = calMillis(2026, 12, 1, 12, 0)
        )
        assertTrue(swapped.isActive)
        val norm = swapped.normalized()
        assertTrue(norm.startMillis!! <= norm.endMillis!!)
        assertTrue(swapped.matches(dec01Morning))
        assertTrue(swapped.matches(dec05Late))
        assertFalse(swapped.matches(nov30Late))
        assertFalse(swapped.matches(dec06Early))

        // Open-ended start only
        val fromDec05 = DateRangeFilter(startMillis = dec05Late, endMillis = null)
        assertTrue(fromDec05.matches(dec05Late))
        assertTrue(fromDec05.matches(dec10Noon))
        assertFalse(fromDec05.matches(dec01Morning))

        // Same day label collapses to single date
        val singleDay = DateRangeFilter(startMillis = dec01Morning, endMillis = calMillis(2026, 12, 1, 20, 0))
        assertFalse(singleDay.formatLabel(false).contains("←"))
    }

    @Test
    fun `quick expense parser splits fields on non-decimal dot and parses amounts without dot`() {
        val ref = calMillis(2026, 12, 10)

        val p1 = QuickExpenseParser.parse("المدير . بنزين 5000", ref)
        assertEquals("المدير", p1.beneficiary)
        assertEquals("بنزين", p1.itemName)
        assertEquals(500_000L, p1.amountMinor)

        val p2 = QuickExpenseParser.parse("وقود وطاقة . ديزل 3.5 ألف", ref)
        assertEquals("وقود وطاقة", p2.categoryGroup)
        assertEquals("ديزل", p2.itemName)
        assertEquals(350_000L, p2.amountMinor)

        val p3 = QuickExpenseParser.parse("خبز500", ref)
        assertEquals("خبز", p3.itemName)
        assertEquals(50_000L, p3.amountMinor)
    }

    @Test
    fun `category icon mapper maps semantic keywords deterministically without random pizza`() {
        assertEquals("🥖", CategoryIconMapper.iconFor("خبز"))
        assertEquals("🥖", CategoryIconMapper.iconFor("روتي وعيش"))
        assertEquals("🍕", CategoryIconMapper.iconFor("بيتزا"))
        assertEquals("🔥", CategoryIconMapper.iconFor("غاز منزلي"))
        assertEquals("⛽", CategoryIconMapper.iconFor("بنزين"))
        assertEquals("💊", CategoryIconMapper.iconFor("دواء"))
        assertEquals("☕", CategoryIconMapper.iconFor("قهوة"))
        assertEquals("🧾", CategoryIconMapper.iconFor("شيء غير مصنف"))
    }

    @Test
    fun `smart expense memory ranks prefix matches first by highest frequency and predicts beneficiary and quick amounts`() {
        val t1 = calMillis(2026, 12, 1)
        val t2 = calMillis(2026, 12, 5)
        val expenses = listOf(
            makeExpense(itemName = "مخبز", amountMajor = 1000.0, spentAt = t1),
            makeExpense(itemName = "مخبز", amountMajor = 1000.0, spentAt = t2),
            makeExpense(itemName = "مخبز", amountMajor = 1000.0, spentAt = t2),
            makeExpense(itemName = "خبز طازج", amountMajor = 300.0, spentAt = t1),
            makeExpense(itemName = "خبز", amountMajor = 500.0, spentAt = t1),
            makeExpense(itemName = "خبز", amountMajor = 500.0, spentAt = t1),
            makeExpense(itemName = "خبز", amountMajor = 500.0, spentAt = t2),
            makeExpense(itemName = "خبز", amountMajor = 500.0, spentAt = t2),
            makeExpense(itemName = "بنزين", beneficiary = "السيارة", amountMajor = 4000.0, spentAt = t1),
            makeExpense(itemName = "بنزين", beneficiary = "السيارة", amountMajor = 5000.0, spentAt = t2)
        )

        val ranked = SmartExpenseMemory.rankItemSuggestions("خ", expenses)
        assertTrue(ranked.size >= 3)
        // Starts-with ("خبز" x4, "خبز طازج" x1) must come BEFORE contains ("مخبز" x3)
        assertEquals("خبز", ranked[0].itemName)
        assertEquals("خبز طازج", ranked[1].itemName)
        assertEquals("مخبز", ranked[2].itemName)

        val prediction = SmartExpenseMemory.predictContextForEntry("بنزين", "", expenses)
        assertEquals("السيارة", prediction.recommendedBeneficiary)
        assertEquals("وقود وطاقة", prediction.suggestedCategoryGroup)
        assertTrue(prediction.quickAmountsMinor.contains(500_000L))
        assertTrue(prediction.quickAmountsMinor.contains(400_000L))
    }

    @Test
    fun `quick expense parser maps two-segment item dot subcategory to itemName and categoryGroup`() {
        val ref = calMillis(2026, 12, 10)
        val parsed = QuickExpenseParser.parse("خضروات . طماط 1500", ref)
        assertEquals("خضروات", parsed.itemName)
        assertEquals("طماط", parsed.categoryGroup)
        assertEquals(150_000L, parsed.amountMinor)
    }

    @Test
    fun `ai conversation store persists loads and deletes sessions`() {
        val ctx = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val store = AiConversationStore(ctx)
        store.clearAll()

        val s1 = AiConversationSession(
            id = "session-1",
            title = "تحليل مصاريف ديسمبر",
            updatedAtMillis = 2_000_000L,
            messages = listOf(
                AiChatMessage(id = "m1", isUser = true, text = "حلّل مصاريفي"),
                AiChatMessage(id = "m2", isUser = false, text = "إجمالي ديسمبر ممتاز", summaryBullets = listOf("البند الأعلى: خضروات"))
            )
        )
        val s2 = AiConversationSession(
            id = "session-2",
            title = "خطة توفير",
            updatedAtMillis = 1_000_000L,
            messages = listOf(AiChatMessage(id = "m3", isUser = true, text = "اقترح توفير"))
        )

        store.upsertSession(s2)
        val afterBoth = store.upsertSession(s1)
        assertEquals(2, afterBoth.size)
        assertEquals("session-1", afterBoth.first().id)

        val reloaded = store.loadSessions()
        assertEquals(2, reloaded.size)
        assertEquals(2, reloaded.first().messages.size)
        assertEquals("البند الأعلى: خضروات", reloaded.first().messages[1].summaryBullets.first())

        val afterDelete = store.deleteSession("session-1")
        assertEquals(1, afterDelete.size)
        assertEquals("session-2", afterDelete.first().id)
        store.clearAll()
    }

    @Test
    fun `two-year 2500 expense analytics pipeline executes accurately and rapidly`() {
        val baseTime = calMillis(2025, 1, 1, 12, 0)
        val itemNames = listOf("خضروات", "خبز", "بنزين", "كهرباء", "ماء", "دواء", "لحوم", "مواصلات", "إيجار", "إنترنت", "قهوة", "فواكه")
        val subCats = listOf("طماط", "روتي", "أوكتان", "فاتورة", "تحلية", "مسكن", "بلدي", "أجرة", "شهري", "ألياف", "عربية", "موسمية")
        val beneficiaries = listOf("المنزل", "الأب", "الأم", "المدير")
        val dayMs = 86_400_000L

        val expenses = ArrayList<ExpenseEntity>(2500)
        for (i in 0 until 2500) {
            val spentAt = baseTime + (i % 720) * dayMs + (i % 12) * 3_600_000L
            val name = itemNames[i % itemNames.size]
            val sub = subCats[i % subCats.size]
            val ben = beneficiaries[i % beneficiaries.size]
            val key = ArabicTextUtils.normalizeArabic(name)
            val minor = ((i % 20) + 1) * 50_000L
            expenses.add(
                ExpenseEntity(
                    id = "EXP_$i",
                    itemName = name,
                    itemKey = key,
                    categoryGroup = sub,
                    beneficiary = ben,
                    amountMinor = minor,
                    notes = "",
                    dateText = DateTimeUtils.formatOfficialArabicDate(spentAt),
                    amountText = MoneyUtils.formatNumber(minor),
                    spentAt = spentAt,
                    createdAt = spentAt,
                    createdBy = "owner",
                    createdByName = "مدير",
                    updatedAt = spentAt,
                    updatedBy = "owner",
                    editedManually = false,
                    contentSig = ArabicTextUtils.computeContentSig(key, ben, minor, spentAt),
                    syncState = SyncState.SYNCED
                )
            )
        }

        val startNs = System.nanoTime()
        val top10 = ReportsEngine.computeTopCategories(expenses, 10)
        val comparison = ReportsEngine.computeMonthlyComparison(expenses)
        val slices = ReportsEngine.buildChartSlices(expenses)
        val plan = BudgetCalculator.calculateMonthlyPlan(expenses)
        val dupes = DuplicateDetector.findDuplicateGroups(expenses)
        val mapperHits = expenses.sumOf { CategoryIconMapper.visualFor(it.itemName, it.categoryGroup).emoji.length }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertEquals(10, top10.size)
        assertNotNull(comparison)
        assertTrue(comparison!!.months.size >= 12)
        assertTrue(slices.isNotEmpty())
        assertEquals(itemNames.size, plan.size)
        assertTrue(dupes.isNotEmpty())
        assertTrue(mapperHits > 2500)
        assertTrue("Expected < 2000ms for 2,500 expenses, got ${elapsedMs}ms", elapsedMs < 2000L)
    }
}

