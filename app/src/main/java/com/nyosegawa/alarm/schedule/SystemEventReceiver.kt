package com.nyosegawa.alarm.schedule

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import kotlin.concurrent.thread

/** Reschedules after boot, app update, clock or time zone changes, and exact-alarm permission changes. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        runAsync {
            WorkScheduling.ensure(context)
            AlarmScheduler.reschedule(context)
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            CalendarContract.ACTION_EVENT_REMINDER,
        )
    }
}

/** Runs [block] off the main thread while keeping the broadcast alive via goAsync. */
fun BroadcastReceiver.runAsync(block: () -> Unit) {
    val pending = goAsync()
    thread(name = "alarm-receiver") {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}
