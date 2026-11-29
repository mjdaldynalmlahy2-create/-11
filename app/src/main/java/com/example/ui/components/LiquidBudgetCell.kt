package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.MoneyUtils
import com.example.domain.BudgetHealthStatus
import com.example.domain.ItemBudgetEvaluation
import com.example.ui.theme.AppThemes
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun LiquidBudgetCell(
    evaluation: ItemBudgetEvaluation,
    useArabicDigits: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f) == 0f
        }.getOrDefault(false)
    }

    val wavePhase = if (reducedMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "liquidWave")
        val anim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "phase"
        )
        anim
    }

    val liquidColor = when (evaluation.status) {
        BudgetHealthStatus.SAFE -> AppThemes.SafeGreen
        BudgetHealthStatus.WARNING -> AppThemes.WarnAmber
        BudgetHealthStatus.DANGER -> AppThemes.DangerRed
    }

    val bgTint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val shape = RoundedCornerShape(12.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(shape)
                .background(bgTint)
                .border(1.dp, liquidColor.copy(alpha = 0.4f), shape)
                .testTag("liquid_budget_cell_${evaluation.itemKey}"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fillW = size.width * evaluation.liquidFraction.coerceIn(0.05f, 1f)
                val waveAmp = if (reducedMotion) 0f else 4.dp.toPx()

                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(fillW, 0f)
                    val steps = 14
                    for (i in 0..steps) {
                        val y = (i.toFloat() / steps.toFloat()) * size.height
                        val offset = sin(wavePhase + i * 0.7f) * waveAmp
                        lineTo((fillW + offset).coerceIn(0f, size.width), y)
                    }
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path = path, color = liquidColor.copy(alpha = 0.28f))

                // 3 overflow drops when budget exceeded (>100%)
                if (evaluation.status == BudgetHealthStatus.DANGER) {
                    val dropRadius = 4.dp.toPx()
                    val dropCenters = listOf(0.86f, 0.91f, 0.96f)
                    dropCenters.forEachIndexed { idx, xFrac ->
                        val dy = if (reducedMotion) 0.5f else ((wavePhase / (2f * PI.toFloat()) + idx * 0.33f) % 1f)
                        drawCircle(
                            color = AppThemes.DangerRed,
                            radius = dropRadius,
                            center = Offset(size.width * xFrac, size.height * (0.2f + dy * 0.65f))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = evaluation.statusText(useArabicDigits),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (evaluation.status == BudgetHealthStatus.DANGER) AppThemes.DangerRed else MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${MoneyUtils.formatCount(evaluation.percent, useArabicDigits)}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = liquidColor
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "/ ${MoneyUtils.formatNumber(evaluation.effectiveBudgetMinor, useArabicDigits)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
