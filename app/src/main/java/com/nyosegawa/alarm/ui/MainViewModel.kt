package com.nyosegawa.alarm.ui

import android.app.Application
import android.content.Intent
import android.database.ContentObserver
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nyosegawa.alarm.calendar.CalendarSource
import com.nyosegawa.alarm.data.AlarmStore
import com.nyosegawa.alarm.ring.RingPayload
import com.nyosegawa.alarm.ring.RingingActivity
import com.nyosegawa.alarm.ring.RingingService
import com.nyosegawa.alarm.rules.AlarmPlanner
import com.nyosegawa.alarm.rules.AlarmSettings
import com.nyosegawa.alarm.rules.Decision
import com.nyosegawa.alarm.rules.EventOverride
import com.nyosegawa.alarm.schedule.AlarmScheduler
import com.nyosegawa.alarm.system.SystemChecks
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = AlarmStore.get(app)
    private val source = CalendarSource(app)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var decisions: Map<String, Decision> = emptyMap()
    private var mapper: EventsMapper? = null
    private var sheetKey: String? = null
    private var visible = false
    private var tickerJob: Job? = null
    private var observerRegistered = false
    private val calendarObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = reload()
    }

    init {
        viewModelScope.launch {
            store.settingsChanges().debounce(250).collect { load(reschedule = true) }
        }
    }

    /** Keeps the countdown and calendar in sync only while the screen is visible. */
    fun onStart() {
        visible = true
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000)
                load(reschedule = false)
            }
        }
    }

    fun onStop() {
        visible = false
        tickerJob?.cancel()
        tickerJob = null
        unregisterObserver()
    }

    fun reload() {
        viewModelScope.launch { load(reschedule = true) }
    }

    fun selectRange(range: ViewRange) {
        _state.update { it.copy(range = range) }
        viewModelScope.launch { load(reschedule = false) }
    }

    private suspend fun load(reschedule: Boolean) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val app = getApplication<Application>()
            registerObserverIfPossible()
            val plan = if (reschedule) AlarmScheduler.reschedule(app) else null
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val from = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val to = EventsMapper.dates(ViewRange.NEXT_WEEK, today).second.plusDays(1)
                .atStartOfDay(zone).toInstant().toEpochMilli()

            val settings = store.settings()
            val overrides = store.overrides()
            val fired = store.firedKeys()
            val events = source.instances(from, to)
            val decided = events.map { AlarmPlanner.decide(it, settings, overrides[it.key], zone) }
            decisions = decided.associateBy { it.event.key }

            val mapper = EventsMapper(now, zone, fired, settings).also { mapper = it }
            val range = _state.value.range
            val effectivePlan = plan ?: AlarmPlanner.plan(events, settings, overrides, fired, now, zone)
            val calendars = source.calendars()
            val soundName = soundName(settings.soundUri)
            val status = SystemChecks.read(app)
            _state.update {
                it.copy(
                    loaded = true,
                    status = status,
                    sections = mapper.sections(decided, range),
                    showDayHeaders = range == ViewRange.THIS_WEEK || range == ViewRange.NEXT_WEEK,
                    next = mapper.next(effectivePlan, decisions, store.snooze()),
                    sheet = sheetKey?.let { key -> decisions[key]?.let(mapper::sheet) },
                    settings = settings,
                    calendars = calendars,
                    soundName = soundName,
                )
            }
        }
    }

    private fun soundName(uri: String?): String {
        val app = getApplication<Application>()
        if (uri == null) return "端末の既定の音"
        return runCatching { RingtoneManager.getRingtone(app, Uri.parse(uri))?.getTitle(app) }
            .getOrNull() ?: "選んだ音"
    }

    private fun registerObserverIfPossible() {
        if (!visible || observerRegistered || !source.hasPermission()) return
        runCatching {
            getApplication<Application>().contentResolver
                .registerContentObserver(CalendarContract.CONTENT_URI, true, calendarObserver)
            observerRegistered = true
        }
    }

    private fun unregisterObserver() {
        if (!observerRegistered) return
        getApplication<Application>().contentResolver.unregisterContentObserver(calendarObserver)
        observerRegistered = false
    }

    private fun updateOverride(key: String, transform: (EventOverride) -> EventOverride) {
        store.setOverride(key, transform(store.overrides()[key] ?: EventOverride()))
    }

    fun toggle(key: String) {
        val d = decisions[key] ?: return
        updateOverride(key) { it.copy(enabled = !d.enabled) }
    }

    /** Cancels a snooze, or turns off every event that rings at the next alarm time. */
    fun skipNext(next: NextAlarmUi) {
        if (next.snoozed) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) { AlarmScheduler.cancelSnooze(getApplication()) }
                load(reschedule = false)
            }
            return
        }
        val current = store.overrides()
        store.setOverrides(next.keys.associateWith { (current[it] ?: EventOverride()).copy(enabled = false) })
    }

    fun openSheet(key: String) {
        val sheet = decisions[key]?.let { mapper?.sheet(it) } ?: return
        sheetKey = key
        _state.update { it.copy(sheet = sheet) }
    }

    fun closeSheet() {
        sheetKey = null
        _state.update { it.copy(sheet = null) }
    }

    fun sheetSetEnabled(key: String, enabled: Boolean) = updateOverride(key) { it.copy(enabled = enabled) }

    fun sheetUseRule(key: String) = updateOverride(key) { it.copy(leadMinutes = null) }

    fun sheetUseCustom(key: String) {
        val current = decisions[key]?.leadMinutes?.toSet().orEmpty()
        updateOverride(key) { it.copy(leadMinutes = current.ifEmpty { AlarmSettings.DEFAULT_LEADS }) }
    }

    fun sheetToggleLead(key: String, minutes: Int) {
        val current = decisions[key]?.leadMinutes?.toSet() ?: return
        updateOverride(key) { it.copy(leadMinutes = AlarmPlanner.toggleLead(current, minutes)) }
    }

    fun sheetAddLead(key: String, minutes: Int) {
        if (minutes !in AlarmSettings.CUSTOM_LEAD_RANGE) return
        val current = decisions[key]?.leadMinutes?.toSet() ?: return
        updateOverride(key) { it.copy(leadMinutes = current + minutes) }
    }

    fun sync() {
        viewModelScope.launch {
            _state.update { it.copy(syncing = true) }
            withContext(Dispatchers.IO) { source.requestSync() }
            // The OS runs the sync; give it a moment before reading again.
            delay(3_000)
            load(reschedule = true)
            _state.update { it.copy(syncing = false) }
        }
    }

    fun updateSettings(transform: (AlarmSettings) -> AlarmSettings) {
        viewModelScope.launch(Dispatchers.IO) { store.updateSettings(transform) }
    }

    fun toggleRuleLead(minutes: Int) =
        updateSettings { it.copy(leadMinutes = AlarmPlanner.toggleLead(it.leadMinutes, minutes)) }

    fun toggleCalendar(id: Long) = updateSettings { s ->
        val excluded = if (id in s.excludedCalendarIds) s.excludedCalendarIds - id else s.excludedCalendarIds + id
        s.copy(excludedCalendarIds = excluded)
    }

    fun testRing() {
        val app = getApplication<Application>()
        RingingService.start(app, RingPayload.test(System.currentTimeMillis()))
        app.startActivity(Intent(app, RingingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onCleared() {
        unregisterObserver()
        super.onCleared()
    }
}
