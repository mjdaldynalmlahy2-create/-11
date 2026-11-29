package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.common.MoneyUtils
import com.example.domain.MonthSummary
import com.example.ui.viewmodel.ChartKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
    val animProgress by animateFloatAsState(targetValue = 1f, animationSpec = tween(700), label = "chartAnim")

    Column(modifier = modifier.fillMaxWidth()) {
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
                        val strokeW = if (isDonut) diameter * 0.24f else diameter / 2f
                        var startAngle = -90f
                        slices.forEachIndexed { idx, (_, value) ->
                            val sweep = (value.toFloat() / total.toFloat()) * 360f * animProgress
                            val color = ChartPalette[idx % ChartPalette.size]
                            val isSel = idx == selectedIndex
                            if (isDonut) {
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = Offset(strokeW / 2f, strokeW / 2f),
                                    size = Size(diameter - strokeW, diameter - strokeW),
                                    style = Stroke(width = if (isSel) strokeW * 1.12f else strokeW)
                                )
                            } else {
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 1f).coerceAtLeast(1f),
                                    useCenter = true,
                                    topLeft = Offset(if (isSel) -4f else 0f, if (isSel) -4f else 0f),
                                    size = Size(diameter, diameter)
                                )
                            }
                            startAngle += sweep
                        }
                    }
                    if (isDonut) {
                        val focus = if (selectedIndex in slices.indices) slices[selectedIndex] else null
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                                fontWeight = FontWeight.Bold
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
                        val barCount = slices.size.coerceAtLeast(1)
                        val slotW = size.width / barCount
                        val barW = (slotW * 0.56f).coerceAtMost(48f)
                        slices.forEachIndexed { idx, (_, value) ->
                            val frac = (value.toFloat() / maxVal.toFloat()) * animProgress
                            val barH = size.height * frac
                            val x = idx * slotW + (slotW - barW) / 2f
                            val y = size.height - barH
                            drawRoundRect(
                                color = ChartPalette[idx % ChartPalette.size],
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(12f, 12f)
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
                        if (slices.size == 1) {
                            drawCircle(lineColor, radius = 14f, center = Offset(size.width / 2f, size.height / 2f))
                            return@Canvas
                        }
                        val path = Path()
                        val points = slices.mapIndexed { idx, (_, value) ->
                            val x = (idx.toFloat() / (slices.size - 1).toFloat()) * size.width
                            val y = size.height - ((value.toFloat() / maxVal.toFloat()) * size.height * animProgress)
                            Offset(x, y)
                        }
                        points.forEachIndexed { idx, pt ->
                            if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        drawPath(path = path, color = lineColor, style = Stroke(width = 6f, cap = StrokeCap.Round))
                        points.forEachIndexed { idx, pt ->
                            drawCircle(color = ChartPalette[idx % ChartPalette.size], radius = 10f, center = pt)
                        }
                    }
                }
                ChartKind.POLAR -> {
                    val maxVal = slices.maxOf { it.second }.coerceAtLeast(1L)
                    Canvas(modifier = Modifier.size(chartHeight - 24.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension / 2f
                        val angleStep = 360f / slices.size
                        slices.forEachIndexed { idx, (_, value) ->
                            val r = (value.toFloat() / maxVal.toFloat()) * maxR * animProgress
                            val startAngle = -90f + idx * angleStep
                            drawArc(
                                color = ChartPalette[idx % ChartPalette.size].copy(alpha = 0.85f),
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

        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            slices.forEachIndexed { idx, (label, value) ->
                val pct = ((value.toDouble() / total.toDouble()) * 100.0).roundToInt()
                val isSelected = idx == selectedIndex
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) ChartPalette[idx % ChartPalette.size].copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.clickable {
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
                                .background(ChartPalette[idx % ChartPalette.size])
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "$label ($pct%)",
                            style = MaterialTheme.typography.labelMedium,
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
        val stroke = size.minDimension * 0.24f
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
                style = Stroke(width = stroke)
            )
            start += sweep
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
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        months.forEach { m ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(m.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        MoneyUtils.formatAmount(m.totalMinor, useArabicDigits),
                        style = MaterialTheme.typography.bodyMedium,
                        color = primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(m.barFraction.coerceIn(0.03f, 1f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(primary)
                    )
                }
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
    val animPct by animateFloatAsState(targetValue = (percent.coerceIn(0, 100)) / 100f, label = "ring")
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
            text = "${percent}%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = ringColor
        )
    }
}
