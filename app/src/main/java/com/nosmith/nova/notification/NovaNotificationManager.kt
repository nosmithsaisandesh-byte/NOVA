package com.nosmith.nova.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nosmith.nova.R
import com.nosmith.nova.domain.model.Reminder
import com.nosmith.nova.domain.scheduler.AlarmPhase
import com.nosmith.nova.scheduler.ReminderAlarmReceiver
import com.nosmith.nova.scheduler.ReminderScheduler
import com.nosmith.nova.ui.MainActivity
import com.nosmith.nova.ui.alert.ReminderAlertActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Manages NOVA's custom red/black notification channels and persistent alerts.
 */
class NovaNotificationManager(private val context: Context) {

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannels() {
        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val preAlertChannel = NotificationChannel(
            CHANNEL_PRE_ALERT,
            context.getString(R.string.channel_pre_alert_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_pre_alert_desc)
            enableLights(true)
            lightColor = SIGNAL_RED_INT
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 120, 80, 120)
        }

        val mainAlertChannel = NotificationChannel(
            CHANNEL_MAIN_ALERT,
            context.getString(R.string.channel_main_alert_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_main_alert_desc)
            enableLights(true)
            lightColor = SIGNAL_RED_INT
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 280, 120, 280, 120, 400)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                alarmAttributes
            )
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val standbyChannel = NotificationChannel(
            CHANNEL_STANDBY,
            context.getString(R.string.channel_standby_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_standby_desc)
            setShowBadge(false)
        }

        notificationManager.createNotificationChannels(
            listOf(preAlertChannel, mainAlertChannel, standbyChannel)
        )
    }

    fun buildReminderNotification(reminder: Reminder, phase: AlarmPhase): android.app.Notification {
        ensureChannels()

        val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
        val formattedTime = Instant.ofEpochMilli(reminder.scheduledAtMillis)
            .atZone(zone)
            .format(TIME_FORMATTER)

        val prefs = (context.applicationContext as? com.nosmith.nova.NovaApplication)?.preferences
        val accentColorInt = prefs?.let {
            val preset = it.getThemePreset()
            val argb = if (preset == com.nosmith.nova.domain.model.NovaThemePreset.CUSTOM) {
                it.getCustomAccentArgb()
            } else {
                preset.primaryArgb
            }
            argb.toInt()
        } ?: SIGNAL_RED_INT
        val preAlertSec = prefs?.getPreAlertSeconds() ?: 10

        val isPreAlert = phase == AlarmPhase.PRE_ALERT
        val channelId = if (isPreAlert) CHANNEL_PRE_ALERT else CHANNEL_MAIN_ALERT

        val title = when (phase) {
            AlarmPhase.PRE_ALERT -> "NOVA // T-${preAlertSec}S PRE-ALERT"
            AlarmPhase.MAIN_ALERT -> "NOVA // REMINDER ACTIVE"
            AlarmPhase.REPEAT_ALERT -> "NOVA // REPEAT #${reminder.repeatCount.coerceAtLeast(1)}"
        }

        val statusLine = when (phase) {
            AlarmPhase.PRE_ALERT -> "DUE AT $formattedTime • ARMED IN ${preAlertSec}S"
            AlarmPhase.MAIN_ALERT -> "DUE $formattedTime • TAP DONE OR SNOOZE"
            AlarmPhase.REPEAT_ALERT -> "DUE $formattedTime • REPEAT #${reminder.repeatCount} • PERSISTENT"
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminder.id)
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            (reminder.id * 100 + 1).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fullScreenIntent = Intent(context, ReminderAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminder.id)
            putExtra(ReminderScheduler.EXTRA_PHASE, phase.name)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            (reminder.id * 100 + 2).toInt(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(accentColorInt)
            .setColorized(true)
            .setContentTitle(title)
            .setContentText(reminder.title)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText("${reminder.title}\n$statusLine")
                    .setSummaryText("NOSMITH.EXE // LOCAL ALARM")
            )
            .setSubText(statusLine)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(!isPreAlert)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setContentIntent(if (isPreAlert) openAppPending else fullScreenPending)

        if (!isPreAlert) {
            val completeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_COMPLETE_REMINDER
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminder.id)
            }
            val completePending = PendingIntent.getBroadcast(
                context,
                (reminder.id * 100 + 3).toInt(),
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_SNOOZE_5M
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminder.id)
            }
            val snoozePending = PendingIntent.getBroadcast(
                context,
                (reminder.id * 100 + 4).toInt(),
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val terminateIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_TERMINATE_REMINDER
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminder.id)
            }
            val terminatePending = PendingIntent.getBroadcast(
                context,
                (reminder.id * 100 + 5).toInt(),
                terminateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "DONE", completePending)
            builder.addAction(0, "+5M SNOOZE", snoozePending)
            builder.addAction(0, "TERMINATE", terminatePending)
            builder.setFullScreenIntent(fullScreenPending, true)
        }

        return builder.build()
    }

    fun showReminderAlert(reminder: Reminder, phase: AlarmPhase) {
        if (!hasNotificationPermission()) return
        val notification = buildReminderNotification(reminder, phase)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(
                    notificationIdFor(reminder.id),
                    notification
                )
            } catch (_: SecurityException) {
                // Permission revoked concurrently by user
            }
        }
    }

    fun notificationIdForReminder(reminderId: Long): Int = notificationIdFor(reminderId)

    fun cancelReminderNotification(reminderId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(reminderId))
    }

    fun buildStandbyNotification(): android.app.Notification {
        ensureChannels()
        val prefs = (context.applicationContext as? com.nosmith.nova.NovaApplication)?.preferences
        val name = prefs?.getAssistantName()?.uppercase() ?: "NOVA"
        val wake = prefs?.getWakePhrase() ?: "Hey NOVA"
        val accentColorInt = prefs?.let {
            val preset = it.getThemePreset()
            val argb = if (preset == com.nosmith.nova.domain.model.NovaThemePreset.CUSTOM) {
                it.getCustomAccentArgb()
            } else {
                preset.primaryArgb
            }
            argb.toInt()
        } ?: SIGNAL_RED_INT
        val openIntent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            9001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_STANDBY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(accentColorInt)
            .setContentTitle("$name // STANDBY ARMED")
            .setContentText("Say \"$wake\" • On-device wake-word active")
            .setSubText("LOCAL MICROPHONE")
            .setOngoing(true)
            .setContentIntent(pending)
            .build()
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun notificationIdFor(reminderId: Long): Int = (10_000L + (reminderId % 50_000L)).toInt()

    companion object {
        const val CHANNEL_PRE_ALERT = "nova_pre_alert"
        const val CHANNEL_MAIN_ALERT = "nova_main_alert"
        const val CHANNEL_STANDBY = "nova_standby"
        const val STANDBY_NOTIFICATION_ID = 9001
        private val SIGNAL_RED_INT = Color.parseColor("#FF263D")
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
