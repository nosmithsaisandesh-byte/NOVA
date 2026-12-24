package com.nosmith.nova.scheduler

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.domain.scheduler.AlarmPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground service that executes persistent alarm chime + TTS voice announcement
 * for MAIN_ALERT and REPEAT_ALERT, keeping the CPU awake in background / lockscreen
 * until the utterance completes. Remains foregrounded until user completes the reminder.
 */
class NovaAlertService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeRingtone: Ringtone? = null
    private var lastAnnouncementKey: String? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALERT) {
            stopChimeAndTts()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val app = applicationContext as? NovaApplication ?: run {
            stopSelf()
            return START_NOT_STICKY
        }

        val reminderId = intent?.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L) ?: -1L
        val phaseName = intent?.getStringExtra(ReminderScheduler.EXTRA_PHASE) ?: AlarmPhase.MAIN_ALERT.name
        val phase = runCatching { AlarmPhase.valueOf(phaseName) }.getOrDefault(AlarmPhase.MAIN_ALERT)

        if (reminderId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }

        activeJob?.cancel()
        activeJob = serviceScope.launch {
            val entity = app.database.reminderDao().getById(reminderId)
            if (entity == null || entity.isCompleted || !entity.isEnabled || !app.preferences.isMasterEnabled()) {
                stopSelf()
                return@launch
            }

            val domain = entity.toDomain()
            val notification = app.notifications.buildReminderNotification(domain, phase)
            val notifId = app.notifications.notificationIdForReminder(reminderId)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(notifId, notification)
            }

            val dedupKey = "${entity.id}:${entity.scheduleGeneration}:${phase.name}:${entity.repeatCount}"
            if (lastAnnouncementKey == dedupKey) {
                return@launch
            }
            lastAnnouncementKey = dedupKey

            acquireWakeLock()
            try {
                app.haptics.pulseRepeatAlarm(entity.repeatCount)
                playShortAlarmChime()
                delay(1800L)
                stopRingtone()

                // Re-verify not completed while chime was playing
                val fresh = app.database.reminderDao().getById(reminderId)
                if (fresh != null && !fresh.isCompleted && fresh.isEnabled && app.preferences.isTtsEnabled()) {
                    var spoken = false
                    app.announcer.announceReminder(fresh.title) {
                        spoken = true
                    }
                    // Wait up to 8 seconds for TTS utterance to complete while holding wake lock
                    var waited = 0L
                    while (!spoken && waited < 8_000L) {
                        delay(150L)
                        waited += 150L
                    }
                }
            } finally {
                releaseWakeLock()
            }
        }

        return START_NOT_STICKY
    }

    private fun playShortAlarmChime() {
        stopRingtone()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val ringtone = RingtoneManager.getRingtone(applicationContext, uri) ?: return
        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        activeRingtone = ringtone
        runCatching { ringtone.play() }
    }

    private fun stopRingtone() {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
    }

    private fun stopChimeAndTts() {
        activeJob?.cancel()
        stopRingtone()
        (applicationContext as? NovaApplication)?.announcer?.stop()
        releaseWakeLock()
    }

    private fun acquireWakeLock() {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nova:AlertWakeLock").apply {
            setReferenceCounted(false)
            acquire(25_000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            if (wl.isHeld) {
                runCatching { wl.release() }
            }
        }
        wakeLock = null
    }

    override fun onDestroy() {
        stopChimeAndTts()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START_ALERT = "com.nosmith.nova.action.START_ALERT_SERVICE"
        const val ACTION_STOP_ALERT = "com.nosmith.nova.action.STOP_ALERT_SERVICE"

        fun start(context: Context, reminderId: Long, phase: AlarmPhase) {
            val intent = Intent(context, NovaAlertService::class.java).apply {
                action = ACTION_START_ALERT
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(ReminderScheduler.EXTRA_PHASE, phase.name)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, NovaAlertService::class.java).apply {
                action = ACTION_STOP_ALERT
            }
            runCatching { context.startService(intent) }
        }
    }
}
