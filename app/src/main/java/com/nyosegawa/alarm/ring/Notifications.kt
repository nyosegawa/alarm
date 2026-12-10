package com.nyosegawa.alarm.ring

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nyosegawa.alarm.R
import com.nyosegawa.alarm.ui.Formats

object Notifications {
    const val CHANNEL_RINGING = "ringing"
    const val RINGING_ID = 1

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_RINGING,
            context.getString(R.string.channel_ringing),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_ringing_description)
            // RingingService plays the sound and vibration itself.
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun ringing(context: Context, payload: RingPayload): Notification {
        val first = payload.events.first()
        val fullScreen = PendingIntent.getActivity(
            context,
            0,
            Intent(context, RingingActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            context,
            1,
            Intent(context, RingingService::class.java).setAction(RingingService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getService(
            context,
            2,
            Intent(context, RingingService::class.java).setAction(RingingService.ACTION_SNOOZE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (payload.events.size > 1) {
            context.getString(R.string.notification_title_multiple, first.title, payload.events.size - 1)
        } else {
            first.title
        }
        val text = buildString {
            append(Formats.eventTimeRange(first.begin, first.end, first.allDay))
            if (first.location.isNotBlank()) append(" · ").append(first.location)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_RINGING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            // No setSilent(true): NotificationCompat puts the notification in a silent group,
            // which also suppresses the full-screen intent. The channel is already silent.
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, context.getString(R.string.action_stop), stop)
            .addAction(0, context.getString(R.string.action_snooze, 5), snooze)
            // Android 14+ lets the user swipe away a foreground service notification even when
            // it is ongoing. Treat the swipe as stop, as the Clock app does, so the alarm
            // does not keep ringing with no notification left to stop it from.
            .setDeleteIntent(stop)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            builder.setSubText(context.getString(R.string.notification_swipe_to_stop))
        }
        return builder.build()
    }
}
