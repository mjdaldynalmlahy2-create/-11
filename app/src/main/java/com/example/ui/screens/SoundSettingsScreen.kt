package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.SoundEvent
import com.example.core.common.AppUserSettings
import com.example.core.common.MoneyUtils
import com.example.core.common.SoundProfile
import com.example.ui.viewmodel.MainViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundSettingsScreen(
    vm: MainViewModel,
    settings: AppUserSettings,
    onBack: () -> Unit
) {
    val sound = LocalSoundManager.current
    val isPreviewingAmbient by (sound?.isPreviewingAmbient?.collectAsStateWithLifecycle()
        ?: remember { androidx.compose.runtime.mutableStateOf(false) })
    var galleryFilter by remember { mutableIntStateOf(0) } // 0=الكل, 1=هادئ, 2=كامل

    DisposableEffect(Unit) {
        onDispose {
            sound?.stopAmbientPreview()
        }
    }

    val filteredEvents = remember(galleryFilter) {
        when (galleryFilter) {
            1 -> SoundEvent.entries.filter { it.profile == SoundProfile.QUIET }
            2 -> SoundEvent.entries.filter { it.profile == SoundProfile.FULL }
            else -> SoundEvent.entries.toList()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الصوت والاهتزاز") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("sound_settings_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("sound_settings_screen"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Identity Header Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "الهوية السمعية — مقام البيات (D)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "نغمات دافئة متناغمة دون نشاز، تحترم الوضع الصامت وعدم الإزعاج والمكالمات والموسيقى.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 1-5: Master Sound, Profile, Volume Slider with preview, Startup Sound, Haptics
            item {
                Card(shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("إعدادات الصوت والاهتزاز", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        SoundSwitchRow(
                            label = "الصوت الرئيسي",
                            subtitle = "تفعيل أو كتم المؤثرات الصوتية داخل التطبيق",
                            checked = settings.soundEnabled,
                            tag = "sound_master_switch",
                            onCheckedChange = {
                                sound?.play(if (it) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                vm.setSoundEnabled(it)
                            }
                        )

                        Text("الملف الصوتي:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                SoundProfile.QUIET to "هادئ (افتراضي)",
                                SoundProfile.FULL to "كامل",
                                SoundProfile.SILENT to "صامت"
                            ).forEach { (profile, label) ->
                                FilterChip(
                                    selected = settings.soundProfile == profile,
                                    onClick = {
                                        vm.setSoundProfile(profile)
                                        if (profile != SoundProfile.SILENT) {
                                            sound?.preview(SoundEvent.EXPENSE_EDITED)
                                        }
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("sound_profile_${profile.name.lowercase()}")
                                )
                            }
                        }

                        Column {
                            Text(
                                "مستوى الصوت: ${(settings.soundVolume * 100f).roundToInt()}%",
                                fontWeight = FontWeight.SemiBold
                            )
                            Slider(
                                value = settings.soundVolume,
                                onValueChange = { vm.setSoundVolume(it) },
                                onValueChangeFinished = {
                                    sound?.preview(SoundEvent.EXPENSE_EDITED)
                                },
                                valueRange = 0f..1f,
                                enabled = settings.soundEnabled && settings.soundProfile != SoundProfile.SILENT,
                                modifier = Modifier.testTag("sound_volume_slider")
                            )
                        }

                        HorizontalDivider()

                        SoundSwitchRow(
                            label = "صوت البدء (نغمة العائلة)",
                            subtitle = "يُشغَّل عند الإقلاع البارد فقط مع الشاشة الافتتاحية",
                            checked = settings.startupSoundEnabled,
                            tag = "sound_startup_switch",
                            onCheckedChange = {
                                sound?.play(if (it) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                vm.setStartupSoundEnabled(it)
                            }
                        )

                        SoundSwitchRow(
                            label = "الاهتزاز الخفيف (Haptics)",
                            subtitle = "يعمل حتى في الوضع الصامت أثناء الإجراءات المهمة",
                            checked = settings.hapticsEnabled,
                            icon = Icons.Default.Vibration,
                            tag = "sound_haptics_switch",
                            onCheckedChange = {
                                sound?.play(if (it) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                vm.setHapticsEnabled(it)
                            }
                        )
                    }
                }
            }

            // 6: Ambient Loop
            item {
                Card(shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Spa, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("الأجواء الهادئة (اختيارية)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        SoundSwitchRow(
                            label = "تشغيل الأجواء الهادئة",
                            subtitle = "موسيقى محيطية ناعمة في الرئيسية والتقارير (تتوقف في الخلفية والليل)",
                            checked = settings.ambientEnabled,
                            tag = "sound_ambient_switch",
                            onCheckedChange = {
                                sound?.play(if (it) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                vm.setAmbientEnabled(it)
                            }
                        )
                        Text(
                            "مستوى الأجواء: ${(settings.ambientVolume * 100f).roundToInt()}%",
                            fontWeight = FontWeight.SemiBold
                        )
                        Slider(
                            value = settings.ambientVolume,
                            onValueChange = { vm.setAmbientVolume(it) },
                            valueRange = 0.05f..1f,
                            enabled = settings.ambientEnabled,
                            modifier = Modifier.testTag("sound_ambient_slider")
                        )
                    }
                }
            }

            // 7: Smart Night Mode
            item {
                Card(shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Text("الوضع الليلي الذكي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        SoundSwitchRow(
                            label = "تفعيل الوضع الليلي الذكي",
                            subtitle = "يخفض الصوت 40% ويوقف الأجواء الهادئة تلقائياً خلال الساعات المحددة",
                            checked = settings.smartNightEnabled,
                            tag = "sound_night_switch",
                            onCheckedChange = {
                                sound?.play(if (it) SoundEvent.TOGGLE_ON else SoundEvent.TOGGLE_OFF)
                                vm.setSmartNightEnabled(it)
                            }
                        )
                        if (settings.smartNightEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HourStepper(
                                    label = "من الساعة",
                                    hour = settings.nightStartHour,
                                    onChange = { h -> vm.setNightHours(h, settings.nightEndHour) }
                                )
                                HourStepper(
                                    label = "إلى الساعة",
                                    hour = settings.nightEndHour,
                                    onChange = { h -> vm.setNightHours(settings.nightStartHour, h) }
                                )
                            }
                        }
                    }
                }
            }

            // 8: Listen to Sounds Gallery (All 31 files)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "استمع للأصوات (${SoundEvent.entries.size + 1} مؤثراً)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = galleryFilter == 0, onClick = { galleryFilter = 0 }, label = { Text("الكل (${SoundEvent.entries.size + 1})") })
                        FilterChip(selected = galleryFilter == 1, onClick = { galleryFilter = 1 }, label = { Text("هادئ") })
                        FilterChip(selected = galleryFilter == 2, onClick = { galleryFilter = 2 }, label = { Text("كامل") })
                    }
                }
            }

            if (galleryFilter == 0) {
                item(key = "ambient_calm_loop_preview") {
                    Card(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("الأجواء الهادئة (حلقة متصلة)", fontWeight = FontWeight.Bold)
                                    ProfileBadge("اختياري")
                                }
                                Text(
                                    "تُشغَّل اختيارياً في الرئيسية والتقارير (16.00 ث)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { sound?.toggleAmbientPreview() },
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("preview_ambient_calm_loop")
                            ) {
                                Icon(
                                    imageVector = if (isPreviewingAmbient) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = if (isPreviewingAmbient) "إيقاف الأجواء" else "تشغيل الأجواء"
                                )
                            }
                        }
                    }
                }
            }

            items(filteredEvents, key = { it.name }) { event ->
                val formattedSec = if (settings.useArabicDigits) {
                    "${event.durationSec} ث"
                } else {
                    "${String.format(java.util.Locale.US, "%.2f", event.durationSec)} ث"
                }
                Card(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(event.arabicTitle, fontWeight = FontWeight.Bold)
                                ProfileBadge(event.profile.arabicLabel)
                            }
                            Text(
                                "${event.conditionArabic} ($formattedSec)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalIconButton(
                            onClick = {
                                sound?.stopAmbientPreview()
                                sound?.preview(event)
                            },
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("preview_${event.name.lowercase()}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "استمع إلى ${event.arabicTitle}")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun SoundSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Column {
                Text(label, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun HourStepper(
    label: String,
    hour: Int,
    onChange: (Int) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onChange((hour + 23) % 24) },
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "إنقاص ساعة")
            }
            Text(
                text = String.format(java.util.Locale.US, "%02d:00", hour),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = { onChange((hour + 1) % 24) },
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "زيادة ساعة")
            }
        }
    }
}

@Composable
private fun ProfileBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
