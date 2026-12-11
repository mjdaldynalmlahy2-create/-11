package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestFirebaseApplication::class)
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("مصاريف العائلة", appName)
  }

  @Test
  fun `main activity launches splash and strict pre-login auth screen without offline bypass`() {
    composeRule.onNodeWithTag("splash_screen").assertIsDisplayed()
    Thread.sleep(1600L)
    shadowOf(android.os.Looper.getMainLooper()).idleFor(1600L, TimeUnit.MILLISECONDS)
    composeRule.mainClock.advanceTimeBy(1600L)
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("offline_mode_button").assertDoesNotExist()
    composeRule.onNodeWithTag("create_family_button").assertDoesNotExist()
    composeRule.onNodeWithTag("join_family_button").assertDoesNotExist()
  }
}
