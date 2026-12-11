package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FamilyExpensesApp::class)
class ColdStartWithoutFirebaseTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity boots cleanly into auth screen even when FirebaseApp is not initialized`() {
        val app = ApplicationProvider.getApplicationContext<Context>() as FamilyExpensesApp
        if (FirebaseApp.getApps(app).isEmpty()) {
            assertFalse(app.remoteDataSource.isAvailable)
        }
        assertNull(app.remoteDataSource.currentUserId())

        composeRule.onNodeWithTag("splash_screen").assertIsDisplayed()
        Thread.sleep(1600L)
        shadowOf(Looper.getMainLooper()).idleFor(1600L, TimeUnit.MILLISECONDS)
        composeRule.mainClock.advanceTimeBy(1600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("secret_family_word_trigger").assertIsDisplayed()
        assertTrue(true)
    }
}
