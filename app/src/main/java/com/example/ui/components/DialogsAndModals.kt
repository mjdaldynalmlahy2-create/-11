package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.sizeIn
import com.example.BuildConfig
import com.example.R
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.ModalSoundEffect
import com.example.core.audio.SoundEvent
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.update.AppReleaseMetadata
import com.example.core.update.AppUpdateState
import com.example.domain.ImportPreviewResult
import com.example.domain.MigrationReconciliationReport
import com.example.domain.SharedBudgetPayload
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.AppThemes
import kotlinx.coroutines.delay
import org.json.JSONObject

@Composable
fun SecurityStatementDialog(
    onDismiss: (dontShowAgain: Boolean) -> Unit
) {
    val p1 = stringResource(R.string.security_p1)
    val p2 = stringResource(R.string.security_p2)
    val p3 = stringResource(R.string.security_p3)
    val p4 = stringResource(R.string.security_p4)
    val closing = stringResource(R.string.security_closing)
    val fullBody = remember(p1, p2, p3, p4, closing) { "$p1\n\n$p2\n\n$p3\n\n$p4\n\n$closing" }

    var charCount by remember { mutableIntStateOf(0) }
    var dontShowAgain by remember { mutableStateOf(false) }
    ModalSoundEffect()

    LaunchedEffect(fullBody) {
        while (charCount < fullBody.length) {
            charCount = (charCount + 4).coerceAtMost(fullBody.length)
            delay(18L)
        }
    }

    Dialog(
        onDismissRequest = { onDismiss(dontShowAgain) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LuxuryDialogContainer {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .testTag("security_statement_dialog"),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 8.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IslamicGeometricWatermark(
                        modifier = Modifier.matchParentSize(),
                        tint = MaterialTheme.colorScheme.primary,
                        alpha = 0.04f
                    )
                    Column(
                        modifier = Modifier
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.security_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = fullBody.take(charCount),
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 24.sp
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "﴿ ${stringResource(R.string.verse_1)} ﴾",
                            fontFamily = AmiriFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "﴿ ${stringResource(R.string.verse_2)} ﴾",
                            fontFamily = AmiriFontFamily,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dontShowAgain, onCheckedChange = { dontShowAgain = it })
                    Text("لا تُظهر هذه الرسالة مرة أخرى", style = MaterialTheme.typography.bodyMedium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (charCount < fullBody.length) {
                        OutlinedButton(onClick = { charCount = fullBody.length }, modifier = Modifier.weight(1f)) {
                            Text("عرض الكل")
                        }
                    }
                    Button(
                        onClick = { onDismiss(dontShowAgain) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("security_dialog_confirm")
                    ) {
                        Text("متابعة")
                    }
                }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveIntroDialog(
    onFinish: () -> Unit
) {
    val sound = LocalSoundManager.current
    val steps = listOf(
        "أهلاً بك في مصاريف العائلة 2.0" to "تسجيل سريع للمصاريف بالذكاء المحلي أو الإملاء الصوتي مع عمل كامل دون إنترنت.",
        "لوحة التحكم والفلاتر المتعددة" to "اختر شهراً أو عدة أشهر لمقارنة الصرف ومتابعة الحد اليومي الآمن فوراً.",
        "الميزانيات السائلة والتنبيهات" to "تابع نسبة الصرف لكل صنف عبر شريط سائل تفاعلي ينبهك عند 80% و100%.",
        "الذمم والملاحظات العائلية" to "أدر الديون والمستحقات وسددها بدفعات، وتواصل مع أفراد العائلة بملاحظات فورية.",
        "المزامنة السحابية والأمان" to "كل بياناتك محفوظة محلياً وتُرفع بأمان لسحابة Google Firestore مع دعم النسخ المشفر."
    )
    var stepIdx by remember { mutableIntStateOf(0) }
    ModalSoundEffect()

    LaunchedEffect(stepIdx) {
        if (stepIdx > 0) {
            sound?.play(SoundEvent.TAP)
        }
    }

    AlertDialog(
        onDismissRequest = onFinish,
        title = { Text("${stepIdx + 1}/${steps.size} • ${steps[stepIdx].first}") },
        text = { Text(steps[stepIdx].second, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            Button(onClick = {
                if (stepIdx < steps.lastIndex) stepIdx++ else onFinish()
            }) {
                Text(if (stepIdx < steps.lastIndex) "التالي" else "ابدأ الآن")
            }
        },
        dismissButton = {
            TextButton(onClick = onFinish) {
                Text("تخطي")
            }
        }
    )
}

@Composable
fun SyncReminderDialog(
    onSyncNow: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalSoundEffect()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("تذكير بالمزامنة") },
        text = { Text("لم يتم جلب آخر بيانات العائلة من السحابة بعد. هل ترغب بالمزامنة الآن؟") },
        confirmButton = {
            Button(onClick = {
                onDismiss()
                onSyncNow()
            }) { Text("مزامنة الآن ⚡") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لاحقاً") }
        }
    )
}

@Composable
fun ViewerRatingDialog(
    onSubmit: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sound = LocalSoundManager.current
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    ModalSoundEffect()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تقييم التطبيق") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("كيف كانت تجربتك في متابعة مصاريف العائلة؟")
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    (1..5).forEach { idx ->
                        IconButton(onClick = {
                            stars = idx
                            sound?.play(SoundEvent.forStar(idx))
                        }) {
                            Icon(
                                imageVector = if (idx <= stars) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "$idx نجوم",
                                tint = AppThemes.WarnAmber
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("اقتراح أو ملاحظة (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(stars, comment) }) { Text("إرسال التقييم") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لاحقاً") }
        }
    )
}

@Composable
fun DeleteAllCountdownDialog(
    hasLocalPin: Boolean,
    onConfirmedWithPin: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sound = LocalSoundManager.current
    var countdown by remember { mutableIntStateOf(5) }
    var pin by remember { mutableStateOf("") }
    ModalSoundEffect()

    LaunchedEffect(Unit) {
        while (countdown > 0) {
            sound?.play(SoundEvent.COUNTDOWN_TICK)
            delay(1000L)
            countdown--
        }
        sound?.play(SoundEvent.COUNTDOWN_FINAL)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = AppThemes.DangerRed) },
        title = { Text("حذف جميع البيانات نهائياً!") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("سيتم أخذ نسخة احتياطية تلقائية ثم مسح جميع المصاريف والملاحظات. لا يمكن التراجع عن هذا الإجراء محلياً.")
                if (hasLocalPin) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        label = { Text("أدخل رمز الأمان PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmedWithPin(pin.takeIf { hasLocalPin }) },
                enabled = countdown == 0,
                colors = ButtonDefaults.buttonColors(containerColor = AppThemes.DangerRed)
            ) {
                Text(if (countdown > 0) "انتظر ($countdown)" else "تأكيد الحذف الكامل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun SharedBudgetImportDialog(
    payload: SharedBudgetPayload,
    onApply: (Map<String, Long>) -> Unit,
    onDismiss: () -> Unit
) {
    val editableMap = remember(payload) {
        mutableStateMapOf<String, String>().apply {
            payload.budgetsMajor.forEach { (k, v) -> put(k, v.toString()) }
        }
    }
    ModalSoundEffect()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("استيراد خطة ميزانية (${payload.month}/${payload.year})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("يمكنك تعديل المبالغ قبل اعتمادها:")
                editableMap.keys.toList().forEach { key ->
                    OutlinedTextField(
                        value = editableMap[key].orEmpty(),
                        onValueChange = { editableMap[key] = it },
                        label = { Text(key) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val out = editableMap.mapValues { it.value.toLongOrNull() ?: 0L }
                onApply(out)
            }) { Text("تطبيق الميزانية") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun ConflictResolutionDialog(
    conflicts: List<ExpenseEntity>,
    useArabicDigits: Boolean,
    onResolve: (id: String, keepLocal: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalSoundEffect()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مراجعة تعارضات المزامنة (${conflicts.size})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (conflicts.isEmpty()) {
                    Text("لا توجد تعارضات متبقية.")
                } else {
                    conflicts.forEach { local ->
                        val remoteJson = runCatching { JSONObject(local.conflictPayloadJson ?: "{}") }.getOrNull()
                        val remoteAmt = remoteJson?.optLong("amountMinor", local.amountMinor) ?: local.amountMinor
                        val remoteItem = remoteJson?.optString("itemName", local.itemName) ?: local.itemName
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("محلي: ${local.itemName} — ${MoneyUtils.formatAmount(local.amountMinor, useArabicDigits)}", fontWeight = FontWeight.Bold)
                                Text("سحابي: $remoteItem — ${MoneyUtils.formatAmount(remoteAmt, useArabicDigits)}", color = MaterialTheme.colorScheme.primary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onResolve(local.id, true) }, modifier = Modifier.weight(1f)) {
                                        Text("اعتماد المحلي")
                                    }
                                    Button(onClick = { onResolve(local.id, false) }, modifier = Modifier.weight(1f)) {
                                        Text("اعتماد السحابي")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
fun ImportPreviewDialog(
    preview: ImportPreviewResult,
    onConfirm: (includeDuplicates: Boolean, overwriteConflicts: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var includeDupes by remember { mutableStateOf(false) }
    var overwriteConflicts by remember { mutableStateOf(false) }
    ModalSoundEffect()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("معاينة الاستيراد الذكي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🟢 عناصر جديدة صالحة: ${preview.uniqueRows.size}", color = AppThemes.SafeGreen, fontWeight = FontWeight.Bold)
                Text("🟡 مكررات محتملة: ${preview.duplicateRows.size}", color = AppThemes.WarnAmber)
                Text("🔴 تعارض مع تعديل يدوي: ${preview.conflictRows.size}", color = AppThemes.DangerRed)
                if (preview.errors.isNotEmpty()) {
                    Text("⚠️ ملاحظات: ${preview.errors.take(3).joinToString(" | ")}", style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                if (preview.duplicateRows.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeDupes, onCheckedChange = { includeDupes = it })
                        Text("استيراد العناصر المكررة أيضاً")
                    }
                }
                if (preview.conflictRows.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = overwriteConflicts, onCheckedChange = { overwriteConflicts = it })
                        Text("استبدال السجلات المعدّلة يدوياً")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(includeDupes, overwriteConflicts) }) {
                Text("استيراد الآن")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun MigrationReportDialog(
    report: MigrationReconciliationReport,
    useArabicDigits: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تقرير مطابقة الترحيل والاستعادة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("✅ مصاريف مستوردة: ${report.expensesImported}")
                Text("⏭️ متخطاة مسبقاً: ${report.expensesSkippedExisting}")
                Text("💳 ذمم/ديون: ${report.receivablesImported} (دفعات: ${report.paymentsImported})")
                Text("📝 ملاحظات: ${report.notesImported} | ميزانيات: ${report.budgetsImported}")
                HorizontalDivider()
                Text("إجمالي المصدر: ${MoneyUtils.formatAmount(report.legacyTotalMinor, useArabicDigits)}")
                Text("إجمالي المستورد: ${MoneyUtils.formatAmount(report.importedTotalMinor, useArabicDigits)}")
                Text(
                    text = if (report.totalMatches) "🟢 المطابقة المالية متطابقة 100%" else "🟡 توجد سجلات متخطاة أو فروقات جزئية",
                    fontWeight = FontWeight.Bold,
                    color = if (report.totalMatches) AppThemes.SafeGreen else AppThemes.WarnAmber
                )
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("تم") } }
    )
}

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onDownloadClick: () -> Unit,
    onInstallOrGrantPermissionClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val release: AppReleaseMetadata? = when (state) {
        is AppUpdateState.Available -> state.release
        is AppUpdateState.Downloading -> state.release
        is AppUpdateState.Verifying -> state.release
        is AppUpdateState.ReadyToInstall -> state.release
        is AppUpdateState.Error -> state.release
        else -> null
    }
    val canDismiss = state !is AppUpdateState.Verifying
    ModalSoundEffect()

    Dialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss
        )
    ) {
        LuxuryDialogContainer {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .testTag("app_update_dialog"),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 8.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IslamicGeometricWatermark(
                        modifier = Modifier.matchParentSize(),
                        tint = MaterialTheme.colorScheme.primary,
                        alpha = 0.04f
                    )
                    Column(
                        modifier = Modifier
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = "تحديث التطبيق",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (release != null) {
                                        "يتوفر تحديث جديد (${release.versionName})"
                                    } else {
                                        "تحديث مصاريف العائلة"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "الإصدار الحالي: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (release != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "الإصدار الجديد: ${release.versionName} (#${release.versionCode})",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = release.releaseNotes,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.VerifiedUser,
                                            contentDescription = null,
                                            tint = AppThemes.SafeGreen
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "تُفحص بصمة SHA-256 وتطابق التوقيع الرقمي وتبقى جميع بياناتك ومرفقاتك محفوظة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        when (state) {
                            is AppUpdateState.Checking -> {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text("جاري التحقق من أحدث إصدار على GitHub Releases...")
                            }

                            is AppUpdateState.Downloading -> {
                                val pct = state.progressPercent.coerceIn(0, 100)
                                val downloadedMb = state.downloadedBytes / (1024.0 * 1024.0)
                                val totalMb = if (state.totalBytes > 0L) state.totalBytes / (1024.0 * 1024.0) else 0.0
                                LinearProgressIndicator(
                                    progress = { if (state.totalBytes > 0L) pct / 100f else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("update_download_progress")
                                )
                                Text(
                                    text = if (totalMb > 0.0) {
                                        "جاري تنزيل التحديث: $pct% (${"%.1f".format(downloadedMb)} / ${"%.1f".format(totalMb)} م.ب)"
                                    } else {
                                        "جاري تنزيل التحديث: ${"%.1f".format(downloadedMb)} م.ب"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            is AppUpdateState.Verifying -> {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "جاري التحقق من بصمة SHA-256 واسم الحزمة وتطابق شهادة التوقيع...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            is AppUpdateState.ReadyToInstall -> {
                                Surface(
                                    color = AppThemes.SafeGreen.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (state.needsUnknownSourcesPermission) {
                                            "تم تنزيل التحديث والتحقق من سلامته وتوقيعه بنجاح. يرجى تفعيل إذن تثبيت التطبيقات من هذا المصدر ثم الضغط على تثبيت."
                                        } else {
                                            "تم تنزيل التحديث والتحقق من SHA-256 وشهادة التوقيع بنجاح ✓ جاهز للتثبيت عبر مثبت Android الرسمي مع بقاء جميع بياناتك."
                                        },
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            is AppUpdateState.Error -> {
                                Surface(
                                    color = AppThemes.DangerRed.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.message,
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AppThemes.DangerRed
                                    )
                                }
                            }

                            is AppUpdateState.Available -> Unit
                            is AppUpdateState.UpToDate -> {
                                Text("أنت تستخدم أحدث إصدار من التطبيق (${state.currentVersionName}).")
                            }
                            AppUpdateState.Idle -> Unit
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (state) {
                                is AppUpdateState.Available -> {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(1f)
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("update_later_button")
                                    ) {
                                        Text(stringResource(R.string.update_later_button))
                                    }
                                    Button(
                                        onClick = onDownloadClick,
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("update_now_button")
                                    ) {
                                        Icon(Icons.Default.CloudDownload, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.update_now_button))
                                    }
                                }

                                is AppUpdateState.ReadyToInstall -> {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(1f)
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("update_later_button")
                                    ) {
                                        Text(stringResource(R.string.update_later_button))
                                    }
                                    Button(
                                        onClick = onInstallOrGrantPermissionClick,
                                        modifier = Modifier
                                            .weight(1.5f)
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag(
                                                if (state.needsUnknownSourcesPermission) {
                                                    "grant_install_permission_button"
                                                } else {
                                                    "install_update_button"
                                                }
                                            )
                                    ) {
                                        Text(
                                            if (state.needsUnknownSourcesPermission) {
                                                "منح إذن التثبيت"
                                            } else {
                                                stringResource(R.string.update_install_button)
                                            }
                                        )
                                    }
                                }

                                is AppUpdateState.Error -> {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(1f)
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("update_later_button")
                                    ) {
                                        Text("إغلاق")
                                    }
                                    Button(
                                        onClick = onRetryClick,
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("update_retry_button")
                                    ) {
                                        Text("إعادة المحاولة")
                                    }
                                }

                                is AppUpdateState.Downloading -> {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("update_later_button")
                                    ) {
                                        Text("متابعة في الخلفية")
                                    }
                                }

                                is AppUpdateState.Verifying -> Unit

                                is AppUpdateState.Checking,
                                is AppUpdateState.UpToDate,
                                AppUpdateState.Idle -> {
                                    Button(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .sizeIn(minHeight = 48.dp)
                                    ) {
                                        Text("إغلاق")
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

