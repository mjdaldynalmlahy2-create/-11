package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.AppUserSettings
import com.example.core.common.CategoryIconMapper
import com.example.core.common.CustomQuickButton
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.domain.BudgetCalculator
import com.example.domain.BudgetHealthStatus
import com.example.domain.CategoryRankItem
import com.example.ui.components.CircularBudgetRing
import com.example.ui.components.LivingMeshGradientBox
import com.example.ui.components.MiniDonutChart
import com.example.ui.components.OdometerAmountText
import com.example.ui.components.luxuryShineSweep
import com.example.ui.components.pressScale
import com.example.ui.components.staggeredReveal
import com.example.ui.theme.AppThemes
import com.example.ui.theme.LocalFamilyColors
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionTokens
import java.util.Calendar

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
    onScrollDirectionChanged: (Boolean) -> Unit = {},
    onToggleMonth: (String) -> Unit,
    onClearMonths: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenExpenseDetail: (String) -> Unit,
    onOpenAllExpenses: () -> Unit,
    onOpenTop10Report: () -> Unit,
    onOpenAiAssistant: (String?) -> Unit = {},
    onTriggerQuickButton: (CustomQuickButton) -> Unit = {},
    onRemoveQuickButton: (String) -> Unit = {}
) {
    val useArabic = settings.useArabicDigits
    val hiddenSections = settings.hiddenDashboardSectionsSet
    val customButtons = settings.customQuickButtons
    val totalMinor = remember(scopedExpenses) { scopedExpenses.sumOf { it.amountMinor } }
    val listState = rememberLazyListState()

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

    val now = System.currentTimeMillis()
    val todayKey = DateTimeUtils.dayKey(now)
    val todayExpenses = remember(allActiveExpenses, todayKey) {
        allActiveExpenses.filter { DateTimeUtils.dayKey(it.spentAt) == todayKey }
    }
    val todayTotalMinor = remember(todayExpenses) { todayExpenses.sumOf { it.amountMinor } }

    val activeMonthCount = remember(scopedExpenses) {
        scopedExpenses.map { DateTimeUtils.yearMonthKey(it.spentAt) }.distinct().size.coerceAtLeast(1)
    }
    val activeDayCount = remember(scopedExpenses) {
        scopedExpenses.map { DateTimeUtils.dayKey(it.spentAt) }.distinct().size.coerceAtLeast(1)
    }
    val avgPerOpMinor = if (scopedExpenses.isNotEmpty()) totalMinor / scopedExpenses.size else 0L
    val avgMonthlyMinor = totalMinor / activeMonthCount
    val avgDailyMinor = totalMinor / activeDayCount
    val topCat = top10Categories.firstOrNull()

    // Daily safe limit based on overall monthly budget
    val cal = Calendar.getInstance()
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val remainingDays = (daysInMonth - cal.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
    val currentYm = DateTimeUtils.yearMonthKey(now)
    val currentMonthTotal = remember(allActiveExpenses, currentYm) {
        allActiveExpenses.filter { DateTimeUtils.yearMonthKey(it.spentAt) == currentYm }.sumOf { it.amountMinor }
    }
    val monthlyEval = remember(currentMonthTotal, settings.monthlyBudgetMinor) {
        BudgetCalculator.evaluate("__overall__", "الميزانية الشهرية", currentMonthTotal, settings.monthlyBudgetMinor, 1)
    }
    val dailySafeLimitMinor = monthlyEval?.let { (it.remainingMinor / remainingDays).coerceAtLeast(0L) }

    val greeting = if (cal.get(Calendar.HOUR_OF_DAY) < 12) "صباح الخير" else "مساء الخير"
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
                            imageVector = if (pendingSyncCount > 0) Icons.Default.CloudQueue else Icons.Default.CloudDone,
                            contentDescription = "حالة المزامنة",
                            tint = if (pendingSyncCount > 0) AppThemes.WarnAmber else AppThemes.SafeGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (pendingSyncCount > 0) "معلق ($pendingSyncCount)" else "مزامن",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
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
                            Icons.Default.AutoAwesome,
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

        // Multi-month Filter Chips
        if (availableMonths.isNotEmpty() && "month_chips" !in hiddenSections) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.selectedMonthsSet.isEmpty(),
                        onClick = onClearMonths,
                        label = { Text("كل الأشهر") }
                    )
                    availableMonths.forEach { ym ->
                        FilterChip(
                            selected = ym in settings.selectedMonthsSet,
                            onClick = { onToggleMonth(ym) },
                            label = { Text(DateTimeUtils.formatYearMonthLabel(ym)) }
                        )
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
                        text = if (settings.selectedMonthsSet.isEmpty()) "إجمالي المصاريف" else "إجمالي الأشهر المحددة (${settings.selectedMonthsSet.size})",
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

        // AI App Customizer Section (OWNER / EDITOR only)
        if (canUseAi) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredReveal(2, "dashboard")
                        .testTag("dashboard_ai_card")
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        "المساعد الذكي لتخصيص التطبيق",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        "عدّل المظهر والأقسام أو أضف اختصارات مجاناً",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            val aiBtnInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = { onOpenAiAssistant(null) },
                                interactionSource = aiBtnInteraction,
                                modifier = Modifier
                                    .pressScale(aiBtnInteraction)
                                    .testTag("dashboard_ai_open_btn")
                            ) {
                                Text("تخصيص")
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = { onOpenAiAssistant("فعّل الوضع الليلي وكبّر الخط") },
                                label = { Text("🌙 وضع ليلي وخط أكبر") }
                            )
                            AssistChip(
                                onClick = { onOpenAiAssistant("أضف زر سريع في الرئيسية للقهوة بـ 500 ريال") },
                                label = { Text("⚡ إضافة زر اختصار") }
                            )
                            AssistChip(
                                onClick = { onOpenAiAssistant("اكتب لي أمر إضافة ميزة جديدة في AI Studio") },
                                label = { Text("🛠️ طلب ميزة جديدة") }
                            )
                        }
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
                        StatMiniCard("عدد الأصناف", MoneyUtils.formatCount(scopedExpenses.map { it.itemKey }.distinct().size, useArabic), "📦", Modifier.weight(1f))
                    }
                    if (topCat != null && "top_category" !in hiddenSections) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Text(CategoryIconMapper.iconFor(topCat.displayName), fontSize = 26.sp)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("أعلى صنف صرفاً", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${topCat.displayName} • ${MoneyUtils.formatAmount(topCat.totalMinor, useArabic)}", fontWeight = FontWeight.Bold)
                                    }
                                }
                                TextButton(onClick = onOpenTop10Report) {
                                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("أعلى 10")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mini Donut Summary Card
        if (chartSlices.isNotEmpty() && "donut_chart" !in hiddenSections) {
            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniDonutChart(slices = chartSlices, modifier = Modifier.size(92.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("توزيع أعلى الأصناف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            chartSlices.take(4).forEach { (name, amt) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(MoneyUtils.formatNumber(amt, useArabic), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Latest 5 Expenses Header
        if ("latest_expenses" !in hiddenSections) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("أحدث 5 عمليات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenAllExpenses) {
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
                            Text("اضغط على زر + بالأسفل لإضافة أول مصروف بسرعة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                itemsIndexed(scopedExpenses.take(5), key = { _, it -> it.id }) { idx, exp ->
                    ExpenseSummaryRowCard(
                        expense = exp,
                        useArabicDigits = useArabic,
                        showHijri = settings.showHijriDate,
                        isHighlighted = exp.id == highlightedExpenseId,
                        onClick = { onOpenExpenseDetail(exp.id) },
                        modifier = Modifier.staggeredReveal(4 + idx, "dashboard")
                    )
                }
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
    val reduceMotion = LocalReduceMotion.current
    val highlightAlpha = remember(expense.id) { Animatable(0f) }
    LaunchedEffect(isHighlighted) {
        if (isHighlighted && !reduceMotion) {
            highlightAlpha.snapTo(0.15f)
            highlightAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 1200, easing = MotionTokens.LuxuryEasing)
            )
        }
    }
    val interactionSource = remember { MutableInteractionSource() }
    val surfaceColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surface,
        animationSpec = tween(MotionTokens.FastMs),
        label = "rowSurface"
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary.copy(alpha = highlightAlpha.value))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(CategoryIconMapper.iconFor(expense.itemName), fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(expense.itemName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${expense.beneficiary} • ${DateTimeUtils.formatOfficialArabicDate(expense.spentAt, useArabicDigits)}" +
                                if (showHijri) " (${DateTimeUtils.formatHijriDate(expense.spentAt)})" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (expense.daysSinceLast != null && expense.daysSinceLast >= 1) {
                            Text(
                                text = "⚡ منذ ${MoneyUtils.formatCount(expense.daysSinceLast, useArabicDigits)} يوم",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = MoneyUtils.formatAmount(expense.amountMinor, useArabicDigits),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
