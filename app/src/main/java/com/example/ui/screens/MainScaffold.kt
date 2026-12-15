package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.CustomQuickButton
import com.example.core.common.MoneyUtils
import com.example.core.database.BudgetChangeSource
import com.example.core.database.ExpenseEntity
import com.example.core.update.AppUpdateState
import com.example.domain.BudgetCalculator
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.ConflictResolutionDialog
import com.example.ui.components.DateRangeFilterDialog
import com.example.ui.components.FloatingCopyrightStamp
import com.example.ui.components.ImportPreviewDialog
import com.example.ui.components.InteractiveIntroDialog
import com.example.ui.components.MarqueeTickerBar
import com.example.ui.components.MigrationReportDialog
import com.example.ui.components.SecurityStatementDialog
import com.example.ui.components.SharedBudgetImportDialog
import com.example.ui.components.SmartCalculatorDialog
import com.example.ui.components.SuccessCheckmarkOverlay
import com.example.ui.components.SyncProgressBanner
import com.example.ui.components.SyncReminderDialog
import com.example.ui.components.ViewerRatingDialog
import com.example.ui.components.pressScale
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionTokens
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiEvent
import com.example.ui.icons.AppIcons

enum class MainTab(val index: Int) {
    HOME(0),
    EXPENSES(1),
    CATEGORIES(2),
    REPORTS(3),
    MORE(4)
}

@Composable
fun MainAppRoot(
    vm: MainViewModel,
    initialOpenAdd: Boolean = false,
    initialOpenExpenses: Boolean = false,
    shortcutAction: String? = null,
    shortcutSeq: Int = 0
) {
    val context = LocalContext.current
    val splashDone by vm.splashDone.collectAsStateWithLifecycle()
    val authState by vm.authState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lockout by vm.lockoutState.collectAsStateWithLifecycle()
    val appLocked by vm.appLocked.collectAsStateWithLifecycle()
    val lockErrorMessage by vm.lockErrorMessage.collectAsStateWithLifecycle()
    val biometricEnabled by vm.biometricEnabled.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val showUpdateDialog by vm.showUpdateDialog.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshInstallPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasCloudWorkspace = !authState.firebaseUid.isNullOrBlank() &&
        (authState.isOfflineLocalMode || settings.activeFamilyId.isNotBlank())
    val hasVerifiedSecretLocal = authState.isSecretSingleUserMode

    when {
        !splashDone || !authState.initialized -> {
            SplashScreen()
        }
        !hasCloudWorkspace && !hasVerifiedSecretLocal -> {
            AuthAndJoinScreen(
                authState = authState,
                lockoutState = lockout,
                activeFamilyId = settings.activeFamilyId,
                onGoogleSignIn = vm::onGoogleSignInClicked,
                onCreateFamily = vm::createNewFamily,
                onViewerLogin = vm::enterAsViewer,
                onContinueOffline = vm::continueOfflineLocalMode,
                onSecretSingleUserLogin = vm::unlockSecretSingleUserMode,
                onJoinByInvite = vm::joinFamilyByInviteCode,
                onSignOut = vm::signOut
            )
        }
        settings.activeRole == "VIEWER" && settings.blockViewers -> {
            BlockedViewersScreen(onSignOut = { vm.signOut(context) })
        }
        appLocked -> {
            AppLockOverlayScreen(
                biometricEnabled = biometricEnabled,
                lockoutState = lockout,
                lockErrorMessage = lockErrorMessage,
                onUnlockWithPin = vm::unlockWithPin,
                onUnlockWithBiometric = vm::unlockWithBiometric
            )
        }
        else -> {
            AuthenticatedMainContent(
                vm = vm,
                initialOpenAdd = initialOpenAdd,
                initialOpenExpenses = initialOpenExpenses,
                shortcutAction = shortcutAction,
                shortcutSeq = shortcutSeq
            )
        }
    }

    if (splashDone && authState.initialized && showUpdateDialog) {
        AppUpdateDialog(
            state = updateState,
            onDownloadClick = { vm.startUpdateDownload() },
            onInstallOrGrantPermissionClick = { vm.launchApkInstaller(context) },
            onRetryClick = {
                val release = (updateState as? AppUpdateState.Error)?.release
                if (release != null) {
                    vm.startUpdateDownload(release)
                } else {
                    vm.checkForUpdates(isManual = true)
                }
            },
            onDismiss = vm::dismissUpdateDialog
        )
    }
}

@Composable
internal fun AuthenticatedMainContent(
    vm: MainViewModel,
    initialOpenAdd: Boolean,
    initialOpenExpenses: Boolean,
    shortcutAction: String? = null,
    shortcutSeq: Int = 0
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val authState by vm.authState.collectAsStateWithLifecycle()
    val conflictExpenses by vm.conflictExpenses.collectAsStateWithLifecycle()
    val syncProgress by vm.syncProgress.collectAsStateWithLifecycle()
    val dateRangeFilter by vm.dateRangeFilter.collectAsStateWithLifecycle()

    val importPreview by vm.importPreview.collectAsStateWithLifecycle()
    val migrationReport by vm.migrationReport.collectAsStateWithLifecycle()
    val incomingBudget by vm.incomingBudgetPayload.collectAsStateWithLifecycle()

    val showSecurityDialog by vm.showSecurityDialog.collectAsStateWithLifecycle()
    val showSyncReminder by vm.showSyncReminderDialog.collectAsStateWithLifecycle()
    val showIntro by vm.showInteractiveIntro.collectAsStateWithLifecycle()
    val showViewerRating by vm.showViewerRatingDialog.collectAsStateWithLifecycle()
    val biometricEnabled by vm.biometricEnabled.collectAsStateWithLifecycle()
    val appLockEnabled by vm.appLockEnabled.collectAsStateWithLifecycle()
    val flagSecureEnabled by vm.flagSecureEnabled.collectAsStateWithLifecycle()
    val isSavingExpense by vm.isSavingExpense.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(if (initialOpenExpenses) MainTab.EXPENSES else MainTab.HOME) }
    var reportsInitialTab by remember { mutableIntStateOf(0) }
    var showAddSheet by remember { mutableStateOf(initialOpenAdd) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var prefillQuickButton by remember { mutableStateOf<CustomQuickButton?>(null) }
    var prefillAmountMinor by remember { mutableStateOf<Long?>(null) }
    var prefillItemName by remember { mutableStateOf<String?>(null) }
    var continuousSaveSeq by remember { mutableIntStateOf(0) }
    var showCalculatorDialog by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var aiInitialPrompt by remember { mutableStateOf<String?>(null) }
    var detailExpenseId by remember { mutableStateOf<String?>(null) }
    var detailCategoryKey by remember { mutableStateOf<String?>(null) }
    var moreSubRoute by remember { mutableStateOf(MoreSubRoute.MENU) }
    var returnToSettingsFromSound by remember { mutableStateOf(false) }
    val dashboardListState = rememberLazyListState()
    val expensesListState = rememberLazyListState()
    val categoriesListState = rememberLazyListState()
    val reportsListState = rememberLazyListState()
    val moreMenuListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    var showConflictsDialog by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var isFabCollapsed by remember { mutableStateOf(false) }
    var showSaveSuccessOverlay by remember { mutableStateOf(false) }
    var saveSuccessMessage by remember { mutableStateOf("تم الحفظ بنجاح") }

    val reduceMotion = LocalReduceMotion.current
    val snackbarHostState = remember { SnackbarHostState() }
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(currentTab) {
        isFabCollapsed = false
    }

    LaunchedEffect(shortcutSeq) {
        if (shortcutSeq > 0) {
            when (shortcutAction) {
                "ADD_EXPENSE" -> {
                    if (settings.activeRole != "VIEWER") {
                        editingExpense = null
                        prefillQuickButton = null
                        showAddSheet = true
                    }
                }
                "VIEW_EXPENSES" -> {
                    detailExpenseId = null
                    detailCategoryKey = null
                    currentTab = MainTab.EXPENSES
                }
            }
        }
    }

    val isAmbientEligible = detailExpenseId == null &&
        detailCategoryKey == null &&
        (currentTab == MainTab.HOME || currentTab == MainTab.REPORTS)
    LaunchedEffect(isAmbientEligible) {
        sound?.setAmbientScreenEligible(isAmbientEligible)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> {
                    val res = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.undoBatchId != null) "تراجع" else null,
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed && event.undoBatchId != null) {
                        vm.undoDeleteBatch(event.undoBatchId)
                    }
                }
                is UiEvent.ShareText -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, event.title))
                    }.onFailure {
                        Toast.makeText(context, "لا يوجد تطبيق متاح للمشاركة", Toast.LENGTH_SHORT).show()
                    }
                }
                is UiEvent.ShareFile -> {
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", event.file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = event.mimeType
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, event.title))
                    }.onFailure {
                        Toast.makeText(context, "لا يوجد تطبيق متاح لفتح أو مشاركة الملف", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    // Sub-screen navigation & Double-back exit
    BackHandler {
        when {
            detailExpenseId != null -> detailExpenseId = null
            detailCategoryKey != null -> detailCategoryKey = null
            currentTab == MainTab.MORE && moreSubRoute != MoreSubRoute.MENU -> {
                if (moreSubRoute == MoreSubRoute.SOUND && returnToSettingsFromSound) {
                    returnToSettingsFromSound = false
                    moreSubRoute = MoreSubRoute.SETTINGS
                } else {
                    returnToSettingsFromSound = false
                    moreSubRoute = MoreSubRoute.MENU
                }
            }
            currentTab != MainTab.HOME -> currentTab = MainTab.HOME
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    (context as? android.app.Activity)?.finish()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, "اضغط مرة أخرى للخروج", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val canEdit = settings.activeRole != "VIEWER"
    val isOwnerOrLocal = settings.activeRole == "OWNER" || (settings.activeFamilyId.isBlank() && canEdit)

    LaunchedEffect(canEdit) {
        if (!canEdit) {
            showAddSheet = false
            showAiSheet = false
            if (moreSubRoute in setOf(
                    MoreSubRoute.RECURRING,
                    MoreSubRoute.CLEANUP,
                    MoreSubRoute.IMPORT_EXPORT,
                    MoreSubRoute.TRASH,
                    MoreSubRoute.MEMBERS
                )
            ) {
                moreSubRoute = MoreSubRoute.MENU
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val gridColumns = if (useRail) 3 else 2

    Box(modifier = Modifier.fillMaxSize()) {

    if (currentTab == MainTab.MORE && moreSubRoute != MoreSubRoute.MENU) {
        when (moreSubRoute) {
            MoreSubRoute.RECEIVABLES -> {
                val receivables by vm.receivables.collectAsStateWithLifecycle()
                val payments by vm.payments.collectAsStateWithLifecycle()
                ReceivablesScreen(
                    receivables = receivables,
                    payments = payments,
                    canEdit = canEdit,
                    canDelete = isOwnerOrLocal,
                    useArabicDigits = settings.useArabicDigits,
                    onBack = { moreSubRoute = MoreSubRoute.MENU },
                    onAddReceivable = vm::addReceivable,
                    onRecordPayment = vm::recordPayment,
                    onDeleteReceivable = vm::deleteReceivable,
                    onMessage = vm::emitSnackbar
                )
            }
            MoreSubRoute.NOTES -> {
                val notes by vm.notes.collectAsStateWithLifecycle()
                NotesScreen(
                    notes = notes,
                    isOwner = isOwnerOrLocal,
                    useArabicDigits = settings.useArabicDigits,
                    onBack = { moreSubRoute = MoreSubRoute.MENU },
                    onAddNote = { t, type -> vm.addNote(t, type) },
                    onReplyNote = vm::replyNote,
                    onDeleteNote = vm::deleteNote,
                    onDeleteAll = vm::deleteAllNotes,
                    onMessage = vm::emitSnackbar
                )
            }
            MoreSubRoute.THEMES -> ThemesGalleryScreen(
                settings = settings,
                onSelectTheme = vm::setTheme,
                onToggleDark = vm::setDarkMode,
                onToggleDynamic = vm::setDynamicColor,
                onBack = { moreSubRoute = MoreSubRoute.MENU }
            )
            MoreSubRoute.SOUND -> SoundSettingsScreen(
                vm = vm,
                settings = settings,
                onBack = {
                    if (returnToSettingsFromSound) {
                        returnToSettingsFromSound = false
                        moreSubRoute = MoreSubRoute.SETTINGS
                    } else {
                        moreSubRoute = MoreSubRoute.MENU
                    }
                }
            )
            MoreSubRoute.CLEANUP -> {
                val duplicateGroups by vm.duplicateGroups.collectAsStateWithLifecycle()
                val smartCorrections by vm.smartCorrections.collectAsStateWithLifecycle()
                val categories by vm.categoryAggregations.collectAsStateWithLifecycle()
                SmartCleanupScreen(
                    duplicateGroups = duplicateGroups,
                    suggestions = smartCorrections,
                    categories = categories,
                    useArabicDigits = settings.useArabicDigits,
                    onBack = { moreSubRoute = MoreSubRoute.MENU },
                    onRemoveDupes = vm::removeDuplicates,
                    onMergeSuggestion = { sug -> vm.mergeCategories(listOf(sug.olderOrMinorName), sug.targetCanonicalName) },
                    onIgnoreSuggestion = vm::ignoreCorrection,
                    onManualMerge = vm::mergeCategories,
                    onMessage = vm::emitSnackbar
                )
            }
            MoreSubRoute.IMPORT_EXPORT -> ImportExportBackupScreen(
                vm = vm,
                dateRangeFilter = dateRangeFilter,
                onOpenDateRangePicker = { showDateRangeDialog = true },
                onClearDateRange = vm::clearDateRangeFilter,
                onBack = { moreSubRoute = MoreSubRoute.MENU }
            )
            MoreSubRoute.TRASH -> {
                val deletedExpenses by vm.deletedExpenses.collectAsStateWithLifecycle()
                TrashScreen(
                    deletedExpenses = deletedExpenses,
                    useArabicDigits = settings.useArabicDigits,
                    displayMode = settings.expenseDisplayMode,
                    gridColumns = gridColumns,
                    onDisplayModeChange = vm::setExpenseDisplayMode,
                    onBack = { moreSubRoute = MoreSubRoute.MENU },
                    onRestore = vm::restoreExpense,
                    onPurge = vm::purgeExpenseForever,
                    onEmptyAll = vm::emptyTrash
                )
            }
            MoreSubRoute.MEMBERS -> {
                val members by vm.familyMembers.collectAsStateWithLifecycle()
                val invites by vm.familyInvites.collectAsStateWithLifecycle()
                MembersAndInvitesScreen(
                    members = members,
                    invites = invites,
                    onBack = { moreSubRoute = MoreSubRoute.MENU },
                    onCreateInvite = vm::createInvite,
                    onRevokeInvite = vm::revokeInvite,
                    onUpdateMember = vm::updateMemberRoleStatus
                )
            }
            MoreSubRoute.LOGS -> {
                val diagnostics by vm.diagnosticsResults.collectAsStateWithLifecycle()
                val diagnosticsRunning by vm.diagnosticsRunning.collectAsStateWithLifecycle()
                val errorLogs by vm.errorLogs.collectAsStateWithLifecycle()
                val activityLogs by vm.activityLogs.collectAsStateWithLifecycle()
                val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
                val feedbackList by vm.feedbackList.collectAsStateWithLifecycle()
                LogsAndDiagnosticsScreen(
                    mode = "LOGS",
                    diagnostics = diagnostics,
                    isRunning = diagnosticsRunning,
                    errorLogs = errorLogs,
                    activityLogs = activityLogs,
                    auditLogs = auditLogs,
                    feedbackList = feedbackList,
                    showFeedbackTab = isOwnerOrLocal,
                    onRunDiagnostics = vm::runDiagnostics,
                    onClearErrors = vm::clearErrorLogs,
                    onClearActivity = vm::clearActivityLogs,
                    onBack = { moreSubRoute = MoreSubRoute.MENU }
                )
            }
            MoreSubRoute.DIAGNOSTICS -> {
                val diagnostics by vm.diagnosticsResults.collectAsStateWithLifecycle()
                val diagnosticsRunning by vm.diagnosticsRunning.collectAsStateWithLifecycle()
                val errorLogs by vm.errorLogs.collectAsStateWithLifecycle()
                val activityLogs by vm.activityLogs.collectAsStateWithLifecycle()
                val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
                val feedbackList by vm.feedbackList.collectAsStateWithLifecycle()
                LogsAndDiagnosticsScreen(
                    mode = "DIAGNOSTICS",
                    diagnostics = diagnostics,
                    isRunning = diagnosticsRunning,
                    errorLogs = errorLogs,
                    activityLogs = activityLogs,
                    auditLogs = auditLogs,
                    feedbackList = feedbackList,
                    showFeedbackTab = isOwnerOrLocal,
                    onRunDiagnostics = vm::runDiagnostics,
                    onClearErrors = vm::clearErrorLogs,
                    onClearActivity = vm::clearActivityLogs,
                    onBack = { moreSubRoute = MoreSubRoute.MENU }
                )
            }
            MoreSubRoute.RECURRING -> {
                val recurringTemplates by vm.recurringTemplates.collectAsStateWithLifecycle()
                RecurringExpensesScreen(
                    templates = recurringTemplates,
                    useArabicDigits = settings.useArabicDigits,
                    onAddRecurring = vm::addRecurring,
                    onLogNow = vm::logRecurringNow,
                    onToggleRecurring = vm::toggleRecurring,
                    onDeleteRecurring = vm::deleteRecurring,
                    onMessage = vm::emitSnackbar,
                    onBack = { moreSubRoute = MoreSubRoute.MENU }
                )
            }
            MoreSubRoute.SETTINGS -> SettingsScreen(
                vm = vm,
                settings = settings,
                biometricEnabled = biometricEnabled,
                appLockEnabled = appLockEnabled,
                flagSecureEnabled = flagSecureEnabled,
                listState = settingsListState,
                onOpenSoundSettings = {
                    returnToSettingsFromSound = true
                    moreSubRoute = MoreSubRoute.SOUND
                },
                onBack = {
                    returnToSettingsFromSound = false
                    moreSubRoute = MoreSubRoute.MENU
                }
            )
            MoreSubRoute.ABOUT -> AboutAppScreen(onBack = { moreSubRoute = MoreSubRoute.MENU })
            MoreSubRoute.CALCULATOR,
            MoreSubRoute.MENU -> Unit
        }
    } else {
        val navItems = listOf(
            Triple(MainTab.HOME, stringResource(R.string.nav_home), Icons.Default.Home),
            Triple(MainTab.EXPENSES, stringResource(R.string.nav_expenses), AppIcons.ReceiptLong),
            Triple(MainTab.CATEGORIES, stringResource(R.string.nav_categories), AppIcons.Category),
            Triple(MainTab.REPORTS, stringResource(R.string.nav_reports), AppIcons.BarChart),
            Triple(MainTab.MORE, stringResource(R.string.nav_more), Icons.Default.Menu)
        )

        Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (canEdit && currentTab != MainTab.MORE) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (currentTab == MainTab.HOME) {
                                val aiFabInteraction = remember { MutableInteractionSource() }
                                SmallFloatingActionButton(
                                    onClick = {
                                        sound?.play(SoundEvent.TAP)
                                        aiInitialPrompt = null
                                        showAiSheet = true
                                    },
                                    interactionSource = aiFabInteraction,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .pressScale(aiFabInteraction)
                                        .testTag("fab_ai_assistant")
                                ) {
                                    Icon(
                                        AppIcons.AutoAwesome,
                                        contentDescription = "المساعد الذكي لتخصيص التطبيق"
                                    )
                                }
                            }
                            val addFabInteraction = remember { MutableInteractionSource() }
                            ExtendedFloatingActionButton(
                                expanded = !isFabCollapsed,
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    editingExpense = null
                                    prefillQuickButton = null
                                    showAddSheet = true
                                },
                                interactionSource = addFabInteraction,
                                icon = {
                                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.shortcut_add_expense))
                                },
                                text = {
                                    Text(stringResource(R.string.shortcut_add_expense))
                                },
                                modifier = Modifier
                                    .pressScale(addFabInteraction)
                                    .testTag("fab_add_expense")
                            )
                        }
                    }
                },
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (settings.showTicker) {
                            MarqueeTickerBar(
                                customText = settings.customTickerText,
                                useArabicDigits = settings.useArabicDigits
                            )
                        }
                        if (!useRail) {
                            NavigationBar {
                                navItems.forEach { (tab, label, icon) ->
                                    val selected = currentTab == tab
                                    val pulseScale = remember(tab) { Animatable(1f) }
                                    LaunchedEffect(selected) {
                                        if (selected && !reduceMotion) {
                                            pulseScale.snapTo(1f)
                                            pulseScale.animateTo(1.15f, MotionTokens.playfulSpring())
                                            pulseScale.animateTo(1f, MotionTokens.softSpring())
                                        }
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (currentTab != tab) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sound?.play(SoundEvent.TAP)
                                            }
                                            currentTab = tab
                                            if (tab == MainTab.MORE) moreSubRoute = MoreSubRoute.MENU
                                        },
                                        icon = {
                                            Icon(
                                                icon,
                                                contentDescription = label,
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = pulseScale.value
                                                    scaleY = pulseScale.value
                                                }
                                            )
                                        },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            navItems.forEach { (tab, label, icon) ->
                                NavigationRailItem(
                                    selected = currentTab == tab,
                                    onClick = {
                                        if (currentTab != tab) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            sound?.play(SoundEvent.TAP)
                                        }
                                        currentTab = tab
                                        if (tab == MainTab.MORE) moreSubRoute = MoreSubRoute.MENU
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            SyncProgressBanner(
                                state = syncProgress,
                                conflictCount = conflictExpenses.size,
                                onDismissBanner = { vm.repo.syncEngine.clearBanners() },
                                onOpenConflicts = { showConflictsDialog = true }
                            )

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        if (reduceMotion) {
                                            (fadeIn(tween(1)) togetherWith fadeOut(tween(1)))
                                                .using(SizeTransform(clip = false))
                                        } else {
                                            (fadeIn(
                                                animationSpec = tween(
                                                    durationMillis = 140,
                                                    easing = MotionTokens.LuxuryEasing
                                                )
                                            ) togetherWith fadeOut(
                                                animationSpec = tween(
                                                    durationMillis = 110,
                                                    easing = MotionTokens.AccelerateEasing
                                                )
                                            )).using(SizeTransform(clip = false))
                                        }
                                    },
                                    label = "mainTabFadeThrough"
                                ) { activeTab ->
                                    when (activeTab) {
                                        MainTab.HOME -> {
                                            val allActive by vm.allActiveExpenses.collectAsStateWithLifecycle()
                                            val scopedExpenses by vm.scopedExpenses.collectAsStateWithLifecycle()
                                            val availableMonths by vm.availableMonths.collectAsStateWithLifecycle()
                                            val top10 by vm.top10Categories.collectAsStateWithLifecycle()
                                            val chartSlices by vm.chartSlices.collectAsStateWithLifecycle()
                                            val pendingSyncCount by vm.pendingSyncCount.collectAsStateWithLifecycle()
                                            val recurringTemplates by vm.recurringTemplates.collectAsStateWithLifecycle()
                                            val latestExpenseId = scopedExpenses.firstOrNull()?.id
                                            DashboardScreen(
                                                settings = settings,
                                                scopedExpenses = scopedExpenses,
                                                allActiveExpenses = allActive,
                                                availableMonths = availableMonths,
                                                top10Categories = top10,
                                                chartSlices = chartSlices,
                                                pendingSyncCount = pendingSyncCount,
                                                canUseAi = canEdit,
                                                highlightedExpenseId = latestExpenseId,
                                                gridColumns = gridColumns,
                                                recurringTemplates = recurringTemplates,
                                                dateRangeFilter = dateRangeFilter,
                                                listState = dashboardListState,
                                                onOpenDateRangePicker = { showDateRangeDialog = true },
                                                onClearDateRange = vm::clearDateRangeFilter,
                                                onScrollDirectionChanged = { isFabCollapsed = it },
                                                onDisplayModeChange = vm::setExpenseDisplayMode,
                                                onToggleMonth = vm::toggleMonthSelection,
                                                onClearMonths = vm::clearMonthSelection,
                                                onSyncNow = vm::syncNow,
                                                onOpenExpenseDetail = { detailExpenseId = it },
                                                onOpenAllExpenses = { currentTab = MainTab.EXPENSES },
                                                onOpenTop10Report = {
                                                    reportsInitialTab = 2
                                                    currentTab = MainTab.REPORTS
                                                },
                                                onOpenCategoryDetail = { detailCategoryKey = it },
                                                onOpenAiAssistant = { preset ->
                                                    aiInitialPrompt = preset
                                                    showAiSheet = true
                                                },
                                                onTriggerQuickButton = { btn ->
                                                    vm.triggerCustomQuickButton(btn) { manualBtn ->
                                                        editingExpense = null
                                                        prefillQuickButton = manualBtn
                                                        showAddSheet = true
                                                    }
                                                },
                                                onRemoveQuickButton = vm::removeCustomQuickButton,
                                                onLogRecurringNow = vm::logRecurringNow,
                                                onLoadDemoYear = vm::loadFullYearDemoData,
                                                onOpenCalculator = { showCalculatorDialog = true }
                                            )
                                        }
                                        MainTab.EXPENSES -> {
                                            val scopedExpenses by vm.scopedExpenses.collectAsStateWithLifecycle()
                                            val filteredExpenses by vm.filteredExpenses.collectAsStateWithLifecycle()
                                            val categories by vm.categoryAggregations.collectAsStateWithLifecycle()
                                            val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
                                            val periodFilter by vm.periodFilter.collectAsStateWithLifecycle()
                                            val sortOption by vm.sortOption.collectAsStateWithLifecycle()
                                            val selectedCategoryKeys by vm.selectedCategoryKeys.collectAsStateWithLifecycle()
                                            val selectedBeneficiary by vm.selectedBeneficiary.collectAsStateWithLifecycle()
                                            val availableBeneficiaries by vm.availableBeneficiaries.collectAsStateWithLifecycle()
                                            val amountFilter by vm.amountFilter.collectAsStateWithLifecycle()
                                            val latestExpenseId = scopedExpenses.firstOrNull()?.id
                                            ExpensesListScreen(
                                                settings = settings,
                                                expenses = filteredExpenses,
                                                categories = categories,
                                                searchQuery = searchQuery,
                                                periodFilter = periodFilter,
                                                sortOption = sortOption,
                                                selectedCategoryKeys = selectedCategoryKeys,
                                                selectedBeneficiary = selectedBeneficiary,
                                                availableBeneficiaries = availableBeneficiaries,
                                                amountFilter = amountFilter,
                                                dateRangeFilter = dateRangeFilter,
                                                currentUserUid = authState.firebaseUid,
                                                highlightedExpenseId = latestExpenseId,
                                                listState = expensesListState,
                                                onScrollDirectionChanged = { isFabCollapsed = it },
                                                onDisplayModeChange = vm::setExpenseDisplayMode,
                                                onSearchChange = vm::setSearchQuery,
                                                onPeriodChange = vm::setPeriodFilter,
                                                onOpenDateRangePicker = { showDateRangeDialog = true },
                                                onClearDateRange = vm::clearDateRangeFilter,
                                                onSortChange = vm::setSortOption,
                                                onToggleCategory = vm::toggleCategoryFilter,
                                                onClearCategories = vm::clearCategoryFilters,
                                                onBeneficiaryChange = vm::setBeneficiaryFilter,
                                                onAmountFilterChange = vm::setAmountFilter,
                                                onResetFilters = vm::resetAllExpenseFilters,
                                                onOpenDetail = { detailExpenseId = it },
                                                onEditExpense = {
                                                    editingExpense = it
                                                    showAddSheet = true
                                                },
                                                onDeleteExpense = vm::deleteExpenseWithUndo,
                                                onDeleteBatch = vm::deleteBatchWithUndo
                                            )
                                        }
                                        MainTab.CATEGORIES -> {
                                            val categories by vm.categoryAggregations.collectAsStateWithLifecycle()
                                            val scopedExpenses by vm.scopedExpenses.collectAsStateWithLifecycle()
                                            val budgets by vm.budgets.collectAsStateWithLifecycle()
                                            val showHidden by vm.showHiddenCategories.collectAsStateWithLifecycle()
                                            CategoriesScreen(
                                                settings = settings,
                                                categories = categories,
                                                scopedExpenses = scopedExpenses,
                                                budgets = budgets,
                                                showHidden = showHidden,
                                                gridColumns = gridColumns,
                                                dateRangeFilter = dateRangeFilter,
                                                listState = categoriesListState,
                                                onDisplayModeChange = vm::setExpenseDisplayMode,
                                                onOpenDateRangePicker = { showDateRangeDialog = true },
                                                onClearDateRange = vm::clearDateRangeFilter,
                                                onToggleShowHidden = vm::toggleShowHidden,
                                                onToggleHideCategory = vm::toggleHiddenItem,
                                                onSaveBudget = { k, d, m -> vm.saveItemBudget(k, d, m) },
                                                onOpenCategoryDetail = { detailCategoryKey = it },
                                                onMessage = vm::emitSnackbar
                                            )
                                        }
                                        MainTab.REPORTS -> {
                                            val chartKind by vm.selectedChartKind.collectAsStateWithLifecycle()
                                            val chartSlices by vm.chartSlices.collectAsStateWithLifecycle()
                                            val monthlyComparison by vm.monthlyComparison.collectAsStateWithLifecycle()
                                            val top10 by vm.top10Categories.collectAsStateWithLifecycle()
                                            val budgetPlanRows by vm.budgetPlanRows.collectAsStateWithLifecycle()
                                            val budgetHistory by vm.budgetHistory.collectAsStateWithLifecycle()
                                            val scopedExpenses by vm.scopedExpenses.collectAsStateWithLifecycle()
                                            ReportsScreen(
                                                settings = settings,
                                                chartKind = chartKind,
                                                chartSlices = chartSlices,
                                                monthlyComparison = monthlyComparison,
                                                top10 = top10,
                                                budgetPlanRows = budgetPlanRows,
                                                budgetHistory = budgetHistory,
                                                scopedExpenses = scopedExpenses,
                                                initialTab = reportsInitialTab,
                                                dateRangeFilter = dateRangeFilter,
                                                listState = reportsListState,
                                                onOpenDateRangePicker = { showDateRangeDialog = true },
                                                onClearDateRange = vm::clearDateRangeFilter,
                                                onChartKindChange = vm::setChartKind,
                                                onShareWhatsApp = vm::shareWhatsAppReport,
                                                onExportExcel = vm::exportExcelFileAndShare,
                                                onExportPdf = vm::exportPdfFileAndShare,
                                                onApplyPlanBudget = { k, d, m -> vm.saveItemBudget(k, d, m, BudgetChangeSource.PLAN, "من خطة الميزانية") },
                                                onShareBudgetLink = vm::shareBudgetPlanLink,
                                                onImportBudgetLink = { raw ->
                                                    val payload = BudgetCalculator.decodeShareLink(raw)
                                                    if (payload == null) vm.emitSnackbar("⚠️ الرابط غير صالح")
                                                    else vm.handleIncomingDeepLink(android.net.Uri.parse(raw))
                                                },
                                                onOpenCategoryDetail = { detailCategoryKey = it },
                                                onOpenExpenseDetail = { detailExpenseId = it },
                                                onMessage = vm::emitSnackbar
                                            )
                                        }
                                        MainTab.MORE -> {
                                            val deletedExpenses by vm.deletedExpenses.collectAsStateWithLifecycle()
                                            MoreMenuScreen(
                                                settings = settings,
                                                deletedCount = deletedExpenses.size,
                                                conflictCount = conflictExpenses.size,
                                                listState = moreMenuListState,
                                                onNavigate = {
                                                    if (it == MoreSubRoute.CALCULATOR) {
                                                        showCalculatorDialog = true
                                                    } else {
                                                        returnToSettingsFromSound = false
                                                        moreSubRoute = it
                                                    }
                                                },
                                                onOpenConflicts = { showConflictsDialog = true },
                                                onSyncNow = vm::syncNow
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (settings.showFloatingStamp) {
                            FloatingCopyrightStamp(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
    }

        // Animated Container-style Detail Overlays (Section 17.3)
        AnimatedVisibility(
            visible = detailExpenseId != null,
            enter = if (reduceMotion) fadeIn(tween(1)) else fadeIn(
                tween(MotionTokens.EmphasizedMs, easing = MotionTokens.LuxuryEasing)
            ) + scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(MotionTokens.EmphasizedMs, easing = MotionTokens.LuxuryEasing)
            ),
            exit = if (reduceMotion) fadeOut(tween(1)) else fadeOut(
                tween(MotionTokens.exitDuration(MotionTokens.EmphasizedMs), easing = MotionTokens.AccelerateEasing)
            ) + scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(MotionTokens.exitDuration(MotionTokens.EmphasizedMs), easing = MotionTokens.AccelerateEasing)
            )
        ) {
            detailExpenseId?.let { id ->
                val allActive by vm.allActiveExpenses.collectAsStateWithLifecycle()
                val attachments by vm.allAttachments.collectAsStateWithLifecycle()
                val allNotes by vm.notes.collectAsStateWithLifecycle()
                val allAuditLogs by vm.auditLogs.collectAsStateWithLifecycle()
                val exp = allActive.firstOrNull { it.id == id }
                val expAtts = attachments.filter { it.expenseId == id }
                val expNotes = allNotes.filter { it.relatedExpenseId == id }
                val expAudits = allAuditLogs.filter { it.entityId == id }
                val canEditExpense = canEdit && (isOwnerOrLocal || exp?.createdBy == authState.firebaseUid)
                ExpenseDetailScreen(
                    expense = exp,
                    attachments = expAtts,
                    canEdit = canEditExpense,
                    canDelete = isOwnerOrLocal,
                    useArabicDigits = settings.useArabicDigits,
                    expenseNotes = expNotes,
                    expenseAuditLogs = expAudits,
                    isOwner = isOwnerOrLocal,
                    onBack = { detailExpenseId = null },
                    onEdit = {
                        editingExpense = it
                        showAddSheet = true
                    },
                    onDelete = { vm.deleteExpenseWithUndo(it) },
                    onAddExpenseNote = vm::addNote,
                    onReplyNote = vm::replyNote,
                    onOpenCategory = { key ->
                        detailExpenseId = null
                        detailCategoryKey = key
                    },
                    onShareExpense = vm::shareExpenseText,
                    onCropAttachment = vm::cropAttachment,
                    onDeleteAttachment = vm::deleteAttachment,
                    onMessage = vm::emitSnackbar
                )
            }
        }

        AnimatedVisibility(
            visible = detailCategoryKey != null,
            enter = if (reduceMotion) fadeIn(tween(1)) else fadeIn(
                tween(MotionTokens.EmphasizedMs, easing = MotionTokens.LuxuryEasing)
            ) + scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(MotionTokens.EmphasizedMs, easing = MotionTokens.LuxuryEasing)
            ),
            exit = if (reduceMotion) fadeOut(tween(1)) else fadeOut(
                tween(MotionTokens.exitDuration(MotionTokens.EmphasizedMs), easing = MotionTokens.AccelerateEasing)
            ) + scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(MotionTokens.exitDuration(MotionTokens.EmphasizedMs), easing = MotionTokens.AccelerateEasing)
            )
        ) {
            detailCategoryKey?.let { key ->
                val scopedExpenses by vm.scopedExpenses.collectAsStateWithLifecycle()
                val budgets by vm.budgets.collectAsStateWithLifecycle()
                val allNotes by vm.notes.collectAsStateWithLifecycle()
                val itemNotes = allNotes.filter { it.relatedItemKey == key }
                val categoryDisplayName = scopedExpenses.firstOrNull { it.itemKey == key }?.itemName ?: key
                CategoryDetailScreen(
                    itemKey = key,
                    allExpenses = scopedExpenses,
                    budget = budgets.firstOrNull { it.itemKey == key },
                    canEdit = isOwnerOrLocal,
                    useArabicDigits = settings.useArabicDigits,
                    displayMode = settings.expenseDisplayMode,
                    showHijri = settings.showHijriDate,
                    gridColumns = gridColumns,
                    itemNotes = itemNotes,
                    isOwner = isOwnerOrLocal,
                    dateRangeFilter = dateRangeFilter,
                    onOpenDateRangePicker = { showDateRangeDialog = true },
                    onClearDateRange = vm::clearDateRangeFilter,
                    onDisplayModeChange = vm::setExpenseDisplayMode,
                    onBack = { detailCategoryKey = null },
                    onSaveBudget = { k, d, m -> vm.saveItemBudget(k, d, m) },
                    onOpenExpenseDetail = { detailExpenseId = it },
                    onEditExpense = { exp ->
                        editingExpense = exp
                        prefillQuickButton = null
                        prefillAmountMinor = null
                        prefillItemName = null
                        showAddSheet = true
                    },
                    onDeleteExpense = vm::deleteExpenseWithUndo,
                    onDeleteBatch = vm::deleteBatchWithUndo,
                    onAddExpenseForCategory = {
                        editingExpense = null
                        prefillQuickButton = null
                        prefillAmountMinor = null
                        prefillItemName = categoryDisplayName
                        showAddSheet = true
                    },
                    onAddCategoryNote = vm::addNote,
                    onReplyNote = vm::replyNote,
                    onMessage = vm::emitSnackbar
                )
            }
        }

        SuccessCheckmarkOverlay(
            visible = showSaveSuccessOverlay,
            message = saveSuccessMessage,
            onFinished = { showSaveSuccessOverlay = false },
            modifier = Modifier.align(Alignment.Center)
        )
    }
    }

    // Modal Overlays & Dialogs
    if (showAddSheet && canEdit) {
        val allActive by vm.allActiveExpenses.collectAsStateWithLifecycle()
        AddEditExpenseSheet(
            editingExpense = editingExpense,
            existingExpenses = allActive,
            useArabicDigits = settings.useArabicDigits,
            prefillQuickButton = prefillQuickButton,
            prefillAmountMinor = prefillAmountMinor,
            prefillItemName = prefillItemName,
            continuousEntryEnabled = settings.continuousExpenseEntry,
            isSaving = isSavingExpense,
            continuousSaveSeq = continuousSaveSeq,
            customFieldShortcuts = settings.customFieldShortcuts,
            hiddenFieldShortcuts = settings.hiddenFieldShortcuts,
            onToggleContinuousEntry = vm::setContinuousExpenseEntry,
            onAddFieldShortcut = vm::addFieldShortcut,
            onRemoveFieldShortcut = vm::removeOrHideFieldShortcut,
            onSave = { editId, item, ben, minor, cur, fx, notesStr, spentAt, uris, catGroup ->
                vm.saveExpense(editId, item, ben, minor, cur, fx, notesStr, spentAt, uris, categoryGroup = catGroup) {
                    saveSuccessMessage = if (editId == null) "تم إضافة المصروف بنجاح" else "تم تحديث المصروف بنجاح"
                    showSaveSuccessOverlay = true
                    if (editId == null && settings.continuousExpenseEntry) {
                        continuousSaveSeq++
                    } else {
                        showAddSheet = false
                        editingExpense = null
                        prefillQuickButton = null
                        prefillAmountMinor = null
                        prefillItemName = null
                    }
                }
            },
            onDismiss = {
                showAddSheet = false
                editingExpense = null
                prefillQuickButton = null
                prefillAmountMinor = null
                prefillItemName = null
                continuousSaveSeq = 0
            },
            onMessage = vm::emitSnackbar
        )
    }

    if (showCalculatorDialog) {
        SmartCalculatorDialog(
            useArabicDigits = settings.useArabicDigits,
            applyButtonLabel = if (canEdit) "إضافة كمصروف" else "إغلاق",
            onDismiss = { showCalculatorDialog = false },
            onApplyAmount = { computed ->
                showCalculatorDialog = false
                if (canEdit) {
                    editingExpense = null
                    prefillQuickButton = null
                    prefillItemName = null
                    prefillAmountMinor = MoneyUtils.toMinorUnits(computed)
                    showAddSheet = true
                }
            }
        )
    }

    if (showAiSheet && canEdit) {
        val aiUiState by vm.aiUiState.collectAsStateWithLifecycle()
        val aiSessions by vm.aiSessions.collectAsStateWithLifecycle()
        val activeAiSessionId by vm.activeAiSessionId.collectAsStateWithLifecycle()
        val aiMessages by vm.aiMessages.collectAsStateWithLifecycle()
        val pendingAiProposal by vm.pendingAiProposal.collectAsStateWithLifecycle()
        val lastAiUndoSnapshot by vm.lastAiUndoSnapshot.collectAsStateWithLifecycle()
        AiCustomizerSheet(
            userRole = settings.activeRole,
            initialPrompt = aiInitialPrompt,
            aiUiState = aiUiState,
            messages = aiMessages,
            pendingProposal = pendingAiProposal,
            canUndo = lastAiUndoSnapshot != null,
            sessions = aiSessions,
            activeSessionId = activeAiSessionId,
            useArabicDigits = settings.useArabicDigits,
            onSelectSession = vm::loadAiSession,
            onNewSession = vm::startNewAiSession,
            onDeleteSession = vm::deleteAiSession,
            onSendPrompt = vm::sendAiCustomizationPrompt,
            onApplyProposal = vm::applyPendingAiProposal,
            onDismissProposal = vm::dismissPendingAiProposal,
            onUndoLast = vm::undoLastAiCustomization,
            onClearChat = vm::clearAiConversation,
            onMessage = vm::emitSnackbar,
            onDismiss = { showAiSheet = false }
        )
    }

    if (showSecurityDialog) {
        SecurityStatementDialog(onDismiss = vm::dismissSecurityDialog)
    }
    if (showIntro) {
        InteractiveIntroDialog(onFinish = vm::finishInteractiveIntro)
    }
    if (showSyncReminder) {
        SyncReminderDialog(onSyncNow = vm::syncNow, onDismiss = vm::dismissSyncReminder)
    }
    if (showViewerRating) {
        ViewerRatingDialog(onSubmit = vm::submitViewerFeedback, onDismiss = vm::dismissViewerRating)
    }
    if (isOwnerOrLocal) {
        incomingBudget?.let { payload ->
            SharedBudgetImportDialog(
                payload = payload,
                onApply = vm::applySharedBudgetPayload,
                onDismiss = vm::dismissIncomingBudget
            )
        }
    }
    if (showConflictsDialog) {
        ConflictResolutionDialog(
            conflicts = conflictExpenses,
            useArabicDigits = settings.useArabicDigits,
            onResolve = vm::resolveConflict,
            onDismiss = { showConflictsDialog = false }
        )
    }
    importPreview?.let { prev ->
        ImportPreviewDialog(
            preview = prev,
            onConfirm = vm::commitImportPreview,
            onDismiss = vm::dismissImportPreview
        )
    }
    migrationReport?.let { rep ->
        MigrationReportDialog(
            report = rep,
            useArabicDigits = settings.useArabicDigits,
            onDismiss = vm::dismissMigrationReport
        )
    }
    if (showDateRangeDialog) {
        DateRangeFilterDialog(
            initialRange = dateRangeFilter,
            useArabicDigits = settings.useArabicDigits,
            onApply = vm::setDateRangeFilter,
            onDismiss = { showDateRangeDialog = false }
        )
    }
}
