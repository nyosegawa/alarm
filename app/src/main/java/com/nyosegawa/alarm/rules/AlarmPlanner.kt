package com.nyosegawa.alarm.rules

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs

/** Decides which events ring and when. Pure Kotlin, so it is unit-tested on the JVM. */
object AlarmPlanner {

    private const val MINUTE_MS = 60_000L

    /** Why the rules alone would skip [event], or null if it rings. */
    fun ruleReason(event: EventInstance, settings: AlarmSettings): OffReason? {
        val keyword = settings.keyword.trim()
        return when {
            event.calendarId in settings.excludedCalendarIds -> OffReason.CALENDAR_EXCLUDED
            settings.skipDeclined && event.declined -> OffReason.DECLINED
            settings.skipAllDay && event.allDay -> OffReason.ALL_DAY
            settings.skipKeyword && keyword.isNotEmpty() &&
                (event.title.contains(keyword, ignoreCase = true) ||
                    event.description.contains(keyword, ignoreCase = true)) -> OffReason.KEYWORD
            settings.targetMode == TargetMode.PICKED -> OffReason.NOT_PICKED
            else -> null
        }
    }

    fun decide(
        event: EventInstance,
        settings: AlarmSettings,
        override: EventOverride?,
        zone: ZoneId,
    ): Decision {
        val customLeads = !override?.leadMinutes.isNullOrEmpty()
        val leads = (if (customLeads) override!!.leadMinutes!! else settings.leadMinutes)
            .ifEmpty { AlarmSettings.DEFAULT_LEADS }
            .sortedDescending()
        val alarmAts = if (event.allDay) {
            listOf(allDayAlarmAt(event.begin, settings.allDayAlarmMinuteOfDay, zone))
        } else {
            leads.map { event.begin - it * MINUTE_MS }
        }
        val shownLeads = if (event.allDay) emptyList() else leads
        // Canceled events never ring, even when turned on per event.
        if (event.canceled) {
            return Decision(event, false, shownLeads, alarmAts, OffReason.CANCELED, customLeads)
        }
        val ruleReason = ruleReason(event, settings)
        val enabled = override?.enabled ?: (ruleReason == null)
        val offReason = when {
            enabled -> null
            override?.enabled == false -> OffReason.TURNED_OFF
            else -> ruleReason
        }
        return Decision(event, enabled, shownLeads, alarmAts, offReason, customLeads)
    }

    /** Future alarms in time order; alarms in the same minute are merged. */
    fun plan(
        events: List<EventInstance>,
        settings: AlarmSettings,
        overrides: Map<String, EventOverride>,
        firedKeys: Set<String>,
        now: Long,
        zone: ZoneId,
    ): List<PlannedAlarm> = events
        .asSequence()
        .distinctBy { it.key }
        .map { decide(it, settings, overrides[it.key], zone) }
        .filter { it.enabled }
        .flatMap { d -> d.alarmAts.map { at -> at to d.event } }
        .filter { (at, event) -> at > now && EventInstance.alarmKey(event.key, at) !in firedKeys }
        .groupBy { (at, _) -> at / MINUTE_MS }
        .toSortedMap()
        .map { (_, pairs) ->
            PlannedAlarm(
                alarmAt = pairs.minOf { it.first },
                events = pairs.map { it.second }.distinctBy { it.key }.sortedBy { it.begin },
            )
        }

    /**
     * Keys among [keys] whose events still exist and ring. With [alarmAt], an event must also still
     * ring at that minute; without it (snooze), being enabled is enough.
     */
    fun stillRinging(
        keys: Collection<String>,
        events: List<EventInstance>,
        settings: AlarmSettings,
        overrides: Map<String, EventOverride>,
        zone: ZoneId,
        alarmAt: Long? = null,
    ): Set<String> {
        val byKey = events.associateBy { it.key }
        return keys.filterTo(mutableSetOf()) { key ->
            val event = byKey[key] ?: return@filterTo false
            val d = decide(event, settings, overrides[key], zone)
            d.enabled && (alarmAt == null || d.alarmAts.any { abs(it - alarmAt) < MINUTE_MS })
        }
    }

    /** All-day events are stored at UTC midnight; ring at a local time on that date. */
    fun allDayAlarmAt(beginUtcMidnight: Long, minuteOfDay: Int, zone: ZoneId): Long {
        val date = Instant.ofEpochMilli(beginUtcMidnight).atZone(ZoneOffset.UTC).toLocalDate()
        return date.atStartOfDay(zone).plusMinutes(minuteOfDay.toLong()).toInstant().toEpochMilli()
    }

    /** Toggles a lead time but never removes the last one. */
    fun toggleLead(current: Set<Int>, minutes: Int): Set<Int> = when {
        minutes !in current -> current + minutes
        current.size > 1 -> current - minutes
        else -> current
    }
}
