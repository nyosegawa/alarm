package com.nyosegawa.alarm.ui

import androidx.compose.ui.graphics.Color
import com.nyosegawa.alarm.calendar.CalendarInfo
import com.nyosegawa.alarm.rules.AlarmSettings
import com.nyosegawa.alarm.system.SystemStatus

enum class ViewRange(val label: String) {
    TODAY("今日"),
    TOMORROW("明日"),
    THIS_WEEK("今週"),
    NEXT_WEEK("来週"),
}

data class AlarmChipUi(val label: String, val fired: Boolean)

data class EventRowUi(
    val key: String,
    val title: String,
    val timeLabel: String,
    val endLabel: String,
    val sub: String,
    val color: Color,
    val enabled: Boolean,
    val past: Boolean,
    val showSwitch: Boolean,
    val alarms: List<AlarmChipUi>,
    /** Shown instead of [alarms] when the event does not ring. */
    val offLabel: String?,
    val editable: Boolean,
)

data class DaySection(val label: String, val tag: String, val rows: List<EventRowUi>)

data class NextAlarmUi(
    /** Every event that rings at this time; skipping applies to all of them. */
    val keys: List<String>,
    val timeLabel: String,
    val dayPrefix: String,
    val title: String,
    val detail: String,
    val leadLabel: String,
    val remaining: String,
    val extraCount: Int,
    val snoozed: Boolean = false,
)

data class EventSheetUi(
    val key: String,
    val title: String,
    val sub: String,
    val whenLabel: String,
    val color: Color,
    val enabled: Boolean,
    val allDay: Boolean,
    val useRule: Boolean,
    val ruleLeadsLabel: String,
    val leads: Set<Int>,
)

data class UiState(
    val loaded: Boolean = false,
    val status: SystemStatus = SystemStatus(),
    val range: ViewRange = ViewRange.TODAY,
    val sections: List<DaySection> = emptyList(),
    val showDayHeaders: Boolean = false,
    val next: NextAlarmUi? = null,
    val syncing: Boolean = false,
    val sheet: EventSheetUi? = null,
    val settings: AlarmSettings = AlarmSettings(),
    val calendars: List<CalendarInfo> = emptyList(),
    val soundName: String = "",
)
