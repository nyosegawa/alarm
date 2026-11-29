package com.nyosegawa.alarm

import android.app.Application
import com.nyosegawa.alarm.ring.Notifications
import com.nyosegawa.alarm.schedule.AlarmScheduler
import com.nyosegawa.alarm.schedule.WorkScheduling
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        WorkScheduling.ensure(this)
        scope.launch(Dispatchers.IO) { AlarmScheduler.reschedule(this@AlarmApp) }
    }

    companion object {
        /** For work that must outlive a screen, such as widget updates. */
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
