package com.nosmith.nova.ui.alert

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.scheduler.ReminderScheduler
import com.nosmith.nova.ui.components.NovaLogo
import com.nosmith.nova.ui.components.NovaLogoState
import com.nosmith.nova.ui.components.NovaPixelNetworkBackground
import com.nosmith.nova.ui.components.novaGlitchPhysics
import com.nosmith.nova.ui.components.novaLightSweep
import com.nosmith.nova.ui.hud.NovaAdaptiveHud
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.ui.theme.NovaTheme
import com.nosmith.nova.ui.theme.ProvideNovaMotion
import com.nosmith.nova.voice.SpeechState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * NOVA's own lock-screen / ambient alert visual flyout.
 * Displays the animated N logo, pixel constellation, and active alert terminal.
 */
class ReminderAlertActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = applicationContext as NovaApplication
        val targetId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)

        setContent {
            val themePreset by app.preferences.themePreset.collectAsStateWithLifecycle()
            val customAccentArgb by app.preferences.customAccentArgb.collectAsStateWithLifecycle()
            val darkGraphiteSurface by app.preferences.darkGraphiteSurface.collectAsStateWithLifecycle()

            NovaTheme(
                preset = themePreset,
                customAccentArgb = customAccentArgb,
                darkGraphiteSurface = darkGraphiteSurface
            ) {
                val reducedMotion by app.preferences.reducedMotion
                    .collectAsStateWithLifecycle()
                val activeAlert by app.repository.observeActiveAlert()
                    .collectAsStateWithLifecycle(initialValue = null)

                ProvideNovaMotion(userReducedMotion = reducedMotion) {
                    var isGlitching by remember { mutableStateOf(false) }
                    LaunchedEffect(activeAlert?.id, activeAlert?.repeatCount) {
                        isGlitching = true
                        delay(260L)
                        isGlitching = false
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NovaColors.TrueBlack)
                    ) {
                        NovaPixelNetworkBackground()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .novaGlitchPhysics(isGlitching)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NovaLogo(
                                    size = 38.dp,
                                    animateEntrance = true,
                                    logoState = if (isGlitching) NovaLogoState.GLITCH else NovaLogoState.SYNCING
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "NOSMITH.EXE // NOVA",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NovaColors.White
                                    )
                                    Text(
                                        text = "LOCK-SCREEN ALERT TERMINAL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NovaColors.SignalRed
                                    )
                                }
                            }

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
                                    },
                                    onSnoozeAlert = { id, mins ->
                                        lifecycleScope.launch {
                                            app.repository.snoozeReminder(id, mins)
                                            app.soundEngine.play(com.nosmith.nova.audio.NovaSoundEffect.SNOOZE)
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
}
