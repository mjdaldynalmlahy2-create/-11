package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.AppUserSettings
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.MoneyUtils
import com.example.core.common.OrientationLock
import com.example.core.common.SyncMode
import com.example.core.database.ActivityLogEntity
import com.example.core.database.AuditLogEntity
import com.example.core.database.ErrorLogEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FeedbackEntity
import com.example.core.database.RecurrenceFreq
import com.example.core.database.RecurringTemplateEntity
import com.example.core.network.InviteDoc
import com.example.core.network.MemberDoc
import com.example.core.security.findFragmentActivity
import com.example.core.sync.DailyNotificationContent
import com.example.core.update.AppUpdateState
import com.example.domain.DiagnosticCheckResult
import com.example.domain.DiagnosticStatus
import com.example.domain.DuplicateGroup
import com.example.domain.SmartCorrectionSuggestion
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DateRangeScopeChip
import com.example.ui.components.DeleteAllCountdownDialog
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.theme.AppThemes
import com.example.ui.theme.LocalFamilyColors
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.DateRangeFilter
import com.example.ui.viewmodel.MainViewModel
import java.io.File
import kotlin.math.roundToInt
import com.example.ui.icons.AppIcons

enum class MoreSubRoute {
    MENU,
    RECEIVABLES,
    NOTES,
    THEMES,
    SOUND,
    CLEANUP,
    IMPORT_EXPORT,
    TRASH,
    MEMBERS,
    LOGS,
    RECURRING,
    CALCULATOR,
    DIAGNOSTICS,
    SETTINGS,
    ABOUT
}

private data class MoreMenuEntry(
    val route: MoreSubRoute,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val badge: String? = null
)

private data class MoreMenuGroup(
    val title: String,
    val subtitle: String,
    val entries: List<MoreMenuEntry>
)

/** Consistent, lightly elevated surface used by every page inside the More hub. */
@Composable
internal fun MoreCard(
    shape: Shape = RoundedCornerShape(22.dp),
    elevation: CardElevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = shape,
        elevation = elevation,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
        content = content
    )
}

/** Shared top bar treatment for More sub-pages. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoreTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = title,
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun MoreMenuScreen(
    settings: AppUserSettings,
    deletedCount: Int,
    conflictCount: Int,
    listState: LazyListState = rememberLazyListState(),
    onNavigate: (MoreSubRoute) -> Unit,
    onOpenConflicts: () -> Unit,
    onSyncNow: () -> Unit
) {
    val isOwner = settings.activeRole == "OWNER"
    val canManageData = isOwner || settings.activeRole == "EDITOR"
    val roleLabel = when (settings.activeRole) {
        "OWNER" -> "مالك العائلة"
        "EDITOR" -> "محرر"
        "VIEWER" -> "مشاهد"
        else -> settings.activeRole
    }
    val syncLabel = when (settings.syncMode) {
        SyncMode.AUTO -> "مزامنة تلقائية"
        SyncMode.MANUAL -> "مزامنة يدوية"
        SyncMode.OFFLINE_FROZEN -> "وضع دون اتصال"
    }

    val groups = buildList {
        val familyEntries = buildList {
            add(MoreMenuEntry(
                MoreSubRoute.RECEIVABLES,
                "الذمم والمستحقات",
                "تابع الديون والمبالغ المسجلة والمدفوعات.",
                AppIcons.AccountBalanceWallet
            ))
            add(MoreMenuEntry(
                MoreSubRoute.NOTES,
                "الملاحظات والتواصل",
                "رسائل وملاحظات العائلة والردود.",
                AppIcons.SpeakerNotes
            ))
            if (canManageData) {
                add(MoreMenuEntry(
                    MoreSubRoute.RECURRING,
                    "المصاريف المتكررة",
                    "قوالب المصاريف ومواعيد تسجيلها.",
                    AppIcons.Repeat
                ))
            }
            add(MoreMenuEntry(
                MoreSubRoute.CALCULATOR,
                "الآلة الحاسبة السريعة",
                "احسب المبالغ بسهولة وأضفها كمصاريف مباشرة.",
                AppIcons.Tune
            ))
            if (isOwner) {
                add(MoreMenuEntry(
                    MoreSubRoute.MEMBERS,
                    "الأعضاء ورموز الدعوة",
                    "إدارة الأدوار وصلاحيات الانضمام.",
                    AppIcons.Group
                ))
                add(MoreMenuEntry(
                    MoreSubRoute.LOGS,
                    "سجل الزوار والنشاط",
                    "مراجعة عمليات الدخول وسجل العائلة.",
                    AppIcons.Group
                ))
            }
        }
        add(MoreMenuGroup("الأسرة والالتزامات", "إدارة التعاملات اليومية والتواصل.", familyEntries))

        if (canManageData) {
            add(MoreMenuGroup(
                "إدارة البيانات",
                "أدوات المحافظة على بياناتك وتنظيمها.",
                listOf(
                    MoreMenuEntry(MoreSubRoute.CLEANUP, "التنظيف الذكي", "اكتشاف التكرار وتوحيد أسماء الأصناف.", AppIcons.AutoFixHigh),
                    MoreMenuEntry(MoreSubRoute.IMPORT_EXPORT, "النسخ والاستيراد والتصدير", "إنشاء نسخة احتياطية أو استعادة ملفاتك.", AppIcons.Backup),
                    MoreMenuEntry(MoreSubRoute.TRASH, "سلة المحذوفات", "استعادة العناصر المحذوفة أو حذفها نهائيًا.", AppIcons.RestoreFromTrash, deletedCount.takeIf { it > 0 }?.toString())
                )
            ))
        }

        add(MoreMenuGroup(
            "تخصيص التطبيق",
            "اضبط المظهر والصوت وتجربة الاستخدام.",
            listOf(
                MoreMenuEntry(MoreSubRoute.THEMES, "المظاهر والألوان", "${AppThemes.all.size} مظهرًا بتنسيقات نهارية وليلية.", AppIcons.Palette),
                MoreMenuEntry(MoreSubRoute.SOUND, "الصوت والاهتزاز", "تحكم بالمؤثرات والصوت الليلي الذكي.", AppIcons.GraphicEq),
                MoreMenuEntry(MoreSubRoute.SETTINGS, "الإعدادات الشاملة", "العرض والمزامنة والإشعارات والحماية.", Icons.Default.Settings)
            )
        ))

        add(MoreMenuGroup(
            "المتابعة والمساعدة",
            "أدوات فحص التطبيق ومعلوماته.",
            listOf(
                MoreMenuEntry(MoreSubRoute.DIAGNOSTICS, "تشخيص النظام", "فحص الخدمات ومراجعة سجل الأخطاء.", AppIcons.BugReport),
                MoreMenuEntry(MoreSubRoute.ABOUT, "عن التطبيق والمطور", "معلومات الإصدار وحقوق التطوير.", Icons.Default.Info)
            )
        ))
    }

    val familyName = settings.activeFamilyName.ifBlank { "المساحة المحلية" }
    val visitorName = settings.visitorName.ifBlank { "المالك" }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("more_menu_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(LocalFamilyColors.current.primaryGradient)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                "مركز الخدمات",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "كل أدوات إدارة العائلة والمصاريف في مكان واحد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(familyName, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("$roleLabel • $visitorName", color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(50)) {
                            Text(
                                syncLabel,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = onSyncNow,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Icon(AppIcons.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("مزامنة الآن", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (conflictCount > 0) {
            item {
                MoreCard(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenConflicts)
                        .testTag("more_sync_conflicts")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(color = AppThemes.WarnAmber.copy(alpha = 0.14f), shape = CircleShape, modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(AppIcons.Sync, contentDescription = null, tint = AppThemes.WarnAmber)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("تعارضات تحتاج إلى مراجعة", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("عدد التعارضات: $conflictCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("›", fontSize = 28.sp, color = AppThemes.WarnAmber)
                    }
                }
            }
        }

        groups.forEach { group ->
            item(key = "more_group_${group.title}") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(group.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                    Text(group.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(group.entries, key = { it.route.name }) { entry ->
                MoreCard(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(entry.route) }
                        .testTag("more_item_${entry.route.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(entry.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (entry.badge != null) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer) {
                                Text(entry.badge, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemesGalleryScreen(
    settings: AppUserSettings,
    onSelectTheme: (String) -> Unit,
    onToggleDark: (Boolean) -> Unit,
    onToggleDynamic: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("المظاهر (${AppThemes.all.size} مظهرًا)") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MoreCard(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                    val sound = LocalSoundManager.current
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("الوضع الليلي الداكن", fontWeight = FontWeight.Bold)
                            Switch(checked = settings.darkMode, onCheckedChange = {
                                sound?.play(if (it) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                onToggleDark(it)
                            })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("ألوان النظام الديناميكية (Android 12+)", fontWeight = FontWeight.Bold)
                            Switch(checked = settings.useDynamicColor, onCheckedChange = {
                                sound?.play(if (it) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                onToggleDynamic(it)
                            })
                        }
                    }
                }
            }
            items(AppThemes.all, key = { it.id }) { spec ->
                val selected = settings.themeId == spec.id
                MoreCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(if (selected) 2.dp else 0.dp, if (selected) spec.primary else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable { onSelectTheme(spec.id) }
                        .testTag("theme_item_${spec.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(32.dp).clip(CircleShape).background(spec.primary))
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.size(20.dp).clip(CircleShape).background(spec.secondary))
                            Spacer(Modifier.width(12.dp))
                            Text("${spec.emoji} ${spec.arabicName}", fontWeight = FontWeight.Bold)
                        }
                        if (selected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "محدد", tint = spec.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    settings: AppUserSettings,
    biometricEnabled: Boolean,
    appLockEnabled: Boolean,
    flagSecureEnabled: Boolean,
    listState: LazyListState = rememberLazyListState(),
    onOpenSoundSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val familyColors = LocalFamilyColors.current
    val fragActivity = remember(context) { context.findFragmentActivity() }
    val hasLocalPin by vm.hasLocalPin.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    var monthlyBudgetStr by remember(settings.monthlyBudgetMinor) {
        mutableStateOf(if (settings.monthlyBudgetMinor > 0L) (settings.monthlyBudgetMinor / 100L).toString() else "")
    }
    var customTicker by remember(settings.customTickerText) { mutableStateOf(settings.customTickerText) }
    var reminderTime by remember(settings.reminderTime) { mutableStateOf(settings.reminderTime) }
    var pinInput by remember { mutableStateOf("") }
    var secretPassInput by remember { mutableStateOf("") }
    var roleCurrentPass by remember { mutableStateOf("") }
    var roleNewPass by remember { mutableStateOf("") }
    val hasCustomManagerPass by vm.hasCustomManagerRolePassword.collectAsStateWithLifecycle()
    val hasCustomViewerPass by vm.hasCustomViewerRolePassword.collectAsStateWithLifecycle()
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    val isViewer = settings.activeRole == "VIEWER"
    val isOwner = settings.activeRole == "OWNER"
    val isOwnerOrLocal = isOwner || (settings.activeFamilyId.isBlank() && !isViewer)

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("مركز التحكم والإعدادات") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع من الإعدادات")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("settings_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 5.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(familyColors.primaryGradient)
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "مركز التحكم",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                "إدارة تجربتك، وتخصيص مظهر التطبيق، وضبط الحماية والمزامنة من مكان واحد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.17f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        settings.activeFamilyName.ifBlank { "المساحة المحلية" },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.17f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        if (hasLocalPin || (biometricEnabled && vm.isBiometricAvailable())) "الحماية مهيأة" else "الحماية تحتاج إعدادًا",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }
            }

            // 1. General & Budgets (Owner / local Manager only)
            if (isOwnerOrLocal) {
                item {
                    MoreCard(
                        shape = RoundedCornerShape(24.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_budget_ticker_card")
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("💰 الميزانية والشريط", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = monthlyBudgetStr,
                                    onValueChange = { monthlyBudgetStr = it },
                                    label = { Text("الميزانية الشهرية العامة (ريال يمني)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    val raw = monthlyBudgetStr.trim()
                                    val amount = if (raw.isEmpty()) 0L else raw.toLongOrNull()
                                    when {
                                        amount == null -> vm.emitSnackbar("⚠️ أدخل مبلغًا صحيحًا للميزانية")
                                        amount < 0L -> vm.emitSnackbar("⚠️ لا يمكن أن تكون الميزانية سالبة")
                                        amount > Long.MAX_VALUE / 100L -> vm.emitSnackbar("⚠️ المبلغ أكبر من الحد المسموح")
                                        else -> vm.setMonthlyBudgetMajor(amount)
                                    }
                                }) { Text("حفظ") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = customTicker,
                                    onValueChange = { customTicker = it },
                                    label = { Text("نص الشريط المخصص (يُكرر 5×)") },
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { vm.setCustomTicker(customTicker) }) { Text("حفظ") }
                            }
                        }
                    }
                }
            }

            // 2. Display & Accessibility
            item {
                MoreCard(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("🎨 العرض والتخصيص", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        DisplayScaleControlRow(
                            title = "حجم الخط",
                            percentText = "${(settings.fontScale * 100).roundToInt()}%",
                            value = settings.fontScale,
                            valueRange = 0.8f..1.5f,
                            locked = settings.fontScaleLocked,
                            sliderTag = "font_scale_slider",
                            resetTag = "font_scale_reset_button",
                            lockTag = "font_scale_lock_button",
                            onValueChange = vm::setFontScale,
                            onReset = vm::resetFontScale,
                            onToggleLock = { vm.setFontScaleLocked(!settings.fontScaleLocked) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        DisplayScaleControlRow(
                            title = "تكبير الواجهة",
                            percentText = "${(settings.uiZoom * 100).roundToInt()}%",
                            value = settings.uiZoom,
                            valueRange = 0.5f..2.0f,
                            locked = settings.uiZoomLocked,
                            sliderTag = "ui_zoom_slider",
                            resetTag = "ui_zoom_reset_button",
                            lockTag = "ui_zoom_lock_button",
                            onValueChange = vm::setUiZoom,
                            onReset = vm::resetUiZoom,
                            onToggleLock = { vm.setUiZoomLocked(!settings.uiZoomLocked) }
                        )
                        SettingSwitchRow("أرقام عربية (١٢٣)", settings.useArabicDigits) { vm.setUseArabicDigits(it) }
                        SettingSwitchRow("إظهار التاريخ الهجري", settings.showHijriDate) { vm.setShowHijriDate(it) }
                        SettingSwitchRow("وضع ملء الشاشة", settings.fullscreenMode) { vm.setFullscreenMode(it) }
                        SettingSwitchRow("إظهار الشريط السفلي المتحرك", settings.showTicker) { vm.setShowTicker(it) }
                        SettingSwitchRow("إظهار الختم العائم", settings.showFloatingStamp) { vm.setShowStamp(it) }
                        if (!isViewer) {
                            SettingSwitchRow(
                                label = "مواصلة إضافة المصاريف دون إغلاق النافذة",
                                checked = settings.continuousExpenseEntry,
                                switchTestTag = "continuous_entry_switch"
                            ) { vm.setContinuousExpenseEntry(it) }
                        }
                        Text("طريقة عرض تفاصيل المصاريف:", fontWeight = FontWeight.SemiBold)
                        ExpenseDisplayModeBar(
                            currentMode = settings.expenseDisplayMode,
                            onModeChange = vm::setExpenseDisplayMode,
                            compact = true
                        )
                        Text("قفل اتجاه الشاشة:", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(OrientationLock.AUTO to "تلقائي", OrientationLock.PORTRAIT to "عمودي", OrientationLock.LANDSCAPE to "أفقي").forEach { (lock, lbl) ->
                                FilterChip(selected = settings.orientationLock == lock, onClick = { vm.setOrientationLock(lock) }, label = { Text(lbl) })
                            }
                        }
                    }
                }
            }

            // 3. Sync & Notifications
            item {
                MoreCard(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("☁️ المزامنة والإشعارات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(SyncMode.AUTO to "تلقائي", SyncMode.MANUAL to "يدوي", SyncMode.OFFLINE_FROZEN to "وضع القطع").forEach { (m, lbl) ->
                                FilterChip(selected = settings.syncMode == m, onClick = { vm.setSyncMode(m) }, label = { Text(lbl) })
                            }
                        }
                        SettingSwitchRow(
                            label = "تفعيل الإشعارات",
                            checked = settings.notificationsEnabled,
                            switchTestTag = "notifications_enabled_switch"
                        ) { vm.setNotificationsEnabled(it) }
                        if (isOwner) {
                            SettingSwitchRow(
                                label = "تنبيه دخول الزوار والمشاهدين",
                                checked = settings.visitorNotificationsEnabled,
                                switchTestTag = "visitor_notifications_switch"
                            ) { vm.setVisitorNotifications(it) }
                        }
                        if (!isViewer) {
                            SettingSwitchRow(
                                label = "تخطي التذكير إذا سجلت مصروفاً اليوم",
                                checked = settings.skipReminderIfLoggedToday,
                                switchTestTag = "skip_reminder_today_switch"
                            ) { vm.setSkipReminderToday(it) }
                        }

                        // Role-tailored interactive reminder hour/time selector
                        val timeParts = settings.reminderTime.trim().split(":")
                        val curHour = timeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 22
                        val curMin = timeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                        val sound = LocalSoundManager.current

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (isViewer) {
                                        "🔔 تنبيه الاطلاع اليومي للمشاهد"
                                    } else {
                                        "🔔 تذكير الإدارة اليومي"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isViewer) {
                                        "اختر الساعة المناسبة لتصلك رسالة جذابة تدعوك للاطلاع على أحدث مصاريف العائلة."
                                    } else {
                                        "اختر الساعة المناسبة لتذكيرك بتسجيل مصاريف اليوم، مع تنبيه فوري عند دخول أي مشاهد."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            sound?.play(SoundEvent.TAP)
                                            val nextH = (curHour + 23) % 24
                                            val nextStr = "%02d:%02d".format(nextH, curMin)
                                            reminderTime = nextStr
                                            vm.setReminderTime(nextStr)
                                        },
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("reminder_hour_minus")
                                    ) { Text("-1 س") }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = DailyNotificationContent.formatReminderTimeArabic(
                                                settings.reminderTime,
                                                settings.useArabicDigits
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.testTag("reminder_time_display")
                                        )
                                        Text(
                                            text = "صيغة 24س: %02d:%02d".format(curHour, curMin),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            sound?.play(SoundEvent.TAP)
                                            val nextH = (curHour + 1) % 24
                                            val nextStr = "%02d:%02d".format(nextH, curMin)
                                            reminderTime = nextStr
                                            vm.setReminderTime(nextStr)
                                        },
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("reminder_hour_plus")
                                    ) { Text("+1 س") }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        8 to "8 ص",
                                        13 to "1 م",
                                        18 to "6 م",
                                        20 to "8 م",
                                        22 to "10 م"
                                    ).forEach { (presetHour, label) ->
                                        val selected = curHour == presetHour && curMin == 0
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                sound?.play(SoundEvent.TAP)
                                                val nextStr = "%02d:00".format(presetHour)
                                                reminderTime = nextStr
                                                vm.setReminderTime(nextStr)
                                            },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("reminder_preset_$presetHour")
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        sound?.play(SoundEvent.TAP)
                                        TimePickerDialog(
                                            context,
                                            { _, pickedHour, pickedMinute ->
                                                val nextStr = "%02d:%02d".format(pickedHour, pickedMinute)
                                                reminderTime = nextStr
                                                vm.setReminderTime(nextStr)
                                            },
                                            curHour,
                                            curMin,
                                            false
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("reminder_time_picker_button")
                                ) {
                                    Text("اختيار الساعة والدقيقة من الساعة")
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = reminderTime,
                                        onValueChange = { reminderTime = it },
                                        label = { Text("وقت مخصص (HH:mm)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("reminder_time_input")
                                    )
                                    Button(
                                        onClick = { vm.setReminderTime(reminderTime) },
                                        modifier = Modifier
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("reminder_time_save_button")
                                    ) { Text("حفظ") }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenSoundSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_sound_settings_from_settings")
                        ) {
                            Icon(AppIcons.GraphicEq, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("إعدادات الصوت والاهتزاز والاستماع للأصوات")
                        }
                    }
                }
            }

            // 4. Security & Privacy
            item {
                MoreCard(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("🔐 الأمان والخصوصية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        SettingSwitchRow(
                            label = "قفل التطبيق عند الفتح والعودة (بعد 30 ثانية)",
                            checked = appLockEnabled,
                            switchTestTag = "app_lock_switch"
                        ) { enabled ->
                            if (enabled && !hasLocalPin && !(biometricEnabled && vm.isBiometricAvailable())) {
                                vm.emitSnackbar("🔐 أعد إعداد PIN أو فعّل البصمة قبل تشغيل قفل التطبيق")
                            } else {
                                vm.setAppLockEnabled(enabled)
                            }
                        }
                        if (!hasLocalPin && !(biometricEnabled && vm.isBiometricAvailable())) {
                            Text(
                                "أعد إعداد رمز PIN من 4 إلى 12 رقمًا أو فعّل البصمة أولًا حتى لا تفقد الوصول إلى التطبيق.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppThemes.WarnAmber
                            )
                        }
                        SettingSwitchRow(
                            label = "تفعيل البصمة للفتح والعمليات الحساسة",
                            checked = biometricEnabled,
                            switchTestTag = "biometric_switch"
                        ) { vm.setBiometricEnabled(it, fragActivity) }
                        val biometricHint = remember(biometricEnabled) {
                            if (vm.isBiometricAvailable()) {
                                "البصمة وقفل الجهاز جاهزان للاستخدام على هذا الهاتف"
                            } else {
                                vm.biometricUnavailableReason()
                            }
                        }
                        Text(
                            text = biometricHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (vm.isBiometricAvailable()) MaterialTheme.colorScheme.onSurfaceVariant else AppThemes.WarnAmber
                        )
                        if (biometricEnabled && fragActivity != null) {
                            OutlinedButton(
                                onClick = { vm.testBiometricPrompt(fragActivity) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("test_biometric_button")
                            ) {
                                Icon(AppIcons.Fingerprint, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("اختبار التحقق بالبصمة الآن")
                            }
                        }
                        SettingSwitchRow("منع لقطات الشاشة (FLAG_SECURE)", flagSecureEnabled) { vm.setFlagSecureEnabled(it) }
                        if (settings.activeRole == "OWNER") {
                            SettingSwitchRow(
                                label = "حظر وصول المشاهدين مؤقتاً",
                                checked = settings.blockViewers
                            ) { vm.setBlockViewers(it) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it },
                                label = { Text("رمز PIN المحلي (4–12 رقمًا)") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                val validPin = pinInput.length in 4..12 && pinInput.all(Char::isDigit)
                                vm.saveLocalPin(pinInput)
                                if (validPin) pinInput = ""
                            }) { Text("حفظ") }
                        }
                        if (settings.activeRole == "OWNER") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = secretPassInput,
                                    onValueChange = { secretPassInput = it },
                                    label = { Text("تعيين/تحديث كلمة مرور الدخول الخاص (8 أحرف+)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("secret_access_password_input")
                                )
                                Button(
                                    onClick = {
                                        vm.updateSecretAccessPassword(secretPassInput)
                                        if (secretPassInput.trim().length >= 8) {
                                            secretPassInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("secret_access_password_save_button")
                                ) { Text("حفظ") }
                            }
                        }
                        if (settings.activeRole == "OWNER") {
                            HorizontalDivider()
                            Text(
                                "🔑 كلمة مرور الدور",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (hasCustomManagerPass) {
                                    "كلمة مرور المدير خاصة بهذا الجهاز ولا يمكن استخراجها من التطبيق."
                                } else {
                                    "⚠️ ما زلت تستخدم كلمة مرور المدير الافتراضية المعروفة. عيّن كلمة خاصة بك الآن لحماية بيانات عائلتك."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasCustomManagerPass) MaterialTheme.colorScheme.onSurfaceVariant else AppThemes.WarnAmber
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = roleCurrentPass,
                                    onValueChange = { roleCurrentPass = it },
                                    label = { Text("كلمة المرور الحالية") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("role_current_password_input")
                                )
                                OutlinedTextField(
                                    value = roleNewPass,
                                    onValueChange = { roleNewPass = it },
                                    label = { Text("كلمة المرور الجديدة (8 أحرف+)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("role_new_password_input")
                                )
                            }
                            Button(
                                onClick = {
                                    vm.setRolePassword("MANAGER", roleNewPass, roleCurrentPass)
                                    if (roleNewPass.trim().length >= 8) {
                                        roleCurrentPass = ""
                                        roleNewPass = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("role_password_save_button")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (hasCustomManagerPass) "تغيير كلمة مرور المدير" else "تعيين كلمة مرور المدير")
                            }
                            Text(
                                if (hasCustomViewerPass) "كلمة مرور المشاهد مخصّصة لهذا الجهاز." else "كلمة مرور المشاهد ما زالت الافتراضية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasCustomViewerPass) MaterialTheme.colorScheme.onSurfaceVariant else AppThemes.WarnAmber
                            )
                            OutlinedButton(
                                onClick = {
                                    vm.setRolePassword("VIEWER", roleNewPass, roleCurrentPass)
                                    if (roleNewPass.trim().length >= 8) {
                                        roleCurrentPass = ""
                                        roleNewPass = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("viewer_role_password_save_button")
                            ) {
                                Text("تعيين كلمة مرور المشاهد من الحقلين أعلاه")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { vm.openSecurityDialog() }, modifier = Modifier.weight(1f)) { Text("رسالة الأمان") }
                            OutlinedButton(onClick = { vm.openInteractiveIntro() }, modifier = Modifier.weight(1f)) { Text("جولة تعريفية") }
                        }
                        OutlinedButton(
                            onClick = { vm.switchFamilyWorkspace() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("switch_family_button")
                        ) {
                            Icon(AppIcons.Group, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تبديل الدور / العائلة")
                        }
                        OutlinedButton(onClick = { vm.signOut(context) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(AppIcons.Logout, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تسجيل الخروج")
                        }
                    }
                }
            }

            // 5. Demo Data (12 months)
            if (settings.activeRole != "VIEWER") {
                item {
                    MoreCard(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("📊 البيانات التجريبية (سنة كاملة)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "إضافة مصاريف وميزانيات وذمم وملاحظات واقعية تغطي 12 شهراً بالريال اليمني لتجربة التقارير والرسوم البيانية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { vm.loadFullYearDemoData() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("load_demo_year_button")
                            ) {
                                Text("تحميل / تحديث بيانات تجريبية لسنة كاملة (12 شهراً)")
                            }
                            OutlinedButton(
                                onClick = { vm.clearDemoDataOnly() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("clear_demo_data_button")
                            ) {
                                Text("حذف البيانات التجريبية فقط", color = AppThemes.DangerRed)
                            }
                        }
                    }
                }
            }

            // 6. App Updates (GitHub Releases)
            item {
                MoreCard(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "🔄 ${stringResource(R.string.update_section_title)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "الإصدار الحالي: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        val updateStatusSummary = when (val st = updateState) {
                            is AppUpdateState.Checking -> "جاري التحقق من توفر تحديث جديد..."
                            is AppUpdateState.Available -> "يتوفر تحديث جديد: ${st.release.versionName} (#${st.release.versionCode})"
                            is AppUpdateState.Downloading -> "جاري تنزيل التحديث: ${st.progressPercent}%"
                            is AppUpdateState.Verifying -> "جاري التحقق من بصمة SHA-256 وشهادة التوقيع..."
                            is AppUpdateState.ReadyToInstall -> "التحديث جاهز للتثبيت (${st.release.versionName})"
                            is AppUpdateState.UpToDate -> "التطبيق على أحدث إصدار"
                            is AppUpdateState.Error -> "تعذر التحقق: ${st.message}"
                            AppUpdateState.Idle -> "التحديث المباشر عبر GitHub Releases مع التحقق من SHA-256 والتوقيع."
                        }
                        Text(
                            text = updateStatusSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SettingSwitchRow(
                            label = "وضع التشخيص المتقدم (Debug Mode)",
                            checked = settings.debugMode,
                            switchTestTag = "debug_mode_switch"
                        ) { vm.setDebugMode(it) }
                        Button(
                            onClick = {
                                when (updateState) {
                                    is AppUpdateState.Available,
                                    is AppUpdateState.Downloading,
                                    is AppUpdateState.Verifying,
                                    is AppUpdateState.ReadyToInstall -> vm.openUpdateDialog()
                                    else -> vm.checkForUpdates(isManual = true)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .testTag("check_update_button")
                        ) {
                            Icon(AppIcons.SystemUpdate, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.update_check_button))
                        }
                    }
                }
            }

            // 7. Danger Zone
            if (settings.activeRole == "OWNER") {
                item {
                    MoreCard(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("⚠️ منطقة الخطر", color = AppThemes.DangerRed, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (!hasLocalPin && !(biometricEnabled && vm.isBiometricAvailable())) {
                                Text(
                                    "أعد إعداد PIN أو فعّل البصمة قبل السماح بالحذف النهائي.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { showDeleteAllDialog = true },
                                enabled = hasLocalPin || (biometricEnabled && vm.isBiometricAvailable()),
                                colors = ButtonDefaults.buttonColors(containerColor = AppThemes.DangerRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(AppIcons.DeleteForever, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("حذف جميع البيانات بالكامل")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteAllDialog) {
        DeleteAllCountdownDialog(
            hasLocalPin = hasLocalPin,
            onConfirmedWithPin = { pin ->
                vm.verifyActionPinOrBiometric(fragActivity, pin) {
                    vm.deleteAllDataConfirmed()
                    showDeleteAllDialog = false
                }
            },
            onDismiss = { showDeleteAllDialog = false }
        )
    }
}

@Composable
private fun DisplayScaleControlRow(
    title: String,
    percentText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    locked: Boolean,
    sliderTag: String,
    resetTag: String,
    lockTag: String,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    onToggleLock: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (locked) "$title: $percentText 🔒" else "$title: $percentText",
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onReset,
                    enabled = !locked && kotlin.math.abs(value - 1.0f) > 0.005f,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .sizeIn(minHeight = 48.dp)
                        .testTag(resetTag)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "إعادة ضبط $title", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إعادة ضبط", style = MaterialTheme.typography.labelMedium)
                }
                FilterChip(
                    selected = locked,
                    onClick = onToggleLock,
                    label = { Text(if (locked) "مقفل" else "إقفال") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (locked) Icons.Default.Lock else AppIcons.LockOpen,
                            contentDescription = if (locked) "فتح قفل $title" else "إقفال $title",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .sizeIn(minHeight = 48.dp)
                        .testTag(lockTag)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = !locked,
            valueRange = valueRange,
            modifier = Modifier.testTag(sliderTag)
        )
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    switchTestTag: String? = null,
    onChange: (Boolean) -> Unit
) {
    val sound = LocalSoundManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                sound?.play(if (next) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                onChange(next)
            },
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartCleanupScreen(
    duplicateGroups: List<DuplicateGroup>,
    suggestions: List<SmartCorrectionSuggestion>,
    categories: List<CategoryAggregation>,
    useArabicDigits: Boolean,
    onBack: () -> Unit,
    onRemoveDupes: (DuplicateGroup, keepId: String) -> Unit,
    onMergeSuggestion: (SmartCorrectionSuggestion) -> Unit,
    onIgnoreSuggestion: (SmartCorrectionSuggestion) -> Unit,
    onManualMerge: (oldNames: List<String>, targetCanonical: String) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    var manualSelected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var targetCanonical by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("التنظيف الذكي ودمج الأصناف") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("🔍 التكرارات المكتشفة (${duplicateGroups.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (duplicateGroups.isEmpty()) {
                item { Text("لا توجد عمليات مكررة — بياناتك نظيفة ✨", color = AppThemes.SafeGreen) }
            } else {
                items(duplicateGroups, key = { it.key }) { grp ->
                    val keep = grp.items.first()
                    MoreCard(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${grp.level.labelArabic}: ${keep.itemName} (${grp.items.size} نسخ)", fontWeight = FontWeight.Bold)
                            Text("المبلغ: ${MoneyUtils.formatAmount(keep.amountMinor, useArabicDigits)}")
                            Button(onClick = { onRemoveDupes(grp, keep.id) }) {
                                Text("حذف النسخ المكررة (${grp.items.size - 1}) وإبقاء الأحدث")
                            }
                        }
                    }
                }
            }

            item { HorizontalDivider(); Text("🧠 اقتراحات الدمج الإملائي (${suggestions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(suggestions, key = { it.pairKey }) { sug ->
                MoreCard(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("دمج «${sug.olderOrMinorName}» (${sug.countA}) ← «${sug.targetCanonicalName}» (${sug.countB})", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onMergeSuggestion(sug) }, modifier = Modifier.weight(1f)) { Text("دمج الآن") }
                            OutlinedButton(onClick = { onIgnoreSuggestion(sug) }, modifier = Modifier.weight(1f)) { Text("تجاهل") }
                        }
                    }
                }
            }

            item {
                HorizontalDivider()
                Text("🧩 الدمج اليدوي للأصناف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = targetCanonical,
                    onValueChange = { targetCanonical = it },
                    label = { Text("الاسم الموحد المستهدف") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.take(12).forEach { cat ->
                        FilterChip(
                            selected = cat.displayName in manualSelected,
                            onClick = {
                                val next = manualSelected.toMutableSet()
                                if (cat.displayName in next) next.remove(cat.displayName) else next.add(cat.displayName)
                                manualSelected = next
                                if (targetCanonical.isBlank()) targetCanonical = cat.displayName
                            },
                            label = { Text(cat.displayName) }
                        )
                    }
                }
                Button(
                    onClick = {
                        if (manualSelected.isNotEmpty() && targetCanonical.isNotBlank()) {
                            onManualMerge(manualSelected.toList(), targetCanonical)
                            manualSelected = emptySet()
                        } else {
                            onMessage("⚠️ اختر صنفاً واحداً على الأقل واكتب الاسم الموحد")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) { Text("تنفيذ الدمج اليدوي (${manualSelected.size})") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportBackupScreen(
    vm: MainViewModel,
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onBack: () -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val filteredExpenses by vm.filteredExpenses.collectAsStateWithLifecycle()
    val useArabic = settings.useArabicDigits
    var backupPassword by remember { mutableStateOf("") }
    var rtdbUrl by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }
    val autoBackups = remember(refreshKey) { vm.listAutoBackups() }

    val spreadsheetPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.previewSpreadsheetUri(it, "import.xlsx") }
    }
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.restoreJsonFromUri(it, backupPassword.takeIf { p -> p.isNotBlank() }) }
    }

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("الاستيراد والتصدير والترحيل") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📤 التصدير والمشاركة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DateRangeScopeChip(
                            dateRange = dateRangeFilter,
                            useArabicDigits = useArabic,
                            onOpenPicker = onOpenDateRangePicker,
                            onClear = onClearDateRange,
                            fillWidth = true
                        )
                        Text(
                            text = "نطاق التصدير الحالي: ${MoneyUtils.formatCount(filteredExpenses.size, useArabic)} عملية (${MoneyUtils.formatAmount(filteredExpenses.sumOf { it.amountMinor }, useArabic)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.exportExcelFileAndShare() }, modifier = Modifier.weight(1f)) { Text("تصدير Excel") }
                            OutlinedButton(onClick = { vm.exportPdfFileAndShare() }, modifier = Modifier.weight(1f)) { Text("تصدير PDF") }
                        }
                        OutlinedTextField(
                            value = backupPassword,
                            onValueChange = { backupPassword = it },
                            label = { Text("كلمة مرور تشفير النسخة الاحتياطية (اختياري)") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { vm.exportJsonBackupFileAndShare(backupPassword.takeIf { it.isNotBlank() }) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("نسخة احتياطية كاملة JSON (v3.0)") }
                    }
                }
            }

            item {
                MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📥 الاستيراد والاستعادة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = { spreadsheetPicker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("استيراد ملف Excel (.xlsx) أو CSV") }
                        OutlinedButton(
                            onClick = { jsonPicker.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("استعادة نسخة JSON أو ترحيل ملف قديم") }
                    }
                }
            }

            item {
                MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🔄 الترحيل المباشر من الإصدار القديم (RTDB HTTPS)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = rtdbUrl,
                            onValueChange = { rtdbUrl = it },
                            label = { Text("https://...firebaseio.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (rtdbUrl.isBlank()) {
                                    vm.emitSnackbar("⚠️ يرجى إدخال رابط قاعدة البيانات أولاً")
                                } else {
                                    vm.migrateFromLegacyRtdbUrl(rtdbUrl)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("سحب وترحيل البيانات مع المطابقة")
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🗂️ النسخ الاحتياطية المحفوظة (${autoBackups.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { refreshKey++ }) { Text("تحديث") }
                }
            }
            if (autoBackups.isEmpty()) {
                item { Text("لا توجد نسخ محفوظة بعد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(autoBackups, key = { it.absolutePath }) { f ->
                    MoreCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(f.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text("${(f.length() / 1024L).coerceAtLeast(1L)} KB", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { vm.shareBackupFile(f) }) { Text("مشاركة") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    deletedExpenses: List<ExpenseEntity>,
    useArabicDigits: Boolean,
    displayMode: ExpenseDisplayMode = ExpenseDisplayMode.DETAILED_LIST,
    gridColumns: Int = 2,
    onDisplayModeChange: (ExpenseDisplayMode) -> Unit = {},
    onBack: () -> Unit,
    onRestore: (String) -> Unit,
    onPurge: (String) -> Unit,
    onEmptyAll: () -> Unit
) {
    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("سلة المحذوفات (${deletedExpenses.size})") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } },
                actions = {
                    if (deletedExpenses.isNotEmpty()) {
                        TextButton(onClick = onEmptyAll) { Text("تفريغ الكل", color = AppThemes.DangerRed) }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (deletedExpenses.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "العناصر المحذوفة (${MoneyUtils.formatCount(deletedExpenses.size, useArabicDigits)})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        ExpenseDisplayModeBar(
                            currentMode = displayMode,
                            onModeChange = onDisplayModeChange,
                            compactIconOnly = true
                        )
                    }
                }
            }
            if (deletedExpenses.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { Text("السلة فارغة") } }
            } else {
                when (displayMode) {
                    ExpenseDisplayMode.GRID,
                    ExpenseDisplayMode.MEDIUM_GRID -> {
                        val cols = if (displayMode == ExpenseDisplayMode.GRID) gridColumns.coerceIn(2, 3) else 2
                        val rows = deletedExpenses.chunked(cols)
                        itemsIndexed(rows, key = { _, row -> "${displayMode.name}_trash_${row.first().id}" }) { _, rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { exp ->
                                    MoreCard(
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("trash_card_${exp.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(CategoryIconMapper.iconFor(exp.itemName), fontSize = 20.sp)
                                                Text(
                                                    text = MoneyUtils.formatAmount(exp.amountMinor, useArabicDigits),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(
                                                exp.itemName,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (displayMode == ExpenseDisplayMode.MEDIUM_GRID) {
                                                Text(
                                                    "${exp.beneficiary} • ${DateTimeUtils.formatOfficialArabicDate(exp.deletedAt ?: exp.updatedAt, useArabicDigits)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Button(
                                                    onClick = { onRestore(exp.id) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("استرجاع", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                                OutlinedButton(
                                                    onClick = { onPurge(exp.id) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("حذف", color = AppThemes.DangerRed, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                            }
                                        }
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    ExpenseDisplayMode.DETAILED_LIST,
                    ExpenseDisplayMode.TIMELINE -> {
                        items(deletedExpenses, key = { "${displayMode.name}_${it.id}" }) { exp ->
                            MoreCard(
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("trash_card_${exp.id}")
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${CategoryIconMapper.iconFor(exp.itemName, exp.categoryGroup)} ${exp.itemName}", fontWeight = FontWeight.Bold)
                                        Text(MoneyUtils.formatAmount(exp.amountMinor, useArabicDigits), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    val catPart = if (exp.categoryGroup.isNotBlank()) "الصنف: ${exp.categoryGroup} • " else ""
                                    Text("${catPart}المستفيد: ${exp.beneficiary} • حُذف في: ${DateTimeUtils.formatOfficialArabicDate(exp.deletedAt ?: exp.updatedAt, useArabicDigits)}", style = MaterialTheme.typography.bodySmall)
                                    if (exp.notes.isNotBlank()) {
                                        Text("📝 ${exp.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onRestore(exp.id) }, modifier = Modifier.weight(1f)) { Text("استرجاع") }
                                        OutlinedButton(onClick = { onPurge(exp.id) }, modifier = Modifier.weight(1f)) { Text("حذف نهائي", color = AppThemes.DangerRed) }
                                    }
                                }
                            }
                        }
                    }

                    ExpenseDisplayMode.COMPACT_TABLE -> {
                        items(deletedExpenses, key = { "table_${it.id}" }) { exp ->
                            MoreCard(
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("trash_card_${exp.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${CategoryIconMapper.iconFor(exp.itemName, exp.categoryGroup)} ${exp.itemName}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${exp.categoryGroup.ifBlank { "عام" }} • ${MoneyUtils.formatAmount(exp.amountMinor, useArabicDigits)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    TextButton(onClick = { onRestore(exp.id) }) { Text("استرجاع") }
                                    TextButton(onClick = { onPurge(exp.id) }) { Text("حذف", color = AppThemes.DangerRed) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersAndInvitesScreen(
    members: List<MemberDoc>,
    invites: List<InviteDoc>,
    onBack: () -> Unit,
    onCreateInvite: (role: String, maxUses: Int) -> Unit,
    onRevokeInvite: (String) -> Unit,
    onUpdateMember: (uid: String, role: String, status: String) -> Unit
) {
    var role by remember { mutableStateOf("VIEWER") }
    var maxUsesText by remember { mutableStateOf("5") }

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("الأعضاء ورموز الدعوة") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("إنشاء رمز دعوة جديد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = role == "VIEWER", onClick = { role = "VIEWER" }, label = { Text("مشاهد (Viewer)") })
                            FilterChip(selected = role == "EDITOR", onClick = { role = "EDITOR" }, label = { Text("محرر (Editor)") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = maxUsesText, onValueChange = { maxUsesText = it }, label = { Text("الحد الأقصى") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            Button(onClick = { onCreateInvite(role, maxUsesText.toIntOrNull() ?: 5) }) { Text("توليد رمز") }
                        }
                    }
                }
            }

            item { Text("الدعوات (${invites.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(invites, key = { it.id }) { inv ->
                MoreCard(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("🔑 ${inv.id} (${inv.role})", fontWeight = FontWeight.ExtraBold)
                            Text("الاستخدام: ${inv.usedCount}/${inv.maxUses} • ${if (inv.revoked) "ملغاة" else "نشطة"}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!inv.revoked) {
                            TextButton(onClick = { onRevokeInvite(inv.id) }) { Text("إلغاء", color = AppThemes.DangerRed) }
                        }
                    }
                }
            }

            item { Text("الأعضاء (${members.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(members, key = { it.uid }) { m ->
                MoreCard(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.displayName} (${m.role})", fontWeight = FontWeight.Bold)
                            Text("${m.email} • ${m.status}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (m.role != "OWNER") {
                            OutlinedButton(onClick = {
                                val nextStatus = if (m.status == "ACTIVE") "BLOCKED" else "ACTIVE"
                                onUpdateMember(m.uid, m.role, nextStatus)
                            }) {
                                Text(if (m.status == "ACTIVE") "حظر" else "تفعيل")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogsAndDiagnosticsScreen(
    mode: String, // "DIAGNOSTICS" or "LOGS"
    diagnostics: List<DiagnosticCheckResult>,
    isRunning: Boolean,
    errorLogs: List<ErrorLogEntity>,
    activityLogs: List<ActivityLogEntity>,
    auditLogs: List<AuditLogEntity> = emptyList(),
    feedbackList: List<FeedbackEntity> = emptyList(),
    showFeedbackTab: Boolean = true,
    onRunDiagnostics: () -> Unit,
    onClearErrors: () -> Unit,
    onClearActivity: () -> Unit,
    onBack: () -> Unit
) {
    var selectedLogTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text(if (mode == "DIAGNOSTICS") "تشخيص النظام وسجل الأخطاء" else "سجل الزوار والتدقيق") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (mode == "DIAGNOSTICS") {
                item {
                    Button(onClick = onRunDiagnostics, enabled = !isRunning, modifier = Modifier.fillMaxWidth().testTag("run_diagnostics_button")) {
                        Text(if (isRunning) "جاري الفحص..." else "🩺 تشغيل الفحص الشامل (8 اختبارات)")
                    }
                }
                items(diagnostics, key = { it.id }) { d ->
                    val statusEmoji = when (d.status) {
                        DiagnosticStatus.PASS -> "🟢"
                        DiagnosticStatus.WARN -> "🟡"
                        DiagnosticStatus.FAIL -> "🔴"
                    }
                    MoreCard(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("$statusEmoji ${d.id}. ${d.title}", fontWeight = FontWeight.Bold)
                            Text(d.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("سجل الأخطاء (${errorLogs.size})", fontWeight = FontWeight.Bold)
                        if (errorLogs.isNotEmpty()) TextButton(onClick = onClearErrors) { Text("مسح") }
                    }
                }
                items(errorLogs, key = { it.id }) { err ->
                    MoreCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text("${err.level.name}: ${err.message}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(DateTimeUtils.formatTime12Hour(err.at), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else {
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedLogTab == 0,
                            onClick = { selectedLogTab = 0 },
                            label = { Text("الزوار (${activityLogs.size})") },
                            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("logs_tab_visitors")
                        )
                        FilterChip(
                            selected = selectedLogTab == 1,
                            onClick = { selectedLogTab = 1 },
                            label = { Text("سجل التدقيق (${auditLogs.size})") },
                            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("logs_tab_audit")
                        )
                        if (showFeedbackTab) {
                            FilterChip(
                                selected = selectedLogTab == 2,
                                onClick = { selectedLogTab = 2 },
                                label = { Text("التقييمات (${feedbackList.size})") },
                                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("logs_tab_feedback")
                            )
                        }
                    }
                }

                when (selectedLogTab) {
                    0 -> {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("آخر ${activityLogs.size} زيارة", fontWeight = FontWeight.Bold)
                                if (activityLogs.isNotEmpty()) TextButton(onClick = onClearActivity) { Text("مسح السجل") }
                            }
                        }
                        if (activityLogs.isEmpty()) {
                            item {
                                Text("لا توجد زيارات مسجلة بعد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(activityLogs, key = { it.id }) { act ->
                                MoreCard(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("👤 ${act.displayName} (${act.role})", fontWeight = FontWeight.Bold)
                                        Text("${act.deviceLabel} • ${DateTimeUtils.formatOfficialArabicDate(act.at)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (auditLogs.isEmpty()) {
                            item {
                                Text("لا توجد سجلات تدقيق بعد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(auditLogs, key = { it.id }) { log ->
                                MoreCard(
                                    shape = RoundedCornerShape(18.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("audit_log_card_${log.id}")
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = log.action.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Text(
                                                text = "${DateTimeUtils.formatOfficialArabicDate(log.at)} • ${DateTimeUtils.formatTime12Hour(log.at)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${log.actorName} • ${log.entityType} (${log.entityId})",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (log.diffJson.isNotBlank() && log.diffJson != "{}") {
                                            Text(
                                                text = log.diffJson,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (feedbackList.isEmpty()) {
                            item {
                                Text("لا توجد تقييمات مرسلة بعد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(feedbackList, key = { it.id }) { fb ->
                                val stars = "⭐".repeat(fb.rating.coerceIn(1, 5))
                                MoreCard(
                                    shape = RoundedCornerShape(18.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("feedback_card_${fb.id}")
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("$stars (${fb.rating}/5)", fontWeight = FontWeight.Bold)
                                            Text(
                                                DateTimeUtils.formatOfficialArabicDate(fb.at),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (fb.comment.isNotBlank()) {
                                            Text(fb.comment, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text(
                                            text = "${fb.appVersion} • ${fb.androidVersion}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun RecurrenceFreq.arabicLabel(): String = when (this) {
    RecurrenceFreq.DAILY -> "يومي"
    RecurrenceFreq.WEEKLY -> "أسبوعي"
    RecurrenceFreq.MONTHLY -> "شهري"
    RecurrenceFreq.YEARLY -> "سنوي"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringExpensesScreen(
    templates: List<RecurringTemplateEntity>,
    useArabicDigits: Boolean,
    onAddRecurring: (String, String, Long, RecurrenceFreq) -> Unit,
    onLogNow: (RecurringTemplateEntity) -> Unit = {},
    onToggleRecurring: (RecurringTemplateEntity) -> Unit,
    onDeleteRecurring: (String) -> Unit,
    onMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    var item by remember { mutableStateOf("") }
    var beneficiary by remember { mutableStateOf("المنزل") }
    var amt by remember { mutableStateOf("") }
    var freq by remember { mutableStateOf(RecurrenceFreq.MONTHLY) }
    val now = remember(templates.size) { System.currentTimeMillis() }

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("المصروفات المتكررة") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🔁 إضافة مصروف متكرر", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = item,
                            onValueChange = { item = it },
                            label = { Text("البند (مثال: إيجار، إنترنت)") },
                            modifier = Modifier.fillMaxWidth().testTag("recurring_item_input")
                        )
                        OutlinedTextField(
                            value = beneficiary,
                            onValueChange = { beneficiary = it },
                            label = { Text("المستفيد (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("recurring_beneficiary_input")
                        )
                        OutlinedTextField(
                            value = amt,
                            onValueChange = { amt = it },
                            label = { Text("المبلغ بالريال اليمني") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("recurring_amount_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                RecurrenceFreq.DAILY to "يومي",
                                RecurrenceFreq.WEEKLY to "أسبوعي",
                                RecurrenceFreq.MONTHLY to "شهري",
                                RecurrenceFreq.YEARLY to "سنوي"
                            ).forEach { (f, lbl) ->
                                FilterChip(
                                    selected = freq == f,
                                    onClick = { freq = f },
                                    label = { Text(lbl) },
                                    modifier = Modifier.testTag("recurring_freq_${f.name.lowercase()}")
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val m = MoneyUtils.parseAmountToMinor(amt)
                                if (item.isNotBlank() && m != null && m > 0L) {
                                    val cleanBen = beneficiary.trim().ifBlank { "المنزل" }
                                    onAddRecurring(item, cleanBen, m, freq)
                                    item = ""
                                    amt = ""
                                } else {
                                    onMessage("⚠️ أدخل اسم البند ومبلغاً صحيحاً أكبر من صفر")
                                }
                            },
                            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("recurring_save_button")
                        ) { Text("حفظ القالب") }
                    }
                }
            }
            items(templates, key = { it.id }) { t ->
                val isDue = t.enabled && t.nextDueMillis <= now
                MoreCard(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isDue) {
                                Modifier.border(1.2.dp, AppThemes.WarnAmber.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                            } else Modifier
                        )
                        .testTag("recurring_card_${t.id}")
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CategoryIconBadge(
                                    itemName = t.itemName,
                                    size = 40.dp,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${t.itemName} (${t.frequency.arabicLabel()})", fontWeight = FontWeight.Bold)
                                        if (isDue) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = AppThemes.WarnAmber.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = "مستحق الآن",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AppThemes.WarnAmber,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        "${MoneyUtils.formatAmount(t.amountMinor, useArabicDigits)} • ${t.beneficiary}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "الموعد القادم: ${DateTimeUtils.formatOfficialArabicDate(t.nextDueMillis, useArabicDigits)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            val sound = LocalSoundManager.current
                            Switch(
                                checked = t.enabled,
                                onCheckedChange = { next ->
                                    sound?.play(if (next) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                    onToggleRecurring(t)
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onLogNow(t) }, modifier = Modifier.weight(1f).sizeIn(minHeight = 48.dp)) {
                                Text("تسجيل الآن")
                            }
                            TextButton(onClick = { onDeleteRecurring(t.id) }, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                                Text("حذف", color = AppThemes.DangerRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAppScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("عن التطبيق") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("مسار", fontSize = 42.sp, fontWeight = FontWeight.Black)
            Text(stringResource(R.string.app_full_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.splash_version, BuildConfig.VERSION_NAME), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            HorizontalDivider()
            Text(stringResource(R.string.author_name_info), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.author_name_en), style = MaterialTheme.typography.bodyMedium)
            Text("📞 ${stringResource(R.string.author_phone)}", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "بُني للعمل الكامل دون اتصال بالإنترنت مع المزامنة السحابية الآمنة، البحث الفوري، الميزانيات السائلة، وتقارير Excel/PDF/WhatsApp.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
