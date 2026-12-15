package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.EnhancedMonthlySpendingView
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.components.LuxuryExpandableSection
import com.example.ui.components.renderExpensesByDisplayMode
import com.example.ui.icons.AppIcons
import com.example.ui.theme.AppThemes
import com.example.ui.viewmodel.DateRangeFilter
import kotlin.math.roundToInt

private enum class DetailSortMode(val label: String) {
    NEWEST("الأحدث"),
    HIGHEST("الأعلى مبلغاً"),
    LOWEST("الأقل مبلغاً"),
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
    onEditExpense: ((ExpenseEntity) -> Unit)? = null,
    onDeleteExpense: ((String) -> Unit)? = null,
    onDeleteBatch: ((List<String>) -> Unit)? = null,
    onAddExpenseForCategory: (() -> Unit)? = null,
    onAddCategoryNote: (String, NoteType, String?, String?) -> Unit,
    onReplyNote: (NoteEntity, String) -> Unit = { _, _ -> },
    onMessage: (String) -> Unit = {}
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current

    var selectedSubCategory by remember(itemKey) { mutableStateOf<String?>(null) }
    var searchQuery by remember(itemKey) { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(DetailSortMode.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }

    var activeExpenseId by remember(itemKey) { mutableStateOf<String?>(null) }
    var multiSelectMode by remember(itemKey) { mutableStateOf(false) }
    val selectedIds = remember(itemKey) { mutableStateListOf<String>() }

    var showSubcatBreakdown by remember { mutableStateOf(false) }
    var showBudgetSection by remember { mutableStateOf(false) }
    var showNotesSection by remember { mutableStateOf(false) }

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

    val activeExpense = remember(matching, activeExpenseId) {
        activeExpenseId?.let { id -> matching.firstOrNull { it.id == id } }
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
    val monthlyBreakdown = remember(matching) { ReportsEngine.computeMonthlySeries(matching) }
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
                            size = 36.dp,
                            shape = RoundedCornerShape(10.dp),
                            showEmojiCorner = false
                        )
                        Column {
                            Text(
                                text = displayName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (selectedSubCategory != null) {
                                    "الصنف: $selectedSubCategory • ${MoneyUtils.formatCount(matching.size, useArabicDigits)} عملية"
                                } else {
                                    "${MoneyUtils.formatCount(matching.size, useArabicDigits)} عملية • ${MoneyUtils.formatCount(subCategoryStats.size, useArabicDigits)} صنف"
                                },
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
                },
                actions = {
                    IconButton(
                        onClick = onOpenDateRangePicker,
                        modifier = Modifier.testTag("detail_date_range_action")
                    ) {
                        Icon(
                            imageVector = AppIcons.CalendarToday,
                            contentDescription = "تصفية بالتاريخ",
                            tint = if (dateRangeFilter.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canEdit && onAddExpenseForCategory != null) {
                        IconButton(
                            onClick = onAddExpenseForCategory,
                            modifier = Modifier.testTag("detail_add_expense_action")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "إضافة عملية لهذا البند",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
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
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (dateRangeFilter.isActive) {
                item {
                    DateRangeScopeChip(
                        dateRange = dateRangeFilter,
                        useArabicDigits = useArabicDigits,
                        onOpenPicker = onOpenDateRangePicker,
                        onClear = onClearDateRange,
                        fillWidth = true
                    )
                }
            }

            // 1. Unified Hero Analytics + Sub-Category Filter Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_detail_summary_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("detail_hero_total_amount")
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

                        if (subCategoryStats.isNotEmpty()) {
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
                                DetailMetricPill("التكرار", "كل ${MoneyUtils.formatCount(days, useArabicDigits)} يوم")
                            }
                        }

                        if (budget != null && budget.monthlyBudgetMinor > 0L) {
                            val pct = ((totalMinor.toDouble() / budget.monthlyBudgetMinor.toDouble()) * 100.0).roundToInt()
                            val barColor = if (pct >= 100) AppThemes.DangerRed else if (pct >= 80) AppThemes.WarnAmber else AppThemes.SafeGreen
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "الميزانية: ${MoneyUtils.formatAmount(budget.monthlyBudgetMinor, useArabicDigits)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "$pct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = barColor
                                    )
                                }
                                AnimatedProgressFillBar(
                                    fraction = (pct / 100f).coerceIn(0f, 1f),
                                    color = barColor,
                                    height = 6.dp
                                )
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

            // 2. Enhanced Monthly Spending with Multiple Chart Forms
            if (monthlyBreakdown.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_monthly_spending_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (selectedSubCategory != null) "الإنفاق الشهري لـ «$selectedSubCategory»" else "الإنفاق الشهري لهذا البند",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            EnhancedMonthlySpendingView(
                                months = monthlyBreakdown,
                                useArabicDigits = useArabicDigits
                            )
                        }
                    }
                }
            }

            // 3. Compact Collapsible Panels: Sub-category Breakdown, Budget & Field Notes
            if (selectedSubCategory == null && subCategoryStats.size > 1) {
                item {
                    LuxuryExpandableSection(
                        title = "توزيع الأصناف داخل «$displayName»",
                        icon = AppIcons.BarChart,
                        expanded = showSubcatBreakdown,
                        onToggle = { showSubcatBreakdown = !showSubcatBreakdown },
                        badgeText = "${MoneyUtils.formatCount(subCategoryStats.size, useArabicDigits)} صنف"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    LuxuryExpandableSection(
                        title = "الميزانية الشهرية للبند",
                        icon = AppIcons.AccountBalanceWallet,
                        expanded = showBudgetSection,
                        onToggle = { showBudgetSection = !showBudgetSection },
                        badgeText = budget?.takeIf { it.monthlyBudgetMinor > 0L }?.let {
                            MoneyUtils.formatAmount(it.monthlyBudgetMinor, useArabicDigits)
                        } ?: "غير محددة"
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = budgetText,
                                onValueChange = { budgetText = it },
                                label = { Text("الحد الشهري (ر.ي)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    val trimmed = budgetText.trim()
                                    val minor = if (trimmed.isEmpty()) 0L else MoneyUtils.parseAmountToMinor(trimmed)
                                    if (minor == null) {
                                        onMessage("⚠️ أدخل رقماً صحيحاً للميزانية")
                                    } else {
                                        onSaveBudget(itemKey, displayName, minor)
                                    }
                                },
                                modifier = Modifier.sizeIn(minHeight = 48.dp)
                            ) { Text("حفظ") }
                        }
                    }
                }
            }

            item {
                LuxuryExpandableSection(
                    title = "الملاحظات الميدانية للبند",
                    icon = AppIcons.NoteAlt,
                    expanded = showNotesSection,
                    onToggle = { showNotesSection = !showNotesSection },
                    badgeText = MoneyUtils.formatCount(itemNotes.size, useArabicDigits),
                    modifier = Modifier.testTag("detail_notes_accordion")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text("أضف ملاحظة عن البند") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    if (noteInput.isNotBlank()) {
                                        onAddCategoryNote(noteInput, NoteType.FIELD, null, itemKey)
                                        noteInput = ""
                                    } else {
                                        onMessage("⚠️ يرجى كتابة الملاحظة أولاً")
                                    }
                                },
                                modifier = Modifier.sizeIn(minHeight = 48.dp)
                            ) { Text("إرسال") }
                        }

                        if (itemNotes.isEmpty()) {
                            Text(
                                text = "لا توجد ملاحظات مسجلة لهذا البند بعد",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            itemNotes.forEach { note ->
                                var replyText by remember(note.id) { mutableStateOf("") }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
                    }
                }
            }

            // 4. Unified Search + Compact Sort + Multi-Select + Display Mode Toolbar
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("ابحث بالصنف أو المستفيد أو الملاحظة...") },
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
                                    .weight(1f)
                                    .testTag("detail_search_input")
                            )

                            Box {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showSortMenu = true }
                                        .testTag("detail_sort_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            AppIcons.Sort,
                                            contentDescription = "فرز العمليات (${sortMode.label})",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    DetailSortMode.entries.forEach { mode ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = mode.label,
                                                    fontWeight = if (sortMode == mode) FontWeight.ExtraBold else FontWeight.Normal
                                                )
                                            },
                                            trailingIcon = if (sortMode == mode) {
                                                { Icon(Icons.Default.Check, contentDescription = null) }
                                            } else null,
                                            onClick = {
                                                sortMode = mode
                                                showSortMenu = false
                                                sound?.play(SoundEvent.TAP)
                                            }
                                        )
                                    }
                                }
                            }

                            if (canEdit && onDeleteBatch != null && matching.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (multiSelectMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            multiSelectMode = !multiSelectMode
                                            if (!multiSelectMode) selectedIds.clear()
                                            else activeExpenseId = null
                                            sound?.play(SoundEvent.TAP)
                                        }
                                        .testTag("detail_multi_select_toggle")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            AppIcons.Checklist,
                                            contentDescription = "تحديد متعدد",
                                            tint = if (multiSelectMode) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "العمليات (${MoneyUtils.formatCount(matching.size, useArabicDigits)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "فرز: ${sortMode.label} • اضغط على العملية لتحديدها",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ExpenseDisplayModeBar(
                                currentMode = displayMode,
                                onModeChange = onDisplayModeChange,
                                compactIconOnly = true
                            )
                        }
                    }
                }
            }

            // Multi-Select Batch Delete Action Bar
            if (multiSelectMode) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_batch_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "المحدد: ${MoneyUtils.formatCount(selectedIds.size, useArabicDigits)}",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    if (selectedIds.size == matching.size) selectedIds.clear()
                                    else {
                                        selectedIds.clear()
                                        selectedIds.addAll(matching.map { it.id })
                                    }
                                }) {
                                    Text(if (selectedIds.size == matching.size) "إلغاء الكل" else "تحديد الكل")
                                }
                                Button(
                                    onClick = {
                                        onDeleteBatch?.invoke(selectedIds.toList())
                                        selectedIds.clear()
                                        multiSelectMode = false
                                    },
                                    enabled = selectedIds.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppThemes.DangerRed),
                                    modifier = Modifier.testTag("detail_batch_delete_btn")
                                ) {
                                    Text("حذف")
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Highlighted Operation Action Bar (Open Details / Edit / Delete)
            item {
                AnimatedVisibility(
                    visible = activeExpense != null && !multiSelectMode,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    activeExpense?.let { exp ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_active_operation_bar")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${exp.itemName} • ${exp.categoryGroup.ifBlank { "بدون صنف" }}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${MoneyUtils.formatAmount(exp.amountMinor, useArabicDigits)} • ${exp.beneficiary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (exp.notes.isNotBlank()) {
                                            Text(
                                                text = "📝 ${exp.notes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(onClick = { activeExpenseId = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "إلغاء التحديد")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onOpenExpenseDetail(exp.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .sizeIn(minHeight = 44.dp)
                                            .testTag("detail_active_open_btn")
                                    ) {
                                        Icon(AppIcons.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("التفاصيل", fontWeight = FontWeight.Bold)
                                    }
                                    if (canEdit && onEditExpense != null) {
                                        OutlinedButton(
                                            onClick = { onEditExpense(exp) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .sizeIn(minHeight = 44.dp)
                                                .testTag("detail_active_edit_btn")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("تعديل", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (canEdit && onDeleteExpense != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onDeleteExpense(exp.id)
                                                activeExpenseId = null
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppThemes.DangerRed),
                                            border = BorderStroke(1.dp, AppThemes.DangerRed.copy(alpha = 0.6f)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .sizeIn(minHeight = 44.dp)
                                                .testTag("detail_active_delete_btn")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("حذف", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (matching.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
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
                    highlightedExpenseId = activeExpenseId,
                    multiSelectMode = multiSelectMode,
                    selectedIds = selectedIds.toList(),
                    canEditPredicate = { canEdit },
                    canDeletePredicate = { canEdit },
                    onToggleSelect = { id, checked ->
                        if (checked) {
                            if (id !in selectedIds) selectedIds.add(id)
                        } else {
                            selectedIds.remove(id)
                        }
                    },
                    onOpenDetail = { id ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sound?.play(SoundEvent.TAP)
                        if (activeExpenseId == id) {
                            onOpenExpenseDetail(id)
                        } else {
                            activeExpenseId = id
                        }
                    },
                    onEditExpense = onEditExpense,
                    onDeleteExpense = { id ->
                        onDeleteExpense?.invoke(id)
                        if (activeExpenseId == id) activeExpenseId = null
                    },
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
