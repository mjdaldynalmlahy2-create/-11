package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.MoneyUtils
import com.example.domain.MonthSummary
import com.example.ui.theme.MotionTokens
import com.example.ui.viewmodel.ChartKind
import kotlin.math.roundToInt

val ChartPalette = listOf(
    Color(0xFF2563EB),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFF8B5CF6),
    Color(0xFFEC4899),
    Color(0xFF06B6D4),
    Color(0xFFF97316),
    Color(0xFF14B8A6),
    Color(0xFF64748B)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveExpenseChart(
    slices: List<Pair<String, Long>>,
    chartKind: ChartKind,
    useArabicDigits: Boolean,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 280.dp
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current

    if (slices.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("لا توجد بيانات كافية للرسم البياني", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    var selectedIndex by remember(slices) { mutableIntStateOf(-1) }
    val total = slices.sumOf { it.second }.coerceAtLeast(1L)
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 720, easing = MotionTokens.LuxuryEasing),
        label = "chartAnim"
    )
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selectedIndex in slices.indices) {
            val (selLabel, selAmt) = slices[selectedIndex]
            val selColor = ChartPalette[selectedIndex % ChartPalette.size]
            val selPct = (selAmt.toDouble() / total.toDouble()) * 100.0
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = selColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, selColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = selColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${MoneyUtils.formatAmount(selAmt, useArabicDigits)} (${"%.1f".format(selPct)}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .testTag("reports_chart_canvas"),
            contentAlignment = Alignment.Center
        ) {
            when (chartKind) {
                ChartKind.DONUT, ChartKind.PIE -> {
                    val isDonut = chartKind == ChartKind.DONUT
                    Canvas(modifier = Modifier.size(chartHeight - 24.dp)) {
                        val diameter = size.minDimension
                        val strokeW = if (isDonut) diameter * 0.23f else diameter / 2f
                        var startAngle = -90f
                        slices.forEachIndexed { idx, (_, value) ->
                            val sweep = (value.toFloat() / total.toFloat()) * 360f * animProgress
                            val baseColor = ChartPalette[idx % ChartPalette.size]
                            val isSel = idx == selectedIndex
                            val drawColor = if (selectedIndex >= 0 && !isSel) baseColor.copy(alpha = 0.42f) else baseColor
                            if (isDonut) {
                                drawArc(
                                    color = drawColor,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = Offset(strokeW / 2f, strokeW / 2f),
                                    size = Size(diameter - strokeW, diameter - strokeW),
                                    style = Stroke(
                                        width = if (isSel) strokeW * 1.15f else strokeW,
                                        cap = StrokeCap.Butt
                                    )
                                )
                            } else {
                                val pad = if (isSel) -5f else 0f
                                drawArc(
                                    color = drawColor,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 1f).coerceAtLeast(1f),
                                    useCenter = true,
                                    topLeft = Offset(pad, pad),
                                    size = Size(diameter - pad * 2f, diameter - pad * 2f)
                                )
                            }
                            startAngle += sweep
                        }
                    }
                    if (isDonut) {
                        val focus = if (selectedIndex in slices.indices) slices[selectedIndex] else null
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 36.dp)
                        ) {
                            Text(
                                text = focus?.first ?: "الإجمالي",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = MoneyUtils.formatAmount(focus?.second ?: total, useArabicDigits),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                ChartKind.BAR -> {
                    val maxVal = slices.maxOf { it.second }.coerceAtLeast(1L)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                    ) {
                        // Subtle horizontal gridlines at 25%, 50%, 75%, 100%
                        listOf(0f, 0.25f, 0.5f, 0.75f).forEach { lvl ->
                            val yLine = size.height * lvl
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, yLine),
                                end = Offset(size.width, yLine),
                                strokeWidth = 1.5f,
                                pathEffect = dashEffect
                            )
                        }
                        val barCount = slices.size.coerceAtLeast(1)
                        val slotW = size.width / barCount
                        val barW = (slotW * 0.56f).coerceAtMost(54f)
                        slices.forEachIndexed { idx, (_, value) ->
                            val frac = (value.toFloat() / maxVal.toFloat()) * animProgress
                            val barH = (size.height * frac).coerceAtLeast(4f)
                            val x = idx * slotW + (slotW - barW) / 2f
                            val y = size.height - barH
                            val baseColor = ChartPalette[idx % ChartPalette.size]
                            val isSel = idx == selectedIndex
                            val alpha = if (selectedIndex >= 0 && !isSel) 0.4f else 1f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(baseColor.copy(alpha = alpha), baseColor.copy(alpha = alpha * 0.68f)),
                                    startY = y,
                                    endY = size.height
                                ),
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(14f, 14f)
                            )
                        }
                    }
                }
                ChartKind.LINE -> {
                    val maxVal = slices.maxOf { it.second }.coerceAtLeast(1L)
                    val lineColor = MaterialTheme.colorScheme.primary
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        listOf(0f, 0.33f, 0.66f, 1f).forEach { lvl ->
                            val yLine = size.height * lvl
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, yLine),
                                end = Offset(size.width, yLine),
                                strokeWidth = 1.5f,
                                pathEffect = dashEffect
                            )
                        }
                        if (slices.size == 1) {
                            drawCircle(lineColor, radius = 14f, center = Offset(size.width / 2f, size.height / 2f))
                            return@Canvas
                        }
                        val points = slices.mapIndexed { idx, (_, value) ->
                            val x = (idx.toFloat() / (slices.size - 1).toFloat()) * size.width
                            val y = size.height - ((value.toFloat() / maxVal.toFloat()) * size.height * animProgress)
                            Offset(x, y)
                        }
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 0 until points.lastIndex) {
                                val p0 = points[i]
                                val p1 = points[i + 1]
                                val ctrlX = (p0.x + p1.x) / 2f
                                cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                            }
                        }
                        val areaPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, size.height)
                            lineTo(points.first().x, size.height)
                            close()
                        }
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                                startY = 0f,
                                endY = size.height
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        points.forEachIndexed { idx, pt ->
                            val isSel = idx == selectedIndex
                            val ptColor = ChartPalette[idx % ChartPalette.size]
                            drawCircle(color = Color.White, radius = if (isSel) 15f else 11f, center = pt)
                            drawCircle(color = ptColor, radius = if (isSel) 11f else 7.5f, center = pt)
                        }
                    }
                }
                ChartKind.POLAR -> {
                    val maxVal = slices.maxOf { it.second }.coerceAtLeast(1L)
                    Canvas(modifier = Modifier.size(chartHeight - 24.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension / 2f
                        // Concentric reference rings
                        listOf(0.35f, 0.68f, 1f).forEach { ringFrac ->
                            drawCircle(
                                color = gridColor,
                                radius = maxR * ringFrac,
                                center = center,
                                style = Stroke(width = 1.5f, pathEffect = dashEffect)
                            )
                        }
                        val angleStep = 360f / slices.size
                        slices.forEachIndexed { idx, (_, value) ->
                            val r = ((value.toFloat() / maxVal.toFloat()) * maxR * animProgress).coerceAtLeast(10f)
                            val startAngle = -90f + idx * angleStep
                            val baseColor = ChartPalette[idx % ChartPalette.size]
                            val isSel = idx == selectedIndex
                            val alpha = if (selectedIndex >= 0 && !isSel) 0.35f else 0.86f
                            drawArc(
                                color = baseColor.copy(alpha = alpha),
                                startAngle = startAngle,
                                sweepAngle = (angleStep - 2f).coerceAtLeast(4f),
                                useCenter = true,
                                topLeft = Offset(center.x - r, center.y - r),
                                size = Size(r * 2f, r * 2f)
                            )
                        }
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            slices.forEachIndexed { idx, (label, value) ->
                val pct = ((value.toDouble() / total.toDouble()) * 100.0).roundToInt()
                val isSelected = idx == selectedIndex
                val color = ChartPalette[idx % ChartPalette.size]
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) color.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = if (isSelected) BorderStroke(1.dp, color.copy(alpha = 0.45f)) else null,
                    modifier = Modifier.clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sound?.play(SoundEvent.TAP)
                        selectedIndex = if (selectedIndex == idx) -1 else idx
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "$label ($pct%)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniDonutChart(
    slices: List<Pair<String, Long>>,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.second }.coerceAtLeast(1L)
    Canvas(modifier = modifier) {
        if (slices.isEmpty()) {
            drawArc(
                color = Color.Gray.copy(alpha = 0.25f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = size.minDimension * 0.22f)
            )
            return@Canvas
        }
        val stroke = size.minDimension * 0.22f
        var start = -90f
        slices.forEachIndexed { idx, (_, value) ->
            val sweep = (value.toFloat() / total.toFloat()) * 360f
            drawArc(
                color = ChartPalette[idx % ChartPalette.size],
                startAngle = start,
                sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                useCenter = false,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.minDimension - stroke, size.minDimension - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            start += sweep
        }
    }
}

enum class MonthlyChartStyle(val arabicLabel: String) {
    COLUMNS("أعمدة"),
    LINE("منحنى"),
    DONUT("دائري"),
    BARS("أشرطة")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnhancedMonthlySpendingView(
    months: List<MonthSummary>,
    useArabicDigits: Boolean,
    modifier: Modifier = Modifier
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    if (months.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(100.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "لا توجد أشهر مسجلة لهذا البند بعد",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var chartStyle by remember { mutableStateOf(MonthlyChartStyle.COLUMNS) }
    var selectedIdx by remember(months) { mutableIntStateOf(-1) }

    val totalAllMinor = months.sumOf { it.totalMinor }.coerceAtLeast(1L)
    val avgMonthlyMinor = totalAllMinor / months.size.coerceAtLeast(1)
    val peakMonth = months.maxByOrNull { it.totalMinor }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 680, easing = MotionTokens.LuxuryEasing),
        label = "monthlyChartAnim"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Style Switcher Pills
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MonthlyChartStyle.entries.forEach { style ->
                val selected = chartStyle == style
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                    border = if (selected) BorderStroke(1.dp, primary) else null,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            sound?.play(SoundEvent.TAP)
                            chartStyle = style
                        }
                        .testTag("monthly_chart_style_${style.name}")
                ) {
                    Text(
                        text = style.arabicLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Compact Monthly KPI Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text("المتوسط الشهري", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = MoneyUtils.formatAmount(avgMonthlyMinor, useArabicDigits),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (peakMonth != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text("أعلى شهر (${peakMonth.label})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = MoneyUtils.formatAmount(peakMonth.totalMinor, useArabicDigits),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (selectedIdx in months.indices) {
            val sel = months[selectedIdx]
            val selColor = ChartPalette[selectedIdx % ChartPalette.size]
            val pct = (sel.totalMinor.toDouble() / totalAllMinor.toDouble()) * 100.0
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = selColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, selColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${sel.label} (${MoneyUtils.formatCount(sel.count, useArabicDigits)} عملية)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = selColor,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${MoneyUtils.formatAmount(sel.totalMinor, useArabicDigits)} (${"%.1f".format(pct)}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        when (chartStyle) {
            MonthlyChartStyle.COLUMNS -> {
                val maxVal = months.maxOf { it.totalMinor }.coerceAtLeast(1L)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .testTag("monthly_chart_canvas_COLUMNS")
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        listOf(0f, 0.33f, 0.66f).forEach { lvl ->
                            val yLine = size.height * lvl
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, yLine),
                                end = Offset(size.width, yLine),
                                strokeWidth = 1.5f,
                                pathEffect = dashEffect
                            )
                        }
                        val slotW = size.width / months.size.coerceAtLeast(1)
                        val barW = (slotW * 0.56f).coerceAtMost(48f)
                        months.forEachIndexed { idx, m ->
                            val frac = (m.totalMinor.toFloat() / maxVal.toFloat()) * animProgress
                            val barH = (size.height * frac).coerceAtLeast(6f)
                            val x = idx * slotW + (slotW - barW) / 2f
                            val y = size.height - barH
                            val col = ChartPalette[idx % ChartPalette.size]
                            val alpha = if (selectedIdx >= 0 && selectedIdx != idx) 0.38f else 1f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(col.copy(alpha = alpha), col.copy(alpha = alpha * 0.62f)),
                                    startY = y,
                                    endY = size.height
                                ),
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                }
            }

            MonthlyChartStyle.LINE -> {
                val maxVal = months.maxOf { it.totalMinor }.coerceAtLeast(1L)
                val lineList = months.reversed() // chronological left-to-right
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .testTag("monthly_chart_canvas_LINE")
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    ) {
                        listOf(0f, 0.33f, 0.66f, 1f).forEach { lvl ->
                            val yLine = size.height * lvl
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, yLine),
                                end = Offset(size.width, yLine),
                                strokeWidth = 1.5f,
                                pathEffect = dashEffect
                            )
                        }
                        if (lineList.size == 1) {
                            drawCircle(primary, radius = 14f, center = Offset(size.width / 2f, size.height / 2f))
                            return@Canvas
                        }
                        val points = lineList.mapIndexed { idx, m ->
                            val x = (idx.toFloat() / (lineList.size - 1).toFloat()) * size.width
                            val y = size.height - ((m.totalMinor.toFloat() / maxVal.toFloat()) * size.height * animProgress)
                            Offset(x, y)
                        }
                        val path = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 0 until points.lastIndex) {
                                val p0 = points[i]
                                val p1 = points[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }
                        val area = Path().apply {
                            addPath(path)
                            lineTo(points.last().x, size.height)
                            lineTo(points.first().x, size.height)
                            close()
                        }
                        drawPath(
                            path = area,
                            brush = Brush.verticalGradient(
                                colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
                                startY = 0f,
                                endY = size.height
                            )
                        )
                        drawPath(
                            path = path,
                            color = primary,
                            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        points.forEachIndexed { idx, pt ->
                            val origIdx = months.lastIndex - idx
                            val col = ChartPalette[origIdx % ChartPalette.size]
                            val isSel = origIdx == selectedIdx
                            drawCircle(Color.White, radius = if (isSel) 14f else 10f, center = pt)
                            drawCircle(col, radius = if (isSel) 10f else 6.5f, center = pt)
                        }
                    }
                }
            }

            MonthlyChartStyle.DONUT -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .testTag("monthly_chart_canvas_DONUT"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(185.dp)) {
                        val diameter = size.minDimension
                        val strokeW = diameter * 0.24f
                        var startAngle = -90f
                        months.forEachIndexed { idx, m ->
                            val sweep = (m.totalMinor.toFloat() / totalAllMinor.toFloat()) * 360f * animProgress
                            val col = ChartPalette[idx % ChartPalette.size]
                            val isSel = idx == selectedIdx
                            drawArc(
                                color = if (selectedIdx >= 0 && !isSel) col.copy(alpha = 0.36f) else col,
                                startAngle = startAngle,
                                sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                                size = Size(diameter - strokeW, diameter - strokeW),
                                style = Stroke(width = if (isSel) strokeW * 1.15f else strokeW, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                    val focus = if (selectedIdx in months.indices) months[selectedIdx] else null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 36.dp)
                    ) {
                        Text(
                            text = focus?.label ?: "الإجمالي",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = MoneyUtils.formatAmount(focus?.totalMinor ?: totalAllMinor, useArabicDigits),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }

            MonthlyChartStyle.BARS -> {
                MonthlyBarsComparisonView(
                    months = months,
                    useArabicDigits = useArabicDigits,
                    modifier = Modifier.testTag("monthly_chart_canvas_BARS")
                )
            }
        }

        if (chartStyle != MonthlyChartStyle.BARS) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                months.forEachIndexed { idx, m ->
                    val col = ChartPalette[idx % ChartPalette.size]
                    val isSel = selectedIdx == idx
                    val pct = ((m.totalMinor.toDouble() / totalAllMinor.toDouble()) * 100.0).roundToInt()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSel) col.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = if (isSel) BorderStroke(1.dp, col.copy(alpha = 0.45f)) else null,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                sound?.play(SoundEvent.TAP)
                                selectedIdx = if (selectedIdx == idx) -1 else idx
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(col)
                            )
                            Text(
                                text = "${m.label} ($pct%)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyBarsComparisonView(
    months: List<MonthSummary>,
    useArabicDigits: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        months.forEach { m ->
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${m.label} (${MoneyUtils.formatCount(m.count, useArabicDigits)})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = MoneyUtils.formatAmount(m.totalMinor, useArabicDigits),
                        style = MaterialTheme.typography.bodyMedium,
                        color = primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                AnimatedProgressFillBar(
                    fraction = m.barFraction.coerceIn(0.03f, 1f),
                    color = primary,
                    secondaryColor = secondary,
                    height = 10.dp
                )
            }
        }
    }
}

@Composable
fun CircularBudgetRing(
    percent: Int,
    modifier: Modifier = Modifier,
    ringColor: Color
) {
    val animPct by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100)) / 100f,
        animationSpec = tween(durationMillis = 680, easing = MotionTokens.LuxuryEasing),
        label = "ring"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = size.minDimension * 0.14f
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(size.minDimension - strokeW, size.minDimension - strokeW),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animPct,
                useCenter = false,
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(size.minDimension - strokeW, size.minDimension - strokeW),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = ringColor
        )
    }
}
