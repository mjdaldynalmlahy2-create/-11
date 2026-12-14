package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ai.AiConversationSession
import com.example.core.ai.AiCustomizationProposal
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.ModalSoundEffect
import com.example.core.audio.SoundEvent
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.ui.components.LuxuryExpandableSection
import com.example.ui.icons.AppIcons
import com.example.ui.theme.AppThemes
import com.example.ui.theme.LocalFamilyColors
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCustomizerSheet(
    userRole: String,
    initialPrompt: String?,
    aiUiState: AiUiState,
    messages: List<AiChatMessage>,
    pendingProposal: AiCustomizationProposal?,
    canUndo: Boolean,
    sessions: List<AiConversationSession> = emptyList(),
    activeSessionId: String? = null,
    useArabicDigits: Boolean = false,
    onSelectSession: (String) -> Unit = {},
    onNewSession: () -> Unit = {},
    onDeleteSession: (String) -> Unit = {},
    onSendPrompt: (String) -> Unit,
    onApplyProposal: () -> Unit,
    onDismissProposal: () -> Unit,
    onUndoLast: () -> Unit,
    onClearChat: () -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val sound = LocalSoundManager.current
    val haptics = LocalHapticFeedback.current
    val extColors = LocalFamilyColors.current
    var input by remember(initialPrompt) { mutableStateOf(initialPrompt.orEmpty()) }
    var historyExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    ModalSoundEffect()

    val quickSuggestions = remember {
        listOf(
            "حلّل مصاريفي هذا الشهر وأبرز أعلى بند",
            "اقترح خطة توفير ذكية لمصاريف الأسرة",
            "فعّل الوضع الليلي وكبّر الخط قليلاً",
            "أضف زر سريع في الرئيسية للقهوة بـ 500 ريال",
            "غيّر الشريط المتحرك إلى: ميزانية الأسرة الشهرية",
            "اكتب لي طلب إضافة ميزة مسح الفواتير بالكاميرا"
        )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("ai_customizer_sheet"),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("المساعد الذكي الشامل", fontWeight = FontWeight.Bold)
                            Text(
                                text = "Gemini • محادثات، تحليل مالي، وتخصيص حي (${if (userRole == "OWNER") "مدير العائلة" else "محرر"})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("ai_close_button")) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق")
                        }
                    },
                    actions = {
                        if (canUndo) {
                            TextButton(onClick = onUndoLast, modifier = Modifier.testTag("ai_undo_button")) {
                                Icon(AppIcons.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تراجع")
                            }
                        }
                        if (messages.isNotEmpty()) {
                            IconButton(onClick = {
                                sound?.play(SoundEvent.TAP)
                                onClearChat()
                            }) {
                                Icon(AppIcons.DeleteOutline, contentDescription = "بدء محادثة جديدة")
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Capability Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extColors.primaryGradient)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            AppIcons.AutoAwesome,
                            contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color.White
                        )
                        Text(
                            text = "اسألني عن مصاريفك وميزانيتك، تحدّث معي في أي موضوع، أو اطلب تعديل المظهر وإضافة اختصارات حية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = androidx.compose.ui.graphics.Color.White
                        )
                    }
                }

                // Collapsible Previous Conversations Section ("المحادثات السابقة")
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    LuxuryExpandableSection(
                        expanded = historyExpanded,
                        title = "المحادثات السابقة",
                        subtitle = if (sessions.isEmpty()) "لا توجد محادثات محفوظة بعد" else "اختر محادثة لاستكمالها أو ابدأ محادثة جديدة",
                        badgeText = MoneyUtils.formatCount(sessions.size, useArabicDigits),
                        icon = AppIcons.History,
                        headerTestTag = "ai_history_toggle",
                        contentTestTag = "ai_history_section",
                        onToggle = { historyExpanded = !historyExpanded }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "سجل الجلسات (${MoneyUtils.formatCount(sessions.size, useArabicDigits)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sound?.play(SoundEvent.TAP)
                                    onNewSession()
                                    historyExpanded = false
                                },
                                modifier = Modifier.testTag("ai_new_session_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("محادثة جديدة")
                            }
                        }

                        if (sessions.isEmpty()) {
                            Text(
                                text = "سيتم حفظ محادثاتك تلقائياً هنا للرجوع إليها في أي وقت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 190.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sessions.take(8).forEach { session ->
                                    val isCurrent = session.id == activeSessionId
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sound?.play(SoundEvent.TAP)
                                                onSelectSession(session.id)
                                                historyExpanded = false
                                            }
                                            .testTag("ai_history_item_${session.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = session.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${MoneyUtils.formatCount(session.messages.size, useArabicDigits)} رسالة • ${DateTimeUtils.formatShortArabicDate(session.updatedAtMillis, useArabicDigits)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    sound?.play(SoundEvent.TAP)
                                                    onDeleteSession(session.id)
                                                },
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("ai_delete_session_${session.id}")
                                            ) {
                                                Icon(
                                                    AppIcons.DeleteOutline,
                                                    contentDescription = "حذف المحادثة",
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

                // Quick Command Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickSuggestions.forEach { suggestion ->
                        AssistChip(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                sound?.play(SoundEvent.TAP)
                                input = suggestion
                            },
                            label = { Text(suggestion, maxLines = 1) }
                        )
                    }
                }

                // Chat Messages
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("كيف يمكنني مساعدتك اليوم؟", fontWeight = FontWeight.Bold)
                                    Text(
                                        "• تحليل مصاريفك وميزانياتك وتقديم خطط توفير مخصصة لبياناتك.\n" +
                                            "• محادثات عامة والإجابة عن أي سؤال أو استفسار يومي.\n" +
                                            "• تغيير السمة، الوضع الليلي، الخط، وإضافة اختصارات حية في الرئيسية.\n" +
                                            "• حفظ جميع المحادثات تلقائياً في قسم «المحادثات السابقة» أعلاه.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.fillMaxWidth(0.92f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (msg.isUser) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (msg.summaryBullets.isNotEmpty()) {
                                        msg.summaryBullets.forEach { bullet ->
                                            Text(
                                                text = "• $bullet",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    if (!msg.aiStudioPrompt.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    "أمر تطوير جاهز للنسخ في AI Studio:",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = msg.aiStudioPrompt,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                OutlinedButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(msg.aiStudioPrompt))
                                                        onMessage("📋 تم نسخ أمر التطوير للحافظة")
                                                    },
                                                    modifier = Modifier.align(Alignment.End)
                                                ) {
                                                    Icon(AppIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("نسخ الأمر")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (aiUiState is AiUiState.Loading) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    "جاري تحليل طلبك وتجهيز التعديلات...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Pending Preview & Confirm Card
                AnimatedVisibility(visible = pendingProposal != null) {
                    pendingProposal?.let { prop ->
                        Card(
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                            colors = CardDefaults.cardColors(containerColor = AppThemes.SafeGreen.copy(alpha = 0.12f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "معاينة التعديلات المقترحة على التطبيق",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                prop.summaryBullets.take(4).forEach { b ->
                                    Text("✓ $b", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            sound?.play(SoundEvent.TAP)
                                            onApplyProposal()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("ai_apply_button")
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تطبيق الآن", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onDismissProposal,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("تجاهل")
                                    }
                                }
                            }
                        }
                    }
                }

                // Input Row
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = { Text("اكتب ما تريد تعديله أو إضافته...") },
                            maxLines = 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_prompt_input")
                        )
                        FilledIconButton(
                            onClick = {
                                val text = input.trim()
                                if (text.isNotBlank()) {
                                    sound?.play(SoundEvent.TAP)
                                    onSendPrompt(text)
                                    input = ""
                                } else {
                                    onMessage("⚠️ اكتب طلبك أولاً")
                                }
                            },
                            enabled = aiUiState !is AiUiState.Loading,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال للذكاء الاصطناعي")
                        }
                    }
                }
            }
        }
    }
}
