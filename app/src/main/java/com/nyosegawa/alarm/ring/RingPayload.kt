package com.nyosegawa.alarm.ring

import android.content.Intent
import com.nyosegawa.alarm.rules.EventInstance
import com.nyosegawa.alarm.rules.PlannedAlarm

data class RingEvent(
    val key: String,
    val title: String,
    val begin: Long,
    val end: Long,
    val location: String,
    val allDay: Boolean,
)

/** Event data passed to the ringing components via Intent extras. */
data class RingPayload(
    val events: List<RingEvent>,
    val alarmAt: Long,
    val test: Boolean = false,
) {
    fun writeTo(intent: Intent): Intent = intent.apply {
        putExtra(EXTRA_KEYS, events.map { it.key }.toTypedArray())
        putExtra(EXTRA_TITLES, events.map { it.title }.toTypedArray())
        putExtra(EXTRA_BEGINS, events.map { it.begin }.toLongArray())
        putExtra(EXTRA_ENDS, events.map { it.end }.toLongArray())
        putExtra(EXTRA_LOCATIONS, events.map { it.location }.toTypedArray())
        putExtra(EXTRA_ALL_DAY, events.map { it.allDay }.toBooleanArray())
        putExtra(EXTRA_ALARM_AT, alarmAt)
        putExtra(EXTRA_TEST, test)
    }

    companion object {
        const val TEST_KEY_PREFIX = "test:"
        private const val EXTRA_KEYS = "keys"
        private const val EXTRA_TITLES = "titles"
        private const val EXTRA_BEGINS = "begins"
        private const val EXTRA_ENDS = "ends"
        private const val EXTRA_LOCATIONS = "locations"
        private const val EXTRA_ALL_DAY = "allDay"
        private const val EXTRA_ALARM_AT = "alarmAt"
        private const val EXTRA_TEST = "test"

        fun from(intent: Intent?): RingPayload? {
            intent ?: return null
            val keys = intent.getStringArrayExtra(EXTRA_KEYS) ?: return null
            val titles = intent.getStringArrayExtra(EXTRA_TITLES) ?: return null
            val begins = intent.getLongArrayExtra(EXTRA_BEGINS) ?: return null
            val ends = intent.getLongArrayExtra(EXTRA_ENDS) ?: return null
            val locations = intent.getStringArrayExtra(EXTRA_LOCATIONS) ?: return null
            val allDay = intent.getBooleanArrayExtra(EXTRA_ALL_DAY) ?: return null
            val events = keys.indices.map { i ->
                RingEvent(keys[i], titles[i], begins[i], ends[i], locations[i], allDay[i])
            }
            if (events.isEmpty()) return null
            return RingPayload(
                events = events,
                alarmAt = intent.getLongExtra(EXTRA_ALARM_AT, System.currentTimeMillis()),
                test = intent.getBooleanExtra(EXTRA_TEST, false),
            )
        }

        fun of(alarm: PlannedAlarm): RingPayload = RingPayload(alarm.events.map { it.toRingEvent() }, alarm.alarmAt)

        fun test(now: Long): RingPayload = RingPayload(
            events = listOf(
                RingEvent(
                    key = "$TEST_KEY_PREFIX$now",
                    title = "テストのアラーム",
                    begin = now + 10 * 60_000L,
                    end = now + 40 * 60_000L,
                    location = "",
                    allDay = false,
                ),
            ),
            alarmAt = now,
            test = true,
        )
    }
}

fun EventInstance.toRingEvent() = RingEvent(key, title, begin, end, location, allDay)
