package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.FamilyExpensesApp
import com.example.R
import com.example.core.ai.AiCustomizationProposal
import com.example.core.ai.AiResponseMode
import com.example.core.ai.AppCustomizationPatch
import com.example.core.ai.AppCustomizerAiService
import com.example.core.ai.mergeNewButton
import com.example.core.audio.SoundEvent
import com.example.core.audio.SoundManager
import com.example.core.common.AppUserSettings
import com.example.core.common.ArabicTextUtils
import com.example.core.common.AttachmentManager
import com.example.core.common.CustomQuickButton
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.OrientationLock
import com.example.core.common.SoundProfile
import com.example.core.common.SyncMode
import com.example.core.database.ActivityLogEntity
import com.example.core.database.AttachmentEntity
import com.example.core.database.AuditLogEntity
import com.example.core.database.BudgetChangeSource
import com.example.core.database.BudgetHistoryEntity
import com.example.core.database.ErrorLogEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBudgetEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteType
import com.example.core.database.PaymentEntity
import com.example.core.database.ReceivableEntity
import com.example.core.database.ReceivableType
import com.example.core.database.RecurrenceFreq
import com.example.core.database.RecurringTemplateEntity
import com.example.core.network.InviteDoc
import com.example.core.network.MemberDoc
import com.example.core.security.LockoutState
import com.example.core.sync.SyncProgressState
import com.example.data.FamilyExpensesRepository
import com.example.domain.BudgetCalculator
import com.example.domain.BudgetPlanRow
import com.example.domain.CategoryRankItem
import com.example.domain.ConsumptionTracker
import com.example.domain.DiagnosticCheckResult
import com.example.domain.DuplicateDetector
import com.example.domain.DuplicateGroup
import com.example.domain.ImportExportManager
import com.example.domain.ImportPreviewResult
import com.example.domain.ItemBudgetEvaluation
import com.example.domain.MigrationReconciliationReport
import com.example.domain.MonthlyComparisonResult
import com.example.domain.ReportsEngine
import com.example.domain.SharedBudgetPayload
import com.example.domain.SmartCorrectionSuggestion
import com.example.domain.SystemDiagnostics
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

enum class PeriodFilter(val arabicLabel: String) {
    ALL("الكل"),
    TODAY("اليوم"),
    WEEK("هذا الأسبوع"),
    MONTH("هذا الشهر")
}

enum class SortOption(val arabicLabel: String) {
    NEWEST("الأحدث"),
    OLDEST("الأقدم"),
    HIGHEST("الأعلى مبلغاً"),
    LOWEST("الأقل مبلغاً")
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

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val appContext: Context,
    val repo: FamilyExpensesRepository,
    val soundManager: SoundManager? = null
) : ViewModel() {

    private val auth: FirebaseAuth = Firebase.auth

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _authState = MutableStateFlow(AuthSessionState())
    val authState: StateFlow<AuthSessionState> = _authState.asStateFlow()

    private val _splashDone = MutableStateFlow(false)
    val splashDone: StateFlow<Boolean> = _splashDone.asStateFlow()

    private val _appLocked = MutableStateFlow(false)
    val appLocked: StateFlow<Boolean> = _appLocked.asStateFlow()

    private val _showSecurityDialog = MutableStateFlow(false)
    val showSecurityDialog: StateFlow<Boolean> = _showSecurityDialog.asStateFlow()

    private val _showSyncReminderDialog = MutableStateFlow(false)
    val showSyncReminderDialog: StateFlow<Boolean> = _showSyncReminderDialog.asStateFlow()

    private val _showInteractiveIntro = MutableStateFlow(false)
    val showInteractiveIntro: StateFlow<Boolean> = _showInteractiveIntro.asStateFlow()

    private val _showViewerRatingDialog = MutableStateFlow(false)
    val showViewerRatingDialog: StateFlow<Boolean> = _showViewerRatingDialog.asStateFlow()

    private val _incomingBudgetPayload = MutableStateFlow<SharedBudgetPayload?>(null)
    val incomingBudgetPayload: StateFlow<SharedBudgetPayload?> = _incomingBudgetPayload.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _periodFilter = MutableStateFlow(PeriodFilter.ALL)
    val periodFilter: StateFlow<PeriodFilter> = _periodFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.NEWEST)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _selectedCategoryKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedCategoryKeys: StateFlow<Set<String>> = _selectedCategoryKeys.asStateFlow()

    private val _showHiddenCategories = MutableStateFlow(false)
    val showHiddenCategories: StateFlow<Boolean> = _showHiddenCategories.asStateFlow()

    private val _selectedChartKind = MutableStateFlow(ChartKind.DONUT)
    val selectedChartKind: StateFlow<ChartKind> = _selectedChartKind.asStateFlow()

    private val _diagnosticsResults = MutableStateFlow<List<DiagnosticCheckResult>>(emptyList())
    val diagnosticsResults: StateFlow<List<DiagnosticCheckResult>> = _diagnosticsResults.asStateFlow()

    private val _diagnosticsRunning = MutableStateFlow(false)
    val diagnosticsRunning: StateFlow<Boolean> = _diagnosticsRunning.asStateFlow()

    private val _importPreview = MutableStateFlow<ImportPreviewResult?>(null)
    val importPreview: StateFlow<ImportPreviewResult?> = _importPreview.asStateFlow()

    private val _migrationReport = MutableStateFlow<MigrationReconciliationReport?>(null)
    val migrationReport: StateFlow<MigrationReconciliationReport?> = _migrationReport.asStateFlow()

    private val aiService = AppCustomizerAiService()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _pendingAiProposal = MutableStateFlow<AiCustomizationProposal?>(null)
    val pendingAiProposal: StateFlow<AiCustomizationProposal?> = _pendingAiProposal.asStateFlow()

    private val _lastAiUndoSnapshot = MutableStateFlow<AppUserSettings?>(null)
    val lastAiUndoSnapshot: StateFlow<AppUserSettings?> = _lastAiUndoSnapshot.asStateFlow()

    val settings: StateFlow<AppUserSettings> = repo.prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppUserSettings())

    val lockoutState: StateFlow<LockoutState> = repo.securityManager.lockoutFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LockoutState())

    val biometricEnabled: StateFlow<Boolean> = repo.securityManager.biometricEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val appLockEnabled: StateFlow<Boolean> = repo.securityManager.appLockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val flagSecureEnabled: StateFlow<Boolean> = repo.securityManager.flagSecureEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val hasLocalPin: StateFlow<Boolean> = repo.securityManager.hasLocalPinFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val syncProgress: StateFlow<SyncProgressState> = repo.syncEngine.progress
    val pendingSyncCount: StateFlow<Int> = repo.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allActiveExpenses: StateFlow<List<ExpenseEntity>> = repo.activeExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deletedExpenses: StateFlow<List<ExpenseEntity>> = repo.deletedExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conflictExpenses: StateFlow<List<ExpenseEntity>> = repo.conflictExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAttachments: StateFlow<List<AttachmentEntity>> = repo.attachments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgets: StateFlow<List<ItemBudgetEntity>> = repo.budgets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgetHistory: StateFlow<List<BudgetHistoryEntity>> = repo.budgetHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val receivables: StateFlow<List<ReceivableEntity>> = repo.receivables
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repo.payments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = repo.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repo.activityLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val errorLogs: StateFlow<List<ErrorLogEntity>> = repo.errorLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recurringTemplates: StateFlow<List<RecurringTemplateEntity>> = repo.recurringTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ignoredCorrections = repo.ignoredCorrections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live members & invites from Firestore when authenticated with a family
    val familyMembers: StateFlow<List<MemberDoc>> = combine(authState, settings) { a, s -> a.firebaseUid to s.activeFamilyId }
        .distinctUntilChanged()
        .flatMapLatest { (uid, fid) ->
            if (!uid.isNullOrBlank() && fid.isNotBlank()) {
                flow {
                    repo.remote.observeMembers(fid).collect { emit(it) }
                }.let { f ->
                    kotlinx.coroutines.flow.flow {
                        try {
                            f.collect { emit(it) }
                        } catch (_: Exception) {
                            emit(emptyList())
                        }
                    }
                }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val familyInvites: StateFlow<List<InviteDoc>> = combine(authState, settings) { a, s -> a.firebaseUid to s.activeRole }
        .distinctUntilChanged()
        .flatMapLatest { (uid, role) ->
            if (!uid.isNullOrBlank() && role == "OWNER") {
                kotlinx.coroutines.flow.flow {
                    try {
                        repo.remote.observeInvites().collect { emit(it) }
                    } catch (_: Exception) {
                        emit(emptyList())
                    }
                }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // FTS4 search matching ids (>= 2 chars, 300ms debounce)
    private val ftsMatchedIds: StateFlow<Set<String>?> = _searchQuery
        .debounce(300L)
        .distinctUntilChanged()
        .flatMapLatest { q ->
            val trimmed = q.trim()
            if (trimmed.length < 2) {
                flowOf<Set<String>?>(null)
            } else {
                flow<Set<String>?> {
                    val safeTokens = trimmed
                        .replace("\"", "")
                        .replace("*", "")
                        .split(Regex("\\s+"))
                        .filter { it.isNotBlank() }
                    val ftsExpr = safeTokens.joinToString(" ") { "$it*" }
                    val matches = runCatching {
                        if (ftsExpr.isNotBlank()) repo.db.expenseDao().searchFts(ftsExpr).map { it.id }.toSet()
                        else null
                    }.getOrNull()
                    emit(matches)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Available months list sorted newest first
    val availableMonths: StateFlow<List<String>> = allActiveExpenses
        .flatMapLatest { list ->
            flowOf(list.map { DateTimeUtils.yearMonthKey(it.spentAt) }.distinct().sortedDescending())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Scoped by selectedMonths + hidden visibility
    val scopedExpenses: StateFlow<List<ExpenseEntity>> = combine(
        allActiveExpenses,
        settings,
        _showHiddenCategories
    ) { all, s, showHidden ->
        val selectedMonths = s.selectedMonthsSet
        val isViewer = s.activeRole == "VIEWER"
        val hiddenKeys = s.hiddenItemsSet
        all.filter { exp ->
            val monthOk = selectedMonths.isEmpty() || DateTimeUtils.yearMonthKey(exp.spentAt) in selectedMonths
            val hiddenOk = when {
                isViewer -> !exp.hidden && exp.itemKey !in hiddenKeys
                showHidden -> true
                else -> !exp.hidden && exp.itemKey !in hiddenKeys
            }
            monthOk && hiddenOk
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered + searched + sorted list for Expenses screen & Exports
    val filteredExpenses: StateFlow<List<ExpenseEntity>> = combine(
        scopedExpenses,
        _periodFilter,
        _selectedCategoryKeys,
        _searchQuery,
        ftsMatchedIds
    ) { scoped, period, catKeys, query, ftsIds ->
        val now = System.currentTimeMillis()
        val todayKey = DateTimeUtils.dayKey(now)
        val currentYm = DateTimeUtils.yearMonthKey(now)
        val weekStart = now - 6L * 86_400_000L

        val trimmed = query.trim().lowercase()

        scoped.filter { exp ->
            val periodOk = when (period) {
                PeriodFilter.ALL -> true
                PeriodFilter.TODAY -> DateTimeUtils.dayKey(exp.spentAt) == todayKey
                PeriodFilter.WEEK -> exp.spentAt >= weekStart
                PeriodFilter.MONTH -> DateTimeUtils.yearMonthKey(exp.spentAt) == currentYm
            }
            val catOk = catKeys.isEmpty() || exp.itemKey in catKeys
            val searchOk = when {
                trimmed.isEmpty() -> true
                ftsIds != null -> exp.id in ftsIds ||
                    exp.itemName.lowercase().contains(trimmed) ||
                    exp.beneficiary.lowercase().contains(trimmed) ||
                    exp.notes.lowercase().contains(trimmed) ||
                    exp.amountText.contains(trimmed)
                else -> exp.itemName.lowercase().contains(trimmed) ||
                    exp.beneficiary.lowercase().contains(trimmed) ||
                    exp.notes.lowercase().contains(trimmed) ||
                    exp.dateText.lowercase().contains(trimmed) ||
                    exp.amountText.contains(trimmed)
            }
            periodOk && catOk && searchOk
        }
    }.combine(_sortOption) { list, sort ->
        when (sort) {
            SortOption.NEWEST -> list.sortedWith(compareByDescending<ExpenseEntity> { it.spentAt }.thenByDescending { it.createdAt })
            SortOption.OLDEST -> list.sortedWith(compareBy<ExpenseEntity> { it.spentAt }.thenBy { it.createdAt })
            SortOption.HIGHEST -> list.sortedByDescending { it.amountMinor }
            SortOption.LOWEST -> list.sortedBy { it.amountMinor }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryAggregations: StateFlow<List<CategoryAggregation>> = combine(
        scopedExpenses,
        budgets,
        settings
    ) { scoped, budgetList, s ->
        val grandTotal = scoped.sumOf { it.amountMinor }.coerceAtLeast(1L)
        val budgetMap = budgetList.associateBy { it.itemKey }
        val hiddenSet = s.hiddenItemsSet
        val monthsMult = s.selectedMonthsSet.size.coerceAtLeast(1)

        scoped.groupBy { it.itemKey }.map { (key, items) ->
            val latest = items.maxByOrNull { it.spentAt }
            val display = latest?.itemName ?: key
            val total = items.sumOf { it.amountMinor }
            val budget = budgetMap[key]
            val eval = budget?.let {
                BudgetCalculator.evaluate(key, display, total, it.monthlyBudgetMinor, monthsMult)
            }
            CategoryAggregation(
                itemKey = key,
                displayName = display,
                totalMinor = total,
                count = items.size,
                percentOfScope = (total.toDouble() / grandTotal.toDouble()) * 100.0,
                lastSpentAt = latest?.spentAt ?: 0L,
                lastPurchaseDays = latest?.daysSinceLast,
                isHidden = key in hiddenSet || (latest?.hidden == true),
                budgetEval = eval
            )
        }.sortedByDescending { it.totalMinor }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyComparison: StateFlow<MonthlyComparisonResult?> = allActiveExpenses
        .flatMapLatest { flowOf(ReportsEngine.computeMonthlyComparison(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val top10Categories: StateFlow<List<CategoryRankItem>> = scopedExpenses
        .flatMapLatest { flowOf(ReportsEngine.computeTopCategories(it, 10)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chartSlices: StateFlow<List<Pair<String, Long>>> = scopedExpenses
        .flatMapLatest { flowOf(ReportsEngine.buildChartSlices(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgetPlanRows: StateFlow<List<BudgetPlanRow>> = allActiveExpenses
        .flatMapLatest { flowOf(BudgetCalculator.calculateMonthlyPlan(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateGroups: StateFlow<List<DuplicateGroup>> = allActiveExpenses
        .flatMapLatest { flowOf(DuplicateDetector.findDuplicateGroups(it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartCorrections: StateFlow<List<SmartCorrectionSuggestion>> = combine(
        allActiveExpenses,
        ignoredCorrections
    ) { active, ignored ->
        DuplicateDetector.findSmartCorrections(active, ignored.map { it.pairKey }.toSet())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        observeAuthAndStartup()
        observeCloudRealtime()
        observeNotesForSoundAlerts()
    }

    private fun observeAuthAndStartup() {
        viewModelScope.launch {
            val u = auth.currentUser
            var startupError: String? = null
            if (u != null) {
                // Verify the cloud profile before exposing any local workspace. This
                // catches account/family changes made on another device as well.
                val profile = repo.remote.loadOrCreateUserProfile().getOrNull()
                ensureFirebaseWorkspaceScope(u.uid, profile?.familyId)
                if (profile == null) {
                    repo.prefs.clearFamilySession()
                    startupError = "تعذر التحقق من حسابك لدى Firebase. تم إخفاء مساحة العائلة حتى عودة الاتصال وإعادة التحقق."
                } else if (profile.familyId.isNotBlank()) {
                    val family = repo.remote.getFamily(profile.familyId).getOrNull()
                    val member = repo.remote.getMember(profile.familyId, u.uid).getOrNull()
                    when {
                        member?.status == "BLOCKED" -> {
                            repo.ensureLocalWorkspaceScope("firebase:${u.uid}:blocked")
                            repo.prefs.clearFamilySession()
                            startupError = "🚫 تم حظر وصولك لهذه العائلة من قبل المدير"
                        }
                        family != null && ((member?.status == "ACTIVE" && u.uid in family.memberUids) || family.ownerUid == u.uid) -> {
                            val role = when {
                                member != null && member.role.isNotBlank() -> member.role
                                family.ownerUid == u.uid -> "OWNER"
                                profile.role == "EDITOR" || profile.role == "VIEWER" -> profile.role
                                else -> "VIEWER"
                            }
                            repo.prefs.setActiveFamilySession(
                                familyId = profile.familyId,
                                familyName = family.name.ifBlank { "العائلة" },
                                role = role,
                                ownerUid = family.ownerUid.ifBlank { u.uid }
                            )
                        }
                        else -> {
                            repo.prefs.clearFamilySession()
                            startupError = "تعذر التحقق من عضويتك في العائلة. أعد المحاولة عند توفر اتصال الإنترنت."
                        }
                    }
                } else {
                    repo.prefs.clearFamilySession()
                }
                _authState.value = AuthSessionState(
                    initialized = true,
                    firebaseUid = u.uid,
                    email = u.email,
                    displayName = u.displayName,
                    errorMessage = startupError
                )
            } else {
                _authState.value = AuthSessionState(initialized = true)
            }

            // Splash waits 1.4s minimum
            delay(1400L)
            _splashDone.value = true

            val s = repo.prefs.settingsFlow.first()
            if (u != null && s.activeFamilyId.isNotBlank()) {
                if (!s.securityPopupDisabled) {
                    _showSecurityDialog.value = true
                }
                if (s.activeRole == "VIEWER") {
                    repo.prefs.incrementViewerVisits()
                    val updated = repo.prefs.settingsFlow.first()
                    if (updated.viewerVisitCount >= 3 && !updated.viewerHasRated) {
                        _showViewerRatingDialog.value = true
                    }
                } else if (s.lastPulledAtMillis == 0L) {
                    _showSyncReminderDialog.value = true
                }
            }

            // Monthly goal celebration: first open after a completed month where monthly budget was respected
            if (s.monthlyBudgetMinor > 0L) {
                val cal = java.util.Calendar.getInstance().apply {
                    add(java.util.Calendar.MONTH, -1)
                }
                val prevYm = DateTimeUtils.yearMonthKey(cal.timeInMillis)
                if (s.lastGoalCelebratedMonth != prevYm) {
                    val active = repo.activeExpenses.first()
                    val prevExpenses = active.filter { DateTimeUtils.yearMonthKey(it.spentAt) == prevYm }
                    if (prevExpenses.isNotEmpty() && prevExpenses.sumOf { it.amountMinor } <= s.monthlyBudgetMinor) {
                        repo.prefs.setLastGoalCelebratedMonth(prevYm)
                        soundManager?.play(SoundEvent.GOAL_CELEBRATE)
                        emitSnackbar("🎉 تهانينا! لم تتجاوز العائلة الميزانية في ${DateTimeUtils.formatYearMonthLabel(prevYm)}")
                    }
                }
            }
        }
    }

    private fun observeNotesForSoundAlerts() {
        viewModelScope.launch {
            var initialized = false
            var knownNoteReplies = emptyMap<String, String?>()
            repo.notes.collect { list ->
                if (!initialized) {
                    knownNoteReplies = list.associate { it.id to it.adminReply }
                    initialized = true
                    return@collect
                }
                val currentUid = auth.currentUser?.uid
                val myName = settings.value.visitorName
                val hasNewIncomingNote = list.any { n ->
                    n.id !in knownNoteReplies &&
                        (currentUid.isNullOrBlank() || n.authorUid != currentUid) &&
                        (myName.isBlank() || n.authorName != myName)
                }
                val hasNewReply = list.any { n ->
                    val oldReply = knownNoteReplies[n.id]
                    oldReply.isNullOrBlank() && !n.adminReply.isNullOrBlank() &&
                        (myName.isBlank() || n.repliedByName != myName)
                }
                knownNoteReplies = list.associate { it.id to it.adminReply }
                if (hasNewIncomingNote || hasNewReply) {
                    soundManager?.play(SoundEvent.NOTIFY_NOTE)
                }
            }
        }
    }

    private fun observeCloudRealtime() {
        viewModelScope.launch {
            combine(authState, settings) { a, s -> Triple(a.firebaseUid, s.activeFamilyId, s.syncMode) }
                .distinctUntilChanged()
                .collect { (uid, fid, mode) ->
                    if (!uid.isNullOrBlank() && fid.isNotBlank() && mode != SyncMode.OFFLINE_FROZEN) {
                        // Sync initial pull silently
                        repo.syncEngine.runSyncNow(isManual = false)
                        launch {
                            try {
                                repo.remote.observeSettings(fid).collect { remoteSettings ->
                                    if (remoteSettings != null) {
                                        repo.prefs.setBlockViewers(remoteSettings.blockViewers)
                                        repo.prefs.setMonthlyBudgetMinor(remoteSettings.monthlyBudgetMinor)
                                        repo.prefs.setCustomTickerText(remoteSettings.tickerText)
                                        if (remoteSettings.defaultCurrency.isNotBlank()) {
                                            repo.prefs.setDefaultCurrency(remoteSettings.defaultCurrency)
                                        }
                                        if (remoteSettings.reminderTime.isNotBlank()) {
                                            repo.prefs.setReminderTime(remoteSettings.reminderTime)
                                        }
                                        repo.prefs.setHiddenItems(remoteSettings.hiddenItems.toSet())
                                    }
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
        }
    }

    private suspend fun ensureFirebaseWorkspaceScope(uid: String, familyId: String?) {
        if (familyId != null) {
            val suffix = if (familyId.isBlank()) "unassigned" else "family:$familyId"
            repo.ensureLocalWorkspaceScope("firebase:$uid:$suffix")
            return
        }

        // Cloud identity could not be verified. Move away from any family
        // scope even when the UID matches: the account may have been moved or
        // blocked while this device was offline. The old data is archived and
        // restored automatically after a later successful verification.
        repo.ensureLocalWorkspaceScope("firebase:$uid:unverified")
        repo.prefs.clearFamilySession()
    }

    // ---- Google Sign-In via CredentialManager (NO anonymous or password auth) ----

    private fun resolveGoogleServerClientId(activity: Activity): String? {
        // Google Services Gradle plugin creates this resource from the private,
        // project-specific google-services.json file. Resolve it dynamically so
        // source-only builds still compile when that local config is not present.
        val resourceId = activity.resources.getIdentifier(
            "default_web_client_id",
            "string",
            activity.packageName
        )
        if (resourceId == 0) return null
        return activity.getString(resourceId).takeIf { it.isNotBlank() }
    }

    suspend fun attemptAutoSignIn(activity: Activity) {
        if (auth.currentUser != null) return
        val serverClientId = resolveGoogleServerClientId(activity) ?: return
        val cm = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        try {
            val result = cm.getCredential(activity, request)
            val tokenCred = result.credential as? CustomCredential ?: return
            if (tokenCred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(tokenCred.data)
                firebaseAuthWithIdToken(googleCred.idToken, isInteractive = false)
            }
        } catch (_: NoCredentialException) {
        } catch (_: GetCredentialCancellationException) {
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun onGoogleSignInClicked(activity: Activity) {
        viewModelScope.launch {
            val lock = lockoutState.value
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 الحساب مقفل مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
                )
                return@launch
            }
            val serverClientId = resolveGoogleServerClientId(activity)
            if (serverClientId == null) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    errorMessage = "⚠️ إعداد تسجيل Google غير مكتمل. أضف ملف Firebase google-services.json الصحيح ثم أعد البناء."
                )
                return@launch
            }
            _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)
            val cm = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            try {
                val result = cm.getCredential(activity, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                    firebaseAuthWithIdToken(googleCred.idToken, isInteractive = true)
                    repo.securityManager.resetLockout()
                } else {
                    soundManager?.play(SoundEvent.LOGIN_FAIL)
                    _authState.value = _authState.value.copy(isSigningIn = false, errorMessage = "بيانات اعتماد Google غير صالحة")
                }
            } catch (_: GetCredentialCancellationException) {
                _authState.value = _authState.value.copy(isSigningIn = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val nextLock = repo.securityManager.recordFailedAttempt()
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    errorMessage = if (nextLock.isLocked())
                        "🔒 تم قفل الدخول لمدة ${nextLock.remainingMinutes()} دقيقة بعد 3 محاولات"
                    else
                        "تعذر تسجيل الدخول عبر Google: ${e.localizedMessage ?: "حاول مرة أخرى"}"
                )
            }
        }
    }

    private suspend fun firebaseAuthWithIdToken(idToken: String, isInteractive: Boolean) {
        val cred = GoogleAuthProvider.getCredential(idToken, null)
        val res = auth.signInWithCredential(cred).await()
        val user = res.user
        if (user == null) {
            _authState.value = AuthSessionState(
                initialized = true,
                isSigningIn = false,
                errorMessage = "تعذر تأكيد حساب Google. حاول تسجيل الدخول مرة أخرى."
            )
            return
        }

        val profile = repo.remote.loadOrCreateUserProfile().getOrNull()
        ensureFirebaseWorkspaceScope(user.uid, profile?.familyId)
        var loginError: String? = null

        if (profile == null) {
            // Do not display a previously active family when its membership
            // could not be verified against the cloud.
            repo.prefs.clearFamilySession()
            loginError = "تعذر التحقق من ملف حسابك. تحقق من الإنترنت ثم أعد المحاولة."
        } else if (profile.familyId.isBlank()) {
            repo.prefs.clearFamilySession()
        } else {
            val family = repo.remote.getFamily(profile.familyId).getOrNull()
            val member = repo.remote.getMember(profile.familyId, user.uid).getOrNull()
            when {
                member?.status == "BLOCKED" -> {
                    repo.ensureLocalWorkspaceScope("firebase:${user.uid}:blocked")
                    repo.prefs.clearFamilySession()
                    loginError = "🚫 تم حظر وصولك لهذه العائلة من قبل المدير"
                }
                family != null && ((member?.status == "ACTIVE" && user.uid in family.memberUids) || family.ownerUid == user.uid) -> {
                    val role = when {
                        member?.role?.isNotBlank() == true -> member.role
                        family.ownerUid == user.uid -> "OWNER"
                        profile.role == "EDITOR" || profile.role == "VIEWER" -> profile.role
                        else -> "VIEWER"
                    }
                    repo.prefs.setActiveFamilySession(
                        familyId = profile.familyId,
                        familyName = family.name.ifBlank { "العائلة" },
                        role = role,
                        ownerUid = family.ownerUid.ifBlank { user.uid }
                    )
                    val resolvedName = member?.displayName?.takeIf { it.isNotBlank() }
                        ?: profile.displayName.takeIf { it.isNotBlank() }
                        ?: user.displayName
                    if (!resolvedName.isNullOrBlank()) {
                        repo.prefs.setVisitorName(resolvedName)
                    }
                }
                else -> {
                    repo.ensureLocalWorkspaceScope("firebase:${user.uid}:unassigned")
                    repo.prefs.clearFamilySession()
                    loginError = "تعذر التحقق من عضويتك في العائلة. أعد المحاولة أو اطلب دعوة جديدة."
                }
            }
        }

        _authState.value = AuthSessionState(
            initialized = true,
            firebaseUid = user.uid,
            email = user.email,
            displayName = user.displayName,
            isSigningIn = false,
            isOfflineLocalMode = false,
            errorMessage = loginError
        )
        if (loginError != null) return

        if (isInteractive) {
            soundManager?.play(SoundEvent.LOGIN_SUCCESS)
        }
        repo.securityManager.resetLockout()

        val currentSettings = repo.prefs.settingsFlow.first()
        if (currentSettings.activeFamilyId.isNotBlank()) {
            repo.syncEngine.runSyncNow(isManual = false)
            if (!currentSettings.securityPopupDisabled) {
                _showSecurityDialog.value = true
            }
        }
    }
    fun continueOfflineLocalMode(ownerName: String) {
        viewModelScope.launch {
            val u = auth.currentUser
            val uid = u?.uid ?: _authState.value.firebaseUid
            if (uid.isNullOrBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 يجب تسجيل الدخول بحسابك أولاً قبل بدء العمل محلياً"
                )
                return@launch
            }
            val name = ownerName.trim().ifBlank { u?.displayName ?: "المالك (محلي)" }
            val workspaceChange = runCatching {
                repo.ensureLocalWorkspaceScope("firebase:${uid}:offline")
            }
            if (workspaceChange.isFailure) {
                _authState.value = _authState.value.copy(
                    errorMessage = "تعذر تجهيز مساحة العمل المحلية بأمان. ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                )
                return@launch
            }
            repo.prefs.setVisitorName(name)
            repo.prefs.setActiveFamilySession("", "سجل محلي", "OWNER", uid)
            _authState.value = _authState.value.copy(
                isOfflineLocalMode = true,
                displayName = name,
                errorMessage = null
            )
            if (!settings.value.securityPopupDisabled) {
                _showSecurityDialog.value = true
            }
        }
    }

    fun createNewFamily(familyName: String, displayName: String) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)
            val res = repo.remote.createFamily(familyName, displayName)
            res.onSuccess { fam ->
                val uid = auth.currentUser?.uid
                if (uid.isNullOrBlank()) {
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = "تعذر التحقق من الحساب الحالي."
                    )
                    return@onSuccess
                }
                val workspaceChange = runCatching {
                    repo.ensureLocalWorkspaceScope("firebase:${uid}:family:${fam.id}")
                }
                if (workspaceChange.isFailure) {
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = "لم يتم تبديل مساحة العمل لأن أرشفة البيانات السابقة لم تكتمل: ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    )
                    return@onSuccess
                }
                repo.prefs.setActiveFamilySession(fam.id, fam.name, "OWNER", fam.ownerUid)
                repo.prefs.setVisitorName(displayName.ifBlank { fam.name })
                _authState.value = _authState.value.copy(isSigningIn = false, isOfflineLocalMode = false, errorMessage = null)
                soundManager?.play(SoundEvent.LOGIN_SUCCESS)
                if (!settings.value.securityPopupDisabled) {
                    _showSecurityDialog.value = true
                }
                emitSnackbar("✅ تم إنشاء مساحة العائلة بنجاح")
            }.onFailure { err ->
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    errorMessage = "⚠️ تعذر إنشاء العائلة: ${err.localizedMessage ?: "تحقق من اتصال الإنترنت ثم أعد المحاولة"}"
                )
            }
        }
    }

    fun joinFamilyByCode(code: String, visitorName: String) {
        viewModelScope.launch {
            val lock = lockoutState.value
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 تم القفل مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
                )
                return@launch
            }
            val cleanCode = code.trim().uppercase()
            if (cleanCode.length < 4) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(errorMessage = "⚠️ أدخل رمز دعوة صحيح")
                return@launch
            }
            _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)
            val res = repo.remote.joinByInviteCode(cleanCode, visitorName)
            res.onSuccess { member ->
                val workspaceChange = runCatching {
                    repo.ensureLocalWorkspaceScope("firebase:${member.uid}:family:${member.familyId}")
                }
                if (workspaceChange.isFailure) {
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = "تم التحقق من الدعوة، لكن تعذر تبديل مساحة البيانات بأمان. ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    )
                    return@onSuccess
                }
                repo.securityManager.resetLockout()
                val fam = repo.remote.getFamily(member.familyId).getOrNull()
                repo.prefs.setActiveFamilySession(
                    familyId = member.familyId,
                    familyName = fam?.name ?: "العائلة",
                    role = member.role,
                    ownerUid = member.ownerUid
                )
                repo.prefs.setVisitorName(member.displayName)
                repo.recordVisitorActivityLocal(member.uid, member.displayName, member.role)
                _authState.value = _authState.value.copy(isSigningIn = false, isOfflineLocalMode = false, errorMessage = null)
                soundManager?.play(SoundEvent.LOGIN_SUCCESS)
                if (!settings.value.securityPopupDisabled) {
                    _showSecurityDialog.value = true
                }
                repo.syncEngine.runSyncNow(isManual = true)
                emitSnackbar("🎉 تم الانضمام إلى ${fam?.name ?: "العائلة"} بصفة ${if (member.role == "EDITOR") "محرر" else "مشاهد"}")
            }.onFailure { err ->
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val nextLock = repo.securityManager.recordFailedAttempt()
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    errorMessage = if (nextLock.isLocked())
                        "🔒 رمز خطأ 3 مرات — القفل لمدة ${nextLock.remainingMinutes()} دقيقة"
                    else
                        "❌ ${err.localizedMessage ?: "رمز غير صحيح أو منتهي"}"
                )
            }
        }
    }

    fun switchFamilyWorkspace() {
        viewModelScope.launch {
            val uid = auth.currentUser?.uid
            if (uid.isNullOrBlank()) {
                _authState.value = _authState.value.copy(errorMessage = "يجب تسجيل الدخول قبل تبديل مساحة العمل.")
                return@launch
            }
            val switched = runCatching {
                repo.ensureLocalWorkspaceScope("firebase:${uid}:workspace-selection")
            }
            if (switched.isFailure) {
                _authState.value = _authState.value.copy(
                    errorMessage = "تعذر أرشفة بيانات مساحة العمل الحالية؛ لم يتم التبديل. ${switched.exceptionOrNull()?.localizedMessage.orEmpty()}"
                )
                return@launch
            }
            repo.prefs.clearFamilySession()
            _authState.value = _authState.value.copy(
                isOfflineLocalMode = false,
                isSecretSingleUserMode = false,
                errorMessage = null
            )
        }
    }

    fun unlockSecretSingleUserMode(visitorName: String, password: String) {
        viewModelScope.launch {
            val lock = lockoutState.value
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 تم قفل الدخول مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
                )
                return@launch
            }
            val cleanName = visitorName.trim().take(60)
            if (cleanName.isBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "⚠️ أدخل اسم المستخدم للظهور في سجل الزوار"
                )
                return@launch
            }
            if (!repo.securityManager.hasSecretAccessPassword()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔐 لم يتم إعداد الدخول الخاص على هذا الجهاز. سجّل الدخول بحسابك أولاً ثم عيّن كلمة مرور خاصة من الإعدادات."
                )
                return@launch
            }
            if (!repo.securityManager.verifySecretAccessPassword(password)) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val nextLock = repo.securityManager.recordFailedAttempt()
                _authState.value = _authState.value.copy(
                    errorMessage = if (nextLock.isLocked())
                        "🔒 كلمة مرور خاطئة 3 مرات — القفل لمدة ${nextLock.remainingMinutes()} دقيقة"
                    else
                        "❌ كلمة المرور غير صحيحة"
                )
                return@launch
            }
            repo.securityManager.resetLockout()
            val workspaceChange = runCatching {
                repo.ensureLocalWorkspaceScope("device:secret-local")
            }
            if (workspaceChange.isFailure) {
                _authState.value = _authState.value.copy(
                    errorMessage = "تعذر تجهيز مساحة الدخول الخاص بأمان. ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                )
                return@launch
            }
            soundManager?.play(SoundEvent.LOGIN_SUCCESS)
            repo.prefs.setVisitorName(cleanName)
            repo.prefs.setActiveFamilySession("", "سجل محلي (دخول خاص)", "OWNER", "local_secret_owner")
            repo.recordVisitorActivityLocal("local_secret_owner", cleanName, "دخول خاص")
            _authState.value = _authState.value.copy(
                isOfflineLocalMode = true,
                isSecretSingleUserMode = true,
                displayName = cleanName,
                errorMessage = null
            )
            if (!settings.value.securityPopupDisabled) {
                _showSecurityDialog.value = true
            }
            emitSnackbar("🔐 أهلاً بك يا $cleanName")
        }
    }

    fun updateSecretAccessPassword(newPassword: String) {
        val clean = newPassword.trim()
        if (clean.length < 8) {
            emitSnackbar("⚠️ كلمة المرور يجب أن تكون 8 أحرف على الأقل")
            return
        }
        viewModelScope.launch {
            val saved = runCatching { repo.securityManager.setSecretAccessPassword(clean) }.isSuccess
            emitSnackbar(
                if (saved) "✅ تم تحديث كلمة مرور الدخول الخاص"
                else "⚠️ تعذر حفظ كلمة المرور في مخزن Android الآمن؛ لم يتم حفظها"
            )
        }
    }

    fun signOut(activity: Context) {
        viewModelScope.launch {
            val uid = auth.currentUser?.uid
            if (!uid.isNullOrBlank()) {
                val archived = runCatching {
                    repo.ensureLocalWorkspaceScope("firebase:${uid}:signed-out")
                }
                if (archived.isFailure) {
                    _authState.value = _authState.value.copy(
                        errorMessage = "لم يتم تسجيل الخروج حتى لا تبقى بيانات مساحة العمل مكشوفة أو غير محفوظة. ${archived.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    )
                    return@launch
                }
            }
            withContext(NonCancellable) {
                runCatching { CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest()) }
                auth.signOut()
                repo.prefs.clearFamilySession()
            }
            _authState.value = AuthSessionState(initialized = true)
            _appLocked.value = false
        }
    }

    // ---- Security / App Lock ----

    fun onEnterForeground() {
        viewModelScope.launch {
            if (authState.value.isAuthenticated && repo.securityManager.shouldPromptAppLock()) {
                _appLocked.value = true
            }
        }
    }

    fun onEnterBackground() {
        viewModelScope.launch {
            repo.securityManager.recordBackgroundTimestamp()
        }
    }

    fun unlockWithBiometric(activity: FragmentActivity) {
        repo.securityManager.showBiometricPrompt(
            activity = activity,
            onSuccess = {
                soundManager?.play(SoundEvent.BIOMETRIC_OK)
                _appLocked.value = false
            },
            onError = { msg ->
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                emitSnackbar("⚠️ $msg")
            }
        )
    }

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            val lock = lockoutState.value
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                emitSnackbar("🔒 مقفل لمدة ${lock.remainingMinutes()} دقيقة")
                return@launch
            }
            if (repo.securityManager.verifyLocalPin(pin)) {
                repo.securityManager.resetLockout()
                soundManager?.play(SoundEvent.BIOMETRIC_OK)
                _appLocked.value = false
            } else {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val next = repo.securityManager.recordFailedAttempt()
                emitSnackbar(if (next.isLocked()) "🔒 تم القفل لمدة ${next.remainingMinutes()} دقيقة" else "❌ رمز PIN غير صحيح")
            }
        }
    }

    fun verifyActionPinOrBiometric(activity: FragmentActivity?, pin: String?, onVerified: () -> Unit) {
        viewModelScope.launch {
            if (activity != null && repo.securityManager.isBiometricAvailable() && biometricEnabled.value) {
                repo.securityManager.showBiometricPrompt(
                    activity = activity,
                    title = "تأكيد العملية الحساسة",
                    subtitle = "تحقق من هويتك قبل حذف جميع البيانات",
                    onSuccess = {
                        soundManager?.play(SoundEvent.BIOMETRIC_OK)
                        onVerified()
                    },
                    onError = { msg ->
                        soundManager?.play(SoundEvent.LOGIN_FAIL)
                        emitSnackbar("⚠️ $msg")
                    }
                )
                return@launch
            }
            if (!pin.isNullOrBlank()) {
                val hasPin = repo.securityManager.hasLocalPin()
                if (!hasPin || repo.securityManager.verifyLocalPin(pin)) {
                    soundManager?.play(SoundEvent.BIOMETRIC_OK)
                    onVerified()
                } else {
                    soundManager?.play(SoundEvent.LOGIN_FAIL)
                    emitSnackbar("❌ رمز الأمان غير صحيح")
                }
            } else {
                onVerified()
            }
        }
    }

    // ---- Expense CRUD ----

    fun saveExpense(
        editingId: String?,
        itemName: String,
        beneficiary: String,
        amountMinor: Long,
        currency: String,
        fxRate: Double?,
        notes: String,
        spentAtMillis: Long,
        attachmentUris: List<Uri>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = if (editingId == null) {
                repo.addExpense(itemName, beneficiary, amountMinor, "YER", null, notes, spentAtMillis, attachmentUris)
            } else {
                repo.updateExpense(editingId, itemName, beneficiary, amountMinor, "YER", null, notes, spentAtMillis, attachmentUris)
            }
            res.onSuccess {
                soundManager?.play(if (editingId == null) SoundEvent.EXPENSE_ADDED else SoundEvent.EXPENSE_EDITED)
                emitSnackbar(if (editingId == null) "✅ تم إضافة المصروف بنجاح!" else "✅ تم تحديث المصروف بنجاح!")
                onSuccess()
            }.onFailure { err ->
                emitSnackbar("⚠️ ${err.message ?: "تعذر حفظ المصروف"}")
            }
        }
    }

    fun deleteExpenseWithUndo(id: String) {
        viewModelScope.launch {
            val batchId = repo.softDeleteExpenses(listOf(id))
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            _events.trySend(UiEvent.Snackbar("🗑️ تم الحذف! يمكنك التراجع خلال ثوانٍ", undoBatchId = batchId))
        }
    }

    fun deleteBatchWithUndo(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val batchId = repo.softDeleteExpenses(ids)
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            _events.trySend(UiEvent.Snackbar("🗑️ تم نقل ${ids.size} إلى السلة", undoBatchId = batchId))
        }
    }

    fun undoDeleteBatch(batchId: String) {
        viewModelScope.launch {
            val restored = repo.restoreDeleteBatch(batchId)
            soundManager?.play(SoundEvent.UNDO_RESTORE)
            emitSnackbar("↩️ تم استرجاع $restored عملية بنجاح")
        }
    }

    fun restoreExpense(id: String) {
        viewModelScope.launch {
            repo.restoreExpense(id)
            soundManager?.play(SoundEvent.UNDO_RESTORE)
            emitSnackbar("♻️ تم استرجاع المصروف")
        }
    }

    fun purgeExpenseForever(id: String) {
        viewModelScope.launch {
            repo.purgeExpenseForever(id)
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            emitSnackbar("🗑️ تم الحذف النهائي")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repo.emptyTrashForever()
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            emitSnackbar("🧹 تم تفريغ سلة المحذوفات بالكامل")
        }
    }

    fun deleteAllDataConfirmed() {
        viewModelScope.launch {
            repo.deleteAllDataSafely()
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            emitSnackbar("🗑️ تم حذف جميع البيانات بعد إنشاء نسخة احتياطية تلقائية")
        }
    }

    fun cropAttachment(att: AttachmentEntity, l: Float, t: Float, r: Float, b: Float) {
        viewModelScope.launch {
            val updated = withContext(kotlinx.coroutines.Dispatchers.IO) {
                AttachmentManager.cropAndOverwrite(att, l, t, r, b)
            }
            if (updated != null) {
                repo.db.attachmentDao().upsert(updated)
                emitSnackbar("✂️ تم قص الصورة وحفظها")
            }
        }
    }

    fun deleteAttachment(att: AttachmentEntity) {
        viewModelScope.launch {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                File(att.localPath).delete()
                File(att.thumbPath).delete()
                repo.db.attachmentDao().deleteById(att.id)
            }
            emitSnackbar("🗑️ تم حذف المرفق")
        }
    }

    // ---- Filters & Selections ----

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setPeriodFilter(p: PeriodFilter) { _periodFilter.value = p }
    fun setSortOption(s: SortOption) { _sortOption.value = s }
    fun setChartKind(k: ChartKind) { _selectedChartKind.value = k }
    fun toggleShowHidden() { _showHiddenCategories.value = !_showHiddenCategories.value }

    fun toggleCategoryFilter(itemKey: String) {
        val cur = _selectedCategoryKeys.value.toMutableSet()
        if (itemKey in cur) cur.remove(itemKey) else cur.add(itemKey)
        _selectedCategoryKeys.value = cur
    }

    fun clearCategoryFilters() { _selectedCategoryKeys.value = emptySet() }

    fun toggleMonthSelection(ym: String) {
        viewModelScope.launch {
            val cur = settings.value.selectedMonthsSet.toMutableSet()
            if (ym in cur) cur.remove(ym) else cur.add(ym)
            repo.prefs.setSelectedMonths(cur)
        }
    }

    fun clearMonthSelection() {
        viewModelScope.launch { repo.prefs.setSelectedMonths(emptySet()) }
    }

    // ---- Budgets & Plans ----

    fun saveItemBudget(itemKey: String, displayName: String, budgetMinor: Long, source: BudgetChangeSource = BudgetChangeSource.MANUAL_EDIT, note: String = "") {
        viewModelScope.launch {
            repo.setItemBudget(itemKey, displayName, budgetMinor, source, note)
            emitSnackbar("💰 تم تحديث ميزانية $displayName")
        }
    }

    fun shareBudgetPlanLink() {
        val currentBudgets = budgets.value.associate { it.displayName to (it.monthlyBudgetMinor / 100L) }
        if (currentBudgets.isEmpty()) {
            emitSnackbar("⚠️ لا توجد ميزانيات محددة للمشاركة بعد")
            return
        }
        val cal = java.util.Calendar.getInstance()
        val link = BudgetCalculator.encodeShareLink(
            month = cal.get(java.util.Calendar.MONTH) + 1,
            year = cal.get(java.util.Calendar.YEAR),
            budgetsMajor = currentBudgets
        )
        _events.trySend(UiEvent.ShareText("مشاركة خطة الميزانية", "خطة الميزانية الشهرية (افتح الرابط في تطبيق مصاريف العائلة):\n$link"))
    }

    fun handleIncomingDeepLink(uri: Uri?) {
        if (uri == null) return
        val payload = BudgetCalculator.decodeShareLink(uri.toString())
        if (payload != null) {
            _incomingBudgetPayload.value = payload
        }
    }

    fun applySharedBudgetPayload(editedMajor: Map<String, Long>) {
        viewModelScope.launch {
            editedMajor.forEach { (name, major) ->
                val key = ArabicTextUtils.normalizeArabic(name)
                repo.setItemBudget(key, name, major * 100L, BudgetChangeSource.IMPORT, "استيراد خطة مشتركة")
            }
            _incomingBudgetPayload.value = null
            emitSnackbar("✅ تم تطبيق ${editedMajor.size} ميزانية من الرابط المشترك")
        }
    }

    fun dismissIncomingBudget() { _incomingBudgetPayload.value = null }

    // ---- Sync, Cleanup, Receivables, Notes ----

    fun syncNow() {
        viewModelScope.launch {
            soundManager?.play(SoundEvent.SYNC_START)
            val res = repo.syncEngine.runSyncNow(isManual = true)
            res.onSuccess { msg ->
                soundManager?.play(SoundEvent.SYNC_DONE)
                emitSnackbar(msg)
            }.onFailure { err ->
                val msg = err.message ?: "⚠️ تعذر الاتصال بالسحابة"
                if (!msg.contains("المزامنة قيد التشغيل")) {
                    soundManager?.play(SoundEvent.SYNC_ERROR)
                }
                emitSnackbar(msg)
            }
        }
    }

    fun resolveConflict(id: String, keepLocal: Boolean) {
        viewModelScope.launch {
            repo.resolveConflict(id, keepLocal)
            emitSnackbar(if (keepLocal) "✅ تم اعتماد النسخة المحلية" else "✅ تم اعتماد النسخة السحابية")
        }
    }

    fun mergeCategories(oldNames: List<String>, canonical: String) {
        viewModelScope.launch {
            val count = repo.mergeCategoryNames(oldNames, canonical)
            emitSnackbar("✨ تم دمج $count عملية تحت «$canonical»")
        }
    }

    fun ignoreCorrection(suggestion: SmartCorrectionSuggestion) {
        viewModelScope.launch {
            repo.ignoreCorrectionPair(suggestion.pairKey, suggestion.olderOrMinorName, suggestion.targetCanonicalName)
        }
    }

    fun removeDuplicates(group: DuplicateGroup, keepId: String) {
        viewModelScope.launch {
            val deleted = repo.deleteDuplicateCopies(keepId, group.items.map { it.id })
            emitSnackbar("🧹 تم حذف $deleted نسخة مكررة مع إبقاء النسخة المختارة")
        }
    }

    fun addReceivable(person: String, totalMinor: Long, type: ReceivableType, dueMillis: Long?, note: String) {
        viewModelScope.launch {
            repo.addReceivable(person, totalMinor, type, System.currentTimeMillis(), dueMillis, note)
            emitSnackbar("✅ تم حفظ السجل المالي")
        }
    }

    fun recordPayment(rec: ReceivableEntity, amountMinor: Long, note: String, attUri: Uri?, addExpense: Boolean) {
        viewModelScope.launch {
            val newlySettled = repo.recordReceivablePayment(rec, amountMinor, note, attUri, addExpense)
            when {
                newlySettled -> soundManager?.play(SoundEvent.DEBT_SETTLED)
                addExpense -> soundManager?.play(SoundEvent.EXPENSE_ADDED)
                else -> soundManager?.play(SoundEvent.EXPENSE_EDITED)
            }
            emitSnackbar(if (newlySettled) "✅ تم تسجيل الدفعة وسداد الذمة بالكامل" else "💵 تم تسجيل الدفعة بنجاح")
        }
    }

    fun deleteReceivable(id: String) {
        viewModelScope.launch {
            repo.deleteReceivable(id)
            emitSnackbar("🗑️ تم الحذف")
        }
    }

    fun addNote(text: String, type: NoteType = NoteType.GENERAL, relatedExpenseId: String? = null, relatedItemKey: String? = null) {
        viewModelScope.launch {
            repo.addNote(text, type, relatedExpenseId, relatedItemKey)
            emitSnackbar("📝 تم إضافة الملاحظة")
        }
    }

    fun replyNote(note: NoteEntity, reply: String) {
        viewModelScope.launch {
            repo.replyToNote(note, reply)
            emitSnackbar("💬 تم إرسال الرد")
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            repo.deleteNote(id)
            emitSnackbar("🗑️ تم حذف الملاحظة")
        }
    }
    fun deleteAllNotes() {
        viewModelScope.launch {
            repo.deleteAllNotes()
            emitSnackbar("🧹 تم حذف جميع الملاحظات")
        }
    }

    fun addRecurring(itemName: String, ben: String, amountMinor: Long, freq: RecurrenceFreq) {
        viewModelScope.launch {
            repo.addRecurringTemplate(itemName, ben, amountMinor, freq)
            emitSnackbar("🔁 تم حفظ القالب المتكرر")
        }
    }

    fun logRecurringNow(t: RecurringTemplateEntity) {
        viewModelScope.launch {
            repo.recordAndAdvanceRecurringTemplate(t)
                .onSuccess {
                    soundManager?.play(SoundEvent.EXPENSE_ADDED)
                    emitSnackbar("✅ تم تسجيل «${t.itemName}» وتحديث الموعد القادم")
                }
                .onFailure { err -> emitSnackbar("⚠️ ${err.message ?: "تعذر تسجيل المصروف"}") }
        }
    }

    fun toggleRecurring(t: RecurringTemplateEntity) { viewModelScope.launch { repo.toggleRecurring(t) } }
    fun deleteRecurring(id: String) {
        viewModelScope.launch {
            repo.deleteRecurring(id)
            emitSnackbar("🗑️ تم حذف القالب المتكرر")
        }
    }
    // ---- Invites / Members / Viewer Feedback ----

    fun createInvite(role: String, maxUses: Int) {
        viewModelScope.launch {
            val s = settings.value
            if (s.activeFamilyId.isBlank()) {
                emitSnackbar("⚠️ يتطلب اتصالاً بحساب Google وعائلة نشطة")
                return@launch
            }
            repo.remote.createInvite(s.activeFamilyId, s.activeFamilyName, role, maxUses)
                .onSuccess { inv -> emitSnackbar("🔑 رمز الدعوة: ${inv.id}") }
                .onFailure { emitSnackbar("⚠️ تعذر إنشاء الدعوة") }
        }
    }

    fun revokeInvite(code: String) {
        viewModelScope.launch {
            repo.remote.revokeInvite(code).onSuccess { emitSnackbar("🚫 تم إلغاء الدعوة") }
        }
    }

    fun updateMemberRoleStatus(memberUid: String, role: String, status: String) {
        viewModelScope.launch {
            val fid = settings.value.activeFamilyId
            if (fid.isNotBlank()) {
                repo.remote.updateMemberStatusAndRole(fid, memberUid, role, status)
                    .onSuccess { emitSnackbar("✅ تم تحديث صلاحيات العضو") }
            }
        }
    }

    fun submitViewerFeedback(rating: Int, comment: String) {
        viewModelScope.launch {
            val s = settings.value
            repo.prefs.setViewerRated(true)
            _showViewerRatingDialog.value = false
            if (s.activeFamilyId.isNotBlank() && authState.value.firebaseUid != null) {
                repo.remote.submitFeedback(s.activeFamilyId, s.activeOwnerUid, rating, comment)
            }
            emitSnackbar("⭐ شكراً لتقييمك!")
        }
    }

    // ---- Settings & Preferences ----

    fun setTheme(id: String) = viewModelScope.launch { repo.prefs.setTheme(id) }
    fun setDarkMode(dark: Boolean) = viewModelScope.launch { repo.prefs.setDarkMode(dark) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repo.prefs.setDynamicColor(enabled) }
    fun setFontScale(scale: Float) = viewModelScope.launch { repo.prefs.setFontScale(scale) }
    fun setUiZoom(zoom: Float) = viewModelScope.launch { repo.prefs.setUiZoom(zoom) }
    fun setUseArabicDigits(use: Boolean) = viewModelScope.launch { repo.prefs.setUseArabicDigits(use) }
    fun setShowHijriDate(show: Boolean) = viewModelScope.launch { repo.prefs.setShowHijriDate(show) }
    fun setFullscreenMode(full: Boolean) = viewModelScope.launch { repo.prefs.setFullscreenMode(full) }
    fun setOrientationLock(lock: OrientationLock) = viewModelScope.launch { repo.prefs.setOrientationLock(lock) }
    fun setShowTicker(show: Boolean) = viewModelScope.launch { repo.prefs.setShowTicker(show) }
    fun setShowStamp(show: Boolean) = viewModelScope.launch { repo.prefs.setShowFloatingStamp(show) }
    fun setSyncMode(mode: SyncMode) = viewModelScope.launch { repo.prefs.setSyncMode(mode) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setNotificationsEnabled(enabled) }
    fun setVisitorNotifications(enabled: Boolean) = viewModelScope.launch { repo.prefs.setVisitorNotificationsEnabled(enabled) }
    fun setReminderTime(time: String) = viewModelScope.launch {
        val trimmed = time.trim()
        val match = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$").matchEntire(trimmed)
        if (match == null) {
            emitSnackbar("⚠️ صيغة الوقت غير صحيحة (مثال: 22:00)")
            return@launch
        }
        val normalized = "%02d:%02d".format(match.groupValues[1].toInt(), match.groupValues[2].toInt())
        repo.prefs.setReminderTime(normalized)
        repo.syncOwnerFamilySettingsToCloud()
        emitSnackbar("⏰ تم حفظ وقت التذكير ($normalized)")
    }
    fun setSkipReminderToday(skip: Boolean) = viewModelScope.launch { repo.prefs.setSkipReminderToday(skip) }
    fun setDebugMode(enabled: Boolean) = viewModelScope.launch { repo.prefs.setDebugMode(enabled) }
    fun setMonthlyBudgetMajor(major: Long) = viewModelScope.launch {
        repo.prefs.setMonthlyBudgetMinor(major.coerceAtLeast(0L) * 100L)
        repo.syncOwnerFamilySettingsToCloud()
        emitSnackbar("💰 تم حفظ الميزانية الشهرية العامة")
    }
    fun setCustomTicker(text: String) = viewModelScope.launch {
        repo.prefs.setCustomTickerText(text.trim())
        repo.syncOwnerFamilySettingsToCloud()
        emitSnackbar("📢 تم تحديث نص الشريط المتحرك")
    }
    fun setDefaultCurrency(code: String) = viewModelScope.launch {
        repo.prefs.setDefaultCurrency("YER")
        repo.syncOwnerFamilySettingsToCloud()
    }
    fun setBlockViewers(blocked: Boolean) = viewModelScope.launch {
        repo.prefs.setBlockViewers(blocked)
        repo.syncOwnerFamilySettingsToCloud()
        emitSnackbar(if (blocked) "🚫 تم حظر وصول المشاهدين" else "✅ تم السماح بوصول المشاهدين")
    }
    fun toggleHiddenItem(itemKey: String) = viewModelScope.launch { repo.toggleHiddenItem(itemKey) }

    // ---- Sound & Haptics Settings ----
    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setSoundEnabled(enabled) }
    fun setSoundProfile(profile: SoundProfile) = viewModelScope.launch { repo.prefs.setSoundProfile(profile) }
    fun setSoundVolume(vol: Float) = viewModelScope.launch { repo.prefs.setSoundVolume(vol) }
    fun setStartupSoundEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setStartupSoundEnabled(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setHapticsEnabled(enabled) }
    fun setAmbientEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setAmbientEnabled(enabled) }
    fun setAmbientVolume(vol: Float) = viewModelScope.launch { repo.prefs.setAmbientVolume(vol) }
    fun setSmartNightEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setSmartNightEnabled(enabled) }
    fun setNightHours(startHour: Int, endHour: Int) = viewModelScope.launch { repo.prefs.setNightHours(startHour, endHour) }

    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        if (enabled && !repo.securityManager.isBiometricAvailable()) {
            emitSnackbar("⚠️ البصمة أو قفل الشاشة غير مفعّل في إعدادات هذا الجهاز")
            return@launch
        }
        repo.securityManager.setBiometricEnabled(enabled)
        emitSnackbar(if (enabled) "👆 تم تفعيل التحقق بالبصمة" else "تم تعطيل البصمة")
    }
    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch { repo.securityManager.setAppLockEnabled(enabled) }
    fun setFlagSecureEnabled(enabled: Boolean) = viewModelScope.launch { repo.securityManager.setFlagSecureEnabled(enabled) }
    fun saveLocalPin(pin: String) = viewModelScope.launch {
        if (pin.length < 4) {
            emitSnackbar("⚠️ يجب أن يتكون رمز PIN من 4 أرقام على الأقل")
            return@launch
        }
        val saved = runCatching { repo.securityManager.saveLocalPin(pin) }.isSuccess
        emitSnackbar(
            if (saved) "🔐 تم حفظ رمز PIN المحلي بأمان"
            else "⚠️ تعذر حفظ رمز PIN في مخزن Android الآمن؛ لم يتم حفظه"
        )
    }

    fun dismissSecurityDialog(dontShowAgain: Boolean) {
        _showSecurityDialog.value = false
        viewModelScope.launch {
            if (dontShowAgain) repo.prefs.setSecurityPopupDisabled(true)
            val s = repo.prefs.settingsFlow.first()
            if (!s.interactiveIntroDone) _showInteractiveIntro.value = true
        }
    }

    fun openSecurityDialog() { _showSecurityDialog.value = true }
    fun openInteractiveIntro() { _showInteractiveIntro.value = true }
    fun finishInteractiveIntro() {
        _showInteractiveIntro.value = false
        viewModelScope.launch { repo.prefs.setInteractiveIntroDone(true) }
    }
    fun dismissSyncReminder() { _showSyncReminderDialog.value = false }
    fun dismissViewerRating() { _showViewerRatingDialog.value = false }

    // ---- Exports, Imports, Backups, Migration, Diagnostics ----

    fun shareWhatsAppReport() {
        val list = filteredExpenses.value
        if (list.isEmpty()) {
            emitSnackbar("⚠️ لا توجد مصاريف للمشاركة في النطاق الحالي")
            return
        }
        val period = _periodFilter.value.arabicLabel
        val report = ReportsEngine.buildWhatsAppReport(
            expenses = list,
            periodLabel = period,
            selectedMonths = settings.value.selectedMonthsSet,
            useArabicDigits = settings.value.useArabicDigits
        )
        _events.trySend(UiEvent.ShareText("تقرير مصاريف العائلة", report))
    }

    fun exportExcelFileAndShare() {
        val list = filteredExpenses.value
        if (list.isEmpty()) {
            emitSnackbar("⚠️ لا توجد مصاريف للتصدير في النطاق الحالي")
            return
        }
        viewModelScope.launch {
            val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, ImportExportManager.buildExcelFilename())
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                file.outputStream().use { out -> repo.exportXlsxToStream(out, list) }
            }
            _events.trySend(UiEvent.ShareFile(file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "تصدير Excel"))
        }
    }

    fun exportPdfFileAndShare() {
        val list = filteredExpenses.value
        if (list.isEmpty()) {
            emitSnackbar("⚠️ لا توجد مصاريف للتصدير في النطاق الحالي")
            return
        }
        viewModelScope.launch {
            val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "تقرير_مصاريف_${System.currentTimeMillis()}.pdf")
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                file.outputStream().use { out ->
                    repo.exportPdfToStream(out, _periodFilter.value.arabicLabel, list, settings.value.useArabicDigits)
                }
            }
            _events.trySend(UiEvent.ShareFile(file, "application/pdf", "تصدير PDF"))
        }
    }

    fun exportJsonBackupFileAndShare(password: String?) {
        viewModelScope.launch {
            val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "family_expenses_backup_${System.currentTimeMillis()}.json")
            val json = repo.exportFullJsonBackup(password)
            withContext(kotlinx.coroutines.Dispatchers.IO) { file.writeText(json) }
            _events.trySend(UiEvent.ShareFile(file, "application/json", "نسخة احتياطية JSON"))
        }
    }

    fun previewSpreadsheetUri(uri: Uri, fileName: String) {
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    repo.previewSpreadsheetImport(stream, fileName)
                }
            }.onSuccess { preview ->
                _importPreview.value = preview
            }.onFailure { err ->
                emitSnackbar("⚠️ فشل قراءة الملف: ${err.message}")
            }
        }
    }

    fun commitImportPreview(includeDuplicates: Boolean, overwriteConflicts: Boolean) {
        val prev = _importPreview.value ?: return
        viewModelScope.launch {
            val toSave = buildList {
                addAll(prev.uniqueRows.map { it.expense })
                if (includeDuplicates) addAll(prev.duplicateRows.map { it.expense })
                if (overwriteConflicts) addAll(prev.conflictRows.map { it.expense })
            }
            val saved = repo.commitImportRows(toSave)
            _importPreview.value = null
            emitSnackbar("✅ تم استيراد $saved مصروف بنجاح!")
        }
    }

    fun dismissImportPreview() { _importPreview.value = null }

    fun restoreJsonFromUri(uri: Uri, password: String?) {
        viewModelScope.launch {
            runCatching {
                val raw = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("تعذر فتح الملف")
                repo.restoreFromJsonOrLegacy(raw, password)
            }.onSuccess { report ->
                _migrationReport.value = report
                emitSnackbar("✅ تم استعادة ${report.expensesImported} مصروف")
            }.onFailure { err ->
                emitSnackbar("⚠️ ${err.message ?: "تعذر فك الملف أو استعادته"}")
            }
        }
    }

    fun migrateFromLegacyRtdbUrl(url: String) {
        viewModelScope.launch {
            repo.migrateFromLegacyRtdbUrl(url).onSuccess { report ->
                _migrationReport.value = report
                emitSnackbar("✅ اكتمل الترحيل: ${report.expensesImported} مصروف")
            }.onFailure { err ->
                emitSnackbar("⚠️ ${err.message ?: "فشل الترحيل"}")
            }
        }
    }

    fun dismissMigrationReport() { _migrationReport.value = null }

    fun runDiagnostics() {
        if (_diagnosticsRunning.value) return
        viewModelScope.launch {
            _diagnosticsRunning.value = true
            _diagnosticsResults.value = emptyList()
            SystemDiagnostics.runAllChecks(appContext, repo.db).collect { item ->
                _diagnosticsResults.value = _diagnosticsResults.value + item
            }
            _diagnosticsRunning.value = false
        }
    }

    fun clearErrorLogs() { viewModelScope.launch { repo.db.syncAndDiagnosticsDao().clearErrorLogs() } }
    fun clearActivityLogs() { viewModelScope.launch { repo.db.auditAndActivityDao().clearActivityLogs() } }

    fun listAutoBackups(): List<File> {
        val manualOrWipeDir = File(appContext.filesDir, "backups")
        val dailyAutoDir = File(appContext.filesDir, "auto_backups")
        val all = (manualOrWipeDir.listFiles()?.toList().orEmpty() + dailyAutoDir.listFiles()?.toList().orEmpty())
            .filter { it.isFile }
            .sortedByDescending { it.lastModified() }
        return all
    }

    fun shareBackupFile(file: File) {
        if (!file.exists()) {
            emitSnackbar("⚠️ ملف النسخة غير موجود")
            return
        }
        val mime = if (file.name.endsWith(".csv", ignoreCase = true)) "text/csv" else "application/json"
        _events.trySend(UiEvent.ShareFile(file, mime, "مشاركة ${file.name}"))
    }

    // ---- Gemini AI App Customizer ----

    fun sendAiCustomizationPrompt(prompt: String) {
        val currentSettings = settings.value
        if (currentSettings.activeRole == "VIEWER") {
            emitSnackbar("⚠️ المساعد الذكي متاح لمدير العائلة والمحررين فقط")
            return
        }
        val clean = prompt.trim()
        if (clean.isBlank()) {
            emitSnackbar("⚠️ اكتب ما تريد تعديله أو إضافته أولاً")
            return
        }
        if (_aiUiState.value is AiUiState.Loading) return

        val historyPairs = _aiMessages.value.map { (if (it.isUser) "المستخدم" else "المساعد") to it.text }
        _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = true, text = clean)
        _aiUiState.value = AiUiState.Loading
        _pendingAiProposal.value = null

        viewModelScope.launch {
            aiService.requestCustomization(clean, currentSettings, historyPairs)
                .onSuccess { proposal ->
                    _aiUiState.value = AiUiState.Success(proposal)
                    _aiMessages.value = _aiMessages.value + AiChatMessage(
                        isUser = false,
                        text = proposal.replyArabic,
                        summaryBullets = proposal.summaryBullets,
                        aiStudioPrompt = proposal.aiStudioPrompt
                    )
                    if (proposal.mode == AiResponseMode.APP_CUSTOMIZE && proposal.patch != null) {
                        _pendingAiProposal.value = proposal
                    }
                }
                .onFailure { err ->
                    val errMsg = err.localizedMessage ?: "تعذر الاتصال بالذكاء الاصطناعي"
                    _aiUiState.value = AiUiState.Error(errMsg)
                    _aiMessages.value = _aiMessages.value + AiChatMessage(
                        isUser = false,
                        text = "⚠️ $errMsg"
                    )
                }
        }
    }

    fun applyPendingAiProposal() {
        val proposal = _pendingAiProposal.value ?: return
        val patch = proposal.patch ?: return
        viewModelScope.launch {
            val prev = settings.value
            if (prev.activeRole == "VIEWER") return@launch
            _lastAiUndoSnapshot.value = prev
            val isOwnerOrLocal = prev.activeRole == "OWNER" || prev.activeFamilyId.isBlank()
            var skippedCloudField = false

            if (patch.resetAllCustomizations) {
                repo.prefs.setTheme("corporate")
                repo.prefs.setDarkMode(false)
                repo.prefs.setDynamicColor(false)
                repo.prefs.setFontScale(1.0f)
                repo.prefs.setUiZoom(1.0f)
                repo.prefs.setUseArabicDigits(false)
                repo.prefs.setShowHijriDate(false)
                repo.prefs.setFullscreenMode(false)
                repo.prefs.setOrientationLock(OrientationLock.AUTO)
                repo.prefs.setShowTicker(true)
                repo.prefs.setShowFloatingStamp(false)
                repo.prefs.setAiCustomBannerText("")
                repo.prefs.setHiddenDashboardSections(emptySet())
                repo.prefs.setCustomQuickButtons(emptyList())
                if (isOwnerOrLocal) {
                    repo.prefs.setCustomTickerText("")
                }
            }

            patch.themeId?.let { repo.prefs.setTheme(it) }
            patch.darkMode?.let { repo.prefs.setDarkMode(it) }
            patch.useDynamicColor?.let { repo.prefs.setDynamicColor(it) }
            patch.fontScale?.let { repo.prefs.setFontScale(it) }
            patch.uiZoom?.let { repo.prefs.setUiZoom(it) }
            patch.useArabicDigits?.let { repo.prefs.setUseArabicDigits(it) }
            patch.showHijriDate?.let { repo.prefs.setShowHijriDate(it) }
            patch.fullscreenMode?.let { repo.prefs.setFullscreenMode(it) }
            patch.orientationLock?.let { lockName ->
                enumValues<OrientationLock>().firstOrNull { it.name == lockName }?.let {
                    repo.prefs.setOrientationLock(it)
                }
            }
            patch.showTicker?.let { repo.prefs.setShowTicker(it) }
            patch.showFloatingStamp?.let { repo.prefs.setShowFloatingStamp(it) }
            patch.notificationsEnabled?.let { repo.prefs.setNotificationsEnabled(it) }
            patch.aiCustomBannerText?.let { repo.prefs.setAiCustomBannerText(it) }

            if (patch.showDashboardSections.isNotEmpty() || patch.hideDashboardSections.isNotEmpty()) {
                val updatedHidden = prev.hiddenDashboardSectionsSet.toMutableSet()
                updatedHidden.removeAll(patch.showDashboardSections.toSet())
                updatedHidden.addAll(patch.hideDashboardSections)
                repo.prefs.setHiddenDashboardSections(updatedHidden)
            }

            var currentButtons = if (patch.resetAllCustomizations || patch.clearAllQuickButtons) {
                emptyList()
            } else {
                prev.customQuickButtons
            }
            patch.removeQuickButtonLabel?.let { labelToRemove ->
                currentButtons = currentButtons.filterNot {
                    it.label.contains(labelToRemove, ignoreCase = true) ||
                        it.itemName.contains(labelToRemove, ignoreCase = true)
                }
            }
            patch.addQuickButton?.let { spec ->
                currentButtons = CustomQuickButton.mergeNewButton(currentButtons, spec)
            }
            if (patch.clearAllQuickButtons || patch.removeQuickButtonLabel != null || patch.addQuickButton != null) {
                repo.prefs.setCustomQuickButtons(currentButtons)
            }

            var shouldSyncCloud = false
            patch.customTickerText?.let { text ->
                if (isOwnerOrLocal) {
                    repo.prefs.setCustomTickerText(text.trim())
                    shouldSyncCloud = true
                } else skippedCloudField = true
            }
            patch.defaultCurrency?.let { code ->
                if (isOwnerOrLocal) {
                    repo.prefs.setDefaultCurrency(code)
                    shouldSyncCloud = true
                } else skippedCloudField = true
            }
            patch.monthlyBudgetMajor?.let { major ->
                if (isOwnerOrLocal) {
                    repo.prefs.setMonthlyBudgetMinor(MoneyUtils.toMinorUnits(major))
                    shouldSyncCloud = true
                } else skippedCloudField = true
            }
            patch.reminderTime?.let { rt ->
                if (isOwnerOrLocal) {
                    repo.prefs.setReminderTime(rt.trim())
                    shouldSyncCloud = true
                } else skippedCloudField = true
            }

            if (shouldSyncCloud) {
                repo.syncOwnerFamilySettingsToCloud()
            }

            _pendingAiProposal.value = null
            emitSnackbar(
                if (skippedCloudField) "✅ تم تطبيق تعديلات الواجهة (إعدادات العائلة السحابية محصورة بالمدير)"
                else "✅ تم تطبيق تعديلات التطبيق بنجاح"
            )
        }
    }

    fun dismissPendingAiProposal() {
        _pendingAiProposal.value = null
    }

    fun undoLastAiCustomization() {
        val snap = _lastAiUndoSnapshot.value ?: return
        viewModelScope.launch {
            repo.prefs.restoreCustomizationSnapshot(snap)
            if (snap.activeRole == "OWNER" || snap.activeFamilyId.isBlank()) {
                repo.syncOwnerFamilySettingsToCloud()
            }
            _lastAiUndoSnapshot.value = null
            emitSnackbar("↩️ تم التراجع عن آخر تعديل بالذكاء الاصطناعي")
        }
    }

    fun clearAiConversation() {
        _aiMessages.value = emptyList()
        _pendingAiProposal.value = null
        _aiUiState.value = AiUiState.Idle
    }

    fun triggerCustomQuickButton(
        button: CustomQuickButton,
        onRequireManualEntry: (CustomQuickButton) -> Unit
    ) {
        if (settings.value.activeRole == "VIEWER") return
        if (button.amountMajor <= 0.0) {
            onRequireManualEntry(button)
            return
        }
        viewModelScope.launch {
            val minor = MoneyUtils.toMinorUnits(button.amountMajor)
            repo.addExpense(
                itemName = button.itemName,
                beneficiary = button.beneficiary,
                amountMinor = minor,
                currency = "YER",
                fxRate = null,
                notes = "اختصار ذكي: ${button.label}",
                spentAtMillis = System.currentTimeMillis(),
                attachmentUris = emptyList()
            ).onSuccess {
                soundManager?.play(SoundEvent.EXPENSE_ADDED)
                emitSnackbar("⚡ تم تسجيل ${button.label} (${MoneyUtils.formatAmount(it.amountMinor, settings.value.useArabicDigits)})")
            }.onFailure { err ->
                emitSnackbar("⚠️ ${err.localizedMessage ?: "تعذر تسجيل الاختصار"}")
            }
        }
    }

    fun removeCustomQuickButton(buttonId: String) {
        viewModelScope.launch {
            val updated = settings.value.customQuickButtons.filterNot { it.id == buttonId }
            repo.prefs.setCustomQuickButtons(updated)
            emitSnackbar("🗑️ تم حذف الزر المخصص")
        }
    }

    fun emitSnackbar(msg: String) {
        _events.trySend(UiEvent.Snackbar(msg))
    }

    class Factory(private val app: FamilyExpensesApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(app.applicationContext, app.repository, app.soundManager) as T
        }
    }
}
