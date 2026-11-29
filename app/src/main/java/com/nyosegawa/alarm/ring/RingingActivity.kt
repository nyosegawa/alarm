package com.nyosegawa.alarm.ring

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nyosegawa.alarm.ui.ringing.RingingScreen
import com.nyosegawa.alarm.ui.theme.AlarmTheme
import com.nyosegawa.alarm.ui.theme.RingingAppColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Shown over the lock screen until stopped or snoozed. */
class RingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        lifecycleScope.launch {
            // The service may start a moment after this screen (e.g. the test button), so wait for it.
            val started = withTimeoutOrNull(START_TIMEOUT_MS) { RingingState.current.first { it != null } }
            if (started != null) RingingState.current.first { it == null }
            finish()
        }

        setContent {
            val payload by RingingState.current.collectAsStateWithLifecycle()
            BackHandler { /* Only stop or snooze closes this screen. */ }
            AlarmTheme(dark = true, colors = RingingAppColors) {
                payload?.let {
                    RingingScreen(
                        payload = it,
                        onStop = { RingingService.stop(this) },
                        onSnooze = { RingingService.snooze(this) },
                    )
                }
            }
        }
    }

    private companion object {
        const val START_TIMEOUT_MS = 3_000L
    }
}
