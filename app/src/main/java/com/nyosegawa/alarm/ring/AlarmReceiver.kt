package com.nyosegawa.alarm.ring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.nyosegawa.alarm.calendar.CalendarSource
import com.nyosegawa.alarm.data.AlarmStore
import com.nyosegawa.alarm.rules.AlarmPlanner
import com.nyosegawa.alarm.rules.EventInstance
import com.nyosegawa.alarm.schedule.AlarmScheduler
import com.nyosegawa.alarm.schedule.runAsync
import java.time.ZoneId

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val payload = RingPayload.from(intent) ?: return
        when (intent.action) {
            ACTION_FIRE -> runAsync {
                AlarmStore.get(context).markFired(payload.events.map { EventInstance.alarmKey(it.key, payload.alarmAt) })
                ring(context, payload, alarmAt = payload.alarmAt)
                AlarmScheduler.reschedule(context)
            }
            ACTION_SNOOZE_FIRE -> runAsync {
                AlarmStore.get(context).clearSnooze()
                ring(context, payload, alarmAt = null)
            }
        }
    }

    /** Rings only the events that still ring now; rings as scheduled if the calendar is unreadable. */
    private fun ring(context: Context, payload: RingPayload, alarmAt: Long?) {
        val source = CalendarSource(context)
        val toRing = if (payload.test || !source.hasPermission()) {
            payload
        } else {
            val store = AlarmStore.get(context)
            val now = System.currentTimeMillis()
            val keep = AlarmPlanner.stillRinging(
                keys = payload.events.map { it.key },
                events = source.instances(now - DAY_MS, now + 2 * DAY_MS),
                settings = store.settings(),
                overrides = store.overrides(),
                zone = ZoneId.systemDefault(),
                alarmAt = alarmAt,
            )
            payload.copy(events = payload.events.filter { it.key in keep }).takeIf { it.events.isNotEmpty() }
        }
        if (toRing == null) {
            Log.i(TAG, "skipped: events were turned off or removed")
        } else {
            RingingService.start(context, toRing)
        }
    }

    companion object {
        const val ACTION_FIRE = "com.nyosegawa.alarm.action.FIRE"
        const val ACTION_SNOOZE_FIRE = "com.nyosegawa.alarm.action.SNOOZE_FIRE"
        private const val TAG = "AlarmReceiver"
        private const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
