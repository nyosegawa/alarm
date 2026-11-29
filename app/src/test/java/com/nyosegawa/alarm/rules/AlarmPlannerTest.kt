package com.nyosegawa.alarm.rules

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmPlannerTest {

    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val minute = 60_000L

    private fun at(hour: Int, min: Int): Long =
        LocalDateTime.of(2026, 11, 30, hour, min).atZone(tokyo).toInstant().toEpochMilli()

    private fun timed(id: Long, hour: Int, min: Int, title: String = "予定$id", calendarId: Long = 1) =
        EventInstance(eventId = id, begin = at(hour, min), end = at(hour, min) + 30 * minute, title = title, calendarId = calendarId)

    private fun allDay(id: Long, date: LocalDate) = EventInstance(
        eventId = id,
        begin = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        end = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        title = "終日",
        allDay = true,
    )

    private fun plan(
        events: List<EventInstance>,
        settings: AlarmSettings = AlarmSettings(),
        overrides: Map<String, EventOverride> = emptyMap(),
        fired: Set<String> = emptySet(),
        now: Long = at(9, 0),
    ) = AlarmPlanner.plan(events, settings, overrides, fired, now, tokyo)

    @Test
    fun eachLeadTimeProducesItsOwnAlarmInTimeOrder() {
        val d = AlarmPlanner.decide(timed(1, 15, 0), AlarmSettings(leadMinutes = setOf(5, 10)), null, tokyo)
        assertTrue(d.enabled)
        assertEquals(listOf(10, 5), d.leadMinutes)
        assertEquals(listOf(at(14, 50), at(14, 55)), d.alarmAts)
    }

    @Test
    fun overrideLeadsReplaceRuleLeads() {
        val d = AlarmPlanner.decide(
            timed(1, 19, 0),
            AlarmSettings(leadMinutes = setOf(10, 5)),
            EventOverride(leadMinutes = setOf(30)),
            tokyo,
        )
        assertEquals(listOf(at(18, 30)), d.alarmAts)
        assertTrue(d.customLeads)
    }

    @Test
    fun firingOneAlarmOfAnEventKeepsItsOtherAlarm() {
        val event = timed(1, 15, 0)
        val result = plan(
            events = listOf(event),
            settings = AlarmSettings(leadMinutes = setOf(10, 5)),
            fired = setOf(EventInstance.alarmKey(event.key, at(14, 50))),
            now = at(14, 50),
        )
        assertEquals(listOf(at(14, 55)), result.map { it.alarmAt })
    }

    @Test
    fun alarmsOfDifferentEventsAtTheSameMinuteAreGrouped() {
        val a = timed(1, 15, 0)
        val b = timed(2, 15, 5)
        // a - 5 min and b - 10 min are both 14:55.
        val result = plan(listOf(a, b), AlarmSettings(leadMinutes = setOf(10, 5)), now = at(14, 0))
        assertEquals(listOf(at(14, 50), at(14, 55), at(15, 0)), result.map { it.alarmAt })
        assertEquals(setOf(a.key, b.key), result[1].events.map { it.key }.toSet())
    }

    @Test
    fun allDayEventIsSkippedByDefaultButRingsOnceAtMorningInLocalZoneWhenTurnedOn() {
        val event = allDay(2, LocalDate.of(2026, 11, 30))
        val off = AlarmPlanner.decide(event, AlarmSettings(), null, tokyo)
        assertFalse(off.enabled)
        assertEquals(OffReason.ALL_DAY, off.offReason)

        // Stored at UTC midnight, but must ring once at 7:30 on Nov 30 in Tokyo, not the day before.
        val on = AlarmPlanner.decide(event, AlarmSettings(), EventOverride(enabled = true), tokyo)
        assertTrue(on.enabled)
        assertEquals(listOf(at(7, 30)), on.alarmAts)
    }

    @Test
    fun declinedAndKeywordEventsAreSkipped() {
        val settings = AlarmSettings(keyword = "#noalarm")
        val declined = timed(3, 10, 0).copy(declined = true)
        val keyword = timed(4, 11, 0).copy(description = "メモ #NoAlarm")
        assertEquals(OffReason.DECLINED, AlarmPlanner.decide(declined, settings, null, tokyo).offReason)
        assertEquals(OffReason.KEYWORD, AlarmPlanner.decide(keyword, settings, null, tokyo).offReason)
    }

    @Test
    fun disabledExclusionRulesLetEventsRing() {
        val settings = AlarmSettings(skipDeclined = false, skipKeyword = false)
        assertTrue(AlarmPlanner.decide(timed(3, 10, 0).copy(declined = true), settings, null, tokyo).enabled)
        assertTrue(AlarmPlanner.decide(timed(4, 11, 0, title = "#noalarm"), settings, null, tokyo).enabled)
    }

    @Test
    fun excludedCalendarIsSkippedUnlessTurnedOnForTheEvent() {
        val settings = AlarmSettings(excludedCalendarIds = setOf(9))
        val event = timed(5, 12, 0, calendarId = 9)
        assertEquals(OffReason.CALENDAR_EXCLUDED, AlarmPlanner.decide(event, settings, null, tokyo).offReason)
        assertTrue(AlarmPlanner.decide(event, settings, EventOverride(enabled = true), tokyo).enabled)
    }

    @Test
    fun pickedModeRingsOnlyEventsTurnedOn() {
        val a = timed(1, 13, 0)
        val b = timed(2, 15, 0)
        val result = plan(
            events = listOf(a, b),
            settings = AlarmSettings(targetMode = TargetMode.PICKED, leadMinutes = setOf(10)),
            overrides = mapOf(b.key to EventOverride(enabled = true)),
        )
        assertEquals(listOf(b.key), result.flatMap { it.events }.map { it.key })
    }

    @Test
    fun turningOffAnEventIsReportedAsTurnedOff() {
        val d = AlarmPlanner.decide(timed(1, 13, 0), AlarmSettings(), EventOverride(enabled = false), tokyo)
        assertFalse(d.enabled)
        assertEquals(OffReason.TURNED_OFF, d.offReason)
    }

    @Test
    fun canceledEventNeverRingsEvenWhenTurnedOn() {
        val event = timed(1, 13, 0).copy(canceled = true)
        assertFalse(AlarmPlanner.decide(event, AlarmSettings(), EventOverride(enabled = true), tokyo).enabled)
    }

    @Test
    fun planSkipsAlarmsThatAlreadyPassed() {
        val result = plan(listOf(timed(1, 9, 30), timed(2, 19, 0)), AlarmSettings(leadMinutes = setOf(10)), now = at(11, 38))
        assertEquals(listOf(at(18, 50)), result.map { it.alarmAt })
    }

    @Test
    fun recurringInstancesWithSameEventIdAreKeptApart() {
        val first = timed(7, 10, 0)
        val week = 7 * 24 * 60 * minute
        val second = first.copy(begin = first.begin + week, end = first.end + week)
        val result = plan(
            events = listOf(first, second),
            settings = AlarmSettings(leadMinutes = setOf(10)),
            overrides = mapOf(first.key to EventOverride(enabled = false)),
            now = at(8, 0),
        )
        assertEquals(listOf(second.key), result.flatMap { it.events }.map { it.key })
    }

    @Test
    fun snoozeKeepsOnlyEventsThatStillExistAndAreOn() {
        val kept = timed(1, 15, 0)
        val turnedOff = timed(2, 15, 0)
        val deletedKey = timed(3, 15, 0).key
        val result = AlarmPlanner.stillRinging(
            keys = listOf(kept.key, turnedOff.key, deletedKey),
            events = listOf(kept, turnedOff),
            settings = AlarmSettings(),
            overrides = mapOf(turnedOff.key to EventOverride(enabled = false)),
            zone = tokyo,
        )
        assertEquals(setOf(kept.key), result)
    }

    @Test
    fun scheduledAlarmIsDroppedWhenItsLeadTimeWasRemoved() {
        val event = timed(1, 15, 0)
        val keys = listOf(event.key)
        val events = listOf(event)
        val settings = AlarmSettings(leadMinutes = setOf(10))
        assertEquals(setOf(event.key), AlarmPlanner.stillRinging(keys, events, settings, emptyMap(), tokyo, alarmAt = at(14, 50)))
        // The 5-minute alarm was registered earlier, but 5 is no longer selected.
        assertEquals(emptySet<String>(), AlarmPlanner.stillRinging(keys, events, settings, emptyMap(), tokyo, alarmAt = at(14, 55)))
    }

    @Test
    fun toggleLeadKeepsAtLeastOneChoice() {
        assertEquals(setOf(10, 5), AlarmPlanner.toggleLead(setOf(10), 5))
        assertEquals(setOf(5), AlarmPlanner.toggleLead(setOf(10, 5), 10))
        assertEquals(setOf(5), AlarmPlanner.toggleLead(setOf(5), 5))
    }

    @Test
    fun beginIsReadFromBothEventKeysAndAlarmKeys() {
        val event = timed(3, 15, 0)
        assertEquals(event.begin, EventInstance.beginOf(event.key))
        assertEquals(event.begin, EventInstance.beginOf(EventInstance.alarmKey(event.key, at(14, 50))))
    }
}
