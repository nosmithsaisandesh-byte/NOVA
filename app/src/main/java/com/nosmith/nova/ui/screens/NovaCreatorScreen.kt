package com.nosmith.nova.ui.screens

import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nosmith.nova.BuildConfig
import com.nosmith.nova.ui.components.NovaDotMatrixReveal
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaLogo
import com.nosmith.nova.ui.components.NovaLogoState
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaTextDecoder
import com.nosmith.nova.ui.components.novaLightSweep
import com.nosmith.nova.ui.theme.NovaColors

/**
 * Hidden-terminal developer profile for NOSMITH.EXE (sourced from nosmith-exe.vercel.app).
 */
@Composable
fun NovaCreatorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NovaSectionHeader(
                title = "NOSMITH.EXE // THE BUILDER",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .border(1.dp, NovaColors.SignalRed)
                    .background(NovaColors.TrueBlack)
                    .clickable(onClick = onBack)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "< BACK",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.White
                )
            }
        }

        NovaDotMatrixReveal(revealKey = "creator_hero") {
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite,
                modifier = Modifier
                    .fillMaxWidth()
                    .novaLightSweep()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NovaLogo(
                        size = 86.dp,
                        animateEntrance = true,
                        logoState = NovaLogoState.SYNCING
                    )

                    NovaTextDecoder(
                        text = "NOSMITH SAI SANDESH",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NovaColors.White
                    )

                    Text(
                        text = "NOSMITH.EXE  •  HYDERABAD // IN",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "“I don’t just explore technology. I turn ideas into experiences, products and things people can actually use.”",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NovaColors.White
                    )
                }
            }
        }

        NovaDotMatrixReveal(revealKey = "creator_about") {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "> ABOUT ME & WORKSTATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    Text(
                        text = "Builder behind NOSMITH.EXE Personal Workstation (Hyprland // Caelestia Shell), TCP/IP Recon, and AI Workflows & Community (taught 60+ people AI workflows). Focused on tight motion timing, sharp transition framing, and usable systems.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NovaColors.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "> WHY NOVA WAS BUILT",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    Text(
                        text = "NOVA (Project 001) was created as a dedicated, zero-bloat local reminder instrument—not a chatbot—built to capture tasks, fire at exact scheduled times, and repeat until completed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NovaColors.Muted
                    )
                }
            }
        }

        NovaHudFrame(
            borderColor = NovaColors.BorderDim,
            containerColor = NovaColors.Graphite,
            showScanlines = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "> BUILD TELEMETRY",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaColors.SignalRed
                )
                BuildInfoRow("PROJECT", "NOVA // PROJECT 001")
                BuildInfoRow("VERSION", BuildConfig.VERSION_NAME)
                BuildInfoRow("BUILD CODE", BuildConfig.VERSION_CODE.toString())
                BuildInfoRow("PLATFORM", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                BuildInfoRow("PORTFOLIO", "nosmith-exe.vercel.app")
            }
        }
    }
}

@Composable
private fun BuildInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NovaColors.BorderDim)
            .background(NovaColors.TrueBlack)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = NovaColors.Muted,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = NovaColors.White
        )
    }
}
