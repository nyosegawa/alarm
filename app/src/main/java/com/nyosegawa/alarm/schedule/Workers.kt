package com.nyosegawa.alarm.schedule

import android.content.Context
import android.provider.CalendarContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.util.concurrent.TimeUnit

/** Runs on calendar changes, reschedules, then waits for the next change. */
class CalendarChangeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AlarmScheduler.reschedule(applicationContext)
        WorkScheduling.watchCalendar(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

/** Periodic backstop in case a change notification was missed. */
class PeriodicRescheduleWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AlarmScheduler.reschedule(applicationContext)
        return Result.success()
    }
}

object WorkScheduling {
    private const val CALENDAR_WATCH = "calendar-watch"
    private const val PERIODIC = "periodic-reschedule"

    fun ensure(context: Context) {
        watchCalendar(context, ExistingWorkPolicy.KEEP)
        val periodic = periodicRequest()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
    }

    fun watchCalendar(context: Context, policy: ExistingWorkPolicy) {
        val constraints = Constraints.Builder()
            .addContentUriTrigger(CalendarContract.CONTENT_URI, true)
            .setTriggerContentUpdateDelay(Duration.ofSeconds(3))
            .setTriggerContentMaxDelay(Duration.ofSeconds(20))
            .build()
        val request = OneTimeWorkRequestBuilder<CalendarChangeWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(CALENDAR_WATCH, policy, request)
    }

    private fun periodicRequest() =
        PeriodicWorkRequestBuilder<PeriodicRescheduleWorker>(30, TimeUnit.MINUTES).build()
}
