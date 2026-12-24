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
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaTextDecoder
import com.nosmith.nova.ui.theme.NovaColors

/**
 * Developer signature & about screen for NOSMITH.EXE.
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
                title = "CREATOR // NOSMITH.EXE",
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NovaLogo(size = 84.dp, animateEntrance = true)

                    NovaTextDecoder(
                        text = "NOVA",
                        style = MaterialTheme.typography.displayLarge,
                        color = NovaColors.White
                    )

                    Text(
                        text = "CREATED BY NOSMITH.EXE",
                        style = MaterialTheme.typography.labelLarge,
                        color = NovaColors.SignalRed
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "A dedicated, local-first reminder instrument built to capture tasks, trigger at exact scheduled times, and repeat persistently until completed.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NovaColors.White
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
                BuildInfoRow("VERSION", BuildConfig.VERSION_NAME)
                BuildInfoRow("BUILD CODE", BuildConfig.VERSION_CODE.toString())
                BuildInfoRow("PACKAGE", BuildConfig.APPLICATION_ID)
                BuildInfoRow("PLATFORM", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                BuildInfoRow("STORAGE", "Local SQLite (Room)")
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
