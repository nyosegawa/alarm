package com.nyosegawa.alarm.ui.rules

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import com.nyosegawa.alarm.rules.AlarmSettings
import com.nyosegawa.alarm.rules.TargetMode
import com.nyosegawa.alarm.system.SystemChecks
import com.nyosegawa.alarm.ui.UiState
import com.nyosegawa.alarm.ui.components.AlarmSwitch
import com.nyosegawa.alarm.ui.components.ChoicePill
import com.nyosegawa.alarm.ui.components.ColorDot
import com.nyosegawa.alarm.ui.components.LeadPicker
import com.nyosegawa.alarm.ui.components.SectionCard
import com.nyosegawa.alarm.ui.components.SectionTitle
import com.nyosegawa.alarm.ui.theme.AppTheme
import kotlin.math.roundToInt

@Composable
fun RulesScreen(
    state: UiState,
    contentPadding: PaddingValues,
    onUpdate: ((AlarmSettings) -> AlarmSettings) -> Unit,
    onToggleLead: (Int) -> Unit,
    onToggleCalendar: (Long) -> Unit,
    onRequestCalendar: () -> Unit,
    onRequestNotifications: () -> Unit,
    onTest: () -> Unit,
) {
    val s = state.settings
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 20.dp,
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "ルール",
            color = AppTheme.colors.ink,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
        )
        SectionCard {
            SectionTitle("鳴らすタイミング")
            LeadPicker(s.leadMinutes, AlarmSettings.LEAD_CHOICES, onToggleLead)
        }
        TargetSection(state, onUpdate, onToggleCalendar)
        ExclusionSection(s, onUpdate)
        SoundSection(state, onUpdate)
        PermissionSection(state, onRequestCalendar, onRequestNotifications, onTest)
    }
}

@Composable
private fun TargetSection(
    state: UiState,
    onUpdate: ((AlarmSettings) -> AlarmSettings) -> Unit,
    onToggleCalendar: (Long) -> Unit,
) {
    val c = AppTheme.colors
    val s = state.settings
    SectionCard {
        SectionTitle("対象")
        Column(Modifier.selectableGroup()) {
            RadioRow("すべての予定", s.targetMode == TargetMode.ALL) { onUpdate { it.copy(targetMode = TargetMode.ALL) } }
            RadioRow("選んだ予定だけ", s.targetMode == TargetMode.PICKED) { onUpdate { it.copy(targetMode = TargetMode.PICKED) } }
        }
        if (state.calendars.isNotEmpty()) HorizontalDivider(color = c.divider, modifier = Modifier.padding(vertical = 6.dp))
        state.calendars.forEach { cal ->
            val checked = cal.id !in s.excludedCalendarIds
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggleCalendar(cal.id) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = null)
                Spacer(Modifier.width(12.dp))
                ColorDot(Color(cal.color.toLong() or 0xFF000000L), size = 10)
                Spacer(Modifier.width(10.dp))
                Text(cal.name, color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(cal.accountName, color = c.muted, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun ExclusionSection(s: AlarmSettings, onUpdate: ((AlarmSettings) -> AlarmSettings) -> Unit) {
    SectionCard {
        SectionTitle("鳴らさない予定")
        SwitchRow("終日の予定", s.skipAllDay) { v -> onUpdate { it.copy(skipAllDay = v) } }
        SwitchRow("参加しない予定", s.skipDeclined) { v -> onUpdate { it.copy(skipDeclined = v) } }
        SwitchRow("次の語を含む予定", s.skipKeyword) { v -> onUpdate { it.copy(skipKeyword = v) } }
        var keyword by remember { mutableStateOf(s.keyword) }
        LaunchedEffect(s.keyword) { if (s.keyword != keyword) keyword = s.keyword }
        OutlinedTextField(
            value = keyword,
            onValueChange = { v ->
                keyword = v
                onUpdate { it.copy(keyword = v) }
            },
            enabled = s.skipKeyword,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundSection(state: UiState, onUpdate: ((AlarmSettings) -> AlarmSettings) -> Unit) {
    val c = AppTheme.colors
    val s = state.settings
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        onUpdate { it.copy(soundUri = uri?.toString()) }
    }
    SectionCard {
        SectionTitle("音")
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { picker.launch(ringtonePickerIntent(s.soundUri)) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("アラーム音", color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(state.soundName, color = c.muted, fontSize = 14.sp, maxLines = 1)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = c.muted)
        }
        var volume by remember { mutableFloatStateOf(s.volumePercent.toFloat()) }
        LaunchedEffect(s.volumePercent) { volume = s.volumePercent.toFloat() }
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("音量", color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("${volume.roundToInt()}%", color = c.muted, fontSize = 14.sp)
        }
        Slider(
            value = volume,
            onValueChange = { volume = it },
            onValueChangeFinished = { onUpdate { it.copy(volumePercent = volume.roundToInt()) } },
            valueRange = 10f..100f,
            steps = 8,
            enabled = s.raiseVolume,
        )
        SwitchRow("鳴らす間だけ音量を上げる", s.raiseVolume) { v -> onUpdate { it.copy(raiseVolume = v) } }
        SwitchRow("バイブレーション", s.vibrate) { v -> onUpdate { it.copy(vibrate = v) } }
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("鳴る長さ", color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AlarmSettings.RING_SECONDS_CHOICES.forEach { seconds ->
                    val label = if (seconds < 60) "${seconds}秒" else "${seconds / 60}分"
                    ChoicePill(label, selected = s.ringSeconds == seconds) { onUpdate { it.copy(ringSeconds = seconds) } }
                }
            }
        }
    }
}

@Composable
private fun PermissionSection(
    state: UiState,
    onRequestCalendar: () -> Unit,
    onRequestNotifications: () -> Unit,
    onTest: () -> Unit,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val st = state.status
    SectionCard {
        SectionTitle("権限")
        CheckRow("カレンダー", st.calendar, onRequestCalendar)
        CheckRow("通知", st.notifications, onRequestNotifications)
        CheckRow("正確なアラーム", st.exactAlarm) { SystemChecks.exactAlarmSettings(context)?.let(context::startActivity) }
        CheckRow("バッテリーの最適化の対象外", st.batteryUnrestricted) {
            runCatching { context.startActivity(SystemChecks.batterySettings(context)) }
                .onFailure { context.startActivity(SystemChecks.appDetails(context)) }
        }
        CheckRow("ロック画面での全画面表示", st.fullScreen) { SystemChecks.fullScreenSettings(context)?.let(context::startActivity) }
        Button(
            onClick = onTest,
            colors = ButtonDefaults.buttonColors(containerColor = c.ink, contentColor = c.surface),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 10.dp),
        ) {
            Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("テストで鳴らす", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

private fun ringtonePickerIntent(current: String?): Intent =
    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "アラーム音")
        .putExtra(
            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
            current?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
        )

@Composable
private fun RadioRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(label, color = AppTheme.colors.ink, fontSize = 15.sp)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = AppTheme.colors.ink, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(end = 12.dp))
        AlarmSwitch(checked = checked, onCheckedChange = null, label = label)
    }
}

@Composable
private fun CheckRow(label: String, ok: Boolean, onFix: () -> Unit) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = if (ok) c.okContainer else c.warnContainer,
            contentColor = if (ok) c.onOkContainer else c.onWarnContainer,
            modifier = Modifier.size(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = c.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
        if (!ok) {
            TextButton(onClick = onFix, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("設定する", color = c.accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}
