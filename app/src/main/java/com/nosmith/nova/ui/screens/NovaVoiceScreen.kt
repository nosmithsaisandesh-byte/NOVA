package com.nosmith.nova.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaPillFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaWaveform
import com.nosmith.nova.ui.theme.NovaColors
import com.nosmith.nova.voice.SpeechState

/**
 * Interface 2: Dedicated Voice Assistant Screen.
 * Visually expands when listening, renders real-time waveform & local transcription,
 * and offers manual fallback if speech recognition fails.
 */
@Composable
fun NovaVoiceScreen(
    speechState: SpeechState,
    masterEnabled: Boolean,
    statusBanner: String?,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onResetError: () -> Unit,
    onFallbackManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isListening = speechState is SpeechState.Listening
    val isError = speechState is SpeechState.Error

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        NovaSectionHeader(
            title = "VOICE_CAPTURE.exe",
            trailing = if (isListening) "EXPANDED // ACTIVE" else "LOCAL-FIRST"
        )

        // Expandable listening terminal
        NovaHudFrame(
            borderColor = if (isListening || isError) NovaColors.SignalRed else NovaColors.BorderDim,
            containerColor = NovaColors.Graphite,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NovaStatusTag(
                        label = when {
                            isListening && (speechState as SpeechState.Listening).isOnDevice -> "MIC ON // ON-DEVICE"
                            isListening -> "MIC ON // LOCAL-FIRST"
                            isError -> "CAPTURE FAILED"
                            else -> "STANDBY"
                        },
                        active = isListening
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "WAKE: NOVA",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.Muted
                    )
                }

                if (isListening) {
                    val listening = speechState as SpeechState.Listening
                    Spacer(modifier = Modifier.height(6.dp))
                    NovaWaveform(
                        rmsLevel = listening.rmsLevel,
                        barCount = 32,
                        modifier = Modifier.height(56.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NovaColors.DeepRed)
                            .background(NovaColors.TrueBlack)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = listening.partialText.ifEmpty {
                                "> AWAITING VOICE COMMAND..."
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (listening.partialText.isNotEmpty()) NovaColors.White else NovaColors.Muted
                        )
                    }
                } else if (isError) {
                    val err = speechState as SpeechState.Error
                    Text(
                        text = "> ERROR: ${err.message}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NovaColors.SignalRed
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.SignalRed)
                                .background(NovaColors.TrueBlack)
                                .clickable {
                                    onResetError()
                                    onStartVoice()
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "RETRY VOICE",
                                style = MaterialTheme.typography.labelLarge,
                                color = NovaColors.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.TrueBlack)
                                .clickable {
                                    onResetError()
                                    onFallbackManual()
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "MANUAL ENTRY",
                                style = MaterialTheme.typography.labelLarge,
                                color = NovaColors.Muted
                            )
                        }
                    }
                } else {
                    Text(
                        text = "READY FOR LOCAL COMMAND",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NovaColors.White
                    )
                    Text(
                        text = "No conversation history is stored. Audio is never uploaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NovaColors.Muted
                    )
                }
            }
        }

        // Primary trigger pill (Reference 3 style)
        NovaPillFrame(
            accentColor = if (masterEnabled) NovaColors.SignalRed else NovaColors.Muted,
            activeDots = if (isListening) 5 else 2,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = masterEnabled) {
                    if (isListening) onStopVoice() else onStartVoice()
                }
        ) {
            Icon(
                imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (isListening) "Stop listening" else "Start listening",
                tint = NovaColors.SignalRed,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = when {
                    !masterEnabled -> "SYSTEM OFF — ENABLE IN SETTINGS"
                    isListening -> "STOP & PARSE COMMAND"
                    else -> "INITIATE VOICE CAPTURE"
                },
                style = MaterialTheme.typography.labelLarge,
                color = NovaColors.White,
                modifier = Modifier.weight(1f)
            )
        }

        statusBanner?.let { msg ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NovaColors.SignalRed)
                    .background(NovaColors.DeepRed.copy(alpha = 0.25f))
                    .padding(12.dp)
            ) {
                Text(
                    text = "> $msg",
                    style = MaterialTheme.typography.bodyLarge,
                    color = NovaColors.White
                )
            }
        }

        // Supported local syntax reference
        NovaHudFrame(
            borderColor = NovaColors.BorderDim,
            containerColor = NovaColors.TrueBlack,
            showScanlines = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "> SUPPORTED SYNTAX",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed
                )
                Text(
                    text = "\"Nova, remind me to carry my maths book at 7 PM.\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaColors.White
                )
                Text(
                    text = "\"Nova, remind me about homework in 30 minutes.\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaColors.White
                )
                Text(
                    text = "\"Nova, remind me tomorrow to submit my assignment.\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaColors.White
                )
            }
        }
    }
}
