package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.AiConversationSession
import com.example.core.audio.LocalSoundManager
import com.example.core.common.AppUserSettings
import com.example.core.common.ExpenseDisplayMode
import com.example.core.database.ExpenseEntity
import com.example.domain.BudgetCalculator
import com.example.domain.CategoryRankItem
import com.example.ui.screens.AiCustomizerSheet
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CategoryDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.ChartKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpgradeFeaturesUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleExpenses(): List<ExpenseEntity> {
        val now = 1_765_000_000_000L
        return listOf(
            ExpenseEntity(
                id = "v1",
                itemName = "خضروات",
                itemKey = "خضروات",
                categoryGroup = "طماط",
                beneficiary = "المنزل",
                amountMinor = 150_000L,
                spentAt = now,
                createdAt = now,
                createdBy = "u1",
                createdByName = "المدير",
                updatedAt = now,
                updatedBy = "u1",
                contentSig = "sig-v1"
            ),
            ExpenseEntity(
                id = "v2",
                itemName = "خضروات",
                itemKey = "خضروات",
                categoryGroup = "بطاط",
                beneficiary = "المنزل",
                amountMinor = 250_000L,
                spentAt = now - 86_400_000L,
                createdAt = now - 86_400_000L,
                createdBy = "u1",
                createdByName = "المدير",
                updatedAt = now - 86_400_000L,
                updatedBy = "u1",
                contentSig = "sig-v2"
            )
        )
    }

    @Test
    fun `dashboard hides legacy ai card and switches distribution between items and subcategories`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val expenses = sampleExpenses()
        val top = listOf(
            CategoryRankItem(
                rank = 1,
                itemKey = "خضروات",
                displayName = "خضروات",
                totalMinor = 400_000L,
                count = 2,
                percent = 100.0
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
                FamilyExpensesTheme {
                    DashboardScreen(
                        settings = AppUserSettings(activeRole = "OWNER"),
                        scopedExpenses = expenses,
                        allActiveExpenses = expenses,
                        availableMonths = listOf("2025-12"),
                        top10Categories = top,
                        chartSlices = listOf("خضروات" to 400_000L),
                        pendingSyncCount = 0,
                        canUseAi = true,
                        onToggleMonth = {},
                        onClearMonths = {},
                        onSyncNow = {},
                        onOpenExpenseDetail = {},
                        onOpenAllExpenses = {},
                        onOpenTop10Report = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dashboard_ai_card").assertDoesNotExist()
        composeRule.onNodeWithTag("dashboard_screen")
            .performScrollToNode(hasTestTag("dashboard_distribution_card"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_distribution_card").assertIsDisplayed()
        composeRule.onNodeWithText("توزيع أعلى البنود").assertIsDisplayed()

        composeRule.onNodeWithTag("dashboard_dist_mode_categories").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("توزيع أعلى الأصناف").assertIsDisplayed()
    }

    @Test
    fun `categories screen renamed to البنود expands filters and switches display modes`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val expenses = sampleExpenses()
        val cats = listOf(
            CategoryAggregation(
                itemKey = "خضروات",
                displayName = "خضروات",
                totalMinor = 400_000L,
                count = 2,
                percentOfScope = 100.0,
                lastSpentAt = expenses.first().spentAt,
                lastPurchaseDays = 0,
                isHidden = false,
                budgetEval = BudgetCalculator.evaluate("خضروات", "خضروات", 400_000L, 600_000L)
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
                FamilyExpensesTheme {
                    var mode by remember { mutableStateOf(ExpenseDisplayMode.DETAILED_LIST) }
                    CategoriesScreen(
                        settings = AppUserSettings(activeRole = "OWNER", expenseDisplayMode = mode),
                        categories = cats,
                        scopedExpenses = expenses,
                        budgets = emptyList(),
                        showHidden = false,
                        onDisplayModeChange = { mode = it },
                        onToggleShowHidden = {},
                        onToggleHideCategory = {},
                        onSaveBudget = { _, _, _ -> },
                        onOpenCategoryDetail = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("البنود (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("categories_filter_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("categories_filter_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("كل الأصناف").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("view_mode_grid").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("categories_screen").performScrollToNode(hasTestTag("category_card_خضروات"))
        composeRule.onNodeWithTag("category_card_خضروات").assertIsDisplayed()

        composeRule.onNodeWithTag("categories_screen").performScrollToNode(hasTestTag("expense_display_mode_bar"))
        composeRule.onNodeWithTag("view_mode_compact_table").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("categories_screen").performScrollToNode(hasTestTag("category_card_خضروات"))
        composeRule.onNodeWithTag("category_card_خضروات").assertIsDisplayed()
    }

    @Test
    fun `category detail screen filters by subcategory and updates totals`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val expenses = sampleExpenses()

        composeRule.setContent {
            CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
                FamilyExpensesTheme {
                    CategoryDetailScreen(
                        itemKey = "خضروات",
                        allExpenses = expenses,
                        budget = null,
                        canEdit = true,
                        useArabicDigits = false,
                        onBack = {},
                        onSaveBudget = { _, _, _ -> },
                        onOpenExpenseDetail = {},
                        onAddCategoryNote = { _, _, _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_subcategory_filter_row").assertIsDisplayed()
        composeRule.onNodeWithText("4,000 ر.ي").assertIsDisplayed()

        composeRule.onNodeWithTag("subcat_chip_طماط").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("إجمالي صنف «طماط»").assertIsDisplayed()
        composeRule.onNodeWithText("37.5% من البند").assertIsDisplayed()
        composeRule.onAllNodesWithText("1,500 ر.ي")[0].assertIsDisplayed()

        composeRule.onNodeWithTag("subcat_chip_all").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("إجمالي صرف البند").assertIsDisplayed()
        composeRule.onNodeWithText("4,000 ر.ي").assertIsDisplayed()
    }

    @Test
    fun `ai customizer sheet shows collapsible previous conversations and selects saved session`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        var selectedSessionId = ""
        val savedSessions = listOf(
            AiConversationSession(
                id = "s1",
                title = "تحليل مصاريف الأسرة",
                updatedAtMillis = 1_765_000_000_000L,
                messages = listOf(AiChatMessage(id = "m1", isUser = true, text = "مرحباً"))
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
                FamilyExpensesTheme {
                    AiCustomizerSheet(
                        userRole = "OWNER",
                        initialPrompt = null,
                        aiUiState = AiUiState.Idle,
                        messages = emptyList(),
                        pendingProposal = null,
                        canUndo = false,
                        sessions = savedSessions,
                        activeSessionId = null,
                        onSelectSession = { selectedSessionId = it },
                        onSendPrompt = {},
                        onApplyProposal = {},
                        onDismissProposal = {},
                        onUndoLast = {},
                        onClearChat = {},
                        onMessage = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_history_section").assertDoesNotExist()
        composeRule.onNodeWithTag("ai_history_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_history_section").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_history_item_s1").performClick()
        composeRule.waitForIdle()

        assertEquals("s1", selectedSessionId)
    }

    @Test
    fun `reports screen toggles between items and subcategories analysis`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val expenses = sampleExpenses()

        composeRule.setContent {
            CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
                FamilyExpensesTheme {
                    ReportsScreen(
                        settings = AppUserSettings(activeRole = "OWNER"),
                        chartKind = ChartKind.BAR,
                        chartSlices = listOf("خضروات" to 400_000L),
                        monthlyComparison = null,
                        top10 = emptyList(),
                        budgetPlanRows = emptyList(),
                        budgetHistory = emptyList(),
                        scopedExpenses = expenses,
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
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("تحليل الإنفاق حسب البنود").assertIsDisplayed()
        composeRule.onNodeWithTag("reports_group_categories").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تحليل الإنفاق حسب الأصناف").assertIsDisplayed()
    }
}
