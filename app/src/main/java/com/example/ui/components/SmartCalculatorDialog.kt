package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.ui.icons.AppIcons
import kotlin.math.abs

object SmartCalculatorEvaluator {
    fun evaluate(rawExpression: String): Double? {
        val cleaned = DateTimeUtils.toLatinDigits(rawExpression)
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .replace("،", "")
            .replace(" ", "")
            .trimEnd('+', '-', '*', '/', '.')
        if (cleaned.isBlank()) return null

        val tokens = tokenize(cleaned) ?: return null
        if (tokens.isEmpty()) return null
        var idx = 0

        fun parsePrimary(): Double? {
            if (idx >= tokens.size) return null
            val tok = tokens[idx]
            return when {
                tok == "+" -> {
                    idx++
                    parsePrimary()
                }
                tok == "-" -> {
                    idx++
                    parsePrimary()?.let { -it }
                }
                else -> {
                    val v = tok.toDoubleOrNull() ?: return null
                    idx++
                    if (idx < tokens.size && tokens[idx] == "%") {
                        idx++
                        v / 100.0
                    } else v
                }
            }
        }

        fun parseTerm(): Double? {
            var left = parsePrimary() ?: return null
            while (idx < tokens.size && (tokens[idx] == "*" || tokens[idx] == "/")) {
                val op = tokens[idx++]
                val right = parsePrimary() ?: return null
                left = if (op == "*") {
                    left * right
                } else {
                    if (abs(right) < 1e-12) return null
                    left / right
                }
            }
            return left
        }

        fun parseExpr(): Double? {
            var left = parseTerm() ?: return null
            while (idx < tokens.size && (tokens[idx] == "+" || tokens[idx] == "-")) {
                val op = tokens[idx++]
                val right = parseTerm() ?: return null
                left = if (op == "+") left + right else left - right
            }
            return left
        }

        val result = parseExpr() ?: return null
        return if (result.isFinite()) result else null
    }

    fun formatCleanNumber(value: Double): String {
        val rounded = (value * 100.0).let { kotlin.math.round(it) } / 100.0
        return if (abs(rounded - rounded.toLong().toDouble()) < 1e-6) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    private fun tokenize(expr: String): List<String>? {
        val out = mutableListOf<String>()
        val numBuf = StringBuilder()
        for (ch in expr) {
            when {
                ch.isDigit() || ch == '.' -> numBuf.append(ch)
                ch in charArrayOf('+', '-', '*', '/', '%') -> {
                    if (numBuf.isNotEmpty()) {
                        out.add(numBuf.toString())
                        numBuf.clear()
                    }
                    out.add(ch.toString())
                }
                else -> return null
            }
        }
        if (numBuf.isNotEmpty()) out.add(numBuf.toString())
        return out
    }
}

@Composable
fun SmartCalculatorDialog(
    initialAmountText: String = "",
    useArabicDigits: Boolean = false,
    applyButtonLabel: String = "استخدام المبلغ",
    onDismiss: () -> Unit,
    onApplyAmount: (Double) -> Unit
) {
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var expression by remember(initialAmountText) {
        mutableStateOf(
            DateTimeUtils.toLatinDigits(initialAmountText)
                .filter { it.isDigit() || it == '.' }
        )
    }
    var copiedFeedback by remember { mutableStateOf(false) }

    val evaluated = remember(expression) { SmartCalculatorEvaluator.evaluate(expression) }
    val displayResult = remember(evaluated, useArabicDigits) {
        if (evaluated == null) {
            "0"
        } else {
            val minor = MoneyUtils.toMinorUnits(evaluated.coerceAtLeast(0.0))
            if (evaluated < 0) "-${MoneyUtils.formatNumber(MoneyUtils.toMinorUnits(-evaluated), useArabicDigits)}"
            else MoneyUtils.formatNumber(minor, useArabicDigits)
        }
    }

    fun tapHaptic() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        sound?.play(SoundEvent.TAP)
        copiedFeedback = false
    }

    fun appendToken(token: String) {
        tapHaptic()
        val ops = setOf("+", "-", "×", "÷")
        when {
            token == "C" -> expression = ""
            token == "⌫" -> if (expression.isNotEmpty()) expression = expression.dropLast(1)
            token == "=" -> {
                if (evaluated != null) {
                    expression = SmartCalculatorEvaluator.formatCleanNumber(evaluated)
                }
            }
            token in ops -> {
                if (expression.isEmpty()) {
                    if (token == "-") expression = "-"
                } else if (expression.last().toString() in ops) {
                    expression = expression.dropLast(1) + token
                } else {
                    expression += token
                }
            }
            token == "%" -> {
                if (expression.isNotEmpty() && expression.last().isDigit()) {
                    expression += "%"
                }
            }
            token == "." -> {
                val lastSegment = expression.split('+', '-', '×', '÷').lastOrNull().orEmpty()
                if (!lastSegment.contains('.')) {
                    expression += if (lastSegment.isEmpty()) "0." else "."
                }
            }
            else -> {
                expression += token
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("smart_calculator_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "آلة حاسبة سريعة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "احسب المبلغ واعتمد النتيجة مباشرة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق الآلة الحاسبة")
                    }
                }

                // Display panel
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = expression.ifBlank { "0" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.testTag("calc_expression_text")
                        )
                        Text(
                            text = "$displayResult ر.ي",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("calc_result_text")
                        )
                    }
                }

                val rows = listOf(
                    listOf("C", "⌫", "%", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "-"),
                    listOf("1", "2", "3", "+"),
                    listOf("00", "0", ".", "=")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { key ->
                                val isEquals = key == "="
                                val isClear = key == "C" || key == "⌫"
                                val isOp = key in setOf("+", "-", "×", "÷", "%")
                                val bg = when {
                                    isEquals -> MaterialTheme.colorScheme.primary
                                    isClear -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                    isOp -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
                                }
                                val fg = when {
                                    isEquals -> MaterialTheme.colorScheme.onPrimary
                                    isClear -> MaterialTheme.colorScheme.onErrorContainer
                                    isOp -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = bg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { appendToken(key) }
                                        .testTag("calc_btn_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            fontSize = if (key == "00") 16.sp else 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clean = evaluated?.let { SmartCalculatorEvaluator.formatCleanNumber(it.coerceAtLeast(0.0)) } ?: "0"
                            clipboard.setText(AnnotatedString(clean))
                            copiedFeedback = true
                            sound?.play(SoundEvent.TAP)
                        },
                        enabled = evaluated != null && evaluated >= 0.0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            if (copiedFeedback) Icons.Default.Check else AppIcons.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(if (copiedFeedback) "تم النسخ" else "نسخ", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val valPositive = (evaluated ?: 0.0).coerceAtLeast(0.0)
                            if (valPositive > 0.0) {
                                sound?.play(SoundEvent.TAP)
                                onApplyAmount(valPositive)
                            }
                        },
                        enabled = evaluated != null && evaluated > 0.0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp)
                            .testTag("calc_apply_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(applyButtonLabel, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
