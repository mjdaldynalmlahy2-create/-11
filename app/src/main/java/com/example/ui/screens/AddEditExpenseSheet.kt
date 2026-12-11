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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.core.database.ExpenseEntity
import com.example.domain.ConsumptionTracker
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.IslamicGeometricWatermark
import com.example.ui.components.LivingMeshGradientBox
import com.example.ui.theme.AppThemes
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AddEditExpenseSheet(
    editingExpense: ExpenseEntity?,
    existingExpenses: List<ExpenseEntity>,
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
    val scope = rememberCoroutineScope()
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
                MoneyUtils.toMajorDouble(exp.amountMinor).toString().removeSuffix(".0")
            } ?: ""
        )
    }
    var notes by remember(editingExpense) { mutableStateOf(editingExpense?.notes ?: "") }
    var spentAtMillis by remember(editingExpense) { mutableLongStateOf(editingExpense?.spentAt ?: System.currentTimeMillis()) }
    var dateInput by remember(editingExpense) { mutableStateOf(DateTimeUtils.formatIsoDate(editingExpense?.spentAt ?: System.currentTimeMillis())) }

    val pickedUris = remember { mutableStateListOf<Uri>() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCameraDialog by remember { mutableStateOf(false) }
    var pendingSimilarConfirm by remember { mutableStateOf<Pair<ExpenseEntity, Long>?>(null) }

    val itemFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    val beneficiaryFocus = remember { FocusRequester() }
    val dateFocus = remember { FocusRequester() }
    val notesFocus = remember { FocusRequester() }

    val itemBringIntoView = remember { BringIntoViewRequester() }
    val amountBringIntoView = remember { BringIntoViewRequester() }
    val beneficiaryBringIntoView = remember { BringIntoViewRequester() }
    val dateBringIntoView = remember { BringIntoViewRequester() }
    val notesBringIntoView = remember { BringIntoViewRequester() }

    val parsedAmountMinor = remember(amountText) { MoneyUtils.parseAmountToMinor(amountText) }
    val amountInWords = remember(parsedAmountMinor) {
        parsedAmountMinor?.takeIf { it > 0L }?.let { MoneyUtils.amountToArabicWords(it) }.orEmpty()
    }

    val top5Items = remember(existingExpenses) {
        existingExpenses.groupingBy { it.itemName }.eachCount()
            .entries.sortedByDescending { it.value }.take(6).map { it.key }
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
    val quickAmountIncrements = listOf(500L, 1_000L, 5_000L, 10_000L)

    fun applyQuickParse() {
        val p = QuickExpenseParser.parse(quickSentence)
        if (p.itemName.isNotBlank()) itemName = p.itemName
        p.amountMinor?.let {
            amountText = MoneyUtils.toMajorDouble(it).toString().removeSuffix(".0")
        }
        p.spentAtMillis?.let {
            spentAtMillis = it
            dateInput = DateTimeUtils.formatIsoDate(it)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        uris.forEach { u ->
            if (pickedUris.size < 5 && u !in pickedUris) pickedUris.add(u)
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showCameraDialog = true else onMessage("⚠️ يلزم إذن الكاميرا لالتقاط صورة الفاتورة")
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                quickSentence = spoken
                applyQuickParse()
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
            itemFocus.requestFocus()
            return
        }
        if (minor == null || minor <= 0L) {
            onMessage("⚠️ المبلغ غير صالح!")
            amountFocus.requestFocus()
            return
        }
        val resolvedMillis = DateTimeUtils.resolveExpenseTimestamp(dateInput, spentAtMillis)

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
        onSave(editingExpense?.id, itemName, beneficiary, minor, "YER", null, notes, resolvedMillis, pickedUris.toList())
    }

    fun Modifier.advanceOnEnter(target: FocusRequester): Modifier = this.onPreviewKeyEvent { evt ->
        if (evt.type == KeyEventType.KeyDown && (evt.key == Key.Enter || evt.key == Key.NumPadEnter)) {
            target.requestFocus()
            true
        } else {
            false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.95f)
                .imePadding(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Hero header with mesh gradient, live category avatar, and live YER receipt preview.
                LivingMeshGradientBox(
                    shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IslamicGeometricWatermark(
                        modifier = Modifier.matchParentSize(),
                        tint = Color.White,
                        alpha = 0.07f
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = CategoryIconMapper.iconFor(itemName.ifBlank { "مصروف" }),
                                        fontSize = 26.sp
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (editingExpense == null) "مصروف جديد" else "تعديل المصروف",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = itemName.ifBlank { "أدخل بيانات المصروف بالترتيب" } +
                                        " • ${beneficiary.ifBlank { "المنزل" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    triggerSave()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("save_expense_top_button")
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "حفظ",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "إغلاق",
                                    tint = Color.White
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "معاينة المبلغ",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                                Text(
                                    text = MoneyUtils.formatAmount(parsedAmountMinor ?: 0L, useArabicDigits),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (editingExpense == null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SectionBadgeHeader(
                                    icon = Icons.Default.AutoAwesome,
                                    title = "الإدخال الذكي والصوتي",
                                    subtitle = "اكتب جملة كاملة أو سجّل صوتياً للملء التلقائي"
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = quickSentence,
                                        onValueChange = { quickSentence = it },
                                        placeholder = { Text("مثال: اشتريت غاز 3000 أمس") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        keyboardActions = KeyboardActions(
                                            onNext = {
                                                applyQuickParse()
                                                itemFocus.requestFocus()
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .onPreviewKeyEvent { evt ->
                                                if (evt.type == KeyEventType.KeyDown && (evt.key == Key.Enter || evt.key == Key.NumPadEnter)) {
                                                    applyQuickParse()
                                                    itemFocus.requestFocus()
                                                    true
                                                } else false
                                            }
                                            .testTag("quick_parse_input")
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    ) {
                                        IconButton(
                                            onClick = { applyQuickParse() },
                                            modifier = Modifier.size(48.dp).testTag("quick_parse_apply")
                                        ) {
                                            Icon(
                                                Icons.Default.AutoAwesome,
                                                contentDescription = "تحليل النص",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.RECORD_AUDIO
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                        putExtra(
                                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                                        )
                                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-YE")
                                                    }
                                                    runCatching { speechLauncher.launch(intent) }
                                                        .onFailure { onMessage("الإملاء الصوتي غير متوفر") }
                                                } else {
                                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            },
                                            modifier = Modifier.size(48.dp).testTag("voice_input_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Mic,
                                                contentDescription = "إدخال صوتي",
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Item & Category Card
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(itemBringIntoView)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionBadgeHeader(
                                icon = Icons.Default.ShoppingBag,
                                title = "1. البند والصنف",
                                subtitle = "اضغط التالي (Enter) للانتقال إلى المبلغ"
                            )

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
                                placeholder = { Text("مثال: غاز منزلي، خضار، دواء...") },
                                leadingIcon = { Text(CategoryIconMapper.iconFor(itemName), fontSize = 20.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { amountFocus.requestFocus() }),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(itemFocus)
                                    .onFocusChanged {
                                        if (it.isFocused) scope.launch { itemBringIntoView.bringIntoView() }
                                    }
                                    .advanceOnEnter(amountFocus)
                                    .testTag("expense_item_input")
                            )

                            if (itemSuggestions.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    itemSuggestions.forEach { sug ->
                                        AssistChip(onClick = { itemName = sug }, label = { Text(sug) })
                                    }
                                }
                            }

                            if (repeatDays != null && repeatDays >= 1) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = ConsumptionTracker.formatRepeatBadge(repeatDays),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 2. Amount Card with Live Arabic Words (تفقيط المبلغ) during entry only
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(amountBringIntoView)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionBadgeHeader(
                                icon = Icons.Default.Payments,
                                title = "2. المبلغ بالريال اليمني",
                                subtitle = "يظهر تفقيط المبلغ كتابةً أثناء الإدخال فقط"
                            )

                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it },
                                label = { Text("المبلغ (ر.ي) *") },
                                placeholder = { Text("أدخل المبلغ بالأرقام") },
                                trailingIcon = {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Text(
                                            text = "ر.ي",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(onNext = { beneficiaryFocus.requestFocus() }),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(amountFocus)
                                    .onFocusChanged {
                                        if (it.isFocused) scope.launch { amountBringIntoView.bringIntoView() }
                                    }
                                    .advanceOnEnter(beneficiaryFocus)
                                    .testTag("expense_amount_input")
                            )

                            AnimatedVisibility(
                                visible = amountInWords.isNotBlank(),
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Surface(
                                    color = AppThemes.SafeGreen.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, AppThemes.SafeGreen.copy(alpha = 0.32f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("amount_in_words_preview")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "المبلغ كتابةً:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AppThemes.SafeGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = amountInWords,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickAmountIncrements.forEach { stepMajor ->
                                    AssistChip(
                                        onClick = {
                                            val curMajor = MoneyUtils.parseAmountToMinor(amountText)?.let { it / 100L } ?: 0L
                                            amountText = (curMajor + stepMajor).toString()
                                        },
                                        label = { Text("+${MoneyUtils.formatNumber(stepMajor * 100L, useArabicDigits)}") }
                                    )
                                }
                                if (amountText.isNotBlank()) {
                                    AssistChip(
                                        onClick = { amountText = "" },
                                        label = { Text("مسح") }
                                    )
                                }
                            }
                        }
                    }

                    // 3 & 4. Beneficiary & Date Card
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionBadgeHeader(
                                icon = Icons.Default.Person,
                                title = "3. المستفيد والتاريخ",
                                subtitle = "استمر بـ التالي (Enter) للتنقل السريع"
                            )

                            OutlinedTextField(
                                value = beneficiary,
                                onValueChange = { beneficiary = it },
                                label = { Text("المستفيد") },
                                placeholder = { Text("لمن هذا المصروف؟") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { dateFocus.requestFocus() }),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(beneficiaryBringIntoView)
                                    .focusRequester(beneficiaryFocus)
                                    .onFocusChanged {
                                        if (it.isFocused) scope.launch { beneficiaryBringIntoView.bringIntoView() }
                                    }
                                    .advanceOnEnter(dateFocus)
                                    .testTag("expense_beneficiary_input")
                            )

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                beneficiaryPresets.forEach { b ->
                                    FilterChip(
                                        selected = beneficiary == b,
                                        onClick = { beneficiary = b },
                                        label = { Text(b) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = dateInput,
                                onValueChange = {
                                    dateInput = it
                                    DateTimeUtils.parseSmartDate(it)?.let { parsed -> spentAtMillis = parsed }
                                },
                                label = { Text("تاريخ المصروف") },
                                placeholder = { Text("اليوم، أمس، أو YYYY-MM-DD") },
                                trailingIcon = {
                                    IconButton(onClick = { showDatePicker = true }) {
                                        Icon(Icons.Default.CalendarToday, contentDescription = "اختر من التقويم")
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { notesFocus.requestFocus() }),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(dateBringIntoView)
                                    .focusRequester(dateFocus)
                                    .onFocusChanged {
                                        if (it.isFocused) scope.launch { dateBringIntoView.bringIntoView() }
                                    }
                                    .advanceOnEnter(notesFocus)
                                    .testTag("expense_date_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AssistChip(
                                    onClick = {
                                        val now = System.currentTimeMillis()
                                        spentAtMillis = now
                                        dateInput = DateTimeUtils.formatIsoDate(now)
                                    },
                                    label = { Text("اليوم") }
                                )
                                AssistChip(
                                    onClick = {
                                        val yesterday = System.currentTimeMillis() - 86_400_000L
                                        spentAtMillis = yesterday
                                        dateInput = DateTimeUtils.formatIsoDate(yesterday)
                                    },
                                    label = { Text("أمس") }
                                )
                            }
                        }
                    }

                    // 5. Final Notes Field (Enter / Done saves immediately without confirmation)
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(notesBringIntoView)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionBadgeHeader(
                                icon = Icons.Default.EditNote,
                                title = "4. الملاحظات (الخانة الأخيرة)",
                                subtitle = "اضغط تم / Enter هنا لحفظ المصروف فوراً بدون تأكيد"
                            )
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("ملاحظات إضافية (اختياري)") },
                                placeholder = { Text("أضف تفاصيل ثم اضغط تم/Enter للحفظ الفوري") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        sound?.play(SoundEvent.TAP)
                                        triggerSave(forceBypassSimilarCheck = true)
                                    }
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(notesFocus)
                                    .onFocusChanged {
                                        if (it.isFocused) scope.launch { notesBringIntoView.bringIntoView() }
                                    }
                                    .onPreviewKeyEvent { evt ->
                                        if (evt.type == KeyEventType.KeyDown && (evt.key == Key.Enter || evt.key == Key.NumPadEnter)) {
                                            sound?.play(SoundEvent.TAP)
                                            triggerSave(forceBypassSimilarCheck = true)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .testTag("expense_notes_input")
                            )
                        }
                    }

                    // Attachments Card
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SectionBadgeHeader(
                                        icon = Icons.Default.AttachFile,
                                        title = "المرفقات والفواتير",
                                        subtitle = "التقط صورة الفاتورة أو اختر من المعرض"
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        "${pickedUris.size}/5",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                            showCameraDialog = true
                                        } else {
                                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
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
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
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
                                        Box(modifier = Modifier.size(82.dp)) {
                                            Image(
                                                painter = rememberAsyncImagePainter(uri),
                                                contentDescription = "مرفق مختار",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(14.dp))
                                            )
                                            IconButton(
                                                onClick = { pickedUris.remove(uri) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "إزالة",
                                                    tint = AppThemes.DangerRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom anchored CTA bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(0.8f).height(52.dp)
                        ) {
                            Text("إلغاء")
                        }
                        Button(
                            onClick = {
                                sound?.play(SoundEvent.TAP)
                                triggerSave()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1.6f)
                                .height(54.dp)
                                .testTag("save_expense_submit_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (editingExpense == null) "حفظ المصروف" else "حفظ التعديلات",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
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

@Composable
private fun SectionBadgeHeader(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
