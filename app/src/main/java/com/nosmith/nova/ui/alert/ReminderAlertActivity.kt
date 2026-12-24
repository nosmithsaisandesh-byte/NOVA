package com.nosmith.nova.ui.alert

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.scheduler.ReminderScheduler
import com.nosmith.nova.ui.hud.NovaAdaptiveHud
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaTheme
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.launch

/**
 * Full-screen / lockscreen red system flyout for active NOVA reminder alerts.
 */
class ReminderAlertActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = applicationContext as NovaApplication
        val targetId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)

        setContent {
            NovaTheme {
                val activeAlert by app.repository.observeActiveAlert()
                    .collectAsStateWithLifecycle(initialValue = null)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NovaColors.VoidBlack)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "NOSMITH.EXE // NOVA ALERT FLYOUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )

                        if (activeAlert != null) {
                            NovaAdaptiveHud(
                                speechState = SpeechState.Idle,
                                activeAlert = activeAlert,
                                masterEnabled = true,
                                onStartListening = {},
                                onStopListening = {},
                                onDismissError = {},
                                onCompleteAlert = { id ->
                                    lifecycleScope.launch {
                                        app.repository.completeReminder(id)
                                        finish()
                                    }
                                },
                                onTerminateAlert = { id ->
                                    lifecycleScope.launch {
                                        app.repository.terminateReminder(id)
                                        finish()
                                    }
                                }
                            )
                        } else {
                            Text(
                                text = "NO ACTIVE ALERTS PENDING.",
                                style = MaterialTheme.typography.titleMedium,
                                color = NovaColors.Muted
                            )
                            if (targetId <= 0L) {
                                finish()
                            }
                        }
                    }
                }
            }
        }
    }
}
