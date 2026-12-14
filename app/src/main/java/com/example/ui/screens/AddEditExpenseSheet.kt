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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.core.common.SmartExpenseMemory
import com.example.core.database.ExpenseEntity
import com.example.domain.ConsumptionTracker
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.IslamicGeometricWatermark
import com.example.ui.components.LivingMeshGradientBox
import com.example.ui.components.shakeOnError
import com.example.ui.icons.AppIcons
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
        attachmentUris: List<Uri>,
        categoryGroup: String
    ) -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    ModalSoundEffect()

    var quickSentence by remember { mutableStateOf("") }
    var categoryGroup by remember(editingExpense, prefillQuickButton) {
        mutableStateOf(
            editingExpense?.categoryGroup?.takeIf { it.isNotBlank() }
                ?: editingExpense?.itemName?.let { CategoryIconMapper.inferCategoryGroup(it) }
                ?: prefillQuickButton?.itemName?.let { CategoryIconMapper.inferCategoryGroup(it) }
                ?: ""
        )
    }
    var categoryManuallyEdited by remember(editingExpense) {
        mutableStateOf(editingExpense != null && editingExpense.categoryGroup.isNotBlank())
    }
    var itemName by remember(editingExpense, prefillQuickButton) {
        mutableStateOf(editingExpense?.itemName ?: prefillQuickButton?.itemName ?: "")
    }
    var beneficiary by remember(editingExpense, prefillQuickButton) {
        mutableStateOf(editingExpense?.beneficiary ?: prefillQuickButton?.beneficiary ?: "المنزل")
    }
    var beneficiaryManuallyEdited by remember(editingExpense, prefillQuickButton) {
        mutableStateOf(editingExpense != null || prefillQuickButton != null)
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
    var showCategoryError by remember { mutableStateOf(false) }
    var itemErrorCount by remember { mutableIntStateOf(0) }
    var categoryErrorCount by remember { mutableIntStateOf(0) }
    var amountErrorCount by remember { mutableIntStateOf(0) }

    val categoryFocus = remember { FocusRequester() }
    val itemFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    val beneficiaryFocus = remember { FocusRequester() }
    val dateFocus = remember { FocusRequester() }
    val notesFocus = remember { FocusRequester() }

    val categoryBringIntoView = remember { BringIntoViewRequester() }
    val itemBringIntoView = remember { BringIntoViewRequester() }
    val amountBringIntoView = remember { BringIntoViewRequester() }
    val beneficiaryBringIntoView = remember { BringIntoViewRequester() }
    val dateBringIntoView = remember { BringIntoViewRequester() }
    val notesBringIntoView = remember { BringIntoViewRequester() }

    val distinctCategories = remember(existingExpenses) {
        SmartExpenseMemory.collectDistinctCategories(existingExpenses)
    }
    val knownBeneficiariesSet = remember(existingExpenses) {
        (existingExpenses.map { it.beneficiary } + SmartExpenseMemory.DEFAULT_BENEFICIARIES)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
    }
    val knownItemsSet = remember(existingExpenses) {
        existingExpenses.map { it.itemName.trim() }.filter { it.isNotBlank() }.toSet()
    }

    val liveQuickPreview = remember(quickSentence, distinctCategories, knownBeneficiariesSet, knownItemsSet) {
        if (quickSentence.isBlank()) null
        else QuickExpenseParser.parse(
            rawInput = quickSentence,
            knownCategories = distinctCategories.toSet(),
            knownBeneficiaries = knownBeneficiariesSet,
            knownItems = knownItemsSet
        )
    }

    val parsedAmountMinor = remember(amountText) { MoneyUtils.parseAmountToMinor(amountText) }
    val amountInWords = remember(parsedAmountMinor) {
        parsedAmountMinor?.takeIf { it > 0L }?.let { MoneyUtils.amountToArabicWords(it) }.orEmpty()
    }

    val topFrequentItems = remember(existingExpenses, categoryGroup) {
        SmartExpenseMemory.rankItemSuggestions(
            query = "",
            existingExpenses = existingExpenses,
            selectedCategory = categoryGroup,
            limit = 6
        )
    }

    val itemSuggestions = remember(existingExpenses, itemName, categoryGroup) {
        if (itemName.isEmpty()) emptyList()
        else SmartExpenseMemory.rankItemSuggestions(
            query = itemName,
            existingExpenses = existingExpenses,
            selectedCategory = categoryGroup,
            limit = 8
        )
    }

    val contextPrediction = remember(itemName, categoryGroup, existingExpenses) {
        SmartExpenseMemory.predictContextForEntry(itemName, categoryGroup, existingExpenses)
    }

    // Previously used sub-categories ("الصنف") for the typed itemName ("البند") first, followed by distinct user categories
    val subCategoriesForItem = remember(itemName, existingExpenses, contextPrediction.suggestedCategoryGroup) {
        val normItem = ArabicTextUtils.normalizeArabic(itemName)
        val fromItem = if (normItem.isNotBlank()) {
            existingExpenses
                .filter { it.itemKey == normItem || ArabicTextUtils.normalizeArabic(it.itemName) == normItem }
                .mapNotNull { it.categoryGroup.trim().takeIf { g -> g.isNotBlank() } }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
        } else emptyList()
        val fromHistoryAll = existingExpenses
            .mapNotNull { it.categoryGroup.trim().takeIf { g -> g.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
        (fromItem + listOfNotNull(contextPrediction.suggestedCategoryGroup.takeIf { it.isNotBlank() }) + fromHistoryAll)
            .distinct()
            .take(10)
    }

    // Smart predictive autofill ONLY for beneficiary; الصنف remains explicitly chosen/entered because it is mandatory
    LaunchedEffect(
        contextPrediction.recommendedBeneficiary,
        editingExpense
    ) {
        if (editingExpense == null && !beneficiaryManuallyEdited) {
            beneficiary = contextPrediction.recommendedBeneficiary
                ?: prefillQuickButton?.beneficiary
                ?: "المنزل"
        }
    }

    val repeatDays = remember(itemName, spentAtMillis, existingExpenses) {
        if (itemName.isBlank()) null
        else ConsumptionTracker.findPreviousPurchaseInSameMonth(itemName, spentAtMillis, existingExpenses)
    }

    val quickAmountIncrements = listOf(500L, 1_000L, 5_000L, 10_000L)

    fun applyQuickParse() {
        val p = QuickExpenseParser.parse(
            rawInput = quickSentence,
            knownCategories = distinctCategories.toSet(),
            knownBeneficiaries = knownBeneficiariesSet,
            knownItems = knownItemsSet
        )
        if (p.categoryGroup.isNotBlank()) {
            categoryGroup = p.categoryGroup
            categoryManuallyEdited = true
            showCategoryError = false
        }
        if (p.itemName.isNotBlank()) {
            itemName = p.itemName
        }
        if (p.beneficiary.isNotBlank()) {
            beneficiary = p.beneficiary
            beneficiaryManuallyEdited = true
        }
        p.amountMinor?.let {
            amountText = MoneyUtils.toMajorDouble(it).toString().removeSuffix(".0")
        }
        p.spentAtMillis?.let {
            spentAtMillis = it
            dateInput = DateTimeUtils.formatIsoDate(it)
        }
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        sound?.play(SoundEvent.TAP)
    }

    fun findFieldSeparatorDotIndex(text: String): Int {
        for (i in text.indices) {
            if (text[i] == '.') {
                val prev = text.getOrNull(i - 1)
                val next = text.getOrNull(i + 1)
                val isDecimal = prev?.isDigit() == true && next?.isDigit() == true
                if (!isDecimal && i > 0) return i
            }
        }
        return -1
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
                putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث بمصروفك (مثال: خضروات . طماط 1500)")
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
            itemErrorCount++
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sound?.play(SoundEvent.LOGIN_FAIL)
            onMessage("⚠️ يرجى إدخال اسم البند")
            itemFocus.requestFocus()
            return
        }
        val finalCategoryGroup = categoryGroup.trim()
        if (finalCategoryGroup.isBlank()) {
            showCategoryError = true
            categoryErrorCount++
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sound?.play(SoundEvent.LOGIN_FAIL)
            onMessage("⚠️ الصنف إجباري — يرجى كتابة الصنف أو اختياره (مثال: طماط، بطاط)")
            categoryFocus.requestFocus()
            return
        }
        if (minor == null || minor <= 0L) {
            amountErrorCount++
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sound?.play(SoundEvent.LOGIN_FAIL)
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
        onSave(
            editingExpense?.id,
            itemName.trim(),
            beneficiary.trim().ifBlank { "المنزل" },
            minor,
            "YER",
            null,
            notes,
            resolvedMillis,
            pickedUris.toList(),
            finalCategoryGroup
        )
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
                // Hero header with semantic layered badge and live YER receipt preview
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
                            CategoryIconBadge(
                                itemName = itemName.ifBlank { categoryGroup.ifBlank { "مصروف" } },
                                categoryGroup = categoryGroup,
                                size = 54.dp,
                                shape = CircleShape,
                                showEmojiCorner = true,
                                onDarkSurface = true
                            )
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
                                val subtitleParts = listOfNotNull(
                                    categoryGroup.takeIf { it.isNotBlank() },
                                    itemName.ifBlank { "أدخل بيانات المصروف" },
                                    beneficiary.ifBlank { "المنزل" }
                                ).joinToString(" • ")
                                Text(
                                    text = subtitleParts,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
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
                                Icon(Icons.Default.Check, contentDescription = "حفظ", tint = Color.White)
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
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
                    // 0. Smart & Voice Entry Card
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
                                    icon = AppIcons.AutoAwesome,
                                    title = "الإدخال الذكي والصوتي",
                                    subtitle = "استخدم (.) للفصل بين خانتين — والمبلغ يُقرأ تلقائياً بدون نقطة"
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = quickSentence,
                                        onValueChange = { quickSentence = it },
                                        placeholder = { Text("مثال: خضروات . طماط 1500") },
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
                                                AppIcons.AutoAwesome,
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
                                                AppIcons.Mic,
                                                contentDescription = "إدخال صوتي",
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }

                                // Live parsed breakdown preview
                                AnimatedVisibility(visible = liveQuickPreview != null) {
                                    liveQuickPreview?.let { p ->
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (p.itemName.isNotBlank()) {
                                                PreviewPill("البند: ${p.itemName}")
                                            }
                                            if (p.categoryGroup.isNotBlank()) {
                                                PreviewPill("الصنف: ${p.categoryGroup}")
                                            }
                                            if (p.beneficiary.isNotBlank()) {
                                                PreviewPill("المستفيد: ${p.beneficiary}")
                                            }
                                            p.amountMinor?.let { amt ->
                                                PreviewPill("المبلغ: ${MoneyUtils.formatAmount(amt, useArabicDigits)}")
                                            }
                                            p.spentAtMillis?.let { dt ->
                                                PreviewPill("التاريخ: ${DateTimeUtils.formatIsoDate(dt)}")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Item Card FIRST (البند * — القسم أو البند الرئيسي مع إكمال تلقائي فوري من أول حرف)
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (itemErrorCount > 0 && itemName.isBlank()) AppThemes.DangerRed
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shakeOnError(itemErrorCount)
                            .bringIntoViewRequester(itemBringIntoView)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionBadgeHeader(
                                icon = AppIcons.ShoppingBag,
                                title = "1. البند *",
                                subtitle = "القسم الرئيسي (مثال: خضروات، وقود) — اكتب نقطة (.) للانتقال للصنف"
                            )

                            if (topFrequentItems.isNotEmpty() && editingExpense == null && itemName.isBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    topFrequentItems.forEach { preset ->
                                        AssistChip(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sound?.play(SoundEvent.TAP)
                                                itemName = preset.itemName
                                            },
                                            label = {
                                                Text(
                                                    "${CategoryIconMapper.iconFor(preset.itemName, preset.categoryGroup)} ${preset.itemName}"
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = itemName,
                                onValueChange = { raw ->
                                    val dotIdx = findFieldSeparatorDotIndex(raw)
                                    if (dotIdx >= 0) {
                                        val before = raw.substring(0, dotIdx).trim()
                                        val after = raw.substring(dotIdx + 1).trimStart()
                                        val normBefore = ArabicTextUtils.normalizeArabic(before)
                                        val beforeIsKnownBeneficiary = knownBeneficiariesSet.any {
                                            ArabicTextUtils.normalizeArabic(it) == normBefore
                                        }
                                        if (beforeIsKnownBeneficiary) {
                                            beneficiary = before
                                            beneficiaryManuallyEdited = true
                                            itemName = after
                                        } else {
                                            itemName = before
                                            if (after.isNotEmpty()) {
                                                categoryGroup = after
                                                categoryManuallyEdited = true
                                                showCategoryError = false
                                            }
                                            categoryFocus.requestFocus()
                                        }
                                    } else {
                                        itemName = raw
                                    }
                                },
                                label = { Text("البند *") },
                                placeholder = { Text("مثال: خضروات، مخبوزات، وقود، صحة...") },
                                leadingIcon = {
                                    CategoryIconBadge(
                                        itemName = itemName.ifBlank { categoryGroup },
                                        categoryGroup = categoryGroup,
                                        size = 34.dp,
                                        showEmojiCorner = false
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { categoryFocus.requestFocus() }),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(itemFocus)
                                    .onFocusChanged {
                                        if (it.isFocused) scope.launch { itemBringIntoView.bringIntoView() }
                                    }
                                    .advanceOnEnter(categoryFocus)
                                    .testTag("expense_item_input")
                            )

                            if (itemSuggestions.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.testTag("item_suggestions_row")
                                ) {
                                    itemSuggestions.forEach { sug ->
                                        AssistChip(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sound?.play(SoundEvent.TAP)
                                                itemName = sug.itemName
                                            },
                                            label = {
                                                Text(
                                                    "${CategoryIconMapper.iconFor(sug.itemName, sug.categoryGroup)} ${sug.itemName} (${MoneyUtils.formatCount(sug.usageCount, useArabicDigits)})"
                                                )
                                            }
                                        )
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

                    // 2. Mandatory Sub-Category / Type Card SECOND (الصنف * — إجباري وليس اختياري)
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (showCategoryError && categoryGroup.isBlank()) 1.5.dp else 1.dp,
                            color = if (showCategoryError && categoryGroup.isBlank()) AppThemes.DangerRed
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shakeOnError(categoryErrorCount)
                            .bringIntoViewRequester(categoryBringIntoView)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionBadgeHeader(
                                icon = AppIcons.Category,
                                title = "2. الصنف * (إجباري)",
                                subtitle = "نوع التفصيل داخل البند (مثال: طماط، بطاط) — أو نقطة (.) للانتقال للمبلغ"
                            )

                            if (subCategoriesForItem.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    subCategoriesForItem.forEach { catName ->
                                        val isSelected = ArabicTextUtils.normalizeArabic(categoryGroup) ==
                                            ArabicTextUtils.normalizeArabic(catName)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sound?.play(SoundEvent.TAP)
                                                categoryGroup = catName
                                                categoryManuallyEdited = true
                                                showCategoryError = false
                                            },
                                            label = { Text(catName) }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CategoryIconMapper.CATEGORY_GROUPS.forEach { preset ->
                                    val isSelected = ArabicTextUtils.normalizeArabic(categoryGroup) ==
                                        ArabicTextUtils.normalizeArabic(preset.name)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            sound?.play(SoundEvent.TAP)
                                            if (isSelected) {
                                                categoryGroup = ""
                                                categoryManuallyEdited = false
                                            } else {
                                                categoryGroup = preset.name
                                                categoryManuallyEdited = true
                                                showCategoryError = false
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = preset.vector,
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else preset.accentColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(preset.name) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = categoryGroup,
                                onValueChange = { raw ->
                                    val dotIdx = findFieldSeparatorDotIndex(raw)
                                    if (dotIdx >= 0) {
                                        val before = raw.substring(0, dotIdx).trim()
                                        val after = raw.substring(dotIdx + 1).trimStart()
                                        categoryGroup = before
                                        categoryManuallyEdited = before.isNotBlank()
                                        showCategoryError = false
                                        if (after.isNotEmpty()) {
                                            if (MoneyUtils.parseAmountToMinor(after) != null) {
                                                amountText = after
                                            } else {
                                                beneficiary = after
                                                beneficiaryManuallyEdited = true
                                            }
                                        }
                                        amountFocus.requestFocus()
                                    } else {
                                        categoryGroup = raw
                                        categoryManuallyEdited = raw.isNotBlank()
                                        if (raw.isNotBlank()) showCategoryError = false
                                    }
                                },
                                label = { Text("الصنف * (إجباري)") },
                                placeholder = { Text("مثال: طماط، بطاط، أو اختر من الأصناف أعلاه...") },
                                isError = showCategoryError && categoryGroup.isBlank(),
                                supportingText = if (showCategoryError && categoryGroup.isBlank()) {
                                    { Text("الصنف حقل إجباري — أدخل الصنف أو اختر من القائمة") }
                                } else null,
                                leadingIcon = {
                                    CategoryIconBadge(
                                        itemName = categoryGroup.ifBlank { itemName.ifBlank { "صنف" } },
                                        categoryGroup = categoryGroup,
                                        size = 32.dp,
                                        showEmojiCorner = false
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { amountFocus.requestFocus() }),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(categoryFocus)
                                    .onFocusChanged {
                                        if (it.isFocused) scope.launch { categoryBringIntoView.bringIntoView() }
                                    }
                                    .advanceOnEnter(amountFocus)
                                    .testTag("expense_category_input")
                            )
                        }
                    }

                    // 3. Amount Card with Quick Shortcuts & Live Arabic Words
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shakeOnError(amountErrorCount)
                            .bringIntoViewRequester(amountBringIntoView)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionBadgeHeader(
                                icon = AppIcons.Payments,
                                title = "3. المبلغ بالريال اليمني",
                                subtitle = "اختصارات سريعة ومبالغ معتادة بضغطة واحدة"
                            )

                            // Contextual quick amounts remembered for this item/category
                            if (contextPrediction.quickAmountsMinor.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .testTag("quick_history_amounts_row"),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "المعتاد:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    contextPrediction.quickAmountsMinor.forEachIndexed { idx, amtMinor ->
                                        val majorStr = MoneyUtils.toMajorDouble(amtMinor).toString().removeSuffix(".0")
                                        val prefix = if (idx == 0) "آخر: " else ""
                                        FilterChip(
                                            selected = parsedAmountMinor == amtMinor,
                                            onClick = { amountText = majorStr },
                                            label = {
                                                Text(prefix + MoneyUtils.formatNumber(amtMinor, useArabicDigits))
                                            }
                                        )
                                    }
                                }
                            }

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

                            // Universal quick tap / increment pills
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (amountText.isBlank()) {
                                    SmartExpenseMemory.UNIVERSAL_QUICK_AMOUNTS_MINOR.forEach { presetMinor ->
                                        val majorStr = (presetMinor / 100L).toString()
                                        AssistChip(
                                            onClick = { amountText = majorStr },
                                            label = { Text(MoneyUtils.formatNumber(presetMinor, useArabicDigits)) }
                                        )
                                    }
                                } else {
                                    quickAmountIncrements.forEach { stepMajor ->
                                        AssistChip(
                                            onClick = {
                                                val curMajor = MoneyUtils.parseAmountToMinor(amountText)?.let { it / 100L } ?: 0L
                                                amountText = (curMajor + stepMajor).toString()
                                            },
                                            label = { Text("+${MoneyUtils.formatNumber(stepMajor * 100L, useArabicDigits)}") }
                                        )
                                    }
                                    AssistChip(
                                        onClick = { amountText = "" },
                                        label = { Text("مسح") }
                                    )
                                }
                            }
                        }
                    }

                    // 4. Beneficiary & Date Card (with smart context memory)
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
                                title = "4. المستفيد والتاريخ",
                                subtitle = "يتذكر آخر مستفيد لهذا البند والصنف تلقائياً"
                            )

                            if (editingExpense == null && contextPrediction.recommendedBeneficiary != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("smart_beneficiary_hint")
                                ) {
                                    Text(
                                        text = "✨ آخر مستفيد مسجل لهذا الاختيار: ${contextPrediction.recommendedBeneficiary}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = beneficiary,
                                onValueChange = {
                                    beneficiary = it
                                    beneficiaryManuallyEdited = true
                                },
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
                                        if (it.isFocused) {
                                            scope.launch { beneficiaryBringIntoView.bringIntoView() }
                                            if (editingExpense == null && !beneficiaryManuallyEdited) {
                                                contextPrediction.recommendedBeneficiary?.let { rec ->
                                                    beneficiary = rec
                                                }
                                            }
                                        }
                                    }
                                    .advanceOnEnter(dateFocus)
                                    .testTag("expense_beneficiary_input")
                            )

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                contextPrediction.beneficiaryOptions.forEach { b ->
                                    val isRec = b == contextPrediction.recommendedBeneficiary
                                    FilterChip(
                                        selected = beneficiary == b,
                                        onClick = {
                                            beneficiary = b
                                            beneficiaryManuallyEdited = true
                                        },
                                        label = { Text(if (isRec) "★ $b" else b) }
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
                                        Icon(AppIcons.CalendarToday, contentDescription = "اختر من التقويم")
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
                                icon = AppIcons.EditNote,
                                title = "5. الملاحظات (الخانة الأخيرة)",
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
                                        icon = AppIcons.AttachFile,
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
                                    Icon(AppIcons.CameraAlt, contentDescription = null)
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
                                    Icon(AppIcons.PhotoLibrary, contentDescription = null)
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
                Text("يوجد مصروف مسجل اليوم بنفس البند «${existing.itemName}» بمبلغ ${MoneyUtils.formatAmount(existing.amountMinor, useArabicDigits)}. هل تريد إضافة هذا المصروف أيضاً؟")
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
private fun PreviewPill(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
