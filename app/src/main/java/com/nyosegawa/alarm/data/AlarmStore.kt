package com.nyosegawa.alarm.data

import android.content.Context
import android.content.SharedPreferences
import com.nyosegawa.alarm.rules.AlarmSettings
import com.nyosegawa.alarm.rules.EventInstance
import com.nyosegawa.alarm.rules.EventOverride
import com.nyosegawa.alarm.rules.PlannedAlarm
import com.nyosegawa.alarm.rules.TargetMode
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONArray
import org.json.JSONObject

data class UpcomingAlarm(
    val alarmAt: Long,
    val title: String,
    val begin: Long,
    val allDay: Boolean,
    val count: Int,
)

/** A pending snooze, kept so the UI can show and cancel it. */
data class Snooze(val at: Long, val keys: List<String>, val title: String)

/**
 * `settings` holds user choices and is observed by the UI; `runtime` holds scheduler output, so
 * writing it does not trigger a reload. SharedPreferences allows synchronous reads in receivers.
 */
class AlarmStore private constructor(context: Context) {

    private val settingsPrefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val runtimePrefs: SharedPreferences =
        context.getSharedPreferences("runtime", Context.MODE_PRIVATE)

    fun settings(): AlarmSettings {
        val d = AlarmSettings()
        val p = settingsPrefs
        return AlarmSettings(
            leadMinutes = readLeads(p, d.leadMinutes),
            targetMode = runCatching { TargetMode.valueOf(p.getString(K_TARGET, null) ?: d.targetMode.name) }
                .getOrDefault(d.targetMode),
            excludedCalendarIds = p.getStringSet(K_EXCLUDED_CALENDARS, emptySet())!!
                .mapNotNull { it.toLongOrNull() }.toSet(),
            skipAllDay = p.getBoolean(K_SKIP_ALL_DAY, d.skipAllDay),
            skipDeclined = p.getBoolean(K_SKIP_DECLINED, d.skipDeclined),
            skipKeyword = p.getBoolean(K_SKIP_KEYWORD, d.skipKeyword),
            keyword = p.getString(K_KEYWORD, d.keyword) ?: d.keyword,
            soundUri = p.getString(K_SOUND, null),
            raiseVolume = p.getBoolean(K_RAISE_VOLUME, d.raiseVolume),
            volumePercent = p.getInt(K_VOLUME, d.volumePercent),
            vibrate = p.getBoolean(K_VIBRATE, d.vibrate),
            ringSeconds = p.getInt(K_RING_SECONDS, d.ringSeconds),
            snoozeMinutes = d.snoozeMinutes,
            allDayAlarmMinuteOfDay = d.allDayAlarmMinuteOfDay,
        )
    }

    fun updateSettings(transform: (AlarmSettings) -> AlarmSettings) {
        val s = transform(settings())
        settingsPrefs.edit()
            .remove(K_LEAD_OLD)
            .putStringSet(K_LEADS, s.leadMinutes.map { it.toString() }.toSet())
            .putString(K_TARGET, s.targetMode.name)
            .putStringSet(K_EXCLUDED_CALENDARS, s.excludedCalendarIds.map { it.toString() }.toSet())
            .putBoolean(K_SKIP_ALL_DAY, s.skipAllDay)
            .putBoolean(K_SKIP_DECLINED, s.skipDeclined)
            .putBoolean(K_SKIP_KEYWORD, s.skipKeyword)
            .putString(K_KEYWORD, s.keyword)
            .putString(K_SOUND, s.soundUri)
            .putBoolean(K_RAISE_VOLUME, s.raiseVolume)
            .putInt(K_VOLUME, s.volumePercent)
            .putBoolean(K_VIBRATE, s.vibrate)
            .putInt(K_RING_SECONDS, s.ringSeconds)
            .apply()
    }

    /** Migrates the old single lead time if the user had changed it from 10. */
    private fun readLeads(p: SharedPreferences, default: Set<Int>): Set<Int> {
        p.getStringSet(K_LEADS, null)?.mapNotNull { it.toIntOrNull() }?.toSet()?.takeIf { it.isNotEmpty() }?.let { return it }
        val old = p.getInt(K_LEAD_OLD, -1)
        return if (old > 0 && old != 10) setOf(old) else default
    }

    fun overrides(): Map<String, EventOverride> = settingsPrefs.all
        .filterKeys { it.startsWith(OVERRIDE_PREFIX) }
        .mapNotNull { (k, v) -> parseOverride(v as? String)?.let { k.removePrefix(OVERRIDE_PREFIX) to it } }
        .toMap()

    fun setOverride(eventKey: String, override: EventOverride?) = setOverrides(mapOf(eventKey to override))

    /** Writes several overrides in one commit so the UI reloads once. */
    fun setOverrides(overrides: Map<String, EventOverride?>) {
        val editor = settingsPrefs.edit()
        overrides.forEach { (eventKey, override) ->
            if (override == null || (override.enabled == null && override.leadMinutes.isNullOrEmpty())) {
                editor.remove(OVERRIDE_PREFIX + eventKey)
            } else {
                editor.putString(OVERRIDE_PREFIX + eventKey, formatOverride(override))
            }
        }
        editor.apply()
    }

    fun firedKeys(): Set<String> = runtimePrefs.getStringSet(K_FIRED, emptySet())!!.toSet()

    fun markFired(keys: Collection<String>) {
        if (keys.isEmpty()) return
        runtimePrefs.edit().putStringSet(K_FIRED, firedKeys() + keys).commit()
    }

    /** Drops records for events that began over two days ago. */
    fun prune(now: Long) {
        val limit = now - 2 * 24 * 60 * 60 * 1000L
        fun isOld(key: String) = EventInstance.beginOf(key)?.let { it < limit } ?: true

        val staleOverrides = settingsPrefs.all.keys
            .filter { it.startsWith(OVERRIDE_PREFIX) && isOld(it.removePrefix(OVERRIDE_PREFIX)) }
        if (staleOverrides.isNotEmpty()) {
            settingsPrefs.edit().apply { staleOverrides.forEach { remove(it) } }.apply()
        }
        val fired = firedKeys()
        val keep = fired.filterNot(::isOld).toSet()
        if (keep.size != fired.size) runtimePrefs.edit().putStringSet(K_FIRED, keep).apply()
    }

    fun saveUpcoming(plan: List<PlannedAlarm>) {
        val array = JSONArray()
        plan.take(MAX_UPCOMING).forEach { alarm ->
            val first = alarm.events.first()
            array.put(
                JSONObject()
                    .put("alarmAt", alarm.alarmAt)
                    .put("title", first.title)
                    .put("begin", first.begin)
                    .put("allDay", first.allDay)
                    .put("count", alarm.events.size),
            )
        }
        runtimePrefs.edit().putString(K_UPCOMING, array.toString()).apply()
    }

    fun saveSnooze(snooze: Snooze) {
        val json = JSONObject()
            .put("at", snooze.at)
            .put("title", snooze.title)
            .put("keys", JSONArray(snooze.keys))
        runtimePrefs.edit().putString(K_SNOOZE, json.toString()).commit()
    }

    fun snooze(): Snooze? {
        val raw = runtimePrefs.getString(K_SNOOZE, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val keys = o.getJSONArray("keys")
            Snooze(o.getLong("at"), (0 until keys.length()).map(keys::getString), o.getString("title"))
        }.getOrNull()
    }

    fun clearSnooze() {
        runtimePrefs.edit().remove(K_SNOOZE).commit()
    }

    fun upcoming(): List<UpcomingAlarm> {
        val raw = runtimePrefs.getString(K_UPCOMING, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                UpcomingAlarm(
                    alarmAt = o.getLong("alarmAt"),
                    title = o.getString("title"),
                    begin = o.getLong("begin"),
                    allDay = o.optBoolean("allDay"),
                    count = o.optInt("count", 1),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun settingsChanges(): Flow<Unit> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
        settingsPrefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { settingsPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun parseOverride(raw: String?): EventOverride? {
        if (raw.isNullOrEmpty()) return null
        var enabled: Boolean? = null
        var leads: Set<Int>? = null
        raw.split(';').forEach { part ->
            val (k, v) = part.split('=', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            when (k) {
                "e" -> enabled = v == "1"
                "l" -> leads = v.split(',').mapNotNull { it.toIntOrNull() }.toSet().takeIf { it.isNotEmpty() }
            }
        }
        return EventOverride(enabled, leads)
    }

    private fun formatOverride(o: EventOverride): String = buildList {
        o.enabled?.let { add("e=" + if (it) "1" else "0") }
        o.leadMinutes?.takeIf { it.isNotEmpty() }?.let { add("l=" + it.sorted().joinToString(",")) }
    }.joinToString(";")

    companion object {
        private const val OVERRIDE_PREFIX = "ov:"
        private const val K_LEAD_OLD = "lead"
        private const val K_LEADS = "leads"
        private const val K_TARGET = "target"
        private const val K_EXCLUDED_CALENDARS = "excludedCalendars"
        private const val K_SKIP_ALL_DAY = "skipAllDay"
        private const val K_SKIP_DECLINED = "skipDeclined"
        private const val K_SKIP_KEYWORD = "skipKeyword"
        private const val K_KEYWORD = "keyword"
        private const val K_SOUND = "sound"
        private const val K_RAISE_VOLUME = "raiseVolume"
        private const val K_VOLUME = "volume"
        private const val K_VIBRATE = "vibrate"
        private const val K_RING_SECONDS = "ringSeconds"
        private const val K_FIRED = "fired"
        private const val K_UPCOMING = "upcoming"
        private const val K_SNOOZE = "snooze"
        private const val MAX_UPCOMING = 5

        @Volatile
        private var instance: AlarmStore? = null

        fun get(context: Context): AlarmStore = instance ?: synchronized(this) {
            instance ?: AlarmStore(context.applicationContext).also { instance = it }
        }
    }
}
