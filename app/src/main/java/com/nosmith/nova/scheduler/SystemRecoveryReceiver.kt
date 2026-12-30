package com.nosmith.nova.scheduler

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.voice.WakeWordService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reconciles all pending reminder schedules and initializes permitted assistant infrastructure
 * after device reboot, clock adjustment, timezone change, or application update.
 */
class SystemRecoveryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val app = context.applicationContext as? NovaApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.announcer.warmup()
                app.repository.reconcileAllPending()
                if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    val hasMic = ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (hasMic && app.preferences.isMasterEnabled() && app.preferences.isWakeWordEnabled()) {
                        // Android 14/15/16 may restrict starting a microphone FGS directly from BOOT_COMPLETED
                        // unless the app holds VoiceInteractionService or an exemption; catch cleanly without crashing.
                        runCatching { WakeWordService.start(app) }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
