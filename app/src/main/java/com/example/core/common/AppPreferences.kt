package com.example.core.common

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.appPrefsStore by preferencesDataStore(name = "family_app_prefs")

enum class SyncMode { AUTO, MANUAL, OFFLINE_FROZEN }
enum class OrientationLock { AUTO, PORTRAIT, LANDSCAPE }

enum class ExpenseDisplayMode(val arabicLabel: String) {
    GRID("عرض شبكي"),
    MEDIUM_GRID("قائمة شبكية متوسطة"),
    DETAILED_LIST("لائحة تفصيلية"),
    TIMELINE("خط زمني"),
    COMPACT_TABLE("جدول محاسبي")
}

enum class SoundProfile(val arabicLabel: String) {
    QUIET("هادئ"),
    FULL("كامل"),
    SILENT("صامت");

    fun allows(required: SoundProfile): Boolean = when (this) {
        SILENT -> false
        QUIET -> required == QUIET
        FULL -> required == QUIET || required == FULL
    }
}

data class CustomQuickButton(
    val id: String = "BTN-" + UUID.randomUUID().toString().take(8),
    val label: String,
    val emoji: String = "⚡",
    val itemName: String,
    val beneficiary: String = "المنزل",
    val amountMajor: Double = 0.0,
    val currency: String = "YER"
) {
    companion object {
        fun decodeList(raw: String): List<CustomQuickButton> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val label = o.optString("label").trim()
                        val itemName = o.optString("itemName").trim().ifBlank { label }
                        if (label.isBlank()) continue
                        add(
                            CustomQuickButton(
                                id = o.optString("id").ifBlank { "BTN-${i + 1}" },
                                label = label,
                                emoji = o.optString("emoji").ifBlank { "⚡" },
                                itemName = itemName,
                                beneficiary = o.optString("beneficiary").ifBlank { "المنزل" },
                                amountMajor = o.optDouble("amountMajor", 0.0).coerceAtLeast(0.0),
                                currency = o.optString("currency").ifBlank { "YER" }
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodeList(list: List<CustomQuickButton>): String {
            if (list.isEmpty()) return ""
            val arr = JSONArray()
            list.forEach { btn ->
                arr.put(
                    JSONObject().apply {
                        put("id", btn.id)
                        put("label", btn.label)
                        put("emoji", btn.emoji)
                        put("itemName", btn.itemName)
                        put("beneficiary", btn.beneficiary)
                        put("amountMajor", btn.amountMajor)
                        put("currency", "YER")
                    }
                )
            }
            return arr.toString()
        }
    }
}

data class AppUserSettings(
    val themeId: String = "corporate",
    val darkMode: Boolean = false,
    val useDynamicColor: Boolean = false,
    val fontScale: Float = 1.0f,
    val fontScaleLocked: Boolean = false,
    val uiZoom: Float = 1.0f,
    val uiZoomLocked: Boolean = false,
    val useArabicDigits: Boolean = false,
    val showHijriDate: Boolean = false,
    val fullscreenMode: Boolean = false,
    val orientationLock: OrientationLock = OrientationLock.AUTO,
    val showTicker: Boolean = true,
    val showFloatingStamp: Boolean = false,
    val syncMode: SyncMode = SyncMode.AUTO,
    val notificationsEnabled: Boolean = true,
    val visitorNotificationsEnabled: Boolean = true,
    val reminderTime: String = "22:00",
    val skipReminderIfLoggedToday: Boolean = true,
    val debugMode: Boolean = false,
    val securityPopupDisabled: Boolean = false,
    val interactiveIntroDone: Boolean = false,
    val activeFamilyId: String = "",
    val activeFamilyName: String = "",
    val activeRole: String = "OWNER",
    val activeOwnerUid: String = "",
    val visitorName: String = "",
    val viewerVisitCount: Int = 0,
    val viewerHasRated: Boolean = false,
    val blockViewers: Boolean = false,
    val monthlyBudgetMinor: Long = 0L,
    val customTickerText: String = "",
    val hiddenItemsCsv: String = "",
    val defaultCurrency: String = "YER",
    val selectedMonthsCsv: String = "",
    val sortDescending: Boolean = true,
    val lastPulledAtMillis: Long = 0L,
    val lastSyncedAtMillis: Long = 0L,
    val lastDailyReminderDate: String = "",
    val lastAutoExportDate: String = "",
    val lastDeleteBatchId: String = "",
    val aiCustomBannerText: String = "",
    val hiddenDashboardSectionsCsv: String = "",
    val customQuickButtonsJson: String = "",
    val soundEnabled: Boolean = true,
    val soundProfile: SoundProfile = SoundProfile.QUIET,
    val soundVolume: Float = 0.7f,
    val startupSoundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ambientEnabled: Boolean = false,
    val ambientVolume: Float = 0.35f,
    val smartNightEnabled: Boolean = true,
    val nightStartHour: Int = 22,
    val nightEndHour: Int = 6,
    val alertedBudgetStatesCsv: String = "",
    val lastGoalCelebratedMonth: String = "",
    val isOfflineLocalMode: Boolean = false,
    val isSecretSingleUserMode: Boolean = false,
    val savedFirebaseUid: String = "",
    val savedUserEmail: String = "",
    val savedUserDisplayName: String = "",
    val expenseDisplayMode: ExpenseDisplayMode = ExpenseDisplayMode.DETAILED_LIST,
    val demoYearSeeded: Boolean = false,
    val continuousExpenseEntry: Boolean = false,
    val customFieldShortcutsJson: String = "",
    val hiddenFieldShortcutsJson: String = "",
    val lastSeenViewerActivityAtMillis: Long = 0L
) {
    val hiddenItemsSet: Set<String>
        get() = hiddenItemsCsv.split("|").filter { it.isNotBlank() }.toSet()

    val selectedMonthsSet: Set<String>
        get() = selectedMonthsCsv.split("|").filter { it.isNotBlank() }.toSet()

    val hiddenDashboardSectionsSet: Set<String>
        get() = hiddenDashboardSectionsCsv.split("|").filter { it.isNotBlank() }.toSet()

    val customQuickButtons: List<CustomQuickButton>
        get() = CustomQuickButton.decodeList(customQuickButtonsJson)

    val customFieldShortcuts: Map<String, List<String>>
        get() = FieldShortcutCodec.decodeMap(customFieldShortcutsJson)

    val hiddenFieldShortcuts: Map<String, Set<String>>
        get() = FieldShortcutCodec.decodeMap(hiddenFieldShortcutsJson).mapValues { it.value.toSet() }
}

object FieldShortcutCodec {
    const val FIELD_ITEM = "ITEM"
    const val FIELD_CATEGORY = "CATEGORY"
    const val FIELD_AMOUNT = "AMOUNT"
    const val FIELD_BENEFICIARY = "BENEFICIARY"
    const val FIELD_NOTE = "NOTE"

    fun decodeMap(raw: String): Map<String, List<String>> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val arr = obj.optJSONArray(key) ?: continue
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val v = arr.optString(i).trim()
                            if (v.isNotBlank()) add(v)
                        }
                    }.distinct()
                    if (list.isNotEmpty()) put(key, list)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeMap(map: Map<String, List<String>>): String {
        if (map.isEmpty()) return ""
        val obj = JSONObject()
        map.forEach { (k, values) ->
            val cleaned = values.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (cleaned.isNotEmpty()) {
                val arr = JSONArray()
                cleaned.forEach { arr.put(it) }
                obj.put(k, arr)
            }
        }
        return if (obj.length() == 0) "" else obj.toString()
    }
}

data class SyncWatermarks(
    val expensesAt: Long = 0L,
    val budgetsAt: Long = 0L,
    val receivablesAt: Long = 0L,
    val paymentsAt: Long = 0L,
    val notesAt: Long = 0L,
    val activityAt: Long = 0L,
    val auditAt: Long = 0L,
    val feedbackAt: Long = 0L,
    val fullReconcileAt: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("expensesAt", expensesAt)
        put("budgetsAt", budgetsAt)
        put("receivablesAt", receivablesAt)
        put("paymentsAt", paymentsAt)
        put("notesAt", notesAt)
        put("activityAt", activityAt)
        put("auditAt", auditAt)
        put("feedbackAt", feedbackAt)
        put("fullReconcileAt", fullReconcileAt)
    }

    companion object {
        fun fromJson(obj: JSONObject?): SyncWatermarks = if (obj == null) SyncWatermarks() else SyncWatermarks(
            expensesAt = obj.optLong("expensesAt", 0L).coerceAtLeast(0L),
            budgetsAt = obj.optLong("budgetsAt", 0L).coerceAtLeast(0L),
            receivablesAt = obj.optLong("receivablesAt", 0L).coerceAtLeast(0L),
            paymentsAt = obj.optLong("paymentsAt", 0L).coerceAtLeast(0L),
            notesAt = obj.optLong("notesAt", 0L).coerceAtLeast(0L),
            activityAt = obj.optLong("activityAt", 0L).coerceAtLeast(0L),
            auditAt = obj.optLong("auditAt", 0L).coerceAtLeast(0L),
            feedbackAt = obj.optLong("feedbackAt", 0L).coerceAtLeast(0L),
            fullReconcileAt = obj.optLong("fullReconcileAt", 0L).coerceAtLeast(0L)
        )
    }
}

class AppPreferences(private val context: Context) {
    private object K {
        val THEME_ID = stringPreferencesKey("theme_id")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val FONT_SCALE_LOCKED = booleanPreferencesKey("font_scale_locked")
        val UI_ZOOM = floatPreferencesKey("ui_zoom")
        val UI_ZOOM_LOCKED = booleanPreferencesKey("ui_zoom_locked")
        val ARABIC_DIGITS = booleanPreferencesKey("arabic_digits")
        val HIJRI_DATE = booleanPreferencesKey("hijri_date")
        val FULLSCREEN = booleanPreferencesKey("fullscreen")
        val ORIENTATION = stringPreferencesKey("orientation")
        val SHOW_TICKER = booleanPreferencesKey("show_ticker")
        val SHOW_STAMP = booleanPreferencesKey("show_stamp")
        val SYNC_MODE = stringPreferencesKey("sync_mode")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
        val VISITOR_NOTIFICATIONS = booleanPreferencesKey("visitor_notifications")
        val REMINDER_TIME = stringPreferencesKey("reminder_time")
        val SKIP_REMINDER_TODAY = booleanPreferencesKey("skip_reminder_today")
        val DEBUG_MODE = booleanPreferencesKey("debug_mode")
        val SEC_POPUP_DISABLED = booleanPreferencesKey("sec_popup_disabled")
        val INTRO_DONE = booleanPreferencesKey("intro_done")
        val FAMILY_ID = stringPreferencesKey("family_id")
        val FAMILY_NAME = stringPreferencesKey("family_name")
        val ROLE = stringPreferencesKey("role")
        val OWNER_UID = stringPreferencesKey("owner_uid")
        val LOCAL_DATA_SCOPE = stringPreferencesKey("local_data_scope")
        val VISITOR_NAME = stringPreferencesKey("visitor_name")
        val VIEWER_VISITS = intPreferencesKey("viewer_visits")
        val VIEWER_RATED = booleanPreferencesKey("viewer_rated")
        val BLOCK_VIEWERS = booleanPreferencesKey("block_viewers")
        val MONTHLY_BUDGET = longPreferencesKey("monthly_budget")
        val CUSTOM_TICKER = stringPreferencesKey("custom_ticker")
        val HIDDEN_ITEMS = stringPreferencesKey("hidden_items")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val SELECTED_MONTHS = stringPreferencesKey("selected_months")
        val SORT_DESC = booleanPreferencesKey("sort_desc")
        val LAST_PULLED = longPreferencesKey("last_pulled")
        val LAST_SYNCED = longPreferencesKey("last_synced")
        val LAST_REMINDER_DATE = stringPreferencesKey("last_reminder_date")
        val LAST_AUTO_EXPORT_DATE = stringPreferencesKey("last_auto_export_date")
        val LAST_DELETE_BATCH_ID = stringPreferencesKey("last_delete_batch_id")
        val AI_CUSTOM_BANNER = stringPreferencesKey("ai_custom_banner")
        val HIDDEN_DASHBOARD_SECTIONS = stringPreferencesKey("hidden_dashboard_sections")
        val CUSTOM_QUICK_BUTTONS = stringPreferencesKey("custom_quick_buttons")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_PROFILE = stringPreferencesKey("sound_profile")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val STARTUP_SOUND_ENABLED = booleanPreferencesKey("startup_sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AMBIENT_ENABLED = booleanPreferencesKey("ambient_enabled")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val SMART_NIGHT_ENABLED = booleanPreferencesKey("smart_night_enabled")
        val NIGHT_START_HOUR = intPreferencesKey("night_start_hour")
        val NIGHT_END_HOUR = intPreferencesKey("night_end_hour")
        val ALERTED_BUDGET_STATES = stringPreferencesKey("alerted_budget_states")
        val LAST_GOAL_CELEBRATED_MONTH = stringPreferencesKey("last_goal_celebrated_month")
        val IS_OFFLINE_LOCAL_MODE = booleanPreferencesKey("is_offline_local_mode")
        val IS_SECRET_SINGLE_USER_MODE = booleanPreferencesKey("is_secret_single_user_mode")
        val SAVED_FIREBASE_UID = stringPreferencesKey("saved_firebase_uid")
        val SAVED_USER_EMAIL = stringPreferencesKey("saved_user_email")
        val SAVED_USER_DISPLAY_NAME = stringPreferencesKey("saved_user_display_name")
        val EXPENSE_DISPLAY_MODE = stringPreferencesKey("expense_display_mode")
        val DEMO_YEAR_SEEDED = booleanPreferencesKey("demo_year_seeded")
        val CONTINUOUS_EXPENSE_ENTRY = booleanPreferencesKey("continuous_expense_entry")
        val CUSTOM_FIELD_SHORTCUTS = stringPreferencesKey("custom_field_shortcuts")
        val HIDDEN_FIELD_SHORTCUTS = stringPreferencesKey("hidden_field_shortcuts")
        val LAST_SEEN_VIEWER_ACTIVITY_AT = longPreferencesKey("last_seen_viewer_activity_at")
        val SYNC_WATERMARKS_JSON = stringPreferencesKey("sync_watermarks_json")
    }

    val localDataScopeFlow: Flow<String> =
        context.appPrefsStore.data.map { it[K.LOCAL_DATA_SCOPE] ?: "" }

    val settingsFlow: Flow<AppUserSettings> = context.appPrefsStore.data.map { p ->
        AppUserSettings(
            themeId = p[K.THEME_ID] ?: "corporate",
            darkMode = p[K.DARK_MODE] ?: false,
            useDynamicColor = p[K.DYNAMIC_COLOR] ?: false,
            fontScale = p[K.FONT_SCALE] ?: 1.0f,
            fontScaleLocked = p[K.FONT_SCALE_LOCKED] ?: false,
            uiZoom = p[K.UI_ZOOM] ?: 1.0f,
            uiZoomLocked = p[K.UI_ZOOM_LOCKED] ?: false,
            useArabicDigits = p[K.ARABIC_DIGITS] ?: false,
            showHijriDate = p[K.HIJRI_DATE] ?: false,
            fullscreenMode = p[K.FULLSCREEN] ?: false,
            orientationLock = enumValues<OrientationLock>().firstOrNull { it.name == p[K.ORIENTATION] } ?: OrientationLock.AUTO,
            showTicker = p[K.SHOW_TICKER] ?: true,
            showFloatingStamp = p[K.SHOW_STAMP] ?: false,
            syncMode = enumValues<SyncMode>().firstOrNull { it.name == p[K.SYNC_MODE] } ?: SyncMode.AUTO,
            notificationsEnabled = p[K.NOTIFICATIONS] ?: true,
            visitorNotificationsEnabled = p[K.VISITOR_NOTIFICATIONS] ?: true,
            reminderTime = p[K.REMINDER_TIME] ?: "22:00",
            skipReminderIfLoggedToday = p[K.SKIP_REMINDER_TODAY] ?: true,
            debugMode = p[K.DEBUG_MODE] ?: false,
            securityPopupDisabled = p[K.SEC_POPUP_DISABLED] ?: false,
            interactiveIntroDone = p[K.INTRO_DONE] ?: false,
            activeFamilyId = p[K.FAMILY_ID] ?: "",
            activeFamilyName = p[K.FAMILY_NAME] ?: "",
            activeRole = p[K.ROLE] ?: "OWNER",
            activeOwnerUid = p[K.OWNER_UID] ?: "",
            visitorName = p[K.VISITOR_NAME] ?: "",
            viewerVisitCount = p[K.VIEWER_VISITS] ?: 0,
            viewerHasRated = p[K.VIEWER_RATED] ?: false,
            blockViewers = p[K.BLOCK_VIEWERS] ?: false,
            monthlyBudgetMinor = p[K.MONTHLY_BUDGET] ?: 0L,
            customTickerText = p[K.CUSTOM_TICKER] ?: "",
            hiddenItemsCsv = p[K.HIDDEN_ITEMS] ?: "",
            defaultCurrency = "YER",
            selectedMonthsCsv = p[K.SELECTED_MONTHS] ?: "",
            sortDescending = p[K.SORT_DESC] ?: true,
            lastPulledAtMillis = p[K.LAST_PULLED] ?: 0L,
            lastSyncedAtMillis = p[K.LAST_SYNCED] ?: 0L,
            lastDailyReminderDate = p[K.LAST_REMINDER_DATE] ?: "",
            lastAutoExportDate = p[K.LAST_AUTO_EXPORT_DATE] ?: "",
            lastDeleteBatchId = p[K.LAST_DELETE_BATCH_ID] ?: "",
            aiCustomBannerText = p[K.AI_CUSTOM_BANNER] ?: "",
            hiddenDashboardSectionsCsv = p[K.HIDDEN_DASHBOARD_SECTIONS] ?: "",
            customQuickButtonsJson = p[K.CUSTOM_QUICK_BUTTONS] ?: "",
            soundEnabled = p[K.SOUND_ENABLED] ?: true,
            soundProfile = enumValues<SoundProfile>().firstOrNull { it.name == p[K.SOUND_PROFILE] } ?: SoundProfile.QUIET,
            soundVolume = (p[K.SOUND_VOLUME] ?: 0.7f).coerceIn(0f, 1f),
            startupSoundEnabled = p[K.STARTUP_SOUND_ENABLED] ?: true,
            hapticsEnabled = p[K.HAPTICS_ENABLED] ?: true,
            ambientEnabled = p[K.AMBIENT_ENABLED] ?: false,
            ambientVolume = (p[K.AMBIENT_VOLUME] ?: 0.35f).coerceIn(0f, 1f),
            smartNightEnabled = p[K.SMART_NIGHT_ENABLED] ?: true,
            nightStartHour = (p[K.NIGHT_START_HOUR] ?: 22).coerceIn(0, 23),
            nightEndHour = (p[K.NIGHT_END_HOUR] ?: 6).coerceIn(0, 23),
            alertedBudgetStatesCsv = p[K.ALERTED_BUDGET_STATES] ?: "",
            lastGoalCelebratedMonth = p[K.LAST_GOAL_CELEBRATED_MONTH] ?: "",
            isOfflineLocalMode = p[K.IS_OFFLINE_LOCAL_MODE] ?: false,
            isSecretSingleUserMode = p[K.IS_SECRET_SINGLE_USER_MODE] ?: false,
            savedFirebaseUid = p[K.SAVED_FIREBASE_UID] ?: "",
            savedUserEmail = p[K.SAVED_USER_EMAIL] ?: "",
            savedUserDisplayName = p[K.SAVED_USER_DISPLAY_NAME] ?: "",
            expenseDisplayMode = enumValues<ExpenseDisplayMode>().firstOrNull {
                it.name == p[K.EXPENSE_DISPLAY_MODE]
            } ?: ExpenseDisplayMode.DETAILED_LIST,
            demoYearSeeded = p[K.DEMO_YEAR_SEEDED] ?: false,
            continuousExpenseEntry = p[K.CONTINUOUS_EXPENSE_ENTRY] ?: false,
            customFieldShortcutsJson = p[K.CUSTOM_FIELD_SHORTCUTS] ?: "",
            hiddenFieldShortcutsJson = p[K.HIDDEN_FIELD_SHORTCUTS] ?: "",
            lastSeenViewerActivityAtMillis = p[K.LAST_SEEN_VIEWER_ACTIVITY_AT] ?: 0L
        )
    }

    suspend fun update(transform: (MutablePreferencesBuilder) -> Unit) {
        context.appPrefsStore.edit { prefs ->
            val builder = MutablePreferencesBuilder(prefs)
            transform(builder)
        }
    }

    suspend fun setTheme(themeId: String) = context.appPrefsStore.edit { it[K.THEME_ID] = themeId }
    suspend fun setDarkMode(dark: Boolean) = context.appPrefsStore.edit { it[K.DARK_MODE] = dark }
    suspend fun setDynamicColor(enabled: Boolean) = context.appPrefsStore.edit { it[K.DYNAMIC_COLOR] = enabled }
    suspend fun setFontScale(scale: Float) = context.appPrefsStore.edit { it[K.FONT_SCALE] = scale.coerceIn(0.8f, 1.5f) }
    suspend fun setFontScaleLocked(locked: Boolean) = context.appPrefsStore.edit { it[K.FONT_SCALE_LOCKED] = locked }
    suspend fun setUiZoom(zoom: Float) = context.appPrefsStore.edit { it[K.UI_ZOOM] = zoom.coerceIn(0.5f, 2.0f) }
    suspend fun setUiZoomLocked(locked: Boolean) = context.appPrefsStore.edit { it[K.UI_ZOOM_LOCKED] = locked }
    suspend fun setUseArabicDigits(use: Boolean) = context.appPrefsStore.edit { it[K.ARABIC_DIGITS] = use }
    suspend fun setShowHijriDate(show: Boolean) = context.appPrefsStore.edit { it[K.HIJRI_DATE] = show }
    suspend fun setFullscreenMode(full: Boolean) = context.appPrefsStore.edit { it[K.FULLSCREEN] = full }
    suspend fun setOrientationLock(lock: OrientationLock) = context.appPrefsStore.edit { it[K.ORIENTATION] = lock.name }
    suspend fun setExpenseDisplayMode(mode: ExpenseDisplayMode) = context.appPrefsStore.edit { it[K.EXPENSE_DISPLAY_MODE] = mode.name }
    suspend fun setDemoYearSeeded(seeded: Boolean) = context.appPrefsStore.edit { it[K.DEMO_YEAR_SEEDED] = seeded }
    suspend fun setContinuousExpenseEntry(enabled: Boolean) = context.appPrefsStore.edit { it[K.CONTINUOUS_EXPENSE_ENTRY] = enabled }

    suspend fun addCustomFieldShortcut(fieldKey: String, rawValue: String) {
        val value = rawValue.trim()
        if (value.isBlank()) return
        context.appPrefsStore.edit { prefs ->
            val current = FieldShortcutCodec.decodeMap(prefs[K.CUSTOM_FIELD_SHORTCUTS] ?: "").toMutableMap()
            val list = current[fieldKey].orEmpty().toMutableList()
            list.removeAll { it == value }
            list.add(0, value)
            current[fieldKey] = list.take(24)
            prefs[K.CUSTOM_FIELD_SHORTCUTS] = FieldShortcutCodec.encodeMap(current)

            // If it was previously hidden, unhide it automatically
            val hidden = FieldShortcutCodec.decodeMap(prefs[K.HIDDEN_FIELD_SHORTCUTS] ?: "").toMutableMap()
            val hiddenList = hidden[fieldKey].orEmpty().filterNot { it == value }
            if (hiddenList.isEmpty()) hidden.remove(fieldKey) else hidden[fieldKey] = hiddenList
            prefs[K.HIDDEN_FIELD_SHORTCUTS] = FieldShortcutCodec.encodeMap(hidden)
        }
    }

    suspend fun removeOrHideFieldShortcut(fieldKey: String, rawValue: String, isCustom: Boolean) {
        val value = rawValue.trim()
        if (value.isBlank()) return
        context.appPrefsStore.edit { prefs ->
            if (isCustom) {
                val current = FieldShortcutCodec.decodeMap(prefs[K.CUSTOM_FIELD_SHORTCUTS] ?: "").toMutableMap()
                val updated = current[fieldKey].orEmpty().filterNot { it == value }
                if (updated.isEmpty()) current.remove(fieldKey) else current[fieldKey] = updated
                prefs[K.CUSTOM_FIELD_SHORTCUTS] = FieldShortcutCodec.encodeMap(current)
            }
            val hidden = FieldShortcutCodec.decodeMap(prefs[K.HIDDEN_FIELD_SHORTCUTS] ?: "").toMutableMap()
            val hiddenList = hidden[fieldKey].orEmpty().toMutableList()
            if (value !in hiddenList) hiddenList.add(value)
            hidden[fieldKey] = hiddenList.takeLast(50)
            prefs[K.HIDDEN_FIELD_SHORTCUTS] = FieldShortcutCodec.encodeMap(hidden)
        }
    }
    suspend fun setShowTicker(show: Boolean) = context.appPrefsStore.edit { it[K.SHOW_TICKER] = show }
    suspend fun setShowFloatingStamp(show: Boolean) = context.appPrefsStore.edit { it[K.SHOW_STAMP] = show }
    suspend fun setSyncMode(mode: SyncMode) = context.appPrefsStore.edit { it[K.SYNC_MODE] = mode.name }
    suspend fun setNotificationsEnabled(enabled: Boolean) = context.appPrefsStore.edit { it[K.NOTIFICATIONS] = enabled }
    suspend fun setVisitorNotificationsEnabled(enabled: Boolean) = context.appPrefsStore.edit { it[K.VISITOR_NOTIFICATIONS] = enabled }
    suspend fun setReminderTime(time: String) = context.appPrefsStore.edit { it[K.REMINDER_TIME] = time }
    suspend fun setSkipReminderToday(skip: Boolean) = context.appPrefsStore.edit { it[K.SKIP_REMINDER_TODAY] = skip }
    suspend fun setDebugMode(enabled: Boolean) = context.appPrefsStore.edit { it[K.DEBUG_MODE] = enabled }
    suspend fun setSecurityPopupDisabled(disabled: Boolean) = context.appPrefsStore.edit { it[K.SEC_POPUP_DISABLED] = disabled }
    suspend fun setInteractiveIntroDone(done: Boolean) = context.appPrefsStore.edit { it[K.INTRO_DONE] = done }
    suspend fun setVisitorName(name: String) = context.appPrefsStore.edit { it[K.VISITOR_NAME] = name }
    suspend fun incrementViewerVisits() = context.appPrefsStore.edit { it[K.VIEWER_VISITS] = (it[K.VIEWER_VISITS] ?: 0) + 1 }
    suspend fun setViewerRated(rated: Boolean) = context.appPrefsStore.edit { it[K.VIEWER_RATED] = rated }
    suspend fun setBlockViewers(blocked: Boolean) = context.appPrefsStore.edit { it[K.BLOCK_VIEWERS] = blocked }
    suspend fun setMonthlyBudgetMinor(minor: Long) = context.appPrefsStore.edit { it[K.MONTHLY_BUDGET] = minor }
    suspend fun setCustomTickerText(text: String) = context.appPrefsStore.edit { it[K.CUSTOM_TICKER] = text }
    suspend fun setHiddenItems(items: Set<String>) = context.appPrefsStore.edit { it[K.HIDDEN_ITEMS] = items.joinToString("|") }
    suspend fun setDefaultCurrency(code: String) = context.appPrefsStore.edit { it[K.DEFAULT_CURRENCY] = "YER" }
    suspend fun setSelectedMonths(months: Set<String>) = context.appPrefsStore.edit { it[K.SELECTED_MONTHS] = months.joinToString("|") }
    suspend fun setSortDescending(desc: Boolean) = context.appPrefsStore.edit { it[K.SORT_DESC] = desc }
    suspend fun setSyncTimestamps(pulledAt: Long, syncedAt: Long) = context.appPrefsStore.edit {
        it[K.LAST_PULLED] = pulledAt
        it[K.LAST_SYNCED] = syncedAt
    }
    suspend fun getSyncWatermarks(familyId: String, uid: String): SyncWatermarks {
        if (familyId.isBlank() || uid.isBlank()) return SyncWatermarks()
        val raw = context.appPrefsStore.data.map { it[K.SYNC_WATERMARKS_JSON] ?: "" }.first()
        if (raw.isBlank()) return SyncWatermarks()
        val scopeKey = "$familyId:$uid"
        return runCatching {
            val root = JSONObject(raw)
            SyncWatermarks.fromJson(root.optJSONObject(scopeKey))
        }.getOrDefault(SyncWatermarks())
    }

    suspend fun saveSyncWatermarks(familyId: String, uid: String, watermarks: SyncWatermarks) {
        if (familyId.isBlank() || uid.isBlank()) return
        val scopeKey = "$familyId:$uid"
        context.appPrefsStore.edit { prefs ->
            val root = runCatching {
                val raw = prefs[K.SYNC_WATERMARKS_JSON] ?: ""
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }.getOrDefault(JSONObject())
            root.put(scopeKey, watermarks.toJson())
            prefs[K.SYNC_WATERMARKS_JSON] = root.toString()
        }
    }
    suspend fun setLastDailyReminderDate(day: String) = context.appPrefsStore.edit { it[K.LAST_REMINDER_DATE] = day }
    suspend fun setLastSeenViewerActivityAt(millis: Long) = context.appPrefsStore.edit { it[K.LAST_SEEN_VIEWER_ACTIVITY_AT] = millis }
    suspend fun setLastAutoExportDate(day: String) = context.appPrefsStore.edit { it[K.LAST_AUTO_EXPORT_DATE] = day }
    suspend fun setLastDeleteBatchId(batchId: String) = context.appPrefsStore.edit { it[K.LAST_DELETE_BATCH_ID] = batchId }
    suspend fun setAiCustomBannerText(text: String) = context.appPrefsStore.edit { it[K.AI_CUSTOM_BANNER] = text.trim() }
    suspend fun setHiddenDashboardSections(sections: Set<String>) = context.appPrefsStore.edit {
        it[K.HIDDEN_DASHBOARD_SECTIONS] = sections.joinToString("|")
    }
    suspend fun setCustomQuickButtons(buttons: List<CustomQuickButton>) = context.appPrefsStore.edit {
        it[K.CUSTOM_QUICK_BUTTONS] = CustomQuickButton.encodeList(buttons)
    }
    suspend fun setSoundEnabled(enabled: Boolean) = context.appPrefsStore.edit { it[K.SOUND_ENABLED] = enabled }
    suspend fun setSoundProfile(profile: SoundProfile) = context.appPrefsStore.edit { it[K.SOUND_PROFILE] = profile.name }
    suspend fun setSoundVolume(vol: Float) = context.appPrefsStore.edit { it[K.SOUND_VOLUME] = vol.coerceIn(0f, 1f) }
    suspend fun setStartupSoundEnabled(enabled: Boolean) = context.appPrefsStore.edit { it[K.STARTUP_SOUND_ENABLED] = enabled }
    suspend fun setHapticsEnabled(enabled: Boolean) = context.appPrefsStore.edit { it[K.HAPTICS_ENABLED] = enabled }
    suspend fun setAmbientEnabled(enabled: Boolean) = context.appPrefsStore.edit { it[K.AMBIENT_ENABLED] = enabled }
    suspend fun setAmbientVolume(vol: Float) = context.appPrefsStore.edit { it[K.AMBIENT_VOLUME] = vol.coerceIn(0f, 1f) }
    suspend fun setSmartNightEnabled(enabled: Boolean) = context.appPrefsStore.edit { it[K.SMART_NIGHT_ENABLED] = enabled }
    suspend fun setNightHours(startHour: Int, endHour: Int) = context.appPrefsStore.edit {
        it[K.NIGHT_START_HOUR] = startHour.coerceIn(0, 23)
        it[K.NIGHT_END_HOUR] = endHour.coerceIn(0, 23)
    }
    suspend fun markBudgetStateAlerted(ym: String, itemKey: String, level: String) = context.appPrefsStore.edit { prefs ->
        val token = "$ym:$itemKey=$level"
        val current = (prefs[K.ALERTED_BUDGET_STATES] ?: "")
            .split("|")
            .filter { it.isNotBlank() }
            .toMutableList()
        if (token !in current) {
            current.add(token)
            prefs[K.ALERTED_BUDGET_STATES] = current.takeLast(80).joinToString("|")
        }
    }
    suspend fun setLastGoalCelebratedMonth(ym: String) = context.appPrefsStore.edit {
        it[K.LAST_GOAL_CELEBRATED_MONTH] = ym
    }

    suspend fun restoreCustomizationSnapshot(snapshot: AppUserSettings) {
        context.appPrefsStore.edit {
            it[K.THEME_ID] = snapshot.themeId
            it[K.DARK_MODE] = snapshot.darkMode
            it[K.DYNAMIC_COLOR] = snapshot.useDynamicColor
            it[K.FONT_SCALE] = snapshot.fontScale
            it[K.FONT_SCALE_LOCKED] = snapshot.fontScaleLocked
            it[K.UI_ZOOM] = snapshot.uiZoom
            it[K.UI_ZOOM_LOCKED] = snapshot.uiZoomLocked
            it[K.ARABIC_DIGITS] = snapshot.useArabicDigits
            it[K.HIJRI_DATE] = snapshot.showHijriDate
            it[K.FULLSCREEN] = snapshot.fullscreenMode
            it[K.ORIENTATION] = snapshot.orientationLock.name
            it[K.SHOW_TICKER] = snapshot.showTicker
            it[K.CUSTOM_TICKER] = snapshot.customTickerText
            it[K.SHOW_STAMP] = snapshot.showFloatingStamp
            it[K.DEFAULT_CURRENCY] = "YER"
            it[K.MONTHLY_BUDGET] = snapshot.monthlyBudgetMinor
            it[K.REMINDER_TIME] = snapshot.reminderTime
            it[K.NOTIFICATIONS] = snapshot.notificationsEnabled
            it[K.AI_CUSTOM_BANNER] = snapshot.aiCustomBannerText
            it[K.HIDDEN_DASHBOARD_SECTIONS] = snapshot.hiddenDashboardSectionsCsv
            it[K.CUSTOM_QUICK_BUTTONS] = CustomQuickButton.encodeList(snapshot.customQuickButtons.map { button -> button.copy(currency = "YER") })
        }
    }

    suspend fun setLocalDataScope(scopeId: String) {
        context.appPrefsStore.edit { it[K.LOCAL_DATA_SCOPE] = scopeId }
    }

    suspend fun resetWorkspacePreferences() {
        context.appPrefsStore.edit {
            it[K.BLOCK_VIEWERS] = false
            it[K.MONTHLY_BUDGET] = 0L
            it[K.CUSTOM_TICKER] = ""
            it[K.HIDDEN_ITEMS] = ""
            it[K.DEFAULT_CURRENCY] = "YER"
            it[K.LAST_PULLED] = 0L
            it[K.LAST_SYNCED] = 0L
            it[K.LAST_DELETE_BATCH_ID] = ""
            it[K.ALERTED_BUDGET_STATES] = ""
            it[K.LAST_GOAL_CELEBRATED_MONTH] = ""
            it[K.DEMO_YEAR_SEEDED] = false
            it[K.SYNC_WATERMARKS_JSON] = ""
        }
    }

    suspend fun setActiveFamilySession(familyId: String, familyName: String, role: String, ownerUid: String) {
        context.appPrefsStore.edit {
            it[K.FAMILY_ID] = familyId
            it[K.FAMILY_NAME] = familyName
            it[K.ROLE] = role
            it[K.OWNER_UID] = ownerUid
        }
    }

    suspend fun setLocalSessionFlags(offlineLocal: Boolean, secretSingleUser: Boolean) {
        context.appPrefsStore.edit {
            it[K.IS_OFFLINE_LOCAL_MODE] = offlineLocal
            it[K.IS_SECRET_SINGLE_USER_MODE] = secretSingleUser
        }
    }

    suspend fun saveGoogleIdentity(uid: String, email: String, displayName: String) {
        context.appPrefsStore.edit {
            it[K.SAVED_FIREBASE_UID] = uid
            it[K.SAVED_USER_EMAIL] = email
            it[K.SAVED_USER_DISPLAY_NAME] = displayName
        }
    }

    suspend fun clearFamilySession() {
        context.appPrefsStore.edit {
            it[K.FAMILY_ID] = ""
            it[K.FAMILY_NAME] = ""
            it[K.ROLE] = "OWNER"
            it[K.OWNER_UID] = ""
            it[K.LAST_PULLED] = 0L
            it[K.SYNC_WATERMARKS_JSON] = ""
            it[K.IS_OFFLINE_LOCAL_MODE] = false
            it[K.IS_SECRET_SINGLE_USER_MODE] = false
            it[K.SAVED_FIREBASE_UID] = ""
            it[K.SAVED_USER_EMAIL] = ""
            it[K.SAVED_USER_DISPLAY_NAME] = ""
        }
    }

    class MutablePreferencesBuilder(private val prefs: androidx.datastore.preferences.core.MutablePreferences) {
        fun setFamily(id: String, name: String, role: String, ownerUid: String) {
            prefs[K.FAMILY_ID] = id
            prefs[K.FAMILY_NAME] = name
            prefs[K.ROLE] = role
            prefs[K.OWNER_UID] = ownerUid
        }
    }
}
