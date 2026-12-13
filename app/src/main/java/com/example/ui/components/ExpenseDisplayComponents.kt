package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.ExpenseDisplayMode
import com.example.core.common.MoneyUtils
import com.example.core.database.ExpenseEntity
import com.example.core.database.SyncState
import com.example.ui.theme.AppThemes
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionTokens
import com.example.ui.icons.AppIcons

@Composable
fun ExpenseDisplayModeBar(
    currentMode: ExpenseDisplayMode,
    onModeChange: (ExpenseDisplayMode) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    compactIconOnly: Boolean = false
) {
    val items = listOf(
        Triple(ExpenseDisplayMode.GRID, AppIcons.GridView, "view_mode_grid"),
        Triple(ExpenseDisplayMode.MEDIUM_GRID, AppIcons.ViewModule, "view_mode_medium_grid"),
        Triple(ExpenseDisplayMode.DETAILED_LIST, AppIcons.ViewList, "view_mode_detailed_list")
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        shape = RoundedCornerShape(if (compactIconOnly) 12.dp else 16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = (if (compactIconOnly) modifier else modifier.fillMaxWidth())
            .testTag("expense_display_mode_bar")
    ) {
        if (compactIconOnly) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (mode, icon, tag) ->
                    val selected = mode == currentMode
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(MotionTokens.FastMs),
                        label = "displayModeCompactBg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(MotionTokens.FastMs),
                        label = "displayModeCompactFg"
                    )
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .size(width = 32.dp, height = 32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onModeChange(mode) }
                            .testTag(tag)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.arabicLabel,
                                tint = fgColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (mode, icon, tag) ->
                    val selected = mode == currentMode
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(MotionTokens.FastMs),
                        label = "displayModeBg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(MotionTokens.FastMs),
                        label = "displayModeFg"
                    )
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = if (compact) 40.dp else 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onModeChange(mode) }
                            .testTag(tag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.arabicLabel,
                                tint = fgColor,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = mode.arabicLabel,
                                color = fgColor,
                                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
fun ExpenseGridTileCard(
    expense: ExpenseEntity,
    useArabicDigits: Boolean,
    isHighlighted: Boolean = false,
    isSelected: Boolean = false,
    multiSelectMode: Boolean = false,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val borderStroke = when {
        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        isHighlighted -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = borderStroke,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .testTag("expense_grid_card_${expense.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconBadge(
                    itemName = expense.itemName,
                    categoryGroup = expense.categoryGroup,
                    size = 40.dp,
                    shape = CircleShape
                )
                if (multiSelectMode && onCheckedChange != null) {
                    Checkbox(checked = isSelected, onCheckedChange = onCheckedChange)
                } else if (expense.syncState != SyncState.SYNCED) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AppThemes.WarnAmber)
                    )
                }
            }

            Text(
                text = expense.itemName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (expense.categoryGroup.isNotBlank()) {
                Text(
                    text = expense.categoryGroup,
                    style = MaterialTheme.typography.labelSmall,
                    color = CategoryIconMapper.visualFor(expense.itemName, expense.categoryGroup).accentColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
            ) {
                Text(
                    text = MoneyUtils.formatAmount(expense.amountMinor, useArabicDigits),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Text(
                text = "${expense.beneficiary} • ${DateTimeUtils.formatIsoDate(expense.spentAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ExpenseMediumGridCard(
    expense: ExpenseEntity,
    useArabicDigits: Boolean,
    showHijri: Boolean,
    canEdit: Boolean = false,
    isHighlighted: Boolean = false,
    isSelected: Boolean = false,
    multiSelectMode: Boolean = false,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val borderStroke = when {
        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        isHighlighted -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = borderStroke,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .testTag("expense_medium_grid_card_${expense.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconBadge(
                    itemName = expense.itemName,
                    categoryGroup = expense.categoryGroup,
                    size = 42.dp,
                    shape = RoundedCornerShape(12.dp)
                )
                when {
                    multiSelectMode && onCheckedChange != null -> {
                        Checkbox(checked = isSelected, onCheckedChange = onCheckedChange)
                    }
                    canEdit && onEditClick != null -> {
                        IconButton(onClick = onEditClick, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "تعديل ${expense.itemName}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    expense.daysSinceLast != null && expense.daysSinceLast >= 1 -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${MoneyUtils.formatCount(expense.daysSinceLast, useArabicDigits)} ي",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = expense.itemName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (expense.categoryGroup.isNotBlank()) {
                    val catColor = CategoryIconMapper.visualFor(expense.itemName, expense.categoryGroup).accentColor
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = catColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = expense.categoryGroup,
                            style = MaterialTheme.typography.labelSmall,
                            color = catColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = expense.beneficiary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                if (expense.notes.isNotBlank()) {
                    Icon(
                        AppIcons.NoteAlt,
                        contentDescription = "يحتوي ملاحظة",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (expense.notes.isNotBlank()) {
                Text(
                    text = expense.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = MoneyUtils.formatAmount(expense.amountMinor, useArabicDigits),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = DateTimeUtils.formatOfficialArabicDate(expense.spentAt, useArabicDigits) +
                        if (showHijri) " • ${DateTimeUtils.formatHijriDate(expense.spentAt)}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ExpenseDetailedListCard(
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
        label = "detailedRowSurface"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .testTag("expense_detailed_card_${expense.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary.copy(alpha = highlightAlpha.value))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        CategoryIconBadge(
                            itemName = expense.itemName,
                            categoryGroup = expense.categoryGroup,
                            size = 46.dp,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = expense.itemName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (expense.categoryGroup.isNotBlank()) {
                                    val catColor = CategoryIconMapper.visualFor(expense.itemName, expense.categoryGroup).accentColor
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = catColor.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = expense.categoryGroup,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = catColor,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = expense.beneficiary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                if (expense.createdByName.isNotBlank()) {
                                    Text(
                                        text = "بواسطة ${expense.createdByName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = MoneyUtils.formatAmount(expense.amountMinor, useArabicDigits),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (expense.syncState != SyncState.SYNCED) {
                            Text(
                                text = "بانتظار المزامنة",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppThemes.WarnAmber
                            )
                        }
                    }
                }

                if (expense.notes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "📝 ${expense.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            AppIcons.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = DateTimeUtils.formatOfficialArabicDate(expense.spentAt, useArabicDigits) +
                                " • ${DateTimeUtils.formatTime12Hour(expense.createdAt, useArabicDigits)}" +
                                if (showHijri) " (${DateTimeUtils.formatHijriDate(expense.spentAt)})" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (expense.daysSinceLast != null && expense.daysSinceLast >= 1) {
                        Text(
                            text = "⚡ منذ ${MoneyUtils.formatCount(expense.daysSinceLast, useArabicDigits)} يوم",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.renderExpensesByDisplayMode(
    expenses: List<ExpenseEntity>,
    displayMode: ExpenseDisplayMode,
    useArabicDigits: Boolean,
    showHijri: Boolean,
    revealScopeKey: String,
    highlightedExpenseId: String? = null,
    multiSelectMode: Boolean = false,
    selectedIds: List<String> = emptyList(),
    canEditPredicate: (ExpenseEntity) -> Boolean = { false },
    canDeletePredicate: (ExpenseEntity) -> Boolean = { false },
    onToggleSelect: (String, Boolean) -> Unit = { _, _ -> },
    onOpenDetail: (String) -> Unit,
    onEditExpense: ((ExpenseEntity) -> Unit)? = null,
    onDeleteExpense: ((String) -> Unit)? = null,
    gridColumns: Int = 2
) {
    when (displayMode) {
        ExpenseDisplayMode.GRID,
        ExpenseDisplayMode.MEDIUM_GRID -> {
            val cols = if (displayMode == ExpenseDisplayMode.GRID) gridColumns.coerceIn(2, 3) else 2
            val rows = expenses.chunked(cols)
            itemsIndexed(rows, key = { _, row -> "${displayMode.name}_${row.first().id}" }) { rowIdx, rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .staggeredReveal(rowIdx, "${revealScopeKey}_${displayMode.name}"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { exp ->
                        val isSelected = exp.id in selectedIds
                        val editable = canEditPredicate(exp)
                        val clickHandler = {
                            if (multiSelectMode) {
                                onToggleSelect(exp.id, !isSelected)
                            } else {
                                onOpenDetail(exp.id)
                            }
                        }
                        if (displayMode == ExpenseDisplayMode.GRID) {
                            ExpenseGridTileCard(
                                expense = exp,
                                useArabicDigits = useArabicDigits,
                                isHighlighted = exp.id == highlightedExpenseId,
                                isSelected = isSelected,
                                multiSelectMode = multiSelectMode,
                                onCheckedChange = { checked -> onToggleSelect(exp.id, checked) },
                                onClick = clickHandler,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        } else {
                            ExpenseMediumGridCard(
                                expense = exp,
                                useArabicDigits = useArabicDigits,
                                showHijri = showHijri,
                                canEdit = editable,
                                isHighlighted = exp.id == highlightedExpenseId,
                                isSelected = isSelected,
                                multiSelectMode = multiSelectMode,
                                onCheckedChange = { checked -> onToggleSelect(exp.id, checked) },
                                onEditClick = if (editable && onEditExpense != null) {
                                    { onEditExpense(exp) }
                                } else null,
                                onClick = clickHandler,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                    repeat(cols - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        ExpenseDisplayMode.DETAILED_LIST -> {
            itemsIndexed(expenses, key = { _, it -> "${displayMode.name}_${it.id}" }) { idx, exp ->
                val itemEditable = canEditPredicate(exp) && onEditExpense != null
                val itemDeletable = canDeletePredicate(exp) && onDeleteExpense != null
                val reduceMotion = LocalReduceMotion.current
                val haptics = LocalHapticFeedback.current
                val rowModifier = Modifier
                    .let { if (reduceMotion) it else it.animateItem() }
                    .staggeredReveal(idx, "${revealScopeKey}_detailed")

                if ((itemEditable || itemDeletable) && !multiSelectMode) {
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { valDir ->
                            when (valDir) {
                                SwipeToDismissBoxValue.EndToStart -> {
                                    if (itemDeletable) {
                                        onDeleteExpense?.invoke(exp.id)
                                        true
                                    } else false
                                }
                                SwipeToDismissBoxValue.StartToEnd -> {
                                    if (itemEditable) {
                                        onEditExpense?.invoke(exp)
                                    }
                                    false
                                }
                                else -> false
                            }
                        }
                    )
                    LaunchedEffect(dismissState.targetValue) {
                        if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                    SwipeToDismissBox(
                        state = dismissState,
                        modifier = rowModifier,
                        enableDismissFromEndToStart = itemDeletable,
                        enableDismissFromStartToEnd = itemEditable,
                        backgroundContent = {
                            val bg = when (dismissState.targetValue) {
                                SwipeToDismissBoxValue.EndToStart -> AppThemes.DangerRed
                                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary
                                else -> Color.Transparent
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(bg)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Icon(
                                    imageVector = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) Icons.Default.Delete else Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            }
                        }
                    ) {
                        ExpenseDetailedListCard(
                            expense = exp,
                            useArabicDigits = useArabicDigits,
                            showHijri = showHijri,
                            isHighlighted = exp.id == highlightedExpenseId,
                            onClick = { onOpenDetail(exp.id) }
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = rowModifier
                    ) {
                        if (multiSelectMode) {
                            Checkbox(
                                checked = exp.id in selectedIds,
                                onCheckedChange = { checked -> onToggleSelect(exp.id, checked) }
                            )
                        }
                        ExpenseDetailedListCard(
                            expense = exp,
                            useArabicDigits = useArabicDigits,
                            showHijri = showHijri,
                            isHighlighted = exp.id == highlightedExpenseId,
                            onClick = {
                                if (multiSelectMode) {
                                    onToggleSelect(exp.id, exp.id !in selectedIds)
                                } else {
                                    onOpenDetail(exp.id)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
