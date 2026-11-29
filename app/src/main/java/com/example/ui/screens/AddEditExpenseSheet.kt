package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.rememberAsyncImagePainter
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.ModalSoundEffect
import com.example.core.audio.SoundEvent
import com.example.core.common.ArabicTextUtils
import com.example.core.common.CategoryIconMapper
import com.example.core.common.CustomQuickButton
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.QuickExpenseParser
import com.example.core.database.CurrencyRateEntity
import com.example.core.database.ExpenseEntity
import com.example.domain.ConsumptionTracker
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.theme.AppThemes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseSheet(
    editingExpense: ExpenseEntity?,
    existingExpenses: List<ExpenseEntity>,
    currencies: List<CurrencyRateEntity>,
    defaultCurrency: String,
    useArabicDigits: Boolean,
    prefillQuickButton: CustomQuickButton? = null,
    onSave: (
        editingId: String?,
        itemName: String,
        beneficiary: String,
        amountMinor: Long,
        currency: String,
        fxRate: Double?,
        notes: String,
        spentAtMillis: Long,
        attachmentUris: List<Uri>
    ) -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val sound = LocalSoundManager.current
    ModalSoundEffect()

    var quickSentence by remember { mutableStateOf("") }
    var itemName by remember(editingExpense, prefillQuickButton) {
        mutableStateOf(editingExpense?.itemName ?: prefillQuickButton?.itemName ?: "")
    }
    var beneficiary by remember(editingExpense, prefillQuickButton) {
        mutableStateOf(editingExpense?.beneficiary ?: prefillQuickButton?.beneficiary ?: "المنزل")
    }
    var amountText by remember(editingExpense) {
        mutableStateOf(
            editingExpense?.let { exp ->
                val rawMinor = if (exp.currency != "YER" && exp.fxRate != null && exp.fxRate > 0.0) {
                    kotlin.math.round(exp.amountMinor.toDouble() / exp.fxRate).toLong()
                } else {
                    exp.amountMinor
                }
                MoneyUtils.toMajorDouble(rawMinor).toString().removeSuffix(".0")
            } ?: ""
        )
    }
    var selectedCurrency by remember(editingExpense, prefillQuickButton) {
        mutableStateOf(editingExpense?.currency ?: prefillQuickButton?.currency ?: defaultCurrency)
    }
    var notes by remember(editingExpense) { mutableStateOf(editingExpense?.notes ?: "") }
    var spentAtMillis by remember(editingExpense) { mutableLongStateOf(editingExpense?.spentAt ?: System.currentTimeMillis()) }
    var dateInput by remember(editingExpense) { mutableStateOf(DateTimeUtils.formatIsoDate(editingExpense?.spentAt ?: System.currentTimeMillis())) }

    val pickedUris = remember { mutableStateListOf<Uri>() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCameraDialog by remember { mutableStateOf(false) }
    var pendingSimilarConfirm by remember { mutableStateOf<Pair<ExpenseEntity, Long>?>(null) }

    val top5Items = remember(existingExpenses) {
        existingExpenses.groupingBy { it.itemName }.eachCount()
            .entries.sortedByDescending { it.value }.take(5).map { it.key }
    }
    val itemSuggestions = remember(existingExpenses, itemName) {
        val q = ArabicTextUtils.normalizeArabic(itemName)
        existingExpenses.map { it.itemName }.distinct()
            .filter { q.isNotBlank() && ArabicTextUtils.normalizeArabic(it).contains(q) && it != itemName }
            .take(5)
    }

    val repeatDays = remember(itemName, spentAtMillis, existingExpenses) {
        if (itemName.isBlank()) null
        else ConsumptionTracker.findPreviousPurchaseInSameMonth(itemName, spentAtMillis, existingExpenses)
    }

    val beneficiaryPresets = listOf("المنزل", "الأب", "الأم", "الأولاد", "السيارة", "مشترك")

    // Photo Picker (Zero permission per Google Play Policy)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        uris.forEach { u ->
            if (pickedUris.size < 5 && u !in pickedUris) pickedUris.add(u)
        }
    }

    // Runtime Camera permission
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showCameraDialog = true else onMessage("⚠️ يلزم إذن الكاميرا لالتقاط صورة الفاتورة")
    }

    // Voice SpeechRecognizer + runtime RECORD_AUDIO permission
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                quickSentence = spoken
                val parsed = QuickExpenseParser.parse(spoken)
                if (parsed.itemName.isNotBlank()) itemName = parsed.itemName
                parsed.amountMinor?.let { amountText = MoneyUtils.toMajorDouble(it).toString().removeSuffix(".0") }
                parsed.spentAtMillis?.let {
                    spentAtMillis = it
                    dateInput = DateTimeUtils.formatIsoDate(it)
                }
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-YE")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث بمصروفك (مثال: اشتريت غاز 3000 ريال)")
            }
            runCatching { speechLauncher.launch(intent) }
                .onFailure { onMessage("الإملاء الصوتي غير متوفر على هذا الجهاز") }
        } else {
            onMessage("⚠️ يلزم إذن الميكروفون للإدخال الصوتي")
        }
    }

    fun triggerSave(forceBypassSimilarCheck: Boolean = false) {
        val minor = MoneyUtils.parseAmountToMinor(amountText)
        if (itemName.isBlank()) {
            onMessage("⚠️ يرجى إدخال اسم البند")
            return
        }
        if (minor == null || minor <= 0L) {
            onMessage("⚠️ المبلغ غير صالح!")
            return
        }
        val resolvedMillis = DateTimeUtils.resolveExpenseTimestamp(dateInput, spentAtMillis)
        val fx = currencies.firstOrNull { it.code == selectedCurrency }?.rateToBase

        if (!forceBypassSimilarCheck && editingExpense == null) {
            val norm = ArabicTextUtils.normalizeArabic(itemName)
            val dayKey = DateTimeUtils.dayKey(resolvedMillis)
            val similarToday = existingExpenses.firstOrNull {
                it.itemKey == norm && DateTimeUtils.dayKey(it.spentAt) == dayKey
            }
            if (similarToday != null) {
                pendingSimilarConfirm = similarToday to resolvedMillis
                return
            }
        }
        onSave(editingExpense?.id, itemName, beneficiary, minor, selectedCurrency, fx, notes, resolvedMillis, pickedUris.toList())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (editingExpense == null) "إضافة مصروف جديد" else "تعديل المصروف") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق")
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                sound?.play(SoundEvent.TAP)
                                triggerSave()
                            },
                            modifier = Modifier.testTag("save_expense_top_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("حفظ", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick natural language & Voice bar
                if (editingExpense == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("⚡ الإدخال الذكي السريع أو الصوتي", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = quickSentence,
                                    onValueChange = { quickSentence = it },
                                    placeholder = { Text("مثال: اشتريت غاز 3000 أمس") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("quick_parse_input")
                                )
                                IconButton(
                                    onClick = {
                                        val p = QuickExpenseParser.parse(quickSentence)
                                        if (p.itemName.isNotBlank()) itemName = p.itemName
                                        p.amountMinor?.let { amountText = MoneyUtils.toMajorDouble(it).toString().removeSuffix(".0") }
                                        p.spentAtMillis?.let {
                                            spentAtMillis = it
                                            dateInput = DateTimeUtils.formatIsoDate(it)
                                        }
                                    },
                                    modifier = Modifier.testTag("quick_parse_apply")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = "تحليل النص", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-YE")
                                            }
                                            runCatching { speechLauncher.launch(intent) }
                                                .onFailure { onMessage("الإملاء الصوتي غير متوفر") }
                                        } else {
                                            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    modifier = Modifier.testTag("voice_input_button")
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = "إدخال صوتي", tint = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }

                // Top 5 Presets
                if (top5Items.isNotEmpty() && editingExpense == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        top5Items.forEach { preset ->
                            AssistChip(
                                onClick = { itemName = preset },
                                label = { Text("${CategoryIconMapper.iconFor(preset)} $preset") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("البند / الصنف *") },
                    leadingIcon = { Text(CategoryIconMapper.iconFor(itemName)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_item_input")
                )

                if (itemSuggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemSuggestions.forEach { sug ->
                            AssistChip(onClick = { itemName = sug }, label = { Text(sug) })
                        }
                    }
                }

                // Instant Repeat Purchase Badge (Spec 8.4)
                if (repeatDays != null && repeatDays >= 1) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ConsumptionTracker.formatRepeatBadge(repeatDays),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("المبلغ *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f).testTag("expense_amount_input")
                    )
                    if (currencies.isNotEmpty()) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            currencies.forEach { c ->
                                FilterChip(
                                    selected = selectedCurrency == c.code,
                                    onClick = { selectedCurrency = c.code },
                                    label = { Text(c.symbol) }
                                )
                            }
                        }
                    }
                }

                if (selectedCurrency != "YER") {
                    val fx = currencies.firstOrNull { it.code == selectedCurrency }?.rateToBase
                    val enteredMinor = MoneyUtils.parseAmountToMinor(amountText)
                    if (fx != null && fx > 0.0) {
                        val previewBase = enteredMinor?.let { (it * fx).toLong() }
                        Text(
                            text = if (previewBase != null) {
                                "سعر الصرف: 1 $selectedCurrency = $fx ر.ي • المعادل: ${MoneyUtils.formatAmount(previewBase, useArabicDigits)}"
                            } else {
                                "سعر الصرف المعتمد: 1 $selectedCurrency = $fx ر.ي"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedTextField(
                    value = beneficiary,
                    onValueChange = { beneficiary = it },
                    label = { Text("المستفيد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_beneficiary_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    beneficiaryPresets.forEach { b ->
                        FilterChip(selected = beneficiary == b, onClick = { beneficiary = b }, label = { Text(b) })
                    }
                }

                // Date input + Calendar picker
                OutlinedTextField(
                    value = dateInput,
                    onValueChange = {
                        dateInput = it
                        DateTimeUtils.parseSmartDate(it)?.let { parsed -> spentAtMillis = parsed }
                    },
                    label = { Text("التاريخ (يدعم: اليوم، أمس، 15/1، YYYY-MM-DD)") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "اختر من التقويم")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_date_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات أو أصناف فرعية") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("expense_notes_input")
                )

                // Attachments (CameraX + Photo Picker)
                Text("المرفقات (${pickedUris.size}/5)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                showCameraDialog = true
                            } else {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("كاميرا")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("المعرض")
                    }
                }

                if (pickedUris.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pickedUris.forEach { uri ->
                            Box(modifier = Modifier.size(80.dp)) {
                                Image(
                                    painter = rememberAsyncImagePainter(uri),
                                    contentDescription = "مرفق مختار",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                                )
                                IconButton(
                                    onClick = { pickedUris.remove(uri) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "إزالة", tint = AppThemes.DangerRed)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        sound?.play(SoundEvent.TAP)
                        triggerSave()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_expense_submit_button")
                ) {
                    Text(if (editingExpense == null) "💾 حفظ المصروف" else "💾 حفظ التعديلات", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = spentAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        spentAtMillis = it
                        dateInput = DateTimeUtils.formatIsoDate(it)
                    }
                    showDatePicker = false
                }) { Text("اختيار") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showCameraDialog) {
        CameraCaptureDialog(
            onCaptured = { uri ->
                if (pickedUris.size < 5) pickedUris.add(uri)
                showCameraDialog = false
            },
            onDismiss = { showCameraDialog = false }
        )
    }

    pendingSimilarConfirm?.let { (existing, _) ->
        AlertDialog(
            onDismissRequest = { pendingSimilarConfirm = null },
            title = { Text("مصروف مشابه مسجل اليوم!") },
            text = {
                Text("يوجد مصروف مسجل اليوم بنفس الصنف «${existing.itemName}» بمبلغ ${MoneyUtils.formatAmount(existing.amountMinor, useArabicDigits)}. هل تريد إضافة هذا المصروف أيضاً؟")
            },
            confirmButton = {
                Button(onClick = {
                    pendingSimilarConfirm = null
                    triggerSave(forceBypassSimilarCheck = true)
                }) { Text("نعم، أضف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingSimilarConfirm = null }) { Text("إلغاء") }
            }
        )
    }
}
