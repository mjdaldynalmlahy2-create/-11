package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.ModalSoundEffect
import com.example.core.audio.SoundEvent
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.NoteEntity
import com.example.core.database.NoteStatus
import com.example.core.database.NoteType
import com.example.core.database.PaymentEntity
import com.example.core.database.ReceivableEntity
import com.example.core.database.ReceivableType
import com.example.ui.icons.AppIcons
import com.example.ui.theme.AppThemes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivablesScreen(
    receivables: List<ReceivableEntity>,
    payments: List<PaymentEntity>,
    canEdit: Boolean,
    canDelete: Boolean = canEdit,
    useArabicDigits: Boolean,
    onBack: () -> Unit,
    onAddReceivable: (person: String, totalMinor: Long, type: ReceivableType, dueMillis: Long?, note: String) -> Unit,
    onRecordPayment: (rec: ReceivableEntity, amountMinor: Long, note: String, attUri: Uri?, addExpense: Boolean) -> Unit,
    onDeleteReceivable: (String) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    var filterType by remember { mutableStateOf<ReceivableType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var payingTarget by remember { mutableStateOf<ReceivableEntity?>(null) }

    val paymentsByRec = remember(payments) { payments.groupBy { it.receivableId } }
    val filtered = remember(receivables, filterType) {
        if (filterType == null) receivables else receivables.filter { it.type == filterType }
    }

    val totalReceivable = receivables.filter { it.type == ReceivableType.RECEIVABLE }.sumOf { rec ->
        (rec.totalMinor - (paymentsByRec[rec.id]?.sumOf { it.amountMinor } ?: 0L)).coerceAtLeast(0L)
    }
    val totalDebt = receivables.filter { it.type == ReceivableType.DEBT }.sumOf { rec ->
        (rec.totalMinor - (paymentsByRec[rec.id]?.sumOf { it.amountMinor } ?: 0L)).coerceAtLeast(0L)
    }

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("الذمم والمستحقات والديون") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        },
        floatingActionButton = {
            if (canEdit) {
                val sound = LocalSoundManager.current
                FloatingActionButton(onClick = {
                    sound?.play(SoundEvent.TAP)
                    showAddDialog = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة ذمة أو دين")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("مستحق لنا (لنا)", style = MaterialTheme.typography.labelMedium)
                            Text(MoneyUtils.formatAmount(totalReceivable, useArabicDigits), color = AppThemes.SafeGreen, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("التزامات (علينا)", style = MaterialTheme.typography.labelMedium)
                            Text(MoneyUtils.formatAmount(totalDebt, useArabicDigits), color = AppThemes.DangerRed, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text("الكل") })
                    FilterChip(selected = filterType == ReceivableType.RECEIVABLE, onClick = { filterType = ReceivableType.RECEIVABLE }, label = { Text("لنا") })
                    FilterChip(selected = filterType == ReceivableType.DEBT, onClick = { filterType = ReceivableType.DEBT }, label = { Text("علينا") })
                }
            }

            items(filtered, key = { it.id }) { rec ->
                val paidMinor = paymentsByRec[rec.id]?.sumOf { it.amountMinor } ?: 0L
                val remaining = (rec.totalMinor - paidMinor).coerceAtLeast(0L)
                MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = (if (rec.type == ReceivableType.RECEIVABLE) "🟢 " else "🔴 ") + rec.person,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (rec.paid || remaining == 0L) AppThemes.SafeGreen.copy(alpha = 0.16f) else AppThemes.WarnAmber.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (rec.paid || remaining == 0L) "مسدد ✓" else "متبقي ${MoneyUtils.formatNumber(remaining, useArabicDigits)}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text("الإجمالي: ${MoneyUtils.formatAmount(rec.totalMinor, useArabicDigits)} | المسدد: ${MoneyUtils.formatNumber(paidMinor, useArabicDigits)}")
                        if (rec.note.isNotBlank()) Text(rec.note, style = MaterialTheme.typography.bodySmall)
                        if (canEdit || canDelete) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (canEdit && !rec.paid && remaining > 0L) {
                                    OutlinedButton(onClick = { payingTarget = rec }) {
                                        Icon(AppIcons.Payments, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("تسجيل دفعة")
                                    }
                                }
                                if (canDelete) {
                                    TextButton(onClick = { onDeleteReceivable(rec.id) }) {
                                        Text("حذف", color = AppThemes.DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var person by remember { mutableStateOf("") }
        var amountStr by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var recType by remember { mutableStateOf(ReceivableType.RECEIVABLE) }
        ModalSoundEffect()
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة ذمة أو دين") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = recType == ReceivableType.RECEIVABLE, onClick = { recType = ReceivableType.RECEIVABLE }, label = { Text("مستحق لنا") })
                        FilterChip(selected = recType == ReceivableType.DEBT, onClick = { recType = ReceivableType.DEBT }, label = { Text("دين علينا") })
                    }
                    OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text("اسم الشخص أو الجهة") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("المبلغ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظة") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = MoneyUtils.parseAmountToMinor(amountStr)
                    when {
                        person.isBlank() -> onMessage("⚠️ يرجى إدخال اسم الشخص أو الجهة")
                        minor == null || minor <= 0L -> onMessage("⚠️ أدخل مبلغاً صالحاً أكبر من صفر")
                        else -> {
                            onAddReceivable(person, minor, recType, null, note)
                            showAddDialog = false
                        }
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") } }
        )
    }

    payingTarget?.let { target ->
        var amountStr by remember { mutableStateOf("") }
        var payNote by remember { mutableStateOf("") }
        var addAsExpense by remember { mutableStateOf(target.type == ReceivableType.DEBT) }
        var receiptUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> receiptUri = uri }
        ModalSoundEffect()

        AlertDialog(
            onDismissRequest = { payingTarget = null },
            title = { Text("تسجيل دفعة — ${target.person}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("مبلغ الدفعة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = payNote, onValueChange = { payNote = it }, label = { Text("ملاحظة") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (receiptUri == null) "إرفاق صورة سند (اختياري)" else "✓ تم اختيار صورة السند")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = addAsExpense, onCheckedChange = { addAsExpense = it })
                        Text("تسجيلها كمصروف جديد تلقائياً")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = MoneyUtils.parseAmountToMinor(amountStr)
                    if (minor != null && minor > 0L) {
                        onRecordPayment(target, minor, payNote, receiptUri, addAsExpense)
                        payingTarget = null
                    } else {
                        onMessage("⚠️ أدخل مبلغ الدفعة بشكل صحيح")
                    }
                }) { Text("تأكيد الدفعة") }
            },
            dismissButton = { TextButton(onClick = { payingTarget = null }) { Text("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    notes: List<NoteEntity>,
    isOwner: Boolean,
    useArabicDigits: Boolean,
    onBack: () -> Unit,
    onAddNote: (String, NoteType) -> Unit,
    onReplyNote: (NoteEntity, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    var filterIndex by remember { mutableIntStateOf(0) }
    var newNoteText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<NoteEntity?>(null) }

    val filtered = remember(notes, filterIndex) {
        when (filterIndex) {
            1 -> notes.filter { it.type == NoteType.GENERAL }
            2 -> notes.filter { it.type == NoteType.FIELD }
            3 -> notes.filter { it.type == NoteType.EXPENSE }
            4 -> notes.filter { it.status == NoteStatus.PENDING }
            5 -> notes.filter { it.status == NoteStatus.REPLIED }
            else -> notes
        }
    }

    Scaffold(
        topBar = {
            MoreTopAppBar(
                title = { Text("الملاحظات والتواصل العائلي") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (isOwner && notes.isNotEmpty()) {
                        IconButton(onClick = onDeleteAll) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف جميع الملاحظات", tint = AppThemes.DangerRed)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("الكل", "عامة", "ميدانية", "مصروف", "بالانتظار", "تم الرد").forEachIndexed { idx, label ->
                    FilterChip(selected = filterIndex == idx, onClick = { filterIndex = idx }, label = { Text(label) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newNoteText,
                    onValueChange = { newNoteText = it },
                    label = { Text("اكتب ملاحظة عامة...") },
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (newNoteText.isNotBlank()) {
                        onAddNote(newNoteText, NoteType.GENERAL)
                        newNoteText = ""
                    } else {
                        onMessage("⚠️ يرجى كتابة نص الملاحظة")
                    }
                }) { Text("إرسال") }
            }

            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { n ->
                    MoreCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${n.authorName} (${n.type.name})", fontWeight = FontWeight.Bold)
                                Text(DateTimeUtils.formatTime12Hour(n.createdAt, useArabicDigits), style = MaterialTheme.typography.labelSmall)
                            }
                            Text(n.text)
                            n.adminReply?.let { reply ->
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text("رد الإدارة (${n.repliedByName ?: "المدير"}): $reply", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (isOwner) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { replyingTo = n }) {
                                        Icon(AppIcons.Reply, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("رد")
                                    }
                                    TextButton(onClick = { onDeleteNote(n.id) }) {
                                        Text("حذف", color = AppThemes.DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    replyingTo?.let { target ->
        var replyText by remember { mutableStateOf("") }
        ModalSoundEffect()
        AlertDialog(
            onDismissRequest = { replyingTo = null },
            title = { Text("الرد على ${target.authorName}") },
            text = { OutlinedTextField(value = replyText, onValueChange = { replyText = it }, label = { Text("الرد") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = {
                    if (replyText.isNotBlank()) {
                        onReplyNote(target, replyText)
                        replyingTo = null
                    } else {
                        onMessage("⚠️ يرجى كتابة نص الرد")
                    }
                }) { Text("إرسال الرد") }
            },
            dismissButton = { TextButton(onClick = { replyingTo = null }) { Text("إلغاء") } }
        )
    }
}
