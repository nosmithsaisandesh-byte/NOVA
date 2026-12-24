# NOVA // NOSMITH.EXE

**PROJECT 001** — Local-first, persistent reminder engine & system digital assistant for Android (HyperOS 3 / Android 16) and Linux (ThinkPad X280 / CachyOS / Hyprland).

> **NOVA REMEMBERS. NOVA ALERTS. NOVA REPEATS. UNTIL DONE.**

NOVA is **not** a chatbot and **not** a general-purpose AI assistant. It is a focused operating-system utility built to:
1. Capture reminders manually or by voice.
2. Persist them locally in SQLite (Room).
3. Schedule deterministic pre-alerts (T-15s), main alerts (T-0), and persistent 2-minute repeats.
4. Repeat until the user explicitly holds **DONE** to complete the task.

## Target Platforms

| Role | Device | OS / Environment |
| :--- | :--- | :--- |
| **Primary** | Redmi Note 13 Pro+ 5G | HyperOS 3 / Android 16 (API 36) |
| **Secondary** | ThinkPad X280 | CachyOS / Hyprland |

## Design System (Nosmith.exe)

| Token | Hex | Usage |
| :--- | :--- | :--- |
| `VoidBlack` | `#050505` | Primary background |
| `SignalRed` | `#FF263D` | Active alerts, waveform, hold-to-complete fill, HUD borders |
| `DeepRed` | `#850D20` | Alert glow, pressed states, danger accents |
| `Graphite` | `#171717` | Surface panels, structural containers |
| `White` | `#F2F2F2` | Primary high-contrast text |
| `Muted` | `#777777` | Metadata, timestamps, secondary labels |

Sharp angular borders, monospaced typography, restrained glow, subtle scanline overlays, and zero generic chatbot bubbles.

## Architecture Overview

- `data/` — Room database (`NovaDatabase`), `ReminderEntity`, `ReminderDao`, `NovaPreferences`, `ReminderRepository`
- `domain/` — `Reminder`, `RepeatState`, `VoiceCommandParser`, `ReminderScheduleCalculator`
- `scheduler/` — `ReminderScheduler` (`AlarmManager`), `ReminderAlarmReceiver`, `SystemRecoveryReceiver` (reboot, time/timezone change, package replace)
- `notification/` — `NovaNotificationManager` (custom red/black pre-alert & main/repeat alert notifications), `NovaAnnouncer` (`TextToSpeech`: `"Reminder: <task>."`)
- `voice/` — `NovaSpeechEngine` (local-first `SpeechRecognizer`), `WakeWordEngine` (`AudioRecord` on-device wake-word detector + foreground standby service)
- `assistant/` — `NovaVoiceInteractionService`, `NovaVoiceInteractionSessionService`, `NovaVoiceInteractionSession` (Android digital assistant integration)
- `ui/` — Nosmith.exe Compose theme, `HoldToCompleteButton`, `NovaAdaptiveHud` (Standby / Listening / Alert), `NovaDashboardScreen`
- `companion/` — X280 Linux encrypted sync & Hyprland notification daemon (`nova-sync`)

See [ARCHITECTURE.md](ARCHITECTURE.md), [BUILDING.md](BUILDING.md), and [SECURITY.md](SECURITY.md) for full details.

## License

MIT — see [LICENSE](LICENSE).
