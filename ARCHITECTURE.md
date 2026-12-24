# Architecture — NOVA

## Clean Architecture Layers

```
app/src/main/java/com/nosmith/nova/
├── data/
│   ├── db/
│   │   ├── NovaDatabase.kt          # Room database (version 1)
│   │   ├── ReminderDao.kt           # Reactive Flow + synchronous scheduler queries
│   │   └── ReminderEntity.kt        # Persistent reminder schema + generation token
│   ├── preferences/
│   │   └── NovaPreferences.kt       # Master ON/OFF, wake-word toggle, TTS toggle
│   └── repository/
│       └── ReminderRepository.kt    # Single source of truth + scheduler coordination
├── domain/
│   ├── model/
│   │   ├── Reminder.kt              # Domain model
│   │   ├── RepeatState.kt           # IDLE, PRE_ALERT, ALERTING, REPEATING, COMPLETED
│   │   └── ParsedVoiceCommand.kt    # Result of local voice parsing
│   ├── parser/
│   │   └── VoiceCommandParser.kt    # Deterministic NLP/regex parser (date, time, duration)
│   └── scheduler/
│       └── ReminderScheduleCalculator.kt # Pure functions for T-15s, T-0, +2m repeat math
├── scheduler/
│   ├── ReminderScheduler.kt         # AlarmManager exact alarm scheduling & cancellation
│   ├── ReminderAlarmReceiver.kt     # Handles PRE_ALERT, MAIN_ALERT, REPEAT_ALERT, COMPLETE
│   └── SystemRecoveryReceiver.kt    # Reconciles alarms on BOOT, TIME_SET, TIMEZONE_CHANGED
├── notification/
│   ├── NovaNotificationManager.kt   # Custom red/black notification channels & RemoteViews/actions
│   └── NovaAnnouncer.kt             # Local TextToSpeech ("Reminder: <title>.")
├── voice/
│   ├── NovaSpeechEngine.kt          # On-device-first SpeechRecognizer wrapper
│   ├── WakeWordEngine.kt            # On-device AudioRecord wake-word detector ("NOVA")
│   └── WakeWordService.kt           # User-controlled foreground service with mic indicator
├── assistant/
│   ├── NovaVoiceInteractionService.kt
│   ├── NovaVoiceInteractionSessionService.kt
│   └── NovaVoiceInteractionSession.kt # Renders Adaptive HUD directly inside assistant overlay
└── ui/
    ├── theme/                       # Nosmith.exe palette, typography, angular shapes, scanlines
    ├── components/
    │   ├── HoldToCompleteButton.kt  # Touch-and-hold red progress completion control
    │   ├── NovaHudFrames.kt         # Angular HUD brackets, glitch & scanline modifiers
    │   └── NovaWaveform.kt          # Real-time audio amplitude waveform
    ├── hud/
    │   └── NovaAdaptiveHud.kt       # State A (Standby), State B (Listening), State C (Alert)
    ├── alert/
    │   └── ReminderAlertActivity.kt # Full-screen / lockscreen red system flyout
    └── dashboard/
        ├── NovaViewModel.kt
        └── NovaDashboardScreen.kt
```

## Reminder Lifecycle & Duplicate Prevention

1. **Creation**: Saved to Room with `scheduleGeneration = 1`, `repeatState = IDLE`, `nextAlertAtMillis = scheduledAtMillis - 15_000L` (or `scheduledAtMillis` if within 15 seconds).
2. **Scheduling**: `ReminderScheduler` computes deterministic `PendingIntent` request codes from `(reminderId, phase)` and embeds `scheduleGeneration` in the `Intent` extras.
3. **Pre-Alert (T-15s)**: `ReminderAlarmReceiver` verifies `entity.scheduleGeneration == intentGeneration` and `!entity.isCompleted`. Updates `repeatState = PRE_ALERT`, posts pre-alert notification, and schedules `MAIN_ALERT` at `scheduledAtMillis`.
4. **Main Alert (T-0)**: Updates `repeatState = ALERTING`, `nextAlertAtMillis = scheduledAtMillis + 120_000L`, posts high-priority red/black alert notification + full-screen flyout, speaks `"Reminder: <title>."`, and schedules `REPEAT_ALERT` for +2 minutes.
5. **Repeat (T+2m, T+4m, ...)**: Updates `repeatState = REPEATING`, increments `nextAlertAtMillis` by `120_000L`, re-alerts, and schedules the next repeat. Never auto-dismisses.
6. **Completion**: User holds **DONE** (or taps notification **COMPLETE** action for accessibility). `ReminderRepository.completeReminder(id)` sets `isCompleted = true`, `repeatState = COMPLETED`, increments `scheduleGeneration`, cancels all pending `PendingIntent`s, and dismisses active notifications.

## HyperOS 3 / Redmi Note 13 Pro+ 5G Notes

- **Exact Alarms**: On Android 14+ (API 34–36), `SCHEDULE_EXACT_ALARM` may require user approval in *Special app access -> Alarms & reminders* if `USE_EXACT_ALARM` is restricted by Play/OEM policy. NOVA checks `AlarmManager.canScheduleExactAlarms()` and surfaces a direct settings shortcut in the HUD when ungranted.
- **Autostart & Battery Saver (HyperOS)**: HyperOS aggressively kills background receivers unless **Autostart** is enabled and **Battery saver** is set to *No restrictions*. NOVA documents and links to these system settings when needed.
- **Power-Button Assistant**: Android's `VoiceInteractionService` requires the user to select **NOVA** under *Settings -> Apps -> Default apps -> Digital assistant app*. On HyperOS, long-pressing the power button invokes the selected digital assistant when *Wake with Power button* is enabled in *Additional settings -> Gesture shortcuts*.
