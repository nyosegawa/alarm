package com.nyosegawa.alarm.calendar

import android.Manifest
import android.accounts.Account
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.nyosegawa.alarm.rules.EventInstance

data class CalendarInfo(
    val id: Long,
    val name: String,
    val accountName: String,
    val accountType: String,
    val color: Int,
)

/** Reads the on-device Calendar Provider, which Android's account sync fills with Google Calendar events. */
class CalendarSource(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun instances(from: Long, to: Long): List<EventInstance> {
        if (!hasPermission()) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS,
            CalendarContract.Instances.STATUS,
        )
        val result = mutableListOf<EventInstance>()
        try {
            context.contentResolver.query(
                uri,
                projection,
                "${CalendarContract.Instances.VISIBLE} = 1",
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    result += EventInstance(
                        eventId = c.getLong(0),
                        begin = c.getLong(1),
                        end = c.getLong(2),
                        title = c.getString(3)?.takeIf { it.isNotBlank() } ?: "(タイトルなし)",
                        description = c.getString(4).orEmpty(),
                        location = c.getString(5).orEmpty(),
                        allDay = c.getInt(6) == 1,
                        calendarId = c.getLong(7),
                        calendarName = c.getString(8).orEmpty(),
                        color = c.getInt(9),
                        declined = c.getInt(10) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED,
                        canceled = c.getInt(11) == CalendarContract.Events.STATUS_CANCELED,
                    )
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "calendar permission was revoked", e)
        }
        return result
    }

    fun calendars(): List<CalendarInfo> {
        if (!hasPermission()) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_COLOR,
        )
        val result = mutableListOf<CalendarInfo>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.ACCOUNT_NAME} ASC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    result += CalendarInfo(
                        id = c.getLong(0),
                        name = c.getString(1).orEmpty(),
                        accountName = c.getString(2).orEmpty(),
                        accountType = c.getString(3).orEmpty(),
                        color = c.getInt(4),
                    )
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "calendar permission was revoked", e)
        }
        return result
    }

    /** Asks the OS to sync calendar accounts now. */
    fun requestSync() {
        calendars()
            .filter { it.accountType != CalendarContract.ACCOUNT_TYPE_LOCAL }
            .map { Account(it.accountName, it.accountType) }
            .distinct()
            .forEach { account ->
                runCatching {
                    ContentResolver.requestSync(
                        account,
                        CalendarContract.AUTHORITY,
                        Bundle().apply {
                            putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
                            putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
                        },
                    )
                }.onFailure { Log.w(TAG, "requestSync failed", it) }
            }
    }

    private companion object {
        const val TAG = "CalendarSource"
    }
}
