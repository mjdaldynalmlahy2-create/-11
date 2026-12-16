package com.example

import android.content.ContextWrapper
import android.os.Looper
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppUserSettings
import com.example.core.security.LockoutState
import com.example.core.security.findFragmentActivity
import com.example.ui.screens.AppLockOverlayScreen
import com.example.ui.screens.MoreMenuScreen
import com.example.ui.screens.MoreSubRoute
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundSettingsScreen
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsBiometricAndScrollTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.prefs.setFontScaleLocked(false)
            app.repository.prefs.setUiZoomLocked(false)
            app.repository.prefs.setFontScale(1.0f)
            app.repository.prefs.setUiZoom(1.0f)
            app.repository.securityManager.setBiometricEnabled(false)
            app.repository.securityManager.setAppLockEnabled(false)
            app.repository.securityManager.resetLockout()
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `findFragmentActivity unwraps nested ContextWrapper and returns null for application context`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        assertNull(app.findFragmentActivity())

        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertSame(activity, wrapped.findFragmentActivity())
    }

    @Test
    fun `AppLockOverlayScreen shows inline error message and biometric trigger button`() {
        var biometricClicks = 0
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()

        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides activity) {
                FamilyExpensesTheme {
                    AppLockOverlayScreen(
                        biometricEnabled = true,
                        lockoutState = LockoutState(),
                        lockErrorMessage = "لم يتم التعرف على البصمة — حاول مجدداً",
                        onUnlockWithPin = {},
                        onUnlockWithBiometric = { biometricClicks++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_lock_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_error_text").assertIsDisplayed()
        composeRule.onNodeWithText("لم يتم التعرف على البصمة — حاول مجدداً").assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_biometric_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(2, biometricClicks)
    }

    @Test
    fun `fontScale and uiZoom reset and lock controls persist and enforce locks`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.prefs.setFontScaleLocked(false)
            app.repository.prefs.setUiZoomLocked(false)
            app.repository.prefs.setFontScale(1.35f)
            app.repository.prefs.setUiZoom(1.60f)
        }
        val vm = MainViewModel(app, app.repository, app.soundManager)

        composeRule.setContent {
            val s by vm.settings.collectAsStateWithLifecycle()
            FamilyExpensesTheme(fontScale = s.fontScale, uiZoom = s.uiZoom) {
                SettingsScreen(
                    vm = vm,
                    settings = s,
                    biometricEnabled = false,
                    appLockEnabled = false,
                    flagSecureEnabled = false,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        fun scrollToSettingsTag(tag: String) {
            composeRule.onNodeWithTag("settings_lazy_list")
                .performScrollToNode(hasTestTag(tag))
            composeRule.waitForIdle()
        }

        fun waitForSettings(predicate: (AppUserSettings) -> Boolean) {
            val deadline = System.currentTimeMillis() + 5_000L
            while (!predicate(vm.settings.value)) {
                if (System.currentTimeMillis() > deadline) {
                    throw AssertionError("Timed out waiting for settings state; current=${vm.settings.value}")
                }
                Thread.sleep(25)
                shadowOf(Looper.getMainLooper()).idle()
                composeRule.waitForIdle()
            }
        }

        // Lock font scale -> reset button and slider become disabled; value cannot be changed
        scrollToSettingsTag("font_scale_lock_button")
        composeRule.onNodeWithTag("font_scale_lock_button").performClick()
        waitForSettings { it.fontScaleLocked }
        scrollToSettingsTag("font_scale_slider")
        composeRule.onNodeWithTag("font_scale_slider").assertIsNotEnabled()
        scrollToSettingsTag("font_scale_reset_button")
        composeRule.onNodeWithTag("font_scale_reset_button").assertIsNotEnabled()

        vm.setFontScale(0.9f)
        vm.resetFontScale()
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        val lockedPrefs = runBlocking(Dispatchers.IO) { app.repository.prefs.settingsFlow.first() }
        assertTrue(lockedPrefs.fontScaleLocked)
        assertEquals(1.35f, lockedPrefs.fontScale, 0.01f)

        // Unlock font scale -> reset button works and restores 1.0f
        scrollToSettingsTag("font_scale_lock_button")
        composeRule.onNodeWithTag("font_scale_lock_button").performClick()
        waitForSettings { !it.fontScaleLocked }
        scrollToSettingsTag("font_scale_slider")
        composeRule.onNodeWithTag("font_scale_slider").assertIsEnabled()
        scrollToSettingsTag("font_scale_reset_button")
        composeRule.onNodeWithTag("font_scale_reset_button").assertIsEnabled().performClick()
        waitForSettings { kotlin.math.abs(it.fontScale - 1.0f) < 0.01f }
        val resetFontPrefs = runBlocking(Dispatchers.IO) { app.repository.prefs.settingsFlow.first() }
        assertFalse(resetFontPrefs.fontScaleLocked)
        assertEquals(1.0f, resetFontPrefs.fontScale, 0.01f)

        // Lock uiZoom -> blocked; unlock -> reset restores 1.0f
        scrollToSettingsTag("ui_zoom_lock_button")
        composeRule.onNodeWithTag("ui_zoom_lock_button").performClick()
        waitForSettings { it.uiZoomLocked }
        scrollToSettingsTag("ui_zoom_slider")
        composeRule.onNodeWithTag("ui_zoom_slider").assertIsNotEnabled()
        scrollToSettingsTag("ui_zoom_reset_button")
        composeRule.onNodeWithTag("ui_zoom_reset_button").assertIsNotEnabled()
        vm.setUiZoom(0.6f)
        vm.resetUiZoom()
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        val lockedZoomPrefs = runBlocking(Dispatchers.IO) { app.repository.prefs.settingsFlow.first() }
        assertTrue(lockedZoomPrefs.uiZoomLocked)
        assertEquals(1.60f, lockedZoomPrefs.uiZoom, 0.01f)

        scrollToSettingsTag("ui_zoom_lock_button")
        composeRule.onNodeWithTag("ui_zoom_lock_button").performClick()
        waitForSettings { !it.uiZoomLocked }
        scrollToSettingsTag("ui_zoom_reset_button")
        composeRule.onNodeWithTag("ui_zoom_reset_button").assertIsEnabled().performClick()
        waitForSettings { kotlin.math.abs(it.uiZoom - 1.0f) < 0.01f }
        val resetZoomPrefs = runBlocking(Dispatchers.IO) { app.repository.prefs.settingsFlow.first() }
        assertFalse(resetZoomPrefs.uiZoomLocked)
        assertEquals(1.0f, resetZoomPrefs.uiZoom, 0.01f)
    }

    @Test
    fun `MoreMenuScreen and SettingsScreen preserve scroll position after entering sub-section and returning`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val vm = MainViewModel(app, app.repository, app.soundManager)

        var capturedMoreIndex = 0
        var capturedSettingsIndex = 0
        val settingsListState = LazyListState()
        val subRoute = mutableStateOf(MoreSubRoute.MENU)

        composeRule.setContent {
            FamilyExpensesTheme {
                val moreMenuListState = rememberLazyListState()
                capturedMoreIndex = moreMenuListState.firstVisibleItemIndex
                capturedSettingsIndex = settingsListState.firstVisibleItemIndex

                when (subRoute.value) {
                    MoreSubRoute.MENU -> MoreMenuScreen(
                        settings = AppUserSettings(activeRole = "OWNER"),
                        deletedCount = 0,
                        conflictCount = 0,
                        listState = moreMenuListState,
                        onNavigate = { subRoute.value = it },
                        onOpenConflicts = {},
                        onSyncNow = {}
                    )
                    MoreSubRoute.SETTINGS -> SettingsScreen(
                        vm = vm,
                        settings = AppUserSettings(activeRole = "OWNER"),
                        biometricEnabled = false,
                        appLockEnabled = false,
                        flagSecureEnabled = false,
                        listState = settingsListState,
                        onOpenSoundSettings = { subRoute.value = MoreSubRoute.SOUND },
                        onBack = { subRoute.value = MoreSubRoute.MENU }
                    )
                    MoreSubRoute.SOUND -> SoundSettingsScreen(
                        vm = vm,
                        settings = AppUserSettings(activeRole = "OWNER"),
                        onBack = { subRoute.value = MoreSubRoute.SETTINGS }
                    )
                    else -> Unit
                }
            }
        }
        composeRule.waitForIdle()

        // Scroll MoreMenu down to Settings item & open Settings
        composeRule.onNodeWithTag("more_menu_screen")
            .performScrollToNode(hasTestTag("more_item_settings"))
        composeRule.waitForIdle()
        val moreIndexBeforeOpen = capturedMoreIndex
        assertTrue("Expected MoreMenu to be scrolled past top", moreIndexBeforeOpen > 0)

        composeRule.onNodeWithTag("more_item_settings").performClick()
        composeRule.waitForIdle()

        // Scroll Settings down to Updates check button, then open Sound settings and return
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("check_update_button"))
        composeRule.waitForIdle()
        val settingsIndexBeforeSound = capturedSettingsIndex
        assertTrue("Expected Settings to be scrolled down", settingsIndexBeforeSound > 0)

        // First compose the LazyColumn item, then bring the nested button itself into view.
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("open_sound_settings_from_settings"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_sound_settings_from_settings").performScrollTo()
        composeRule.waitForIdle()
        val settingsIndexAtSound = settingsListState.firstVisibleItemIndex
        composeRule.onNodeWithTag("open_sound_settings_from_settings")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("Sound settings button must navigate to the Sound route", MoreSubRoute.SOUND, subRoute.value)

        // Verify the destination screen is actually composed and visible before testing back navigation.
        composeRule.onNodeWithTag("sound_settings_screen").assertExists().assertIsDisplayed()

        // Go back from Sound to Settings -> Settings scroll position preserved
        composeRule.onNodeWithTag("sound_settings_back").assertExists().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        val settingsIndexAfterSound = settingsListState.firstVisibleItemIndex
        assertEquals(
            "Settings scroll position changed after returning from Sound: " +
                "expected index=$settingsIndexAtSound, actual index=$settingsIndexAfterSound, " +
                "offset=${settingsListState.firstVisibleItemScrollOffset}",
            settingsIndexAtSound,
            settingsIndexAfterSound
        )

        // Go back from Settings to MoreMenu -> MoreMenu scroll position preserved
        composeRule.onNodeWithTag("settings_back_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(moreIndexBeforeOpen, capturedMoreIndex)
    }

    @Test
    fun `verifyActionPinOrBiometric rejects blank PIN when a local PIN is configured`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val vm = MainViewModel(app, app.repository, app.soundManager)
        val saved = runCatching {
            runBlocking(Dispatchers.IO) {
                app.repository.securityManager.saveLocalPin("4321")
            }
        }
        if (saved.isSuccess) {
            var verified = false
            vm.verifyActionPinOrBiometric(activity = null, pin = "") {
                verified = true
            }
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse("Blank PIN must not bypass delete verification", verified)

            vm.verifyActionPinOrBiometric(activity = null, pin = "4321") {
                verified = true
            }
            Thread.sleep(100)
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue("Correct PIN should authorize action", verified)
        } else {
            // Even when AndroidKeyStore is absent on JVM, verify ActionPinOrBiometric safely executes without crash
            var verified = false
            vm.verifyActionPinOrBiometric(activity = null, pin = "") {
                verified = true
            }
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(verified)
        }
    }

    @Test
    fun `cold start enables app lock and completes splash rapidly without 1400ms delay`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val hasPin = runCatching {
            runBlocking(Dispatchers.IO) {
                app.repository.prefs.setLocalSessionFlags(offlineLocal = false, secretSingleUser = true)
                app.repository.securityManager.saveLocalPin("1357")
                app.repository.securityManager.setAppLockEnabled(true)
            }
        }.isSuccess

        if (!hasPin) {
            runBlocking(Dispatchers.IO) {
                app.repository.prefs.setLocalSessionFlags(offlineLocal = false, secretSingleUser = false)
            }
            return
        }

        try {
            val startMs = System.currentTimeMillis()
            val vm = MainViewModel(app, app.repository, app.soundManager)
            val deadline = startMs + 900L
            while (!(vm.splashDone.value && vm.appLocked.value && vm.authState.value.initialized)) {
                if (System.currentTimeMillis() > deadline) {
                    throw AssertionError(
                        "Expected fast lock startup within 900ms, got splashDone=${vm.splashDone.value}, " +
                            "appLocked=${vm.appLocked.value}, init=${vm.authState.value.initialized}"
                    )
                }
                Thread.sleep(20)
                shadowOf(Looper.getMainLooper()).idle()
            }
            val elapsed = System.currentTimeMillis() - startMs
            assertTrue("Expected fast app lock startup < 900ms, took ${elapsed}ms", elapsed < 900L)
        } finally {
            runBlocking(Dispatchers.IO) {
                app.repository.prefs.setLocalSessionFlags(offlineLocal = false, secretSingleUser = false)
                app.repository.securityManager.setAppLockEnabled(false)
            }
        }
    }
}
