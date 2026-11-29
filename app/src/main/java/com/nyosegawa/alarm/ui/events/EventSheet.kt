package com.nyosegawa.alarm.ui.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyosegawa.alarm.rules.AlarmSettings
import com.nyosegawa.alarm.ui.EventSheetUi
import com.nyosegawa.alarm.ui.components.AlarmSwitch
import com.nyosegawa.alarm.ui.components.ChoicePill
import com.nyosegawa.alarm.ui.components.ColorDot
import com.nyosegawa.alarm.ui.components.LeadPicker
import com.nyosegawa.alarm.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventSheet(
    sheet: EventSheetUi,
    onDismiss: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onUseRule: () -> Unit,
    onUseCustom: () -> Unit,
    onToggleLead: (Int) -> Unit,
    onAddLead: (Int) -> Unit,
) {
    val c = AppTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(sheet)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .toggleable(value = sheet.enabled, role = Role.Switch, onValueChange = onSetEnabled),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("鳴らす", color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                AlarmSwitch(checked = sheet.enabled, onCheckedChange = null, label = "鳴らす")
            }

            if (sheet.enabled && !sheet.allDay) {
                Column(Modifier.selectableGroup()) {
                    ModeRow("ルールと同じ(${sheet.ruleLeadsLabel})", selected = sheet.useRule, onSelect = onUseRule)
                    ModeRow("この予定だけ変更", selected = !sheet.useRule, onSelect = onUseCustom)
                }
                if (!sheet.useRule) {
                    Column(Modifier.padding(start = 36.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val choices = (AlarmSettings.LEAD_CHOICES + sheet.leads).distinct().sorted()
                        LeadPicker(sheet.leads, choices, onToggleLead)
                        CustomLeadInput(onAddLead)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = c.ink, contentColor = c.surface),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("完了", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun Header(sheet: EventSheetUi) {
    val c = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (sheet.sub.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorDot(sheet.color)
                Spacer(Modifier.width(6.dp))
                Text(sheet.sub, color = c.muted, fontSize = 12.sp)
            }
        }
        Text(sheet.title, color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(sheet.whenLabel, color = c.muted, fontSize = 14.sp)
    }
}

/** "その他" pill that expands into a minutes field. */
@Composable
private fun CustomLeadInput(onAdd: (Int) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    if (!editing) {
        ChoicePill("その他", selected = false) { editing = true }
        return
    }
    val minutes = text.toIntOrNull()?.takeIf { it in AlarmSettings.CUSTOM_LEAD_RANGE }
    val submit = {
        minutes?.let(onAdd)
        text = ""
        editing = false
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { v -> text = v.filter(Char::isDigit).take(4) },
            singleLine = true,
            suffix = { Text("分前") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.width(140.dp),
        )
        TextButton(onClick = submit, enabled = minutes != null, modifier = Modifier.heightIn(min = 44.dp)) {
            Text("追加", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ModeRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(label, color = AppTheme.colors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
