package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.unit.sp
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.AppUserSettings
import com.example.core.common.CategoryIconMapper
import com.example.core.common.CustomQuickButton
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.database.RecurringTemplateEntity
import com.example.domain.BudgetCalculator
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategoryRankItem
import com.example.ui.components.AnimatedProgressFillBar
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.ChartPalette
import com.example.ui.components.CircularBudgetRing
import com.example.ui.components.DateRangeScopeChip
import com.example.ui.components.ExpenseDetailedListCard
import com.example.ui.components.ExpenseDisplayModeBar
import com.example.ui.components.LivingMeshGradientBox
import com.example.ui.components.MiniDonutChart
import com.example.ui.components.OdometerAmountText
import com.example.ui.components.luxuryShineSweep
import com.example.ui.components.pressScale
import com.example.ui.components.renderExpensesByDisplayMode
import com.example.ui.components.staggeredReveal
import com.example.ui.components.tactileCardInteractive
import com.example.ui.icons.AppIcons
import com.example.ui.theme.AppThemes
import com.example.ui.viewmodel.DateRangeFilter
import java.util.Calendar
import kotlin.math.roundToInt

private data class DistributionRowMetric(
    val key: String?,
    val label: String,
    val totalMinor: Long,
    val count: Int,
    val sharePercent: Double
)

private data class DashboardComputedMetrics(
    val totalMinor: Long,
    val todayTotalMinor: Long,
    val currentMonthTotal: Long,
    val activeMonthCount: Int,
    val activeDayCount: Int,
    val distinctItemCount: Int,
    val itemRows: List<DistributionRowMetric>,
    val categoryGroupRows: List<DistributionRowMetric>
)

private class MutableDistAcc(val label: String, var sum: Long = 0L, var count: Int = 0)

@Composable
fun DashboardScreen(
    settings: AppUserSettings,
    scopedExpenses: List<ExpenseEntity>,
    allActiveExpenses: List<ExpenseEntity>,
    availableMonths: List<String>,
    top10Categories: List<CategoryRankItem>,
    chartSlices: List<Pair<String, Long>>,
    pendingSyncCount: Int,
    canUseAi: Boolean = false,
    highlightedExpenseId: String? = null,
    gridColumns: Int = 2,
    recurringTemplates: List<RecurringTemplateEntity> = emptyList(),
    dateRangeFilter: DateRangeFilter = DateRangeFilter(),
    listState: LazyListState = rememberLazyListState(),
    onOpenDateRangePicker: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onScrollDirectionChanged: (Boolean) -> Unit = {},
    onDisplayModeChange: (ExpenseDisplayMode) -> Unit = {},
    onToggleMonth: (String) -> Unit,
    onClearMonths: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenExpenseDetail: (String) -> Unit,
    onOpenAllExpenses: () -> Unit,
    onOpenTop10Report: () -> Unit,
    onOpenCategoryDetail: (String) -> Unit = {},
    onOpenAiAssistant: (String?) -> Unit = {},
    onTriggerQuickButton: (CustomQuickButton) -> Unit = {},
    onRemoveQuickButton: (String) -> Unit = {},
    onLogRecurringNow: (RecurringTemplateEntity) -> Unit = {},
    onLoadDemoYear: () -> Unit = {},
    onOpenCalculator: () -> Unit = {}
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    val useArabic = settings.useArabicDigits
    val hiddenSections = settings.hiddenDashboardSectionsSet
    val customButtons = settings.customQuickButtons
    var distByItem by remember { mutableStateOf(true) }
    @Suppress("UNUSED_EXPRESSION")
    onOpenAiAssistant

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

    val now = remember(allActiveExpenses.size, scopedExpenses.size) { System.currentTimeMillis() }
    val dateMeta = remember(now) {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val remaining = (daysInMonth - cal.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
        val greet = if (cal.get(Calendar.HOUR_OF_DAY) < 12) "صباح الخير" else "مساء الخير"
        arrayOf<Any>(remaining, greet, DateTimeUtils.dayKey(now), DateTimeUtils.yearMonthKey(now))
    }
    val remainingDays = dateMeta[0] as Int
    val greeting = dateMeta[1] as String
    val todayKey = dateMeta[2] as String
    val currentYm = dateMeta[3] as String

    val metrics = remember(scopedExpenses, allActiveExpenses, chartSlices, todayKey, currentYm) {
        var todaySum = 0L
        var currentMonthSum = 0L
        for (i in allActiveExpenses.indices) {
            val exp = allActiveExpenses[i]
            val t = exp.spentAt
            if (DateTimeUtils.yearMonthKey(t) == currentYm) {
                currentMonthSum += exp.amountMinor
            }
            if (DateTimeUtils.dayKey(t) == todayKey) {
                todaySum += exp.amountMinor
            }
        }

        var scopedSum = 0L
        val monthSet = HashSet<String>()
        val daySet = HashSet<String>()
        val itemAcc = HashMap<String, MutableDistAcc>()
        val groupAcc = HashMap<String, MutableDistAcc>()

        for (i in scopedExpenses.indices) {
            val exp = scopedExpenses[i]
            val amt = exp.amountMinor
            scopedSum += amt
            monthSet.add(DateTimeUtils.yearMonthKey(exp.spentAt))
            daySet.add(DateTimeUtils.dayKey(exp.spentAt))

            val itemEntry = itemAcc[exp.itemKey]
            if (itemEntry == null) {
                itemAcc[exp.itemKey] = MutableDistAcc(exp.itemName, amt, 1)
            } else {
                itemEntry.sum += amt
                itemEntry.count++
            }

            val gName = exp.categoryGroup.trim().ifBlank { CategoryIconMapper.inferCategoryGroup(exp.itemName) }
            val groupEntry = groupAcc[gName]
            if (groupEntry == null) {
                groupAcc[gName] = MutableDistAcc(gName, amt, 1)
            } else {
                groupEntry.sum += amt
                groupEntry.count++
            }
        }

        val distTotal = scopedSum.coerceAtLeast(1L).toDouble()
        val itemRows = if (scopedExpenses.isEmpty()) {
            val sliceTotal = chartSlices.sumOf { it.second }.coerceAtLeast(1L).toDouble()
            chartSlices.take(5).map { (label, amt) ->
                DistributionRowMetric(
                    key = null,
                    label = label,
                    totalMinor = amt,
                    count = 1,
                    sharePercent = (amt.toDouble() / sliceTotal) * 100.0
                )
            }
        } else {
            itemAcc.entries
                .sortedByDescending { it.value.sum }
                .take(5)
                .map { (key, acc) ->
                    DistributionRowMetric(
                        key = key,
                        label = acc.label,
                        totalMinor = acc.sum,
                        count = acc.count,
                        sharePercent = (acc.sum.toDouble() / distTotal) * 100.0
                    )
                }
        }

        val groupRows = groupAcc.entries
            .sortedByDescending { it.value.sum }
            .take(5)
            .map { (gName, acc) ->
                DistributionRowMetric(
                    key = null,
                    label = gName,
                    totalMinor = acc.sum,
                    count = acc.count,
                    sharePercent = (acc.sum.toDouble() / distTotal) * 100.0
                )
            }

        DashboardComputedMetrics(
            totalMinor = scopedSum,
            todayTotalMinor = todaySum,
            currentMonthTotal = currentMonthSum,
            activeMonthCount = monthSet.size.coerceAtLeast(1),
            activeDayCount = daySet.size.coerceAtLeast(1),
            distinctItemCount = itemAcc.size,
            itemRows = itemRows,
            categoryGroupRows = groupRows
        )
    }

    val totalMinor = metrics.totalMinor
    val todayTotalMinor = metrics.todayTotalMinor
    val avgPerOpMinor = if (scopedExpenses.isNotEmpty()) totalMinor / scopedExpenses.size else 0L
    val avgMonthlyMinor = totalMinor / metrics.activeMonthCount
    val avgDailyMinor = totalMinor / metrics.activeDayCount
    val topCat = top10Categories.firstOrNull()

    val monthlyEval = remember(metrics.currentMonthTotal, settings.monthlyBudgetMinor) {
        BudgetCalculator.evaluate("__overall__", "الميزانية الشهرية", metrics.currentMonthTotal, settings.monthlyBudgetMinor, 1)
    }
    val dailySafeLimitMinor = monthlyEval?.let { (it.remainingMinor / remainingDays).coerceAtLeast(0L) }
    val userLabel = settings.visitorName.ifBlank { settings.activeFamilyName.ifBlank { "عائلتي" } }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Greeting & Sync Status Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredReveal(0, "dashboard"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greeting، $userLabel ✨",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = DateTimeUtils.formatOfficialArabicDate(now, useArabic) +
                            if (settings.showHijriDate) " • ${DateTimeUtils.formatHijriDate(now)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val calcInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier
                            .pressScale(calcInteraction)
                            .clickable(interactionSource = calcInteraction, indication = null) {
                                sound?.play(SoundEvent.TAP)
                                onOpenCalculator()
                            }
                            .testTag("dashboard_calculator_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Tune,
                                contentDescription = "آلة حاسبة سريعة",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "حاسبة",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    val syncInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (pendingSyncCount > 0) AppThemes.WarnAmber.copy(alpha = 0.16f) else AppThemes.SafeGreen.copy(alpha = 0.14f),
                        modifier = Modifier
                            .pressScale(syncInteraction)
                            .clickable(interactionSource = syncInteraction, indication = null) { onSyncNow() }
                            .testTag("dashboard_sync_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (pendingSyncCount > 0) AppIcons.CloudQueue else AppIcons.CloudDone,
                                contentDescription = "حالة المزامنة",
                                tint = if (pendingSyncCount > 0) AppThemes.WarnAmber else AppThemes.SafeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (pendingSyncCount > 0) "معلق ($pendingSyncCount)" else "مزامن",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(AppIcons.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Custom AI Pinned Banner (if added via AI Customizer)
        if (settings.aiCustomBannerText.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_ai_custom_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            AppIcons.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = settings.aiCustomBannerText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Due Recurring Expenses Reminder Banner (1-tap quick logging)
        val dueRecurring = if (canUseAi) {
            recurringTemplates.filter { it.enabled && it.nextDueMillis <= now }
        } else emptyList()
        if (dueRecurring.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, AppThemes.WarnAmber.copy(alpha = 0.5f)),
                    colors = CardDefaults.cardColors(containerColor = AppThemes.WarnAmber.copy(alpha = 0.08f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_due_recurring_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🔁 فواتير متكررة مستحقة (${MoneyUtils.formatCount(dueRecurring.size, useArabic)})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppThemes.WarnAmber
                            )
                        }
                        dueRecurring.take(3).forEach { tpl ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.itemName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${MoneyUtils.formatAmount(tpl.amountMinor, useArabic)} • ${tpl.beneficiary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        sound?.play(SoundEvent.TAP)
                                        onLogRecurringNow(tpl)
                                    },
                                    modifier = Modifier
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("dashboard_log_recurring_${tpl.id}")
                                ) {
                                    Text("تسجيل الآن", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scope Filter Chips (Custom Date Range + Multi-month)
        if (("month_chips" !in hiddenSections && availableMonths.isNotEmpty()) || dateRangeFilter.isActive || allActiveExpenses.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DateRangeScopeChip(
                        dateRange = dateRangeFilter,
                        useArabicDigits = useArabic,
                        onOpenPicker = onOpenDateRangePicker,
                        onClear = onClearDateRange,
                        compact = true
                    )
                    if ("month_chips" !in hiddenSections && availableMonths.isNotEmpty()) {
                        FilterChip(
                            selected = !dateRangeFilter.isActive && settings.selectedMonthsSet.isEmpty(),
                            onClick = {
                                onClearDateRange()
                                onClearMonths()
                            },
                            label = { Text("كل الأشهر") }
                        )
                        availableMonths.forEach { ym ->
                            FilterChip(
                                selected = !dateRangeFilter.isActive && ym in settings.selectedMonthsSet,
                                onClick = { onToggleMonth(ym) },
                                label = { Text(DateTimeUtils.formatYearMonthLabel(ym)) }
                            )
                        }
                    }
                }
            }
        }

        // Hero Total Expense Card (Living Mesh Gradient + Shine Sweep + Odometer)
        item {
            LivingMeshGradientBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredReveal(1, "dashboard")
                    .luxuryShineSweep(enabled = true)
                    .testTag("dashboard_total_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when {
                            dateRangeFilter.isActive -> "إجمالي الفترة: ${dateRangeFilter.formatLabel(useArabic)}"
                            settings.selectedMonthsSet.isNotEmpty() -> "إجمالي الأشهر المحددة (${settings.selectedMonthsSet.size})"
                            else -> "إجمالي المصاريف"
                        },
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelLarge
                    )
                    OdometerAmountText(
                        amountMinor = totalMinor,
                        useArabicDigits = useArabic,
                        currencyLabel = MoneyUtils.currencySymbol(settings.defaultCurrency),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = "العمليات: ${MoneyUtils.formatCount(scopedExpenses.size, useArabic)}",
                            color = Color.White.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "اليوم: ${MoneyUtils.formatAmount(todayTotalMinor, useArabic)}",
                            color = Color.White.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // AI-added Custom Quick Action Buttons (visible to OWNER / EDITOR)
        if (canUseAi && customButtons.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "اختصاراتك المخصصة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customButtons.forEach { btn ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.clickable { onTriggerQuickButton(btn) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(btn.emoji, fontSize = 18.sp)
                                    Column {
                                        Text(btn.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        if (btn.amountMajor > 0.0) {
                                            Text(
                                                "${MoneyUtils.formatNumber(MoneyUtils.toMinorUnits(btn.amountMajor), useArabic)} ${MoneyUtils.currencySymbol(btn.currency)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveQuickButton(btn.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "حذف ${btn.label}",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Monthly Budget Progress Ring (if monthlyBudgetMinor > 0)
        if (monthlyEval != null && "budget_ring" !in hiddenSections) {
            item {
                val ringColor = when (monthlyEval.status) {
                    BudgetHealthStatus.SAFE -> AppThemes.SafeGreen
                    BudgetHealthStatus.WARNING -> AppThemes.WarnAmber
                    BudgetHealthStatus.DANGER -> AppThemes.DangerRed
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("الميزانية الشهرية العامة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                monthlyEval.statusText(useArabic),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ringColor,
                                fontWeight = FontWeight.Bold
                            )
                            if (dailySafeLimitMinor != null) {
                                Text(
                                    "الحد اليومي الآمن المتبقي: ${MoneyUtils.formatAmount(dailySafeLimitMinor, useArabic)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CircularBudgetRing(
                            percent = monthlyEval.percent,
                            ringColor = ringColor,
                            modifier = Modifier.size(68.dp)
                        )
                    }
                }
            }
        }

        // 6 Summary Stat Cards + Top 10 button
        if ("stats_grid" !in hiddenSections) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard("المتوسط الشهري", MoneyUtils.formatAmount(avgMonthlyMinor, useArabic), "📅", Modifier.weight(1f))
                        StatMiniCard("المتوسط اليومي", MoneyUtils.formatAmount(avgDailyMinor, useArabic), "☀️", Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard("متوسط العملية", MoneyUtils.formatAmount(avgPerOpMinor, useArabic), "🧾", Modifier.weight(1f))
                        StatMiniCard("عدد البنود", MoneyUtils.formatCount(metrics.distinctItemCount, useArabic), "📦", Modifier.weight(1f))
                    }
                    if (topCat != null && "top_category" !in hiddenSections) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tactileCardInteractive(onClick = { onOpenCategoryDetail(topCat.itemKey) })
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    CategoryIconBadge(
                                        itemName = topCat.displayName,
                                        size = 44.dp,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("أعلى بند صرفاً", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${topCat.displayName} • ${MoneyUtils.formatAmount(topCat.totalMinor, useArabic)}", fontWeight = FontWeight.Bold)
                                    }
                                }
                                TextButton(onClick = {
                                    sound?.play(SoundEvent.TAP)
                                    onOpenTop10Report()
                                }) {
                                    Icon(AppIcons.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("أعلى 10")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Luxury Precision Distribution Card (البنود / الأصناف)
        if ((chartSlices.isNotEmpty() || scopedExpenses.isNotEmpty()) && "donut_chart" !in hiddenSections) {
            item {
                val activeRows = remember(distByItem, metrics) {
                    if (distByItem) metrics.itemRows else metrics.categoryGroupRows.ifEmpty { metrics.itemRows }
                }
                val activeSlices = remember(activeRows) { activeRows.map { it.label to it.totalMinor } }

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_distribution_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "توزيع أعلى ${if (distByItem) "البنود" else "الأصناف"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "نسب الإنفاق الدقيقة لأكثر ٥ ${if (distByItem) "بنود" else "أصناف"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ) {
                                Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (distByItem) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        modifier = Modifier
                                            .testTag("dashboard_dist_mode_items")
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sound?.play(SoundEvent.TAP)
                                                distByItem = true
                                            }
                                    ) {
                                        Text(
                                            text = "البنود",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (distByItem) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (!distByItem) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        modifier = Modifier
                                            .testTag("dashboard_dist_mode_categories")
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sound?.play(SoundEvent.TAP)
                                                distByItem = false
                                            }
                                    ) {
                                        Text(
                                            text = "الأصناف",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (!distByItem) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(116.dp)
                            ) {
                                MiniDonutChart(slices = activeSlices, modifier = Modifier.fillMaxSize())
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${activeRows.firstOrNull()?.sharePercent?.roundToInt() ?: 0}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = activeRows.firstOrNull()?.label.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeRows.forEachIndexed { idx, row ->
                                    val sliceColor = ChartPalette[idx % ChartPalette.size]
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = row.key != null) {
                                                row.key?.let { key ->
                                                    sound?.play(SoundEvent.TAP)
                                                    onOpenCategoryDetail(key)
                                                }
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(sliceColor)
                                            )
                                            Text(
                                                text = row.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = sliceColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "${"%.0f".format(row.sharePercent)}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = sliceColor,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = MoneyUtils.formatNumber(row.totalMinor, useArabic),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        AnimatedProgressFillBar(
                                            fraction = (row.sharePercent / 100.0).toFloat(),
                                            color = sliceColor,
                                            height = 5.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Latest 5 Expenses Header + Inline Display Mode Switcher
        if ("latest_expenses" !in hiddenSections) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "أحدث 5 عمليات",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    ExpenseDisplayModeBar(
                        currentMode = settings.expenseDisplayMode,
                        onModeChange = onDisplayModeChange,
                        compactIconOnly = true
                    )
                    TextButton(
                        onClick = onOpenAllExpenses,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text("عرض الكل")
                    }
                }
            }

            if (scopedExpenses.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("🧾", fontSize = 36.sp)
                            Text("لا توجد مصاريف مسجلة في هذا النطاق", fontWeight = FontWeight.Bold)
                            Text(
                                text = if (canUseAi) "اضغط على زر + بالأسفل لإضافة أول مصروف بسرعة" else "سيظهر هنا أحدث المصاريف التي يضيفها مدير العائلة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canUseAi && allActiveExpenses.isEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = onLoadDemoYear,
                                    modifier = Modifier.testTag("dashboard_load_demo_year_button")
                                ) {
                                    Text("📊 تحميل بيانات تجريبية لسنة كاملة")
                                }
                            }
                        }
                    }
                }
            } else {
                renderExpensesByDisplayMode(
                    expenses = scopedExpenses.take(5),
                    displayMode = settings.expenseDisplayMode,
                    useArabicDigits = useArabic,
                    showHijri = settings.showHijriDate,
                    revealScopeKey = "dashboard_latest",
                    highlightedExpenseId = highlightedExpenseId,
                    onOpenDetail = onOpenExpenseDetail,
                    gridColumns = gridColumns
                )
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }
}

@Composable
private fun StatMiniCard(title: String, value: String, emoji: String, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(emoji, fontSize = 16.sp)
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ExpenseSummaryRowCard(
    expense: ExpenseEntity,
    useArabicDigits: Boolean,
    showHijri: Boolean,
    isHighlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ExpenseDetailedListCard(
        expense = expense,
        useArabicDigits = useArabicDigits,
        showHijri = showHijri,
        isHighlighted = isHighlighted,
        onClick = onClick,
        modifier = modifier
    )
}
