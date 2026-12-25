# Platform Compatibility & Limitations

## Android (Primary)
- **Supported**: Android 8.0 (API 26) through Android 16 (API 36), covering all 2018+ devices (Android 8.0/8.1/9+) up to the latest Android release, OEM-agnostic.
- **Exact Alarms**: Uses standard `AlarmManager.setAlarmClock()` for main alerts and `setExactAndAllowWhileIdle()` for T-15s pre-alerts.
- **Repeat Loop**: `NovaAlertService` (foreground service `mediaPlayback`) announces the reminder, waits the configured post-speech gap (default **1 second**), and repeats until `DONE` or `TERMINATE`.
- **OEM Battery Managers**: Some OEMs aggressively restrict background services unless the user sets battery usage to Unrestricted in Android App Info.

## iOS (`/ios`)
- **Implementation**: Swift + SwiftUI (`UserNotifications`, `AVFoundation`, `Speech`, Keychain).
- **Platform Differences**:
  - iOS does **not** allow third-party apps to run continuous background wake-word microphone listeners or indefinite background TTS repeat loops when suspended.
  - Scheduled notifications rely on `UNUserNotificationCenter` time-sensitive/calendar triggers, and foreground/active-app speech uses `AVSpeechSynthesizer`.
- **Build Status**: Source & `Package.swift` authored; Xcode build verification requires a macOS environment.
