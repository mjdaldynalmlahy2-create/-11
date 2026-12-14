package com.example.core.ai

import android.util.Log
import com.example.core.common.AppUserSettings
import com.example.core.common.CustomQuickButton
import com.example.ui.theme.AppThemes
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AppCustomizerAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AiResponseMode {
    APP_CUSTOMIZE,
    CODE_FEATURE_PROMPT,
    INFO_ANSWER
}

data class QuickButtonSpec(
    val label: String,
    val emoji: String,
    val itemName: String,
    val beneficiary: String,
    val amountMajor: Double,
    val currency: String
)

data class AppCustomizationPatch(
    val themeId: String? = null,
    val darkMode: Boolean? = null,
    val useDynamicColor: Boolean? = null,
    val fontScale: Float? = null,
    val uiZoom: Float? = null,
    val useArabicDigits: Boolean? = null,
    val showHijriDate: Boolean? = null,
    val fullscreenMode: Boolean? = null,
    val orientationLock: String? = null,
    val showTicker: Boolean? = null,
    val customTickerText: String? = null,
    val showFloatingStamp: Boolean? = null,
    val defaultCurrency: String? = null,
    val monthlyBudgetMajor: Double? = null,
    val reminderTime: String? = null,
    val notificationsEnabled: Boolean? = null,
    val aiCustomBannerText: String? = null,
    val showDashboardSections: List<String> = emptyList(),
    val hideDashboardSections: List<String> = emptyList(),
    val addQuickButton: QuickButtonSpec? = null,
    val removeQuickButtonLabel: String? = null,
    val clearAllQuickButtons: Boolean = false,
    val resetAllCustomizations: Boolean = false
) {
    fun hasAnyChange(): Boolean =
        themeId != null ||
            darkMode != null ||
            useDynamicColor != null ||
            fontScale != null ||
            uiZoom != null ||
            useArabicDigits != null ||
            showHijriDate != null ||
            fullscreenMode != null ||
            orientationLock != null ||
            showTicker != null ||
            customTickerText != null ||
            showFloatingStamp != null ||
            defaultCurrency != null ||
            monthlyBudgetMajor != null ||
            reminderTime != null ||
            notificationsEnabled != null ||
            aiCustomBannerText != null ||
            showDashboardSections.isNotEmpty() ||
            hideDashboardSections.isNotEmpty() ||
            addQuickButton != null ||
            !removeQuickButtonLabel.isNullOrBlank() ||
            clearAllQuickButtons ||
            resetAllCustomizations
}

data class AiCustomizationProposal(
    val mode: AiResponseMode,
    val replyArabic: String,
    val summaryBullets: List<String>,
    val aiStudioPrompt: String?,
    val patch: AppCustomizationPatch?
)

class AppCustomizerAiService {

    private val quickButtonSchema = Schema.obj(
        properties = mapOf(
            "label" to Schema.string(description = "Short Arabic label shown on the home quick button"),
            "emoji" to Schema.string(description = "Single relevant emoji icon, e.g. ☕ or ⛽ or 🛒"),
            "itemName" to Schema.string(description = "Expense item name recorded when button is tapped"),
            "beneficiary" to Schema.string(description = "Default beneficiary, e.g. المنزل"),
            "amountMajor" to Schema.double(description = "Fixed amount in major units or 0 if user enters it on tap"),
            "currency" to Schema.enumeration(
                values = listOf("YER", "SAR", "USD", "AED"),
                description = "Currency code for the quick button"
            )
        ),
        optionalProperties = listOf("emoji", "beneficiary", "amountMajor", "currency")
    )

    private val patchSchema = Schema.obj(
        properties = mapOf(
            "themeId" to Schema.enumeration(
                values = AppThemes.all.map { it.id },
                description = "App theme identifier",
                nullable = true
            ),
            "darkMode" to Schema.boolean(description = "Enable dark theme", nullable = true),
            "useDynamicColor" to Schema.boolean(description = "Enable Material You dynamic color", nullable = true),
            "fontScale" to Schema.double(description = "Font scale between 0.85 and 1.45", nullable = true),
            "uiZoom" to Schema.double(description = "UI zoom scale between 0.8 and 1.25", nullable = true),
            "useArabicDigits" to Schema.boolean(description = "Use Eastern Arabic digits", nullable = true),
            "showHijriDate" to Schema.boolean(description = "Show Hijri date alongside Gregorian", nullable = true),
            "fullscreenMode" to Schema.boolean(description = "Hide system bars for fullscreen", nullable = true),
            "orientationLock" to Schema.enumeration(
                values = listOf("AUTO", "PORTRAIT", "LANDSCAPE"),
                description = "Screen orientation lock",
                nullable = true
            ),
            "showTicker" to Schema.boolean(description = "Show bottom marquee ticker", nullable = true),
            "customTickerText" to Schema.string(description = "Custom ticker text, empty string restores default", nullable = true),
            "showFloatingStamp" to Schema.boolean(description = "Show floating copyright stamp", nullable = true),
            "defaultCurrency" to Schema.enumeration(
                values = listOf("YER", "SAR", "USD", "AED"),
                description = "Default currency code",
                nullable = true
            ),
            "monthlyBudgetMajor" to Schema.double(description = "Overall monthly budget in YER, 0 disables it", nullable = true),
            "reminderTime" to Schema.string(description = "Daily reminder time in HH:mm 24h format", nullable = true),
            "notificationsEnabled" to Schema.boolean(description = "Enable daily reminder notifications", nullable = true),
            "aiCustomBannerText" to Schema.string(description = "Custom pinned banner message on Home screen, empty string clears it", nullable = true),
            "showDashboardSections" to Schema.array(
                items = Schema.enumeration(
                    values = listOf("month_chips", "budget_ring", "stats_grid", "top_category", "donut_chart", "latest_expenses")
                ),
                description = "Dashboard section keys to make visible",
                nullable = true
            ),
            "hideDashboardSections" to Schema.array(
                items = Schema.enumeration(
                    values = listOf("month_chips", "budget_ring", "stats_grid", "top_category", "donut_chart", "latest_expenses")
                ),
                description = "Dashboard section keys to hide",
                nullable = true
            ),
            "addQuickButton" to quickButtonSchema,
            "removeQuickButtonLabel" to Schema.string(description = "Label of an existing quick button to remove", nullable = true),
            "clearAllQuickButtons" to Schema.boolean(description = "Remove all custom quick buttons", nullable = true),
            "resetAllCustomizations" to Schema.boolean(description = "Reset UI customizations back to defaults", nullable = true)
        ),
        optionalProperties = listOf(
            "themeId", "darkMode", "useDynamicColor", "fontScale", "uiZoom",
            "useArabicDigits", "showHijriDate", "fullscreenMode", "orientationLock",
            "showTicker", "customTickerText", "showFloatingStamp", "defaultCurrency",
            "monthlyBudgetMajor", "reminderTime", "notificationsEnabled",
            "aiCustomBannerText", "showDashboardSections", "hideDashboardSections",
            "addQuickButton", "removeQuickButtonLabel", "clearAllQuickButtons", "resetAllCustomizations"
        ),
        nullable = true
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "mode" to Schema.enumeration(
                values = listOf("APP_CUSTOMIZE", "CODE_FEATURE_PROMPT", "INFO_ANSWER"),
                description = "APP_CUSTOMIZE when modifying app appearance/sections/quick buttons/settings; CODE_FEATURE_PROMPT when requesting new compiled screens/code features not possible at runtime; INFO_ANSWER for questions."
            ),
            "replyArabic" to Schema.string(
                description = "Clear, helpful Arabic answer explaining the proposed app customization or explaining honestly if the request needs a code rebuild in AI Studio."
            ),
            "summaryBullets" to Schema.array(
                items = Schema.string(),
                description = "Short Arabic summary lines of what will change in the app."
            ),
            "aiStudioPrompt" to Schema.string(
                description = "When mode is CODE_FEATURE_PROMPT, provide a crisp copy-paste Arabic modification prompt tailored for AI Studio Build; otherwise null.",
                nullable = true
            ),
            "patch" to patchSchema
        ),
        optionalProperties = listOf("aiStudioPrompt", "patch")
    )

    private val sharedSystemInstruction by lazy {
        content {
            text(
                """
                أنت "المساعد الذكي الشامل لتطبيق مصاريف العائلة" (Gemini داخل التطبيق).
                تتعامل بكفاءة عالية مع كل ما يطلبه المستخدم:
                1) INFO_ANSWER (المحادثة العامة، التحليل المالي، وشؤون العائلة والبيانات):
                   - أجب على أي سؤال أو حوار عام أو استفسار مالي بأسلوب ودي وذكي وعملي باللغة العربية.
                   - استخدم ملخص البيانات الحية المرفق (إجمالي المصاريف، مصاريف الشهر، أعلى البنود والأصناف، الميزانيات، الديون والمستحقات، والملاحظات) لتقديم أرقام دقيقة وتوصيات توفير واقعية ومخصصة للعائلة.
                   - يمكنك أيضاً مساعدة المستخدم في صياغة رسائل أو خطط شهرية أو تقسيم ميزانيات أو الإجابة عن أي استفسار خارجي عام.

                2) APP_CUSTOMIZE (التعديل والإضافة الحية داخل التطبيق):
                   عندما يطلب المستخدم تعديل التطبيق أو مظهره أو أقسامه، املأ الحقول المطلوبة في `patch`:
                   - المظهر والألوان: themeId من القائمة (corporate احترافي, neon نيون, nature طبيعي, gold ذهبي, modern عصري, night ليلي, nature-calm طبيعي هادئ, ocean محيطي, royal ملكي, luxury فخامة)، darkMode، useDynamicColor.
                   - الخط والحجم والأرقام والتاريخ: fontScale (0.85 إلى 1.45)، uiZoom (0.8 إلى 1.25)، useArabicDigits، showHijriDate، fullscreenMode، orientationLock (AUTO/PORTRAIT/LANDSCAPE).
                   - الشريط المتحرك والختم واللافتة: showTicker، customTickerText، showFloatingStamp، aiCustomBannerText.
                   - العملة والميزانية والتذكير: defaultCurrency (YER/SAR/USD/AED)، monthlyBudgetMajor، reminderTime (HH:mm)، notificationsEnabled.
                   - أقسام الرئيسية (showDashboardSections / hideDashboardSections): month_chips, budget_ring, stats_grid, top_category, donut_chart, latest_expenses.
                   - اختصارات سريعة: addQuickButton, removeQuickButtonLabel, clearAllQuickButtons, resetAllCustomizations.

                3) CODE_FEATURE_PROMPT (ميزات برمجية جديدة تتطلب بناءً جديداً):
                   إذا طلب المستخدم إضافة ميزة برمجية جذرية تتطلب كوداً جديداً (مثل شاشة جديدة كلياً أو مكتبة أو ربط API جديد):
                   - اختر mode = "CODE_FEATURE_PROMPT".
                   - اشرح بوضوح في replyArabic، واكتب في aiStudioPrompt أمراً جاهزاً دقيقاً باللغة العربية للنسخ إلى AI Studio.

                قواعد مهمة:
                - إذا كان الطلب سؤالاً أو تحليلاً أو محادثة عامة لا تطلب تعديلاً على إعدادات الواجهة، اختر mode = "INFO_ANSWER" واجعل patch = null.
                - عند تعديل الواجهة (APP_CUSTOMIZE)، املأ فقط الحقول المطلوبة في `patch` واترك الباقي null.
                - إذا كان المستخدم بصفة EDITOR في عائلة سحابية وطلب تغيير إعدادات العائلة السحابية (الميزانية العامة/الشريط السحابي/العملة السحابية/وقت التذكير)، نبّهه بلطف أن تلك الإعدادات محصورة بمدير العائلة.
                - اكتب دائماً بلغة عربية واضحة، غنية بالفائدة، ومرتبة بنقاط مختصرة عند اللزوم.
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@AppCustomizerAiService.responseSchema
                temperature = 0.25f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun generateStreamedJson(prompt: String): String {
        val streamBlock: suspend (GenerativeModel) -> String = { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                }
            }
            accumulated.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { streamBlock(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { streamBlock(fallbackModel) }
    }

    suspend fun requestCustomization(
        userMessage: String,
        settings: AppUserSettings,
        conversationHistory: List<Pair<String, String>>,
        workspaceSummary: String = ""
    ): Result<AiCustomizationProposal> {
        val cleanInput = userMessage.trim()
        if (cleanInput.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى كتابة طلبك أو سؤالك أولاً"))
        }

        val currentContext = buildString {
            appendLine("الحالة الحالية للتطبيق:")
            appendLine("- الدور: ${settings.activeRole} | سحابي: ${settings.activeFamilyId.isNotBlank()}")
            appendLine("- السمة: ${settings.themeId} | الوضع الليلي: ${settings.darkMode} | ألوان النظام: ${settings.useDynamicColor}")
            appendLine("- حجم الخط: ${settings.fontScale} | التكبير: ${settings.uiZoom} | أرقام عربية: ${settings.useArabicDigits} | تاريخ هجري: ${settings.showHijriDate}")
            appendLine("- ملء الشاشة: ${settings.fullscreenMode} | الاتجاه: ${settings.orientationLock.name}")
            appendLine("- الشريط المتحرك ظاهر: ${settings.showTicker} | نص مخصص: '${settings.customTickerText}'")
            appendLine("- العملة الافتراضية: ${settings.defaultCurrency} | الميزانية الشهرية (YER): ${settings.monthlyBudgetMinor / 100.0}")
            appendLine("- التذكير: ${settings.reminderTime} (${settings.notificationsEnabled})")
            appendLine("- لافتة الرئيسية المخصصة: '${settings.aiCustomBannerText}'")
            appendLine("- الأقسام المخفية في الرئيسية: ${settings.hiddenDashboardSectionsSet.joinToString(", ").ifBlank { "لا يوجد" }}")
            appendLine("- الأزرار المخصصة الحالية: ${settings.customQuickButtons.joinToString(", ") { "${it.emoji} ${it.label} (${it.amountMajor} ${it.currency})" }.ifBlank { "لا يوجد" }}")
            if (workspaceSummary.isNotBlank()) {
                appendLine("\nملخص البيانات المالية الحالية للعائلة:")
                appendLine(workspaceSummary)
            }
            if (conversationHistory.isNotEmpty()) {
                appendLine("\nسياق آخر الرسائل:")
                conversationHistory.takeLast(8).forEach { (role, msg) ->
                    appendLine("$role: ${msg.take(320)}")
                }
            }
            appendLine("\nطلب/سؤال المستخدم الجديد: $cleanInput")
        }

        return try {
            val rawJson = generateStreamedJson(currentContext).trim()
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع الذكاء الاصطناعي استجابة صالحة. حاول مرة أخرى."))
            }
            Result.success(parseProposal(rawJson))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini AI request timed out", e)
            Result.failure(Exception("انتهت مهلة الاتصال بالذكاء الاصطناعي (60 ثانية). تحقق من الإنترنت وحاول مجدداً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini AI request failed", e)
            val msg = e.localizedMessage.orEmpty()
            val friendly = when {
                msg.contains("403") || msg.contains("AppCheck", ignoreCase = true) || msg.contains("app check", ignoreCase = true) ->
                    "تعذر التحقق الأمني من التطبيق (App Check). تأكد من تشغيل التطبيق بالنسخة المفعّلة والاتصال بالإنترنت."
                msg.contains("Unable to resolve host", ignoreCase = true) || msg.contains("network", ignoreCase = true) ->
                    "لا يوجد اتصال مستقر بالإنترنت للتواصل مع الذكاء الاصطناعي."
                else -> "تعذر تنفيذ طلب الذكاء الاصطناعي: ${msg.ifBlank { "خطأ غير متوقع" }}"
            }
            Result.failure(Exception(friendly))
        }
    }

    private fun parseProposal(rawJson: String): AiCustomizationProposal {
        val json = JSONObject(rawJson)
        val modeStr = json.optString("mode", "INFO_ANSWER")
        val mode = enumValues<AiResponseMode>().firstOrNull { it.name == modeStr } ?: AiResponseMode.INFO_ANSWER
        val reply = json.optString("replyArabic").ifBlank { "تم تحليل طلبك." }

        val bulletsArr = json.optJSONArray("summaryBullets")
        val bullets = buildList {
            if (bulletsArr != null) {
                for (i in 0 until bulletsArr.length()) {
                    val item = bulletsArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }

        val studioPrompt = if (json.has("aiStudioPrompt") && !json.isNull("aiStudioPrompt")) {
            json.optString("aiStudioPrompt").trim().takeIf { it.isNotBlank() }
        } else null

        val patchObj = if (json.has("patch") && !json.isNull("patch")) json.optJSONObject("patch") else null
        val patch = patchObj?.let { parsePatch(it) }?.takeIf { it.hasAnyChange() }

        return AiCustomizationProposal(
            mode = if (patch != null && mode == AiResponseMode.INFO_ANSWER) AiResponseMode.APP_CUSTOMIZE else mode,
            replyArabic = reply,
            summaryBullets = bullets,
            aiStudioPrompt = studioPrompt,
            patch = patch
        )
    }

    private fun parsePatch(o: JSONObject): AppCustomizationPatch {
        fun optStr(key: String): String? =
            if (o.has(key) && !o.isNull(key)) o.optString(key) else null

        fun optBool(key: String): Boolean? =
            if (o.has(key) && !o.isNull(key)) o.optBoolean(key) else null

        fun optDoubleOrNull(key: String): Double? =
            if (o.has(key) && !o.isNull(key)) o.optDouble(key).takeIf { !it.isNaN() } else null

        fun optStringList(key: String): List<String> {
            val arr = if (o.has(key) && !o.isNull(key)) o.optJSONArray(key) else null
            return buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotBlank()) add(v)
                    }
                }
            }
        }

        val btnObj = if (o.has("addQuickButton") && !o.isNull("addQuickButton")) o.optJSONObject("addQuickButton") else null
        val addBtn = btnObj?.let { b ->
            val label = b.optString("label").trim()
            val itemName = b.optString("itemName").trim().ifBlank { label }
            if (label.isNotBlank()) {
                QuickButtonSpec(
                    label = label.take(28),
                    emoji = b.optString("emoji").ifBlank { "⚡" },
                    itemName = itemName.take(40),
                    beneficiary = b.optString("beneficiary").ifBlank { "المنزل" }.take(30),
                    amountMajor = b.optDouble("amountMajor", 0.0).let { if (it.isNaN()) 0.0 else it.coerceAtLeast(0.0) },
                    currency = b.optString("currency").ifBlank { "YER" }
                )
            } else null
        }

        return AppCustomizationPatch(
            themeId = optStr("themeId")?.takeIf { id -> AppThemes.all.any { it.id == id } },
            darkMode = optBool("darkMode"),
            useDynamicColor = optBool("useDynamicColor"),
            fontScale = optDoubleOrNull("fontScale")?.toFloat()?.coerceIn(0.8f, 1.5f),
            uiZoom = optDoubleOrNull("uiZoom")?.toFloat()?.coerceIn(0.5f, 2.0f),
            useArabicDigits = optBool("useArabicDigits"),
            showHijriDate = optBool("showHijriDate"),
            fullscreenMode = optBool("fullscreenMode"),
            orientationLock = optStr("orientationLock"),
            showTicker = optBool("showTicker"),
            customTickerText = optStr("customTickerText"),
            showFloatingStamp = optBool("showFloatingStamp"),
            defaultCurrency = optStr("defaultCurrency")?.takeIf { it in listOf("YER", "SAR", "USD", "AED") },
            monthlyBudgetMajor = optDoubleOrNull("monthlyBudgetMajor")?.coerceAtLeast(0.0),
            reminderTime = optStr("reminderTime")?.takeIf { Regex("""^\d{2}:\d{2}$""").matches(it.trim()) },
            notificationsEnabled = optBool("notificationsEnabled"),
            aiCustomBannerText = optStr("aiCustomBannerText"),
            showDashboardSections = optStringList("showDashboardSections"),
            hideDashboardSections = optStringList("hideDashboardSections"),
            addQuickButton = addBtn,
            removeQuickButtonLabel = optStr("removeQuickButtonLabel")?.trim()?.takeIf { it.isNotBlank() },
            clearAllQuickButtons = o.optBoolean("clearAllQuickButtons", false),
            resetAllCustomizations = o.optBoolean("resetAllCustomizations", false)
        )
    }
}

fun CustomQuickButton.Companion.mergeNewButton(
    existing: List<CustomQuickButton>,
    spec: QuickButtonSpec
): List<CustomQuickButton> {
    val filtered = existing.filterNot { it.label.equals(spec.label, ignoreCase = true) }
    val newBtn = CustomQuickButton(
        label = spec.label,
        emoji = spec.emoji,
        itemName = spec.itemName,
        beneficiary = spec.beneficiary,
        amountMajor = spec.amountMajor,
        currency = spec.currency
    )
    return (listOf(newBtn) + filtered).take(8)
}
