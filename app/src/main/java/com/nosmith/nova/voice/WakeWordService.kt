package com.nosmith.nova.voice

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.notification.NovaNotificationManager
import com.nosmith.nova.ui.MainActivity
import com.nosmith.nova.ui.overlay.FloatingVoiceOverlayService

/**
 * User-controlled foreground service for on-device wake-word standby.
 * Displays a persistent microphone indicator notification while active.
 */
class WakeWordService : Service() {

    private var wakeEngine: WakeWordEngine? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val app = applicationContext as NovaApplication
        val notification = app.notifications.buildStandbyNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NovaNotificationManager.STANDBY_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NovaNotificationManager.STANDBY_NOTIFICATION_ID, notification)
        }

        if (wakeEngine == null) {
            wakeEngine = WakeWordEngine(this) {
                if (Settings.canDrawOverlays(this)) {
                    FloatingVoiceOverlayService.start(this)
                } else {
                    val launch = Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(EXTRA_START_LISTENING, true)
                    }
                    startActivity(launch)
                }
            }
        }
        wakeEngine?.start()
        return START_STICKY
    }

    override fun onDestroy() {
        wakeEngine?.stop()
        wakeEngine = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.nosmith.nova.action.WAKE_START"
        const val ACTION_STOP = "com.nosmith.nova.action.WAKE_STOP"
        const val EXTRA_START_LISTENING = "extra_start_listening"

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
