package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.core.common.AppUserSettings
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.MoneyUtils
import com.example.core.database.AttachmentEntity
import com.example.core.database.AuditLogEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteType
import com.example.domain.ConsumptionTracker
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DateRangeScopeChip
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.components.ImageZoomAndCropDialog
import com.example.ui.components.renderExpensesByDisplayMode
import com.example.ui.theme.AppThemes
import com.example.ui.theme.MotionTokens
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.DateRangeFilter
import com.example.ui.viewmodel.ExpenseAmountFilter
import com.example.ui.viewmodel.PeriodFilter
import com.example.ui.viewmodel.SortOption
import java.io.File
import com.example.ui.icons.AppIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesListScreen(
    settings: AppUserSettings,
    expenses: List<ExpenseEntity>,
    categories: List<CategoryAggregation>,
    searchQuery: String,
    periodFilter: PeriodFilter,
    sortOption: SortOption,
    selectedCategoryKeys: Set<String>,
    selectedBeneficiary: String? = null,
    availableBeneficiaries: List<String> = emptyList(),
    amountFilter: ExpenseAmountFilter = ExpenseAmountFilter.ALL,
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    currentUserUid: String? = null,
    highlightedExpenseId: String? = null,
    listState: LazyListState = rememberLazyListState(),
    onScrollDirectionChanged: (Boolean) -> Unit = {},
    onDisplayModeChange: (ExpenseDisplayMode) -> Unit = {},
    onSearchChange: (String) -> Unit,
    onPeriodChange: (PeriodFilter) -> Unit,
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onSortChange: (SortOption) -> Unit,
    onToggleCategory: (String) -> Unit,
    onClearCategories: () -> Unit,
    onBeneficiaryChange: (String?) -> Unit = {},
    onAmountFilterChange: (ExpenseAmountFilter) -> Unit = {},
    onResetFilters: () -> Unit = {},
    onOpenDetail: (String) -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onDeleteBatch: (List<String>) -> Unit
) {
    val isOwnerOrLocal = settings.activeRole == "OWNER" || (settings.activeFamilyId.isBlank() && settings.activeRole != "VIEWER")
    val canEditAny = settings.activeRole != "VIEWER"
    fun canModify(exp: ExpenseEntity): Boolean = isOwnerOrLocal || (settings.activeRole == "EDITOR" && exp.createdBy == currentUserUid)
    fun canDelete(exp: ExpenseEntity): Boolean = isOwnerOrLocal
    val useArabic = settings.useArabicDigits
    var showSortMenu by remember { mutableStateOf(false) }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    val activeFilterCount = (if (dateRangeFilter.isActive) 1 else 0) +
        (if (periodFilter != PeriodFilter.ALL) 1 else 0) +
        selectedCategoryKeys.size +
        (if (!selectedBeneficiary.isNullOrBlank()) 1 else 0) +
        (if (amountFilter != ExpenseAmountFilter.ALL) 1 else 0)

    val hasActiveFilter = searchQuery.isNotBlank() || activeFilterCount > 0

    LaunchedEffect(listState) {
        var prevIndex = listState.firstVisibleItemIndex
        var prevOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (idx, off) ->
                val scrollingDown = idx > prevIndex || (idx == prevIndex && off > prevOffset + 12)
                val scrollingUp = idx < prevIndex || (idx == prevIndex && off < prevOffset - 12)
                if (scrollingDown) onScrollDirectionChanged(true)
                else if (scrollingUp || (idx == 0 && off == 0)) onScrollDirectionChanged(false)
                prevIndex = idx
                prevOffset = off
            }
    }

    val filteredTotalMinor = remember(expenses) { expenses.sumOf { it.amountMinor } }
    val filteredAvgMinor = if (expenses.isNotEmpty()) filteredTotalMinor / expenses.size else 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("expenses_list_screen")
    ) {
        // 1. Compact Search + Filter Drawer Toggle + Sort Menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        "بحث في البنود أو المستفيد...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("expenses_search_field")
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (showAdvancedFilters || activeFilterCount > 0)
                    MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showAdvancedFilters = !showAdvancedFilters }
                    .testTag("advanced_filters_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Tune,
                        contentDescription = "الفلاتر",
                        tint = if (showAdvancedFilters || activeFilterCount > 0)
                            MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    if (activeFilterCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = MoneyUtils.formatCount(activeFilterCount, useArabic),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showAdvancedFilters) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (showAdvancedFilters || activeFilterCount > 0)
                            MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (sortOption != SortOption.NEWEST)
                        MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showSortMenu = true }
                        .testTag("sort_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AppIcons.Sort,
                            contentDescription = "ترتيب",
                            tint = if (sortOption != SortOption.NEWEST)
                                MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    SortOption.entries.forEach { opt ->
                        val selected = opt == sortOption
                        DropdownMenuItem(
                            text = {
                                Text(
                                    opt.arabicLabel,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (selected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else null,
                            onClick = {
                                onSortChange(opt)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        // 2. Slim Unified Summary + Compact View Mode Switcher + Multi-Select Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${MoneyUtils.formatCount(expenses.size, useArabic)} • ${MoneyUtils.formatAmount(filteredTotalMinor, useArabic)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (expenses.isNotEmpty()) {
                        Text(
                            text = "متوسط: ${MoneyUtils.formatAmount(filteredAvgMinor, useArabic)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isOwnerOrLocal && expenses.isNotEmpty() && multiSelectMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                onDeleteBatch(selectedIds.toList())
                                selectedIds.clear()
                                multiSelectMode = false
                            }
                        ) {
                            Text(
                                "حذف (${selectedIds.size})",
                                color = if (selectedIds.isNotEmpty()) AppThemes.DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            selectedIds.clear()
                            multiSelectMode = false
                        }) { Text("إلغاء") }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ExpenseDisplayModeBar(
                            currentMode = settings.expenseDisplayMode,
                            onModeChange = onDisplayModeChange,
                            compactIconOnly = true
                        )
                        if (isOwnerOrLocal && expenses.isNotEmpty()) {
                            IconButton(
                                onClick = { multiSelectMode = true },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("multi_select_toggle")
                            ) {
                                Icon(
                                    imageVector = AppIcons.Checklist,
                                    contentDescription = "تحديد متعدد",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

        // 3. Slim Active-Filters Summary Chips (only when panel is collapsed and filters are active)
        AnimatedVisibility(
            visible = !showAdvancedFilters && activeFilterCount > 0,
            enter = expandVertically(tween(MotionTokens.FastMs)) + fadeIn(tween(MotionTokens.FastMs)),
            exit = shrinkVertically(tween(MotionTokens.FastMs)) + fadeOut(tween(MotionTokens.FastMs))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dateRangeFilter.isActive) {
                    DateRangeScopeChip(
                        dateRange = dateRangeFilter,
                        useArabicDigits = useArabic,
                        onOpenPicker = onOpenDateRangePicker,
                        onClear = onClearDateRange
                    )
                }
                if (periodFilter != PeriodFilter.ALL) {
                    FilterChip(
                        selected = true,
                        onClick = { onPeriodChange(PeriodFilter.ALL) },
                        label = { Text("${periodFilter.arabicLabel} ✕") }
                    )
                }
                if (selectedCategoryKeys.isNotEmpty()) {
                    FilterChip(
                        selected = true,
                        onClick = onClearCategories,
                        label = { Text("الأصناف (${selectedCategoryKeys.size}) ✕") }
                    )
                }
                if (!selectedBeneficiary.isNullOrBlank()) {
                    FilterChip(
                        selected = true,
                        onClick = { onBeneficiaryChange(null) },
                        label = { Text("👤 $selectedBeneficiary ✕") }
                    )
                }
                if (amountFilter != ExpenseAmountFilter.ALL) {
                    FilterChip(
                        selected = true,
                        onClick = { onAmountFilterChange(ExpenseAmountFilter.ALL) },
                        label = { Text("${amountFilter.arabicLabel} ✕") }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = onResetFilters,
                    label = { Text("مسح الكل") }
                )
            }
        }

        // 4. Collapsible Organized Filter Drawer (Period, Categories, Beneficiary, Amount)
        AnimatedVisibility(
            visible = showAdvancedFilters,
            enter = expandVertically(tween(MotionTokens.NormalMs, easing = MotionTokens.LuxuryEasing)) + fadeIn(tween(MotionTokens.FastMs)),
            exit = shrinkVertically(tween(MotionTokens.exitDuration(MotionTokens.NormalMs), easing = MotionTokens.AccelerateEasing)) + fadeOut(tween(MotionTokens.FastMs))
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("collapsible_filters_panel")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تصفية المصاريف",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (hasActiveFilter) {
                                TextButton(
                                    onClick = onResetFilters,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text("مسح الكل", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            TextButton(
                                onClick = { showAdvancedFilters = false },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("طي", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Period row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "الفترة:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DateRangeScopeChip(
                                    dateRange = dateRangeFilter,
                                    useArabicDigits = useArabic,
                                    onOpenPicker = onOpenDateRangePicker,
                                    onClear = onClearDateRange,
                                    compact = true
                                )
                                PeriodFilter.entries.forEach { p ->
                                    FilterChip(
                                        selected = !dateRangeFilter.isActive && p == periodFilter,
                                        onClick = { onPeriodChange(p) },
                                        label = { Text(p.arabicLabel) }
                                    )
                                }
                            }
                        }

                        // Categories row
                        if (categories.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "الأصناف:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (selectedCategoryKeys.isNotEmpty()) {
                                        FilterChip(
                                            selected = false,
                                            onClick = onClearCategories,
                                            label = { Text("مسح (${selectedCategoryKeys.size})") }
                                        )
                                    }
                                    categories.take(15).forEach { cat ->
                                        FilterChip(
                                            selected = cat.itemKey in selectedCategoryKeys,
                                            onClick = { onToggleCategory(cat.itemKey) },
                                            label = { Text("${CategoryIconMapper.iconFor(cat.displayName)} ${cat.displayName}") }
                                        )
                                    }
                                }
                            }
                        }

                        // Beneficiaries row
                        if (availableBeneficiaries.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "المستفيد:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedBeneficiary.isNullOrBlank(),
                                        onClick = { onBeneficiaryChange(null) },
                                        label = { Text("الكل") }
                                    )
                                    availableBeneficiaries.forEach { ben ->
                                        FilterChip(
                                            selected = selectedBeneficiary == ben,
                                            onClick = {
                                                onBeneficiaryChange(if (selectedBeneficiary == ben) null else ben)
                                            },
                                            label = { Text("👤 $ben") }
                                        )
                                    }
                                }
                            }
                        }

                        // Amount & Notes row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "المبلغ:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ExpenseAmountFilter.entries.forEach { af ->
                                    FilterChip(
                                        selected = amountFilter == af,
                                        onClick = { onAmountFilterChange(af) },
                                        label = { Text(af.arabicLabel) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (expenses.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("لا توجد مصاريف مطابقة للبحث أو الفلتر", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (hasActiveFilter) {
                        TextButton(onClick = onResetFilters) {
                            Text("إعادة ضبط الفلاتر")
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val gridColumns = if (maxWidth >= 600.dp) 3 else 2
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("expenses_lazy_list"),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    renderExpensesByDisplayMode(
                        expenses = expenses,
                        displayMode = settings.expenseDisplayMode,
                        useArabicDigits = useArabic,
                        showHijri = settings.showHijriDate,
                        revealScopeKey = "expenses_list",
                        highlightedExpenseId = highlightedExpenseId,
                        multiSelectMode = multiSelectMode,
                        selectedIds = selectedIds,
                        canEditPredicate = { canEditAny && canModify(it) },
                        canDeletePredicate = { canDelete(it) },
                        onToggleSelect = { id, checked ->
                            if (checked) {
                                if (id !in selectedIds) selectedIds.add(id)
                            } else {
                                selectedIds.remove(id)
                            }
                        },
                        onOpenDetail = onOpenDetail,
                        onEditExpense = onEditExpense,
                        onDeleteExpense = onDeleteExpense,
                        gridColumns = gridColumns
                    )
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailScreen(
    expense: ExpenseEntity?,
    attachments: List<AttachmentEntity>,
    canEdit: Boolean,
    canDelete: Boolean = canEdit,
    useArabicDigits: Boolean,
    expenseNotes: List<NoteEntity> = emptyList(),
    expenseAuditLogs: List<AuditLogEntity> = emptyList(),
    isOwner: Boolean = canDelete,
    onBack: () -> Unit,
    onEdit: (ExpenseEntity) -> Unit,
    onDelete: (String) -> Unit,
    onAddExpenseNote: (String, NoteType, String?, String?) -> Unit,
    onReplyNote: (NoteEntity, String) -> Unit = { _, _ -> },
    onOpenCategory: (String) -> Unit = {},
    onShareExpense: (ExpenseEntity) -> Unit = {},
    onCropAttachment: (AttachmentEntity, Float, Float, Float, Float) -> Unit,
    onDeleteAttachment: (AttachmentEntity) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    var noteText by remember { mutableStateOf("") }
    var zoomedAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }
    var auditExpanded by remember(expense?.id) { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تفاصيل المصروف") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (expense != null) {
                        IconButton(
                            onClick = { onShareExpense(expense) },
                            modifier = Modifier.testTag("share_expense_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "مشاركة المصروف")
                        }
                        if (canEdit) {
                            IconButton(onClick = { onEdit(expense) }) {
                                Icon(Icons.Default.Edit, contentDescription = "تعديل")
                            }
                        }
                        if (canDelete) {
                            IconButton(onClick = {
                                onDelete(expense.id)
                                onBack()
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AppThemes.DangerRed)
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (expense == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("المصروف غير موجود")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryIconBadge(
                            itemName = expense.itemName,
                            categoryGroup = expense.categoryGroup,
                            size = 52.dp,
                            shape = RoundedCornerShape(16.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(expense.itemName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            if (expense.categoryGroup.isNotBlank()) {
                                val catColor = CategoryIconMapper.visualFor(expense.itemName, expense.categoryGroup).accentColor
                                Text(
                                    text = "الصنف: ${expense.categoryGroup}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = catColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("المستفيد: ${expense.beneficiary}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        MoneyUtils.formatAmount(expense.amountMinor, useArabicDigits),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("التاريخ: ${DateTimeUtils.formatOfficialArabicDate(expense.spentAt, useArabicDigits)}")
                    Text("وقت الإضافة: ${DateTimeUtils.formatTime12Hour(expense.createdAt, useArabicDigits)}")
                    Text("بواسطة: ${expense.createdByName}")
                    if (expense.notes.isNotBlank()) {
                        Text("الملاحظات: ${expense.notes}", style = MaterialTheme.typography.bodyMedium)
                    }
                    expense.daysSinceLast?.let {
                        Text(ConsumptionTracker.formatRepeatBadge(it), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenCategory(expense.itemKey) },
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = 48.dp)
                                .testTag("open_expense_category_button")
                        ) {
                            Icon(AppIcons.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فتح البند")
                        }
                        OutlinedButton(
                            onClick = { onShareExpense(expense) },
                            modifier = Modifier
                                .weight(1f)
                                .sizeIn(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("مشاركة")
                        }
                    }
                }
            }

            if (attachments.isNotEmpty()) {
                Text("المرفقات (${attachments.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    attachments.forEach { att ->
                        Box(modifier = Modifier.size(100.dp)) {
                            Image(
                                painter = rememberAsyncImagePainter(File(att.thumbPath.ifBlank { att.localPath })),
                                contentDescription = "مرفق فاتورة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { zoomedAttachment = att }
                            )
                            if (canEdit) {
                                IconButton(
                                    onClick = { onDeleteAttachment(att) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(26.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "حذف المرفق", tint = AppThemes.DangerRed)
                                }
                            }
                        }
                    }
                }
            }

            // Inline comment/note on this expense
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("إضافة ملاحظة على هذا المصروف") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_note_input")
            )
            Button(
                onClick = {
                    if (noteText.isNotBlank()) {
                        onAddExpenseNote(noteText, NoteType.EXPENSE, expense.id, expense.itemKey)
                        noteText = ""
                    } else {
                        onMessage("⚠️ يرجى كتابة الملاحظة أولاً")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .testTag("expense_note_submit_button")
            ) {
                Text("إرسال الملاحظة")
            }

            if (expenseNotes.isNotEmpty()) {
                Text(
                    text = "ملاحظات المصروف (${MoneyUtils.formatCount(expenseNotes.size, useArabicDigits)})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                expenseNotes.forEach { note ->
                    var replyInput by remember(note.id) { mutableStateOf("") }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_note_card_${note.id}")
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
                                        value = replyInput,
                                        onValueChange = { replyInput = it },
                                        label = { Text("رد المدير") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("expense_note_reply_input_${note.id}")
                                    )
                                    TextButton(
                                        onClick = {
                                            if (replyInput.isNotBlank()) {
                                                onReplyNote(note, replyInput.trim())
                                                replyInput = ""
                                            }
                                        },
                                        modifier = Modifier
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("expense_note_reply_submit_${note.id}")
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

            // Collapsible Audit Trail for this expense
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { auditExpanded = !auditExpanded }
                    .testTag("expense_audit_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(AppIcons.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "سجل التغييرات (${MoneyUtils.formatCount(expenseAuditLogs.size, useArabicDigits)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = if (auditExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (auditExpanded) "طي سجل التغييرات" else "عرض سجل التغييرات"
                    )
                }
            }
            AnimatedVisibility(visible = auditExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (expenseAuditLogs.isEmpty()) {
                        Text(
                            text = "لا توجد تغييرات مسجلة لهذا المصروف بعد",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        expenseAuditLogs.forEach { log ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_audit_row_${log.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${log.action.name} • ${log.actorName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${DateTimeUtils.formatOfficialArabicDate(log.at, useArabicDigits)} • ${DateTimeUtils.formatTime12Hour(log.at, useArabicDigits)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
            }
        }
    }

    zoomedAttachment?.let { att ->
        ImageZoomAndCropDialog(
            attachment = att,
            canEdit = canEdit,
            onCropApplied = { l, t, r, b ->
                onCropAttachment(att, l, t, r, b)
                zoomedAttachment = null
            },
            onDismiss = { zoomedAttachment = null }
        )
    }
}
