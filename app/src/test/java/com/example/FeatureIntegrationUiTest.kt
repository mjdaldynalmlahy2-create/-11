package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.ActivityLogEntity
import com.example.core.database.AuditAction
import com.example.core.database.AuditLogEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FeedbackEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteStatus
import com.example.core.database.NoteType
import com.example.core.database.RecurrenceFreq
import com.example.core.database.RecurringTemplateEntity
import com.example.core.security.LockoutState
import com.example.core.widget.ExpenseSummaryWidgetProvider
import com.example.domain.SystemDiagnostics
import com.example.ui.screens.AuthAndJoinScreen
import com.example.ui.screens.ExpenseDetailScreen
import com.example.ui.screens.LogsAndDiagnosticsScreen
import com.example.ui.screens.RecurringExpensesScreen
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.AuthSessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FeatureIntegrationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun resetState() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.prefs.clearFamilySession()
            app.repository.securityManager.resetLockout()
            app.repository.securityManager.setAppLockEnabled(false)
        }
    }

    @Test
    fun `auth screen opens join by invite dialog without exposing inline invite_code_input`() {
        var joinedCode = ""
        var joinedName = ""

        composeRule.setContent {
            FamilyExpensesTheme {
                AuthAndJoinScreen(
                    authState = AuthSessionState(
                        initialized = true,
                        firebaseUid = "uid-test-join",
                        email = "joiner@example.com",
                        displayName = "ماجد"
                    ),
                    lockoutState = LockoutState(),
                    activeFamilyId = "",
                    onGoogleSignIn = {},
                    onCreateFamily = { _, _, _ -> },
                    onViewerLogin = { _, _ -> },
                    onContinueOffline = { _, _ -> },
                    onJoinByInvite = { code, name ->
                        joinedCode = code
                        joinedName = name
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("invite_code_input").assertDoesNotExist()
        composeRule.onNodeWithTag("open_join_invite_dialog_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("join_invite_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("join_invite_code_input").performTextInput("AB12CD")
        composeRule.onNodeWithTag("join_invite_name_input").performTextReplacement("أبو أحمد")
        composeRule.onNodeWithTag("join_invite_submit_button").performClick()

        assertEquals("AB12CD", joinedCode)
        assertEquals("أبو أحمد", joinedName)
    }

    @Test
    fun `expense detail screen shows notes, allows reply, expands audit logs, and triggers share & category`() {
        val now = System.currentTimeMillis()
        val exp = ExpenseEntity(
            id = "EXP_TEST_1",
            itemName = "خبز وماء",
            itemKey = "خبز وماء",
            categoryGroup = "مواد غذائية",
            beneficiary = "البيت",
            amountMinor = 1500_00L,
            spentAt = now,
            createdAt = now,
            updatedAt = now,
            createdBy = "uid1",
            createdByName = "المدير",
            updatedBy = "uid1",
            contentSig = "sig_test_1"
        )
        val note = NoteEntity(
            id = "NOTE_1",
            text = "تأكد من وزن الفاتورة",
            authorUid = "uid2",
            authorName = "زائر",
            authorRole = "VIEWER",
            type = NoteType.EXPENSE,
            relatedExpenseId = exp.id,
            relatedItemKey = exp.itemKey,
            status = NoteStatus.PENDING,
            createdAt = now
        )
        val audit = AuditLogEntity(
            id = "AUD_1",
            entityType = "ExpenseEntity",
            entityId = exp.id,
            action = AuditAction.UPDATE,
            actorUid = "uid1",
            actorName = "أبو محمد",
            at = now,
            diffJson = "{\"amount\":1500}"
        )

        var repliedNoteId = ""
        var repliedText = ""
        var openedCategory = ""
        var sharedExpenseId = ""

        composeRule.setContent {
            FamilyExpensesTheme {
                ExpenseDetailScreen(
                    expense = exp,
                    attachments = emptyList(),
                    canEdit = true,
                    canDelete = true,
                    useArabicDigits = false,
                    expenseNotes = listOf(note),
                    expenseAuditLogs = listOf(audit),
                    isOwner = true,
                    onBack = {},
                    onEdit = {},
                    onDelete = {},
                    onAddExpenseNote = { _, _, _, _ -> },
                    onReplyNote = { n, r ->
                        repliedNoteId = n.id
                        repliedText = r
                    },
                    onOpenCategory = { openedCategory = it },
                    onShareExpense = { sharedExpenseId = it.id },
                    onCropAttachment = { _, _, _, _, _ -> },
                    onDeleteAttachment = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("share_expense_button").performClick()
        assertEquals(exp.id, sharedExpenseId)

        composeRule.onNodeWithTag("open_expense_category_button").performScrollTo().performClick()
        assertEquals(exp.itemKey, openedCategory)

        composeRule.onNodeWithTag("expense_note_card_${note.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("expense_note_reply_input_${note.id}").performScrollTo().performTextInput("تم التحقق")
        composeRule.onNodeWithTag("expense_note_reply_submit_${note.id}").performScrollTo().performClick()
        assertEquals(note.id, repliedNoteId)
        assertEquals("تم التحقق", repliedText)

        composeRule.onNodeWithTag("expense_audit_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expense_audit_row_${audit.id}").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `logs screen switches between visitors, audit trail, and feedback tabs`() {
        val now = System.currentTimeMillis()
        val activity = ActivityLogEntity(
            id = "ACT_1",
            uid = "u1",
            displayName = "خالد",
            role = "VIEWER",
            at = now,
            deviceLabel = "Pixel"
        )
        val audit = AuditLogEntity(
            id = "AUD_LOG_1",
            entityType = "ExpenseEntity",
            entityId = "EXP_2",
            action = AuditAction.CREATE,
            actorUid = "owner1",
            actorName = "أبو محمد",
            at = now,
            diffJson = "{}"
        )
        val feedback = FeedbackEntity(
            id = "FB_1",
            uid = "v1",
            rating = 5,
            comment = "تطبيق ممتاز وسريع",
            at = now,
            appVersion = "2.0.3",
            androidVersion = "Android 14",
            locale = "ar"
        )

        composeRule.setContent {
            FamilyExpensesTheme {
                LogsAndDiagnosticsScreen(
                    mode = "LOGS",
                    diagnostics = emptyList(),
                    isRunning = false,
                    errorLogs = emptyList(),
                    activityLogs = listOf(activity),
                    auditLogs = listOf(audit),
                    feedbackList = listOf(feedback),
                    showFeedbackTab = true,
                    onRunDiagnostics = {},
                    onClearErrors = {},
                    onClearActivity = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("👤 خالد (VIEWER)").assertIsDisplayed()

        composeRule.onNodeWithTag("logs_tab_audit").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audit_log_card_${audit.id}").assertIsDisplayed()

        composeRule.onNodeWithTag("logs_tab_feedback").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_card_${feedback.id}").assertIsDisplayed()
    }

    @Test
    fun `recurring expenses screen supports custom beneficiary and yearly frequency`() {
        var addedItem = ""
        var addedBen = ""
        var addedAmount = 0L
        var addedFreq: RecurrenceFreq? = null

        val template = RecurringTemplateEntity(
            id = "REC_1",
            itemName = "إيجار",
            beneficiary = "العائلة",
            amountMinor = 50000_00L,
            frequency = RecurrenceFreq.MONTHLY,
            nextDueMillis = System.currentTimeMillis() - 1000L,
            enabled = true,
            createdAt = System.currentTimeMillis() - 100000L
        )

        composeRule.setContent {
            FamilyExpensesTheme {
                RecurringExpensesScreen(
                    templates = listOf(template),
                    useArabicDigits = false,
                    onAddRecurring = { item, ben, amount, freq ->
                        addedItem = item
                        addedBen = ben
                        addedAmount = amount
                        addedFreq = freq
                    },
                    onToggleRecurring = {},
                    onDeleteRecurring = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("recurring_item_input").performTextInput("تجديد اشتراك")
        composeRule.onNodeWithTag("recurring_beneficiary_input").performTextReplacement("أحمد")
        composeRule.onNodeWithTag("recurring_amount_input").performTextInput("12000")
        composeRule.onNodeWithTag("recurring_freq_yearly").performScrollTo().performClick()
        composeRule.onNodeWithTag("recurring_save_button").performScrollTo().performClick()

        assertEquals("تجديد اشتراك", addedItem)
        assertEquals("أحمد", addedBen)
        assertEquals(12000_00L, addedAmount)
        assertEquals(RecurrenceFreq.YEARLY, addedFreq)

        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("recurring_card_${template.id}"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recurring_card_${template.id}").assertIsDisplayed()
        composeRule.onNodeWithText("مستحق الآن").assertIsDisplayed()
    }

    @Test
    fun `expense summary widget masks total when app lock is enabled and shows summary when unlocked`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val now = System.currentTimeMillis()

        runBlocking(Dispatchers.IO) {
            app.repository.db.expenseDao().deleteAllHard()
            app.repository.prefs.setLocalSessionFlags(offlineLocal = true, secretSingleUser = false)
            app.repository.db.expenseDao().upsert(
                ExpenseEntity(
                    id = "WIDGET_EXP_1",
                    itemName = "كهرباء",
                    itemKey = "كهرباء",
                    categoryGroup = "فواتير",
                    beneficiary = "المنزل",
                    amountMinor = 2500_00L,
                    spentAt = now,
                    createdAt = now,
                    updatedAt = now,
                    createdBy = "local",
                    createdByName = "مستخدم",
                    updatedBy = "local",
                    contentSig = "sig_widget_1"
                )
            )

            app.repository.securityManager.setAppLockEnabled(true)
            val lockedViews = ExpenseSummaryWidgetProvider.buildRemoteViews(app)
            val lockedApplied = lockedViews.apply(app, android.widget.FrameLayout(app))
            val lockedAmountText = lockedApplied.findViewById<android.widget.TextView>(R.id.widget_amount).text.toString()
            assertTrue("Expected locked widget text, got: $lockedAmountText", lockedAmountText.contains("محمي"))

            app.repository.securityManager.setAppLockEnabled(false)
            val unlockedViews = ExpenseSummaryWidgetProvider.buildRemoteViews(app)
            val unlockedApplied = unlockedViews.apply(app, android.widget.FrameLayout(app))
            val unlockedAmountText = unlockedApplied.findViewById<android.widget.TextView>(R.id.widget_amount).text.toString()
            val unlockedSubText = unlockedApplied.findViewById<android.widget.TextView>(R.id.widget_subtitle).text.toString()
            assertTrue("Expected non-locked amount text, got: $unlockedAmountText", !unlockedAmountText.contains("محمي"))
            assertTrue("Expected operation count in subtitle, got: $unlockedSubText", unlockedSubText.contains("عملية"))
        }
    }

    @Test
    fun `system diagnostics check 8 counts files in auto_backups directory`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val autoBackupDir = File(app.filesDir, "auto_backups").apply { mkdirs() }
        val testBackup = File(autoBackupDir, "test_auto_backup.json").apply {
            writeText("{}")
        }
        try {
            val results = runBlocking {
                SystemDiagnostics.runAllChecks(app, app.repository.db).toList()
            }
            val check8 = results.firstOrNull { it.id == 8 }
            assertEquals(8, results.size)
            assertTrue("Expected check 8 to report >= 1 backup, got: ${check8?.detail}",
                check8 != null && !check8.detail.endsWith(": 0"))
        } finally {
            testBackup.delete()
        }
    }
}
