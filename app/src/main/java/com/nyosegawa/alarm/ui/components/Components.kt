package com.nyosegawa.alarm.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyosegawa.alarm.ui.EventRowUi
import com.nyosegawa.alarm.ui.NextAlarmUi
import com.nyosegawa.alarm.ui.ViewRange
import com.nyosegawa.alarm.ui.theme.AppTheme

@Composable
fun AlarmSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, label: String, enabled: Boolean = true) {
    val c = AppTheme.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = label },
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onAccent,
            checkedTrackColor = c.accent,
            checkedBorderColor = c.accent,
            uncheckedThumbColor = c.outline,
            uncheckedTrackColor = c.divider,
            uncheckedBorderColor = c.outline,
        ),
    )
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = AppTheme.colors.surface) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = AppTheme.colors.ink,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
fun ChoicePill(text: String, selected: Boolean, showCheck: Boolean = false, onClick: () -> Unit) {
    val c = AppTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) c.accent else c.surface,
        contentColor = if (selected) c.onAccent else c.ink,
        border = BorderStroke(1.5.dp, if (selected) c.accent else c.outline),
        modifier = Modifier.heightIn(min = 44.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showCheck && selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

/** Multi-select pills for "n minutes before". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeadPicker(selected: Set<Int>, choices: List<Int>, onToggle: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { minutes ->
            ChoicePill("${minutes}分前", selected = minutes in selected, showCheck = true) { onToggle(minutes) }
        }
    }
}

@Composable
fun ColorDot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

@Composable
fun RangeSwitcher(selected: ViewRange, onSelect: (ViewRange) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.divider, RoundedCornerShape(24.dp))
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ViewRange.entries.forEach { range ->
            val isSelected = range == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .then(if (isSelected) Modifier.shadow(1.dp, RoundedCornerShape(20.dp)) else Modifier)
                    .background(if (isSelected) c.surface else Color.Transparent, RoundedCornerShape(20.dp))
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(range) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(range.label, color = if (isSelected) c.ink else c.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun NextAlarmCard(next: NextAlarmUi, onSkip: () -> Unit) {
    val c = AppTheme.colors
    Surface(shape = RoundedCornerShape(28.dp), color = c.heroBackground, contentColor = c.heroInk) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = c.heroAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("次のアラーム", color = c.heroAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Text("あと ${next.remaining}", color = c.heroMuted, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                if (next.dayPrefix.isNotEmpty()) {
                    Text(next.dayPrefix, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(next.timeLabel, fontSize = 60.sp, lineHeight = 60.sp, fontWeight = FontWeight.ExtraBold)
                if (next.leadLabel.isNotEmpty()) {
                    Spacer(Modifier.width(12.dp))
                    Text(next.leadLabel, color = c.heroMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (next.extraCount > 0) "${next.title} ほか${next.extraCount}件" else next.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (next.detail.isNotEmpty()) Text(next.detail, color = c.heroMuted, fontSize = 13.sp)
                }
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = onSkip,
                    border = BorderStroke(1.5.dp, c.heroOutline),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(if (next.snoozed) "取り消す" else "今回は鳴らさない", color = c.heroInk, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventRow(row: EventRowUi, onToggle: () -> Unit, onOpen: () -> Unit) {
    val c = AppTheme.colors
    Surface(
        onClick = onOpen,
        enabled = row.editable,
        shape = RoundedCornerShape(20.dp),
        color = c.surface,
        modifier = Modifier.fillMaxWidth().alpha(if (row.past) 0.5f else 1f),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.width(56.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.timeLabel, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ink, maxLines = 1, softWrap = false)
                if (row.endLabel.isNotEmpty()) Text(row.endLabel, fontSize = 12.sp, color = c.muted, maxLines = 1, softWrap = false)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(row.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.ink, lineHeight = 21.sp)
                if (row.sub.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(row.color)
                        Spacer(Modifier.width(6.dp))
                        Text(row.sub, fontSize = 12.sp, color = c.muted, maxLines = 1)
                    }
                }
                if (row.offLabel != null) {
                    Chip(row.offLabel, active = false, showBell = false)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.alarms.forEach { Chip(it.label, active = !it.fired, showBell = true) }
                    }
                }
            }
            if (row.showSwitch) {
                AlarmSwitch(checked = row.enabled, onCheckedChange = { onToggle() }, label = "${row.title}のアラーム")
            }
        }
    }
}

@Composable
private fun Chip(text: String, active: Boolean, showBell: Boolean) {
    val c = AppTheme.colors
    Row(
        Modifier
            .heightIn(min = 28.dp)
            .background(if (active) c.accentContainer else c.background, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (active) c.onAccentContainer else c.muted
        if (showBell) {
            Icon(Icons.Rounded.Notifications, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
