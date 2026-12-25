# NOVA // NOSMITH.EXE

**NOVA** is a local-first, privacy-hardened cyberpunk reminder instrument for Android (with a native Swift/SwiftUI core in `/ios`), built by **Nosmith.exe**.

> **NOVA REMEMBERS. NOVA ALERTS. NOVA REPEATS. UNTIL DONE.**

---

## Direct APK Download (Android)

Download the latest installable Android APK directly from GitHub Releases:

- **[Download NOVA v1.0.0.4 APK](https://github.com/nosmithsaisandesh-byte/NOVA/releases/latest/download/NOVA-v1.0.0.4.apk)** (Android 8.0–16 / 2018+ compatible, universal lightweight build, or browse [All Releases](https://github.com/nosmithsaisandesh-byte/NOVA/releases))

---

## Why NOVA Exists — And Why Big Tech Cannot Listen To You

Most default phone assistants send your microphone audio, transcripts, and daily schedule to cloud servers owned by big corporations.

**NOVA is different by design:**
- **Zero Cloud Accounts & Zero Telemetry**: No login, no analytics SDKs, no ad trackers, and no cloud sync servers.
- **No Big-Corp Surveillance**: Set NOVA as your Android Default Digital Assistant (long-press power button) without Google Assistant, Gemini, Siri, or third-party cloud assistants listening to your commands.
- **Local SQLite Storage (`allowBackup="false"`)**: All reminders stay strictly on your device.
- **Android Keystore AES-256-GCM Encryption**: Hardware-backed key protection (`NovaSecureStorage`) for sensitive local security data.
- **On-Device First Voice & Intent Engine**: Prefers Android's on-device `SpeechRecognizer` and parses commands deterministically on-device (`NovaIntelligenceEngine`) without uploading your voice to external servers.
- **User-Controlled Microphone**: Listening only runs when you tap the mic, press the power button, or explicitly enable the Wake-Word foreground service (with a persistent OS mic indicator).

---

## Core Features

- **Smart Local Intent Pipeline**: Extracts clean tasks, dates, times, AM/PM ambiguity, relative durations (`in 30 minutes`), multi-turn follow-ups (`At 6` -> `PM`), and updates (`Actually change that to 8:30`).
- **T-15s Pre-Alert Countdown**: Plays a 1-second warning pulse for 15 seconds before the deadline.
- **Persistent Voice Repeat Loop**: Announces `"Reminder. <Task>."` and repeats cleanly after a configurable post-speech silence gap (**1 second default**) until you hold **DONE** or **TERMINATE**.
- **Exact Alarm Scheduling**: Uses `AlarmManager.setAlarmClock()` with reboot, timezone, and process-death recovery.
- **Hold-to-Complete & Hold-to-Terminate**: Progressive red fill with synchronized haptics; releasing early cancels safely with impact shake.
- **Cyberpunk HUD & Particle-Morph Boot**: Pure `#050505` / `#FF263D` industrial UI, Radial + Wheel time pickers, Solo Leveling-inspired System Quest cards, and custom synthesized hardware SFX.

---

## Repository Structure

- `/app` — Android application (Kotlin, Jetpack Compose, Room, AlarmManager, VoiceInteractionService)
- `/ios` — Native Swift / SwiftUI core (`NOVACore`, `UserNotifications`, `AVFoundation`)
- `/docs` — [Platform Compatibility](docs/COMPATIBILITY.md)
- `SECURITY.md` & `PRIVACY.md` — Threat model, permissions, and privacy guarantees
- `.github/workflows/ci.yml` — Automated Android build, unit tests, lint, and secret scan

---

## Building From Source

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Install onto a connected Android device:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

See [PRIVACY.md](PRIVACY.md), [SECURITY.md](SECURITY.md), and [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md) for full details.
