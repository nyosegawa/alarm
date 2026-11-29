package com.nyosegawa.alarm.ring

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.nyosegawa.alarm.data.AlarmStore
import com.nyosegawa.alarm.rules.AlarmSettings
import com.nyosegawa.alarm.schedule.AlarmScheduler
import kotlin.math.roundToInt

/** Plays on the alarm stream (unaffected by silent mode) and shows the ringing screen. */
class RingingService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var focusRequest: AudioFocusRequest? = null
    private var savedAlarmVolume: Int? = null
    private val timeout = Runnable { finishRinging() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val payload = RingPayload.from(intent)
                if (payload == null) {
                    if (RingingState.current.value == null) stopSelf()
                    return START_NOT_STICKY
                }
                val merged = RingingState.current.value?.let { current ->
                    current.copy(events = (current.events + payload.events).distinctBy { it.key })
                } ?: payload
                startInForeground(merged)
                val wasRinging = RingingState.current.value != null
                RingingState.set(merged)
                val settings = AlarmStore.get(this).settings()
                if (!wasRinging) startSoundAndVibration(settings)
                handler.removeCallbacks(timeout)
                handler.postDelayed(timeout, settings.ringSeconds * 1000L)
            }
            ACTION_STOP -> finishRinging()
            ACTION_SNOOZE -> {
                RingingState.current.value?.let { payload ->
                    val minutes = AlarmStore.get(this).settings().snoozeMinutes
                    AlarmScheduler.scheduleSnooze(this, payload, System.currentTimeMillis() + minutes * 60_000L)
                }
                finishRinging()
            }
            else -> if (RingingState.current.value == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startInForeground(payload: RingPayload) {
        val notification = Notifications.ringing(this, payload)
        ServiceCompat.startForeground(
            this,
            Notifications.RINGING_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
    }

    private fun startSoundAndVibration(settings: AlarmSettings) {
        val audio = getSystemService(AudioManager::class.java)
        if (settings.raiseVolume) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val target = (max * settings.volumePercent / 100f).roundToInt().coerceIn(1, max)
            savedAlarmVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, target, 0) }
                .onFailure { Log.w(TAG, "could not raise alarm volume", it) }
        }

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .build()
            .also { audio.requestAudioFocus(it) }

        val candidates = listOfNotNull(
            settings.soundUri?.let(Uri::parse),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
        )
        player = candidates.firstNotNullOfOrNull { createPlayer(it, attributes) }
        if (player == null) Log.e(TAG, "no playable alarm sound")

        if (settings.vibrate) startVibration()
    }

    private fun createPlayer(uri: Uri, attributes: AudioAttributes): MediaPlayer? = runCatching {
        MediaPlayer().apply {
            setAudioAttributes(attributes)
            setDataSource(this@RingingService, uri)
            isLooping = true
            prepare()
            start()
        }
    }.onFailure { Log.w(TAG, "cannot play $uri", it) }.getOrNull()

    private fun startVibration() {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 900, 600), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
        vibrator = v
    }

    private fun stopSoundAndVibration() {
        player?.runCatching { stop(); release() }
        player = null
        vibrator?.cancel()
        vibrator = null
        val audio = getSystemService(AudioManager::class.java)
        focusRequest?.let { audio.abandonAudioFocusRequest(it) }
        focusRequest = null
        savedAlarmVolume?.let { volume ->
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, volume, 0) }
        }
        savedAlarmVolume = null
    }

    private fun finishRinging() {
        handler.removeCallbacks(timeout)
        stopSoundAndVibration()
        RingingState.set(null)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        stopSoundAndVibration()
        RingingState.set(null)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.nyosegawa.alarm.action.RING_START"
        const val ACTION_STOP = "com.nyosegawa.alarm.action.RING_STOP"
        const val ACTION_SNOOZE = "com.nyosegawa.alarm.action.RING_SNOOZE"
        private const val TAG = "RingingService"

        fun start(context: Context, payload: RingPayload) {
            val intent = payload.writeTo(Intent(context, RingingService::class.java).setAction(ACTION_START))
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RingingService::class.java).setAction(ACTION_STOP))
        }

        fun snooze(context: Context) {
            context.startService(Intent(context, RingingService::class.java).setAction(ACTION_SNOOZE))
        }
    }
}
