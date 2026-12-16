package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.SystemClock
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
import com.example.BuildConfig
import com.example.FamilyExpensesApp
import com.example.MainActivity
import com.example.R
import com.example.core.ai.AiConversationSession
import com.example.core.ai.AiConversationStore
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
import com.example.core.common.CategoryIconMapper
import com.example.core.common.CustomQuickButton
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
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
import com.example.core.database.FeedbackEntity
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
import com.example.core.security.findFragmentActivity
import com.example.core.sync.DailyNotificationContent
import com.example.core.sync.NotificationChannels
import com.example.core.sync.SyncProgressState
import com.example.core.update.AppUpdateInfo
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateSecurity
import com.example.core.update.AppUpdateState
import com.example.core.update.UpdateCheckResult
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
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

// النماذج (PeriodFilter, DateRangeFilter, SortOption, UiEvent, AiUiState, ... ) انتقلت إلى
// DashboardModels.kt بنفس الحزمة com.example.ui.viewmodel — لا حاجة لأي تعديل في المستهلكين.

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val appContext: Context,
    val repo: FamilyExpensesRepository,
    val soundManager: SoundManager? = null
) : ViewModel() {

    private val authOrNull: FirebaseAuth?
        get() = if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            runCatching { Firebase.auth }.getOrNull()
        } else {
            null
        }

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _authState = MutableStateFlow(AuthSessionState())
    val authState: StateFlow<AuthSessionState> = _authState.asStateFlow()

    private val _splashDone = MutableStateFlow(false)
    val splashDone: StateFlow<Boolean> = _splashDone.asStateFlow()

    private val _appLocked = MutableStateFlow(false)
    val appLocked: StateFlow<Boolean> = _appLocked.asStateFlow()

    private val _lockErrorMessage = MutableStateFlow<String?>(null)
    val lockErrorMessage: StateFlow<String?> = _lockErrorMessage.asStateFlow()

    private var isBiometricPromptActive = false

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

    private val _dateRangeFilter = MutableStateFlow(DateRangeFilter())
    val dateRangeFilter: StateFlow<DateRangeFilter> = _dateRangeFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.NEWEST)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _selectedCategoryKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedCategoryKeys: StateFlow<Set<String>> = _selectedCategoryKeys.asStateFlow()

    private val _selectedBeneficiary = MutableStateFlow<String?>(null)
    val selectedBeneficiary: StateFlow<String?> = _selectedBeneficiary.asStateFlow()

    private val _amountFilter = MutableStateFlow(ExpenseAmountFilter.ALL)
    val amountFilter: StateFlow<ExpenseAmountFilter> = _amountFilter.asStateFlow()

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
    private val aiHistoryStore = AiConversationStore(appContext)

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _aiSessions = MutableStateFlow<List<AiConversationSession>>(emptyList())
    val aiSessions: StateFlow<List<AiConversationSession>> = _aiSessions.asStateFlow()

    private val _activeAiSessionId = MutableStateFlow<String?>(null)
    val activeAiSessionId: StateFlow<String?> = _activeAiSessionId.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _pendingAiProposal = MutableStateFlow<AiCustomizationProposal?>(null)
    val pendingAiProposal: StateFlow<AiCustomizationProposal?> = _pendingAiProposal.asStateFlow()

    private val _lastAiUndoSnapshot = MutableStateFlow<AppUserSettings?>(null)
    val lastAiUndoSnapshot: StateFlow<AppUserSettings?> = _lastAiUndoSnapshot.asStateFlow()

    private val appUpdateManager = AppUpdateManager(appContext)
    private var autoUpdateCheckedOnce = false
    private var lastAutomaticUpdateCheckAtMillis = 0L
    private var lastMemberPresenceRecordedAtMillis = 0L

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    val settings: StateFlow<AppUserSettings> = repo.prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppUserSettings())

    val lockoutState: StateFlow<LockoutState> = repo.securityManager.lockoutFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LockoutState())

    val biometricEnabled: StateFlow<Boolean> = repo.securityManager.biometricEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val appLockEnabled: StateFlow<Boolean> = repo.securityManager.appLockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val flagSecureEnabled: StateFlow<Boolean> = repo.securityManager.flagSecureEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val hasLocalPin: StateFlow<Boolean> = repo.securityManager.hasLocalPinFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val syncProgress: StateFlow<SyncProgressState> = repo.syncEngine.progress
    val pendingSyncCount: StateFlow<Int> = repo.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _isSavingExpense = MutableStateFlow(false)
    val isSavingExpense: StateFlow<Boolean> = _isSavingExpense.asStateFlow()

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

    val feedbackList: StateFlow<List<FeedbackEntity>> = repo.feedbackList
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val errorLogs: StateFlow<List<ErrorLogEntity>> = repo.errorLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recurringTemplates: StateFlow<List<RecurringTemplateEntity>> = repo.recurringTemplates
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

    // FTS4 search matching ids (>= 2 chars, 250ms debounce, offloaded to Dispatchers.IO)
    private val ftsMatchedIds: StateFlow<Set<String>?> = _searchQuery
        .debounce(250L)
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
                        if (ftsExpr.isNotBlank()) repo.db.expenseDao().searchFts(ftsExpr).mapTo(HashSet()) { it.id }
                        else null
                    }.getOrNull()
                    emit(matches)
                }
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Available months list sorted newest first (background computation)
    val availableMonths: StateFlow<List<String>> = allActiveExpenses
        .map { list ->
            val months = HashSet<String>(24)
            for (exp in list) {
                months.add(DateTimeUtils.yearMonthKey(exp.spentAt))
            }
            months.sortedDescending()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Scoped by selectedMonths / custom DateRangeFilter + hidden visibility (background computation)
    val scopedExpenses: StateFlow<List<ExpenseEntity>> = combine(
        allActiveExpenses,
        settings,
        _showHiddenCategories,
        _dateRangeFilter
    ) { all, s, showHidden, dateRange ->
        val selectedMonths = s.selectedMonthsSet
        val isViewer = s.activeRole == "VIEWER"
        val hiddenKeys = s.hiddenItemsSet
        val hasCustomRange = dateRange.isActive
        val (rangeStart, rangeEnd) = if (hasCustomRange) dateRange.toEpochBounds() else (Long.MIN_VALUE to Long.MAX_VALUE)
        val checkMonths = !hasCustomRange && selectedMonths.isNotEmpty()
        val enforceHidden = isViewer || !showHidden

        val out = ArrayList<ExpenseEntity>(all.size)
        for (exp in all) {
            if (hasCustomRange && exp.spentAt !in rangeStart..rangeEnd) continue
            if (checkMonths && DateTimeUtils.yearMonthKey(exp.spentAt) !in selectedMonths) continue
            if (enforceHidden && (exp.hidden || exp.itemKey in hiddenKeys)) continue
            out.add(exp)
        }
        out
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableBeneficiaries: StateFlow<List<String>> = scopedExpenses
        .map { list ->
            val seen = LinkedHashSet<String>(16)
            for (exp in list) {
                val b = exp.beneficiary.trim()
                if (b.isNotEmpty()) seen.add(b)
            }
            seen.toList()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered + searched + sorted list for Expenses screen & Exports (background computation)
    val filteredExpenses: StateFlow<List<ExpenseEntity>> = combine(
        scopedExpenses,
        _periodFilter,
        _selectedCategoryKeys,
        _searchQuery,
        ftsMatchedIds
    ) { scoped, period, catKeys, query, ftsIds ->
        val now = System.currentTimeMillis()
        val todayKey = if (period == PeriodFilter.TODAY) DateTimeUtils.dayKey(now) else ""
        val currentYm = if (period == PeriodFilter.MONTH) DateTimeUtils.yearMonthKey(now) else ""
        val weekStart = now - 6L * 86_400_000L

        val trimmed = query.trim()
        val hasQuery = trimmed.isNotEmpty()
        val hasCats = catKeys.isNotEmpty()

        val out = ArrayList<ExpenseEntity>(scoped.size)
        for (exp in scoped) {
            val periodOk = when (period) {
                PeriodFilter.ALL -> true
                PeriodFilter.TODAY -> DateTimeUtils.dayKey(exp.spentAt) == todayKey
                PeriodFilter.WEEK -> exp.spentAt >= weekStart
                PeriodFilter.MONTH -> DateTimeUtils.yearMonthKey(exp.spentAt) == currentYm
            }
            if (!periodOk) continue
            if (hasCats && exp.itemKey !in catKeys) continue
            val searchOk = if (!hasQuery) {
                true
            } else if (ftsIds != null) {
                exp.id in ftsIds ||
                    exp.itemName.contains(trimmed, ignoreCase = true) ||
                    exp.beneficiary.contains(trimmed, ignoreCase = true) ||
                    exp.notes.contains(trimmed, ignoreCase = true) ||
                    exp.amountText.contains(trimmed)
            } else {
                exp.itemName.contains(trimmed, ignoreCase = true) ||
                    exp.beneficiary.contains(trimmed, ignoreCase = true) ||
                    exp.notes.contains(trimmed, ignoreCase = true) ||
                    exp.dateText.contains(trimmed, ignoreCase = true) ||
                    exp.amountText.contains(trimmed)
            }
            if (searchOk) out.add(exp)
        }
        out
    }.combine(_selectedBeneficiary) { list, ben ->
        val cleanBen = ben?.trim().orEmpty()
        if (cleanBen.isEmpty()) list else list.filter { it.beneficiary.trim() == cleanBen }
    }.combine(_amountFilter) { list, amtFilter ->
        when (amtFilter) {
            ExpenseAmountFilter.ALL -> list
            ExpenseAmountFilter.HAS_NOTES -> list.filter { it.notes.isNotBlank() }
            ExpenseAmountFilter.AT_LEAST_5K -> list.filter { it.amountMinor >= 5_000L * 100L }
            ExpenseAmountFilter.AT_LEAST_20K -> list.filter { it.amountMinor >= 20_000L * 100L }
        }
    }.combine(_sortOption) { list, sort ->
        when (sort) {
            SortOption.NEWEST -> list.sortedWith(compareByDescending<ExpenseEntity> { it.spentAt }.thenByDescending { it.createdAt })
            SortOption.OLDEST -> list.sortedWith(compareBy<ExpenseEntity> { it.spentAt }.thenBy { it.createdAt })
            SortOption.HIGHEST -> list.sortedByDescending { it.amountMinor }
            SortOption.LOWEST -> list.sortedBy { it.amountMinor }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private class CatAggAcc(
        val itemKey: String,
        var latest: ExpenseEntity,
        var totalMinor: Long = 0L,
        var count: Int = 0
    )

    val categoryAggregations: StateFlow<List<CategoryAggregation>> = combine(
        scopedExpenses,
        budgets,
        settings,
        _dateRangeFilter
    ) { scoped, budgetList, s, dateRange ->
        var grandTotalRaw = 0L
        val accMap = HashMap<String, CatAggAcc>(64)
        val distinctMonths = if (dateRange.isActive) HashSet<String>(16) else null

        for (exp in scoped) {
            grandTotalRaw += exp.amountMinor
            distinctMonths?.add(DateTimeUtils.yearMonthKey(exp.spentAt))
            val acc = accMap[exp.itemKey]
            if (acc == null) {
                accMap[exp.itemKey] = CatAggAcc(exp.itemKey, exp, exp.amountMinor, 1)
            } else {
                acc.totalMinor += exp.amountMinor
                acc.count++
                if (exp.spentAt > acc.latest.spentAt) {
                    acc.latest = exp
                }
            }
        }
        val grandTotal = grandTotalRaw.coerceAtLeast(1L).toDouble()
        val budgetMap = budgetList.associateBy { it.itemKey }
        val hiddenSet = s.hiddenItemsSet
        val monthsMult = if (distinctMonths != null) {
            distinctMonths.size.coerceAtLeast(1)
        } else {
            s.selectedMonthsSet.size.coerceAtLeast(1)
        }

        accMap.values.map { acc ->
            val key = acc.itemKey
            val latest = acc.latest
            val display = latest.itemName
            val budget = budgetMap[key]
            val eval = budget?.let {
                BudgetCalculator.evaluate(key, display, acc.totalMinor, it.monthlyBudgetMinor, monthsMult)
            }
            CategoryAggregation(
                itemKey = key,
                displayName = display,
                totalMinor = acc.totalMinor,
                count = acc.count,
                percentOfScope = (acc.totalMinor.toDouble() / grandTotal) * 100.0,
                lastSpentAt = latest.spentAt,
                lastPurchaseDays = latest.daysSinceLast,
                isHidden = key in hiddenSet || latest.hidden,
                budgetEval = eval
            )
        }.sortedByDescending { it.totalMinor }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyComparison: StateFlow<MonthlyComparisonResult?> = combine(
        allActiveExpenses,
        _dateRangeFilter
    ) { all, dateRange ->
        val target = if (dateRange.isActive) {
            val (start, end) = dateRange.toEpochBounds()
            all.filter { it.spentAt in start..end }
        } else all
        ReportsEngine.computeMonthlyComparison(target)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val top10Categories: StateFlow<List<CategoryRankItem>> = scopedExpenses
        .map { ReportsEngine.computeTopCategories(it, 10) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chartSlices: StateFlow<List<Pair<String, Long>>> = scopedExpenses
        .map { ReportsEngine.buildChartSlices(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgetPlanRows: StateFlow<List<BudgetPlanRow>> = combine(
        allActiveExpenses,
        _dateRangeFilter
    ) { all, dateRange ->
        val target = if (dateRange.isActive) {
            val (start, end) = dateRange.toEpochBounds()
            all.filter { it.spentAt in start..end }
        } else all
        BudgetCalculator.calculateMonthlyPlan(target)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateGroups: StateFlow<List<DuplicateGroup>> = allActiveExpenses
        .map { DuplicateDetector.findDuplicateGroups(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartCorrections: StateFlow<List<SmartCorrectionSuggestion>> = combine(
        allActiveExpenses,
        ignoredCorrections
    ) { active, ignored ->
        DuplicateDetector.findSmartCorrections(active, ignored.mapTo(HashSet()) { it.pairKey })
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _aiSessions.value = aiHistoryStore.loadSessions()
        }
        observeAuthAndStartup()
        observeCloudRealtime()
        observeNotesForSoundAlerts()
    }

    private fun observeAuthAndStartup() {
        viewModelScope.launch {
            val startupMs = SystemClock.elapsedRealtime()
            try {
                val u = authOrNull?.currentUser
                val (initialSettings, lockCheck) = coroutineScope {
                    val settingsDef = async(Dispatchers.IO) { repo.prefs.settingsFlow.first() }
                    val lockDef = async(Dispatchers.IO) { repo.securityManager.resolveStartupLockCheck() }
                    settingsDef.await() to lockDef.await()
                }
                var s = initialSettings
                val current = _authState.value
                var verifyCloudInBackground = false

                val willShowAppLock = lockCheck.appLockEnabled && lockCheck.hasValidCredential
                fun applyStartupAppLockIfNeeded() {
                    if (lockCheck.appLockEnabled) {
                        if (lockCheck.hasValidCredential) {
                            _lockErrorMessage.value = null
                            _appLocked.value = true
                        } else {
                            launch(Dispatchers.IO) { repo.securityManager.setAppLockEnabled(false) }
                        }
                    }
                }

                if (u != null) {
                    if (s.isOfflineLocalMode) {
                        withContext(Dispatchers.IO) {
                            repo.ensureLocalWorkspaceScope("firebase:${u.uid}:offline")
                        }
                        applyStartupAppLockIfNeeded()
                        _authState.value = current.copy(
                            initialized = true,
                            firebaseUid = u.uid,
                            email = u.email,
                            displayName = current.displayName ?: u.displayName,
                            isOfflineLocalMode = true,
                            isSecretSingleUserMode = false
                        )
                    } else if (s.activeFamilyId.isNotBlank()) {
                        // Fast path: trust cached family workspace immediately so the PIN/biometric
                        // lock screen appears without blocking on Firestore network latency, then
                        // verify membership/status asynchronously in the background.
                        withContext(Dispatchers.IO) {
                            ensureFirebaseWorkspaceScope(u.uid, s.activeFamilyId)
                        }
                        applyStartupAppLockIfNeeded()
                        _authState.value = current.copy(
                            initialized = true,
                            firebaseUid = u.uid,
                            email = u.email,
                            displayName = current.displayName ?: u.displayName,
                            isOfflineLocalMode = false,
                            isSecretSingleUserMode = false
                        )
                        verifyCloudInBackground = true
                    } else {
                        val (resolvedSettings, startupError) = withContext(Dispatchers.IO) {
                            fetchAndApplyCloudMembership(u)
                        }
                        s = resolvedSettings
                        if (s.activeFamilyId.isNotBlank() || s.isOfflineLocalMode) {
                            applyStartupAppLockIfNeeded()
                        }
                        _authState.value = current.copy(
                            initialized = true,
                            firebaseUid = u.uid,
                            email = u.email,
                            displayName = current.displayName ?: u.displayName,
                            isOfflineLocalMode = s.isOfflineLocalMode,
                            isSecretSingleUserMode = false,
                            errorMessage = startupError
                        )
                    }
                } else {
                    if (s.isSecretSingleUserMode) {
                        withContext(Dispatchers.IO) {
                            repo.ensureLocalWorkspaceScope("device:secret-local")
                        }
                        applyStartupAppLockIfNeeded()
                    } else if (s.activeFamilyId.isNotBlank() || s.isOfflineLocalMode) {
                        withContext(Dispatchers.IO) {
                            repo.prefs.clearFamilySession()
                            s = repo.prefs.settingsFlow.first()
                        }
                    }
                    _authState.value = current.copy(
                        initialized = true,
                        isOfflineLocalMode = s.isOfflineLocalMode,
                        isSecretSingleUserMode = s.isSecretSingleUserMode,
                        displayName = current.displayName ?: s.visitorName.takeIf { it.isNotBlank() }
                    )
                }

                val hasWorkspace = (u != null && (s.activeFamilyId.isNotBlank() || s.isOfflineLocalMode)) || s.isSecretSingleUserMode
                // Show PIN/Biometric lock immediately when enabled; otherwise keep a crisp 180ms
                // minimum total splash floor from ViewModel init so cold-start frame 0 settles cleanly.
                if (!(hasWorkspace && willShowAppLock)) {
                    val remaining = (180L - (SystemClock.elapsedRealtime() - startupMs)).coerceAtLeast(0L)
                    if (remaining > 0L) delay(remaining)
                }
                _splashDone.value = true

                if (verifyCloudInBackground && u != null) {
                    launch(Dispatchers.IO) {
                        verifyCloudWorkspaceInBackground(u)
                    }
                }

                if (!autoUpdateCheckedOnce) {
                    autoUpdateCheckedOnce = true
                    lastAutomaticUpdateCheckAtMillis = System.currentTimeMillis()
                    checkForUpdates(isManual = false)
                }

                if (hasWorkspace) {
                    launch(Dispatchers.IO) {
                        if (s.activeRole != "VIEWER") {
                            runCatching { repo.seedFullYearDemoDataIfEligible() }
                        }
                        if (!s.securityPopupDisabled) {
                            _showSecurityDialog.value = true
                        }
                        if (!verifyCloudInBackground && s.activeRole != "OWNER" && u != null && s.activeFamilyId.isNotBlank()) {
                            val memberName = s.visitorName.ifBlank { u.displayName ?: "" }
                            recordMemberEntryPresenceIfNeeded(
                                uid = u.uid,
                                familyId = s.activeFamilyId,
                                ownerUid = s.activeOwnerUid,
                                displayName = memberName,
                                role = s.activeRole,
                                syncMode = s.syncMode,
                                force = true
                            )
                        }
                        if (s.activeRole == "VIEWER") {
                            repo.prefs.incrementViewerVisits()
                            val updated = repo.prefs.settingsFlow.first()
                            if (updated.viewerVisitCount >= 3 && !updated.viewerHasRated) {
                                _showViewerRatingDialog.value = true
                            }
                        } else if (s.lastPulledAtMillis == 0L && s.activeFamilyId.isNotBlank()) {
                            _showSyncReminderDialog.value = true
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
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _authState.value = _authState.value.copy(
                    initialized = true,
                    errorMessage = _authState.value.errorMessage ?: e.localizedMessage
                )
                _splashDone.value = true
            }
        }
    }

    private suspend fun fetchAndApplyCloudMembership(u: FirebaseUser): Pair<AppUserSettings, String?> = coroutineScope {
        var startupError: String? = null
        val profile = repo.remote.loadOrCreateUserProfile().getOrNull()
        ensureFirebaseWorkspaceScope(u.uid, profile?.familyId)
        if (profile == null) {
            repo.prefs.clearFamilySession()
            startupError = "تعذر التحقق من حسابك لدى Firebase. تم إخفاء مساحة العائلة حتى عودة الاتصال وإعادة التحقق."
        } else if (profile.familyId.isNotBlank()) {
            val familyDef = async { repo.remote.getFamily(profile.familyId).getOrNull() }
            val memberDef = async { repo.remote.getMember(profile.familyId, u.uid).getOrNull() }
            val family = familyDef.await()
            val member = memberDef.await()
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
        repo.prefs.settingsFlow.first() to startupError
    }

    private suspend fun verifyCloudWorkspaceInBackground(u: FirebaseUser) = coroutineScope {
        val profile = repo.remote.loadOrCreateUserProfile().getOrNull() ?: return@coroutineScope
        if (profile.familyId.isBlank()) {
            repo.ensureLocalWorkspaceScope("firebase:${u.uid}:unassigned")
            repo.prefs.clearFamilySession()
            return@coroutineScope
        }
        ensureFirebaseWorkspaceScope(u.uid, profile.familyId)
        val familyDef = async { repo.remote.getFamily(profile.familyId).getOrNull() }
        val memberDef = async { repo.remote.getMember(profile.familyId, u.uid).getOrNull() }
        val family = familyDef.await()
        val member = memberDef.await()
        when {
            member?.status == "BLOCKED" -> {
                repo.ensureLocalWorkspaceScope("firebase:${u.uid}:blocked")
                repo.prefs.clearFamilySession()
                _authState.value = _authState.value.copy(
                    errorMessage = "🚫 تم حظر وصولك لهذه العائلة من قبل المدير"
                )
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
                val updatedSettings = repo.prefs.settingsFlow.first()
                if (updatedSettings.activeRole != "OWNER") {
                    val memberName = updatedSettings.visitorName.ifBlank { u.displayName ?: "" }
                    recordMemberEntryPresenceIfNeeded(
                        uid = u.uid,
                        familyId = profile.familyId,
                        ownerUid = family.ownerUid.ifBlank { u.uid },
                        displayName = memberName,
                        role = role,
                        syncMode = updatedSettings.syncMode,
                        force = true
                    )
                }
            }
            family != null -> {
                repo.prefs.clearFamilySession()
                _authState.value = _authState.value.copy(
                    errorMessage = "تعذر التحقق من عضويتك في العائلة. أعد المحاولة عند توفر اتصال الإنترنت."
                )
            }
        }
    }

    private suspend fun ensureFirebaseWorkspaceScope(uid: String, familyId: String?) {
        if (familyId != null) {
            val suffix = if (familyId.isBlank()) "unassigned" else "family:$familyId"
            repo.ensureLocalWorkspaceScope("firebase:$uid:$suffix")
            return
        }
        repo.ensureLocalWorkspaceScope("firebase:$uid:unverified")
        repo.prefs.clearFamilySession()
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
                val currentUid = authOrNull?.currentUser?.uid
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
            combine(authState, settings) { auth, prefs -> auth.firebaseUid to prefs }
                .distinctUntilChanged { old, new ->
                    old.first == new.first &&
                        old.second.activeFamilyId == new.second.activeFamilyId &&
                        old.second.syncMode == new.second.syncMode &&
                        old.second.activeRole == new.second.activeRole
                }
                .collectLatest { (uid, prefs) ->
                    val familyId = prefs.activeFamilyId
                    if (!uid.isNullOrBlank() && familyId.isNotBlank() && prefs.syncMode != SyncMode.OFFLINE_FROZEN) {
                        // Only AUTO performs automatic data sync. MANUAL remains user-triggered.
                        if (prefs.syncMode == SyncMode.AUTO) {
                            repo.syncEngine.runSyncNow(isManual = false)
                        }

                        try {
                            repo.remote.observeSettings(familyId).collect { remoteSettings ->
                                if (remoteSettings != null) {
                                    repo.prefs.setBlockViewers(remoteSettings.blockViewers)
                                    repo.prefs.setMonthlyBudgetMinor(remoteSettings.monthlyBudgetMinor)
                                    repo.prefs.setCustomTickerText(remoteSettings.tickerText)
                                    if (remoteSettings.defaultCurrency.isNotBlank()) {
                                        repo.prefs.setDefaultCurrency(remoteSettings.defaultCurrency)
                                    }
                                    if (remoteSettings.reminderTime.isNotBlank() && prefs.activeRole != "VIEWER") {
                                        repo.prefs.setReminderTime(remoteSettings.reminderTime)
                                    }
                                    repo.prefs.setHiddenItems(remoteSettings.hiddenItems.toSet())
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
        }

        viewModelScope.launch {
            combine(authState, settings) { auth, prefs -> auth.firebaseUid to prefs }
                .distinctUntilChanged { old, new ->
                    old.first == new.first &&
                        old.second.activeFamilyId == new.second.activeFamilyId &&
                        old.second.syncMode == new.second.syncMode &&
                        old.second.activeRole == new.second.activeRole &&
                        old.second.notificationsEnabled == new.second.notificationsEnabled &&
                        old.second.visitorNotificationsEnabled == new.second.visitorNotificationsEnabled
                }
                .collectLatest { (uid, prefs) ->
                    val familyId = prefs.activeFamilyId
                    if (
                        !uid.isNullOrBlank() &&
                        familyId.isNotBlank() &&
                        prefs.syncMode != SyncMode.OFFLINE_FROZEN &&
                        prefs.activeRole == "OWNER" &&
                        prefs.notificationsEnabled &&
                        prefs.visitorNotificationsEnabled
                    ) {
                        var firstSnapshot = true
                        val notifiedIds = HashSet<String>()
                        var lastSeenAt = prefs.lastSeenViewerActivityAtMillis
                        try {
                            repo.remote.observeActivity(familyId).collect { activities ->
                                            val memberActivities = activities.filter { activity ->
                                                activity.uid != uid &&
                                                    !activity.role.equals("OWNER", ignoreCase = true)
                                            }
                                            if (firstSnapshot) {
                                                if (lastSeenAt <= 0L) {
                                                    val baseline = memberActivities.maxOfOrNull { it.atMillis }
                                                        ?: System.currentTimeMillis()
                                                    lastSeenAt = baseline
                                                    repo.prefs.setLastSeenViewerActivityAt(baseline)
                                                } else {
                                                    val missed = memberActivities
                                                        .filter { it.atMillis > lastSeenAt }
                                                        .sortedBy { it.atMillis }
                                                    missed.takeLast(3).forEach { activity ->
                                                        val copy = DailyNotificationContent.buildViewerEntryCopy(
                                                            visitorName = activity.displayName,
                                                            role = activity.role,
                                                            atMillis = activity.atMillis,
                                                            useArabicDigits = settings.value.useArabicDigits
                                                        )
                                                        NotificationChannels.postNotification(
                                                            appContext,
                                                            NotificationChannels.ACTIVITY,
                                                            activity.id.ifBlank { activity.atMillis.toString() }.hashCode(),
                                                            copy.title,
                                                            copy.body
                                                        )
                                                    }
                                                    missed.lastOrNull()?.let { latest ->
                                                        soundManager?.play(SoundEvent.NOTIFY_NOTE)
                                                        emitSnackbar("👁️ دخل المشاهد ${latest.displayName.ifBlank { "زائر" }} للاطلاع على المصاريف")
                                                        lastSeenAt = maxOf(lastSeenAt, latest.atMillis)
                                                        repo.prefs.setLastSeenViewerActivityAt(lastSeenAt)
                                                    }
                                                }
                                                memberActivities.forEach { if (it.id.isNotBlank()) notifiedIds.add(it.id) }
                                                firstSnapshot = false
                                            } else {
                                                val fresh = memberActivities
                                                    .filter { activity ->
                                                        (activity.id.isBlank() || activity.id !in notifiedIds) &&
                                                            activity.atMillis > lastSeenAt
                                                    }
                                                    .sortedBy { it.atMillis }
                                                fresh.forEach { activity ->
                                                    if (activity.id.isNotBlank()) notifiedIds.add(activity.id)
                                                    val copy = DailyNotificationContent.buildViewerEntryCopy(
                                                        visitorName = activity.displayName,
                                                        role = activity.role,
                                                        atMillis = activity.atMillis,
                                                        useArabicDigits = settings.value.useArabicDigits
                                                    )
                                                    NotificationChannels.postNotification(
                                                        appContext,
                                                        NotificationChannels.ACTIVITY,
                                                        activity.id.ifBlank { activity.atMillis.toString() }.hashCode(),
                                                        copy.title,
                                                        copy.body
                                                    )
                                                }
                                                fresh.lastOrNull()?.let { latest ->
                                                    soundManager?.play(SoundEvent.NOTIFY_NOTE)
                                                    emitSnackbar("👁️ دخل المشاهد ${latest.displayName.ifBlank { "زائر" }} للاطلاع على المصاريف")
                                                    lastSeenAt = maxOf(lastSeenAt, latest.atMillis)
                                                    repo.prefs.setLastSeenViewerActivityAt(lastSeenAt)
                                                }
                                            }
                                        }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
        }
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
        if (authOrNull?.currentUser != null) return
        if (withContext(Dispatchers.IO) { repo.prefs.settingsFlow.first().isSecretSingleUserMode }) return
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
            val lock = repo.securityManager.lockoutFlow.first()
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
                        "🔒 تم قفل التطبيق لمدة ${nextLock.remainingMinutes()} دقيقة بعد 5 محاولات خاطئة"
                    else
                        "تعذر تسجيل الدخول عبر Google: ${e.localizedMessage ?: "حاول مرة أخرى"}"
                )
            }
        }
    }

    private suspend fun firebaseAuthWithIdToken(idToken: String, isInteractive: Boolean) {
        val firebaseAuth = authOrNull
            ?: throw IllegalStateException("ملف إعدادات Firebase غير متوفر حالياً")
        val cred = GoogleAuthProvider.getCredential(idToken, null)
        val res = firebaseAuth.signInWithCredential(cred).await()
        val u = res.user
        if (u == null) {
            _authState.value = AuthSessionState(
                initialized = true,
                isSigningIn = false,
                errorMessage = "تعذر تأكيد حساب Google. حاول تسجيل الدخول مرة أخرى."
            )
            return
        }
        val profile = repo.remote.loadOrCreateUserProfile().getOrNull()
        ensureFirebaseWorkspaceScope(u.uid, profile?.familyId)
        if (isInteractive) {
            soundManager?.play(SoundEvent.LOGIN_SUCCESS)
        }
        // Always hold at the Role & Permissions screen after Google sign-in until the user
        // explicitly picks Manager or Viewer and enters the role password.
        repo.prefs.clearFamilySession()
        _authState.value = AuthSessionState(
            initialized = true,
            firebaseUid = u.uid,
            email = u.email,
            displayName = u.displayName,
            isSigningIn = false,
            isOfflineLocalMode = false,
            isSecretSingleUserMode = false
        )
    }

    fun continueOfflineLocalMode(ownerName: String, managerPassword: String) {
        viewModelScope.launch {
            val lock = repo.securityManager.lockoutFlow.first()
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 تم قفل التطبيق مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
                )
                return@launch
            }
            val u = authOrNull?.currentUser
            val uid = u?.uid ?: _authState.value.firebaseUid
            if (uid.isNullOrBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 يجب تسجيل الدخول بحسابك أولاً قبل بدء العمل محلياً"
                )
                return@launch
            }
            val cleanName = ownerName.trim().take(60)
            if (cleanName.isBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "⚠️ يرجى إدخال الاسم المعروض في السجل"
                )
                return@launch
            }
            if (!repo.securityManager.verifyManagerRolePassword(managerPassword)) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val nextLock = repo.securityManager.recordFailedAttempt()
                _authState.value = _authState.value.copy(
                    errorMessage = if (nextLock.isLocked())
                        "🔒 تم قفل التطبيق لمدة ${nextLock.remainingMinutes()} دقيقة بعد 3 محاولات خاطئة"
                    else
                        "❌ كلمة مرور المدير غير صحيحة"
                )
                return@launch
            }
            val workspaceChange = runCatching {
                repo.ensureLocalWorkspaceScope("firebase:${uid}:offline")
            }
            if (workspaceChange.isFailure) {
                _authState.value = _authState.value.copy(
                    errorMessage = "تعذر تجهيز مساحة العمل المحلية بأمان. ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                )
                return@launch
            }
            repo.securityManager.resetLockout()
            soundManager?.play(SoundEvent.LOGIN_SUCCESS)
            repo.prefs.setVisitorName(cleanName)
            repo.prefs.setActiveFamilySession("", "سجل محلي", "OWNER", uid)
            repo.prefs.setLocalSessionFlags(offlineLocal = true, secretSingleUser = false)
            _authState.value = _authState.value.copy(
                isOfflineLocalMode = true,
                displayName = cleanName,
                errorMessage = null
            )
            runCatching {
                val added = repo.seedFullYearDemoDataIfEligible()
                if (added > 0) emitSnackbar("✨ تم تجهيز بيانات تجريبية لسنة كاملة ($added مصروفاً)")
            }
            if (!settings.value.securityPopupDisabled) {
                _showSecurityDialog.value = true
            }
        }
    }

    fun createNewFamily(familyName: String, displayName: String, managerPassword: String) {
        viewModelScope.launch {
            val lock = repo.securityManager.lockoutFlow.first()
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 تم قفل التطبيق مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
                )
                return@launch
            }
            val u = authOrNull?.currentUser
            val uid = u?.uid ?: _authState.value.firebaseUid
            if (uid.isNullOrBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 يجب تسجيل الدخول بحساب Google أولاً"
                )
                return@launch
            }
            val cleanName = displayName.trim().take(60)
            if (cleanName.isBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "⚠️ يرجى إدخال الاسم المعروض في السجل"
                )
                return@launch
            }
            if (!repo.securityManager.verifyManagerRolePassword(managerPassword)) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val nextLock = repo.securityManager.recordFailedAttempt()
                _authState.value = _authState.value.copy(
                    errorMessage = if (nextLock.isLocked())
                        "🔒 تم قفل التطبيق لمدة ${nextLock.remainingMinutes()} دقيقة بعد 3 محاولات خاطئة"
                    else
                        "❌ كلمة مرور المدير غير صحيحة"
                )
                return@launch
            }
            repo.securityManager.resetLockout()
            _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)

            val profile = repo.remote.loadOrCreateUserProfile().getOrNull()
            val existingFam = profile?.familyId?.takeIf { it.isNotBlank() }?.let { fid ->
                repo.remote.getFamily(fid).getOrNull()?.takeIf { it.ownerUid == uid }
            }
            if (existingFam != null) {
                val workspaceChange = runCatching {
                    repo.ensureLocalWorkspaceScope("firebase:${uid}:family:${existingFam.id}")
                }
                if (workspaceChange.isFailure) {
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = "لم يتم تبديل مساحة العمل لأن أرشفة البيانات السابقة لم تكتمل: ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    )
                    return@launch
                }
                repo.prefs.setActiveFamilySession(existingFam.id, existingFam.name.ifBlank { familyName.ifBlank { "العائلة" } }, "OWNER", existingFam.ownerUid)
                repo.prefs.setVisitorName(cleanName)
                repo.prefs.setLocalSessionFlags(offlineLocal = false, secretSingleUser = false)
                repo.recordVisitorActivityLocal(uid, cleanName, "OWNER")
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    isOfflineLocalMode = false,
                    displayName = cleanName,
                    errorMessage = null
                )
                soundManager?.play(SoundEvent.LOGIN_SUCCESS)
                runCatching { repo.seedFullYearDemoDataIfEligible() }
                repo.syncEngine.runSyncNow(isManual = true)
                if (!settings.value.securityPopupDisabled) {
                    _showSecurityDialog.value = true
                }
                emitSnackbar("✅ مرحباً بعودتك يا $cleanName")
                return@launch
            }

            val res = repo.remote.createFamily(familyName, cleanName)
            res.onSuccess { fam ->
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
                repo.prefs.setVisitorName(cleanName)
                repo.prefs.setLocalSessionFlags(offlineLocal = false, secretSingleUser = false)
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    isOfflineLocalMode = false,
                    displayName = cleanName,
                    errorMessage = null
                )
                soundManager?.play(SoundEvent.LOGIN_SUCCESS)
                runCatching { repo.seedFullYearDemoDataIfEligible() }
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

    fun enterAsViewer(visitorName: String, viewerPassword: String) {
        viewModelScope.launch {
            val lock = repo.securityManager.lockoutFlow.first()
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 تم قفل التطبيق مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
                )
                return@launch
            }
            val u = authOrNull?.currentUser
            val uid = u?.uid ?: _authState.value.firebaseUid
            if (uid.isNullOrBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 يجب تسجيل الدخول بحساب Google أولاً"
                )
                return@launch
            }
            if (!repo.securityManager.verifyViewerRolePassword(viewerPassword)) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val nextLock = repo.securityManager.recordFailedAttempt()
                _authState.value = _authState.value.copy(
                    errorMessage = if (nextLock.isLocked())
                        "🔒 تم قفل التطبيق لمدة ${nextLock.remainingMinutes()} دقيقة بعد 3 محاولات خاطئة"
                    else
                        "❌ كلمة مرور المشاهد غير صحيحة"
                )
                return@launch
            }
            repo.securityManager.resetLockout()
            _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)

            val cleanVisitor = visitorName.trim()
                .ifBlank { u?.displayName?.takeIf { it.isNotBlank() } ?: "مشاهد" }
                .take(60)
            val profile = repo.remote.loadOrCreateUserProfile().getOrNull()
            val fam = profile?.familyId?.takeIf { it.isNotBlank() }?.let { fid ->
                repo.remote.getFamily(fid).getOrNull()
            }
            val member = fam?.let { repo.remote.getMember(it.id, uid).getOrNull() }
            if (member != null && member.status == "BLOCKED") {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                runCatching { repo.ensureLocalWorkspaceScope("firebase:$uid:blocked") }
                repo.prefs.clearFamilySession()
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    errorMessage = "🚫 تم حظر وصولك لهذه العائلة من قبل المدير"
                )
                return@launch
            }

            if (fam != null) {
                val workspaceChange = runCatching {
                    repo.ensureLocalWorkspaceScope("firebase:$uid:family:${fam.id}")
                }
                if (workspaceChange.isFailure) {
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = "لم يتم تبديل مساحة العمل لأن أرشفة البيانات السابقة لم تكتمل: ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    )
                    return@launch
                }
                repo.prefs.setActiveFamilySession(
                    familyId = fam.id,
                    familyName = fam.name.ifBlank { "العائلة" },
                    role = "VIEWER",
                    ownerUid = fam.ownerUid.ifBlank { uid }
                )
                repo.prefs.setVisitorName(cleanVisitor)
                repo.prefs.setLocalSessionFlags(offlineLocal = false, secretSingleUser = false)
                lastMemberPresenceRecordedAtMillis = System.currentTimeMillis()
                repo.recordVisitorActivityLocal(uid, cleanVisitor, "VIEWER")
                launch {
                    repo.remote.recordActivity(
                        fam.id,
                        fam.ownerUid.ifBlank { uid },
                        cleanVisitor,
                        "VIEWER"
                    )
                }
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    isOfflineLocalMode = false,
                    displayName = cleanVisitor,
                    errorMessage = null
                )
                soundManager?.play(SoundEvent.LOGIN_SUCCESS)
                repo.syncEngine.runSyncNow(isManual = true)
                if (!settings.value.securityPopupDisabled) {
                    _showSecurityDialog.value = true
                }
                emitSnackbar("👁️ تم الدخول بصفة مشاهد / زائر")
            } else {
                val workspaceChange = runCatching {
                    repo.ensureLocalWorkspaceScope("firebase:$uid:offline-viewer")
                }
                if (workspaceChange.isFailure) {
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = "تعذر تجهيز مساحة المشاهدة المحلية بأمان. ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    )
                    return@launch
                }
                repo.prefs.setVisitorName(cleanVisitor)
                repo.prefs.setActiveFamilySession("", "واجهة المشاهد", "VIEWER", uid)
                repo.prefs.setLocalSessionFlags(offlineLocal = true, secretSingleUser = false)
                repo.recordVisitorActivityLocal(uid, cleanVisitor, "VIEWER")
                _authState.value = _authState.value.copy(
                    isSigningIn = false,
                    isOfflineLocalMode = true,
                    displayName = cleanVisitor,
                    errorMessage = null
                )
                soundManager?.play(SoundEvent.LOGIN_SUCCESS)
                if (!settings.value.securityPopupDisabled) {
                    _showSecurityDialog.value = true
                }
                emitSnackbar("👁️ تم الدخول بصفة مشاهد / زائر")
            }
        }
    }

    fun joinFamilyByInviteCode(inviteCode: String, visitorName: String) {
        viewModelScope.launch {
            val lock = repo.securityManager.lockoutFlow.first()
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 تم قفل التطبيق مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
                )
                return@launch
            }
            val u = authOrNull?.currentUser
            val uid = u?.uid ?: _authState.value.firebaseUid
            if (uid.isNullOrBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 يجب تسجيل الدخول بحساب Google أولاً"
                )
                return@launch
            }
            val cleanCode = inviteCode.trim().uppercase()
            if (cleanCode.isBlank()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(errorMessage = "⚠️ يرجى إدخال رمز الدعوة")
                return@launch
            }
            val cleanName = visitorName.trim()
                .ifBlank { u?.displayName?.takeIf { it.isNotBlank() } ?: "مشاهد" }
                .take(60)

            _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)
            repo.joinFamilyByInviteCode(cleanCode, cleanName)
                .onSuccess { (member, family) ->
                    val workspaceChange = runCatching {
                        repo.ensureLocalWorkspaceScope("firebase:$uid:family:${member.familyId}")
                    }
                    if (workspaceChange.isFailure) {
                        _authState.value = _authState.value.copy(
                            isSigningIn = false,
                            errorMessage = "تعذر تجهيز مساحة العمل بأمان: ${workspaceChange.exceptionOrNull()?.localizedMessage.orEmpty()}"
                        )
                        return@onSuccess
                    }
                    val familyTitle = family?.name?.ifBlank { "العائلة" } ?: "العائلة"
                    val ownerUid = member.ownerUid.ifBlank { family?.ownerUid ?: uid }
                    repo.prefs.setActiveFamilySession(
                        familyId = member.familyId,
                        familyName = familyTitle,
                        role = member.role,
                        ownerUid = ownerUid
                    )
                    repo.prefs.setVisitorName(member.displayName)
                    repo.prefs.setLocalSessionFlags(offlineLocal = false, secretSingleUser = false)
                    lastMemberPresenceRecordedAtMillis = System.currentTimeMillis()
                    repo.recordVisitorActivityLocal(uid, member.displayName, member.role)
                    repo.securityManager.resetLockout()
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        isOfflineLocalMode = false,
                        displayName = member.displayName,
                        errorMessage = null
                    )
                    soundManager?.play(SoundEvent.LOGIN_SUCCESS)
                    repo.syncEngine.runSyncNow(isManual = true)
                    if (!settings.value.securityPopupDisabled) {
                        _showSecurityDialog.value = true
                    }
                    if (member.role == "VIEWER") {
                        repo.prefs.incrementViewerVisits()
                    }
                    emitSnackbar("✅ تم الانضمام إلى «$familyTitle» بنجاح")
                }
                .onFailure { err ->
                    soundManager?.play(SoundEvent.LOGIN_FAIL)
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = "⚠️ تعذر الانضمام برمز الدعوة: ${err.localizedMessage ?: "تأكد من صحة الرمز وصلاحيته"}"
                    )
                }
        }
    }

    fun switchFamilyWorkspace() {
        viewModelScope.launch {
            val uid = authOrNull?.currentUser?.uid ?: _authState.value.firebaseUid
            val targetScope = when {
                !uid.isNullOrBlank() -> "firebase:${uid}:workspace-selection"
                _authState.value.isSecretSingleUserMode -> "device:signed-out"
                else -> {
                    _authState.value = _authState.value.copy(errorMessage = "يجب تسجيل الدخول قبل تبديل مساحة العمل.")
                    return@launch
                }
            }
            val switched = runCatching {
                repo.ensureLocalWorkspaceScope(targetScope)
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
            val lock = repo.securityManager.lockoutFlow.first()
            if (lock.isLocked()) {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                _authState.value = _authState.value.copy(
                    errorMessage = "🔒 تم قفل التطبيق مؤقتاً لمدة ${lock.remainingMinutes()} دقيقة"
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
            repo.prefs.setLocalSessionFlags(offlineLocal = true, secretSingleUser = true)
            repo.recordVisitorActivityLocal("local_secret_owner", cleanName, "دخول خاص")
            _authState.value = _authState.value.copy(
                isOfflineLocalMode = true,
                isSecretSingleUserMode = true,
                displayName = cleanName,
                errorMessage = null
            )
            runCatching {
                val added = repo.seedFullYearDemoDataIfEligible()
                if (added > 0) emitSnackbar("✨ تم تجهيز بيانات تجريبية لسنة كاملة ($added مصروفاً)")
            }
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
            val uid = authOrNull?.currentUser?.uid ?: _authState.value.firebaseUid
            val targetScope = when {
                !uid.isNullOrBlank() -> "firebase:${uid}:signed-out"
                _authState.value.isSecretSingleUserMode -> "device:signed-out"
                else -> null
            }
            if (targetScope != null) {
                val archived = runCatching {
                    repo.ensureLocalWorkspaceScope(targetScope)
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
                authOrNull?.signOut()
                repo.prefs.clearFamilySession()
            }
            _authState.value = AuthSessionState(initialized = true)
            _appLocked.value = false
        }
    }

    // ---- Security / App Lock ----

    fun onEnterForeground() {
        // Recheck periodically when the user returns to an already-running app.
        // The first check is performed after the splash screen during initialization.
        if (_splashDone.value) {
            val now = System.currentTimeMillis()
            val checkIntervalMillis = 6 * 60 * 60 * 1000L
            val st = _updateState.value
            val updateFlowActive = st is AppUpdateState.Checking ||
                st is AppUpdateState.Downloading ||
                st is AppUpdateState.Verifying ||
                st is AppUpdateState.ReadyToInstall ||
                st is AppUpdateState.Available ||
                _showUpdateDialog.value
            if (!updateFlowActive &&
                now - lastAutomaticUpdateCheckAtMillis >= checkIntervalMillis
            ) {
                lastAutomaticUpdateCheckAtMillis = now
                checkForUpdates(isManual = false)
            }
        }

        viewModelScope.launch {
            if (!isBiometricPromptActive && authState.value.isAuthenticated && repo.securityManager.shouldPromptAppLock()) {
                _lockErrorMessage.value = null
                _appLocked.value = true
            }
            val u = authOrNull?.currentUser
            val s = repo.prefs.settingsFlow.first()
            if (u != null && s.activeFamilyId.isNotBlank() && s.activeRole != "OWNER") {
                val memberName = s.visitorName.ifBlank { u.displayName ?: "" }
                recordMemberEntryPresenceIfNeeded(
                    uid = u.uid,
                    familyId = s.activeFamilyId,
                    ownerUid = s.activeOwnerUid,
                    displayName = memberName,
                    role = s.activeRole,
                    syncMode = s.syncMode,
                    force = false
                )
            }
        }
    }

    private suspend fun recordMemberEntryPresenceIfNeeded(
        uid: String,
        familyId: String,
        ownerUid: String,
        displayName: String,
        role: String,
        syncMode: SyncMode,
        force: Boolean
    ) {
        if (uid.isBlank() || familyId.isBlank()) return
        if (role.equals("OWNER", ignoreCase = true)) return
        if (syncMode == SyncMode.OFFLINE_FROZEN) return
        val now = System.currentTimeMillis()
        if (!force && now - lastMemberPresenceRecordedAtMillis < 5 * 60_000L) return
        lastMemberPresenceRecordedAtMillis = now
        val resolvedName = displayName.trim().ifBlank {
            if (role.equals("VIEWER", ignoreCase = true)) "مشاهد" else "عضو"
        }
        runCatching { repo.recordVisitorActivityLocal(uid, resolvedName, role) }
        runCatching {
            repo.remote.recordActivity(
                familyId = familyId,
                ownerUid = ownerUid.ifBlank { uid },
                displayName = resolvedName,
                role = role
            )
        }
    }

    fun onEnterBackground() {
        viewModelScope.launch {
            repo.securityManager.recordBackgroundTimestamp()
        }
    }

    fun clearLockError() {
        _lockErrorMessage.value = null
    }

    fun unlockWithBiometric(activity: FragmentActivity) {
        if (isBiometricPromptActive) return
        _lockErrorMessage.value = null
        isBiometricPromptActive = true
        repo.securityManager.showBiometricPrompt(
            activity = activity,
            onSuccess = {
                isBiometricPromptActive = false
                _lockErrorMessage.value = null
                soundManager?.play(SoundEvent.BIOMETRIC_OK)
                _appLocked.value = false
            },
            onError = { msg ->
                isBiometricPromptActive = false
                _lockErrorMessage.value = msg
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                emitSnackbar("⚠️ $msg")
            },
            onCancelled = {
                isBiometricPromptActive = false
                _lockErrorMessage.value = "تم إلغاء التحقق بالبصمة"
            },
            onAttemptFailed = {
                _lockErrorMessage.value = "لم يتم التعرف على البصمة — حاول مجدداً"
            }
        )
    }

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            val lock = repo.securityManager.lockoutFlow.first()
            if (lock.isLocked()) {
                val msg = "🔒 مقفل لمدة ${lock.remainingMinutes()} دقيقة"
                _lockErrorMessage.value = msg
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                emitSnackbar(msg)
                return@launch
            }
            if (repo.securityManager.verifyLocalPin(pin)) {
                repo.securityManager.resetLockout()
                _lockErrorMessage.value = null
                soundManager?.play(SoundEvent.BIOMETRIC_OK)
                _appLocked.value = false
            } else {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val next = repo.securityManager.recordFailedAttempt()
                val msg = if (next.isLocked()) "🔒 تم القفل لمدة ${next.remainingMinutes()} دقيقة" else "❌ رمز PIN غير صحيح"
                _lockErrorMessage.value = msg
                emitSnackbar(msg)
            }
        }
    }

    fun verifyActionPinOrBiometric(activity: FragmentActivity?, pin: String?, onVerified: () -> Unit) {
        viewModelScope.launch {
            val lock = repo.securityManager.lockoutFlow.first()
            if (lock.isLocked()) {
                emitSnackbar("🔒 المحاولة موقوفة مؤقتًا لمدة ${lock.remainingMinutes()} دقيقة")
                return@launch
            }

            if (activity != null && repo.securityManager.isBiometricAvailable() && biometricEnabled.value) {
                isBiometricPromptActive = true
                repo.securityManager.showBiometricPrompt(
                    activity = activity,
                    title = "تأكيد العملية الحساسة",
                    subtitle = "تحقق من هويتك قبل حذف جميع البيانات",
                    onSuccess = {
                        isBiometricPromptActive = false
                        viewModelScope.launch {
                            repo.securityManager.resetLockout()
                            soundManager?.play(SoundEvent.BIOMETRIC_OK)
                            onVerified()
                        }
                    },
                    onError = { msg ->
                        isBiometricPromptActive = false
                        soundManager?.play(SoundEvent.LOGIN_FAIL)
                        emitSnackbar("⚠️ $msg")
                    },
                    onCancelled = {
                        isBiometricPromptActive = false
                        emitSnackbar("تم إلغاء التحقق بالبصمة")
                    }
                )
                return@launch
            }

            if (!repo.securityManager.hasLocalPin()) {
                emitSnackbar("🔐 لا يمكن تنفيذ الحذف قبل إعداد PIN أو تفعيل البصمة")
                return@launch
            }

            if (pin.isNullOrBlank()) {
                emitSnackbar("❌ يرجى إدخال رمز الأمان PIN أولاً")
                return@launch
            }

            if (repo.securityManager.verifyLocalPin(pin)) {
                repo.securityManager.resetLockout()
                soundManager?.play(SoundEvent.BIOMETRIC_OK)
                onVerified()
            } else {
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                val next = repo.securityManager.recordFailedAttempt()
                val message = if (next.isLocked()) {
                    "🔒 تم إيقاف المحاولات لمدة ${next.remainingMinutes()} دقيقة"
                } else {
                    "❌ رمز الأمان غير صحيح"
                }
                emitSnackbar(message)
            }
        }
    }

    // ---- Role Guard + Expense CRUD ----

    private suspend fun rejectIfViewerSuspend(
        message: String = "🔒 صلاحية المشاهد للعرض والاطلاع فقط — لا يمكن التعديل أو الحذف"
    ): Boolean {
        if (repo.prefs.settingsFlow.first().activeRole != "VIEWER") return false
        emitSnackbar(message)
        return true
    }

    private fun rejectIfViewerSync(): Boolean {
        if (settings.value.activeRole != "VIEWER") return false
        emitSnackbar("🔒 صلاحية المشاهد للعرض والاطلاع فقط — لا يمكن التعديل أو الحذف")
        return true
    }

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
        categoryGroup: String = "",
        onSuccess: () -> Unit = {}
    ) {
        if (_isSavingExpense.value || rejectIfViewerSync()) return
        _isSavingExpense.value = true
        viewModelScope.launch {
            try {
                if (rejectIfViewerSuspend()) return@launch
                val res = if (editingId == null) {
                    repo.addExpense(itemName, beneficiary, amountMinor, "YER", null, notes, spentAtMillis, attachmentUris, categoryGroup = categoryGroup)
                } else {
                    repo.updateExpense(editingId, itemName, beneficiary, amountMinor, "YER", null, notes, spentAtMillis, attachmentUris, categoryGroup = categoryGroup)
                }
                res.onSuccess {
                    soundManager?.play(if (editingId == null) SoundEvent.EXPENSE_ADDED else SoundEvent.EXPENSE_EDITED)
                    emitSnackbar(if (editingId == null) "✅ تم إضافة المصروف بنجاح!" else "✅ تم تحديث المصروف بنجاح!")
                    onSuccess()
                }.onFailure { err ->
                    emitSnackbar("⚠️ ${err.message ?: "تعذر حفظ المصروف"}")
                }
            } finally {
                _isSavingExpense.value = false
            }
        }
    }

    fun deleteExpenseWithUndo(id: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val batchId = repo.softDeleteExpenses(listOf(id))
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            _events.trySend(UiEvent.Snackbar("🗑️ تم الحذف! يمكنك التراجع خلال ثوانٍ", undoBatchId = batchId))
        }
    }

    fun deleteBatchWithUndo(ids: List<String>) {
        if (ids.isEmpty() || rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val batchId = repo.softDeleteExpenses(ids)
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            _events.trySend(UiEvent.Snackbar("🗑️ تم نقل ${ids.size} إلى السلة", undoBatchId = batchId))
        }
    }

    fun undoDeleteBatch(batchId: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val restored = repo.restoreDeleteBatch(batchId)
            soundManager?.play(SoundEvent.UNDO_RESTORE)
            emitSnackbar("↩️ تم استرجاع $restored عملية بنجاح")
        }
    }

    fun restoreExpense(id: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.restoreExpense(id)
            soundManager?.play(SoundEvent.UNDO_RESTORE)
            emitSnackbar("♻️ تم استرجاع المصروف")
        }
    }

    fun purgeExpenseForever(id: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.purgeExpenseForever(id)
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            emitSnackbar("🗑️ تم الحذف النهائي")
        }
    }

    fun emptyTrash() {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.emptyTrashForever()
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            emitSnackbar("🧹 تم تفريغ سلة المحذوفات بالكامل")
        }
    }

    fun deleteAllDataConfirmed() {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.deleteAllDataSafely()
            soundManager?.play(SoundEvent.EXPENSE_DELETED)
            emitSnackbar("🗑️ تم حذف جميع البيانات بعد إنشاء نسخة احتياطية تلقائية")
        }
    }

    fun loadFullYearDemoData() {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val count = runCatching { repo.loadFullYearDemoData() }.getOrElse { err ->
                emitSnackbar("⚠️ تعذر تحميل البيانات التجريبية: ${err.localizedMessage ?: "حاول مرة أخرى"}")
                return@launch
            }
            soundManager?.play(SoundEvent.EXPENSE_ADDED)
            emitSnackbar("✅ تم تحميل بيانات تجريبية لسنة كاملة ($count مصروفاً عبر 12 شهراً)")
        }
    }

    fun clearDemoDataOnly() {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val count = runCatching { repo.clearDemoDataOnly() }.getOrElse { err ->
                emitSnackbar("⚠️ تعذر حذف البيانات التجريبية: ${err.localizedMessage ?: "حاول مرة أخرى"}")
                return@launch
            }
            if (count > 0) {
                soundManager?.play(SoundEvent.EXPENSE_DELETED)
                emitSnackbar("🧹 تم حذف البيانات التجريبية فقط ($count سجل) مع بقاء مصاريفك الحقيقية")
            } else {
                emitSnackbar("لا توجد بيانات تجريبية محفوظة حالياً")
            }
        }
    }

    fun cropAttachment(att: AttachmentEntity, l: Float, t: Float, r: Float, b: Float) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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
    fun setPeriodFilter(p: PeriodFilter) {
        if (p != PeriodFilter.ALL && _dateRangeFilter.value.isActive) {
            _dateRangeFilter.value = DateRangeFilter()
        }
        _periodFilter.value = p
    }
    fun setDateRangeFilter(startMillis: Long?, endMillis: Long?) {
        val next = DateRangeFilter(startMillis, endMillis).normalized()
        _dateRangeFilter.value = next
        if (next.isActive) {
            _periodFilter.value = PeriodFilter.ALL
            if (settings.value.selectedMonthsSet.isNotEmpty()) {
                viewModelScope.launch { repo.prefs.setSelectedMonths(emptySet()) }
            }
        }
    }
    fun clearDateRangeFilter() {
        _dateRangeFilter.value = DateRangeFilter()
    }
    fun setSortOption(s: SortOption) { _sortOption.value = s }
    fun setBeneficiaryFilter(beneficiary: String?) { _selectedBeneficiary.value = beneficiary }
    fun setAmountFilter(filter: ExpenseAmountFilter) { _amountFilter.value = filter }
    fun resetAllExpenseFilters() {
        _searchQuery.value = ""
        _periodFilter.value = PeriodFilter.ALL
        _dateRangeFilter.value = DateRangeFilter()
        _selectedCategoryKeys.value = emptySet()
        _selectedBeneficiary.value = null
        _amountFilter.value = ExpenseAmountFilter.ALL
    }
    fun setExpenseDisplayMode(mode: ExpenseDisplayMode) {
        viewModelScope.launch { repo.prefs.setExpenseDisplayMode(mode) }
    }
    fun setChartKind(k: ChartKind) { _selectedChartKind.value = k }
    fun toggleShowHidden() { _showHiddenCategories.value = !_showHiddenCategories.value }

    fun toggleCategoryFilter(itemKey: String) {
        val cur = _selectedCategoryKeys.value.toMutableSet()
        if (itemKey in cur) cur.remove(itemKey) else cur.add(itemKey)
        _selectedCategoryKeys.value = cur
    }

    fun clearCategoryFilters() { _selectedCategoryKeys.value = emptySet() }

    fun toggleMonthSelection(ym: String) {
        _dateRangeFilter.value = DateRangeFilter()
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.resolveConflict(id, keepLocal)
            emitSnackbar(if (keepLocal) "✅ تم اعتماد النسخة المحلية" else "✅ تم اعتماد النسخة السحابية")
        }
    }

    fun mergeCategories(oldNames: List<String>, canonical: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val count = repo.mergeCategoryNames(oldNames, canonical)
            emitSnackbar("✨ تم دمج $count عملية تحت «$canonical»")
        }
    }

    fun ignoreCorrection(suggestion: SmartCorrectionSuggestion) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.ignoreCorrectionPair(suggestion.pairKey, suggestion.olderOrMinorName, suggestion.targetCanonicalName)
        }
    }

    fun removeDuplicates(group: DuplicateGroup, keepId: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val deleted = repo.deleteDuplicateCopies(keepId, group.items.map { it.id })
            emitSnackbar("🧹 تم حذف $deleted نسخة مكررة مع إبقاء النسخة المختارة")
        }
    }

    fun addReceivable(person: String, totalMinor: Long, type: ReceivableType, dueMillis: Long?, note: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.addReceivable(person, totalMinor, type, System.currentTimeMillis(), dueMillis, note)
            emitSnackbar("✅ تم حفظ السجل المالي")
        }
    }

    fun recordPayment(rec: ReceivableEntity, amountMinor: Long, note: String, attUri: Uri?, addExpense: Boolean) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.replyToNote(note, reply)
            emitSnackbar("💬 تم إرسال الرد")
        }
    }

    fun deleteNote(id: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.deleteNote(id)
            emitSnackbar("🗑️ تم حذف الملاحظة")
        }
    }
    fun deleteAllNotes() {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.deleteAllNotes()
            emitSnackbar("🧹 تم حذف جميع الملاحظات")
        }
    }

    fun addRecurring(itemName: String, ben: String, amountMinor: Long, freq: RecurrenceFreq) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.addRecurringTemplate(itemName, ben, amountMinor, freq)
            emitSnackbar("🔁 تم حفظ القالب المتكرر")
        }
    }

    fun logRecurringNow(t: RecurringTemplateEntity) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.recordAndAdvanceRecurringTemplate(t)
                .onSuccess {
                    soundManager?.play(SoundEvent.EXPENSE_ADDED)
                    emitSnackbar("✅ تم تسجيل «${t.itemName}» وتحديث الموعد القادم")
                }
                .onFailure { err -> emitSnackbar("⚠️ ${err.message ?: "تعذر تسجيل المصروف"}") }
        }
    }

    fun toggleRecurring(t: RecurringTemplateEntity) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.toggleRecurring(t)
        }
    }
    fun deleteRecurring(id: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.deleteRecurring(id)
            emitSnackbar("🗑️ تم حذف القالب المتكرر")
        }
    }
    // ---- Invites / Members / Viewer Feedback ----

    fun createInvite(role: String, maxUses: Int) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val s = repo.prefs.settingsFlow.first()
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.remote.revokeInvite(code).onSuccess { emitSnackbar("🚫 تم إلغاء الدعوة") }
        }
    }

    fun updateMemberRoleStatus(memberUid: String, role: String, status: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val fid = repo.prefs.settingsFlow.first().activeFamilyId
            if (fid.isNotBlank()) {
                repo.remote.updateMemberStatusAndRole(fid, memberUid, role, status)
                    .onSuccess { emitSnackbar("✅ تم تحديث صلاحيات العضو") }
            }
        }
    }

    fun submitViewerFeedback(rating: Int, comment: String) {
        viewModelScope.launch {
            repo.prefs.setViewerRated(true)
            _showViewerRatingDialog.value = false
            repo.submitFeedback(rating, comment)
            emitSnackbar("⭐ شكراً لتقييمك!")
        }
    }

    fun shareExpenseText(expense: ExpenseEntity) {
        val useArabic = settings.value.useArabicDigits
        val text = buildString {
            appendLine("🧾 تفاصيل مصروف — مصاريف العائلة")
            appendLine("البند: ${expense.itemName}")
            if (expense.categoryGroup.isNotBlank()) appendLine("الصنف: ${expense.categoryGroup}")
            appendLine("المبلغ: ${MoneyUtils.formatAmount(expense.amountMinor, useArabic)}")
            appendLine("المستفيد: ${expense.beneficiary}")
            appendLine("التاريخ: ${DateTimeUtils.formatOfficialArabicDate(expense.spentAt, useArabic)}")
            if (expense.notes.isNotBlank()) appendLine("ملاحظات: ${expense.notes}")
        }.trim()
        _events.trySend(UiEvent.ShareText("مشاركة مصروف: ${expense.itemName}", text))
    }

    // ---- Settings & Preferences ----

    fun setTheme(id: String) = viewModelScope.launch { repo.prefs.setTheme(id) }
    fun setDarkMode(dark: Boolean) = viewModelScope.launch { repo.prefs.setDarkMode(dark) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repo.prefs.setDynamicColor(enabled) }
    fun setFontScale(scale: Float) = viewModelScope.launch {
        if (settings.value.fontScaleLocked) return@launch
        repo.prefs.setFontScale(scale)
    }
    fun resetFontScale() = viewModelScope.launch {
        if (settings.value.fontScaleLocked) {
            emitSnackbar("🔒 حجم الخط مقفل — افتح القفل أولاً")
            return@launch
        }
        repo.prefs.setFontScale(1.0f)
        emitSnackbar("↩️ تم إعادة ضبط حجم الخط إلى 100%")
    }
    fun setFontScaleLocked(locked: Boolean) = viewModelScope.launch {
        repo.prefs.setFontScaleLocked(locked)
        emitSnackbar(if (locked) "🔒 تم قفل حجم الخط" else "🔓 تم فتح قفل حجم الخط")
    }
    fun setUiZoom(zoom: Float) = viewModelScope.launch {
        if (settings.value.uiZoomLocked) return@launch
        repo.prefs.setUiZoom(zoom)
    }
    fun resetUiZoom() = viewModelScope.launch {
        if (settings.value.uiZoomLocked) {
            emitSnackbar("🔒 تكبير الواجهة مقفل — افتح القفل أولاً")
            return@launch
        }
        repo.prefs.setUiZoom(1.0f)
        emitSnackbar("↩️ تم إعادة ضبط تكبير الواجهة إلى 100%")
    }
    fun setUiZoomLocked(locked: Boolean) = viewModelScope.launch {
        repo.prefs.setUiZoomLocked(locked)
        emitSnackbar(if (locked) "🔒 تم قفل تكبير الواجهة" else "🔓 تم فتح قفل تكبير الواجهة")
    }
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
        val trimmed = DateTimeUtils.toLatinDigits(time).trim()
        val match = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$").matchEntire(trimmed)
        if (match == null) {
            emitSnackbar("⚠️ صيغة الوقت غير صحيحة (مثال: 22:00)")
            return@launch
        }
        val normalized = "%02d:%02d".format(match.groupValues[1].toInt(), match.groupValues[2].toInt())
        repo.prefs.setReminderTime(normalized)
        val currentSettings = repo.prefs.settingsFlow.first()
        if (currentSettings.activeRole == "OWNER") {
            repo.syncOwnerFamilySettingsToCloud()
        }
        val formattedArabic = DailyNotificationContent.formatReminderTimeArabic(normalized, currentSettings.useArabicDigits)
        emitSnackbar("⏰ تم ضبط وقت الإشعار اليومي على $formattedArabic")
    }
    fun setSkipReminderToday(skip: Boolean) = viewModelScope.launch {
        if (rejectIfViewerSuspend()) return@launch
        repo.prefs.setSkipReminderToday(skip)
    }
    fun setDebugMode(enabled: Boolean) = viewModelScope.launch { repo.prefs.setDebugMode(enabled) }
    fun setMonthlyBudgetMajor(major: Long) = viewModelScope.launch {
        if (rejectIfViewerSuspend()) return@launch
        repo.prefs.setMonthlyBudgetMinor(major.coerceAtLeast(0L) * 100L)
        repo.syncOwnerFamilySettingsToCloud()
        emitSnackbar("💰 تم حفظ الميزانية الشهرية العامة")
    }
    fun setCustomTicker(text: String) = viewModelScope.launch {
        if (rejectIfViewerSuspend()) return@launch
        repo.prefs.setCustomTickerText(text.trim())
        repo.syncOwnerFamilySettingsToCloud()
        emitSnackbar("📢 تم تحديث نص الشريط المتحرك")
    }
    fun setDefaultCurrency(code: String) = viewModelScope.launch {
        if (rejectIfViewerSuspend()) return@launch
        repo.prefs.setDefaultCurrency("YER")
        repo.syncOwnerFamilySettingsToCloud()
    }
    fun setBlockViewers(blocked: Boolean) = viewModelScope.launch {
        if (rejectIfViewerSuspend()) return@launch
        repo.prefs.setBlockViewers(blocked)
        repo.syncOwnerFamilySettingsToCloud()
        emitSnackbar(if (blocked) "🚫 تم حظر وصول المشاهدين" else "✅ تم السماح بوصول المشاهدين")
    }
    fun toggleHiddenItem(itemKey: String) = viewModelScope.launch {
        if (rejectIfViewerSuspend()) return@launch
        repo.toggleHiddenItem(itemKey)
    }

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

    fun biometricUnavailableReason(): String = repo.securityManager.biometricUnavailableReason()

    fun isBiometricAvailable(): Boolean = repo.securityManager.isBiometricAvailable()

    fun testBiometricPrompt(activity: FragmentActivity) {
        if (isBiometricPromptActive) return
        isBiometricPromptActive = true
        repo.securityManager.showBiometricPrompt(
            activity = activity,
            title = "اختبار البصمة",
            subtitle = "ضع إصبعك أو استخدم قفل الجهاز للتأكد من جاهزية البصمة",
            onSuccess = {
                isBiometricPromptActive = false
                soundManager?.play(SoundEvent.BIOMETRIC_OK)
                emitSnackbar("✅ تم التحقق بالبصمة بنجاح")
            },
            onError = { msg ->
                isBiometricPromptActive = false
                soundManager?.play(SoundEvent.LOGIN_FAIL)
                emitSnackbar("⚠️ $msg")
            },
            onCancelled = {
                isBiometricPromptActive = false
            }
        )
    }

    fun setBiometricEnabled(enabled: Boolean, activity: FragmentActivity? = null) = viewModelScope.launch {
        if (!enabled) {
            repo.securityManager.setBiometricEnabled(false)
            emitSnackbar("تم تعطيل البصمة")
            return@launch
        }
        if (!repo.securityManager.isBiometricAvailable()) {
            emitSnackbar("⚠️ ${repo.securityManager.biometricUnavailableReason()}")
            return@launch
        }
        if (activity != null) {
            isBiometricPromptActive = true
            repo.securityManager.showBiometricPrompt(
                activity = activity,
                title = "تفعيل التحقق بالبصمة",
                subtitle = "أكّد هويتك بالبصمة لتفعيل القفل والعمليات الحساسة",
                onSuccess = {
                    isBiometricPromptActive = false
                    viewModelScope.launch {
                        repo.securityManager.setBiometricEnabled(true)
                        soundManager?.play(SoundEvent.BIOMETRIC_OK)
                        emitSnackbar("👆 تم التحقق وتفعيل البصمة بنجاح")
                    }
                },
                onError = { msg ->
                    isBiometricPromptActive = false
                    soundManager?.play(SoundEvent.LOGIN_FAIL)
                    emitSnackbar("⚠️ $msg")
                },
                onCancelled = {
                    isBiometricPromptActive = false
                    emitSnackbar("تم إلغاء تفعيل البصمة")
                }
            )
        } else {
            repo.securityManager.setBiometricEnabled(true)
            emitSnackbar("👆 تم تفعيل التحقق بالبصمة")
        }
    }
    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch {
        if (enabled && !repo.securityManager.hasValidUnlockCredential()) {
            emitSnackbar("🔐 أعد إعداد PIN من 4 إلى 12 رقمًا أو فعّل البصمة أولاً، ثم فعّل قفل التطبيق")
            return@launch
        }
        repo.securityManager.setAppLockEnabled(enabled)
        emitSnackbar(if (enabled) "🔒 تم تفعيل قفل التطبيق" else "🔓 تم تعطيل قفل التطبيق")
    }
    fun setFlagSecureEnabled(enabled: Boolean) = viewModelScope.launch { repo.securityManager.setFlagSecureEnabled(enabled) }

    /** True when the owner replaced the built-in manager password with a private one. */
    val hasCustomManagerRolePassword: StateFlow<Boolean> =
        repo.securityManager.hasCustomManagerRolePasswordFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val hasCustomViewerRolePassword: StateFlow<Boolean> =
        repo.securityManager.hasCustomViewerRolePasswordFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /**
     * Sets a private manager/viewer role password. The password is hashed with PBKDF2
     * and the digest is encrypted with the Android Keystore, so it stays on device.
     */
    fun setRolePassword(role: String, newPassword: String, currentPassword: String) = viewModelScope.launch {
        val isManager = role == "MANAGER"
        val verified = if (isManager) {
            repo.securityManager.verifyManagerRolePassword(currentPassword)
        } else {
            repo.securityManager.verifyViewerRolePassword(currentPassword)
        }
        if (!verified) {
            emitSnackbar("⚠️ كلمة المرور الحالية غير صحيحة")
            return@launch
        }
        val result = if (isManager) {
            repo.securityManager.setManagerRolePassword(newPassword)
        } else {
            repo.securityManager.setViewerRolePassword(newPassword)
        }
        emitSnackbar(
            result.fold(
                onSuccess = { "🔐 تم تحديث كلمة مرور ${if (isManager) "المدير" else "المشاهد"} بنجاح" },
                onFailure = { "⚠️ ${it.localizedMessage ?: "تعذر حفظ كلمة المرور"}" }
            )
        )
    }

    fun resetRolePasswordToDefault(role: String, currentPassword: String) = viewModelScope.launch {
        val isManager = role == "MANAGER"
        val verified = if (isManager) {
            repo.securityManager.verifyManagerRolePassword(currentPassword)
        } else {
            repo.securityManager.verifyViewerRolePassword(currentPassword)
        }
        if (!verified) {
            emitSnackbar("⚠️ كلمة المرور الحالية غير صحيحة")
            return@launch
        }
        if (isManager) repo.securityManager.clearManagerRolePassword()
        else repo.securityManager.clearViewerRolePassword()
        emitSnackbar("♻️ تمت استعادة كلمة المرور الافتراضية — يُنصح بتعيين كلمة خاصة بك")
    }
    fun saveLocalPin(pin: String) = viewModelScope.launch {
        if (pin.length !in 4..12 || !pin.all(Char::isDigit)) {
            emitSnackbar("⚠️ يجب أن يتكون رمز PIN من 4 إلى 12 رقمًا")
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

    private fun currentScopePeriodLabel(): String {
        val dr = _dateRangeFilter.value
        return if (dr.isActive) dr.formatLabel(settings.value.useArabicDigits) else _periodFilter.value.arabicLabel
    }

    fun shareWhatsAppReport() {
        val list = filteredExpenses.value
        if (list.isEmpty()) {
            emitSnackbar("⚠️ لا توجد مصاريف للمشاركة في النطاق الحالي")
            return
        }
        val period = currentScopePeriodLabel()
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
                    repo.exportPdfToStream(out, currentScopePeriodLabel(), list, settings.value.useArabicDigits)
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
        if (rejectIfViewerSync()) return
        val prev = _importPreview.value ?: return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            runCatching {
                val maxBytes = 16 * 1024 * 1024
                val rawBytes = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes) {
                            error("حجم ملف النسخة يتجاوز الحد المسموح (16 ميجابايت)")
                        }
                        out.write(buf, 0, n)
                    }
                    out.toString(Charsets.UTF_8.name())
                } ?: error("تعذر فتح الملف")
                repo.restoreFromJsonOrLegacy(rawBytes, password)
            }.onSuccess { report ->
                _migrationReport.value = report
                emitSnackbar("✅ تم استعادة ${report.expensesImported} مصروف")
            }.onFailure { err ->
                emitSnackbar("⚠️ ${err.message ?: "تعذر فك الملف أو استعادته"}")
            }
        }
    }

    fun migrateFromLegacyRtdbUrl(url: String) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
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

    fun clearErrorLogs() {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.db.syncAndDiagnosticsDao().clearErrorLogs()
        }
    }

    fun clearActivityLogs() {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.db.auditAndActivityDao().clearActivityLogs()
        }
    }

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
            emitSnackbar("⚠️ اكتب طلبك أو سؤالك أولاً")
            return
        }
        if (_aiUiState.value is AiUiState.Loading) return

        val sessionId = _activeAiSessionId.value ?: java.util.UUID.randomUUID().toString().also {
            _activeAiSessionId.value = it
        }
        val historyPairs = _aiMessages.value.map { (if (it.isUser) "المستخدم" else "المساعد") to it.text }
        _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = true, text = clean)
        persistActiveAiSession(sessionId, _aiMessages.value)
        _aiUiState.value = AiUiState.Loading
        _pendingAiProposal.value = null

        val workspaceSummary = buildAiWorkspaceSummary(currentSettings)

        viewModelScope.launch {
            aiService.requestCustomization(clean, currentSettings, historyPairs, workspaceSummary)
                .onSuccess { proposal ->
                    _aiUiState.value = AiUiState.Success(proposal)
                    val updatedMsgs = _aiMessages.value + AiChatMessage(
                        isUser = false,
                        text = proposal.replyArabic,
                        summaryBullets = proposal.summaryBullets,
                        aiStudioPrompt = proposal.aiStudioPrompt
                    )
                    _aiMessages.value = updatedMsgs
                    persistActiveAiSession(sessionId, updatedMsgs)
                    if (proposal.mode == AiResponseMode.APP_CUSTOMIZE && proposal.patch != null) {
                        _pendingAiProposal.value = proposal
                    }
                }
                .onFailure { err ->
                    val errMsg = err.localizedMessage ?: "تعذر الاتصال بالذكاء الاصطناعي"
                    _aiUiState.value = AiUiState.Error(errMsg)
                    val updatedMsgs = _aiMessages.value + AiChatMessage(
                        isUser = false,
                        text = "⚠️ $errMsg"
                    )
                    _aiMessages.value = updatedMsgs
                    persistActiveAiSession(sessionId, updatedMsgs)
                }
        }
    }

    private fun persistActiveAiSession(sessionId: String, msgs: List<AiChatMessage>) {
        if (msgs.isEmpty()) return
        val firstUserTitle = msgs.firstOrNull { it.isUser }?.text?.trim()?.take(40).orEmpty()
            .ifBlank { "محادثة ذكية" }
        val session = AiConversationSession(
            id = sessionId,
            title = firstUserTitle,
            updatedAtMillis = System.currentTimeMillis(),
            messages = msgs
        )
        viewModelScope.launch(Dispatchers.IO) {
            _aiSessions.value = aiHistoryStore.upsertSession(session)
        }
    }

    private fun buildAiWorkspaceSummary(currentSettings: AppUserSettings): String {
        val active = allActiveExpenses.value
        val scoped = scopedExpenses.value
        val useArabic = currentSettings.useArabicDigits
        val currentYm = DateTimeUtils.yearMonthKey(System.currentTimeMillis())
        val currentMonthTotal = active.filter { DateTimeUtils.yearMonthKey(it.spentAt) == currentYm }.sumOf { it.amountMinor }
        val totalScoped = scoped.sumOf { it.amountMinor }

        val topItems = scoped.groupBy { it.itemName.ifBlank { "بند" } }
            .entries
            .map { (name, list) -> Triple(name, list.sumOf { it.amountMinor }, list.size) }
            .sortedByDescending { it.second }
            .take(5)
            .joinToString(" | ") { (n, sum, cnt) -> "$n: ${MoneyUtils.formatAmount(sum, useArabic)} ($cnt)" }
            .ifBlank { "لا يوجد" }

        val topSubCats = scoped.groupBy {
            it.categoryGroup.trim().ifBlank { CategoryIconMapper.inferCategoryGroup(it.itemName) }
        }.entries
            .map { (cat, list) -> cat to list.sumOf { it.amountMinor } }
            .sortedByDescending { it.second }
            .take(5)
            .joinToString(" | ") { (c, sum) -> "$c: ${MoneyUtils.formatAmount(sum, useArabic)}" }
            .ifBlank { "لا يوجد" }

        val totalReceivablesRemaining = receivables.value.sumOf { rec ->
            val paid = payments.value.filter { it.receivableId == rec.id }.sumOf { it.amountMinor }
            (rec.totalMinor - paid).coerceAtLeast(0L)
        }

        return buildString {
            appendLine("- إجمالي النطاق المحدد: ${MoneyUtils.formatAmount(totalScoped, useArabic)} (${scoped.size} عملية)")
            appendLine("- مصاريف الشهر الحالي ($currentYm): ${MoneyUtils.formatAmount(currentMonthTotal, useArabic)}")
            appendLine("- عدد كل المصاريف النشطة: ${active.size} | عدد البنود: ${scoped.map { it.itemKey }.distinct().size}")
            appendLine("- أعلى 5 بنود: $topItems")
            appendLine("- أعلى 5 أصناف: $topSubCats")
            appendLine("- إجمالي الديون والمستحقات المتبقية: ${MoneyUtils.formatAmount(totalReceivablesRemaining, useArabic)}")
            appendLine("- الملاحظات المسجلة: ${notes.value.size} | أعضاء العائلة: ${familyMembers.value.size}")
        }.trim()
    }

    fun applyPendingAiProposal() {
        val proposal = _pendingAiProposal.value ?: return
        val patch = proposal.patch ?: return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val prev = repo.prefs.settingsFlow.first()
            if (prev.activeRole == "VIEWER") return@launch
            _lastAiUndoSnapshot.value = prev
            val isOwnerOrLocal = prev.activeRole == "OWNER" || (prev.activeFamilyId.isBlank() && prev.activeRole != "VIEWER")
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
            patch.fontScale?.let { if (!prev.fontScaleLocked) repo.prefs.setFontScale(it) }
            patch.uiZoom?.let { if (!prev.uiZoomLocked) repo.prefs.setUiZoom(it) }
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
        if (rejectIfViewerSync()) return
        val snap = _lastAiUndoSnapshot.value ?: return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.prefs.restoreCustomizationSnapshot(snap)
            if (snap.activeRole == "OWNER" || (snap.activeFamilyId.isBlank() && snap.activeRole != "VIEWER")) {
                repo.syncOwnerFamilySettingsToCloud()
            }
            _lastAiUndoSnapshot.value = null
            emitSnackbar("↩️ تم التراجع عن آخر تعديل بالذكاء الاصطناعي")
        }
    }

    fun clearAiConversation() {
        _activeAiSessionId.value = null
        _aiMessages.value = emptyList()
        _pendingAiProposal.value = null
        _aiUiState.value = AiUiState.Idle
    }

    fun startNewAiSession() {
        clearAiConversation()
    }

    fun loadAiSession(sessionId: String) {
        val session = _aiSessions.value.firstOrNull { it.id == sessionId } ?: return
        _activeAiSessionId.value = session.id
        _aiMessages.value = session.messages
        _pendingAiProposal.value = null
        _aiUiState.value = AiUiState.Idle
    }

    fun deleteAiSession(sessionId: String) {
        if (_activeAiSessionId.value == sessionId) {
            clearAiConversation()
        }
        viewModelScope.launch(Dispatchers.IO) {
            _aiSessions.value = aiHistoryStore.deleteSession(sessionId)
        }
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
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            val current = repo.prefs.settingsFlow.first()
            val updated = current.customQuickButtons.filterNot { it.id == buttonId }
            repo.prefs.setCustomQuickButtons(updated)
            emitSnackbar("🗑️ تم حذف الزر المخصص")
        }
    }

    fun setContinuousExpenseEntry(enabled: Boolean) {
        if (rejectIfViewerSync()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.prefs.setContinuousExpenseEntry(enabled)
            emitSnackbar(
                if (enabled) "⚡ تم تفعيل مواصلة إضافة المصاريف المتتالية"
                else "تم إيقاف وضع مواصلة إضافة المصاريف"
            )
        }
    }

    fun addFieldShortcut(fieldKey: String, value: String) {
        if (rejectIfViewerSync()) return
        val trimmed = value.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.prefs.addCustomFieldShortcut(fieldKey, trimmed)
            soundManager?.play(SoundEvent.TAP)
            emitSnackbar("✅ تم حفظ الاختصار «$trimmed»")
        }
    }

    fun removeOrHideFieldShortcut(fieldKey: String, value: String, isCustom: Boolean) {
        if (rejectIfViewerSync()) return
        val trimmed = value.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            if (rejectIfViewerSuspend()) return@launch
            repo.prefs.removeOrHideFieldShortcut(fieldKey, trimmed, isCustom)
            soundManager?.play(SoundEvent.TAP)
            emitSnackbar(if (isCustom) "🗑️ تم حذف الاختصار «$trimmed»" else "تم إخفاء الاختصار «$trimmed»")
        }
    }

    fun checkForUpdates(isManual: Boolean = true) {
        val currentState = _updateState.value
        if (currentState is AppUpdateState.Checking ||
            currentState is AppUpdateState.Downloading ||
            currentState is AppUpdateState.Verifying
        ) {
            if (isManual && currentState !is AppUpdateState.Checking) {
                _showUpdateDialog.value = true
            }
            return
        }

        viewModelScope.launch {
            _updateState.value = AppUpdateState.Checking(isManual = isManual)
            when (val res = appUpdateManager.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateState.value = AppUpdateState.Available(
                        release = res.release,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
                        checkedAtMillis = System.currentTimeMillis()
                    )
                    _showUpdateDialog.value = true
                }
                UpdateCheckResult.AlreadyUpToDate -> {
                    _updateState.value = AppUpdateState.UpToDate(
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
                        checkedAtMillis = System.currentTimeMillis()
                    )
                    if (isManual) {
                        emitSnackbar("✅ التطبيق على أحدث إصدار (${BuildConfig.VERSION_NAME})")
                    }
                }
                UpdateCheckResult.NoReleasePublishedYet -> {
                    _updateState.value = AppUpdateState.UpToDate(
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
                        checkedAtMillis = System.currentTimeMillis()
                    )
                    if (isManual) {
                        emitSnackbar("ℹ️ لا توجد إصدارات منشورة بعد على GitHub Releases")
                    }
                }
                is UpdateCheckResult.Failed -> {
                    _updateState.value = AppUpdateState.Error(
                        message = res.message,
                        release = null,
                        isManual = isManual
                    )
                    if (isManual) {
                        emitSnackbar("⚠️ ${res.message}")
                    }
                }
            }
        }
    }

    fun startUpdateDownload(overrideRelease: AppUpdateInfo? = null) {
        val release = overrideRelease ?: when (val st = _updateState.value) {
            is AppUpdateState.Available -> st.release
            is AppUpdateState.Error -> st.release
            else -> null
        } ?: return

        viewModelScope.launch {
            _showUpdateDialog.value = true
            _updateState.value = AppUpdateState.Downloading(
                release = release,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = release.sizeBytes
            )
            val result = appUpdateManager.downloadAndVerifyUpdate(
                release = release,
                onProgress = { pct, downloaded, total ->
                    _updateState.value = AppUpdateState.Downloading(
                        release = release,
                        progressPercent = pct,
                        downloadedBytes = downloaded,
                        totalBytes = total
                    )
                },
                onVerifying = {
                    _updateState.value = AppUpdateState.Verifying(release)
                }
            )
            result.onSuccess { apkFile ->
                val needsPermission = !AppUpdateSecurity.canRequestPackageInstalls(appContext)
                _updateState.value = AppUpdateState.ReadyToInstall(
                    release = release,
                    apkFile = apkFile,
                    needsUnknownSourcesPermission = needsPermission
                )
            }.onFailure { err ->
                _updateState.value = AppUpdateState.Error(
                    message = err.localizedMessage ?: "تعذر تنزيل التحديث أو التحقق منه.",
                    release = release,
                    isManual = true
                )
            }
        }
    }

    fun refreshInstallPermissionState() {
        val st = _updateState.value
        if (st is AppUpdateState.ReadyToInstall) {
            val needsPermission = !AppUpdateSecurity.canRequestPackageInstalls(appContext)
            if (needsPermission != st.needsUnknownSourcesPermission) {
                _updateState.value = st.copy(needsUnknownSourcesPermission = needsPermission)
            }
        }
    }

    fun launchApkInstaller(context: Context): Boolean {
        val st = _updateState.value as? AppUpdateState.ReadyToInstall ?: return false
        return try {
            val hostActivity = context.findFragmentActivity() as? MainActivity
            if (hostActivity != null) {
                val started = hostActivity.installDownloadedUpdate(st.apkFile)
                _updateState.value = st.copy(
                    needsUnknownSourcesPermission = !AppUpdateSecurity.canRequestPackageInstalls(context)
                )
                started
            } else if (!AppUpdateSecurity.canRequestPackageInstalls(context)) {
                _updateState.value = st.copy(needsUnknownSourcesPermission = true)
                context.startActivity(AppUpdateSecurity.buildManageUnknownSourcesIntent(context))
                emitSnackbar("يرجى تفعيل السماح بتثبيت التطبيقات ثم العودة للضغط على تثبيت الآن")
                false
            } else {
                _updateState.value = st.copy(needsUnknownSourcesPermission = false)
                context.startActivity(AppUpdateSecurity.buildInstallApkIntent(context, st.apkFile))
                true
            }
        } catch (e: Exception) {
            emitSnackbar("⚠️ تعذر فتح مثبت Android: ${e.localizedMessage ?: "خطأ غير متوقع"}")
            false
        }
    }

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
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
