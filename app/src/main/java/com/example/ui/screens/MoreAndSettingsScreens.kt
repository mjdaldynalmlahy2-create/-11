package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SpeakerNotes
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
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
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.core.database.ErrorLogEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.RecurrenceFreq
import com.example.core.database.RecurringTemplateEntity
import com.example.core.network.InviteDoc
import com.example.core.network.MemberDoc
import com.example.domain.DiagnosticCheckResult
import com.example.domain.DiagnosticStatus
import com.example.domain.DuplicateGroup
import com.example.domain.SmartCorrectionSuggestion
import com.example.ui.components.DeleteAllCountdownDialog
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.theme.AppThemes
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.MainViewModel
import java.io.File
import kotlin.math.roundToInt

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
    DIAGNOSTICS,
    SETTINGS,
    ABOUT
}

@Composable
fun MoreMenuScreen(
    settings: AppUserSettings,
    deletedCount: Int,
    conflictCount: Int,
    onNavigate: (MoreSubRoute) -> Unit,
    onOpenConflicts: () -> Unit,
    onSyncNow: () -> Unit
) {
    val isOwner = settings.activeRole == "OWNER"
    val items = buildList {
        add(Triple(MoreSubRoute.RECEIVABLES, "الذمم والمستحقات والديون", Icons.Default.AccountBalanceWallet))
        add(Triple(MoreSubRoute.NOTES, "الملاحظات والتواصل العائلي", Icons.Default.SpeakerNotes))
        add(Triple(MoreSubRoute.THEMES, "المظاهر (10 ثيمات ليلية ونهارية)", Icons.Default.Palette))
        add(Triple(MoreSubRoute.SOUND, "الصوت والاهتزاز (المؤثرات والليل الذكي)", Icons.Default.GraphicEq))
        if (isOwner || settings.activeRole == "EDITOR") {
            add(Triple(MoreSubRoute.CLEANUP, "التنظيف الذكي ودمج المكررات", Icons.Default.AutoFixHigh))
            add(Triple(MoreSubRoute.IMPORT_EXPORT, "الاستيراد والتصدير والترحيل والنسخ", Icons.Default.Backup))
            add(Triple(MoreSubRoute.TRASH, "سلة المحذوفات ($deletedCount)", Icons.Default.RestoreFromTrash))
            add(Triple(MoreSubRoute.RECURRING, "المصاريف المتكررة وأسعار الصرف", Icons.Default.Repeat))
        }
        if (isOwner) {
            add(Triple(MoreSubRoute.MEMBERS, "الأعضاء ورموز الدعوة", Icons.Default.Group))
            add(Triple(MoreSubRoute.LOGS, "سجل الزوار والمراجعة", Icons.Default.Group))
        }
        add(Triple(MoreSubRoute.DIAGNOSTICS, "تشخيص النظام وسجل الأخطاء", Icons.Default.BugReport))
        add(Triple(MoreSubRoute.SETTINGS, "الإعدادات الشاملة والأمان", Icons.Default.Settings))
        add(Triple(MoreSubRoute.ABOUT, "عن التطبيق والمطور", Icons.Default.Info))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("more_menu_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(settings.activeFamilyName.ifBlank { "الوضع المحلي" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("الصفة: ${settings.activeRole} • ${settings.visitorName.ifBlank { "المالك" }}", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = onSyncNow) {
                        Icon(Icons.Default.Sync, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("مزامنة")
                    }
                }
            }
        }
        if (conflictCount > 0) {
            item {
                Button(
                    onClick = onOpenConflicts,
                    colors = ButtonDefaults.buttonColors(containerColor = AppThemes.WarnAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("⚠️ حل تعارضات المزامنة ($conflictCount)")
                }
            }
        }
        items(items, key = { it.first.name }) { (route, label, icon) ->
            Card(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(route) }
                    .testTag("more_item_${route.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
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
            TopAppBar(
                title = { Text("المظاهر (10 ثيمات)") },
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
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
                Card(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    settings: AppUserSettings,
    biometricEnabled: Boolean,
    appLockEnabled: Boolean,
    flagSecureEnabled: Boolean,
    onOpenSoundSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val fragActivity = context as? FragmentActivity
    val hasLocalPin by vm.hasLocalPin.collectAsStateWithLifecycle()
    var monthlyBudgetStr by remember(settings.monthlyBudgetMinor) {
        mutableStateOf(if (settings.monthlyBudgetMinor > 0L) (settings.monthlyBudgetMinor / 100L).toString() else "")
    }
    var customTicker by remember(settings.customTickerText) { mutableStateOf(settings.customTickerText) }
    var reminderTime by remember(settings.reminderTime) { mutableStateOf(settings.reminderTime) }
    var pinInput by remember { mutableStateOf("") }
    var secretPassInput by remember { mutableStateOf("") }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات الشاملة والأمان") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. General & Budgets
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("💰 الميزانية والشريط", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = monthlyBudgetStr,
                                onValueChange = { monthlyBudgetStr = it },
                                label = { Text("الميزانية الشهرية العامة (ريال يمني)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = { vm.setMonthlyBudgetMajor(monthlyBudgetStr.toLongOrNull() ?: 0L) }) { Text("حفظ") }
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

            // 2. Display & Accessibility
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("🎨 العرض والتخصيص", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("حجم الخط: ${(settings.fontScale * 100).roundToInt()}%")
                        Slider(value = settings.fontScale, onValueChange = { vm.setFontScale(it) }, valueRange = 0.8f..1.5f)
                        Text("تكبير الواجهة: ${(settings.uiZoom * 100).roundToInt()}%")
                        Slider(value = settings.uiZoom, onValueChange = { vm.setUiZoom(it) }, valueRange = 0.5f..2.0f)
                        SettingSwitchRow("أرقام عربية (١٢٣)", settings.useArabicDigits) { vm.setUseArabicDigits(it) }
                        SettingSwitchRow("إظهار التاريخ الهجري", settings.showHijriDate) { vm.setShowHijriDate(it) }
                        SettingSwitchRow("وضع ملء الشاشة", settings.fullscreenMode) { vm.setFullscreenMode(it) }
                        SettingSwitchRow("إظهار الشريط السفلي المتحرك", settings.showTicker) { vm.setShowTicker(it) }
                        SettingSwitchRow("إظهار الختم العائم", settings.showFloatingStamp) { vm.setShowStamp(it) }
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
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("☁️ المزامنة والإشعارات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(SyncMode.AUTO to "تلقائي", SyncMode.MANUAL to "يدوي", SyncMode.OFFLINE_FROZEN to "وضع القطع").forEach { (m, lbl) ->
                                FilterChip(selected = settings.syncMode == m, onClick = { vm.setSyncMode(m) }, label = { Text(lbl) })
                            }
                        }
                        SettingSwitchRow("تفعيل الإشعارات", settings.notificationsEnabled) { vm.setNotificationsEnabled(it) }
                        SettingSwitchRow("تنبيه دخول الزوار", settings.visitorNotificationsEnabled) { vm.setVisitorNotifications(it) }
                        SettingSwitchRow("تخطي التذكير إذا سجلت مصروفاً اليوم", settings.skipReminderIfLoggedToday) { vm.setSkipReminderToday(it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = reminderTime, onValueChange = { reminderTime = it }, label = { Text("وقت التذكير اليومي (HH:mm)") }, modifier = Modifier.weight(1f))
                            Button(onClick = { vm.setReminderTime(reminderTime) }) { Text("حفظ") }
                        }
                        OutlinedButton(
                            onClick = onOpenSoundSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_sound_settings_from_settings")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("إعدادات الصوت والاهتزاز والاستماع للأصوات")
                        }
                    }
                }
            }

            // 4. Security & Privacy
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🔐 الأمان والخصوصية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SettingSwitchRow("قفل التطبيق عند العودة (>30ث)", appLockEnabled) { vm.setAppLockEnabled(it) }
                        SettingSwitchRow("تفعيل البصمة للعمليات الحساسة", biometricEnabled) { vm.setBiometricEnabled(it) }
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
                                label = { Text("تعيين/تحديث رمز PIN محلي") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                vm.saveLocalPin(pinInput)
                                if (pinInput.length >= 4) {
                                    pinInput = ""
                                }
                            }) { Text("حفظ") }
                        }
                        if (settings.activeRole == "OWNER") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = secretPassInput,
                                    onValueChange = { secretPassInput = it },
                                    label = { Text("تحديث كلمة مرور الدخول الخاص") },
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
                                        if (secretPassInput.trim().length >= 3) {
                                            secretPassInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("secret_access_password_save_button")
                                ) { Text("حفظ") }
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
                            Icon(Icons.Default.Group, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تبديل الدور / العائلة")
                        }
                        OutlinedButton(onClick = { vm.signOut(context) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Logout, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تسجيل الخروج")
                        }
                    }
                }
            }

            // 5. Demo Data (12 months)
            if (settings.activeRole != "VIEWER") {
                item {
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

            // 6. Danger Zone
            if (settings.activeRole == "OWNER") {
                item {
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("⚠️ منطقة الخطر", color = AppThemes.DangerRed, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { showDeleteAllDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = AppThemes.DangerRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null)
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
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    switchTestTag: String? = null,
    onChange: (Boolean) -> Unit
) {
    val sound = LocalSoundManager.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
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
            TopAppBar(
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
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
    onBack: () -> Unit
) {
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
            TopAppBar(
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
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📤 التصدير والمشاركة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
                    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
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
            TopAppBar(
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
                    ExpenseDisplayModeBar(
                        currentMode = displayMode,
                        onModeChange = onDisplayModeChange,
                        compact = true
                    )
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
                                    Card(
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

                    ExpenseDisplayMode.DETAILED_LIST -> {
                        items(deletedExpenses, key = { it.id }) { exp ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("trash_card_${exp.id}")
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${CategoryIconMapper.iconFor(exp.itemName)} ${exp.itemName} — ${MoneyUtils.formatAmount(exp.amountMinor, useArabicDigits)}", fontWeight = FontWeight.Bold)
                                    Text("المستفيد: ${exp.beneficiary} • حُذف في: ${DateTimeUtils.formatOfficialArabicDate(exp.deletedAt ?: exp.updatedAt, useArabicDigits)}", style = MaterialTheme.typography.bodySmall)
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
            TopAppBar(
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
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsAndDiagnosticsScreen(
    mode: String, // "DIAGNOSTICS" or "LOGS"
    diagnostics: List<DiagnosticCheckResult>,
    isRunning: Boolean,
    errorLogs: List<ErrorLogEntity>,
    activityLogs: List<ActivityLogEntity>,
    onRunDiagnostics: () -> Unit,
    onClearErrors: () -> Unit,
    onClearActivity: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (mode == "DIAGNOSTICS") "تشخيص النظام وسجل الأخطاء" else "سجل الزوار والنشاط") },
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
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
                    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text("${err.level.name}: ${err.message}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(DateTimeUtils.formatTime12Hour(err.at), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("آخر ${activityLogs.size} زيارة", fontWeight = FontWeight.Bold)
                        if (activityLogs.isNotEmpty()) TextButton(onClick = onClearActivity) { Text("مسح السجل") }
                    }
                }
                items(activityLogs, key = { it.id }) { act ->
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("👤 ${act.displayName} (${act.role})", fontWeight = FontWeight.Bold)
                            Text("${act.deviceLabel} • ${DateTimeUtils.formatOfficialArabicDate(act.at)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var amt by remember { mutableStateOf("") }
    var freq by remember { mutableStateOf(RecurrenceFreq.MONTHLY) }

    Scaffold(
        topBar = {
            TopAppBar(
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
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🔁 إضافة مصروف متكرر", fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = item, onValueChange = { item = it }, label = { Text("البند (مثال: إيجار، إنترنت)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("المبلغ بالريال اليمني") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(RecurrenceFreq.DAILY to "يومي", RecurrenceFreq.WEEKLY to "أسبوعي", RecurrenceFreq.MONTHLY to "شهري").forEach { (f, lbl) ->
                                FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(lbl) })
                            }
                        }
                        Button(onClick = {
                            val m = MoneyUtils.parseAmountToMinor(amt)
                            if (item.isNotBlank() && m != null && m > 0L) {
                                onAddRecurring(item, "المنزل", m, freq)
                                item = ""
                                amt = ""
                            } else {
                                onMessage("⚠️ أدخل اسم البند ومبلغاً صحيحاً أكبر من صفر")
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("حفظ القالب") }
                    }
                }
            }
            items(templates, key = { it.id }) { t ->
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${t.itemName} (${t.frequency.name})", fontWeight = FontWeight.Bold)
                                Text(MoneyUtils.formatAmount(t.amountMinor, useArabicDigits), style = MaterialTheme.typography.bodySmall)
                                Text("الموعد القادم: ${DateTimeUtils.formatOfficialArabicDate(t.nextDueMillis, useArabicDigits)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            OutlinedButton(onClick = { onLogNow(t) }, modifier = Modifier.weight(1f)) {
                                Text("تسجيل الآن")
                            }
                            TextButton(onClick = { onDeleteRecurring(t.id) }) {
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
            TopAppBar(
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
            Text("💰", fontSize = 56.sp)
            Text(stringResource(R.string.app_full_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.splash_version), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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
