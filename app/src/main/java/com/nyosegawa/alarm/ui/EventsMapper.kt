package com.nyosegawa.alarm.ui

import androidx.compose.ui.graphics.Color
import com.nyosegawa.alarm.data.Snooze
import com.nyosegawa.alarm.rules.AlarmSettings
import com.nyosegawa.alarm.rules.Decision
import com.nyosegawa.alarm.rules.EventInstance
import com.nyosegawa.alarm.rules.OffReason
import com.nyosegawa.alarm.rules.PlannedAlarm
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/** Turns planner decisions into what the screens show. */
class EventsMapper(
    private val now: Long,
    private val zone: ZoneId,
    private val fired: Set<String>,
    private val settings: AlarmSettings,
) {
    private val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

    fun sections(decisions: List<Decision>, range: ViewRange): List<DaySection> {
        val (first, last) = dates(range, today)
        val byDate = decisions.groupBy { dateOf(it.event) }
        return generateSequence(first) { it.plusDays(1) }
            .takeWhile { !it.isAfter(last) }
            .mapNotNull { date ->
                val rows = byDate[date].orEmpty().map(::row)
                if (rows.isEmpty()) null else DaySection(Formats.date(date), dayTag(date), rows)
            }
            .toList()
    }

    fun next(plan: List<PlannedAlarm>, decisions: Map<String, Decision>, snooze: Snooze?): NextAlarmUi? {
        val first = plan.firstOrNull()
        if (snooze != null && snooze.at > now && (first == null || snooze.at < first.alarmAt)) {
            return NextAlarmUi(
                keys = snooze.keys,
                timeLabel = Formats.time(snooze.at),
                dayPrefix = "",
                title = snooze.title,
                detail = "",
                leadLabel = "スヌーズ",
                remaining = Formats.remaining(snooze.at - now),
                extraCount = snooze.keys.size - 1,
                snoozed = true,
            )
        }
        val alarm = first ?: return null
        val e = alarm.events.first()
        val lead = decisions[e.key]?.let { d ->
            d.leadMinutes.getOrNull(d.alarmAts.indexOfFirst { abs(it - alarm.alarmAt) < MINUTE_MS })
        }
        val alarmDate = Instant.ofEpochMilli(alarm.alarmAt).atZone(zone).toLocalDate()
        return NextAlarmUi(
            keys = alarm.events.map { it.key },
            timeLabel = Formats.time(alarm.alarmAt),
            dayPrefix = if (alarmDate == today) "" else dayTag(alarmDate).ifEmpty { Formats.date(alarmDate) },
            title = e.title,
            detail = (if (e.allDay) "終日" else Formats.time(e.begin) + " から") + place(e, " · "),
            leadLabel = lead?.let { "${it}分前" }.orEmpty(),
            remaining = Formats.remaining(alarm.alarmAt - now),
            extraCount = alarm.events.size - 1,
        )
    }

    fun sheet(d: Decision): EventSheetUi {
        val e = d.event
        return EventSheetUi(
            key = e.key,
            title = e.title,
            sub = e.calendarName + place(e, " · "),
            whenLabel = Formats.date(dateOf(e)) + " " + Formats.eventTimeRange(e.begin, e.end, e.allDay),
            color = colorOf(e),
            enabled = d.enabled,
            allDay = e.allDay,
            useRule = !d.customLeads,
            ruleLeadsLabel = settings.leadMinutes.sortedDescending().joinToString("・") { "${it}分前" },
            leads = d.leadMinutes.toSet(),
        )
    }

    private fun row(d: Decision): EventRowUi {
        val e = d.event
        val past = !e.allDay && e.end <= now
        val alarms = if (e.allDay) {
            listOf(AlarmChipUi("朝 ${Formats.time(d.alarmAts.first())}", d.alarmAts.first() <= now))
        } else {
            d.alarmAts.zip(d.leadMinutes).map { (at, lead) ->
                AlarmChipUi("${lead}分前 ${Formats.time(at)}", at <= now || EventInstance.alarmKey(e.key, at) in fired)
            }
        }
        return EventRowUi(
            key = e.key,
            title = e.title,
            timeLabel = if (e.allDay) "終日" else Formats.time(e.begin),
            endLabel = if (e.allDay) "" else Formats.time(e.end),
            sub = e.calendarName + place(e, " · "),
            color = colorOf(e),
            enabled = d.enabled,
            past = past,
            showSwitch = !past && !e.canceled,
            alarms = alarms,
            offLabel = offLabel(d, past),
            editable = !past && !e.canceled,
        )
    }

    private fun offLabel(d: Decision, past: Boolean): String? = when {
        past -> "終了"
        d.event.canceled -> "キャンセル"
        d.enabled -> null
        else -> when (d.offReason) {
            OffReason.ALL_DAY -> "終日の予定"
            OffReason.DECLINED -> "参加しない予定"
            OffReason.KEYWORD -> "除外する語を含む"
            OffReason.CALENDAR_EXCLUDED -> "対象外のカレンダー"
            else -> "鳴らさない"
        }
    }

    private fun dayTag(date: LocalDate): String = when (date) {
        today -> "今日"
        today.plusDays(1) -> "明日"
        else -> ""
    }

    /** All-day events are stored at UTC midnight, so their date is read in UTC. */
    private fun dateOf(e: EventInstance): LocalDate =
        Instant.ofEpochMilli(e.begin).atZone(if (e.allDay) ZoneOffset.UTC else zone).toLocalDate()

    private fun place(e: EventInstance, prefix: String) = if (e.location.isBlank()) "" else prefix + e.location

    private fun colorOf(e: EventInstance) = Color(e.color.toLong() or 0xFF000000L)

    companion object {
        private const val MINUTE_MS = 60_000L

        /** Weeks start on Monday; "this week" starts today. */
        fun dates(range: ViewRange, today: LocalDate): Pair<LocalDate, LocalDate> {
            val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            return when (range) {
                ViewRange.TODAY -> today to today
                ViewRange.TOMORROW -> today.plusDays(1) to today.plusDays(1)
                ViewRange.THIS_WEEK -> today to today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                ViewRange.NEXT_WEEK -> nextMonday to nextMonday.plusDays(6)
            }
        }
    }
}
