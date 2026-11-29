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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.R
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.ModalSoundEffect
import com.example.core.audio.SoundEvent
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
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
