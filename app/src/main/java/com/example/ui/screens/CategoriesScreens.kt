package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.common.AppUserSettings
import com.example.core.common.ArabicTextUtils
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBudgetEntity
import com.example.domain.BudgetCalculator
import com.example.domain.BudgetHealthStatus
import com.example.ui.components.AnimatedProgressFillBar
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DateRangeScopeChip
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.components.LiquidBudgetCell
import com.example.ui.components.LuxuryExpandableSection
import com.example.ui.components.staggeredReveal
import com.example.ui.components.tactileCardInteractive
import com.example.ui.icons.AppIcons
import com.example.ui.theme.AppThemes
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.DateRangeFilter

private enum class CategorySortOrder(val label: String) {
    HIGHEST("الأعلى مبلغاً"),
    MOST_FREQUENT("الأكثر عمليات"),
    RECENT("الأحدث"),
    LOWEST("الأقل مبلغاً"),
    ALPHABETICAL("أبجدياً")
}

private data class EnrichedCategoryRow(
    val aggregation: CategoryAggregation,
    val displayTotalMinor: Long,
    val displayCount: Int,
    val displayPercent: Double,
    val subCategories: List<Pair<String, Int>>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(
    settings: AppUserSettings,
    categories: List<CategoryAggregation>,
    scopedExpenses: List<ExpenseEntity>,
    budgets: List<ItemBudgetEntity>,
    showHidden: Boolean,
    gridColumns: Int = 2,
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    listState: LazyListState = rememberLazyListState(),
    onDisplayModeChange: (ExpenseDisplayMode) -> Unit = {},
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onToggleShowHidden: () -> Unit,
    onToggleHideCategory: (String) -> Unit,
    onSaveBudget: (itemKey: String, displayName: String, minor: Long) -> Unit,
    onOpenCategoryDetail: (String) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    val isOwner = settings.activeRole == "OWNER"
    val canManageBudgets = isOwner || (settings.activeFamilyId.isBlank() && settings.activeRole != "VIEWER")
    val useArabic = settings.useArabicDigits
    val monthsMult = remember(dateRangeFilter.isActive, scopedExpenses, settings.selectedMonthsSet) {
        if (dateRangeFilter.isActive) {
            val mSet = HashSet<String>()
            for (i in scopedExpenses.indices) mSet.add(DateTimeUtils.yearMonthKey(scopedExpenses[i].spentAt))
            mSet.size.coerceAtLeast(1)
        } else {
            settings.selectedMonthsSet.size.coerceAtLeast(1)
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSubCategoryFilter by remember { mutableStateOf<String?>(null) }
    var onlyExceededBudget by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(CategorySortOrder.HIGHEST) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var editingBudgetCat by remember { mutableStateOf<CategoryAggregation?>(null) }

    val exceededSummary = remember(scopedExpenses, budgets, monthsMult) {
        BudgetCalculator.calculateExceededSummary(
            expensesInScope = scopedExpenses,
            budgets = budgets.associateBy { it.itemKey },
            monthsMultiplier = monthsMult
        )
    }

    // Single pass over scopedExpenses for availableSubCategories + per-item sub-category breakdowns
    val scopeBreakdown = remember(scopedExpenses) {
        val globalCounts = HashMap<String, Int>()
        val perItemSubs = HashMap<String, HashMap<String, Pair<Int, Long>>>()
        for (i in scopedExpenses.indices) {
            val exp = scopedExpenses[i]
            val sub = exp.categoryGroup.trim().ifBlank { CategoryIconMapper.inferCategoryGroup(exp.itemName) }
            globalCounts[sub] = (globalCounts[sub] ?: 0) + 1
            val itemMap = perItemSubs.getOrPut(exp.itemKey) { HashMap() }
            val prev = itemMap[sub]
            itemMap[sub] = if (prev == null) (1 to exp.amountMinor) else ((prev.first + 1) to (prev.second + exp.amountMinor))
        }
        val sortedGlobal = globalCounts.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
        sortedGlobal to perItemSubs
    }
    val availableSubCategories = scopeBreakdown.first
    val perItemSubMaps = scopeBreakdown.second

    val filteredRows = remember(
        categories,
        perItemSubMaps,
        searchQuery,
        selectedSubCategoryFilter,
        onlyExceededBudget,
        sortOrder
    ) {
        val normQuery = ArabicTextUtils.normalizeArabic(searchQuery)
        val matched = ArrayList<EnrichedCategoryRow>(categories.size)
        for (cat in categories) {
            if (onlyExceededBudget && cat.budgetEval?.status != BudgetHealthStatus.DANGER) continue
            val subMap = perItemSubMaps[cat.itemKey]
            val subCounts = if (subMap.isNullOrEmpty()) {
                emptyList()
            } else {
                subMap.entries.sortedByDescending { it.value.first }.map { it.key to it.value.first }
            }

            val filterSub = selectedSubCategoryFilter
            val filteredStats = if (filterSub != null) subMap?.get(filterSub) else null
            if (filterSub != null && filteredStats == null) continue

            val queryOk = normQuery.isBlank() ||
                ArabicTextUtils.normalizeArabic(cat.displayName).contains(normQuery) ||
                subCounts.any { (sub, _) -> ArabicTextUtils.normalizeArabic(sub).contains(normQuery) }
            if (!queryOk) continue

            val effectiveTotal = filteredStats?.second ?: cat.totalMinor
            val effectiveCount = filteredStats?.first ?: cat.count
            matched.add(
                EnrichedCategoryRow(
                    aggregation = cat,
                    displayTotalMinor = effectiveTotal,
                    displayCount = effectiveCount,
                    displayPercent = cat.percentOfScope,
                    subCategories = subCounts
                )
            )
        }
        val sliceTotal = matched.sumOf { it.displayTotalMinor }.coerceAtLeast(1L).toDouble()
        val withRecalculatedPct = if (selectedSubCategoryFilter != null) {
            matched.map { it.copy(displayPercent = (it.displayTotalMinor.toDouble() / sliceTotal) * 100.0) }
        } else matched

        when (sortOrder) {
            CategorySortOrder.HIGHEST -> withRecalculatedPct.sortedByDescending { it.displayTotalMinor }
            CategorySortOrder.LOWEST -> withRecalculatedPct.sortedBy { it.displayTotalMinor }
            CategorySortOrder.MOST_FREQUENT -> withRecalculatedPct.sortedByDescending { it.displayCount }
            CategorySortOrder.RECENT -> withRecalculatedPct.sortedByDescending { it.aggregation.lastSpentAt }
            CategorySortOrder.ALPHABETICAL -> withRecalculatedPct.sortedBy { it.aggregation.displayName }
        }
    }

    val filteredTotals = remember(filteredRows) {
        var sum = 0L
        var cnt = 0
        for (i in filteredRows.indices) {
            sum += filteredRows[i].displayTotalMinor
            cnt += filteredRows[i].displayCount
        }
        sum to cnt
    }
    val filteredTotalMinor = filteredTotals.first
    val filteredOpsCount = filteredTotals.second
    val activeFilterCount = (if (selectedSubCategoryFilter != null) 1 else 0) +
        (if (onlyExceededBudget) 1 else 0) +
        (if (sortOrder != CategorySortOrder.HIGHEST) 1 else 0)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("categories_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "البنود (${MoneyUtils.formatCount(filteredRows.size, useArabic)})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${MoneyUtils.formatAmount(filteredTotalMinor, useArabic)} • ${MoneyUtils.formatCount(filteredOpsCount, useArabic)} عملية",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DateRangeScopeChip(
                    dateRange = dateRangeFilter,
                    useArabicDigits = useArabic,
                    onOpenPicker = onOpenDateRangePicker,
                    onClear = onClearDateRange,
                    compact = true
                )
                if (isOwner) {
                    IconButton(onClick = {
                        sound?.play(SoundEvent.TAP)
                        onToggleShowHidden()
                    }) {
                        Icon(
                            imageVector = if (showHidden) AppIcons.Visibility else AppIcons.VisibilityOff,
                            contentDescription = if (showHidden) "إخفاء البنود المخفية" else "عرض البنود المخفية"
                        )
                    }
                }
            }
        }

        // Search + Display Modes + Collapsible Filters Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث عن بند أو صنف (مثال: خضروات، طماط)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("categories_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedSubCategoryFilter != null) "الصنف: $selectedSubCategoryFilter" else "طريقة العرض",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExpenseDisplayModeBar(
                        currentMode = settings.expenseDisplayMode,
                        onModeChange = onDisplayModeChange,
                        compactIconOnly = true
                    )
                }

                LuxuryExpandableSection(
                    expanded = filtersExpanded,
                    title = "تصفية الأصناف والفرز",
                    subtitle = if (selectedSubCategoryFilter != null) "المحدد: $selectedSubCategoryFilter" else "تصفية حسب الصنف أو تجاوز الميزانية أو الترتيب",
                    badgeText = if (activeFilterCount > 0) MoneyUtils.formatCount(activeFilterCount, useArabic) else null,
                    icon = AppIcons.Tune,
                    headerTestTag = "categories_filter_toggle",
                    contentTestTag = "categories_filter_panel",
                    onToggle = { filtersExpanded = !filtersExpanded }
                ) {
                    if (availableSubCategories.isNotEmpty()) {
                        Text(
                            text = "حسب الصنف:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedSubCategoryFilter == null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sound?.play(SoundEvent.TAP)
                                    selectedSubCategoryFilter = null
                                },
                                label = { Text("كل الأصناف") }
                            )
                            availableSubCategories.forEach { (subName, subCount) ->
                                val isSel = selectedSubCategoryFilter == subName
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        sound?.play(if (isSel) SoundEvent.TOGGLE_OFF else SoundEvent.TOGGLE_ON)
                                        selectedSubCategoryFilter = if (isSel) null else subName
                                    },
                                    label = { Text("$subName (${MoneyUtils.formatCount(subCount, useArabic)})") }
                                )
                            }
                        }
                    }

                    Text(
                        text = "الترتيب والحالة:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategorySortOrder.entries.forEach { order ->
                            FilterChip(
                                selected = sortOrder == order,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sound?.play(SoundEvent.TAP)
                                    sortOrder = order
                                },
                                label = { Text(order.label) }
                            )
                        }
                        if (exceededSummary.second > 0) {
                            FilterChip(
                                selected = onlyExceededBudget,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sound?.play(if (onlyExceededBudget) SoundEvent.TOGGLE_OFF else SoundEvent.TOGGLE_ON)
                                    onlyExceededBudget = !onlyExceededBudget
                                },
                                label = { Text("🚨 متجاوز الميزانية فقط") }
                            )
                        }
                    }
                }
            }
        }

        if (exceededSummary.second > 0 && !onlyExceededBudget) {
            item {
                Surface(
                    color = AppThemes.DangerRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            sound?.play(SoundEvent.TAP)
                            onlyExceededBudget = true
                        }
                ) {
                    Text(
                        text = "🚨 تجاوزات الميزانيات (${MoneyUtils.formatCount(exceededSummary.second, useArabic)} بند): ${MoneyUtils.formatAmount(exceededSummary.first, useArabic)}",
                        color = AppThemes.DangerRed,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        if (filteredRows.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (dateRangeFilter.isActive || selectedSubCategoryFilter != null || searchQuery.isNotBlank())
                            "لا توجد بنود مطابقة للتصفية"
                        else "لا توجد بنود مسجلة بعد",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedSubCategoryFilter != null || onlyExceededBudget || searchQuery.isNotBlank()) {
                            TextButton(onClick = {
                                selectedSubCategoryFilter = null
                                onlyExceededBudget = false
                                searchQuery = ""
                            }) { Text("مسح الفلاتر") }
                        }
                        if (dateRangeFilter.isActive) {
                            TextButton(onClick = onClearDateRange) { Text("عرض كل التواريخ") }
                        }
                    }
                }
            }
        } else {
            when (settings.expenseDisplayMode) {
                ExpenseDisplayMode.GRID, ExpenseDisplayMode.MEDIUM_GRID -> {
                    val isMedium = settings.expenseDisplayMode == ExpenseDisplayMode.MEDIUM_GRID
                    val rows = filteredRows.chunked(gridColumns.coerceAtLeast(2))
                    itemsIndexed(
                        items = rows,
                        key = { idx, chunk -> "cat_grid_${chunk.first().aggregation.itemKey}_$idx" },
                        contentType = { _, _ -> if (isMedium) "cat_medium_grid" else "cat_grid" }
                    ) { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEachIndexed { colIdx, row ->
                                CategoryGridCard(
                                    row = row,
                                    isMedium = isMedium,
                                    useArabic = useArabic,
                                    canManageBudgets = canManageBudgets,
                                    revealIndex = rowIdx * gridColumns + colIdx,
                                    onClick = { onOpenCategoryDetail(row.aggregation.itemKey) },
                                    onEditBudget = { editingBudgetCat = row.aggregation },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size < gridColumns) {
                                repeat(gridColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                ExpenseDisplayMode.COMPACT_TABLE -> {
                    item(key = "cat_tbl_header", contentType = "cat_tbl_hdr") {
                        Surface(
                            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("البند", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                                Text("الأصناف / العمليات", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text("الإجمالي", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    itemsIndexed(
                        items = filteredRows,
                        key = { _, row -> "tbl_${row.aggregation.itemKey}" },
                        contentType = { _, _ -> "cat_tbl" }
                    ) { index, row ->
                        CategoryTableRowCard(
                            row = row,
                            isEven = index % 2 == 0,
                            useArabic = useArabic,
                            onClick = { onOpenCategoryDetail(row.aggregation.itemKey) }
                        )
                    }
                }
                ExpenseDisplayMode.TIMELINE -> {
                    itemsIndexed(
                        items = filteredRows,
                        key = { _, row -> "tl_${row.aggregation.itemKey}" },
                        contentType = { _, _ -> "cat_tl" }
                    ) { index, row ->
                        CategoryTimelineCard(
                            row = row,
                            useArabic = useArabic,
                            revealIndex = index,
                            onClick = { onOpenCategoryDetail(row.aggregation.itemKey) }
                        )
                    }
                }
                ExpenseDisplayMode.DETAILED_LIST -> {
                    itemsIndexed(
                        items = filteredRows,
                        key = { _, row -> row.aggregation.itemKey },
                        contentType = { _, _ -> "cat_detail" }
                    ) { index, row ->
                        CategoryDetailedCard(
                            row = row,
                            useArabic = useArabic,
                            isOwner = isOwner,
                            canManageBudgets = canManageBudgets,
                            revealIndex = index,
                            onClick = { onOpenCategoryDetail(row.aggregation.itemKey) },
                            onEditBudget = { editingBudgetCat = row.aggregation },
                            onToggleHide = { onToggleHideCategory(row.aggregation.itemKey) }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }

    editingBudgetCat?.let { cat ->
        var budgetMajorText by remember(cat) {
            mutableStateOf(cat.budgetEval?.let { (it.effectiveBudgetMinor / (100L * monthsMult)).toString() } ?: "")
        }
        AlertDialog(
            onDismissRequest = { editingBudgetCat = null },
            title = { Text("ميزانية «${cat.displayName}» الشهرية") },
            text = {
                OutlinedTextField(
                    value = budgetMajorText,
                    onValueChange = { budgetMajorText = it },
                    label = { Text("الميزانية بالريال (0 للإزالة)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    sound?.play(SoundEvent.TAP)
                    val trimmed = budgetMajorText.trim()
                    val minor = if (trimmed.isEmpty()) 0L else MoneyUtils.parseAmountToMinor(trimmed)
                    if (minor == null) {
                        onMessage("⚠️ يرجى إدخال مبلغ صحيح للميزانية")
                    } else {
                        onSaveBudget(cat.itemKey, cat.displayName, minor)
                        editingBudgetCat = null
                    }
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { editingBudgetCat = null }) { Text("إلغاء") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDetailedCard(
    row: EnrichedCategoryRow,
    useArabic: Boolean,
    isOwner: Boolean,
    canManageBudgets: Boolean,
    revealIndex: Int,
    onClick: () -> Unit,
    onEditBudget: () -> Unit,
    onToggleHide: () -> Unit
) {
    val cat = row.aggregation
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .staggeredReveal(revealIndex, "categories_list")
            .tactileCardInteractive(onClick = onClick)
            .testTag("category_card_${cat.itemKey}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    CategoryIconBadge(
                        itemName = cat.displayName,
                        categoryGroup = row.subCategories.firstOrNull()?.first.orEmpty(),
                        size = 44.dp,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = cat.displayName + if (cat.isHidden) " (مخفي)" else "",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${MoneyUtils.formatCount(row.displayCount, useArabic)} عملية • ${"%.1f".format(row.displayPercent)}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = MoneyUtils.formatAmount(row.displayTotalMinor, useArabic),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row {
                        if (canManageBudgets) {
                            IconButton(onClick = onEditBudget, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "تعديل الميزانية", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (isOwner) {
                            IconButton(onClick = onToggleHide, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = if (cat.isHidden) AppIcons.Visibility else AppIcons.VisibilityOff,
                                    contentDescription = "إخفاء أو إظهار البند",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (row.subCategories.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.subCategories.take(4).forEach { (sub, cnt) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "$sub (${MoneyUtils.formatCount(cnt, useArabic)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (row.subCategories.size > 4) {
                        Text(
                            text = "+${MoneyUtils.formatCount(row.subCategories.size - 4, useArabic)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            AnimatedProgressFillBar(
                fraction = (row.displayPercent / 100.0).toFloat(),
                color = MaterialTheme.colorScheme.primary,
                height = 6.dp
            )

            cat.budgetEval?.let { eval ->
                LiquidBudgetCell(evaluation = eval, useArabicDigits = useArabic)
            }
        }
    }
}

@Composable
private fun CategoryGridCard(
    row: EnrichedCategoryRow,
    isMedium: Boolean,
    useArabic: Boolean,
    canManageBudgets: Boolean,
    revealIndex: Int,
    onClick: () -> Unit,
    onEditBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cat = row.aggregation
    Card(
        shape = RoundedCornerShape(if (isMedium) 18.dp else 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
        modifier = modifier
            .staggeredReveal(revealIndex, "categories_grid")
            .tactileCardInteractive(onClick = onClick)
            .testTag("category_card_${cat.itemKey}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconBadge(
                    itemName = cat.displayName,
                    categoryGroup = row.subCategories.firstOrNull()?.first.orEmpty(),
                    size = if (isMedium) 40.dp else 36.dp,
                    shape = RoundedCornerShape(12.dp)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "${"%.0f".format(row.displayPercent)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = cat.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = MoneyUtils.formatAmount(row.displayTotalMinor, useArabic),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${MoneyUtils.formatCount(row.displayCount, useArabic)} عملية • ${MoneyUtils.formatCount(row.subCategories.size, useArabic)} صنف",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isMedium && row.subCategories.isNotEmpty()) {
                Text(
                    text = row.subCategories.take(2).joinToString(" • ") { it.first },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedProgressFillBar(
                fraction = (row.displayPercent / 100.0).toFloat(),
                color = MaterialTheme.colorScheme.primary,
                height = 5.dp
            )
            if (canManageBudgets && cat.budgetEval != null) {
                Text(
                    text = cat.budgetEval.statusText(useArabic),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (cat.budgetEval.status) {
                        BudgetHealthStatus.SAFE -> AppThemes.SafeGreen
                        BudgetHealthStatus.WARNING -> AppThemes.WarnAmber
                        BudgetHealthStatus.DANGER -> AppThemes.DangerRed
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onEditBudget() }
                )
            }
        }
    }
}

@Composable
private fun CategoryTimelineCard(
    row: EnrichedCategoryRow,
    useArabic: Boolean,
    revealIndex: Int,
    onClick: () -> Unit
) {
    val cat = row.aggregation
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredReveal(revealIndex, "categories_tl")
            .testTag("category_card_${cat.itemKey}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(24.dp)) {
            Box(modifier = Modifier.width(2.dp).height(14.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)))
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Box(modifier = Modifier.width(2.dp).height(14.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)))
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.weight(1f).tactileCardInteractive(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryIconBadge(itemName = cat.displayName, size = 38.dp, shape = RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(cat.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${DateTimeUtils.formatShortArabicDate(cat.lastSpentAt, useArabic)} • ${row.subCategories.take(2).joinToString("، ") { it.first }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(MoneyUtils.formatAmount(row.displayTotalMinor, useArabic), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    Text("${"%.1f".format(row.displayPercent)}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CategoryTableRowCard(
    row: EnrichedCategoryRow,
    isEven: Boolean,
    useArabic: Boolean,
    onClick: () -> Unit
) {
    val cat = row.aggregation
    Surface(
        color = if (isEven) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        modifier = Modifier
            .fillMaxWidth()
            .tactileCardInteractive(onClick = onClick)
            .testTag("category_card_${cat.itemKey}")
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = cat.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.3f)
                )
                Text(
                    text = "${MoneyUtils.formatCount(row.subCategories.size, useArabic)} صنف • ${MoneyUtils.formatCount(row.displayCount, useArabic)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = MoneyUtils.formatNumber(row.displayTotalMinor, useArabic),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }
    }
}
