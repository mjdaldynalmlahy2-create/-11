package com.example

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppUserSettings
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.SyncMode
import com.example.core.database.ExpenseEntity
import com.example.core.database.ReceivableType
import com.example.core.sync.DailyNotificationContent
import com.example.core.sync.NotificationChannels
import com.example.domain.BudgetPlanRow
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.ChartKind
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ViewerPermissionsAndNotificationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.db.expenseDao().purgeById("e_protected")
            app.repository.db.auditAndActivityDao().clearActivityLogs()
            app.repository.prefs.clearFamilySession()
            app.repository.prefs.setVisitorName("")
            app.repository.prefs.setReminderTime("22:00")
            app.repository.prefs.setMonthlyBudgetMinor(0L)
            app.repository.prefs.setContinuousExpenseEntry(false)
            app.repository.prefs.setSyncMode(SyncMode.AUTO)
            app.repository.prefs.setLastSeenViewerActivityAt(0L)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun sampleExpense(id: String = "e_1"): ExpenseEntity {
        val now = System.currentTimeMillis()
        return ExpenseEntity(
            id = id,
            itemName = "خبز",
            itemKey = "خبز",
            beneficiary = "البيت",
            amountMinor = 50000L,
            categoryGroup = "مواد غذائية",
            spentAt = now,
            createdAt = now,
            createdBy = "owner_1",
            createdByName = "المدير",
            updatedAt = now,
            updatedBy = "owner_1",
            contentSig = "sig_$id"
        )
    }

    @Test
    fun `viewer UI hides edit budget and manager controls even when offline with blank familyId`() {
        val offlineViewer = AppUserSettings(
            activeFamilyId = "",
            activeFamilyName = "عائلتي",
            activeRole = "VIEWER",
            visitorName = "سالم",
            expenseDisplayMode = ExpenseDisplayMode.DETAILED_LIST
        )
        val cat = CategoryAggregation(
            itemKey = "خبز",
            displayName = "خبز",
            totalMinor = 50000L,
            count = 1,
            percentOfScope = 100.0,
            lastSpentAt = System.currentTimeMillis(),
            lastPurchaseDays = null,
            isHidden = false,
            budgetEval = null
        )

        composeRule.setContent {
            FamilyExpensesTheme {
                CategoriesScreen(
                    settings = offlineViewer,
                    categories = listOf(cat),
                    scopedExpenses = listOf(sampleExpense()),
                    budgets = emptyList(),
                    showHidden = false,
                    onToggleShowHidden = {},
                    onToggleHideCategory = {},
                    onSaveBudget = { _, _, _ -> },
                    onOpenCategoryDetail = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_card_خبز").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("تعديل الميزانية").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("إخفاء أو إظهار البند").assertDoesNotExist()
    }

    @Test
    fun `reports screen budget plan tab hides import link and adopt buttons for viewer`() {
        val offlineViewer = AppUserSettings(
            activeFamilyId = "",
            activeFamilyName = "عائلتي",
            activeRole = "VIEWER",
            visitorName = "سالم"
        )
        val planRow = BudgetPlanRow(
            itemKey = "خبز",
            displayName = "خبز",
            totalMinor = 150000L,
            activeMonthsCount = 1,
            suggestedMonthlyMinor = 150000L
        )

        composeRule.setContent {
            FamilyExpensesTheme {
                ReportsScreen(
                    settings = offlineViewer,
                    chartKind = ChartKind.PIE,
                    chartSlices = listOf("خبز" to 150000L),
                    monthlyComparison = null,
                    top10 = emptyList(),
                    budgetPlanRows = listOf(planRow),
                    budgetHistory = emptyList(),
                    scopedExpenses = listOf(sampleExpense()),
                    initialTab = 3,
                    onChartKindChange = {},
                    onShareWhatsApp = {},
                    onExportExcel = {},
                    onExportPdf = {},
                    onApplyPlanBudget = { _, _, _ -> },
                    onShareBudgetLink = {},
                    onImportBudgetLink = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مشاركة الخطة").assertIsDisplayed()
        composeRule.onNodeWithText("استيراد رابط").assertDoesNotExist()
        composeRule.onNodeWithText("اعتماد").assertDoesNotExist()
    }

    @Test
    fun `settings screen hides manager cards for viewer and allows interactive notification hour selection`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.prefs.setActiveFamilySession("", "عائلتي", "VIEWER", "")
            app.repository.prefs.setVisitorName("أحمد")
            app.repository.prefs.setReminderTime("22:00")
        }
        val vm = MainViewModel(app, app.repository, app.soundManager)
        val viewerSettings = AppUserSettings(
            activeFamilyId = "",
            activeFamilyName = "عائلتي",
            activeRole = "VIEWER",
            visitorName = "أحمد",
            reminderTime = "22:00"
        )

        composeRule.setContent {
            FamilyExpensesTheme {
                SettingsScreen(
                    vm = vm,
                    settings = viewerSettings,
                    biometricEnabled = false,
                    appLockEnabled = false,
                    flagSecureEnabled = false,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Manager-only cards/switches must not exist for VIEWER (even offline)
        composeRule.onNodeWithTag("settings_budget_ticker_card").assertDoesNotExist()
        composeRule.onNodeWithTag("continuous_entry_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("visitor_notifications_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("skip_reminder_today_switch").assertDoesNotExist()

        // Scroll to Viewer daily reminder selector and verify presets + manual input save
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("reminder_preset_8"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("🔔 تنبيه الاطلاع اليومي للمشاهد").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_preset_8").performClick()
        Thread.sleep(60)
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        val afterPreset = runBlocking(Dispatchers.IO) {
            withTimeout(5_000) {
                app.repository.prefs.settingsFlow.first { it.reminderTime == "08:00" }
            }
        }
        assertEquals("08:00", afterPreset.reminderTime)

        // Manual Arabic-digit input also normalizes and persists
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("reminder_time_input"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reminder_time_input").performTextReplacement("١٩:٣٠")
        composeRule.onNodeWithTag("reminder_time_save_button").performClick()
        Thread.sleep(60)
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        val afterManual = runBlocking(Dispatchers.IO) {
            withTimeout(5_000) {
                app.repository.prefs.settingsFlow.first { it.reminderTime == "19:30" }
            }
        }
        assertEquals("19:30", afterManual.reminderTime)
    }

    @Test
    fun `MainViewModel blocks data mutations when activeRole is VIEWER`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val existing = sampleExpense("e_protected")
        val beforeBudgets = runBlocking(Dispatchers.IO) {
            app.repository.db.expenseDao().upsert(existing)
            app.repository.prefs.setActiveFamilySession("", "عائلتي", "VIEWER", "")
            app.repository.prefs.setVisitorName("مشاهد")
            app.repository.prefs.setMonthlyBudgetMinor(100_000L)
            app.repository.prefs.setContinuousExpenseEntry(false)
            app.repository.db.budgetDao().getAllSync().size
        }
        val beforeReceivables = runBlocking(Dispatchers.IO) {
            app.repository.db.receivableDao().getAllActiveSync().size
        }

        val vm = MainViewModel(app, app.repository, app.soundManager)
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(60)
        shadowOf(Looper.getMainLooper()).idle()

        vm.saveExpense(
            editingId = null,
            itemName = "محاولة إضافة",
            beneficiary = "البيت",
            amountMinor = 250_000L,
            currency = "YER",
            fxRate = null,
            notes = "",
            spentAtMillis = System.currentTimeMillis(),
            attachmentUris = emptyList(),
            categoryGroup = "أخرى"
        )
        vm.deleteExpenseWithUndo("e_protected")
        vm.saveItemBudget("خبز_غير_موجود", "خبز", 99_000L)
        vm.setMonthlyBudgetMajor(999L)
        vm.setContinuousExpenseEntry(true)
        vm.addReceivable("زيد", 500_000L, ReceivableType.RECEIVABLE, null, "")

        Thread.sleep(150)
        shadowOf(Looper.getMainLooper()).idle()

        val (protectedRow, budgetsCount, receivablesCount, prefsAfter) = runBlocking(Dispatchers.IO) {
            val row = app.repository.db.expenseDao().getById("e_protected")
            val bCount = app.repository.db.budgetDao().getAllSync().size
            val rCount = app.repository.db.receivableDao().getAllActiveSync().size
            val s = app.repository.prefs.settingsFlow.first()
            listOf(row, bCount, rCount, s)
        }
        val exp = protectedRow as? ExpenseEntity
        val sAfter = prefsAfter as AppUserSettings
        assertTrue("Protected expense must not be soft-deleted", exp != null && exp.deletedAt == null)
        assertEquals(beforeBudgets, budgetsCount)
        assertEquals(beforeReceivables, receivablesCount)
        assertEquals(100_000L, sAfter.monthlyBudgetMinor)
        assertFalse(sAfter.continuousExpenseEntry)
    }

    @Test
    fun `role notification copy differs sharply between viewer and owner and formats Arabic time`() {
        val viewerCopy = DailyNotificationContent.buildDailyReminderCopy(
            role = "VIEWER",
            visitorName = "سعيد",
            familyName = "آل محمد"
        )
        assertTrue(viewerCopy.title.contains("آل محمد"))
        assertTrue(viewerCopy.body.contains("سعيد"))
        assertTrue(viewerCopy.body.contains("اطّلع"))
        assertFalse(viewerCopy.title.contains("أضف"))
        assertFalse(viewerCopy.body.contains("تسجيل"))

        val ownerCopy = DailyNotificationContent.buildDailyReminderCopy(
            role = "OWNER",
            visitorName = "أبو علي",
            familyName = "آل محمد"
        )
        assertTrue(ownerCopy.title.contains("أضف مصاريف اليوم"))
        assertTrue(ownerCopy.body.contains("تسجيل"))

        val entryAlert = DailyNotificationContent.buildViewerEntryCopy(
            visitorName = "سارة",
            role = "VIEWER",
            atMillis = 1_700_000_000_000L,
            useArabicDigits = false
        )
        assertTrue(entryAlert.title.contains("مشاهد"))
        assertTrue(entryAlert.body.contains("سارة"))
        assertTrue(entryAlert.body.contains("للاطلاع على مصاريف العائلة"))

        assertEquals("10:00 مساءً", DailyNotificationContent.formatReminderTimeArabic("22:00", false))
        assertEquals("08:30 صباحاً", DailyNotificationContent.formatReminderTimeArabic("08:30", false))
        assertEquals("activity_v1", NotificationChannels.ACTIVITY)
    }

    @Test
    fun `viewer activity entry records local log and builds manager entry alert copy`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.recordVisitorActivityLocal("uid_viewer_1", "ندى", "VIEWER")
        }
        val logs = runBlocking(Dispatchers.IO) {
            app.repository.db.auditAndActivityDao().observeActivityLogs().first()
        }
        val match = logs.firstOrNull { it.role == "VIEWER" && it.displayName == "ندى" }
        assertTrue("Expected viewer entry activity log recorded, got $logs", match != null)

        val alert = DailyNotificationContent.buildViewerEntryCopy(
            visitorName = match!!.displayName,
            role = match.role,
            atMillis = match.at,
            useArabicDigits = false
        )
        assertTrue(alert.title.contains("مشاهد"))
        assertTrue(alert.body.contains("ندى"))
    }
}
