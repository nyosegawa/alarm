package com.nyosegawa.alarm.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.nyosegawa.alarm.AlarmApp
import com.nyosegawa.alarm.MainActivity
import com.nyosegawa.alarm.calendar.CalendarSource
import com.nyosegawa.alarm.data.AlarmStore
import com.nyosegawa.alarm.data.Snooze
import com.nyosegawa.alarm.ring.AlarmReceiver
import com.nyosegawa.alarm.ring.RingPayload
import com.nyosegawa.alarm.rules.AlarmPlanner
import com.nyosegawa.alarm.rules.PlannedAlarm
import com.nyosegawa.alarm.widget.NextAlarmWidget
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * Registers only the next alarm with AlarmManager, like a clock app, and registers the
 * following one when it fires. Idempotent, so any trigger can call it.
 */
object AlarmScheduler {

    private const val TAG = "AlarmScheduler"
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val REQUEST_FIRE = 1
    private const val REQUEST_SNOOZE = 2
    private const val REQUEST_SHOW = 3

    @Synchronized
    fun reschedule(context: Context): List<PlannedAlarm> {
        val app = context.applicationContext
        val store = AlarmStore.get(app)
        val now = System.currentTimeMillis()
        store.prune(now)
        val source = CalendarSource(app)
        val events = source.instances(now - DAY_MS, now + 3 * DAY_MS)
        val settings = store.settings()
        val overrides = store.overrides()
        val zone = ZoneId.systemDefault()
        val plan = AlarmPlanner.plan(events, settings, overrides, store.firedKeys(), now, zone)
        store.snooze()?.let { snooze ->
            val stale = snooze.at < now - DAY_MS
            val isTest = snooze.keys.all { it.startsWith(RingPayload.TEST_KEY_PREFIX) }
            val gone = !isTest && source.hasPermission() &&
                AlarmPlanner.stillRinging(snooze.keys, events, settings, overrides, zone).isEmpty()
            if (stale || gone) cancelSnooze(app)
        }
        val next = plan.firstOrNull()
        if (next == null) {
            cancel(app, AlarmReceiver.ACTION_FIRE, REQUEST_FIRE)
        } else {
            val intent = RingPayload.of(next).writeTo(
                Intent(app, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_FIRE),
            )
            setAlarm(app, next.alarmAt, broadcast(app, REQUEST_FIRE, intent))
        }
        Log.i(TAG, "planned ${plan.size} alarms, next at ${next?.alarmAt}")
        store.saveUpcoming(plan)
        AlarmApp.scope.launch { NextAlarmWidget.updateAll(app) }
        return plan
    }

    fun scheduleSnooze(context: Context, payload: RingPayload, at: Long) {
        val app = context.applicationContext
        val intent = payload.writeTo(
            Intent(app, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_SNOOZE_FIRE),
        )
        setAlarm(app, at, broadcast(app, REQUEST_SNOOZE, intent))
        AlarmStore.get(app).saveSnooze(Snooze(at, payload.events.map { it.key }, payload.events.first().title))
    }

    fun cancelSnooze(context: Context) {
        val app = context.applicationContext
        cancel(app, AlarmReceiver.ACTION_SNOOZE_FIRE, REQUEST_SNOOZE)
        AlarmStore.get(app).clearSnooze()
    }

    private fun setAlarm(context: Context, at: Long, operation: PendingIntent) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            // setAlarmClock fires on time even in Doze.
            val show = PendingIntent.getActivity(
                context,
                REQUEST_SHOW,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), operation)
        } else {
            Log.w(TAG, "exact alarms are not allowed; the alarm may be late")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
        }
    }

    private fun broadcast(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun cancel(context: Context, action: String, requestCode: Int) {
        val existing = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(existing)
        existing.cancel()
    }
}
