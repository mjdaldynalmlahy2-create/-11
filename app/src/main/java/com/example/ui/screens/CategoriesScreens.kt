package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.AppUserSettings
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBudgetEntity
import com.example.core.database.NoteType
import com.example.domain.BudgetCalculator
import com.example.domain.ReportsEngine
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DateRangeScopeChip
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.components.LiquidBudgetCell
import com.example.ui.components.MonthlyBarsComparisonView
import com.example.ui.components.renderExpensesByDisplayMode
import com.example.ui.theme.AppThemes
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.DateRangeFilter
import com.example.ui.icons.AppIcons

@Composable
fun CategoriesScreen(
    settings: AppUserSettings,
    categories: List<CategoryAggregation>,
    scopedExpenses: List<ExpenseEntity>,
    budgets: List<ItemBudgetEntity>,
    showHidden: Boolean,
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onToggleShowHidden: () -> Unit,
    onToggleHideCategory: (String) -> Unit,
    onSaveBudget: (itemKey: String, displayName: String, minor: Long) -> Unit,
    onOpenCategoryDetail: (String) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val isOwner = settings.activeRole == "OWNER"
    val canManageBudgets = isOwner || settings.activeFamilyId.isBlank()
    val useArabic = settings.useArabicDigits
    val monthsMult = if (dateRangeFilter.isActive) {
        scopedExpenses.map { DateTimeUtils.yearMonthKey(it.spentAt) }.distinct().size.coerceAtLeast(1)
    } else {
        settings.selectedMonthsSet.size.coerceAtLeast(1)
    }

    val exceededSummary = remember(scopedExpenses, budgets, monthsMult) {
        BudgetCalculator.calculateExceededSummary(
            expensesInScope = scopedExpenses,
            budgets = budgets.associateBy { it.itemKey },
            monthsMultiplier = monthsMult
        )
    }

    var editingBudgetCat by remember { mutableStateOf<CategoryAggregation?>(null) }

    LazyColumn(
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
                Text(
                    text = "الأصناف (${MoneyUtils.formatCount(categories.size, useArabic)})",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                DateRangeScopeChip(
                    dateRange = dateRangeFilter,
                    useArabicDigits = useArabic,
                    onOpenPicker = onOpenDateRangePicker,
                    onClear = onClearDateRange,
                    compact = true
                )
                if (isOwner) {
                    IconButton(onClick = onToggleShowHidden) {
                        Icon(
                            imageVector = if (showHidden) AppIcons.Visibility else AppIcons.VisibilityOff,
                            contentDescription = if (showHidden) "إخفاء المخفية" else "عرض المخفية"
                        )
                    }
                }
            }
        }

        if (exceededSummary.second > 0) {
            item {
                Surface(
                    color = AppThemes.DangerRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🚨 تجاوزات الميزانيات (${exceededSummary.second} صنف): ${MoneyUtils.formatAmount(exceededSummary.first, useArabic)}",
                        color = AppThemes.DangerRed,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        if (categories.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (dateRangeFilter.isActive) "لا توجد أصناف في التاريخ المحدد" else "لا توجد أصناف مسجلة بعد",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (dateRangeFilter.isActive) {
                        TextButton(onClick = onClearDateRange) {
                            Text("عرض كل التواريخ")
                        }
                    }
                }
            }
        } else {
            items(categories, key = { it.itemKey }) { cat ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCategoryDetail(cat.itemKey) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                CategoryIconBadge(
                                    itemName = cat.displayName,
                                    size = 44.dp,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = cat.displayName + if (cat.isHidden) " (مخفي)" else "",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${MoneyUtils.formatCount(cat.count, useArabic)} عملية • ${"%.1f".format(cat.percentOfScope)}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    MoneyUtils.formatAmount(cat.totalMinor, useArabic),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row {
                                    if (canManageBudgets) {
                                        IconButton(onClick = { editingBudgetCat = cat }) {
                                            Icon(Icons.Default.Edit, contentDescription = "تعديل الميزانية")
                                        }
                                    }
                                    if (isOwner) {
                                        IconButton(onClick = { onToggleHideCategory(cat.itemKey) }) {
                                            Icon(
                                                imageVector = if (cat.isHidden) AppIcons.Visibility else AppIcons.VisibilityOff,
                                                contentDescription = "إخفاء أو إظهار الصنف"
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        cat.budgetEval?.let { eval ->
                            LiquidBudgetCell(evaluation = eval, useArabicDigits = useArabic)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }

    editingBudgetCat?.let { cat ->
        var budgetMajorText by remember(cat) {
            mutableStateOf(
                cat.budgetEval?.let { (it.effectiveBudgetMinor / (100L * monthsMult)).toString() } ?: ""
            )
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

@OptIn(ExperimentalMaterial3Api::class)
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
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onDisplayModeChange: (ExpenseDisplayMode) -> Unit = {},
    onBack: () -> Unit,
    onSaveBudget: (String, String, Long) -> Unit,
    onOpenExpenseDetail: (String) -> Unit,
    onAddCategoryNote: (String, NoteType, String?, String?) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    var sortHighest by remember { mutableStateOf(false) }
    val matching = remember(allExpenses, itemKey, sortHighest) {
        val base = allExpenses.filter { it.itemKey == itemKey }
        if (sortHighest) base.sortedByDescending { it.amountMinor } else base.sortedByDescending { it.spentAt }
    }
    val displayName = matching.firstOrNull()?.itemName ?: itemKey
    val totalMinor = remember(matching) { matching.sumOf { it.amountMinor } }
    val avgMinor = if (matching.isNotEmpty()) totalMinor / matching.size else 0L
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
                            size = 34.dp,
                            shape = RoundedCornerShape(10.dp),
                            showEmojiCorner = false
                        )
                        Text(displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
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

            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("إجمالي الصرف: ${MoneyUtils.formatAmount(totalMinor, useArabicDigits)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("عدد العمليات: ${MoneyUtils.formatCount(matching.size, useArabicDigits)} • المتوسط: ${MoneyUtils.formatAmount(avgMinor, useArabicDigits)}")
                        if (matching.isNotEmpty()) {
                            val latest = matching.maxByOrNull { it.spentAt } ?: matching.first()
                            Text("آخر شراء: ${DateTimeUtils.formatOfficialArabicDate(latest.spentAt, useArabicDigits)}")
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
                            label = { Text("الميزانية الشهرية") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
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
                            Text("الإنفاق الشهري لهذا الصنف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        label = { Text("ملاحظة ميدانية عن الصنف") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (noteInput.isNotBlank()) {
                            onAddCategoryNote(noteInput, NoteType.FIELD, null, itemKey)
                            noteInput = ""
                        } else {
                            onMessage("⚠️ يرجى كتابة الملاحظة أولاً")
                        }
                    }) { Text("إرسال") }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "العمليات (${MoneyUtils.formatCount(matching.size, useArabicDigits)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = sortHighest,
                        onClick = { sortHighest = !sortHighest },
                        label = { Text(if (sortHighest) "الأعلى ⇅" else "الأحدث ⇅") }
                    )
                    ExpenseDisplayModeBar(
                        currentMode = displayMode,
                        onModeChange = onDisplayModeChange,
                        compactIconOnly = true
                    )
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
                            text = if (dateRangeFilter.isActive) "لا توجد عمليات لهذا الصنف في التاريخ المحدد" else "لا توجد عمليات مسجلة لهذا الصنف",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (dateRangeFilter.isActive) {
                            TextButton(onClick = onClearDateRange) {
                                Text("عرض كل التواريخ")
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
                    revealScopeKey = "cat_$itemKey",
                    onOpenDetail = onOpenExpenseDetail,
                    gridColumns = gridColumns
                )
            }
        }
    }
}
