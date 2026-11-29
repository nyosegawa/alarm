package com.nyosegawa.alarm.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formats {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.JAPAN)
    private val dateFormat = DateTimeFormatter.ofPattern("M月d日(E)", Locale.JAPAN)

    fun time(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(timeFormat)

    fun date(date: LocalDate): String = date.format(dateFormat)

    fun eventTimeRange(begin: Long, end: Long, allDay: Boolean): String =
        if (allDay) "終日" else "${time(begin)} – ${time(end)}"

    /** "1時間12分" / "12分", rounded up. */
    fun remaining(ms: Long): String {
        if (ms <= 60_000L) return "1分以内"
        val totalMinutes = (ms + 59_999L) / 60_000L
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0L -> "${minutes}分"
            minutes == 0L -> "${hours}時間"
            else -> "${hours}時間${minutes}分"
        }
    }
}
