package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.example.core.audio.LocalSoundManager
import com.example.core.common.AppPreferences
import com.example.core.common.AppUserSettings
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.FieldShortcutCodec
import com.example.core.common.QuickExpenseParser
import com.example.core.database.ExpenseEntity
import com.example.core.security.LockoutState
import com.example.core.security.SecurityManager
import com.example.ui.components.DateRangeFilterDialog
import com.example.ui.screens.AddEditExpenseSheet
import com.example.ui.screens.AuthAndJoinScreen
import com.example.ui.screens.AuthenticatedMainContent
import com.example.ui.screens.ExpensesListScreen
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.AuthSessionState
import com.example.ui.viewmodel.DateRangeFilter
import com.example.ui.viewmodel.ExpenseAmountFilter
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PeriodFilter
import com.example.ui.viewmodel.SortOption
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthAndDashboardUiTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Before
  fun resetSessionAndLockout() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    runBlocking(Dispatchers.IO) {
      app.repository.prefs.clearFamilySession()
      app.repository.securityManager.resetLockout()
    }
  }

  @Test
  fun `pre-login auth screen hides workspace choices and offline mode`() {
    composeRule.setContent {
      FamilyExpensesTheme {
        AuthAndJoinScreen(
          authState = AuthSessionState(initialized = true, firebaseUid = null),
          lockoutState = LockoutState(),
          activeFamilyId = "",
          onGoogleSignIn = {},
          onCreateFamily = { _, _, _ -> },
          onViewerLogin = { _, _ -> },
          onContinueOffline = { _, _ -> }
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("create_family_button").assertDoesNotExist()
    composeRule.onNodeWithTag("viewer_login_button").assertDoesNotExist()
    composeRule.onNodeWithTag("offline_mode_button").assertDoesNotExist()
  }

  @Test
  fun `post-login auth screen requires role selection and passwords without invite code`() {
    var offlineOwner = ""
    var offlinePass = ""
    var createFamilyName = ""
    var createDisplayName = ""
    var createManagerPass = ""
    var viewerName = ""
    var viewerPass = ""

    composeRule.setContent {
      FamilyExpensesTheme {
        AuthAndJoinScreen(
          authState = AuthSessionState(
            initialized = true,
            firebaseUid = "uid-verified-123",
            email = "member@example.com",
            displayName = "مستخدم"
          ),
          lockoutState = LockoutState(),
          activeFamilyId = "",
          onGoogleSignIn = {},
          onCreateFamily = { familyName, displayName, password ->
            createFamilyName = familyName
            createDisplayName = displayName
            createManagerPass = password
          },
          onViewerLogin = { name, password ->
            viewerName = name
            viewerPass = password
          },
          onContinueOffline = { ownerName, password ->
            offlineOwner = ownerName
            offlinePass = password
          }
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
    composeRule.onNodeWithTag("invite_code_input").assertDoesNotExist()
    composeRule.onNodeWithTag("sign_out_button").performScrollTo().assertIsDisplayed()

    composeRule.onNodeWithTag("manager_password_input").performScrollTo().performTextInput("1234@#")
    composeRule.onNodeWithTag("create_family_button").performScrollTo().assertIsDisplayed().performClick()

    composeRule.onNodeWithTag("visitor_name_input").performScrollTo().performTextInput("زائر العائلة")
    composeRule.onNodeWithTag("viewer_password_input").performScrollTo().performTextInput("123#@")
    composeRule.onNodeWithTag("viewer_login_button").performScrollTo().assertIsDisplayed().performClick()

    composeRule.onNodeWithTag("offline_manager_password_input").performScrollTo().performTextInput("1234@#")
    composeRule.onNodeWithTag("offline_mode_button").performScrollTo().assertIsDisplayed().performClick()

    assertEquals("عائلتي", createFamilyName)
    assertEquals("مستخدم", createDisplayName)
    assertEquals("1234@#", createManagerPass)
    assertEquals("زائر العائلة", viewerName)
    assertEquals("123#@", viewerPass)
    assertEquals("مستخدم", offlineOwner)
    assertEquals("1234@#", offlinePass)
  }

  @Test
  fun `role passwords verify exact credentials and lock out for 15 minutes after 3 failed attempts`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val security = SecurityManager(app)

    assertTrue(runBlocking { security.verifyManagerRolePassword("1234@#") })
    assertFalse(runBlocking { security.verifyManagerRolePassword("123#@") })
    assertFalse(runBlocking { security.verifyManagerRolePassword("") })

    assertTrue(runBlocking { security.verifyViewerRolePassword("123#@") })
    assertFalse(runBlocking { security.verifyViewerRolePassword("1234@#") })
    assertFalse(runBlocking { security.verifyViewerRolePassword("") })

    runBlocking(Dispatchers.IO) {
      val now = 1_700_000_000_000L
      repeat(2) { attempt ->
        val state = security.recordFailedAttempt(now + attempt * 1000L)
        assertFalse(state.isLocked(now + attempt * 1000L))
      }
      val thirdState = security.recordFailedAttempt(now + 3000L)
      assertTrue(thirdState.isLocked(now + 3000L))
      assertEquals(15, thirdState.remainingMinutes(now + 3000L))
    }
  }

  @Test
  fun `lockout state shows banner and blocks role selection buttons`() {
    val lockedState = LockoutState(
      failedAttempts = 0,
      lockedUntilMillis = System.currentTimeMillis() + 10L * 60_000L,
      lockoutLevel = 1
    )
    var clicked = false

    composeRule.setContent {
      FamilyExpensesTheme {
        AuthAndJoinScreen(
          authState = AuthSessionState(
            initialized = true,
            firebaseUid = "uid-verified-123",
            email = "member@example.com",
            displayName = "مستخدم"
          ),
          lockoutState = lockedState,
          activeFamilyId = "",
          onGoogleSignIn = {},
          onCreateFamily = { _, _, _ -> clicked = true },
          onViewerLogin = { _, _ -> clicked = true },
          onContinueOffline = { _, _ -> clicked = true }
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("lockout_banner").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("create_family_button").performScrollTo().performClick()
    composeRule.onNodeWithTag("viewer_login_button").performScrollTo().performClick()
    assertFalse(clicked)
  }

  @Test
  fun `unauthenticated continueOfflineLocalMode and enterAsViewer are rejected in ViewModel`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val vm = MainViewModel(app, app.repository, app.soundManager)

    vm.continueOfflineLocalMode("مستخدم غير مسجل", "1234@#")
    composeRule.waitUntil(timeoutMillis = 5000L) {
      shadowOf(Looper.getMainLooper()).idle()
      vm.authState.value.errorMessage != null
    }
    assertFalse(vm.authState.value.isOfflineLocalMode)
    assertFalse(vm.authState.value.isAuthenticated)
    assertNotNull(vm.authState.value.errorMessage)

    vm.enterAsViewer("زائر غير مسجل", "123#@")
    composeRule.waitUntil(timeoutMillis = 5000L) {
      shadowOf(Looper.getMainLooper()).idle()
      vm.authState.value.errorMessage != null
    }
    assertFalse(vm.authState.value.isAuthenticated)
  }

  @Test
  fun `authenticated main content navigates tabs, sound settings, and AI sheet`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val vm = MainViewModel(app, app.repository, app.soundManager)

    composeRule.setContent {
      CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
        FamilyExpensesTheme {
          AuthenticatedMainContent(
            vm = vm,
            initialOpenAdd = false,
            initialOpenExpenses = false
          )
        }
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("nav_tab_expenses").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("nav_tab_categories").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("nav_tab_reports").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("nav_tab_more").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("more_menu_screen").performScrollToNode(hasTestTag("more_item_sound"))
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("more_item_sound").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("sound_settings_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("sound_profile_quiet").assertIsDisplayed()
    composeRule.onNodeWithTag("sound_settings_back").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("nav_tab_home").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("dashboard_ai_card").assertDoesNotExist()
    composeRule.onNodeWithTag("fab_ai_assistant").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("ai_customizer_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("ai_history_toggle").assertIsDisplayed()
    composeRule.onNodeWithTag("ai_close_button").performClick()
    composeRule.waitForIdle()
  }

  @Test
  fun `seven taps on family word opens secret single user dialog and submits credentials`() {
    var capturedVisitor = ""
    var capturedPass = ""

    composeRule.setContent {
      FamilyExpensesTheme {
        AuthAndJoinScreen(
          authState = AuthSessionState(initialized = true, firebaseUid = null),
          lockoutState = LockoutState(),
          activeFamilyId = "",
          onGoogleSignIn = {},
          onCreateFamily = { _, _, _ -> },
          onViewerLogin = { _, _ -> },
          onContinueOffline = { _, _ -> },
          onSecretSingleUserLogin = { name, pass ->
            capturedVisitor = name
            capturedPass = pass
          }
        )
      }
    }
    composeRule.waitForIdle()

    val trigger = composeRule.onNodeWithTag("secret_family_word_trigger").performScrollTo()
    repeat(6) {
      trigger.performClick()
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("secret_login_dialog").assertDoesNotExist()

    trigger.performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("secret_login_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("secret_visitor_name_input").performTextInput("مجد الدين")
    composeRule.onNodeWithTag("secret_password_input").performTextInput("majdaldiin")
    composeRule.onNodeWithTag("secret_login_submit_button").performClick()
    composeRule.waitForIdle()

    assertEquals("مجد الدين", capturedVisitor)
    assertEquals("majdaldiin", capturedPass)
  }

  @Test
  fun `unlockSecretSingleUserMode rejects unset default password and enforces configured minimum length`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val vm = MainViewModel(app, app.repository, app.soundManager)

    assertFalse(runBlocking(Dispatchers.IO) { app.repository.securityManager.hasSecretAccessPassword() })

    vm.unlockSecretSingleUserMode("مجد الدين", "majdaldiin")
    val deadline = System.currentTimeMillis() + 5000L
    while (vm.authState.value.errorMessage == null && System.currentTimeMillis() < deadline) {
      Thread.sleep(20)
      shadowOf(Looper.getMainLooper()).idle()
    }
    assertFalse(vm.authState.value.isSecretSingleUserMode)
    assertFalse(vm.authState.value.isAuthenticated)
    assertNotNull(vm.authState.value.errorMessage)

    assertTrue(runCatching {
      runBlocking(Dispatchers.IO) { app.repository.securityManager.setSecretAccessPassword("short") }
    }.isFailure)
  }

  @Test
  fun `session persistence preferences store and clear family session`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val prefs = AppPreferences(app)

    runBlocking(Dispatchers.IO) {
      prefs.setActiveFamilySession("FAM-1", "عائلة المجد", "OWNER", "uid-owner")
      prefs.setLocalSessionFlags(offlineLocal = true, secretSingleUser = true)
      prefs.saveGoogleIdentity("uid-owner", "owner@example.com", "المالك")

      val stored = prefs.settingsFlow.first()
      assertEquals("FAM-1", stored.activeFamilyId)
      assertTrue(stored.isOfflineLocalMode)
      assertTrue(stored.isSecretSingleUserMode)
      assertEquals("uid-owner", stored.savedFirebaseUid)
      assertEquals("owner@example.com", stored.savedUserEmail)
      assertEquals("المالك", stored.savedUserDisplayName)

      prefs.clearFamilySession()
      val cleared = prefs.settingsFlow.first()
      assertEquals("", cleared.activeFamilyId)
      assertFalse(cleared.isOfflineLocalMode)
      assertFalse(cleared.isSecretSingleUserMode)
      assertEquals("", cleared.savedFirebaseUid)
      assertEquals("", cleared.savedUserEmail)
      assertEquals("", cleared.savedUserDisplayName)
    }
  }

  @Test
  fun `add expense sheet validates inputs and saves on submit button click`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    var savedCount = 0
    var savedItem = ""
    var savedCategory = ""
    var savedAmountMinor = 0L
    var savedBeneficiary = ""
    var savedNotes = ""

    composeRule.setContent {
      CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
        FamilyExpensesTheme {
          AddEditExpenseSheet(
            editingExpense = null,
            existingExpenses = emptyList(),
            useArabicDigits = false,
            onSave = { _, itemName, beneficiary, amountMinor, _, _, notes, _, _, categoryGroup ->
              savedCount++
              savedItem = itemName
              savedCategory = categoryGroup
              savedBeneficiary = beneficiary
              savedAmountMinor = amountMinor
              savedNotes = notes
            },
            onDismiss = {},
            onMessage = {}
          )
        }
      }
    }
    composeRule.waitForIdle()

    // Empty الصنف (mandatory) blocks save even when البند and المبلغ are filled
    composeRule.onNodeWithTag("expense_item_input").performScrollTo().performTextInput("غاز منزلي")
    composeRule.onNodeWithTag("expense_amount_input").performScrollTo().performTextInput("3500")
    composeRule.onNodeWithTag("save_expense_submit_button").performClick()
    composeRule.waitForIdle()
    assertEquals(0, savedCount)

    // Filling mandatory الصنف allows saving cleanly
    composeRule.onNodeWithTag("expense_category_input").performScrollTo().performTextInput("وقود وطاقة")
    composeRule.onNodeWithTag("expense_notes_input").performScrollTo().performTextInput("دفع فوري")
    composeRule.onNodeWithTag("save_expense_submit_button").performClick()
    composeRule.waitForIdle()

    assertEquals(1, savedCount)
    assertEquals("غاز منزلي", savedItem)
    assertEquals("وقود وطاقة", savedCategory)
    assertEquals("المنزل", savedBeneficiary)
    assertEquals(350_000L, savedAmountMinor)
    assertEquals("دفع فوري", savedNotes)
  }

  @Test
  fun `add expense sheet moves focus on ime next, displays amount in words, and saves directly on last field`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val today = System.currentTimeMillis()
    val duplicateToday = ExpenseEntity(
      id = "existing-1",
      itemName = "غاز منزلي",
      itemKey = "غاز منزلي",
      beneficiary = "المنزل",
      amountMinor = 300_000L,
      spentAt = today,
      createdAt = today,
      createdBy = "uid-1",
      createdByName = "المدير",
      updatedAt = today,
      updatedBy = "uid-1",
      contentSig = "sig-existing-1"
    )
    var savedCount = 0
    var savedItem = ""
    var savedAmountMinor = 0L
    var savedNotes = ""

    composeRule.setContent {
      CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
        FamilyExpensesTheme {
          AddEditExpenseSheet(
            editingExpense = null,
            existingExpenses = listOf(duplicateToday),
            useArabicDigits = false,
            onSave = { _, itemName, _, amountMinor, _, _, notes, _, _, _ ->
              savedCount++
              savedItem = itemName
              savedAmountMinor = amountMinor
              savedNotes = notes
            },
            onDismiss = {},
            onMessage = {}
          )
        }
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("amount_in_words_preview").assertDoesNotExist()

    composeRule.onNodeWithTag("expense_item_input").performScrollTo().performClick()
    composeRule.onNodeWithTag("expense_item_input").performTextInput("غاز منزلي")
    composeRule.onNodeWithTag("expense_item_input").performImeAction()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_category_input").assertIsFocused()

    composeRule.onNodeWithTag("expense_category_input").performTextInput("وقود")
    composeRule.onNodeWithTag("expense_category_input").performImeAction()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_amount_input").assertIsFocused()

    composeRule.onNodeWithTag("expense_amount_input").performTextInput("3000")
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("amount_in_words_preview")
      .performScrollTo()
      .assertIsDisplayed()
    composeRule.onNodeWithText("ثلاثة آلاف ريال يمني فقط")
      .performScrollTo()
      .assertIsDisplayed()

    composeRule.onNodeWithTag("expense_amount_input").performImeAction()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_beneficiary_input").assertIsFocused()

    composeRule.onNodeWithTag("expense_beneficiary_input").performImeAction()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_date_input").assertIsFocused()

    composeRule.onNodeWithTag("expense_date_input").performImeAction()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_notes_input").assertIsFocused()

    composeRule.onNodeWithTag("expense_notes_input").performTextInput("حفظ مباشر")
    composeRule.onNodeWithTag("expense_notes_input").performImeAction()
    composeRule.waitForIdle()

    assertEquals(1, savedCount)
    assertEquals("غاز منزلي", savedItem)
    assertEquals(300_000L, savedAmountMinor)
    assertEquals("حفظ مباشر", savedNotes)
  }

  @Test
  fun `expenses list switches display modes between grid, medium grid, and detailed list`() {
    val now = System.currentTimeMillis()
    val sampleExpenses = listOf(
      ExpenseEntity(
        id = "exp1",
        itemName = "غاز منزلي",
        itemKey = "غاز منزلي",
        beneficiary = "المنزل",
        amountMinor = 2_500_000L,
        notes = "توصيل سريع",
        spentAt = now,
        createdAt = now,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = now,
        updatedBy = "uid-1",
        contentSig = "sig-exp1"
      ),
      ExpenseEntity(
        id = "exp2",
        itemName = "خبز",
        itemKey = "خبز",
        beneficiary = "العمل",
        amountMinor = 200_000L,
        notes = "",
        spentAt = now - 60_000L,
        createdAt = now - 60_000L,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = now - 60_000L,
        updatedBy = "uid-1",
        contentSig = "sig-exp2"
      )
    )

    composeRule.setContent {
      FamilyExpensesTheme {
        var mode by remember { mutableStateOf(ExpenseDisplayMode.DETAILED_LIST) }
        var benFilter by remember { mutableStateOf<String?>(null) }
        var amtFilter by remember { mutableStateOf(ExpenseAmountFilter.ALL) }
        val filtered = remember(benFilter, amtFilter) {
          sampleExpenses.filter { exp ->
            (benFilter == null || exp.beneficiary == benFilter) &&
              when (amtFilter) {
                ExpenseAmountFilter.ALL -> true
                ExpenseAmountFilter.HAS_NOTES -> exp.notes.isNotBlank()
                ExpenseAmountFilter.AT_LEAST_5K -> exp.amountMinor >= 500_000L
                ExpenseAmountFilter.AT_LEAST_20K -> exp.amountMinor >= 2_000_000L
              }
          }
        }
        ExpensesListScreen(
          settings = AppUserSettings(expenseDisplayMode = mode, activeRole = "OWNER"),
          expenses = filtered,
          categories = emptyList(),
          searchQuery = "",
          periodFilter = PeriodFilter.ALL,
          sortOption = SortOption.NEWEST,
          selectedCategoryKeys = emptySet(),
          selectedBeneficiary = benFilter,
          availableBeneficiaries = listOf("المنزل", "العمل"),
          amountFilter = amtFilter,
          onDisplayModeChange = { mode = it },
          onSearchChange = {},
          onPeriodChange = {},
          onSortChange = {},
          onToggleCategory = {},
          onClearCategories = {},
          onBeneficiaryChange = { benFilter = it },
          onAmountFilterChange = { amtFilter = it },
          onResetFilters = {
            benFilter = null
            amtFilter = ExpenseAmountFilter.ALL
          },
          onOpenDetail = {},
          onEditExpense = {},
          onDeleteExpense = {},
          onDeleteBatch = {}
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("collapsible_filters_panel").assertDoesNotExist()
    composeRule.onNodeWithTag("expense_detailed_card_exp1").assertIsDisplayed()
    composeRule.onNodeWithTag("expenses_lazy_list").performScrollToNode(hasTestTag("expense_detailed_card_exp2"))
    composeRule.onNodeWithTag("expense_detailed_card_exp2").assertIsDisplayed()
    composeRule.onNodeWithTag("amount_in_words_preview").assertDoesNotExist()

    composeRule.onNodeWithTag("view_mode_grid").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_grid_card_exp1").assertIsDisplayed()
    composeRule.onNodeWithTag("expense_grid_card_exp2").assertIsDisplayed()

    composeRule.onNodeWithTag("view_mode_timeline").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_timeline_card_exp1").assertIsDisplayed()

    composeRule.onNodeWithTag("view_mode_compact_table").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_table_header").assertIsDisplayed()
    composeRule.onNodeWithTag("expense_table_card_exp1").assertIsDisplayed()

    composeRule.onNodeWithTag("view_mode_medium_grid").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("expense_medium_grid_card_exp1").assertIsDisplayed()
    composeRule.onNodeWithTag("expense_medium_grid_card_exp2").assertIsDisplayed()

    composeRule.onNodeWithTag("advanced_filters_toggle").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("collapsible_filters_panel").assertIsDisplayed()
    composeRule.onNodeWithText(ExpenseAmountFilter.AT_LEAST_20K.arabicLabel).performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("طي").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("collapsible_filters_panel").assertDoesNotExist()
    composeRule.onNodeWithText("${ExpenseAmountFilter.AT_LEAST_20K.arabicLabel} ✕").assertIsDisplayed()
    composeRule.onNodeWithTag("expenses_lazy_list").performScrollToNode(hasTestTag("expense_medium_grid_card_exp1"))
    composeRule.onNodeWithTag("expense_medium_grid_card_exp1").assertIsDisplayed()
    composeRule.onNodeWithTag("expense_medium_grid_card_exp2").assertDoesNotExist()
  }

  @Test
  fun `date range filter dialog validates dates, applies custom range, and expenses list clears active range`() {
    var appliedStart: Long? = null
    var appliedEnd: Long? = null
    var dismissed = false

    composeRule.setContent {
      FamilyExpensesTheme {
        DateRangeFilterDialog(
          initialRange = DateRangeFilter(),
          useArabicDigits = false,
          onApply = { s, e ->
            appliedStart = s
            appliedEnd = e
          },
          onDismiss = { dismissed = true }
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("date_range_from_input").performTextReplacement("not-a-date")
    composeRule.onNodeWithTag("date_range_apply_button").performClick()
    composeRule.waitForIdle()
    assertFalse(dismissed)

    composeRule.onNodeWithTag("date_range_from_input").performTextReplacement("2026-12-01")
    composeRule.onNodeWithTag("date_range_to_input").performTextReplacement("2026-12-10")
    composeRule.onNodeWithTag("date_range_apply_button").performClick()
    composeRule.waitForIdle()

    assertTrue(dismissed)
    assertNotNull(appliedStart)
    assertNotNull(appliedEnd)
    assertEquals("2026-12-01", DateTimeUtils.formatIsoDate(appliedStart!!))
    assertEquals("2026-12-10", DateTimeUtils.formatIsoDate(appliedEnd!!))
  }

  @Test
  fun `expenses list displays active date range chip and clears it on tap`() {
    val start = DateTimeUtils.parseSmartDate("2026-12-01")!!
    val end = DateTimeUtils.parseSmartDate("2026-12-05")!!
    val dec03 = DateTimeUtils.parseSmartDate("2026-12-03")!!
    val nov15 = DateTimeUtils.parseSmartDate("2026-11-15")!!
    val all = listOf(
      ExpenseEntity(
        id = "exp_in",
        itemName = "وقود",
        itemKey = "وقود",
        beneficiary = "السيارة",
        amountMinor = 500_000L,
        spentAt = dec03,
        createdAt = dec03,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = dec03,
        updatedBy = "uid-1",
        contentSig = "sig-in"
      ),
      ExpenseEntity(
        id = "exp_out",
        itemName = "أثاث",
        itemKey = "اثاث",
        beneficiary = "المنزل",
        amountMinor = 900_000L,
        spentAt = nov15,
        createdAt = nov15,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = nov15,
        updatedBy = "uid-1",
        contentSig = "sig-out"
      )
    )

    composeRule.setContent {
      FamilyExpensesTheme {
        var range by remember { mutableStateOf(DateRangeFilter(start, end)) }
        val filtered = remember(range) {
          all.filter { !range.isActive || range.matches(it.spentAt) }
        }
        ExpensesListScreen(
          settings = AppUserSettings(expenseDisplayMode = ExpenseDisplayMode.DETAILED_LIST, activeRole = "OWNER"),
          expenses = filtered,
          categories = emptyList(),
          searchQuery = "",
          periodFilter = PeriodFilter.ALL,
          sortOption = SortOption.NEWEST,
          selectedCategoryKeys = emptySet(),
          dateRangeFilter = range,
          onClearDateRange = { range = DateRangeFilter() },
          onDisplayModeChange = {},
          onSearchChange = {},
          onPeriodChange = {},
          onSortChange = {},
          onToggleCategory = {},
          onClearCategories = {},
          onOpenDetail = {},
          onEditExpense = {},
          onDeleteExpense = {},
          onDeleteBatch = {}
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("date_range_chip").assertIsDisplayed()
    composeRule.onNodeWithTag("expense_detailed_card_exp_in").assertIsDisplayed()
    composeRule.onNodeWithTag("expense_detailed_card_exp_out").assertDoesNotExist()

    composeRule.onNodeWithTag("date_range_clear_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("expenses_lazy_list").performScrollToNode(hasTestTag("expense_detailed_card_exp_out"))
    composeRule.onNodeWithTag("expense_detailed_card_exp_out").assertIsDisplayed()
  }

  @Test
  fun `add expense sheet smart dot parse, separate category, first-char prefix ranking, and predictive beneficiary work end to end`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val now = System.currentTimeMillis()
    val history = listOf(
      ExpenseEntity(
        id = "h1",
        itemName = "قهوة",
        itemKey = "قهوه",
        categoryGroup = "مطاعم وضيافة",
        beneficiary = "المدير",
        amountMinor = 150_000L,
        spentAt = now - 86_400_000L,
        createdAt = now - 86_400_000L,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = now,
        updatedBy = "uid-1",
        contentSig = "h1"
      ),
      ExpenseEntity(
        id = "h2",
        itemName = "قهوة",
        itemKey = "قهوه",
        categoryGroup = "مطاعم وضيافة",
        beneficiary = "المدير",
        amountMinor = 150_000L,
        spentAt = now,
        createdAt = now,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = now,
        updatedBy = "uid-1",
        contentSig = "h2"
      ),
      ExpenseEntity(
        id = "h3",
        itemName = "قهوة تركي",
        itemKey = "قهوه تركي",
        categoryGroup = "مطاعم وضيافة",
        beneficiary = "الأب",
        amountMinor = 200_000L,
        spentAt = now,
        createdAt = now,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = now,
        updatedBy = "uid-1",
        contentSig = "h3"
      ),
      ExpenseEntity(
        id = "h4",
        itemName = "مقهى",
        itemKey = "مقهى",
        categoryGroup = "مطاعم وضيافة",
        beneficiary = "مشترك",
        amountMinor = 300_000L,
        spentAt = now,
        createdAt = now,
        createdBy = "uid-1",
        createdByName = "المدير",
        updatedAt = now,
        updatedBy = "uid-1",
        contentSig = "h4"
      )
    )

    var savedItem = ""
    var savedBeneficiary = ""
    var savedAmountMinor = 0L
    var savedCategory = ""

    composeRule.setContent {
      CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
        FamilyExpensesTheme {
          AddEditExpenseSheet(
            editingExpense = null,
            existingExpenses = history,
            useArabicDigits = false,
            onSave = { _, itemName, beneficiary, amountMinor, _, _, _, _, _, categoryGroup ->
              savedItem = itemName
              savedBeneficiary = beneficiary
              savedAmountMinor = amountMinor
              savedCategory = categoryGroup
            },
            onDismiss = {},
            onMessage = {}
          )
        }
      }
    }
    composeRule.waitForIdle()

    // 1. Typing a single char "ق" immediately reveals prefix-ranked suggestions ("قهوة (2)")
    composeRule.onNodeWithTag("expense_item_input").performScrollTo().performTextInput("ق")
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("item_suggestions_row").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("☕ قهوة (2)").assertIsDisplayed()

    // 2. Smart dot parsing in quick_parse_input: "المدير . بنزين 5000" -> beneficiary=المدير, item=بنزين, amount=5000
    composeRule.onNodeWithTag("quick_parse_input").performScrollTo().performTextInput("المدير . بنزين 5000")
    composeRule.onNodeWithTag("quick_parse_apply").performClick()
    composeRule.waitForIdle()

    // 3. Separate category field is also independently editable
    composeRule.onNodeWithTag("expense_category_input").performScrollTo().performTextReplacement("وقود خاصة")
    composeRule.onNodeWithTag("save_expense_submit_button").performClick()
    composeRule.waitForIdle()

    assertEquals("بنزين", savedItem)
    assertEquals("المدير", savedBeneficiary)
    assertEquals(500_000L, savedAmountMinor)
    assertEquals("وقود خاصة", savedCategory)
  }

  @Test
  fun smartDotParser_assignsFourPartPattern_itemCategoryAmountBeneficiary() {
    val parsed = QuickExpenseParser.parse(
      rawInput = "المدير . قات .5000.البيت",
      knownBeneficiaries = setOf("المنزل", "البيت", "المدير")
    )
    assertEquals("المدير", parsed.itemName)
    assertEquals("قات", parsed.categoryGroup)
    assertEquals(500_000L, parsed.amountMinor)
    assertEquals("البيت", parsed.beneficiary)
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun addEditSheet_preventsDuplicateImeAndKeySave_andSupportsContinuousResetAndCustomShortcuts() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    var saveCount = 0
    var continuousSeqState by mutableIntStateOf(0)
    var addedShortcut: Pair<String, String>? = null
    var deletedShortcut: Triple<String, String, Boolean>? = null

    composeRule.setContent {
      var customShortcuts by remember { mutableStateOf(mapOf<String, List<String>>()) }
      CompositionLocalProvider(LocalSoundManager provides app.soundManager) {
        FamilyExpensesTheme {
          AddEditExpenseSheet(
            editingExpense = null,
            existingExpenses = emptyList(),
            useArabicDigits = false,
            continuousEntryEnabled = true,
            continuousSaveSeq = continuousSeqState,
            customFieldShortcuts = customShortcuts,
            onAddFieldShortcut = { k, v ->
              addedShortcut = k to v
              customShortcuts = customShortcuts + (k to (customShortcuts[k].orEmpty() + v))
            },
            onRemoveFieldShortcut = { k, v, isCustom ->
              deletedShortcut = Triple(k, v, isCustom)
              customShortcuts = customShortcuts + (k to customShortcuts[k].orEmpty().filterNot { it == v })
            },
            onSave = { _, _, _, _, _, _, _, _, _, _ ->
              saveCount++
              continuousSeqState++
            },
            onDismiss = {},
            onMessage = {}
          )
        }
      }
    }
    composeRule.waitForIdle()

    // Add & long-press delete a custom shortcut on ITEM field
    composeRule.onNodeWithTag("expense_item_card").performScrollTo()
    composeRule.onNodeWithTag("add_shortcut_${FieldShortcutCodec.FIELD_ITEM}").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("add_shortcut_dialog_input").performTextInput("تمر")
    composeRule.onNodeWithTag("add_shortcut_dialog_confirm").performClick()
    composeRule.waitForIdle()
    assertEquals(FieldShortcutCodec.FIELD_ITEM to "تمر", addedShortcut)

    composeRule.onNodeWithTag("shortcut_chip_${FieldShortcutCodec.FIELD_ITEM}_تمر")
      .performTouchInput { longClick() }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("delete_shortcut_dialog_confirm").performClick()
    composeRule.waitForIdle()
    assertEquals(Triple(FieldShortcutCodec.FIELD_ITEM, "تمر", true), deletedShortcut)

    // Fill expense and fire both IME Done + Enter rapidly: must save ONLY ONCE
    composeRule.onNodeWithTag("expense_item_input").performScrollTo().performTextInput("وقود")
    composeRule.onNodeWithTag("expense_category_input").performScrollTo().performTextInput("بترول")
    composeRule.onNodeWithTag("expense_amount_input").performScrollTo().performTextInput("5000")
    composeRule.onNodeWithTag("expense_notes_input").performScrollTo().performTextInput("تجربة")
    composeRule.onNodeWithTag("expense_notes_input").performImeAction()
    composeRule.onNodeWithTag("expense_notes_input").performKeyInput { pressKey(Key.Enter) }
    composeRule.waitForIdle()

    assertEquals(1, saveCount)
    // Continuous mode should display session count and keep sheet open with cleared inputs
    composeRule.onNodeWithTag("continuous_session_count").assertIsDisplayed()
  }
}
