package com.nosmith.nova.scheduler

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.audio.NovaSoundEffect
import com.nosmith.nova.domain.scheduler.AlarmPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground service that executes persistent synthesized alarm SFX + TTS voice announcement
 * for MAIN_ALERT and REPEAT_ALERT, keeping the CPU awake in background / lockscreen
 * until the utterance completes.
 */
class NovaAlertService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastAnnouncementKey: String? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALERT || intent?.action == ACTION_EMERGENCY_SILENCE) {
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
                stopForeground(STOP_FOREGROUND_REMOVE)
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
            Log.i("NovaAlertService", "Executing $phase repeat=${entity.repeatCount} for id=$reminderId")

            acquireWakeLock()
            try {
                if (phase == AlarmPhase.PRE_ALERT) {
                    // Beep every second during the 15-second pre-alert countdown
                    for (tick in 0 until 15) {
                        val freshPre = app.database.reminderDao().getById(reminderId)
                        if (freshPre == null || freshPre.isCompleted || !freshPre.isEnabled ||
                            System.currentTimeMillis() >= freshPre.scheduledAtMillis - 350L
                        ) {
                            break
                        }
                        app.haptics.pulseWarning()
                        app.soundEngine.play(NovaSoundEffect.WARNING, isAlarmStream = true)
                        delay(1_000L)
                    }
                    return@launch
                }

                app.haptics.pulseRepeatAlarm(entity.repeatCount)
                val sfx = if (phase == AlarmPhase.REPEAT_ALERT) {
                    NovaSoundEffect.REPEAT_ALARM
                } else {
                    NovaSoundEffect.MAIN_ALARM
                }
                // Play alarm SFX synchronously before TTS so they never overlap,
                // then keep repeating the spoken reminder until completed or terminated.
                app.soundEngine.playBlocking(sfx, isAlarmStream = true)

                while (true) {
                    val fresh = app.database.reminderDao().getById(reminderId)
                    if (fresh == null || fresh.isCompleted || !fresh.isEnabled || !app.preferences.isMasterEnabled()) {
                        break
                    }
                    if (app.preferences.isTtsEnabled()) {
                        var spoken = false
                        app.announcer.announceReminder(fresh.title) {
                            spoken = true
                        }
                        var waited = 0L
                        while (!spoken && waited < 10_000L) {
                            delay(120L)
                            waited += 120L
                        }
                    }
                    // Wait configured silence gap AFTER playback completion (default: 1 second)
                    val gapMillis = app.preferences.getRepeatIntervalSeconds().coerceIn(1, 120) * 1_000L
                    var elapsed = 0L
                    while (elapsed < gapMillis) {
                        val check = app.database.reminderDao().getById(reminderId)
                        if (check == null || check.isCompleted || !check.isEnabled || !app.preferences.isMasterEnabled()) {
                            return@launch
                        }
                        val step = minOf(200L, gapMillis - elapsed)
                        delay(step)
                        elapsed += step
                    }
                    app.haptics.pulseRepeatAlarm(entity.repeatCount)
                }
            } finally {
                releaseWakeLock()
            }
        }

        return START_NOT_STICKY
    }

    private fun stopChimeAndTts() {
        activeJob?.cancel()
        val app = applicationContext as? NovaApplication
        app?.soundEngine?.stop()
        app?.announcer?.stop()
        app?.haptics?.cancel()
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
        const val ACTION_EMERGENCY_SILENCE = "com.nosmith.nova.action.EMERGENCY_SILENCE"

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
