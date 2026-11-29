package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.ui.components.IslamicGeometricWatermark
import com.example.ui.components.LivingMeshGradientBox
import com.example.ui.components.LuxuryShimmerBox
import com.example.ui.components.OdometerAmountText
import com.example.ui.components.SuccessCheckmarkOverlay
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MotionAndVisualEffectsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `motion tokens satisfy Section 17 timing and stagger invariants`() {
        assertTrue(MotionTokens.InstantMs <= 100)
        assertEquals(160, MotionTokens.FastMs)
        assertEquals(280, MotionTokens.NormalMs)
        assertEquals(420, MotionTokens.EmphasizedMs)
        assertEquals(600, MotionTokens.SlowMs)
        assertEquals(900, MotionTokens.HeroMs)

        // Exit is ~70% of enter duration
        assertEquals(196, MotionTokens.exitDuration(MotionTokens.NormalMs))

        // Stagger 40ms per item capped at 8 items (index 7 -> 280ms)
        assertEquals(0, MotionTokens.staggerDelayMs(0))
        assertEquals(40, MotionTokens.staggerDelayMs(1))
        assertEquals(280, MotionTokens.staggerDelayMs(7))
        assertEquals(280, MotionTokens.staggerDelayMs(25))
    }

    @Test
    fun `odometer and luxury components render cleanly under reduceMotion`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                FamilyExpensesTheme {
                    LivingMeshGradientBox {
                        IslamicGeometricWatermark()
                        OdometerAmountText(
                            amountMinor = 150000L,
                            useArabicDigits = false,
                            currencyLabel = "ر.ي",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        LuxuryShimmerBox()
                        SuccessCheckmarkOverlay(
                            visible = true,
                            message = "تم إضافة المصروف بنجاح",
                            onFinished = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("success_checkmark_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("تم إضافة المصروف بنجاح").assertIsDisplayed()
    }
}
