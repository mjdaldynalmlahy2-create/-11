package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.audio.HapticKind
import com.example.core.audio.SoundEvent
import com.example.core.audio.SoundPolicyEngine
import com.example.core.common.AppUserSettings
import com.example.core.common.SoundProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundManagerTest {

    private lateinit var engine: SoundPolicyEngine

    @Before
    fun setUp() {
        engine = SoundPolicyEngine()
    }

    @Test
    fun `dedup suppresses identical event within 120ms and allows after 120ms`() {
        val settings = AppUserSettings(soundProfile = SoundProfile.FULL)
        val first = engine.evaluate(
            event = SoundEvent.TAP,
            settings = settings,
            nowElapsedMs = 1_000L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = false,
            isInCall = false,
            isMusicActive = false
        )
        assertTrue(first.playSound)

        val tooSoon = engine.evaluate(
            event = SoundEvent.TAP,
            settings = settings,
            nowElapsedMs = 1_080L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = false,
            isInCall = false,
            isMusicActive = false
        )
        assertFalse(tooSoon.playSound)

        val afterWindow = engine.evaluate(
            event = SoundEvent.TAP,
            settings = settings,
            nowElapsedMs = 1_125L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = false,
            isInCall = false,
            isMusicActive = false
        )
        assertTrue(afterWindow.playSound)
    }

    @Test
    fun `priority preemption sets flag when higher priority interrupts lower priority`() {
        val settings = AppUserSettings(soundProfile = SoundProfile.FULL)

        val uiDecision = engine.evaluate(
            event = SoundEvent.EXPENSE_DELETED, // UI
            settings = settings,
            nowElapsedMs = 2_000L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = false,
            isInCall = false,
            isMusicActive = false
        )
        assertTrue(uiDecision.playSound)
        assertFalse(uiDecision.preemptActiveLowerPriority)

        val errorDecision = engine.evaluate(
            event = SoundEvent.SYNC_ERROR, // ERROR
            settings = settings,
            nowElapsedMs = 2_300L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = false,
            isInCall = false,
            isMusicActive = false
        )
        assertTrue(errorDecision.playSound)
        assertTrue(errorDecision.preemptActiveLowerPriority)

        val lowerAfterError = engine.evaluate(
            event = SoundEvent.EXPENSE_EDITED, // SUCCESS < ERROR
            settings = settings,
            nowElapsedMs = 2_600L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = false,
            isInCall = false,
            isMusicActive = false
        )
        assertTrue(lowerAfterError.playSound)
        assertFalse(lowerAfterError.preemptActiveLowerPriority)
    }

    @Test
    fun `profile filtering enforces QUIET FULL and SILENT rules`() {
        val quiet = AppUserSettings(soundProfile = SoundProfile.QUIET)
        assertFalse(
            engine.evaluate(SoundEvent.TAP, quiet, 1000L, 14, false, false, false).playSound
        )
        assertFalse(
            engine.evaluate(SoundEvent.MODAL_OPEN, quiet, 1200L, 14, false, false, false).playSound
        )
        assertFalse(
            engine.evaluate(SoundEvent.SYNC_START, quiet, 1400L, 14, false, false, false).playSound
        )
        assertTrue(
            engine.evaluate(SoundEvent.EXPENSE_ADDED, quiet, 1600L, 14, false, false, false).playSound
        )

        val full = AppUserSettings(soundProfile = SoundProfile.FULL)
        assertTrue(
            engine.evaluate(SoundEvent.TAP, full, 2000L, 14, false, false, false).playSound
        )
        assertTrue(
            engine.evaluate(SoundEvent.SYNC_START, full, 2200L, 14, false, false, false).playSound
        )

        val silent = AppUserSettings(soundProfile = SoundProfile.SILENT)
        val silentDecision = engine.evaluate(SoundEvent.BUDGET_EXCEEDED, silent, 3000L, 14, false, false, false)
        assertFalse(silentDecision.playSound)
        assertTrue(silentDecision.performHaptic)
    }

    @Test
    fun `smart night mode reduces volume by 40 percent and handles midnight wrap`() {
        assertTrue(SoundPolicyEngine.isNightTime(22, 22, 6))
        assertTrue(SoundPolicyEngine.isNightTime(23, 22, 6))
        assertTrue(SoundPolicyEngine.isNightTime(0, 22, 6))
        assertTrue(SoundPolicyEngine.isNightTime(5, 22, 6))
        assertFalse(SoundPolicyEngine.isNightTime(6, 22, 6))
        assertFalse(SoundPolicyEngine.isNightTime(14, 22, 6))

        val settings = AppUserSettings(soundVolume = 1.0f, smartNightEnabled = true, nightStartHour = 22, nightEndHour = 6)
        val night23 = engine.evaluate(SoundEvent.LOGIN_SUCCESS, settings, 1000L, 23, false, false, false)
        assertEquals(0.6f, night23.volume, 0.001f)

        val night03 = engine.evaluate(SoundEvent.EXPENSE_EDITED, settings, 1500L, 3, false, false, false)
        assertEquals(0.6f, night03.volume, 0.001f)

        val day14 = engine.evaluate(SoundEvent.SYNC_DONE, settings, 2000L, 14, false, false, false)
        assertEquals(1.0f, day14.volume, 0.001f)
    }

    @Test
    fun `ongoing music halves volume and combines with smart night mode`() {
        val settings = AppUserSettings(soundVolume = 0.8f, smartNightEnabled = true, nightStartHour = 22, nightEndHour = 6)
        val dayWithMusic = engine.evaluate(SoundEvent.LOGIN_SUCCESS, settings, 1000L, 14, false, false, isMusicActive = true)
        assertEquals(0.4f, dayWithMusic.volume, 0.001f)

        val nightWithMusic = engine.evaluate(SoundEvent.EXPENSE_EDITED, settings, 1500L, 23, false, false, isMusicActive = true)
        assertEquals(0.24f, nightWithMusic.volume, 0.001f)
    }

    @Test
    fun `device silent or DND mutes sound while keeping haptics and in-call mutes both`() {
        val settings = AppUserSettings(soundProfile = SoundProfile.QUIET, hapticsEnabled = true)
        val dndDecision = engine.evaluate(
            event = SoundEvent.BUDGET_WARNING,
            settings = settings,
            nowElapsedMs = 1000L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = true,
            isInCall = false,
            isMusicActive = false
        )
        assertFalse(dndDecision.playSound)
        assertTrue(dndDecision.performHaptic)
        assertEquals(HapticKind.DOUBLE_TICK, dndDecision.hapticKind)

        val inCallDecision = engine.evaluate(
            event = SoundEvent.BUDGET_EXCEEDED,
            settings = settings,
            nowElapsedMs = 2000L,
            hourOfDay = 14,
            isDeviceSilentOrDnd = false,
            isInCall = true,
            isMusicActive = false
        )
        assertFalse(inCallDecision.playSound)
        assertFalse(inCallDecision.performHaptic)
    }

    @Test
    fun `adaptive 20s quiet rule replaces rapid consecutive expense adds with TAP and resets after 20s`() {
        val quiet = AppUserSettings(soundProfile = SoundProfile.QUIET)
        var t = 10_000L
        val first = engine.evaluate(SoundEvent.EXPENSE_ADDED, quiet, t, 14, false, false, false)
        assertTrue(first.playSound)
        assertEquals(SoundEvent.EXPENSE_ADDED, first.effectiveEvent)

        for (i in 2..10) {
            t += 1_000L
            val rapid = engine.evaluate(SoundEvent.EXPENSE_ADDED, quiet, t, 14, false, false, false)
            assertEquals(SoundEvent.TAP, rapid.effectiveEvent)
            assertFalse(rapid.playSound)
        }

        // Same rapid add in FULL profile plays TAP sound
        val full = AppUserSettings(soundProfile = SoundProfile.FULL)
        t += 1_000L
        val rapidFull = engine.evaluate(SoundEvent.EXPENSE_ADDED, full, t, 14, false, false, false)
        assertEquals(SoundEvent.TAP, rapidFull.effectiveEvent)
        assertTrue(rapidFull.playSound)

        // After > 20s gap, returns to full EXPENSE_ADDED chime
        t += 21_000L
        val recovered = engine.evaluate(SoundEvent.EXPENSE_ADDED, quiet, t, 14, false, false, false)
        assertEquals(SoundEvent.EXPENSE_ADDED, recovered.effectiveEvent)
        assertTrue(recovered.playSound)
    }

    @Test
    fun `sync error throttles to once every 10 minutes`() {
        val settings = AppUserSettings(soundProfile = SoundProfile.QUIET)
        val first = engine.evaluate(SoundEvent.SYNC_ERROR, settings, 10_000L, 14, false, false, false)
        assertTrue(first.playSound)

        val throttled = engine.evaluate(SoundEvent.SYNC_ERROR, settings, 120_000L, 14, false, false, false)
        assertFalse(throttled.playSound)

        val allowedAgain = engine.evaluate(SoundEvent.SYNC_ERROR, settings, 620_000L, 14, false, false, false)
        assertTrue(allowedAgain.playSound)
    }

    @Test
    fun `all 31 maqam bayat raw wav resources exist and are non empty`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawIds = SoundEvent.entries.map { it.rawResId } + R.raw.ambient_calm_loop
        assertEquals(31, rawIds.toSet().size)
        rawIds.forEach { resId ->
            context.resources.openRawResource(resId).use { stream ->
                val bytes = stream.readBytes()
                assertTrue("Expected WAV header and audio samples for resId=$resId", bytes.size > 44)
                assertEquals('R'.code.toByte(), bytes[0])
                assertEquals('I'.code.toByte(), bytes[1])
                assertEquals('F'.code.toByte(), bytes[2])
                assertEquals('F'.code.toByte(), bytes[3])
            }
        }
    }

    @Test
    fun `startup signature sound is short crisp chime under 1 second`() {
        assertTrue(
            "Expected startup signature durationSec <= 1.0f, got ${SoundEvent.STARTUP_SIGNATURE.durationSec}",
            SoundEvent.STARTUP_SIGNATURE.durationSec in 0.3f..1.0f
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.resources.openRawResource(SoundEvent.STARTUP_SIGNATURE.rawResId).use { stream ->
            val bytes = stream.readBytes()
            assertTrue(bytes.size > 44)
            // PCM 16-bit mono at 24kHz -> byteRate is bytes 28..31 little-endian, data chunk starts at 44
            val byteRate = ((bytes[28].toInt() and 0xFF)) or
                ((bytes[29].toInt() and 0xFF) shl 8) or
                ((bytes[30].toInt() and 0xFF) shl 16) or
                ((bytes[31].toInt() and 0xFF) shl 24)
            assertTrue("Expected valid WAV byteRate, got $byteRate", byteRate > 0)
            val actualDurationSec = (bytes.size - 44).toFloat() / byteRate.toFloat()
            assertTrue(
                "Expected actual WAV duration in 0.4s..1.0s, got $actualDurationSec",
                actualDurationSec in 0.4f..1.0f
            )
        }
    }
}
