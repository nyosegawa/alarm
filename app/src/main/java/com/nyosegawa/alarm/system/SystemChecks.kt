package com.nyosegawa.alarm.system

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.nyosegawa.alarm.calendar.CalendarSource

/** Permissions and settings needed for reliable alarms. */
data class SystemStatus(
    val calendar: Boolean = true,
    val notifications: Boolean = true,
    val exactAlarm: Boolean = true,
    val batteryUnrestricted: Boolean = true,
    val fullScreen: Boolean = true,
) {
    val allOk: Boolean get() = calendar && notifications && exactAlarm && batteryUnrestricted && fullScreen
}

object SystemChecks {

    fun read(context: Context): SystemStatus {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val power = context.getSystemService(PowerManager::class.java)
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        return SystemStatus(
            calendar = CalendarSource(context).hasPermission(),
            notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            exactAlarm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms(),
            batteryUnrestricted = power.isIgnoringBatteryOptimizations(context.packageName),
            fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
                notificationManager.canUseFullScreenIntent(),
        )
    }

    private fun packageUri(context: Context) = Uri.parse("package:${context.packageName}")

    fun notificationSettings(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    fun exactAlarmSettings(context: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context))
        } else {
            null
        }

    @SuppressLint("BatteryLife")
    fun batterySettings(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context))

    fun fullScreenSettings(context: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri(context))
        } else {
            null
        }

    fun appDetails(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))
}
