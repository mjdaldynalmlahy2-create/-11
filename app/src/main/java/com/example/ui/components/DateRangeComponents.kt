package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.audio.ModalSoundEffect
import com.example.core.common.DateTimeUtils
import com.example.ui.viewmodel.DateRangeFilter

@Composable
fun DateRangeScopeChip(
    dateRange: DateRangeFilter,
    useArabicDigits: Boolean,
    onOpenPicker: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    fillWidth: Boolean = false
) {
    val active = dateRange.isActive
    val bgColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val fgColor = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = if (active) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = border,
        modifier = (if (fillWidth) modifier.fillMaxWidth() else modifier)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpenPicker() }
            .testTag("date_range_chip")
    ) {
        Row(
            modifier = Modifier.padding(
                start = 10.dp,
                end = if (active) 4.dp else 10.dp,
                top = 6.dp,
                bottom = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.DateRange,
                contentDescription = "تحديد التاريخ من وإلى",
                tint = fgColor,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = when {
                    active -> dateRange.formatLabel(useArabicDigits)
                    compact -> "من - إلى"
                    else -> "تحديد التاريخ (من - إلى)"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (fillWidth) Modifier.weight(1f) else Modifier
            )
            if (active) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("date_range_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "مسح نطاق التاريخ",
                        tint = fgColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeFilterDialog(
    initialRange: DateRangeFilter,
    useArabicDigits: Boolean,
    onApply: (startMillis: Long?, endMillis: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalSoundEffect()

    var fromText by remember(initialRange) {
        mutableStateOf(initialRange.startMillis?.let { DateTimeUtils.formatIsoDate(it) } ?: "")
    }
    var toText by remember(initialRange) {
        mutableStateOf(initialRange.endMillis?.let { DateTimeUtils.formatIsoDate(it) } ?: "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pickingForStart by remember { mutableStateOf<Boolean?>(null) }

    val parsedFrom = remember(fromText) {
        if (fromText.isBlank()) null else DateTimeUtils.parseSmartDate(fromText)
    }
    val parsedTo = remember(toText) {
        if (toText.isBlank()) null else DateTimeUtils.parseSmartDate(toText)
    }

    val now = remember { System.currentTimeMillis() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تحديد التاريخ (من - إلى)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اختر نطاقاً جاهزاً أو حدد تاريخ البداية والنهاية:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Quick Range Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val iso = DateTimeUtils.formatIsoDate(now)
                            fromText = iso
                            toText = iso
                            errorMsg = null
                        },
                        label = { Text("اليوم") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            fromText = DateTimeUtils.formatIsoDate(now - 6L * 86_400_000L)
                            toText = DateTimeUtils.formatIsoDate(now)
                            errorMsg = null
                        },
                        label = { Text("آخر ٧ أيام") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            fromText = DateTimeUtils.formatIsoDate(DateTimeUtils.startOfMonthMillis(now, 0))
                            toText = DateTimeUtils.formatIsoDate(now)
                            errorMsg = null
                        },
                        label = { Text("هذا الشهر") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            fromText = DateTimeUtils.formatIsoDate(DateTimeUtils.startOfMonthMillis(now, -1))
                            toText = DateTimeUtils.formatIsoDate(DateTimeUtils.endOfMonthMillis(now, -1))
                            errorMsg = null
                        },
                        label = { Text("الشهر الماضي") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            fromText = DateTimeUtils.formatIsoDate(DateTimeUtils.startOfMonthMillis(now, -2))
                            toText = DateTimeUtils.formatIsoDate(now)
                            errorMsg = null
                        },
                        label = { Text("آخر ٣ أشهر") }
                    )
                }

                // From Date
                OutlinedTextField(
                    value = fromText,
                    onValueChange = {
                        fromText = it
                        errorMsg = null
                    },
                    label = { Text("من تاريخ") },
                    placeholder = { Text("YYYY-MM-DD أو 1/12/2026") },
                    singleLine = true,
                    supportingText = {
                        val preview = when {
                            fromText.isBlank() -> "اختياري — من أقدم عملية"
                            parsedFrom != null -> DateTimeUtils.formatOfficialArabicDate(parsedFrom, useArabicDigits)
                            else -> "صيغة غير واضحة (مثال: 2026-12-01)"
                        }
                        Text(preview)
                    },
                    isError = fromText.isNotBlank() && parsedFrom == null,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (fromText.isNotBlank()) {
                                IconButton(onClick = {
                                    fromText = ""
                                    errorMsg = null
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح تاريخ البداية")
                                }
                            }
                            IconButton(
                                onClick = { pickingForStart = true },
                                modifier = Modifier.testTag("date_range_from_calendar")
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = "اختيار من التقويم")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("date_range_from_input")
                )

                // To Date
                OutlinedTextField(
                    value = toText,
                    onValueChange = {
                        toText = it
                        errorMsg = null
                    },
                    label = { Text("إلى تاريخ") },
                    placeholder = { Text("YYYY-MM-DD أو 13/12/2026") },
                    singleLine = true,
                    supportingText = {
                        val preview = when {
                            toText.isBlank() -> "اختياري — حتى أحدث عملية"
                            parsedTo != null -> DateTimeUtils.formatOfficialArabicDate(parsedTo, useArabicDigits)
                            else -> "صيغة غير واضحة (مثال: 2026-12-13)"
                        }
                        Text(preview)
                    },
                    isError = toText.isNotBlank() && parsedTo == null,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (toText.isNotBlank()) {
                                IconButton(onClick = {
                                    toText = ""
                                    errorMsg = null
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح تاريخ النهاية")
                                }
                            }
                            IconButton(
                                onClick = { pickingForStart = false },
                                modifier = Modifier.testTag("date_range_to_calendar")
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = "اختيار من التقويم")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("date_range_to_input")
                )

                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sInvalid = fromText.isNotBlank() && parsedFrom == null
                    val eInvalid = toText.isNotBlank() && parsedTo == null
                    if (sInvalid || eInvalid) {
                        errorMsg = "⚠️ يرجى إدخال تاريخ صحيح مثل 2026-12-01 أو اختياره من التقويم"
                    } else {
                        onApply(parsedFrom, parsedTo)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("date_range_apply_button")
            ) {
                Text("تطبيق")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (fromText.isNotBlank() || toText.isNotBlank() || initialRange.isActive) {
                    TextButton(
                        onClick = {
                            onApply(null, null)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("date_range_dialog_clear_button")
                    ) {
                        Text("مسح")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("إلغاء")
                }
            }
        }
    )

    pickingForStart?.let { isStart ->
        val seedLocal = if (isStart) parsedFrom ?: now else parsedTo ?: parsedFrom ?: now
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateTimeUtils.localMillisToUtcPickerMillis(seedLocal)
        )
        DatePickerDialog(
            onDismissRequest = { pickingForStart = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { utcMillis ->
                        val localNoon = DateTimeUtils.utcPickerMillisToLocalNoon(utcMillis)
                        val iso = DateTimeUtils.formatIsoDate(localNoon)
                        if (isStart) fromText = iso else toText = iso
                        errorMsg = null
                    }
                    pickingForStart = null
                }) {
                    Text("اختيار")
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingForStart = null }) {
                    Text("إلغاء")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
