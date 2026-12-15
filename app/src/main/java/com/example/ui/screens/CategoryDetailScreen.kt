package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.ArabicTextUtils
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBudgetEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteType
import com.example.domain.ReportsEngine
import com.example.ui.components.AnimatedProgressFillBar
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.ChartPalette
import com.example.ui.components.DateRangeScopeChip
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.components.MonthlyBarsComparisonView
import com.example.ui.components.renderExpensesByDisplayMode
import com.example.ui.icons.AppIcons
import com.example.ui.viewmodel.DateRangeFilter
import kotlin.math.roundToInt

private enum class DetailSortMode(val label: String) {
    NEWEST("الأحدث"),
    HIGHEST("الأعلى"),
    LOWEST("الأقل"),
    OLDEST("الأقدم")
}

private data class SubCategoryBreakdown(
    val name: String,
    val totalMinor: Long,
    val count: Int,
    val sharePercent: Double
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryDetailScreen(
    itemKey: String,
    allExpenses: List<ExpenseEntity>,
    budget: ItemBudgetEntity?,
    canEdit: Boolean,
    useArabicDigits: Boolean,
    displayMode: ExpenseDisplayMode = ExpenseDisplayMode.DETAILED_LIST,
    showHijri: Boolean = false,
    gridColumns: Int = 2,
    itemNotes: List<NoteEntity> = emptyList(),
    isOwner: Boolean = canEdit,
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onDisplayModeChange: (ExpenseDisplayMode) -> Unit = {},
    onBack: () -> Unit,
    onSaveBudget: (String, String, Long) -> Unit,
    onOpenExpenseDetail: (String) -> Unit,
    onAddCategoryNote: (String, NoteType, String?, String?) -> Unit,
    onReplyNote: (NoteEntity, String) -> Unit = { _, _ -> },
    onMessage: (String) -> Unit = {}
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current

    var selectedSubCategory by remember(itemKey) { mutableStateOf<String?>(null) }
    var searchQuery by remember(itemKey) { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(DetailSortMode.NEWEST) }

    val baseData = remember(allExpenses, itemKey) {
        val list = ArrayList<ExpenseEntity>()
        val subSums = HashMap<String, Long>()
        val subCounts = HashMap<String, Int>()
        var itemTotal = 0L
        for (i in allExpenses.indices) {
            val exp = allExpenses[i]
            if (exp.itemKey == itemKey) {
                list.add(exp)
                itemTotal += exp.amountMinor
                val sub = exp.categoryGroup.trim().ifBlank { CategoryIconMapper.inferCategoryGroup(exp.itemName) }
                subSums[sub] = (subSums[sub] ?: 0L) + exp.amountMinor
                subCounts[sub] = (subCounts[sub] ?: 0) + 1
            }
        }
        val denom = itemTotal.coerceAtLeast(1L).toDouble()
        val stats = subSums.entries
            .sortedByDescending { it.value }
            .map { (subName, subTotal) ->
                SubCategoryBreakdown(
                    name = subName,
                    totalMinor = subTotal,
                    count = subCounts[subName] ?: 0,
                    sharePercent = (subTotal.toDouble() / denom) * 100.0
                )
            }
        Triple(list, itemTotal, stats)
    }
    val baseMatching = baseData.first
    val itemTotalMinor = baseData.second
    val subCategoryStats = baseData.third
    val displayName = baseMatching.firstOrNull()?.itemName ?: itemKey

    val matching = remember(baseMatching, selectedSubCategory, searchQuery, sortMode) {
        val normQuery = ArabicTextUtils.normalizeArabic(searchQuery)
        val filtered = baseMatching.filter { exp ->
            val resolvedSub = exp.categoryGroup.trim().ifBlank { CategoryIconMapper.inferCategoryGroup(exp.itemName) }
            val subOk = selectedSubCategory == null || resolvedSub == selectedSubCategory
            val qOk = normQuery.isBlank() ||
                ArabicTextUtils.normalizeArabic(resolvedSub).contains(normQuery) ||
                ArabicTextUtils.normalizeArabic(exp.beneficiary).contains(normQuery) ||
                ArabicTextUtils.normalizeArabic(exp.notes).contains(normQuery)
            subOk && qOk
        }
        when (sortMode) {
            DetailSortMode.NEWEST -> filtered.sortedByDescending { it.spentAt }
            DetailSortMode.OLDEST -> filtered.sortedBy { it.spentAt }
            DetailSortMode.HIGHEST -> filtered.sortedByDescending { it.amountMinor }
            DetailSortMode.LOWEST -> filtered.sortedBy { it.amountMinor }
        }
    }

    val detailMetrics = remember(matching) {
        var total = 0L
        var maxExp: ExpenseEntity? = null
        var minExp: ExpenseEntity? = null
        var latestExp: ExpenseEntity? = null
        var minTime = Long.MAX_VALUE
        var maxTime = Long.MIN_VALUE
        val benSums = HashMap<String, Long>()
        val benCounts = HashMap<String, Int>()

        for (i in matching.indices) {
            val exp = matching[i]
            val amt = exp.amountMinor
            total += amt
            if (maxExp == null || amt > maxExp.amountMinor) maxExp = exp
            if (minExp == null || amt < minExp.amountMinor) minExp = exp
            if (latestExp == null || exp.spentAt > latestExp.spentAt) latestExp = exp
            if (exp.spentAt < minTime) minTime = exp.spentAt
            if (exp.spentAt > maxTime) maxTime = exp.spentAt
            val ben = exp.beneficiary.ifBlank { "المنزل" }
            benSums[ben] = (benSums[ben] ?: 0L) + amt
            benCounts[ben] = (benCounts[ben] ?: 0) + 1
        }
        val topBen = benSums.maxByOrNull { it.value }?.let { entry ->
            entry.key to (entry.value to (benCounts[entry.key] ?: 0))
        }
        val avgRepeat = if (matching.size < 2) null else {
            val spanDays = ((maxTime - minTime).coerceAtLeast(0L) / 86_400_000.0)
            (spanDays / (matching.size - 1)).roundToInt().coerceAtLeast(1)
        }
        arrayOf(total, maxExp, minExp, topBen, avgRepeat, latestExp)
    }
    val totalMinor = detailMetrics[0] as Long
    val avgMinor = if (matching.isNotEmpty()) totalMinor / matching.size else 0L
    val maxExpense = detailMetrics[1] as ExpenseEntity?
    val minExpense = detailMetrics[2] as ExpenseEntity?
    @Suppress("UNCHECKED_CAST")
    val topBeneficiary = (detailMetrics[3] as Pair<String, Pair<Long, Int>>?)?.let {
        java.util.AbstractMap.SimpleEntry(it.first, it.second)
    }
    val avgRepeatDays = detailMetrics[4] as Int?
    val shareOfItemPct = if (itemTotalMinor > 0L) (totalMinor.toDouble() / itemTotalMinor.toDouble()) * 100.0 else 0.0
    val monthlyBreakdown = remember(matching) { ReportsEngine.computeMonthlyComparison(matching)?.months ?: emptyList() }
    var noteInput by remember { mutableStateOf("") }
    var budgetText by remember(budget) { mutableStateOf(budget?.let { (it.monthlyBudgetMinor / 100L).toString() } ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CategoryIconBadge(
                            itemName = displayName,
                            categoryGroup = selectedSubCategory.orEmpty(),
                            size = 34.dp,
                            shape = RoundedCornerShape(10.dp),
                            showEmojiCorner = false
                        )
                        Column {
                            Text(
                                text = displayName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (selectedSubCategory != null) "تصفية الصنف: $selectedSubCategory" else "تفاصيل البند والأصناف",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        sound?.play(SoundEvent.TAP)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("category_detail_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DateRangeScopeChip(
                    dateRange = dateRangeFilter,
                    useArabicDigits = useArabicDigits,
                    onOpenPicker = onOpenDateRangePicker,
                    onClear = onClearDateRange,
                    fillWidth = true
                )
            }

            // Sub-category ("الأصناف") filter strip inside this البند
            if (subCategoryStats.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "فلترة الأصناف داخل «$displayName»",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag("detail_subcategory_filter_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedSubCategory == null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sound?.play(SoundEvent.TAP)
                                    selectedSubCategory = null
                                },
                                label = { Text("الكل (${MoneyUtils.formatCount(baseMatching.size, useArabicDigits)})") },
                                modifier = Modifier.testTag("subcat_chip_all")
                            )
                            subCategoryStats.forEach { stat ->
                                val isSel = selectedSubCategory == stat.name
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        sound?.play(if (isSel) SoundEvent.TOGGLE_OFF else SoundEvent.TOGGLE_ON)
                                        selectedSubCategory = if (isSel) null else stat.name
                                    },
                                    label = {
                                        Text("${stat.name} (${MoneyUtils.formatCount(stat.count, useArabicDigits)})")
                                    },
                                    modifier = Modifier.testTag("subcat_chip_${stat.name}")
                                )
                            }
                        }
                    }
                }
            }

            // Dynamic Rich Analytics Card for the Active Filter Slice
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_detail_summary_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (selectedSubCategory != null) "إجمالي صنف «$selectedSubCategory»" else "إجمالي صرف البند",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = MoneyUtils.formatAmount(totalMinor, useArabicDigits),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (selectedSubCategory != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${"%.1f".format(shareOfItemPct)}% من البند",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "${MoneyUtils.formatCount(subCategoryStats.size, useArabicDigits)} صنف",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DetailMetricPill("العمليات", MoneyUtils.formatCount(matching.size, useArabicDigits))
                            DetailMetricPill("المتوسط", MoneyUtils.formatAmount(avgMinor, useArabicDigits))
                            maxExpense?.let {
                                DetailMetricPill("أعلى عملية", MoneyUtils.formatAmount(it.amountMinor, useArabicDigits))
                            }
                            minExpense?.let {
                                DetailMetricPill("أقل عملية", MoneyUtils.formatAmount(it.amountMinor, useArabicDigits))
                            }
                            topBeneficiary?.let { (ben, pair) ->
                                DetailMetricPill("أبرز مستفيد", "$ben (${MoneyUtils.formatCount(pair.second, useArabicDigits)})")
                            }
                            avgRepeatDays?.let { days ->
                                DetailMetricPill("معدل التكرار", "كل ${MoneyUtils.formatCount(days, useArabicDigits)} يوم")
                            }
                        }

                        if (matching.isNotEmpty()) {
                            val latest = matching.maxByOrNull { it.spentAt } ?: matching.first()
                            Text(
                                text = "آخر شراء: ${DateTimeUtils.formatOfficialArabicDate(latest.spentAt, useArabicDigits)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Sub-categories interactive share bars when viewing all sub-categories
            if (selectedSubCategory == null && subCategoryStats.size > 1) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "توزيع الأصناف داخل «$displayName»",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            subCategoryStats.forEachIndexed { idx, stat ->
                                val barColor = ChartPalette[idx % ChartPalette.size]
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            sound?.play(SoundEvent.TAP)
                                            selectedSubCategory = stat.name
                                        },
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${stat.name} (${MoneyUtils.formatCount(stat.count, useArabicDigits)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${MoneyUtils.formatAmount(stat.totalMinor, useArabicDigits)} • ${"%.1f".format(stat.sharePercent)}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor
                                        )
                                    }
                                    AnimatedProgressFillBar(
                                        fraction = (stat.sharePercent / 100.0).toFloat(),
                                        color = barColor,
                                        height = 7.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (canEdit) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = budgetText,
                            onValueChange = { budgetText = it },
                            label = { Text("الميزانية الشهرية للبند") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            sound?.play(SoundEvent.TAP)
                            val trimmed = budgetText.trim()
                            val minor = if (trimmed.isEmpty()) 0L else MoneyUtils.parseAmountToMinor(trimmed)
                            if (minor == null) {
                                onMessage("⚠️ أدخل رقماً صحيحاً للميزانية")
                            } else {
                                onSaveBudget(itemKey, displayName, minor)
                            }
                        }) { Text("حفظ") }
                    }
                }
            }

            if (monthlyBreakdown.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (selectedSubCategory != null) "الإنفاق الشهري لـ «$selectedSubCategory»" else "الإنفاق الشهري لهذا البند",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            MonthlyBarsComparisonView(monthlyBreakdown, useArabicDigits)
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("ملاحظة ميدانية عن البند") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        sound?.play(SoundEvent.TAP)
                        if (noteInput.isNotBlank()) {
                            onAddCategoryNote(noteInput, NoteType.FIELD, null, itemKey)
                            noteInput = ""
                        } else {
                            onMessage("⚠️ يرجى كتابة الملاحظة أولاً")
                        }
                    }) { Text("إرسال") }
                }
            }

            if (itemNotes.isNotEmpty()) {
                item {
                    Text(
                        text = "الملاحظات المسجلة للبند (${MoneyUtils.formatCount(itemNotes.size, useArabicDigits)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(itemNotes, key = { it.id }) { note ->
                    var replyText by remember(note.id) { mutableStateOf("") }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_note_card_${note.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${note.authorName} (${note.authorRole})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = DateTimeUtils.formatOfficialArabicDate(note.createdAt, useArabicDigits),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(note.text, style = MaterialTheme.typography.bodyMedium)
                            if (!note.adminReply.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "رد ${note.repliedByName ?: "الإدارة"}: ${note.adminReply}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else if (isOwner) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = replyText,
                                        onValueChange = { replyText = it },
                                        label = { Text("رد المدير") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            if (replyText.isNotBlank()) {
                                                onReplyNote(note, replyText.trim())
                                                replyText = ""
                                            }
                                        },
                                        modifier = Modifier.sizeIn(minHeight = 48.dp)
                                    ) {
                                        Icon(AppIcons.Reply, contentDescription = "إرسال الرد", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("رد")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("بحث بالصنف أو المستفيد أو الملاحظة...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_search_input")
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "العمليات (${MoneyUtils.formatCount(matching.size, useArabicDigits)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        ExpenseDisplayModeBar(
                            currentMode = displayMode,
                            onModeChange = onDisplayModeChange,
                            compactIconOnly = true
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailSortMode.entries.forEach { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sound?.play(SoundEvent.TAP)
                                    sortMode = mode
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            if (matching.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (dateRangeFilter.isActive || selectedSubCategory != null)
                                "لا توجد عمليات مطابقة للفلتر المحدد"
                            else "لا توجد عمليات مسجلة لهذا البند",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (selectedSubCategory != null) {
                                TextButton(onClick = { selectedSubCategory = null }) {
                                    Text("إظهار كل الأصناف")
                                }
                            }
                            if (dateRangeFilter.isActive) {
                                TextButton(onClick = onClearDateRange) {
                                    Text("عرض كل التواريخ")
                                }
                            }
                        }
                    }
                }
            } else {
                renderExpensesByDisplayMode(
                    expenses = matching,
                    displayMode = displayMode,
                    useArabicDigits = useArabicDigits,
                    showHijri = showHijri,
                    revealScopeKey = "cat_${itemKey}_${selectedSubCategory.orEmpty()}",
                    onOpenDetail = onOpenExpenseDetail,
                    gridColumns = gridColumns
                )
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}

@Composable
private fun DetailMetricPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
