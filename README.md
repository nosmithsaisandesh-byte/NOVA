# NOVA // NOSMITH.EXE

**NOVA** is a local-first, privacy-hardened cyberpunk reminder instrument for Android (with a native Swift/SwiftUI core in `/ios`), built by **Nosmith.exe**.

> **NOVA REMEMBERS. NOVA ALERTS. NOVA REPEATS. UNTIL DONE.**

---

## Direct APK Download (Android)

Download the latest installable Android APK directly from GitHub Releases:

- **[Download NOVA v1.1.0 APK (Latest Overdrive)](https://github.com/nosmithsaisandesh-byte/NOVA/releases/download/v1.1.0/NOVA-v1.1.0.apk)** (Android 8.0–16 / API 26–36, OpenGL ES 3D orb, Personalisation Centre, Telugu/Hindi/English Auto Detection, Snooze 5–30m)
- **[Download NOVA v1.0.0.4 APK (Previous V1 Release)](https://github.com/nosmithsaisandesh-byte/NOVA/releases/download/v1.0.0.4/NOVA-v1.0.0.4.apk)** (Separate legacy V1 build — browse [All Releases](https://github.com/nosmithsaisandesh-byte/NOVA/releases))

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
- **Cyberpunk HUD & Particle-Morph Boot**: Pure `#050505` / `#FF263D` industrial UI, Radial + Wheel time pickers, Solo Leveling-inspired System Quest cards, reactive `NovaVoiceOrb`, and custom synthesized hardware SFX.
- **Custom Assistant Identity (NOVA 1.1 Overdrive)**: Rename the assistant (`NOVA` by default) and customize its wake phrase (`Hey NOVA` by default) independently without leaking the assistant name into reminder titles.
- **Perspective-Aware Reminder Grammar**: Converts third-person/possessive requests (e.g., `"Remind my grandmother I love her at 6"` -> task `"Tell my grandmother I love her"`, alarm `"Reminder. Tell your grandmother you love her."`).
- **Snooze ("REMIND ME LATER")**: Snooze active or upcoming alerts for `5`, `10`, `15`, `20`, `25`, or `30` minutes (`10` min default), cancelling active repeats cleanly and persisting across reboots.
- **Multilingual Voice Support**: Select Auto, English (India), Telugu (`te-IN`), or Hindi (`hi-IN`) in Settings, with mixed-language phrasing preserved.

---

## Android 11 & Language Pack Notes

- **Android 11 (API 30) Compatibility**: `SpeechRecognizer` is created and managed strictly on the main thread, and on-device recognizer APIs introduced in Android 12 (API 31+) are guarded behind `@RequiresApi(31)` checks so Android 11 devices use standard `SpeechRecognizer.createSpeechRecognizer(context)` safely without crashes.
- **Language Pack Limitations**: Offline Telugu (`te-IN`) and Hindi (`hi-IN`) speech recognition and TTS depend on the device's installed Google/system speech and TTS voice packs. If a selected language pack is missing on the device, NOVA discloses the missing pack instead of silently failing.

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
