# Changelog

All notable changes to NOVA (`NOSMITH.EXE | PROJECT 001`) are documented in this file.

## [0.1.0] - 2026-12-24

### Added
- **BUILD 001**: Gradle Kotlin DSL project targeting Android API 36, Nosmith.exe design system, Room/SQLite persistence, manual reminder creation, ON/OFF controls, and custom Hold-to-Complete component.
- **BUILD 002**: Deterministic `AlarmManager` scheduler with T-15s pre-alert, T-0 main alert, 2-minute repeat loop until completed, `SystemRecoveryReceiver` for reboot/time/timezone recovery, custom red/black notifications, and `TextToSpeech` voice announcements.
- **BUILD 003**: Local-first `VoiceCommandParser` (date, time, relative duration, explicit timezone), `NovaSpeechEngine`, and user-controlled on-device `WakeWordEngine` + `WakeWordService`.
- **BUILD 004**: Android `VoiceInteractionService` / `VoiceInteractionSessionService` / `VoiceInteractionSession` digital assistant integration and 3-state Adaptive HUD (`STANDBY`, `LISTENING`, `ALERT`).
- **BUILD 005**: ThinkPad X280 (CachyOS / Hyprland) Linux companion architecture (`companion/nova-sync`) with encrypted sync protocol and desktop notifications.
- Comprehensive unit test suite and GitHub Actions CI workflow.
