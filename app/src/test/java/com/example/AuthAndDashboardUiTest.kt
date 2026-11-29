package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.audio.LocalSoundManager
import com.example.core.security.LockoutState
import com.example.ui.screens.AuthAndJoinScreen
import com.example.ui.screens.AuthenticatedMainContent
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.AuthSessionState
import com.example.ui.viewmodel.MainViewModel
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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

  @Test
  fun `pre-login auth screen hides workspace choices and offline mode`() {
    composeRule.setContent {
      FamilyExpensesTheme {
        AuthAndJoinScreen(
          authState = AuthSessionState(initialized = true, firebaseUid = null),
          lockoutState = LockoutState(),
          activeFamilyId = "",
          onGoogleSignIn = {},
          onCreateFamily = { _, _ -> },
          onJoinByInvite = { _, _ -> },
          onContinueOffline = {}
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("create_family_button").assertDoesNotExist()
    composeRule.onNodeWithTag("join_family_button").assertDoesNotExist()
    composeRule.onNodeWithTag("offline_mode_button").assertDoesNotExist()
  }

  @Test
  fun `post-login auth screen exposes create family, join by invite, and local mode choices`() {
    var offlineClicked = false
    var createClicked = false
    var joinClicked = false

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
          onCreateFamily = { _, _ -> createClicked = true },
          onJoinByInvite = { _, _ -> joinClicked = true },
          onContinueOffline = { offlineClicked = true }
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
    composeRule.onNodeWithTag("sign_out_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("create_family_button").performScrollTo().assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("join_family_button").performScrollTo().assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("offline_mode_button").performScrollTo().assertIsDisplayed().performClick()

    assertTrue(createClicked)
    assertTrue(joinClicked)
    assertTrue(offlineClicked)
  }

  @Test
  fun `unauthenticated continueOfflineLocalMode is rejected in ViewModel`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val vm = MainViewModel(app, app.repository, app.soundManager)

    vm.continueOfflineLocalMode("مستخدم غير مسجل")
    composeRule.waitForIdle()

    assertFalse(vm.authState.value.isOfflineLocalMode)
    assertFalse(vm.authState.value.isAuthenticated)
    assertNotNull(vm.authState.value.errorMessage)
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
    composeRule.onNodeWithTag("more_item_sound").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("sound_settings_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("sound_profile_quiet").assertIsDisplayed()
    composeRule.onNodeWithTag("sound_settings_back").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("nav_tab_home").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("dashboard_ai_card").assertIsDisplayed()
    composeRule.onNodeWithTag("fab_ai_assistant").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("ai_customizer_sheet").assertIsDisplayed()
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
          onCreateFamily = { _, _ -> },
          onJoinByInvite = { _, _ -> },
          onContinueOffline = {},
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
  fun `unlockSecretSingleUserMode validates password and logs visitor name`() {
    val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
    val vm = MainViewModel(app, app.repository, app.soundManager)

    vm.unlockSecretSingleUserMode("مجد الدين", "العائلة")
    composeRule.waitUntil(timeoutMillis = 5000L) {
      shadowOf(Looper.getMainLooper()).idle()
      vm.authState.value.errorMessage != null
    }
    assertFalse(vm.authState.value.isSecretSingleUserMode)
    assertFalse(vm.authState.value.isAuthenticated)

    vm.unlockSecretSingleUserMode("مجد الدين", "majdaldiin")
    composeRule.waitUntil(timeoutMillis = 5000L) {
      shadowOf(Looper.getMainLooper()).idle()
      vm.authState.value.isSecretSingleUserMode
    }
    assertTrue(vm.authState.value.isAuthenticated)
    assertEquals("مجد الدين", vm.authState.value.displayName)

    val logs = runBlocking(Dispatchers.IO) { app.repository.activityLogs.first() }
    assertTrue(logs.any { it.displayName == "مجد الدين" && it.role == "دخول خاص" })
  }
}
