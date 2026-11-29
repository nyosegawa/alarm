package com.nyosegawa.alarm.ui.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyosegawa.alarm.ui.NextAlarmUi
import com.nyosegawa.alarm.ui.UiState
import com.nyosegawa.alarm.ui.ViewRange
import com.nyosegawa.alarm.ui.components.EventRow
import com.nyosegawa.alarm.ui.components.NextAlarmCard
import com.nyosegawa.alarm.ui.components.RangeSwitcher
import com.nyosegawa.alarm.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
    state: UiState,
    contentPadding: PaddingValues,
    onRequestCalendar: () -> Unit,
    onOpenRules: () -> Unit,
    onRefresh: () -> Unit,
    onSelectRange: (ViewRange) -> Unit,
    onToggle: (String) -> Unit,
    onOpen: (String) -> Unit,
    onSkip: (NextAlarmUi) -> Unit,
) {
    val c = AppTheme.colors
    PullToRefreshBox(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.status.calendar) {
                item(key = "permission") { CalendarPermissionCard(onRequestCalendar) }
                return@LazyColumn
            }
            if (state.loaded && !state.status.allOk) {
                item(key = "setup") { SetupBanner(onOpenRules) }
            }

            state.next?.let { next ->
                item(key = "next") { NextAlarmCard(next, onSkip = { onSkip(next) }) }
            }

            item(key = "switcher") {
                Column(Modifier.padding(vertical = 4.dp)) { RangeSwitcher(state.range, onSelectRange) }
            }

            if (state.loaded && state.sections.isEmpty()) {
                item(key = "empty") {
                    Text("予定はありません", color = c.muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 24.dp))
                }
            }
            state.sections.forEach { section ->
                if (state.showDayHeaders) {
                    item(key = "day-${section.label}") {
                        Row(Modifier.padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.Bottom) {
                            Text(section.label, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            if (section.tag.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Text(section.tag, color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                items(section.rows, key = { it.key }) { row ->
                    EventRow(row, onToggle = { onToggle(row.key) }, onOpen = { onOpen(row.key) })
                }
            }
        }
    }
}

@Composable
private fun CalendarPermissionCard(onRequest: () -> Unit) {
    val c = AppTheme.colors
    Surface(shape = RoundedCornerShape(28.dp), color = c.surface) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("カレンダーへのアクセスを許可してください", color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = onRequest,
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text("許可する", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun SetupBanner(onOpenRules: () -> Unit) {
    val c = AppTheme.colors
    Surface(shape = RoundedCornerShape(20.dp), color = c.warnContainer, contentColor = c.onWarnContainer) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("権限の設定が残っています", fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenRules, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("設定する", color = c.onWarnContainer, fontWeight = FontWeight.Bold)
            }
        }
    }
}
