package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.ui.components.staggeredReveal
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionTokens
import com.example.core.common.AppUserSettings
import com.example.core.common.CategoryIconMapper
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.AttachmentEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.NoteType
import com.example.domain.ConsumptionTracker
import com.example.ui.components.ImageZoomAndCropDialog
import com.example.ui.theme.AppThemes
import com.example.ui.viewmodel.CategoryAggregation
import com.example.ui.viewmodel.PeriodFilter
import com.example.ui.viewmodel.SortOption
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesListScreen(
    settings: AppUserSettings,
    expenses: List<ExpenseEntity>,
    categories: List<CategoryAggregation>,
    searchQuery: String,
    periodFilter: PeriodFilter,
    sortOption: SortOption,
    selectedCategoryKeys: Set<String>,
    currentUserUid: String? = null,
    highlightedExpenseId: String? = null,
    onScrollDirectionChanged: (Boolean) -> Unit = {},
    onSearchChange: (String) -> Unit,
    onPeriodChange: (PeriodFilter) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleCategory: (String) -> Unit,
    onClearCategories: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onDeleteBatch: (List<String>) -> Unit
) {
    val isOwnerOrLocal = settings.activeRole == "OWNER" || settings.activeFamilyId.isBlank()
    val canEditAny = settings.activeRole != "VIEWER"
    fun canModify(exp: ExpenseEntity): Boolean = isOwnerOrLocal || (settings.activeRole == "EDITOR" && exp.createdBy == currentUserUid)
    fun canDelete(exp: ExpenseEntity): Boolean = isOwnerOrLocal
    val useArabic = settings.useArabicDigits
    var showSortMenu by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }
    val haptics = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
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

    val filteredTotalMinor = remember(expenses) { expenses.sumOf { it.amountMinor } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("expenses_list_screen")
    ) {
        // Search + Sort row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("بحث سريع في البنود، الملاحظات، المبلغ...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("expenses_search_field")
            )
            Box {
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("sort_button")) {
                    Icon(Icons.Default.Sort, contentDescription = "ترتيب")
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    SortOption.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.arabicLabel + if (opt == sortOption) " ✓" else "") },
                            onClick = {
                                onSortChange(opt)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Period Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PeriodFilter.entries.forEach { p ->
                FilterChip(
                    selected = p == periodFilter,
                    onClick = { onPeriodChange(p) },
                    label = { Text(p.arabicLabel) }
                )
            }
        }

        // Multi-category filter strip
        if (categories.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selectedCategoryKeys.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = onClearCategories,
                        label = { Text("مسح التصنيف (${selectedCategoryKeys.size})") }
                    )
                }
                categories.take(15).forEach { cat ->
                    FilterChip(
                        selected = cat.itemKey in selectedCategoryKeys,
                        onClick = { onToggleCategory(cat.itemKey) },
                        label = { Text("${CategoryIconMapper.iconFor(cat.displayName)} ${cat.displayName}") }
                    )
                }
            }
        }

        // Filter summary bar + Batch Delete bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "النتائج: ${MoneyUtils.formatCount(expenses.size, useArabic)} | الإجمالي: ${MoneyUtils.formatAmount(filteredTotalMinor, useArabic)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (isOwnerOrLocal && expenses.isNotEmpty()) {
                    if (multiSelectMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                enabled = selectedIds.isNotEmpty(),
                                onClick = {
                                    onDeleteBatch(selectedIds.toList())
                                    selectedIds.clear()
                                    multiSelectMode = false
                                }
                            ) {
                                Text(
                                    "حذف (${selectedIds.size})",
                                    color = if (selectedIds.isNotEmpty()) AppThemes.DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                selectedIds.clear()
                                multiSelectMode = false
                            }) { Text("إلغاء") }
                        }
                    } else {
                        TextButton(onClick = { multiSelectMode = true }) {
                            Text("تحديد متعدد")
                        }
                    }
                }
            }
        }

        if (expenses.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("لا توجد مصاريف مطابقة للبحث أو الفلتر", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(expenses, key = { _, it -> it.id }) { idx, exp ->
                    val itemEditable = canEditAny && canModify(exp)
                    val itemDeletable = canDelete(exp)
                    val rowModifier = Modifier
                        .let { if (reduceMotion) it else it.animateItem() }
                        .staggeredReveal(idx, "expenses_list")
                    if ((itemEditable || itemDeletable) && !multiSelectMode) {
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { valDir ->
                                when (valDir) {
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        if (itemDeletable) {
                                            onDeleteExpense(exp.id)
                                            true
                                        } else false
                                    }
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        if (itemEditable) {
                                            onEditExpense(exp)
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
                        val iconScale by animateFloatAsState(
                            targetValue = if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) 1.28f else 0.9f,
                            animationSpec = MotionTokens.playfulSpring(),
                            label = "swipeIconScale"
                        )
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
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(bg)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
                                ) {
                                    Icon(
                                        imageVector = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) Icons.Default.Delete else Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                }
                            }
                        ) {
                            ExpenseSummaryRowCard(
                                expense = exp,
                                useArabicDigits = useArabic,
                                showHijri = settings.showHijriDate,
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
                                    onCheckedChange = { checked ->
                                        if (checked) selectedIds.add(exp.id) else selectedIds.remove(exp.id)
                                    }
                                )
                            }
                            ExpenseSummaryRowCard(
                                expense = exp,
                                useArabicDigits = useArabic,
                                showHijri = settings.showHijriDate,
                                isHighlighted = exp.id == highlightedExpenseId,
                                onClick = {
                                    if (multiSelectMode) {
                                        if (exp.id in selectedIds) selectedIds.remove(exp.id) else selectedIds.add(exp.id)
                                    } else {
                                        onOpenDetail(exp.id)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailScreen(
    expense: ExpenseEntity?,
    attachments: List<AttachmentEntity>,
    canEdit: Boolean,
    canDelete: Boolean = canEdit,
    useArabicDigits: Boolean,
    onBack: () -> Unit,
    onEdit: (ExpenseEntity) -> Unit,
    onDelete: (String) -> Unit,
    onAddExpenseNote: (String, NoteType, String?, String?) -> Unit,
    onCropAttachment: (AttachmentEntity, Float, Float, Float, Float) -> Unit,
    onDeleteAttachment: (AttachmentEntity) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    var noteText by remember { mutableStateOf("") }
    var zoomedAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تفاصيل المصروف") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (expense != null) {
                        if (canEdit) {
                            IconButton(onClick = { onEdit(expense) }) {
                                Icon(Icons.Default.Edit, contentDescription = "تعديل")
                            }
                        }
                        if (canDelete) {
                            IconButton(onClick = {
                                onDelete(expense.id)
                                onBack()
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AppThemes.DangerRed)
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (expense == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("المصروف غير موجود")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(CategoryIconMapper.iconFor(expense.itemName), fontSize = 32.sp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(expense.itemName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            Text("المستفيد: ${expense.beneficiary}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        MoneyUtils.formatAmount(expense.amountMinor, useArabicDigits),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("التاريخ: ${DateTimeUtils.formatOfficialArabicDate(expense.spentAt, useArabicDigits)}")
                    Text("وقت الإضافة: ${DateTimeUtils.formatTime12Hour(expense.createdAt, useArabicDigits)}")
                    Text("بواسطة: ${expense.createdByName}")
                    if (expense.notes.isNotBlank()) {
                        Text("الملاحظات: ${expense.notes}", style = MaterialTheme.typography.bodyMedium)
                    }
                    expense.daysSinceLast?.let {
                        Text(ConsumptionTracker.formatRepeatBadge(it), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (attachments.isNotEmpty()) {
                Text("المرفقات (${attachments.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    attachments.forEach { att ->
                        Box(modifier = Modifier.size(100.dp)) {
                            Image(
                                painter = rememberAsyncImagePainter(File(att.thumbPath.ifBlank { att.localPath })),
                                contentDescription = "مرفق فاتورة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { zoomedAttachment = att }
                            )
                            if (canEdit) {
                                IconButton(
                                    onClick = { onDeleteAttachment(att) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(26.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "حذف المرفق", tint = AppThemes.DangerRed)
                                }
                            }
                        }
                    }
                }
            }

            // Inline comment/note on this expense
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("إضافة ملاحظة على هذا المصروف") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (noteText.isNotBlank()) {
                        onAddExpenseNote(noteText, NoteType.EXPENSE, expense.id, expense.itemKey)
                        noteText = ""
                    } else {
                        onMessage("⚠️ يرجى كتابة الملاحظة أولاً")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("إرسال الملاحظة")
            }
        }
    }

    zoomedAttachment?.let { att ->
        ImageZoomAndCropDialog(
            attachment = att,
            canEdit = canEdit,
            onCropApplied = { l, t, r, b ->
                onCropAttachment(att, l, t, r, b)
                zoomedAttachment = null
            },
            onDismiss = { zoomedAttachment = null }
        )
    }
}
