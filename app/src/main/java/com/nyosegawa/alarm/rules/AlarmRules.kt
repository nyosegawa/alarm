package com.nyosegawa.alarm.rules

enum class TargetMode {
    /** Every event except those matching an exclusion rule. */
    ALL,

    /** Only events turned on individually. */
    PICKED,
}

data class AlarmSettings(
    /** Minutes before the event; one alarm per value. Never empty. */
    val leadMinutes: Set<Int> = DEFAULT_LEADS,
    val targetMode: TargetMode = TargetMode.ALL,
    val excludedCalendarIds: Set<Long> = emptySet(),
    val skipAllDay: Boolean = true,
    val skipDeclined: Boolean = true,
    val skipKeyword: Boolean = true,
    val keyword: String = "#noalarm",
    /** null = the device's default alarm sound. */
    val soundUri: String? = null,
    /** Raise the alarm volume to [volumePercent] while ringing, then restore it. */
    val raiseVolume: Boolean = true,
    val volumePercent: Int = 100,
    val vibrate: Boolean = true,
    val ringSeconds: Int = 60,
    val snoozeMinutes: Int = 5,
    /** Minutes after midnight at which all-day events ring. */
    val allDayAlarmMinuteOfDay: Int = 7 * 60 + 30,
) {
    companion object {
        val DEFAULT_LEADS = setOf(10, 5)
        val LEAD_CHOICES = listOf(2, 5, 10, 15, 30, 60, 120)

        /** Bounds for a custom per-event lead time (up to one day). */
        val CUSTOM_LEAD_RANGE = 1..1440
        val RING_SECONDS_CHOICES = listOf(30, 60, 180)
    }
}

/** One occurrence of an event from the Calendar Provider. */
data class EventInstance(
    val eventId: Long,
    /** Epoch millis; UTC midnight for all-day events. */
    val begin: Long,
    val end: Long,
    val title: String,
    val description: String = "",
    val location: String = "",
    val allDay: Boolean = false,
    val calendarId: Long = 0,
    val calendarName: String = "",
    val color: Int = 0,
    val declined: Boolean = false,
    val canceled: Boolean = false,
) {
    /** Event id + begin, so each occurrence of a recurring event is distinct. */
    val key: String get() = keyOf(eventId, begin)

    companion object {
        fun keyOf(eventId: Long, begin: Long) = "$eventId:$begin"

        /** An event can ring several times, so fired alarms are keyed by event and time. */
        fun alarmKey(eventKey: String, alarmAt: Long) = "$eventKey@$alarmAt"

        /** Begin time from an event key or an alarm key. */
        fun beginOf(key: String): Long? = key.substringAfter(':').substringBefore('@').toLongOrNull()
    }
}

/** Per-event changes; null fields follow the rules. */
data class EventOverride(
    val enabled: Boolean? = null,
    val leadMinutes: Set<Int>? = null,
)

enum class OffReason {
    CANCELED,
    TURNED_OFF,
    CALENDAR_EXCLUDED,
    DECLINED,
    ALL_DAY,
    KEYWORD,
    NOT_PICKED,
}

data class Decision(
    val event: EventInstance,
    val enabled: Boolean,
    /** Descending (earliest alarm first). Empty for all-day events. */
    val leadMinutes: List<Int>,
    /** Ascending. Filled even when disabled. */
    val alarmAts: List<Long>,
    val offReason: OffReason?,
    val customLeads: Boolean,
)

/** Events that ring at the same minute. */
data class PlannedAlarm(
    val alarmAt: Long,
    val events: List<EventInstance>,
)
