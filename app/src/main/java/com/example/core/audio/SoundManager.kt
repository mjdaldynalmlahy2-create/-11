package com.example.core.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RawRes
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.semantics.Role
import com.example.R
import com.example.core.common.AppPreferences
import com.example.core.common.AppUserSettings
import com.example.core.common.SoundProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

enum class SoundPriority {
    UI,
    SUCCESS,
    WARNING,
    ERROR
}

enum class HapticKind {
    NONE,
    TICK,
    CLICK,
    HEAVY,
    DOUBLE_TICK,
    DOUBLE
}

enum class SoundEvent(
    @RawRes val rawResId: Int,
    val priority: SoundPriority,
    val profile: SoundProfile,
    val haptic: HapticKind,
    val arabicTitle: String,
    val conditionArabic: String,
    val durationSec: Float
) {
    STARTUP_SIGNATURE(
        R.raw.startup_signature, SoundPriority.UI, SoundProfile.QUIET, HapticKind.NONE,
        "نغمة العائلة (البدء)", "عند الإقلاع البارد مع الشاشة الافتتاحية", 4.11f
    ),
    LOGIN_SUCCESS(
        R.raw.login_success, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.CLICK,
        "نجاح الدخول", "نجاح دخول المدير أو الانضمام برمز دعوة", 1.83f
    ),
    LOGIN_FAIL(
        R.raw.login_fail, SoundPriority.ERROR, SoundProfile.QUIET, HapticKind.DOUBLE,
        "فشل الدخول", "كلمة مرور أو رمز دعوة أو تحقق خاطئ", 0.90f
    ),
    BIOMETRIC_OK(
        R.raw.biometric_ok, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.TICK,
        "نجاح البصمة أو فتح القفل", "التحقق بالبصمة أو فتح قفل التطبيق", 1.25f
    ),
    EXPENSE_ADDED(
        R.raw.expense_added, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.CLICK,
        "إضافة مصروف", "حفظ مصروف جديد (هدوء تكيّفي خلال 20ث)", 1.41f
    ),
    EXPENSE_EDITED(
        R.raw.expense_edited, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.TICK,
        "تعديل مصروف", "حفظ تعديل مصروف حالي", 1.04f
    ),
    EXPENSE_DELETED(
        R.raw.expense_deleted, SoundPriority.UI, SoundProfile.QUIET, HapticKind.TICK,
        "حذف مصروف", "نقل مصروف إلى سلة المحذوفات", 1.05f
    ),
    UNDO_RESTORE(
        R.raw.undo_restore, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.TICK,
        "تراجع أو استعادة", "التراجع عن حذف أو استعادة من السلة", 0.91f
    ),
    SYNC_START(
        R.raw.sync_start, SoundPriority.UI, SoundProfile.FULL, HapticKind.NONE,
        "بدء المزامنة اليدوية", "عند بدء المزامنة اليدوية والتطبيق في المقدمة", 0.65f
    ),
    SYNC_DONE(
        R.raw.sync_done, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.CLICK,
        "اكتمال المزامنة اليدوية", "عند نجاح المزامنة اليدوية", 2.08f
    ),
    SYNC_ERROR(
        R.raw.sync_error, SoundPriority.ERROR, SoundProfile.QUIET, HapticKind.DOUBLE,
        "فشل المزامنة", "تعذر الاتصال بالسحابة (مرة كل 10 دقائق كحد أقصى)", 1.56f
    ),
    BUDGET_WARNING(
        R.raw.budget_warning, SoundPriority.WARNING, SoundProfile.QUIET, HapticKind.DOUBLE_TICK,
        "تحذير الميزانية 80%", "عند عبور 80% من ميزانية صنف لأول مرة بالشهر", 2.14f
    ),
    BUDGET_EXCEEDED(
        R.raw.budget_exceeded, SoundPriority.WARNING, SoundProfile.QUIET, HapticKind.HEAVY,
        "تجاوز الميزانية 100%", "عند تجاوز 100% من ميزانية صنف لأول مرة بالشهر", 2.38f
    ),
    TAP(
        R.raw.tap, SoundPriority.UI, SoundProfile.FULL, HapticKind.NONE,
        "نقرة رئيسية", "أزرار الحفظ/الإضافة وتتابع إضافة المصاريف السريعة", 0.07f
    ),
    TOGGLE_ON(
        R.raw.toggle_on, SoundPriority.UI, SoundProfile.FULL, HapticKind.NONE,
        "تشغيل مفتاح", "تفعيل مفتاح في الإعدادات", 0.11f
    ),
    TOGGLE_OFF(
        R.raw.toggle_off, SoundPriority.UI, SoundProfile.FULL, HapticKind.NONE,
        "إيقاف مفتاح", "تعطيل مفتاح في الإعدادات", 0.11f
    ),
    MODAL_OPEN(
        R.raw.modal_open, SoundPriority.UI, SoundProfile.FULL, HapticKind.NONE,
        "فتح نافذة", "فتح ورقة سفلية أو حوار", 0.28f
    ),
    MODAL_CLOSE(
        R.raw.modal_close, SoundPriority.UI, SoundProfile.FULL, HapticKind.NONE,
        "إغلاق نافذة", "إغلاق ورقة سفلية أو حوار", 0.22f
    ),
    CAMERA_SHUTTER(
        R.raw.camera_shutter, SoundPriority.UI, SoundProfile.QUIET, HapticKind.CLICK,
        "عدسة الكاميرا", "عند التقاط صورة فاتورة", 0.10f
    ),
    NOTIFY_REMINDER(
        R.raw.notify_reminder, SoundPriority.WARNING, SoundProfile.QUIET, HapticKind.NONE,
        "صوت التذكير اليومي", "قناة إشعارات التذكير اليومي والمتكرر", 2.50f
    ),
    NOTIFY_NOTE(
        R.raw.notify_note, SoundPriority.UI, SoundProfile.QUIET, HapticKind.NONE,
        "صوت الملاحظات", "قناة إشعارات الملاحظات والردود العائلية", 1.04f
    ),
    COUNTDOWN_TICK(
        R.raw.countdown_tick, SoundPriority.WARNING, SoundProfile.QUIET, HapticKind.TICK,
        "عدّاد الحذف (ثانية)", "كل ثانية في عدّاد حذف جميع البيانات", 0.12f
    ),
    COUNTDOWN_FINAL(
        R.raw.countdown_final, SoundPriority.WARNING, SoundProfile.QUIET, HapticKind.HEAVY,
        "انتهاء عدّاد الحذف", "عند بلوغ العدّاد صفراً وتفعيل زر التأكيد", 1.27f
    ),
    STAR_1(
        R.raw.star_1, SoundPriority.UI, SoundProfile.QUIET, HapticKind.TICK,
        "نجمة التقييم 1", "نغمة الدو المنخفضة (D5) في التقييم", 1.28f
    ),
    STAR_2(
        R.raw.star_2, SoundPriority.UI, SoundProfile.QUIET, HapticKind.TICK,
        "نجمة التقييم 2", "نغمة الفاء (F5) في التقييم", 1.27f
    ),
    STAR_3(
        R.raw.star_3, SoundPriority.UI, SoundProfile.QUIET, HapticKind.TICK,
        "نجمة التقييم 3", "نغمة الصول (G5) في التقييم", 1.34f
    ),
    STAR_4(
        R.raw.star_4, SoundPriority.UI, SoundProfile.QUIET, HapticKind.TICK,
        "نجمة التقييم 4", "نغمة اللا (A5) في التقييم", 1.36f
    ),
    STAR_5(
        R.raw.star_5, SoundPriority.UI, SoundProfile.QUIET, HapticKind.TICK,
        "نجمة التقييم 5", "نغمة القرار العالي (D6) في التقييم", 1.28f
    ),
    DEBT_SETTLED(
        R.raw.debt_settled, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.CLICK,
        "سداد دين أو مستحق", "عند سداد دين أو مستحق بالكامل", 2.81f
    ),
    GOAL_CELEBRATE(
        R.raw.goal_celebrate, SoundPriority.SUCCESS, SoundProfile.QUIET, HapticKind.NONE,
        "تحقيق هدف الميزانية", "أول فتح بعد نهاية شهر لم تُتجاوز فيه الميزانية العامة", 3.01f
    );

    companion object {
        fun forStar(star: Int): SoundEvent = when (star.coerceIn(1, 5)) {
            1 -> STAR_1
            2 -> STAR_2
            3 -> STAR_3
            4 -> STAR_4
            else -> STAR_5
        }
    }
}

data class SoundDecision(
    val playSound: Boolean,
    val effectiveEvent: SoundEvent,
    val volume: Float,
    val performHaptic: Boolean,
    val hapticKind: HapticKind,
    val preemptActiveLowerPriority: Boolean
)

/**
 * Pure JVM policy evaluator for Section 16 sound & haptic rules.
 */
class SoundPolicyEngine {

    private val lastPlayedMs = ConcurrentHashMap<SoundEvent, Long>()
    private var lastExpenseAddMs: Long = -1L
    private var lastSyncErrorMs: Long = -1L
    private var activePriority: SoundPriority = SoundPriority.UI
    private var activeStartedMs: Long = 0L

    fun evaluate(
        event: SoundEvent,
        settings: AppUserSettings,
        nowElapsedMs: Long,
        hourOfDay: Int,
        isDeviceSilentOrDnd: Boolean,
        isInCall: Boolean,
        isMusicActive: Boolean,
        isPreview: Boolean = false
    ): SoundDecision {
        // 1. Adaptive 20-second quiet rule for rapid consecutive expense adds
        var effectiveEvent = event
        if (!isPreview && event == SoundEvent.EXPENSE_ADDED) {
            if (lastExpenseAddMs >= 0L && (nowElapsedMs - lastExpenseAddMs) <= 20_000L) {
                effectiveEvent = SoundEvent.TAP
            }
            lastExpenseAddMs = nowElapsedMs
        }

        // 2. Sync error throttle: max once per 10 minutes
        if (!isPreview && effectiveEvent == SoundEvent.SYNC_ERROR) {
            if (lastSyncErrorMs >= 0L && (nowElapsedMs - lastSyncErrorMs) < 600_000L) {
                return SoundDecision(false, effectiveEvent, 0f, false, HapticKind.NONE, false)
            }
        }

        // 3. 120ms dedup window for identical event
        if (!isPreview) {
            val prev = lastPlayedMs[effectiveEvent]
            if (prev != null && (nowElapsedMs - prev) < 120L) {
                return SoundDecision(false, effectiveEvent, 0f, false, HapticKind.NONE, false)
            }
        }

        // 4. Respect profile, toggles, startup flag, silent/DND, phone calls
        val prefsAllowSound = settings.soundEnabled &&
            settings.soundProfile != SoundProfile.SILENT &&
            (isPreview || settings.soundProfile.allows(effectiveEvent.profile)) &&
            (isPreview || effectiveEvent != SoundEvent.STARTUP_SIGNATURE || settings.startupSoundEnabled)

        val playSound = prefsAllowSound && !isDeviceSilentOrDnd && !isInCall
        val performHaptic = settings.hapticsEnabled && !isInCall && effectiveEvent.haptic != HapticKind.NONE

        if (!playSound && !performHaptic) {
            return SoundDecision(false, effectiveEvent, 0f, false, HapticKind.NONE, false)
        }

        lastPlayedMs[effectiveEvent] = nowElapsedMs
        if (playSound && !isPreview && effectiveEvent == SoundEvent.SYNC_ERROR) {
            lastSyncErrorMs = nowElapsedMs
        }

        // 5. Volume scaling: User Volume * Smart Night (0.6) * Ongoing Media (0.5)
        val nightMult = nightFactor(settings, hourOfDay)
        val musicMult = if (isMusicActive) 0.5f else 1.0f
        val vol = (settings.soundVolume * nightMult * musicMult).coerceIn(0f, 1f)

        // 6. Priority preemption: ERROR > WARNING > SUCCESS > UI
        val activeStillRunning = (nowElapsedMs - activeStartedMs) < 1800L
        val preempt = playSound && activeStillRunning && effectiveEvent.priority.ordinal > activePriority.ordinal
        if (playSound) {
            activePriority = effectiveEvent.priority
            activeStartedMs = nowElapsedMs
        }

        return SoundDecision(
            playSound = playSound,
            effectiveEvent = effectiveEvent,
            volume = vol,
            performHaptic = performHaptic,
            hapticKind = effectiveEvent.haptic,
            preemptActiveLowerPriority = preempt
        )
    }

    fun resetStateForTests() {
        lastPlayedMs.clear()
        lastExpenseAddMs = -1L
        lastSyncErrorMs = -1L
        activePriority = SoundPriority.UI
        activeStartedMs = 0L
    }

    companion object {
        fun isNightTime(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
            if (startHour == endHour) return false
            return if (startHour > endHour) {
                hourOfDay >= startHour || hourOfDay < endHour
            } else {
                hourOfDay in startHour until endHour
            }
        }

        fun nightFactor(settings: AppUserSettings, hourOfDay: Int): Float {
            return if (settings.smartNightEnabled && isNightTime(hourOfDay, settings.nightStartHour, settings.nightEndHour)) {
                0.6f
            } else {
                1.0f
            }
        }
    }
}

class SoundManager(
    private val context: Context,
    private val prefs: AppPreferences
) {
    private val appCtx = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val policy = SoundPolicyEngine()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val loadedIds = ConcurrentHashMap<SoundEvent, Int>()
    private val loadingStarted = ConcurrentHashMap<SoundEvent, Boolean>()
    private var lastStreamId: Int = 0
    private var startupPlayedOnce = false

    @Volatile
    private var latestSettings: AppUserSettings = AppUserSettings()

    private var startupPlayer: MediaPlayer? = null
    private var ambientPlayer: MediaPlayer? = null
    private var ambientFadeJob: Job? = null
    private var isScreenAmbientEligible: Boolean = false
    private var isAppInForeground: Boolean = true

    private val _isPreviewingAmbient = MutableStateFlow(false)
    val isPreviewingAmbient: StateFlow<Boolean> = _isPreviewingAmbient.asStateFlow()

    init {
        scope.launch {
            prefs.settingsFlow.collect { s ->
                val prevProfile = latestSettings.soundProfile
                latestSettings = s
                if (s.soundProfile == SoundProfile.FULL && prevProfile != SoundProfile.FULL) {
                    preloadProfileAsync(SoundProfile.FULL)
                }
                refreshAmbientPlayback()
            }
        }
        preloadProfileAsync(SoundProfile.QUIET)
    }

    fun preloadProfileAsync(targetProfile: SoundProfile) {
        scope.launch(Dispatchers.IO) {
            SoundEvent.entries
                .filter { it != SoundEvent.STARTUP_SIGNATURE && it.profile == targetProfile }
                .forEach { ev -> ensureLoaded(ev) }
        }
    }

    private fun ensureLoaded(event: SoundEvent): Int? {
        loadedIds[event]?.let { return it }
        if (loadingStarted.putIfAbsent(event, true) == null) {
            runCatching {
                val id = soundPool.load(appCtx, event.rawResId, 1)
                loadedIds[event] = id
            }
        }
        return loadedIds[event]
    }

    fun playStartupSignatureColdStart() {
        if (startupPlayedOnce) return
        startupPlayedOnce = true
        val s = latestSettings
        val decision = policy.evaluate(
            event = SoundEvent.STARTUP_SIGNATURE,
            settings = s,
            nowElapsedMs = SystemClock.elapsedRealtime(),
            hourOfDay = currentHour(),
            isDeviceSilentOrDnd = isDeviceSilentOrDnd(),
            isInCall = isInCall(),
            isMusicActive = isMusicActive(),
            isPreview = false
        )
        if (!decision.playSound) return
        playMediaOnce(SoundEvent.STARTUP_SIGNATURE.rawResId, decision.volume)
    }

    fun play(event: SoundEvent) {
        if (event == SoundEvent.STARTUP_SIGNATURE) {
            playStartupSignatureColdStart()
            return
        }
        dispatchSound(event, isPreview = false)
    }

    fun preview(event: SoundEvent) {
        if (event == SoundEvent.STARTUP_SIGNATURE) {
            val vol = previewVolume()
            if (vol > 0f) playMediaOnce(event.rawResId, vol)
            return
        }
        dispatchSound(event, isPreview = true)
    }

    private fun dispatchSound(event: SoundEvent, isPreview: Boolean) {
        val s = latestSettings
        val decision = policy.evaluate(
            event = event,
            settings = s,
            nowElapsedMs = SystemClock.elapsedRealtime(),
            hourOfDay = currentHour(),
            isDeviceSilentOrDnd = isDeviceSilentOrDnd(),
            isInCall = isInCall(),
            isMusicActive = isMusicActive(),
            isPreview = isPreview
        )
        if (decision.playSound) {
            val target = decision.effectiveEvent
            if (decision.preemptActiveLowerPriority && lastStreamId != 0) {
                runCatching { soundPool.stop(lastStreamId) }
            }
            val poolId = ensureLoaded(target)
            if (poolId != null) {
                val sid = soundPool.play(
                    poolId,
                    decision.volume,
                    decision.volume,
                    target.priority.ordinal + 1,
                    0,
                    1.0f
                )
                if (sid != 0) lastStreamId = sid
            }
        }
        if (decision.performHaptic) {
            performHaptic(decision.hapticKind)
        }
    }

    fun toggleAmbientPreview() {
        val next = !_isPreviewingAmbient.value
        _isPreviewingAmbient.value = next
        refreshAmbientPlayback()
    }

    fun stopAmbientPreview() {
        if (_isPreviewingAmbient.value) {
            _isPreviewingAmbient.value = false
            refreshAmbientPlayback()
        }
    }

    fun setAmbientScreenEligible(eligible: Boolean) {
        if (isScreenAmbientEligible == eligible) return
        isScreenAmbientEligible = eligible
        refreshAmbientPlayback()
    }

    fun setAppForeground(foreground: Boolean) {
        if (isAppInForeground == foreground) return
        isAppInForeground = foreground
        if (!foreground) {
            _isPreviewingAmbient.value = false
        }
        refreshAmbientPlayback()
    }

    private fun refreshAmbientPlayback() {
        val s = latestSettings
        val isPreview = _isPreviewingAmbient.value
        val isNight = s.smartNightEnabled && SoundPolicyEngine.isNightTime(currentHour(), s.nightStartHour, s.nightEndHour)
        val shouldPlay = isAppInForeground &&
            !isDeviceSilentOrDnd() &&
            !isInCall() &&
            s.soundEnabled &&
            s.soundProfile != SoundProfile.SILENT &&
            (isPreview || (s.ambientEnabled && isScreenAmbientEligible && !isNight))

        val targetVol = (s.ambientVolume * s.soundVolume * (if (isMusicActive()) 0.5f else 1f) * (if (isNight && isPreview) 0.6f else 1f)).coerceIn(0f, 1f)
        if (shouldPlay && targetVol > 0.01f) {
            startOrUpdateAmbient(targetVol)
        } else {
            fadeOutAndStopAmbient()
        }
    }

    private fun startOrUpdateAmbient(targetVol: Float) {
        val existing = ambientPlayer
        if (existing != null) {
            runCatching {
                if (!existing.isPlaying) existing.start()
                existing.setVolume(targetVol, targetVol)
            }
            return
        }
        ambientFadeJob?.cancel()
        val mp = runCatching {
            MediaPlayer.create(
                appCtx,
                R.raw.ambient_calm_loop,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )?.apply {
                isLooping = true
                setVolume(0f, 0f)
                start()
            }
        }.getOrNull() ?: return
        ambientPlayer = mp
        ambientFadeJob = scope.launch {
            val steps = 20
            for (i in 1..steps) {
                delay(100L)
                val v = targetVol * (i / steps.toFloat())
                runCatching { mp.setVolume(v, v) }
            }
        }
    }

    private fun fadeOutAndStopAmbient() {
        val mp = ambientPlayer ?: return
        ambientFadeJob?.cancel()
        ambientFadeJob = scope.launch {
            val startVol = latestSettings.ambientVolume.coerceIn(0.05f, 1f)
            val steps = 20
            for (i in steps downTo 1) {
                delay(100L)
                val v = startVol * (i / steps.toFloat())
                runCatching { mp.setVolume(v, v) }
            }
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
            if (ambientPlayer === mp) ambientPlayer = null
        }
    }

    private fun playMediaOnce(@RawRes resId: Int, volume: Float) {
        runCatching { startupPlayer?.release() }
        startupPlayer = runCatching {
            MediaPlayer.create(
                appCtx,
                resId,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )?.apply {
                setVolume(volume, volume)
                setOnCompletionListener { player ->
                    runCatching { player.release() }
                    if (startupPlayer === player) startupPlayer = null
                }
                start()
            }
        }.getOrNull()
    }

    private fun previewVolume(): Float {
        if (!latestSettings.soundEnabled || isDeviceSilentOrDnd() || isInCall()) return 0f
        val night = SoundPolicyEngine.nightFactor(latestSettings, currentHour())
        val music = if (isMusicActive()) 0.5f else 1f
        return (latestSettings.soundVolume * night * music).coerceIn(0f, 1f)
    }

    private fun currentHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    private fun isDeviceSilentOrDnd(): Boolean {
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && notificationManager != null) {
            val filter = notificationManager.currentInterruptionFilter
            if (filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            ) {
                return true
            }
        }
        return false
    }

    private fun isInCall(): Boolean {
        val mode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    private fun isMusicActive(): Boolean = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun performHaptic(kind: HapticKind) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                when (kind) {
                    HapticKind.NONE -> Unit
                    HapticKind.TICK -> vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                    HapticKind.CLICK -> vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                    HapticKind.HEAVY -> vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
                    HapticKind.DOUBLE_TICK -> vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 18, 60, 18), -1))
                    HapticKind.DOUBLE -> vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 35, 65, 35), -1))
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                when (kind) {
                    HapticKind.NONE -> Unit
                    HapticKind.TICK -> vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
                    HapticKind.CLICK -> vibrator.vibrate(VibrationEffect.createOneShot(30L, VibrationEffect.DEFAULT_AMPLITUDE))
                    HapticKind.HEAVY -> vibrator.vibrate(VibrationEffect.createOneShot(55L, VibrationEffect.DEFAULT_AMPLITUDE))
                    HapticKind.DOUBLE_TICK -> vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 18, 60, 18), -1))
                    HapticKind.DOUBLE -> vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 35, 65, 35), -1))
                }
            } else {
                when (kind) {
                    HapticKind.NONE -> Unit
                    HapticKind.TICK -> vibrator.vibrate(18L)
                    HapticKind.CLICK -> vibrator.vibrate(30L)
                    HapticKind.HEAVY -> vibrator.vibrate(55L)
                    HapticKind.DOUBLE_TICK -> vibrator.vibrate(longArrayOf(0, 18, 60, 18), -1)
                    HapticKind.DOUBLE -> vibrator.vibrate(longArrayOf(0, 35, 65, 35), -1)
                }
            }
        }
    }

    fun release() {
        ambientFadeJob?.cancel()
        runCatching { startupPlayer?.release() }
        runCatching { ambientPlayer?.release() }
        runCatching { soundPool.release() }
    }

    companion object {
        fun rawUri(context: Context, @RawRes rawResId: Int): Uri =
            Uri.parse("android.resource://${context.packageName}/$rawResId")
    }
}

val LocalSoundManager = staticCompositionLocalOf<SoundManager?> { null }

fun Modifier.soundClickable(
    event: SoundEvent = SoundEvent.TAP,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = composed {
    val sound = LocalSoundManager.current
    this.clickable(
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = role,
        onClick = {
            sound?.play(event)
            onClick()
        }
    )
}

@Composable
fun ModalSoundEffect() {
    val sound = LocalSoundManager.current
    LaunchedEffect(Unit) {
        sound?.play(SoundEvent.MODAL_OPEN)
    }
    DisposableEffect(Unit) {
        onDispose {
            sound?.play(SoundEvent.MODAL_CLOSE)
        }
    }
}
