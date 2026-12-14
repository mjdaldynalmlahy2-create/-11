package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.core.common.DateTimeUtils
import com.example.domain.DemoDataGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DemoDataGeneratorTest {

    private lateinit var app: FamilyExpensesApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        runBlocking(Dispatchers.IO) {
            app.repository.clearDemoDataOnly()
            app.repository.db.expenseDao().deleteAllHard()
            app.repository.prefs.setDemoYearSeeded(false)
            app.repository.prefs.setMonthlyBudgetMinor(0L)
            app.repository.prefs.clearFamilySession()
        }
    }

    private fun calMillis(year: Int, month: Int, day: Int, hour: Int = 18, minute: Int = 0): Long {
        return Calendar.getInstance(TimeZone.getDefault()).apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `generateFullYear spans 12 consecutive months without future dates across edge calendar days`() {
        val idPattern = Regex("^[a-zA-Z0-9_\\-]+$")
        val referenceTimestamps = listOf(
            calMillis(2026, 12, 11),
            calMillis(2026, 1, 1, hour = 9),
            calMillis(2026, 3, 31, hour = 20),
            calMillis(2024, 2, 29, hour = 15)
        )

        referenceTimestamps.forEach { nowMillis ->
            val bundle = DemoDataGenerator.generateFullYear(
                nowMillis = nowMillis,
                actorUid = "uid-owner-test",
                actorName = "أحمد"
            )

            val distinctMonths = bundle.expenses.map { DateTimeUtils.yearMonthKey(it.spentAt) }.distinct()
            assertEquals("Expected 12 distinct months for ref=$nowMillis", 12, distinctMonths.size)

            val todayKey = DateTimeUtils.dayKey(nowMillis)
            val todayCount = bundle.expenses.count { DateTimeUtils.dayKey(it.spentAt) == todayKey }
            assertTrue("Expected at least 2 expenses today", todayCount >= 2)

            val weekCount = bundle.expenses.count { it.spentAt >= nowMillis - 6L * 86_400_000L }
            assertTrue("Expected at least 4 expenses in the last week", weekCount >= 4)

            assertTrue(bundle.expenses.all { it.amountMinor > 0L })
            assertTrue(bundle.expenses.all { it.currency == "YER" })
            assertTrue(bundle.expenses.all { it.spentAt in 1L..nowMillis })
            assertTrue(bundle.expenses.all { idPattern.matches(it.id) && it.id.startsWith(DemoDataGenerator.DEMO_ID_PREFIX) })
            assertTrue(bundle.receivables.all { idPattern.matches(it.id) })
            assertTrue(bundle.payments.all { idPattern.matches(it.id) })
            assertTrue(bundle.notes.all { idPattern.matches(it.id) })
            assertTrue(bundle.budgets.size >= 10)
            assertTrue(bundle.recurringTemplates.size >= 4)
        }
    }

    @Test
    fun `repository seeds full year once and clearDemoDataOnly preserves real user expenses`() = runBlocking(Dispatchers.IO) {
        val repo = app.repository
        repo.prefs.setActiveFamilySession("", "سجل محلي", "OWNER", "local_owner")

        val seededCount = repo.seedFullYearDemoDataIfEligible()
        assertTrue(seededCount >= 140)
        assertEquals(0, repo.seedFullYearDemoDataIfEligible())

        val prefsAfterSeed = repo.prefs.settingsFlow.first()
        assertTrue(prefsAfterSeed.demoYearSeeded)
        assertTrue(prefsAfterSeed.monthlyBudgetMinor > 0L)

        val activeAfterSeed = repo.activeExpenses.first()
        assertEquals(seededCount, activeAfterSeed.size)
        assertEquals(12, activeAfterSeed.map { DateTimeUtils.yearMonthKey(it.spentAt) }.distinct().size)
        assertTrue(repo.receivables.first().isNotEmpty())
        assertTrue(repo.notes.first().isNotEmpty())
        assertTrue(repo.budgets.first().isNotEmpty())
        assertTrue(repo.recurringTemplates.first().isNotEmpty())

        // Add a real user expense
        val realRes = repo.addExpense(
            itemName = "هدية عائلية خاصة",
            beneficiary = "العائلة",
            amountMinor = 25_000L * 100L,
            currency = "YER",
            fxRate = null,
            notes = "مصروف حقيقي",
            spentAtMillis = System.currentTimeMillis(),
            attachmentUris = emptyList()
        )
        assertTrue(realRes.isSuccess)
        val realId = realRes.getOrThrow().id

        val removed = repo.clearDemoDataOnly()
        assertTrue(removed > 0)

        val remainingExpenses = repo.activeExpenses.first()
        assertEquals(1, remainingExpenses.size)
        assertEquals(realId, remainingExpenses.first().id)
        assertFalse(remainingExpenses.first().id.startsWith(DemoDataGenerator.DEMO_ID_PREFIX))
        assertTrue(repo.receivables.first().isEmpty())
        assertTrue(repo.notes.first().isEmpty())
        assertTrue(repo.recurringTemplates.first().isEmpty())
    }

    @Test
    fun `demo_full_year_backup json file is valid and imports 12 full months`() {
        val outFile = java.io.File("../samples/demo_full_year_backup.json")
        assertTrue("samples/demo_full_year_backup.json must exist at repository root", outFile.exists())
        val raw = outFile.readText(Charsets.UTF_8)
        val report = com.example.domain.ImportExportManager.parseBackupOrLegacyJson(
            rawJson = raw,
            existingExpenses = emptyList(),
            actorUid = "import_user",
            actorName = "مدير النظام"
        )
        assertTrue(report.errors.isEmpty())
        assertTrue(report.expensesImported >= 140)
        assertEquals(12, report.parsedExpenses.map { DateTimeUtils.yearMonthKey(it.spentAt) }.distinct().size)
        assertTrue(report.receivablesImported >= 4)
        assertTrue(report.notesImported >= 4)
        assertTrue(report.budgetsImported >= 10)
        assertTrue(report.totalMatches)
    }
}
