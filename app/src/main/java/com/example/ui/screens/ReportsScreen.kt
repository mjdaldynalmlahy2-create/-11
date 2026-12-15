package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.ModalSoundEffect
import com.example.core.audio.SoundEvent
import com.example.core.common.AppUserSettings
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.BudgetHistoryEntity
import com.example.core.database.ExpenseEntity
import com.example.domain.BudgetPlanRow
import com.example.domain.CategoryRankItem
import com.example.domain.MonthlyComparisonResult
import com.example.domain.TrendDirection
import com.example.ui.components.AnimatedProgressFillBar
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.ChartPalette
import com.example.ui.components.DateRangeScopeChip
import com.example.ui.components.InteractiveExpenseChart
import com.example.ui.components.MonthlyBarsComparisonView
import com.example.ui.components.staggeredReveal
import com.example.ui.icons.AppIcons
import com.example.ui.theme.AppThemes
import com.example.ui.viewmodel.ChartKind
import com.example.ui.viewmodel.DateRangeFilter

private data class ReportsScopedMetrics(
    val subCategorySlices: List<Pair<String, Long>>,
    val totalScopedMinor: Long,
    val distinctItemsCount: Int,
    val beneficiaryTotals: List<Pair<Triple<String, Long, Int>, Double>>,
    val largestOps: List<ExpenseEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    settings: AppUserSettings,
    chartKind: ChartKind,
    chartSlices: List<Pair<String, Long>>,
    monthlyComparison: MonthlyComparisonResult?,
    top10: List<CategoryRankItem>,
    budgetPlanRows: List<BudgetPlanRow>,
    budgetHistory: List<BudgetHistoryEntity>,
    scopedExpenses: List<ExpenseEntity> = emptyList(),
    initialTab: Int = 0,
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    listState: LazyListState = rememberLazyListState(),
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onChartKindChange: (ChartKind) -> Unit,
    onShareWhatsApp: () -> Unit,
    onExportExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onApplyPlanBudget: (itemKey: String, displayName: String, minor: Long) -> Unit,
    onShareBudgetLink: () -> Unit,
    onImportBudgetLink: (String) -> Unit,
    onOpenCategoryDetail: (String) -> Unit = {},
    onOpenExpenseDetail: (String) -> Unit = {},
    onMessage: (String) -> Unit = {}
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var groupBySubCategory by remember { mutableStateOf(false) }
    val tabs = listOf("الرسوم", "المقارنة", "أعلى 10", "خطة الميزانية")
    val useArabic = settings.useArabicDigits
    val canManageBudgets = settings.activeRole == "OWNER" || (settings.activeFamilyId.isBlank() && settings.activeRole != "VIEWER")
    var showPasteLinkDialog by remember { mutableStateOf(false) }

    val reportMetrics = remember(scopedExpenses, chartSlices, top10) {
        if (scopedExpenses.isEmpty()) {
            ReportsScopedMetrics(
                subCategorySlices = emptyList(),
                totalScopedMinor = chartSlices.sumOf { it.second },
                distinctItemsCount = top10.size,
                beneficiaryTotals = emptyList(),
                largestOps = emptyList()
            )
        } else {
            val subCatSums = HashMap<String, Long>()
            val benSums = HashMap<String, Long>()
            val benCounts = HashMap<String, Int>()
            val itemKeys = HashSet<String>()
            val top5 = ArrayList<ExpenseEntity>(6)
            var totalMinor = 0L

            for (i in scopedExpenses.indices) {
                val exp = scopedExpenses[i]
                val amt = exp.amountMinor
                totalMinor += amt
                itemKeys.add(exp.itemKey)

                val sub = exp.categoryGroup.trim().ifBlank { CategoryIconMapper.inferCategoryGroup(exp.itemName) }
                subCatSums[sub] = (subCatSums[sub] ?: 0L) + amt

                val ben = exp.beneficiary.ifBlank { "المنزل" }
                benSums[ben] = (benSums[ben] ?: 0L) + amt
                benCounts[ben] = (benCounts[ben] ?: 0) + 1

                if (top5.size < 5 || amt > top5.last().amountMinor) {
                    var insertAt = top5.size
                    for (j in top5.indices) {
                        if (amt > top5[j].amountMinor) {
                            insertAt = j
                            break
                        }
                    }
                    top5.add(insertAt, exp)
                    if (top5.size > 5) top5.removeAt(5)
                }
            }

            val groupedSubs = subCatSums.entries
                .sortedByDescending { it.value }
                .map { it.key to it.value }
            val subSlices = if (groupedSubs.size <= 8) groupedSubs
            else groupedSubs.take(8) + ("أخرى" to groupedSubs.drop(8).sumOf { it.second })

            val denom = totalMinor.coerceAtLeast(1L).toDouble()
            val benTotals = benSums.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { (name, sum) ->
                    val cnt = benCounts[name] ?: 0
                    Triple(name, sum, cnt) to ((sum.toDouble() / denom) * 100.0)
                }

            ReportsScopedMetrics(
                subCategorySlices = subSlices,
                totalScopedMinor = totalMinor,
                distinctItemsCount = itemKeys.size,
                beneficiaryTotals = benTotals,
                largestOps = top5
            )
        }
    }

    val subCategorySlices = reportMetrics.subCategorySlices
    val activeSlices = if (groupBySubCategory && subCategorySlices.isNotEmpty()) subCategorySlices else chartSlices
    val totalScopedMinor = reportMetrics.totalScopedMinor
    val opsCount = if (scopedExpenses.isNotEmpty()) scopedExpenses.size else top10.sumOf { it.count }
    val avgOpMinor = if (opsCount > 0) totalScopedMinor / opsCount else 0L
    val distinctItemsCount = reportMetrics.distinctItemsCount
    val beneficiaryTotals = reportMetrics.beneficiaryTotals
    val largestOps = reportMetrics.largestOps

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_screen")
    ) {
        SecondaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = {
                        if (selectedTab != idx) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            sound?.play(SoundEvent.TAP)
                        }
                        selectedTab = idx
                    },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DateRangeScopeChip(
                    dateRange = dateRangeFilter,
                    useArabicDigits = useArabic,
                    onOpenPicker = onOpenDateRangePicker,
                    onClear = onClearDateRange,
                    fillWidth = true
                )
            }

            // Executive KPI Summary Row
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiTile(
                        label = "إجمالي النطاق",
                        value = MoneyUtils.formatAmount(totalScopedMinor, useArabic),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1.2f)
                    )
                    ReportKpiTile(
                        label = "العمليات",
                        value = MoneyUtils.formatCount(opsCount, useArabic),
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(0.8f)
                    )
                    ReportKpiTile(
                        label = "المتوسط • البنود",
                        value = "${MoneyUtils.formatNumber(avgOpMinor, useArabic)} • ${MoneyUtils.formatCount(distinctItemsCount, useArabic)}",
                        accent = AppThemes.SafeGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ChartKind.entries.forEach { kind ->
                                    FilterChip(
                                        selected = kind == chartKind,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            sound?.play(SoundEvent.TAP)
                                            onChartKindChange(kind)
                                        },
                                        label = { Text(kind.arabicLabel) }
                                    )
                                }
                            }
                        }
                    }

                    if (subCategorySlices.isNotEmpty()) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !groupBySubCategory,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        sound?.play(SoundEvent.TAP)
                                        groupBySubCategory = false
                                    },
                                    label = { Text("حسب البنود") },
                                    modifier = Modifier.testTag("reports_group_items")
                                )
                                FilterChip(
                                    selected = groupBySubCategory,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        sound?.play(SoundEvent.TAP)
                                        groupBySubCategory = true
                                    },
                                    label = { Text("حسب الأصناف") },
                                    modifier = Modifier.testTag("reports_group_categories")
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (groupBySubCategory) "تحليل الإنفاق حسب الأصناف" else "تحليل الإنفاق حسب البنود",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                InteractiveExpenseChart(
                                    slices = activeSlices,
                                    chartKind = chartKind,
                                    useArabicDigits = useArabic,
                                    chartHeight = 310.dp
                                )
                            }
                        }
                    }

                    if (activeSlices.isNotEmpty()) {
                        val sliceTotal = activeSlices.sumOf { it.second }.coerceAtLeast(1L).toDouble()
                        item {
                            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("تفاصيل الشرائح والنسب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    activeSlices.forEachIndexed { idx, (label, amt) ->
                                        val color = ChartPalette[idx % ChartPalette.size]
                                        val pct = (amt.toDouble() / sliceTotal) * 100.0
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${MoneyUtils.formatAmount(amt, useArabic)} (${"%.1f".format(pct)}%)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
                                            }
                                            AnimatedProgressFillBar(fraction = (pct / 100.0).toFloat(), color = color, height = 6.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    onShareWhatsApp()
                                },
                                modifier = Modifier.weight(1f).testTag("share_whatsapp_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("واتساب")
                            }
                            OutlinedButton(
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    onExportExcel()
                                },
                                modifier = Modifier.weight(1f).testTag("export_excel_button")
                            ) {
                                Icon(AppIcons.TableView, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Excel")
                            }
                            OutlinedButton(
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    onExportPdf()
                                },
                                modifier = Modifier.weight(1f).testTag("export_pdf_button")
                            ) {
                                Icon(AppIcons.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                        }
                    }
                }

                1 -> {
                    if (monthlyComparison == null) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (dateRangeFilter.isActive) {
                                        "تحتاج شهرين على الأقل ضمن الفترة المحددة لعرض المقارنة الشهرية"
                                    } else {
                                        "تحتاج شهرين على الأقل لعرض المقارنة الشهرية"
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        item {
                            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("مقارنة آخر ${monthlyComparison.months.size} شهر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("المتوسط الشهري: ${MoneyUtils.formatAmount(monthlyComparison.averageMinor, useArabic)}")
                                    monthlyComparison.highestMonth?.let {
                                        Text("الأعلى: ${it.label} (${MoneyUtils.formatAmount(it.totalMinor, useArabic)})", color = AppThemes.DangerRed, fontWeight = FontWeight.SemiBold)
                                    }
                                    monthlyComparison.lowestMonth?.let {
                                        Text("الأقل: ${it.label} (${MoneyUtils.formatAmount(it.totalMinor, useArabic)})", color = AppThemes.SafeGreen, fontWeight = FontWeight.SemiBold)
                                    }
                                    HorizontalDivider()
                                    MonthlyBarsComparisonView(monthlyComparison.months, useArabic)
                                }
                            }
                        }
                        if (monthlyComparison.itemTrends.isNotEmpty()) {
                            item {
                                Text("اتجاه البنود (±15%)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            items(monthlyComparison.itemTrends.take(15), key = { it.itemKey }) { t ->
                                val dirColor = when (t.direction) {
                                    TrendDirection.INCREASE -> AppThemes.DangerRed
                                    TrendDirection.DECREASE -> AppThemes.SafeGreen
                                    TrendDirection.STABLE -> MaterialTheme.colorScheme.primary
                                }
                                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${CategoryIconMapper.iconFor(t.displayName)} ${t.displayName}", fontWeight = FontWeight.Bold)
                                        Text("${t.direction.arabicLabel} (${"%+.1f".format(t.changePercent)}%)", color = dirColor, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (beneficiaryTotals.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("أعلى المستفيدين صرفاً", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    beneficiaryTotals.forEachIndexed { idx, (triple, pct) ->
                                        val (name, sum, cnt) = triple
                                        val barColor = ChartPalette[idx % ChartPalette.size]
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("$name (${MoneyUtils.formatCount(cnt, useArabic)})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                Text("${MoneyUtils.formatAmount(sum, useArabic)} • ${"%.0f".format(pct)}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = barColor)
                                            }
                                            AnimatedProgressFillBar(fraction = (pct / 100.0).toFloat(), color = barColor, height = 6.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (largestOps.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("أكبر ٥ عمليات مسجلة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    largestOps.forEach { op ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    sound?.play(SoundEvent.TAP)
                                                    onOpenExpenseDetail(op.id)
                                                }
                                                .padding(vertical = 4.dp)
                                                .testTag("report_largest_op_${op.id}"),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = listOfNotNull(op.itemName, op.categoryGroup.takeIf { it.isNotBlank() }).joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${op.beneficiary} • ${DateTimeUtils.formatShortArabicDate(op.spentAt, useArabic)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(MoneyUtils.formatAmount(op.amountMinor, useArabic), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (top10.isEmpty()) {
                        item { Text("لا توجد بيانات كافية") }
                    } else {
                        itemsIndexed(top10, key = { _, cat -> cat.itemKey }) { idx, cat ->
                            val medalColor = when (cat.rank) {
                                1 -> Color(0xFFD97706)
                                2 -> Color(0xFF64748B)
                                3 -> Color(0xFFB45309)
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, medalColor.copy(alpha = if (cat.rank <= 3) 0.45f else 0.16f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staggeredReveal(idx, "top10")
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        sound?.play(SoundEvent.TAP)
                                        onOpenCategoryDetail(cat.itemKey)
                                    }
                                    .testTag("report_top10_${cat.itemKey}")
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(medalColor.copy(alpha = 0.16f))
                                            ) {
                                                Text("#${cat.rank}", fontWeight = FontWeight.ExtraBold, color = medalColor, style = MaterialTheme.typography.labelLarge)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            CategoryIconBadge(itemName = cat.displayName, size = 36.dp, shape = RoundedCornerShape(10.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(cat.displayName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${MoneyUtils.formatCount(cat.count, useArabic)} عملية • ${"%.1f".format(cat.percent)}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text(MoneyUtils.formatAmount(cat.totalMinor, useArabic), fontWeight = FontWeight.ExtraBold, color = medalColor)
                                    }
                                    AnimatedProgressFillBar(fraction = (cat.percent / 100.0).toFloat(), color = medalColor, height = 6.dp)
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    onShareBudgetLink()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("مشاركة الخطة")
                            }
                            if (canManageBudgets) {
                                OutlinedButton(
                                    onClick = {
                                        sound?.play(SoundEvent.TAP)
                                        showPasteLinkDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(AppIcons.Link, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("استيراد رابط")
                                }
                            }
                        }
                    }
                    items(budgetPlanRows, key = { it.itemKey }) { row ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    sound?.play(SoundEvent.TAP)
                                    onOpenCategoryDetail(row.itemKey)
                                }
                                .testTag("report_budget_plan_${row.itemKey}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    CategoryIconBadge(itemName = row.displayName, size = 38.dp, shape = RoundedCornerShape(10.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(row.displayName, fontWeight = FontWeight.Bold)
                                        Text("المقترح الشهري: ${MoneyUtils.formatAmount(row.suggestedMonthlyMinor, useArabic)} (${row.activeMonthsCount} شهر)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (canManageBudgets) {
                                    TextButton(onClick = {
                                        sound?.play(SoundEvent.TAP)
                                        onApplyPlanBudget(row.itemKey, row.displayName, row.suggestedMonthlyMinor)
                                    }) { Text("اعتماد") }
                                }
                            }
                        }
                    }
                    if (budgetHistory.isNotEmpty()) {
                        item {
                            Text("سجل تغييرات الميزانية (${budgetHistory.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(budgetHistory.take(15), key = { it.id }) { h ->
                            Text(
                                text = "• ${h.displayName}: ${MoneyUtils.formatNumber(h.oldValueMinor, useArabic)} ← ${MoneyUtils.formatNumber(h.newValueMinor, useArabic)} (${h.actorName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showPasteLinkDialog && canManageBudgets) {
        var rawLink by remember { mutableStateOf("") }
        ModalSoundEffect()
        AlertDialog(
            onDismissRequest = { showPasteLinkDialog = false },
            title = { Text("استيراد خطة ميزانية مشتركة") },
            text = {
                OutlinedTextField(
                    value = rawLink,
                    onValueChange = { rawLink = it },
                    label = { Text("ألصق رابط familyexpenses://budget?d=...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (rawLink.isBlank()) {
                        onMessage("⚠️ يرجى لصق الرابط أولاً")
                    } else {
                        onImportBudgetLink(rawLink)
                        showPasteLinkDialog = false
                    }
                }) { Text("قراءة") }
            },
            dismissButton = { TextButton(onClick = { showPasteLinkDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun ReportKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
