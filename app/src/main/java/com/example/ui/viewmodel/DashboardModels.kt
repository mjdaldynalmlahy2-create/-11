package com.example.ui.viewmodel

import com.example.core.ai.AiCustomizationProposal
import com.example.core.common.DateTimeUtils
import com.example.domain.ItemBudgetEvaluation
import java.io.File

/**
 * نماذج الحالة والواجهة الخاصة بلوحة التحكم.
 * استُخرجت من MainViewModel.kt لتقليل حجم الملف مع الحفاظ على نفس الحزمة،
 * لذا لا يحتاج أي مستهلك إلى تعديل الاستيرادات.
 */

enum class PeriodFilter(val arabicLabel: String) {
    ALL("الكل"),
    TODAY("اليوم"),
    WEEK("هذا الأسبوع"),
    MONTH("هذا الشهر")
}

data class DateRangeFilter(
    val startMillis: Long? = null,
    val endMillis: Long? = null
) {
    val isActive: Boolean get() = startMillis != null || endMillis != null

    fun normalized(): DateRangeFilter {
        if (startMillis != null && endMillis != null && startMillis > endMillis) {
            return DateRangeFilter(startMillis = endMillis, endMillis = startMillis)
        }
        return this
    }

    fun toEpochBounds(): Pair<Long, Long> {
        val norm = normalized()
        val start = norm.startMillis?.let { DateTimeUtils.startOfDayMillis(it) } ?: Long.MIN_VALUE
        val end = norm.endMillis?.let { DateTimeUtils.endOfDayMillis(it) } ?: Long.MAX_VALUE
        return start to end
    }

    fun matches(spentAtMillis: Long): Boolean {
        val (start, end) = toEpochBounds()
        return spentAtMillis in start..end
    }

    fun formatLabel(useArabicDigits: Boolean): String {
        val norm = normalized()
        val s = norm.startMillis?.let { DateTimeUtils.formatShortArabicDate(it, useArabicDigits) }
        val e = norm.endMillis?.let { DateTimeUtils.formatShortArabicDate(it, useArabicDigits) }
        return when {
            s != null && e != null && DateTimeUtils.isSameDay(norm.startMillis!!, norm.endMillis!!) -> s
            s != null && e != null -> "من $s إلى $e"
            s != null -> "من $s"
            e != null -> "حتى $e"
            else -> "من - إلى"
        }
    }
}

enum class SortOption(val arabicLabel: String) {
    NEWEST("الأحدث"),
    OLDEST("الأقدم"),
    HIGHEST("الأعلى مبلغاً"),
    LOWEST("الأقل مبلغاً")
}

enum class ExpenseAmountFilter(val arabicLabel: String) {
    ALL("كل المبالغ"),
    HAS_NOTES("بملاحظات"),
    AT_LEAST_5K("٥٬٠٠٠+ ر.ي"),
    AT_LEAST_20K("٢٠٬٠٠٠+ ر.ي")
}

enum class ChartKind(val arabicLabel: String) {
    DONUT("دائري مجوّف"),
    PIE("فطيرة"),
    BAR("أعمدة"),
    LINE("خطي"),
    POLAR("قطبي")
}

sealed interface UiEvent {
    data class Snackbar(val message: String, val undoBatchId: String? = null) : UiEvent
    data class ShareText(val title: String, val text: String) : UiEvent
    data class ShareFile(val file: File, val mimeType: String, val title: String) : UiEvent
}

data class AiChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val summaryBullets: List<String> = emptyList(),
    val aiStudioPrompt: String? = null
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Success(val proposal: AiCustomizationProposal) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class AuthSessionState(
    val initialized: Boolean = false,
    val firebaseUid: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val isSigningIn: Boolean = false,
    val errorMessage: String? = null,
    val isOfflineLocalMode: Boolean = false,
    val isSecretSingleUserMode: Boolean = false
) {
    val isAuthenticated: Boolean get() = !firebaseUid.isNullOrBlank() || isSecretSingleUserMode
}

data class CategoryAggregation(
    val itemKey: String,
    val displayName: String,
    val totalMinor: Long,
    val count: Int,
    val percentOfScope: Double,
    val lastSpentAt: Long,
    val lastPurchaseDays: Int?,
    val isHidden: Boolean,
    val budgetEval: ItemBudgetEvaluation?
)
