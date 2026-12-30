package com.nosmith.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.assistant.NovaAssistantHelper
import com.nosmith.nova.domain.model.NovaAmbientMode
import com.nosmith.nova.domain.model.NovaAnimSpeed
import com.nosmith.nova.domain.model.NovaBlurStrength
import com.nosmith.nova.domain.model.NovaHapticPreset
import com.nosmith.nova.domain.model.NovaLanguage
import com.nosmith.nova.domain.model.NovaMotionIntensity
import com.nosmith.nova.domain.model.NovaOrbStyle
import com.nosmith.nova.domain.model.NovaSfxPreset
import com.nosmith.nova.domain.model.NovaThemePreset
import com.nosmith.nova.domain.model.NovaWakeSensitivity
import com.nosmith.nova.ui.components.NovaOrbState
import com.nosmith.nova.ui.components.NovaVoiceOrb
import com.nosmith.nova.haptics.NovaHapticsEngine
import com.nosmith.nova.notification.NovaTtsVoiceOption
import com.nosmith.nova.notification.NovaVoiceAudit
import com.nosmith.nova.notification.NovaVoiceProfile
import com.nosmith.nova.ui.components.NovaAccordion
import com.nosmith.nova.ui.components.NovaCyberSlider
import com.nosmith.nova.ui.components.NovaCyberSwitch
import com.nosmith.nova.ui.components.NovaDepthCarousel
import com.nosmith.nova.ui.components.NovaHudFrame
import com.nosmith.nova.ui.components.NovaSectionHeader
import com.nosmith.nova.ui.components.NovaStatusTag
import com.nosmith.nova.ui.components.NovaStretchySegmentedBar
import com.nosmith.nova.ui.theme.NovaColors

/**
 * Interface 5: Real Functional Settings Screen.
 * Exposes Male/Female Voice Profiles, independent Rate & Pitch sliders,
 * 1-second repeat interval control, Android permissions, and local data wipe.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NovaSettingsScreen(
    masterEnabled: Boolean,
    wakeWordEnabled: Boolean,
    ttsEnabled: Boolean,
    sfxEnabled: Boolean,
    sfxVolume: Float,
    hapticsEnabled: Boolean,
    hapticIntensity: Float,
    reducedMotion: Boolean,
    ttsVoiceProfile: NovaVoiceProfile,
    ttsSpeechRate: Float,
    ttsPitch: Float,
    ttsVoiceName: String?,
    availableVoices: List<NovaTtsVoiceOption>,
    voiceAudit: NovaVoiceAudit,
    exactAlarmGranted: Boolean,
    overlayGranted: Boolean,
    completedCount: Int,
    onToggleMaster: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onSelectSfxVolume: (Float) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSelectHapticIntensity: (Float) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onOpenCreatorPage: () -> Unit,
    onSelectVoiceProfile: (NovaVoiceProfile) -> Unit,
    onSelectSpeechRate: (Float) -> Unit,
    onSelectPitch: (Float) -> Unit,
    onSelectVoice: (String?) -> Unit,
    onTestVoice: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onClearCompleted: () -> Unit,
    repeatIntervalSeconds: Int = 1,
    onSelectRepeatInterval: (Int) -> Unit = {},
    onEmergencySilence: () -> Unit = {},
    onWipeAllData: () -> Unit = {},
    assistantName: String = "NOVA",
    wakePhrase: String = "Hey NOVA",
    language: NovaLanguage = NovaLanguage.AUTO,
    isLanguageTtsReady: (NovaLanguage) -> Boolean = { true },
    onUpdateAssistantName: (String) -> Unit = {},
    onUpdateWakePhrase: (String) -> Unit = {},
    onResetIdentity: () -> Unit = {},
    onSelectLanguage: (NovaLanguage) -> Unit = {},
    themePreset: NovaThemePreset = NovaThemePreset.NOSMITH_RED,
    customAccentArgb: Long = NovaThemePreset.NOSMITH_RED.primaryArgb,
    darkGraphiteSurface: Boolean = false,
    wakeSensitivity: NovaWakeSensitivity = NovaWakeSensitivity.BALANCED,
    onSelectThemePreset: (NovaThemePreset) -> Unit = {},
    onSelectCustomAccent: (Long) -> Unit = {},
    onToggleDarkGraphiteSurface: (Boolean) -> Unit = {},
    onResetTheme: () -> Unit = {},
    onSelectWakeSensitivity: (NovaWakeSensitivity) -> Unit = {},
    orbStyle: NovaOrbStyle = NovaOrbStyle.CLASSIC,
    orbScale: Float = 1.0f,
    orbGlowStrength: Float = 1.0f,
    motionIntensity: NovaMotionIntensity = NovaMotionIntensity.BALANCED,
    motionBlurStrength: NovaBlurStrength = NovaBlurStrength.MEDIUM,
    animSpeed: NovaAnimSpeed = NovaAnimSpeed.STANDARD,
    ambientMode: NovaAmbientMode = NovaAmbientMode.SUBTLE,
    batteryFriendlyMode: Boolean = false,
    compactVoiceLayout: Boolean = false,
    onSelectOrbStyle: (NovaOrbStyle) -> Unit = {},
    onSelectOrbScale: (Float) -> Unit = {},
    onSelectOrbGlow: (Float) -> Unit = {},
    onSelectMotionIntensity: (NovaMotionIntensity) -> Unit = {},
    onSelectMotionBlur: (NovaBlurStrength) -> Unit = {},
    onSelectAnimSpeed: (NovaAnimSpeed) -> Unit = {},
    onSelectAmbientMode: (NovaAmbientMode) -> Unit = {},
    onToggleBatteryFriendly: (Boolean) -> Unit = {},
    onToggleCompactVoiceLayout: (Boolean) -> Unit = {},
    onSelectHapticPreset: (NovaHapticPreset) -> Unit = {},
    onSelectSfxPreset: (NovaSfxPreset) -> Unit = {},
    onResetPersonalisation: () -> Unit = {},
    preAlertSeconds: Int = 10,
    onSelectPreAlertSeconds: (Int) -> Unit = {},
    userName: String = "",
    onUpdateUserName: (String) -> Unit = {},
    onClearUserName: () -> Unit = {},
    greetingsEnabled: Boolean = true,
    onToggleGreetings: (Boolean) -> Unit = {},
    personalityMode: com.nosmith.nova.domain.intelligence.NovaPersonalityMode = com.nosmith.nova.domain.intelligence.NovaPersonalityMode.CHILL,
    onSelectPersonalityMode: (com.nosmith.nova.domain.intelligence.NovaPersonalityMode) -> Unit = {},
    eyeShape: com.nosmith.nova.domain.model.NovaEyeShape = com.nosmith.nova.domain.model.NovaEyeShape.CYLINDER,
    onSelectEyeShape: (com.nosmith.nova.domain.model.NovaEyeShape) -> Unit = {},
    blinkCadence: com.nosmith.nova.domain.model.NovaBlinkCadence = com.nosmith.nova.domain.model.NovaBlinkCadence.NATURAL,
    onSelectBlinkCadence: (com.nosmith.nova.domain.model.NovaBlinkCadence) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = remember(context) {
        (context.applicationContext as? NovaApplication)?.haptics ?: NovaHapticsEngine(context)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(NovaColors.TrueBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NovaSectionHeader(title = "PERSONALIZATION // YOUR NAME", trailing = userName.ifBlank { "UNSET" }.uppercase())
        }

        item {
            var draftUserName by remember(userName) { mutableStateOf(userName) }
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "WHAT SHOULD NOVA CALL YOU?",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    OutlinedTextField(
                        value = draftUserName,
                        onValueChange = { draftUserName = it },
                        singleLine = true,
                        placeholder = { Text("Enter your preferred name", color = NovaColors.Muted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.SignalRed)
                                .background(NovaColors.TrueBlack)
                                .clickable { onUpdateUserName(draftUserName) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SAVE NAME", style = MaterialTheme.typography.labelLarge, color = NovaColors.White)
                        }
                        if (userName.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .border(1.dp, NovaColors.BorderDim)
                                    .background(NovaColors.TrueBlack)
                                    .clickable {
                                        draftUserName = ""
                                        onClearUserName()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("CLEAR", style = MaterialTheme.typography.labelSmall, color = NovaColors.Muted)
                            }
                        }
                    }
                    SettingSwitchRow(
                        title = "LAUNCH GREETING",
                        subtitle = "Greet you once per genuine app launch using local time",
                        checked = greetingsEnabled,
                        haptics = haptics,
                        onCheckedChange = onToggleGreetings
                    )
                    Text(
                        text = "PERSONALITY MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.nosmith.nova.domain.intelligence.NovaPersonalityMode.entries.forEach { mode ->
                            val selected = personalityMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, if (selected) NovaColors.SignalRed else NovaColors.BorderDim)
                                    .background(if (selected) NovaColors.DeepRed.copy(alpha = 0.45f) else NovaColors.TrueBlack)
                                    .clickable { onSelectPersonalityMode(mode) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NovaColors.White else NovaColors.Muted
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            NovaSectionHeader(title = "ASSISTANT IDENTITY & WAKE CALL")
        }

        item {
            var draftName by remember(assistantName) { mutableStateOf(assistantName) }
            var draftWake by remember(wakePhrase) { mutableStateOf(wakePhrase) }
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ASSISTANT DISPLAY NAME",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "CUSTOM WAKE PHRASE (INDEPENDENT OF NAME)",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    OutlinedTextField(
                        value = draftWake,
                        onValueChange = { draftWake = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaColors.SignalRed,
                            unfocusedBorderColor = NovaColors.BorderDim,
                            focusedTextColor = NovaColors.White,
                            unfocusedTextColor = NovaColors.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.SignalRed)
                                .background(NovaColors.TrueBlack)
                                .clickable {
                                    onUpdateAssistantName(draftName)
                                    onUpdateWakePhrase(draftWake)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SAVE IDENTITY", style = MaterialTheme.typography.labelLarge, color = NovaColors.White)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.TrueBlack)
                                .clickable { onResetIdentity() }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("RESET DEFAULT", style = MaterialTheme.typography.labelLarge, color = NovaColors.Muted)
                        }
                    }
                }
            }
        }

        item {
            NovaSectionHeader(title = "SPEECH & TTS LANGUAGE")
        }

        item {
            val langs = remember { NovaLanguage.entries }
            val selectedIdx = langs.indexOf(language).coerceAtLeast(0)
            val langReady = isLanguageTtsReady(language)
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NovaStretchySegmentedBar(
                        options = langs.map { it.nativeLabel },
                        selectedIndex = selectedIdx,
                        onSelect = { idx -> onSelectLanguage(langs[idx]) },
                        haptics = haptics
                    )
                    Text(
                        text = if (langReady || language == NovaLanguage.AUTO) {
                            "ACTIVE: ${language.displayName} • TTS VOICE AVAILABLE"
                        } else {
                            "${language.displayName} TTS VOICE PACK MISSING — INSTALL IN SPEECH SETTINGS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (langReady || language == NovaLanguage.AUTO) NovaColors.Muted else NovaColors.SignalRed
                    )
                }
            }
        }

        item {
            NovaSectionHeader(title = "THEMES & APPEARANCE", trailing = themePreset.displayName.uppercase())
        }

        item {
            val presets = remember { NovaThemePreset.standardPresets }
            val customSwatches = remember {
                listOf(
                    0xFFFF263DL, 0xFFFF5E00L, 0xFFFFD600L, 0xFF00FF9DL,
                    0xFF00E5FFL, 0xFF6366F1L, 0xFFFF2EB2L, 0xFFFFFFFFL
                )
            }
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "THEME PRESETS",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val selected = themePreset == preset
                            Row(
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (selected) Color(preset.primaryArgb) else NovaColors.BorderDim
                                    )
                                    .background(
                                        if (selected) Color(preset.deepArgb).copy(alpha = 0.45f)
                                        else NovaColors.TrueBlack
                                    )
                                    .clickable { onSelectThemePreset(preset) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.primaryArgb))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = preset.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NovaColors.White else NovaColors.Muted
                                )
                            }
                        }
                    }

                    Text(
                        text = "CUSTOM ACCENT PALETTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.Muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        customSwatches.forEach { argb ->
                            val isSelected = themePreset == NovaThemePreset.CUSTOM && customAccentArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) NovaColors.White else NovaColors.BorderDim,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectCustomAccent(argb) }
                            )
                        }
                    }

                    val lowContrastCustom = themePreset == NovaThemePreset.CUSTOM &&
                        Color(customAccentArgb).luminance() < 0.08f
                    if (lowContrastCustom) {
                        Text(
                            text = "CONTRAST WARNING: DARK ACCENT MAY REDUCE LEGIBILITY",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                    }

                    Text(
                        text = "ORB STYLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    val orbStyles = remember { NovaOrbStyle.entries }
                    NovaStretchySegmentedBar(
                        options = orbStyles.map { it.displayName.uppercase() },
                        selectedIndex = orbStyles.indexOf(orbStyle).coerceAtLeast(0),
                        onSelect = { idx -> onSelectOrbStyle(orbStyles[idx]) },
                        haptics = haptics
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ORB SIZE: ${(orbScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.Muted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("-" to -0.10f, "100%" to 0f, "+" to 0.10f).forEach { (lbl, delta) ->
                                Box(
                                    modifier = Modifier
                                        .border(1.dp, NovaColors.BorderDim)
                                        .background(NovaColors.TrueBlack)
                                        .clickable {
                                            haptics.pulseTick()
                                            val next = if (delta == 0f) 1.0f else (orbScale + delta).coerceIn(0.65f, 1.45f)
                                            onSelectOrbScale(next)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = NovaColors.White)
                                }
                            }
                        }
                    }
                    NovaCyberSlider(
                        value = orbScale,
                        valueRange = 0.65f..1.45f,
                        steps = 0,
                        onValueChange = onSelectOrbScale,
                        haptics = haptics
                    )

                    Text(
                        text = "ORB GLOW STRENGTH: ${(orbGlowStrength * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.Muted
                    )
                    NovaCyberSlider(
                        value = orbGlowStrength,
                        valueRange = 0.35f..1.50f,
                        onValueChange = onSelectOrbGlow,
                        haptics = haptics
                    )

                    Text(
                        text = "EYE SHAPE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.Muted
                    )
                    val eyeShapes = remember { com.nosmith.nova.domain.model.NovaEyeShape.entries }
                    NovaStretchySegmentedBar(
                        options = eyeShapes.map { it.displayName.uppercase() },
                        selectedIndex = eyeShapes.indexOf(eyeShape).coerceAtLeast(0),
                        onSelect = { idx -> onSelectEyeShape(eyeShapes[idx]) },
                        haptics = haptics
                    )

                    Text(
                        text = "BLINK CADENCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.Muted
                    )
                    val cadences = remember { com.nosmith.nova.domain.model.NovaBlinkCadence.entries }
                    NovaStretchySegmentedBar(
                        options = cadences.map { it.displayName.uppercase() },
                        selectedIndex = cadences.indexOf(blinkCadence).coerceAtLeast(0),
                        onSelect = { idx -> onSelectBlinkCadence(cadences[idx]) },
                        haptics = haptics
                    )

                    Text(
                        text = "MOTION INTENSITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    val intensities = remember { NovaMotionIntensity.entries }
                    NovaStretchySegmentedBar(
                        options = intensities.map { it.displayName.uppercase() },
                        selectedIndex = intensities.indexOf(motionIntensity).coerceAtLeast(0),
                        onSelect = { idx -> onSelectMotionIntensity(intensities[idx]) },
                        haptics = haptics
                    )

                    Text(
                        text = "NOS MOTION BLUR / TRAIL",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    val blurs = remember { NovaBlurStrength.entries }
                    NovaStretchySegmentedBar(
                        options = blurs.map { it.displayName.uppercase() },
                        selectedIndex = blurs.indexOf(motionBlurStrength).coerceAtLeast(0),
                        onSelect = { idx -> onSelectMotionBlur(blurs[idx]) },
                        haptics = haptics
                    )

                    Text(
                        text = "ANIMATION SPEED",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    val speeds = remember { NovaAnimSpeed.entries }
                    NovaStretchySegmentedBar(
                        options = speeds.map { it.displayName.uppercase() },
                        selectedIndex = speeds.indexOf(animSpeed).coerceAtLeast(0),
                        onSelect = { idx -> onSelectAnimSpeed(speeds[idx]) },
                        haptics = haptics
                    )

                    Text(
                        text = "AMBIENT BACKGROUND",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    val ambients = remember { NovaAmbientMode.entries }
                    NovaStretchySegmentedBar(
                        options = ambients.map { it.displayName.uppercase() },
                        selectedIndex = ambients.indexOf(ambientMode).coerceAtLeast(0),
                        onSelect = { idx -> onSelectAmbientMode(ambients[idx]) },
                        haptics = haptics
                    )

                    Text(
                        text = "HAPTICS PRESET",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    val hapticPresets = remember { NovaHapticPreset.entries }
                    val currentHapticPreset = when {
                        !hapticsEnabled -> NovaHapticPreset.OFF
                        hapticIntensity <= 0.72f -> NovaHapticPreset.SUBTLE
                        else -> NovaHapticPreset.STRONG
                    }
                    NovaStretchySegmentedBar(
                        options = hapticPresets.map { it.displayName.uppercase() },
                        selectedIndex = hapticPresets.indexOf(currentHapticPreset).coerceAtLeast(0),
                        onSelect = { idx -> onSelectHapticPreset(hapticPresets[idx]) },
                        haptics = haptics
                    )

                    Text(
                        text = "SOUND EFFECTS PRESET",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    val sfxPresets = remember { NovaSfxPreset.entries }
                    val currentSfxPreset = when {
                        !sfxEnabled -> NovaSfxPreset.OFF
                        sfxVolume <= 0.65f -> NovaSfxPreset.MINIMAL
                        else -> NovaSfxPreset.FULL
                    }
                    NovaStretchySegmentedBar(
                        options = sfxPresets.map { it.displayName.uppercase() },
                        selectedIndex = sfxPresets.indexOf(currentSfxPreset).coerceAtLeast(0),
                        onSelect = { idx -> onSelectSfxPreset(sfxPresets[idx]) },
                        haptics = haptics
                    )

                    SettingSwitchRow(
                        title = "DARK GRAPHITE SURFACE",
                        subtitle = "Switch base background from True Black (#000000) to Dark Graphite",
                        checked = darkGraphiteSurface,
                        haptics = haptics,
                        onCheckedChange = onToggleDarkGraphiteSurface
                    )

                    SettingSwitchRow(
                        title = "BATTERY-FRIENDLY MOTION",
                        subtitle = "Disables ambient particles and fake motion blur trails",
                        checked = batteryFriendlyMode,
                        haptics = haptics,
                        onCheckedChange = onToggleBatteryFriendly
                    )

                    SettingSwitchRow(
                        title = "COMPACT VOICE LAYOUT",
                        subtitle = "Uses a tighter orb footprint on the dashboard",
                        checked = compactVoiceLayout,
                        haptics = haptics,
                        onCheckedChange = onToggleCompactVoiceLayout
                    )

                    var previewState by remember { mutableStateOf(NovaOrbState.STANDBY) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NovaColors.SignalRed)
                            .background(NovaColors.TrueBlack)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NovaVoiceOrb(
                            orbState = previewState,
                            rmsLevel = if (previewState == NovaOrbState.LISTENING) 0.65f else 0f,
                            assistantName = assistantName,
                            size = 76.dp,
                            orbStyle = orbStyle,
                            orbScale = orbScale,
                            glowStrength = orbGlowStrength,
                            eyeShape = eyeShape,
                            blinkCadence = blinkCadence,
                            onClick = {
                                previewState = when (previewState) {
                                    NovaOrbState.STANDBY -> NovaOrbState.LISTENING
                                    NovaOrbState.LISTENING -> NovaOrbState.PROCESSING
                                    NovaOrbState.PROCESSING -> NovaOrbState.SPEAKING
                                    else -> NovaOrbState.STANDBY
                                }
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LIVE PREVIEW // ${themePreset.displayName.uppercase()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = NovaColors.SignalRed
                            )
                            Text(
                                text = "${orbStyle.displayName.uppercase()} • TAP ORB TO CYCLE STATE",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.Muted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.Graphite)
                                .clickable { onResetPersonalisation() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("RESET", style = MaterialTheme.typography.labelSmall, color = NovaColors.White)
                        }
                    }
                }
            }
        }

        item {
            NovaSectionHeader(title = "WAKE SENSITIVITY")
        }

        item {
            val levels = remember { NovaWakeSensitivity.entries }
            val selectedLevelIdx = levels.indexOf(wakeSensitivity).coerceAtLeast(0)
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NovaStretchySegmentedBar(
                        options = levels.map { it.displayName.uppercase() },
                        selectedIndex = selectedLevelIdx,
                        onSelect = { idx -> onSelectWakeSensitivity(levels[idx]) },
                        haptics = haptics
                    )
                    Text(
                        text = "THRESHOLD: ${(wakeSensitivity.minConfidence * 100).toInt()}% • PREVENTS FALSE ACTIVATIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.Muted
                    )
                }
            }
        }

        item {
            NovaSectionHeader(title = "SYSTEM_CONFIG.exe", trailing = "LOCAL ONLY")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingSwitchRow(
                        title = "MASTER REMINDER ENGINE",
                        subtitle = "Arms or disarms all AlarmManager schedules",
                        checked = masterEnabled,
                        haptics = haptics,
                        onCheckedChange = onToggleMaster
                    )
                    SettingSwitchRow(
                        title = "ON-DEVICE WAKE-WORD STANDBY",
                        subtitle = "Foreground AudioRecord listener for \"HEY NOVA\" (MIC indicator shown)",
                        checked = wakeWordEnabled,
                        haptics = haptics,
                        onCheckedChange = onToggleWakeWord
                    )
                    SettingSwitchRow(
                        title = "VOICE ANNOUNCEMENTS (TTS)",
                        subtitle = "Speaks \"Reminder. <task>.\" at main & 2-minute repeats",
                        checked = ttsEnabled,
                        haptics = haptics,
                        onCheckedChange = onToggleTts
                    )
                    SettingSwitchRow(
                        title = "SYNTHESIZED SFX ENGINE",
                        subtitle = "Futuristic mic ON/OFF, confirmation & alert tones",
                        checked = sfxEnabled,
                        haptics = haptics,
                        onCheckedChange = onToggleSfx
                    )
                    if (sfxEnabled) {
                        Text(
                            text = "SFX VOLUME // ${(sfxVolume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                        NovaCyberSlider(
                            value = sfxVolume,
                            valueRange = 0.25f..1.0f,
                            onValueChange = onSelectSfxVolume,
                            haptics = haptics
                        )
                    }
                    SettingSwitchRow(
                        title = "HAPTIC ENGINE 2.0",
                        subtitle = "Tactile pulses, progressive HOLD DONE & switch feedback",
                        checked = hapticsEnabled,
                        haptics = haptics,
                        onCheckedChange = onToggleHaptics
                    )
                    if (hapticsEnabled) {
                        Text(
                            text = "HAPTIC INTENSITY // ${(hapticIntensity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaColors.SignalRed
                        )
                        NovaCyberSlider(
                            value = hapticIntensity,
                            valueRange = 0.40f..1.0f,
                            onValueChange = onSelectHapticIntensity,
                            haptics = haptics
                        )
                    }
                    SettingSwitchRow(
                        title = "REDUCED MOTION",
                        subtitle = "Disables impact shakes, scan sweeps & heavy transitions",
                        checked = reducedMotion,
                        haptics = haptics,
                        onCheckedChange = onToggleReducedMotion
                    )
                }
            }
        }

        item {
            NovaSectionHeader(
                title = "NOVA VOICE SYSTEM",
                trailing = if (voiceAudit.activeVoiceIsOffline) "OFFLINE READY" else "CHECK VOICE"
            )
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "AUDIT // ENGINE: ${voiceAudit.enginePackage} • OFFLINE MALE: ${voiceAudit.offlineMaleCount} • OFFLINE FEMALE: ${voiceAudit.offlineFemaleCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (voiceAudit.activeMatchesProfileGender) NovaColors.White else NovaColors.SignalRed
                    )
                    if (!voiceAudit.activeMatchesProfileGender) {
                        Text(
                            text = "No matching offline ${ttsVoiceProfile.targetGender.name} voice installed on this device. Tap MANAGE VOICES to download the voice pack in Android TTS.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NovaColors.SignalRed
                        )
                    }

                    Text(
                        text = "VOICE PERSONALITY PROFILE",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )

                    NovaStretchySegmentedBar(
                        options = listOf("NOVA MALE", "NOVA FEMALE"),
                        selectedIndex = if (ttsVoiceProfile == NovaVoiceProfile.MALE_COMPOSED) 0 else 1,
                        onSelect = { idx ->
                            onSelectVoiceProfile(
                                if (idx == 0) NovaVoiceProfile.MALE_COMPOSED
                                else NovaVoiceProfile.FEMALE_COMPOSED
                            )
                        },
                        haptics = haptics
                    )

                    NovaDepthCarousel(items = NovaVoiceProfile.entries) { profile, _ ->
                        val selected = ttsVoiceProfile == profile
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (selected) NovaColors.SignalRed else NovaColors.BorderDim
                                )
                                .background(
                                    if (selected) NovaColors.DeepRed.copy(alpha = 0.28f)
                                    else NovaColors.TrueBlack
                                )
                                .clickable { onSelectVoiceProfile(profile) }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = profile.displayTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) NovaColors.White else NovaColors.Muted
                            )
                            Text(
                                text = profile.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaColors.Muted
                            )
                        }
                    }

                    Text(
                        text = "SPEECH RATE // ${String.format("%.2fx", ttsSpeechRate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    NovaCyberSlider(
                        value = ttsSpeechRate,
                        valueRange = 0.65f..1.20f,
                        onValueChange = onSelectSpeechRate,
                        haptics = haptics
                    )

                    Text(
                        text = "VOICE PITCH // ${String.format("%.2fx", ttsPitch)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    NovaCyberSlider(
                        value = ttsPitch,
                        valueRange = 0.75f..1.25f,
                        onValueChange = onSelectPitch,
                        haptics = haptics
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.SignalRed)
                                .background(NovaColors.TrueBlack)
                                .clickable(onClick = onTestVoice)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "> PREVIEW VOICE",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, NovaColors.BorderDim)
                                .background(NovaColors.TrueBlack)
                                .clickable {
                                    haptics.pulseButton()
                                    onOpenTtsSettings()
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "MANAGE VOICES",
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaColors.Muted
                            )
                        }
                    }

                    NovaAccordion(
                        title = "INSTALLED TTS VOICES (${availableVoices.size})",
                        subtitle = "Offline vs Network-dependent engine voices",
                        haptics = haptics
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VoiceOptionRow(
                                label = "AUTO (PROFILE-MATCHED OFFLINE)",
                                selected = ttsVoiceName == null,
                                onClick = { onSelectVoice(null) }
                            )
                            availableVoices.forEach { voice ->
                                VoiceOptionRow(
                                    label = voice.label,
                                    selected = ttsVoiceName == voice.name,
                                    onClick = { onSelectVoice(voice.name) }
                                )
                            }
                            Text(
                                text = "Note: Android TTS personalities depend on installed local voice packs. Install additional male/female offline packs in Android TTS Settings if only one gender pack is present.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaColors.Muted
                            )
                        }
                    }
                }
            }
        }

        item {
            NovaSectionHeader(title = "ANDROID SYSTEM PERMISSIONS")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PermissionRow(
                        title = "FLOATING VOICE OVERLAY",
                        subtitle = "Allows HUD to float over other apps on wake-word",
                        granted = overlayGranted,
                        onClick = onOpenOverlaySettings
                    )
                    PermissionRow(
                        title = "EXACT ALARM SCHEDULING",
                        subtitle = "Required for T-15s pre-alert and exact deadline triggers",
                        granted = exactAlarmGranted,
                        onClick = onOpenExactAlarmSettings
                    )
                    val isAssistant = remember(context) { NovaAssistantHelper.isNovaDefaultAssistant(context) }
                    ActionSettingRow(
                        title = "DEFAULT DIGITAL ASSISTANT",
                        subtitle = if (isAssistant) {
                            "ACTIVE: NOVA is configured as system assistant"
                        } else {
                            NovaAssistantHelper.getOemLimitationNote()
                        },
                        actionLabel = if (isAssistant) "ACTIVE" else "CONFIGURE",
                        onClick = onOpenAssistantSettings
                    )
                    ActionSettingRow(
                        title = "BATTERY & BACKGROUND EXECUTION",
                        subtitle = "Allow unrestricted background activity for reliable alerts",
                        actionLabel = "APP INFO",
                        onClick = onOpenAppInfoSettings
                    )
                }
            }
        }

        item {
            NovaSectionHeader(title = "REPEAT & EMERGENCY CONTROLS")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val options = listOf(1, 2, 5, 15)
                    val idx = options.indexOf(repeatIntervalSeconds).let { if (it >= 0) it else 0 }
                    Text(
                        text = "POST-SPEECH REPEAT GAP (DEFAULT: 1S)",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.SignalRed
                    )
                    NovaStretchySegmentedBar(
                        options = listOf("1S", "2S", "5S", "15S"),
                        selectedIndex = idx,
                        onSelect = { i -> onSelectRepeatInterval(options[i]) },
                        haptics = haptics
                    )
                    Text(
                        text = "PRE-ALERT WARNING LEAD TIME: ${preAlertSeconds}S (3S–60S, DEFAULT: 10S)",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaColors.TechnicalCyan
                    )
                    NovaCyberSlider(
                        value = preAlertSeconds.toFloat(),
                        valueRange = 3f..60f,
                        onValueChange = { v -> onSelectPreAlertSeconds(v.toInt().coerceIn(3, 60)) },
                        haptics = haptics
                    )
                    ActionSettingRow(
                        title = "EMERGENCY SILENCE",
                        subtitle = "Immediately stop active alert speech, sound & haptics",
                        actionLabel = "SILENCE",
                        onClick = onEmergencySilence
                    )
                }
            }
        }

        item {
            NovaSectionHeader(title = "LOCAL SQLITE STORAGE")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.BorderDim,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "COMPLETED HISTORY",
                            style = MaterialTheme.typography.titleMedium,
                            color = NovaColors.White
                        )
                        Text(
                            text = "$completedCount completed reminders stored locally",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NovaColors.Muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (completedCount > 0) NovaColors.SignalRed else NovaColors.BorderDim
                            )
                            .background(NovaColors.TrueBlack)
                            .clickable(enabled = completedCount > 0, onClick = onClearCompleted)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "PURGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (completedCount > 0) NovaColors.SignalRed else NovaColors.Muted
                        )
                    }
                }
            }
        }
        item {
            NovaSectionHeader(title = "CREATOR & SYSTEM IDENTITY")
        }

        item {
            NovaHudFrame(
                borderColor = NovaColors.SignalRed,
                containerColor = NovaColors.Graphite,
                showScanlines = false
            ) {
                ActionSettingRow(
                    title = "NOSMITH.EXE // NOVA",
                    subtitle = "Developer signature, N-logo & build telemetry",
                    actionLabel = "OPEN PAGE",
                    onClick = {
                        haptics.pulseButton()
                        onOpenCreatorPage()
                    },
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NovaColors.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )
        }
        NovaStatusTag(
            label = if (granted) "GRANTED" else "ENABLE",
            active = granted,
            modifier = Modifier.clickable(onClick = onClick)
        )
    }
}

@Composable
private fun VoiceOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (selected) NovaColors.SignalRed else NovaColors.BorderDim)
            .background(if (selected) NovaColors.DeepRed.copy(alpha = 0.25f) else NovaColors.TrueBlack)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (selected) "> $label" else "  $label",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) NovaColors.White else NovaColors.Muted
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    haptics: NovaHapticsEngine,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NovaColors.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )
        }
        Spacer(modifier = Modifier.padding(horizontal = 6.dp))
        NovaCyberSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            haptics = haptics
        )
    }
}

@Composable
private fun ActionSettingRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NovaColors.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = NovaColors.Muted
            )
        }
        Box(
            modifier = Modifier
                .border(1.dp, NovaColors.SignalRed)
                .background(NovaColors.TrueBlack)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = NovaColors.White
            )
        }
    }
}
